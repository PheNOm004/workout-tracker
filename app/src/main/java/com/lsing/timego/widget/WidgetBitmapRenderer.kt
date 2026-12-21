package com.lsing.timego.widget

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.PathParser
import java.io.File
import java.io.FileOutputStream
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.domain.NeglectedMuscleWidgetRow
import com.lsing.timego.domain.WeeklyStripSummary
import com.lsing.timego.domain.WidgetPlateRegion
import com.lsing.timego.domain.plateRegionForMuscleGroup
import com.lsing.timego.ui.common.BACK_BODY_PATHS
import com.lsing.timego.ui.common.BACK_BODY_VIEWBOX
import com.lsing.timego.ui.common.FRONT_BODY_PATHS
import com.lsing.timego.ui.common.FRONT_BODY_VIEWBOX
import com.lsing.timego.ui.common.MusclePathSpec

private data class CachedWidgetShape(
    val path: Path,
    val muscleGroup: MuscleGroup?,
    val isOutline: Boolean,
    val bounds: FloatArray,
)

/** Renders 3x-DPI Plate Colours bitmaps (cropped partial anatomy, weekly strip, and Plate Matrix) for widgets. */
object WidgetBitmapRenderer {
    private val frontShapes: List<CachedWidgetShape> by lazy { buildCachedShapes(FRONT_BODY_PATHS, FRONT_BODY_VIEWBOX) }
    private val backShapes: List<CachedWidgetShape> by lazy { buildCachedShapes(BACK_BODY_PATHS, BACK_BODY_VIEWBOX) }

    private fun buildCachedShapes(specs: List<MusclePathSpec>, viewBox: FloatArray): List<CachedWidgetShape> {
        val x0 = viewBox[0]
        val y0 = viewBox[1]
        val matrix = Matrix().apply { setTranslate(-x0, -y0) }
        return specs.map { spec ->
            val path = PathParser.createPathFromPathData(spec.pathData) ?: Path()
            path.transform(matrix)
            val b = spec.bounds
            CachedWidgetShape(
                path = path,
                muscleGroup = spec.muscleGroup,
                isOutline = spec.isOutline,
                bounds = floatArrayOf(b[0] - x0, b[1] - y0, b[2] - x0, b[3] - y0),
            )
        }
    }

    /** Alpha of the neutral ink per muscle group, so groups read as separate anatomical units (flat, no gradient). */
    private val NEUTRAL_TONE = mapOf(
        "CHEST" to 0.17f, "FRONT_DELTS" to 0.12f, "SIDE_DELTS" to 0.10f, "BICEPS" to 0.16f, "TRICEPS" to 0.11f,
        "FOREARMS" to 0.14f, "ABS" to 0.17f, "OBLIQUES" to 0.11f, "QUADS" to 0.16f, "ADDUCTORS" to 0.10f,
        "CALVES" to 0.14f, "LATS" to 0.16f, "UPPER_BACK" to 0.12f, "TRAPS" to 0.15f, "REAR_DELTS" to 0.11f,
        "LOWER_BACK" to 0.13f, "GLUTES" to 0.16f, "HAMSTRINGS" to 0.14f,
    )
    private const val DEFAULT_TONE = 0.12f
    private const val STRUCTURAL_TONE = 0.08f
    /** Extra neutral alpha for a region worked in the last 7 days (brightness, never hue: the lit muscle stays the only colour). */
    private const val LOAD_BRIGHTNESS = 0.12f
    /** Sub-group strength inside a lit region (1 = full plate colour); lower steps toward the ground. */
    private val ACTIVE_SHADE = mapOf(
        "FOREARMS" to 0.70f, "TRICEPS" to 0.86f, "UPPER_BACK" to 0.84f, "TRAPS" to 0.68f, "REAR_DELTS" to 0.90f,
        "SIDE_DELTS" to 0.90f,
    )

    private fun mixChannel(fg: Int, bg: Int, k: Float): Int = (fg * k + bg * (1f - k)).toInt().coerceIn(0, 255)

    fun plateColorInt(region: WidgetPlateRegion, darkTheme: Boolean): Int = when (region) {
        WidgetPlateRegion.CHEST -> Color.parseColor(if (darkTheme) "#BB8AEF" else "#7F36BC")
        WidgetPlateRegion.BACK -> Color.parseColor(if (darkTheme) "#65A7FA" else "#145EC1")
        WidgetPlateRegion.SHOULDERS -> Color.parseColor(if (darkTheme) "#F8CC2F" else "#B37900")
        WidgetPlateRegion.LEGS -> Color.parseColor(if (darkTheme) "#3EC87D" else "#007840")
        WidgetPlateRegion.ARMS -> Color.parseColor(if (darkTheme) "#F0F2F4" else "#14161A")
        WidgetPlateRegion.CORE -> Color.parseColor(if (darkTheme) "#A7AFB5" else "#5D646A")
    }

