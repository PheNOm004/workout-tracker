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
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.PathParser
import java.io.File
import java.io.FileOutputStream
import com.lsing.timego.data.MuscleGroup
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
        val outlineStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f / scale
            color = Color.parseColor(if (darkTheme) "#2EF0F2F4" else "#2E14161A")
        }
        val neutralPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor(if (darkTheme) "#1FF0F2F4" else "#1C14161A")
        }
        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            strokeJoin = Paint.Join.ROUND
            color = Color.parseColor(if (darkTheme) "#14181E" else "#DDE2E8")
        }

        for (shape in shapes) {
            if (shape.isOutline) {
                canvas.drawPath(shape.path, outlineFill)
                canvas.drawPath(shape.path, outlineStroke)
            }
        }
        canvas.save()
        shapes.firstOrNull { it.isOutline }?.let { canvas.clipPath(it.path) }
        for (shape in shapes) {
            if (shape.isOutline) continue
            if (shape.muscleGroup != null && shape.muscleGroup.name in activeGroups) {
                val base = plateColorInt(plateRegionForMuscleGroup(shape.muscleGroup.name), darkTheme)
                activePaint.color = Color.argb(200, Color.red(base), Color.green(base), Color.blue(base))
                canvas.drawPath(shape.path, activePaint)
            } else {
                canvas.drawPath(shape.path, neutralPaint)
            }
            if (shape.muscleGroup != null) {
                canvas.drawPath(shape.path, seamPaint)
            }
        }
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
            textSize = 40f
            isFakeBoldText = true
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
                else -> Color.parseColor(if (darkTheme) "#B5B7BD" else "#4A4D54")
            }
            canvas.drawText(day.dayLetter, cx, 180f, textPaint)
        }
        return bitmap
    }

    /** Crisp 2x2 Editorial Ledger Plate Matrix (480x140 px): solid dot = trained, hollow ring = fresh. */
    fun renderPlateMatrix(regionLoads: Map<WidgetPlateRegion, Float>, darkTheme: Boolean): Bitmap {
        val width = 480
        val height = 140
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val regions = listOf(
            WidgetPlateRegion.CHEST,
            WidgetPlateRegion.BACK,
            WidgetPlateRegion.LEGS,
            WidgetPlateRegion.ARMS,
        )
        val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 36f
            isFakeBoldText = true
            color = Color.parseColor(if (darkTheme) "#B5B7BD" else "#4A4D54")
        }

        regions.forEachIndexed { idx, region ->
            val col = idx % 2
            val row = idx / 2
            val x = col * 240f + 16f
            val y = row * 66f + 36f
            val load = regionLoads[region] ?: 0f
            val color = plateColorInt(region, darkTheme)
            if (load <= 0.25f) {
                dotRing.color = color
                canvas.drawCircle(x, y, 10.5f, dotRing)
            } else {
                dotFill.color = color
                canvas.drawCircle(x, y, 12f, dotFill)
            }
            canvas.drawText(region.label, x + 28f, y + 12f, textPaint)
        }
        return bitmap
    }
}
