package com.lsing.timego.ui.common

import android.graphics.Region
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import kotlin.math.roundToInt
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.ui.theme.TimeGoMotion
import com.lsing.timego.domain.MuscleSetSummary
import com.lsing.timego.domain.diagramGroupsForHeatmap
import com.lsing.timego.domain.diagramZoneIntensity
import com.lsing.timego.domain.heatColor
import com.lsing.timego.domain.heatColorRgb
import com.lsing.timego.domain.heatStopHexes
import com.lsing.timego.domain.recolorByLightness
import com.lsing.timego.ui.theme.EyebrowStyle
import com.lsing.timego.ui.theme.LedgerFigureValue
import com.lsing.timego.ui.theme.Spacing

internal data class BuiltMuscleShape(
    val path: Path,
    val muscleGroup: MuscleGroup?,
    val isOutline: Boolean,
    val lightness: Float,
)

internal fun buildShapes(specs: List<MusclePathSpec>, viewBox: FloatArray): List<BuiltMuscleShape> {
    val (x0, y0) = viewBox[0] to viewBox[1]
    return specs.map { spec ->
        val path = PathParser().parsePathString(spec.pathData).toPath().apply {
            translate(Offset(-x0, -y0))
        }
        BuiltMuscleShape(path, spec.muscleGroup, spec.isOutline, spec.lightness)
    }
}

/** One hit-test region per muscle group, in the same viewBox-local coordinate space [buildShapes]
 *  produces (origin subtracted) -- a long-press position is mapped back into this space by dividing
 *  by the canvas scale factor, then tested against each region. The outline and neutral detail
 *  shapes are skipped: they carry no muscle group. */
internal fun buildGroupRegions(shapes: List<BuiltMuscleShape>, viewBox: FloatArray): Map<MuscleGroup, Region> {
    val clip = Region(
        0,
        0,
        (viewBox[2] - viewBox[0]).toInt() + 1,
        (viewBox[3] - viewBox[1]).toInt() + 1,
    )
    val regions = mutableMapOf<MuscleGroup, Region>()
    // Follow paint order: a neutral seam or an overlaid region must also occlude the hit target.
    shapes.forEach { shape ->
        val area = Region().apply { setPath(shape.path.asAndroidPath(), clip) }
        regions.values.forEach { it.op(area, Region.Op.DIFFERENCE) }
        if (!shape.isOutline && shape.muscleGroup != null) {
            regions.getOrPut(shape.muscleGroup) { Region() }.op(area, Region.Op.UNION)
        }
    }
    return regions
}

private fun regionHitAt(regions: Map<MuscleGroup, Region>, position: Offset, scaleFactor: Float): MuscleGroup? {
    if (scaleFactor <= 0f) return null
    val x = (position.x / scaleFactor).toInt()
    val y = (position.y / scaleFactor).toInt()
    return regions.entries.firstOrNull { it.value.contains(x, y) }?.key
}

/** Tap a muscle zone for a persistent readout, or hold it for a transient readout that drops on
 *  release. Tapping neutral/blank diagram space reports null so a pinned readout can be closed. */
private fun Modifier.musclePopupGesture(
    regions: Map<MuscleGroup, Region>,
    viewBox: FloatArray,
    onTap: (MuscleGroup?, Offset) -> Unit,
    onHold: (MuscleGroup?, Offset?) -> Unit,
): Modifier = pointerInput(regions) {
    fun hitAt(position: Offset): MuscleGroup? {
        val scaleFactor = this@pointerInput.size.width / (viewBox[2] - viewBox[0])
        return regionHitAt(regions, position, scaleFactor)
    }
    detectTapGestures(
        onPress = {
            tryAwaitRelease()
            onHold(null, null)
        },
        onTap = { position -> onTap(hitAt(position), position) },
        onLongPress = { position -> onHold(hitAt(position), position) },
    )
}

private fun hexToColor(hex: String): Color {
    val clean = hex.removePrefix("#")
    val r = clean.substring(0, 2).toInt(16)
    val g = clean.substring(2, 4).toInt(16)
    val b = clean.substring(4, 6).toInt(16)
    return Color(r, g, b)
}