    /**
     * Renders a zoomed partial anatomical vector cropped to [cropGroups], highlighting [activeGroups]
     * in calibrated Plate Colours while keeping unrelated muscles in a soft translucent neutral tint,
     * with a two-axis soft fade mask so there are never abrupt edges.
     */
    fun renderPartialAnatomyBg(
        cropGroups: Set<String>,
        activeGroups: Set<String>,
        useBackSide: Boolean,
        darkTheme: Boolean,
        widthPx: Int,
        heightPx: Int,
        fadeTop: Boolean,
        regionLoads: Map<WidgetPlateRegion, Float> = emptyMap(),
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val shapes = if (useBackSide) backShapes else frontShapes
        val viewBox = if (useBackSide) BACK_BODY_VIEWBOX else FRONT_BODY_VIEWBOX
        val vbW = viewBox[2] - viewBox[0]
        val vbH = viewBox[3] - viewBox[1]

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (shape in shapes) {
            val g = shape.muscleGroup?.name ?: continue
            if (g in cropGroups) {
                minX = minOf(minX, shape.bounds[0])
                minY = minOf(minY, shape.bounds[1])
                maxX = maxOf(maxX, shape.bounds[2])
                maxY = maxOf(maxY, shape.bounds[3])
            }
        }
        if (!minX.isFinite()) {
            minX = 0f; minY = 0f; maxX = vbW; maxY = vbH
        }

        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f
        val pad = 1.25f
        val targetAspect = (widthPx * 0.62f) / heightPx.toFloat()
        var cropW = maxOf(140f, (maxX - minX) * pad)
        var cropH = maxOf(140f, (maxY - minY) * pad)
        if (cropW / cropH < targetAspect) cropW = cropH * targetAspect else cropH = cropW / targetAspect

        val cropX = (cx - cropW / 2f).coerceIn(0f, (vbW - cropW).coerceAtLeast(0f))
        val cropY = (cy - cropH / 2f).coerceIn(0f, (vbH - cropH).coerceAtLeast(0f))
        val scale = minOf((widthPx * 0.62f) / cropW, heightPx.toFloat() / cropH)
        val drawLeft = widthPx - cropW * scale + (widthPx * 0.04f)
        val drawTop = (heightPx - cropH * scale) / 2f

        val layerId = canvas.saveLayer(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), null)
        canvas.save()
        canvas.translate(drawLeft - cropX * scale, drawTop - cropY * scale)
        canvas.scale(scale, scale)

