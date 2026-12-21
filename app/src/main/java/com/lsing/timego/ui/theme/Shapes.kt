package com.lsing.timego.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Continuous-curvature (G2) rounded rectangle matching the iOS/Figma ~60% corner smoothing curve.
 * Each corner uses a 3-segment cubic Bézier transition so straight edges flow into the corner arc
 * without the G1 curvature crease.
 */
class G2RoundedCornerShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
) : CornerBasedShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart,
) {
    constructor(size: Dp) : this(
        topStart = CornerSize(size),
        topEnd = CornerSize(size),
        bottomEnd = CornerSize(size),
        bottomStart = CornerSize(size),
    )

    constructor(
        topStart: Dp = 0.dp,
        topEnd: Dp = 0.dp,
        bottomEnd: Dp = 0.dp,
        bottomStart: Dp = 0.dp,
    ) : this(
        topStart = CornerSize(topStart),
        topEnd = CornerSize(topEnd),
        bottomEnd = CornerSize(bottomEnd),
        bottomStart = CornerSize(bottomStart),
    )

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        if (topStart + topEnd + bottomEnd + bottomStart == 0f) {
            return Outline.Rectangle(size.toRect())
        }
        val isLtr = layoutDirection == LayoutDirection.Ltr
        val tlRaw = if (isLtr) topStart else topEnd
        val trRaw = if (isLtr) topEnd else topStart
        val brRaw = if (isLtr) bottomEnd else bottomStart
        val blRaw = if (isLtr) bottomStart else bottomEnd

        val maxEdge = minOf(size.width * 0.5f, size.height * 0.5f)
        val maxR = maxEdge / P
        val tl = tlRaw.coerceIn(0f, maxR)
        val tr = trRaw.coerceIn(0f, maxR)
        val br = brRaw.coerceIn(0f, maxR)
        val bl = blRaw.coerceIn(0f, maxR)

        val w = size.width
        val h = size.height
        val path = Path().apply {
            // Start at top edge after top-left corner
            moveTo(tl * P, 0f)

            // Top edge -> Top-Right corner
            lineTo(w - tr * P, 0f)
            if (tr > 0f) {
                cubicTo(
                    w - tr * C1, 0f,
                    w - tr * C2, 0f,
                    w - tr * E1X, tr * E1Y,
                )
                cubicTo(
                    w - tr * M1X, tr * M1Y,
                    w - tr * M1Y, tr * M1X,
                    w - tr * E1Y, tr * E1X,
                )
                cubicTo(
                    w, tr * C2,
                    w, tr * C1,
                    w, tr * P,
                )
            }

            // Right edge -> Bottom-Right corner
            lineTo(w, h - br * P)
            if (br > 0f) {
                cubicTo(
                    w, h - br * C1,
                    w, h - br * C2,
                    w - br * E1Y, h - br * E1X,
                )
                cubicTo(
                    w - br * M1Y, h - br * M1X,
                    w - br * M1X, h - br * M1Y,
                    w - br * E1X, h - br * E1Y,
                )
                cubicTo(
                    w - br * C2, h,
                    w - br * C1, h,
                    w - br * P, h,
                )
            }

            // Bottom edge -> Bottom-Left corner
            lineTo(bl * P, h)
            if (bl > 0f) {
                cubicTo(
                    bl * C1, h,
                    bl * C2, h,
                    bl * E1X, h - bl * E1Y,
                )
                cubicTo(
                    bl * M1X, h - bl * M1Y,
                    bl * M1Y, h - bl * M1X,
                    bl * E1Y, h - bl * E1X,
                )
                cubicTo(
                    0f, h - bl * C2,
                    0f, h - bl * C1,
                    0f, h - bl * P,
                )
            }

            // Left edge -> Top-Left corner
            lineTo(0f, tl * P)
            if (tl > 0f) {
                cubicTo(
                    0f, tl * C1,
                    0f, tl * C2,
                    tl * E1Y, tl * E1X,
                )
                cubicTo(
                    tl * M1Y, tl * M1X,
                    tl * M1X, tl * M1Y,
                    tl * E1X, tl * E1Y,
                )
                cubicTo(
                    tl * C2, 0f,
                    tl * C1, 0f,
                    tl * P, 0f,
                )
            }

            close()
        }
        return Outline.Generic(path)
    }

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): G2RoundedCornerShape = G2RoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is G2RoundedCornerShape) return false
        return topStart == other.topStart &&
            topEnd == other.topEnd &&
            bottomEnd == other.bottomEnd &&
            bottomStart == other.bottomStart
    }

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        return result
    }

    override fun toString(): String =
        "G2RoundedCornerShape(topStart=$topStart, topEnd=$topEnd, bottomEnd=$bottomEnd, bottomStart=$bottomStart)"

    private companion object {
        const val P = 1.528665f
        const val C1 = 1.088493f
        const val C2 = 0.868407f
        const val E1X = 0.669935f
        const val E1Y = 0.065496f
        const val M1X = 0.372824f
        const val M1Y = 0.169060f
    }
}

// Large, friendly G2 continuous-curvature radii: chips and fields are small, cards and sheets are large.
val TimeGoShapes = Shapes(
    extraSmall = G2RoundedCornerShape(12.dp),
    small = G2RoundedCornerShape(12.dp),
    medium = G2RoundedCornerShape(16.dp),
    large = G2RoundedCornerShape(24.dp),
    extraLarge = G2RoundedCornerShape(28.dp),
)