private val CACHED_FRONT_SHAPES by lazy { buildShapes(FRONT_BODY_PATHS, FRONT_BODY_VIEWBOX) }
private val CACHED_BACK_SHAPES by lazy { buildShapes(BACK_BODY_PATHS, BACK_BODY_VIEWBOX) }
private val CACHED_FRONT_OUTLINES by lazy { CACHED_FRONT_SHAPES.filter { it.isOutline } }
private val CACHED_FRONT_INTERIORS by lazy { CACHED_FRONT_SHAPES.filter { !it.isOutline } }
private val CACHED_FRONT_PRIMARY_OUTLINE by lazy { CACHED_FRONT_OUTLINES.firstOrNull()?.path }
private val CACHED_BACK_OUTLINES by lazy { CACHED_BACK_SHAPES.filter { it.isOutline } }
private val CACHED_BACK_INTERIORS by lazy { CACHED_BACK_SHAPES.filter { !it.isOutline } }
private val CACHED_BACK_PRIMARY_OUTLINE by lazy { CACHED_BACK_OUTLINES.firstOrNull()?.path }
private val CACHED_FRONT_REGIONS by lazy { buildGroupRegions(CACHED_FRONT_SHAPES, FRONT_BODY_VIEWBOX) }
private val CACHED_BACK_REGIONS by lazy { buildGroupRegions(CACHED_BACK_SHAPES, BACK_BODY_VIEWBOX) }

/** Warms the SVG path parse caches on a background thread during startup.
 *  Hit-test [Region] masks are only needed by the full interactive Progress diagram, so they
 *  stay lazy instead of competing for CPU during cold launch of the Log tab. */
internal fun prewarmMuscleBodyGeometry() {
    CACHED_FRONT_SHAPES
    CACHED_BACK_SHAPES
}

/** Front + back anatomy from the approved two-tone SVG in docs/design/bodymap, assigned to
 *  [MuscleGroup] zones (or left neutral for structural, tendon, head, hand and foot shapes that aren't a tracked
 *  group). [intensities] maps [MuscleGroup.name] to a 0f..1f normalized recent-volume value, same
 *  shape as [RadarChart]'s input -- a missing key or an explicit 0f both mean genuinely untrained
 *  (there's no other way to get exactly 0f once [intensities] is volume-normalized against the max
 *  group), so those shapes render in the same neutral color as the untracked detail shapes rather
 *  than the heat scale's low end -- otherwise every untrained muscle reads as "trained a little"
 *  green, which is misleading. Trained shapes come from [heatColor] (neutral/mint = low, coral = high) re-lit
 *  via [recolorByLightness] with the artwork's uniform lightness. Muscle definition comes from
 *  its separate shapes rather than baked-in shading. A gradient legend renders below the
 *  diagram so the scale is actually readable. */