        val outlineFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor(if (darkTheme) "#8C282B32" else "#A6D7DBE3")
        }
        val neutralPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        // Seams are gaps cut out of the muscle layer, not dark lines painted over it, so a lit muscle keeps
        // its full colour to the edge and nothing bleeds onto a neighbour. The silhouette has no outline stroke.
        val seamCut = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            strokeJoin = Paint.Join.ROUND
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        val ink = if (darkTheme) Color.parseColor("#F0F2F4") else Color.parseColor("#14161A")
        val ground = if (darkTheme) Color.parseColor("#14181E") else Color.parseColor("#EFF0F3")

        for (shape in shapes) {
            if (shape.isOutline) canvas.drawPath(shape.path, outlineFill)
        }
        canvas.save()
        shapes.firstOrNull { it.isOutline }?.let { canvas.clipPath(it.path) }
        val muscleLayer = canvas.saveLayer(0f, 0f, vbW, vbH, null)
        for (shape in shapes) {
            if (shape.isOutline) continue
            val group = shape.muscleGroup?.name
            if (group != null && group in activeGroups) {
                val base = plateColorInt(plateRegionForMuscleGroup(group), darkTheme)
                val shade = ACTIVE_SHADE[group] ?: 1f
                activePaint.color = Color.argb(
                    200,
                    mixChannel(Color.red(base), Color.red(ground), shade),
                    mixChannel(Color.green(base), Color.green(ground), shade),
                    mixChannel(Color.blue(base), Color.blue(ground), shade),
                )
                canvas.drawPath(shape.path, activePaint)
            } else {
                val load = group?.let { regionLoads[plateRegionForMuscleGroup(it)] } ?: 0f
                val tone = if (group == null) STRUCTURAL_TONE else NEUTRAL_TONE[group] ?: DEFAULT_TONE
                val alpha = tone + LOAD_BRIGHTNESS * load.coerceIn(0f, 1f)
                neutralPaint.color = Color.argb((alpha * 255f).toInt(), Color.red(ink), Color.green(ink), Color.blue(ink))
                canvas.drawPath(shape.path, neutralPaint)
            }
        }
        for (shape in shapes) {
            if (!shape.isOutline && shape.muscleGroup != null) canvas.drawPath(shape.path, seamCut)
        }
        canvas.restoreToCount(muscleLayer)
        canvas.restore()
        canvas.restore()

        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        // Horizontal fade: keep left text zone clean
        maskPaint.shader = LinearGradient(
            0f, 0f, widthPx.toFloat(), 0f,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.BLACK, Color.BLACK),
            floatArrayOf(0f, 0.16f, 0.50f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), maskPaint)

        // Vertical fade: smooth top/bottom dissolve with zero abrupt cutoff
        maskPaint.shader = if (fadeTop) {
            LinearGradient(
                0f, 0f, 0f, heightPx.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.BLACK, Color.BLACK),
                floatArrayOf(0f, 0.08f, 0.34f, 1f),
                Shader.TileMode.CLAMP,
            )
        } else {
            LinearGradient(
                0f, 0f, 0f, heightPx.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                floatArrayOf(0f, 0.16f, 0.86f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), maskPaint)
        canvas.restoreToCount(layerId)

        return bitmap
    }

    /**
     * Saves [bitmap] as a lossless PNG in `cacheDir/widgets/`, cleans up older files with [prefix],
     * grants read permission to the home-screen launcher & SystemUI, and recycles [bitmap].
     */
    fun saveBitmapForWidget(context: Context, prefix: String, bitmap: Bitmap): Uri {
        val dir = File(context.cacheDir, "widgets").apply { mkdirs() }
        dir.listFiles { _, name -> name.startsWith("${prefix}_") && name.endsWith(".png") }
            ?.forEach { it.delete() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.widgetfiles", file)
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = context.packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName } + "com.android.systemui"
        for (pkg in launchers.distinct()) {
            runCatching { context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        return uri
    }

    /** Native S23-DPI Weekly Plate Strip (1080x200 px). Today uses neutral ink/white outline (never Action Red). */
    fun renderWeeklyStrip(summary: WeeklyStripSummary, darkTheme: Boolean): Bitmap {
        val width = 1080
        val height = 200
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cellWidth = width / 7f
        val barWidth = 82f
        val barTop = 14f
        val barBottom = 124f
        val radius = 22f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.parseColor(if (darkTheme) "#3A3D43" else "#CBCED3")
        }
        val todayStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            color = Color.parseColor(if (darkTheme) "#F0F2F4" else "#14161A")
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 44f
            isFakeBoldText = true
            if (darkTheme) setShadowLayer(8f, 0f, 3f, Color.parseColor("#99000000"))
        }

        summary.days.forEachIndexed { index, day ->
            val cx = index * cellWidth + cellWidth / 2f
            val rect = RectF(cx - barWidth / 2f, barTop, cx + barWidth / 2f, barBottom)
            if (day.dominantRegion != null) {
                fillPaint.color = plateColorInt(day.dominantRegion, darkTheme)
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                if (day.isToday) canvas.drawRoundRect(rect, radius, radius, todayStrokePaint)
            } else {
                fillPaint.color = Color.parseColor(if (darkTheme) "#2D2F34" else "#E1E3E7")
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                canvas.drawRoundRect(rect, radius, radius, if (day.isToday) todayStrokePaint else strokePaint)
            }
            textPaint.color = when {
                day.isToday -> Color.parseColor(if (darkTheme) "#F0F2F4" else "#14161A")
                else -> Color.parseColor(if (darkTheme) "#D9DBE0" else "#4A4D54")
            }
            canvas.drawText(day.dayLetter, cx, 180f, textPaint)
        }
        return bitmap
    }

    /** Legend column (440x384 px, 110x96 dp): a plate dot, the region name and days since it was trained. */
    fun renderRegionLegend(regionDaysSince: Map<WidgetPlateRegion, Int?>, darkTheme: Boolean): Bitmap {
        val width = 440
        val height = 384
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val regions = listOf(
            WidgetPlateRegion.CHEST,
            WidgetPlateRegion.BACK,
            WidgetPlateRegion.LEGS,
            WidgetPlateRegion.ARMS,
        )
        val shadow = if (darkTheme) Color.parseColor("#99000000") else Color.TRANSPARENT
        val textColor = Color.parseColor(if (darkTheme) "#D9DBE0" else "#4A4D54")
        val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 52f
            isFakeBoldText = true
            color = textColor
            setShadowLayer(8f, 0f, 3f, shadow)
        }
        val daysPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 44f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = textColor
            setShadowLayer(8f, 0f, 3f, shadow)
        }

        val rowHeight = height / regions.size.toFloat()
        val daysX = 52f + regions.maxOf { namePaint.measureText(it.label) } + 28f
        regions.forEachIndexed { idx, region ->
            val cy = idx * rowHeight + rowHeight / 2f
            dotFill.color = plateColorInt(region, darkTheme)
            canvas.drawCircle(18f, cy, 17f, dotFill)
            canvas.drawText(region.label, 52f, cy + 18f, namePaint)
            val days = regionDaysSince[region]
            canvas.drawText(if (days == null) "-" else "${days}d", daysX, cy + 15f, daysPaint)
        }
        return bitmap
    }

    /** 3x-DPI neglected muscles rhythm rows (1080x440 px) using Plate Colours only. */
    fun renderNeglectedMuscles(
        rows: List<NeglectedMuscleWidgetRow>,
        darkTheme: Boolean,
        maxRows: Int = 4,
    ): Bitmap {
        val width = 1080
        val height = 440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (rows.isEmpty()) return bitmap

        val primaryColor = Color.parseColor(if (darkTheme) "#F0F2F4" else "#14161A")
        val emptyBoxColor = Color.parseColor(if (darkTheme) "#2D2F34" else "#E1E3E7")
        val dividerBase = Color.parseColor(if (darkTheme) "#3A3D43" else "#CBCED3")
        val shadow = if (darkTheme) Color.parseColor("#99000000") else Color.TRANSPARENT

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(110, Color.red(dividerBase), Color.green(dividerBase), Color.blue(dividerBase))
            strokeWidth = 2f
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 40f
            isFakeBoldText = true
            color = primaryColor
            setShadowLayer(8f, 0f, 3f, shadow)
        }
        val daysPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 38f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = primaryColor
            setShadowLayer(8f, 0f, 3f, shadow)
        }

        val slotCount = maxRows.coerceAtLeast(rows.size).coerceAtLeast(1)
        val rowHeight = height / slotCount.toFloat()
        val maxNameWidth = 286f
        val stripLeft = 348f
        val stripWidth = 576f
        val gap = 8f
        val boxRect = RectF()

        rows.forEachIndexed { index, row ->
            val rowTop = index * rowHeight
            val rowCy = rowTop + rowHeight / 2f
            val plateColor = plateColorInt(row.region, darkTheme)

            if (index > 0) {
                canvas.drawLine(0f, rowTop, width.toFloat(), rowTop, dividerPaint)
            }

            dotPaint.color = plateColor
            canvas.drawCircle(16f, rowCy, 12f, dotPaint)

            val label = if (namePaint.measureText(row.displayName) <= maxNameWidth) {
                row.displayName
            } else {
                val ellipsisWidth = namePaint.measureText("...")
                val count = namePaint.breakText(row.displayName, true, (maxNameWidth - ellipsisWidth).coerceAtLeast(0f), null)
                row.displayName.take(count).trimEnd() + "..."
            }
            canvas.drawText(label, 44f, rowCy + 14f, namePaint)

            val weekCount = row.weeklySetCounts.size.coerceAtLeast(1)
            val boxW = (stripWidth - gap * (weekCount - 1)) / weekCount
            val boxTop = rowTop + 24f
            val boxBottom = rowTop + 72f
            val tickTop = rowTop + 80f
            val tickBottom = rowTop + 88f

            row.weeklySetCounts.forEachIndexed { weekIndex, setCount ->
                val left = stripLeft + weekIndex * (boxW + gap)
                boxRect.set(left, boxTop, left + boxW, boxBottom)
                boxPaint.color = when {
                    setCount <= 0 -> emptyBoxColor
                    setCount == 1 -> Color.argb(128, Color.red(plateColor), Color.green(plateColor), Color.blue(plateColor))
                    else -> plateColor
                }
                canvas.drawRoundRect(boxRect, 8f, 8f, boxPaint)

                if (weekIndex == row.lastSessionWeekIndex) {
                    boxRect.set(left, tickTop, left + boxW, tickBottom)
                    boxPaint.color = plateColor
                    canvas.drawRoundRect(boxRect, 4f, 4f, boxPaint)
                }
            }

            canvas.drawText(row.daysLabel, width - 6f, rowCy + 13f, daysPaint)
        }
        return bitmap
    }
}