@Composable
fun MuscleBodyDiagram(
    intensities: Map<String, Float>,
    modifier: Modifier = Modifier,
    periodLabel: String = "this period",
    setSummaries: Map<String, MuscleSetSummary> = emptyMap(),
    keepOutRects: List<IntRect> = emptyList(),
) {
    // Theme-adaptive rather than onSurface (too stark -- white on dark, black on light). On dark the silhouette
    // is a barely-there 7% ink wash over the card: it still gives the neck, hands and feet a body, but it no
    // longer reads as a grey slab showing through every gap and competing with the heat colours.
    val outlineColor = if (com.lsing.timego.ui.theme.LocalTimeGoDark.current) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f) else MaterialTheme.colorScheme.outline
    val detailColor = MaterialTheme.colorScheme.surfaceVariant
    val seamColor = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF14181E) else Color(0xFFDDE2E8)

    val frontOutlines = CACHED_FRONT_OUTLINES
    val frontInteriors = CACHED_FRONT_INTERIORS
    val frontPrimaryOutline = CACHED_FRONT_PRIMARY_OUTLINE
    val backOutlines = CACHED_BACK_OUTLINES
    val backInteriors = CACHED_BACK_INTERIORS
    val backPrimaryOutline = CACHED_BACK_PRIMARY_OUTLINE
    val frontRegions = CACHED_FRONT_REGIONS
    val backRegions = CACHED_BACK_REGIONS
    var heldGroup by remember { mutableStateOf<MuscleGroup?>(null) }
    var tappedGroup by remember { mutableStateOf<MuscleGroup?>(null) }
    var tapOffsetInDiagram by remember { mutableStateOf<IntOffset?>(null) }
    var frontOrigin by remember { mutableStateOf(IntOffset.Zero) }
    var backOrigin by remember { mutableStateOf(IntOffset.Zero) }
    val frontAspect = (FRONT_BODY_VIEWBOX[2] - FRONT_BODY_VIEWBOX[0]) / (FRONT_BODY_VIEWBOX[3] - FRONT_BODY_VIEWBOX[1])
    val backAspect = (BACK_BODY_VIEWBOX[2] - BACK_BODY_VIEWBOX[0]) / (BACK_BODY_VIEWBOX[3] - BACK_BODY_VIEWBOX[1])

    val animatedGroupIntensities: Map<MuscleGroup, State<Float>> = MuscleGroup.entries.associateWith { group ->
        androidx.compose.animation.core.animateFloatAsState(
            targetValue = diagramZoneIntensity(group, intensities),
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = 0.85f,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
            ),
            label = "groupIntensity_${group.name}",
        )
    }

    fun colorFor(shape: BuiltMuscleShape): Color = when {
        shape.isOutline -> outlineColor
        shape.muscleGroup != null -> {
            val intensity = animatedGroupIntensities[shape.muscleGroup]?.value ?: 0f
            if (intensity <= 0.01f) {
                detailColor
            } else {
                Color(heatColorRgb(intensity, shape.lightness))
            }
        }
        else -> detailColor
    }

    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density)
    val bottomKeepOutPx = with(density) { (LocalDockHeight.current + LocalRestClearance.current).roundToPx() }
    val rootView = LocalView.current

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            if (tappedGroup != null || heldGroup != null) {
                val windowHeight = rootView.height.takeIf { it > 0 } ?: Int.MAX_VALUE
                val visible = isMusclePopupAnchorVisible(
                    diagramPositionInWindow = coords.positionInWindow().round(),
                    diagramSize = coords.size,
                    clippedBoundsInWindow = coords.boundsInWindow().roundToIntRect(),
                    tapOffsetInDiagram = tapOffsetInDiagram,
                    topInsetPx = statusBarTopPx,
                    bottomInsetPx = bottomKeepOutPx,
                    windowHeightPx = windowHeight,
                )
                if (!visible) {
                    tappedGroup = null
                    heldGroup = null
                    tapOffsetInDiagram = null
                }
            }
        },
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Front and back muscle map. Tap a highlighted muscle to pin its summary; hold for a temporary summary."
                        customActions = MuscleGroup.entries.map { group ->
                            CustomAccessibilityAction("Inspect ${formatEnumLabel(group.name)}") {
                                tappedGroup = group
                                heldGroup = null
                                tapOffsetInDiagram = null
                                true
                            }
                        }
                    },
            ) {
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(frontAspect)
                        .onPlaced { frontOrigin = it.positionInParent().round() }
                        .musclePopupGesture(
                            regions = frontRegions,
                            viewBox = FRONT_BODY_VIEWBOX,
                            onTap = { group, pos ->
                                val next = group?.takeUnless { it == tappedGroup }
                                tappedGroup = next
                                if (next != null) {
                                    tapOffsetInDiagram = IntOffset(
                                        frontOrigin.x + pos.x.roundToInt(),
                                        frontOrigin.y + pos.y.roundToInt(),
                                    )
                                }
                            },
                            onHold = { group, pos ->
                                if (group != null) {
                                    tappedGroup = null
                                    if (pos != null) {
                                        tapOffsetInDiagram = IntOffset(
                                            frontOrigin.x + pos.x.roundToInt(),
                                            frontOrigin.y + pos.y.roundToInt(),
                                        )
                                    }
                                }
                                heldGroup = group
                            },
                        ),
                ) {
                    val scaleFactor = size.width / (FRONT_BODY_VIEWBOX[2] - FRONT_BODY_VIEWBOX[0])
                    scale(scaleFactor, scaleFactor, pivot = Offset.Zero) {
                        frontOutlines.forEach { drawPath(it.path, color = outlineColor) }
                        val drawInterior: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
                            frontInteriors.forEach { shape ->
                                drawPath(shape.path, color = colorFor(shape))
                                if (shape.muscleGroup != null) {
                                    drawPath(shape.path, color = seamColor, style = MUSCLE_SEAM_STROKE)
                                }
                            }
                        }
                        if (frontPrimaryOutline != null) clipPath(frontPrimaryOutline) { drawInterior() } else drawInterior()
                    }
                }
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(backAspect)
                        .onPlaced { backOrigin = it.positionInParent().round() }
                        .musclePopupGesture(
                            regions = backRegions,
                            viewBox = BACK_BODY_VIEWBOX,
                            onTap = { group, pos ->
                                val next = group?.takeUnless { it == tappedGroup }
                                tappedGroup = next
                                if (next != null) {
                                    tapOffsetInDiagram = IntOffset(
                                        backOrigin.x + pos.x.roundToInt(),
                                        backOrigin.y + pos.y.roundToInt(),
                                    )
                                }
                            },
                            onHold = { group, pos ->
                                if (group != null) {
                                    tappedGroup = null
                                    if (pos != null) {
                                        tapOffsetInDiagram = IntOffset(
                                            backOrigin.x + pos.x.roundToInt(),
                                            backOrigin.y + pos.y.roundToInt(),
                                        )
                                    }
                                }
                                heldGroup = group
                            },
                        ),
                ) {
                    val scaleFactor = size.width / (BACK_BODY_VIEWBOX[2] - BACK_BODY_VIEWBOX[0])
                    scale(scaleFactor, scaleFactor, pivot = Offset.Zero) {
                        backOutlines.forEach { drawPath(it.path, color = outlineColor) }
                        val drawInterior: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
                            backInteriors.forEach { shape ->
                                drawPath(shape.path, color = colorFor(shape))
                                if (shape.muscleGroup != null) {
                                    drawPath(shape.path, color = seamColor, style = MUSCLE_SEAM_STROKE)
                                }
                            }
                        }
                        if (backPrimaryOutline != null) clipPath(backPrimaryOutline) { drawInterior() } else drawInterior()
                    }
                }
            }
            HeatLegend(
                detailColor = detailColor,
                periodLabel = periodLabel,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }

        // Kept mounted through the exit animation: targetState follows the tap/hold selection, currentState lags
        // until the fade/scale-out finishes. shownGroup holds the last group so the card still has
        // content to render while it animates away after the finger lifts.
        val popupVisible = remember { MutableTransitionState(false) }
        val selectedGroup = heldGroup ?: tappedGroup
        popupVisible.targetState = selectedGroup != null
        var shownGroup by remember { mutableStateOf<MuscleGroup?>(null) }
        selectedGroup?.let { shownGroup = it }

        val anchorGapPx = with(density) { 12.dp.roundToPx() }
        val edgePaddingPx = with(density) { Spacing.Small.roundToPx() }
        var placedAbove by remember { mutableStateOf(true) }
        val positionProvider = remember(tapOffsetInDiagram, keepOutRects, bottomKeepOutPx, anchorGapPx, edgePaddingPx) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
                    val visibleContainer = IntRect(
                        left = anchorBounds.left.coerceIn(0, windowSize.width),
                        top = anchorBounds.top.coerceIn(0, windowSize.height),
                        right = anchorBounds.right.coerceIn(0, windowSize.width),
                        bottom = anchorBounds.bottom.coerceIn(0, windowSize.height),
                    )
                    val allKeepOuts = buildList {
                        addAll(keepOutRects)
                        if (bottomKeepOutPx > 0) {
                            add(
                                IntRect(
                                    left = 0,
                                    top = (windowSize.height - bottomKeepOutPx).coerceAtLeast(0),
                                    right = windowSize.width,
                                    bottom = windowSize.height,
                                ),
                            )
                        }
                    }
                    val tapInWindow = tapOffsetInDiagram?.let {
                        IntOffset(anchorBounds.left + it.x, anchorBounds.top + it.y)
                    } ?: visibleContainer.center
                    val offset = computeMusclePopupOffset(
                        tapPosition = tapInWindow,
                        popupSize = popupContentSize,
                        containerBounds = visibleContainer,
                        keepOutRects = allKeepOuts,
                        anchorGapPx = anchorGapPx,
                        edgePaddingPx = edgePaddingPx,
                    )
                    placedAbove = offset.y + popupContentSize.height / 2 < tapInWindow.y
                    return offset
                }
            }
        }

        if (popupVisible.currentState || popupVisible.targetState) {
            val popupOrigin = if (placedAbove) TransformOrigin(0.5f, 1f) else TransformOrigin(0.5f, 0f)
            Popup(popupPositionProvider = positionProvider) {
                AnimatedVisibility(
                    visibleState = popupVisible,
                    enter = fadeIn(TimeGoMotion.fadeEnter) + scaleIn(
                        TimeGoMotion.contentEnter,
                        initialScale = 0.92f,
                        transformOrigin = popupOrigin,
                    ),
                    exit = fadeOut(TimeGoMotion.fadeExit) + scaleOut(
                        TimeGoMotion.contentExit,
                        targetScale = 0.96f,
                        transformOrigin = popupOrigin,
                    ),
                ) {
                    shownGroup?.let { group ->
                        MuscleSetSummaryCard(group, setSummaries[group.name], periodLabel)
                    }
                }
            }
        }
    }
}

/** Compact hold-to-peek readout for one muscle zone: the hardest set that hit it this period
 *  (weight and reps as logged) plus how many sets did. */
@Composable
private fun MuscleSetSummaryCard(group: MuscleGroup, summary: MuscleSetSummary?, periodLabel: String) {
    val groupColor = muscleGroupColor(group.name)
    SurfaceCard(modifier = Modifier.widthIn(max = 240.dp), hero = true, cornerRadius = 16.dp) {
        Column(modifier = Modifier.padding(Spacing.Medium)) {
            Text(
                text = periodLabel.uppercase(),
                style = EyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(groupColor),
                )
                Text(formatEnumLabel(group.name), style = MaterialTheme.typography.labelLarge)
            }
            if (summary == null) {
                Text(
                    "No sets logged",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.ExtraSmall),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.Small),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
                ) {
                    MiniStat("Weight", "%.1f kg".format(summary.bestWeightKg), Modifier.weight(1f))
                    MiniStat("Reps", summary.bestReps.toString(), Modifier.weight(1f))
                    MiniStat("Sets", summary.setCount.toString(), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            value,
            style = LedgerFigureValue.copy(fontSize = 16.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Renders only the anatomy shapes belonging to [muscleGroups], each half (front/back) cropped
 *  tight to a bounding box around just those shapes instead of the full-body viewBox -- so a
 *  session that only worked chest and triceps shows a compact chest+triceps cutout rather than a
 *  mostly-empty full silhouette. A half with no matching shapes is omitted entirely (not rendered
 *  as blank space) so e.g. an all-front-body session doesn't reserve dead width for an empty back
 *  canvas. With [intensities], the crop uses the same relative heat scale as the Progress tab;
 *  without it, [accentColor] is shaded per shape as a binary "in/out of the set" signal.
 *  [showNeutralContext] keeps context-only groups visible in the theme's neutral anatomy tone
 *  while [highlightGroups] alone retain the accent or heat intensity. [highlightStrengths] can
 *  soften supporting highlights without changing data-backed heat intensities. */
@Composable
fun CroppedMuscleDiagram(
    muscleGroups: Set<String>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    intensities: Map<String, Float> = emptyMap(),
    highlightGroups: Set<String> = muscleGroups,
    highlightStrengths: Map<String, Float> = emptyMap(),
    showNeutralContext: Boolean = false,
    emptyLabel: String = "Nothing yet",
    colorByRegion: Boolean = false,
) {
    // onSurface tint reads on both card fills; surfaceVariant sat too close to the raised (hero) card colour.
    val neutralColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val drawableGroups = remember(muscleGroups) { diagramGroupsForHeatmap(muscleGroups) }
    val drawableHighlightGroups = remember(highlightGroups) { diagramGroupsForHeatmap(highlightGroups) }
    // With colorByRegion each highlighted muscle takes its region's plate colour, shaded by sub-group.
    val hasBackMuscles = remember(drawableHighlightGroups) {
        drawableHighlightGroups.any { it in BACK_REGION_GROUPS }
    }
    val groupColors = if (colorByRegion) {
        MuscleGroup.entries.associate { group ->
            group.name to muscleGroupColor(group.name, hasBackMuscles)
        }
    } else {
        emptyMap()
    }
    val frontSpecs = remember(drawableGroups) {
        FRONT_BODY_PATHS.filter { it.muscleGroup != null && it.muscleGroup.name in drawableGroups }
    }
    val backSpecs = remember(drawableGroups) {
        BACK_BODY_PATHS.filter { it.muscleGroup != null && it.muscleGroup.name in drawableGroups }
    }
    if (frontSpecs.isEmpty() && backSpecs.isEmpty()) {
        Text(emptyLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
        return
    }

    // Height-capped by the caller (e.g. .heightIn(max = 148.dp)) -- each half sizes its own width
    // from that height via aspect ratio (matchHeightConstraintsFirst) rather than splitting the
    // full row width evenly, since an even split combined with a tall/narrow crop (e.g. calves)
    // was blowing past the row's height entirely: Compose doesn't clip a child that overflows its
    // parent's bounds, so it visually spilled into the sections below instead of shrinking.
    //
    // A session that only highlights a small region (e.g. one muscle group) has a narrow combined
    // aspect ratio, so rendering it at the full height cap left it tiny and floating in a mostly
    // empty row. Instead measure the available width up front and shrink the row's height so the
    // diagram's natural width actually fills it, down to a legibility floor.
    val frontAspect = remember(frontSpecs) { cropAspect(frontSpecs) }
    val backAspect = remember(backSpecs) { cropAspect(backSpecs) }
    val halfCount = listOfNotNull(frontAspect, backAspect).size
    val totalAspect = (frontAspect ?: 0f) + (backAspect ?: 0f)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val spacingPx = with(density) { Spacing.Medium.toPx() } * (halfCount - 1).coerceAtLeast(0)
        val availableWidthPx = with(density) { maxWidth.toPx() } - spacingPx
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val minHeightPx = with(density) { 64.dp.toPx() }
        val resolvedHeight = with(density) {
            if (totalAspect <= 0f || maxHeightPx <= 0f) {
                maxHeight
            } else {
                (availableWidthPx / totalAspect).coerceIn(minHeightPx, maxHeightPx).toDp()
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(resolvedHeight),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Medium, Alignment.CenterHorizontally),
        ) {
            if (frontSpecs.isNotEmpty()) {
                CroppedMuscleHalf(
                    specs = frontSpecs,
                    cachedShapes = CACHED_FRONT_SHAPES,
                    sourceViewBox = FRONT_BODY_VIEWBOX,
                    drawableGroups = drawableGroups,
                    highlightGroups = drawableHighlightGroups,
                    highlightStrengths = highlightStrengths,
                    showNeutralContext = showNeutralContext,
                    neutralColor = neutralColor,
                    accentColor = accentColor,
                    groupColors = groupColors,
                    intensities = intensities,
                    modifier = Modifier.fillMaxHeight(),
                )
            }
            if (backSpecs.isNotEmpty()) {
                CroppedMuscleHalf(
                    specs = backSpecs,
                    cachedShapes = CACHED_BACK_SHAPES,
                    sourceViewBox = BACK_BODY_VIEWBOX,
                    drawableGroups = drawableGroups,
                    highlightGroups = drawableHighlightGroups,
                    highlightStrengths = highlightStrengths,
                    showNeutralContext = showNeutralContext,
                    neutralColor = neutralColor,
                    accentColor = accentColor,
                    groupColors = groupColors,
                    intensities = intensities,
                    modifier = Modifier.fillMaxHeight(),
                )
            }
        }
    }
}

private fun cropAspect(specs: List<MusclePathSpec>): Float? {
    if (specs.isEmpty()) return null
    val box = muscleCropBounds(specs) ?: return null
    return ((box[2] - box[0]) / (box[3] - box[1])).coerceAtLeast(0.05f)
}

internal fun muscleCropBounds(specs: List<MusclePathSpec>, padding: Float = 20f): FloatArray? {
    if (specs.isEmpty()) return null
    return floatArrayOf(
        specs.minOf { it.bounds[0] } - padding,
        specs.minOf { it.bounds[1] } - padding,
        specs.maxOf { it.bounds[2] } + padding,
        specs.maxOf { it.bounds[3] } + padding,
    )
}

@Composable
private fun CroppedMuscleHalf(
    specs: List<MusclePathSpec>,
    cachedShapes: List<BuiltMuscleShape>,
    sourceViewBox: FloatArray,
    drawableGroups: Set<String>,
    highlightGroups: Set<String>,
    highlightStrengths: Map<String, Float>,
    showNeutralContext: Boolean,
    neutralColor: Color,
    accentColor: Color,
    groupColors: Map<String, Color>,
    intensities: Map<String, Float>,
    modifier: Modifier = Modifier,
) {
    val cropBox = remember(specs) { muscleCropBounds(specs) }

    if (cropBox == null) return

    val shapes = remember(cachedShapes, drawableGroups) {
        cachedShapes.filter { it.muscleGroup != null && it.muscleGroup.name in drawableGroups }
    }
    val seamColor = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF14181E) else Color(0xFFDDE2E8)
    val aspect = ((cropBox[2] - cropBox[0]) / (cropBox[3] - cropBox[1])).coerceAtLeast(0.05f)

    Canvas(modifier = modifier.aspectRatio(aspect, matchHeightConstraintsFirst = true)) {
        val scaleFactor = size.height / (cropBox[3] - cropBox[1])
        scale(scaleFactor, scaleFactor, pivot = Offset.Zero) {
            translate(left = sourceViewBox[0] - cropBox[0], top = sourceViewBox[1] - cropBox[1]) {
                shapes.forEach { shape ->
                    val isHighlighted = shape.muscleGroup?.name in highlightGroups
                    val intensity = shape.muscleGroup?.name?.let(intensities::get)
                    val color = when {
                        !isHighlighted && showNeutralContext -> neutralColor
                        !isHighlighted -> return@forEach
                        intensity != null && intensity > 0f && shape.muscleGroup?.name in groupColors ->
                            groupColors.getValue(shape.muscleGroup!!.name).copy(alpha = (0.4f + 0.6f * intensity).coerceIn(0.4f, 1f))
                        intensity != null && intensity > 0f ->
                            Color(heatColorRgb(intensity, shape.lightness))
                        else -> (shape.muscleGroup?.name?.let(groupColors::get) ?: accentColor).copy(
                            alpha = (
                                (0.55f + shape.lightness * 0.45f) *
                                    (shape.muscleGroup?.name?.let(highlightStrengths::get) ?: 1f)
                                ).coerceIn(0.35f, 1f),
                        )
                    }
                    drawPath(shape.path, color = color)
                    if (shape.muscleGroup != null) {
                        drawPath(shape.path, color = seamColor, style = MUSCLE_SEAM_STROKE)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatLegend(detailColor: Color, periodLabel: String, modifier: Modifier = Modifier) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gradientColors = remember { heatStopHexes().map(::hexToColor) }

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(detailColor))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Untrained · $periodLabel", style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text("Low", style = MaterialTheme.typography.labelSmall, color = labelColor)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(gradientColors)),
            )
            Text("High", style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
    }
}

/** Same heat-scale key used by the full Progress diagram, exposed for compact diagrams that
 *  appear elsewhere in the app. Keeping the key shared prevents the landing page from making
 *  the same colors mean something different from Progress. */
@Composable
fun MuscleHeatLegend(detailColor: Color, periodLabel: String, modifier: Modifier = Modifier) {
    HeatLegend(detailColor = detailColor, periodLabel = periodLabel, modifier = modifier)
}

private val MUSCLE_SEAM_STROKE = Stroke(width = 1.4f, join = StrokeJoin.Round)

/**
 * Returns whether the tapped muscle anchor is still visible within the diagram's clipped window bounds
 * and clear of the status bar / bottom keep-out band. When [tapOffsetInDiagram] is null (accessibility
 * action), checks the diagram's center point.
 */
internal fun isMusclePopupAnchorVisible(
    diagramPositionInWindow: IntOffset,
    diagramSize: IntSize,
    clippedBoundsInWindow: IntRect,
    tapOffsetInDiagram: IntOffset?,
    topInsetPx: Int = 0,
    bottomInsetPx: Int = 0,
    windowHeightPx: Int = Int.MAX_VALUE,
): Boolean {
    if (clippedBoundsInWindow.width <= 0 || clippedBoundsInWindow.height <= 0) return false
    val anchorX = diagramPositionInWindow.x + (tapOffsetInDiagram?.x ?: (diagramSize.width / 2))
    val anchorY = diagramPositionInWindow.y + (tapOffsetInDiagram?.y ?: (diagramSize.height / 2))
    val visibleTop = maxOf(clippedBoundsInWindow.top, topInsetPx)
    val visibleBottom = minOf(clippedBoundsInWindow.bottom, windowHeightPx - bottomInsetPx)
    if (visibleBottom <= visibleTop) return false
    return anchorX in clippedBoundsInWindow.left..clippedBoundsInWindow.right &&
        anchorY in visibleTop..visibleBottom
}

private val BACK_REGION_GROUPS = setOf(MuscleGroup.LATS.name, MuscleGroup.UPPER_BACK.name, MuscleGroup.LOWER_BACK.name, MuscleGroup.TRAPS.name)
