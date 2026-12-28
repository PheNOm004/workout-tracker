package com.lsing.timego.ui.common

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.lsing.timego.ui.theme.EyebrowStyle
import com.lsing.timego.ui.theme.G2RoundedCornerShape
import com.lsing.timego.ui.theme.LocalTimeGoPalette
import com.lsing.timego.ui.theme.Spacing

private val SheetCornerRadius = 28.dp
private val SheetShape = G2RoundedCornerShape(topStart = SheetCornerRadius, topEnd = SheetCornerRadius)
// Matches G2RoundedCornerShape's P factor so the top rim stops where the corner meets the side edge.
private const val SheetG2CornerSpanFactor = 1.528665f

/**
 * Blurs the app behind the surrounding dialog or sheet window (Android 12+; the system ignores it where
 * cross-window blur is off, leaving just the scrim). A sheet is its own window, so the in-app backdrop
 * blur used by the dock cannot reach it; the window-level blur is how it gets the same frosted depth.
 */
@Composable
fun BlurBehindWindow(radius: Dp = GlassBlurRadius) {
    val view = LocalView.current
    val radiusPx = with(LocalDensity.current) { radius.roundToPx() }
    SideEffect {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@SideEffect
        val window = (view as? DialogWindowProvider ?: view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        if (window.attributes.blurBehindRadius != radiusPx) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.also { it.blurBehindRadius = radiusPx }
        }
    }
}

/**
 * The app's modal bottom sheet: an opaque raised surface over a dimmed (and, where supported, blurred) app, offset
 * below the status bar so the content scrolls and clips at the sheet's own edge, with a rounded top and the standard drag handle. Always opens fully expanded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeGoBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    eyebrow: String? = null,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalTimeGoPalette.current
    val hairline = palette.hairline
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = Modifier.statusBarsPadding(),
        containerColor = palette.raised,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = palette.scrim,
        shape = SheetShape,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        drawContent()
                        val strokePx = 1.dp.toPx()
                        val topRimBottom = SheetCornerRadius.toPx() * SheetG2CornerSpanFactor
                        val rimSize = Size(size.width, maxOf(size.height, topRimBottom + strokePx))
                        val outline = SheetShape.createOutline(rimSize, layoutDirection, this)
                        if (outline is Outline.Generic) {
                            clipRect(left = 0f, top = 0f, right = size.width, bottom = topRimBottom) {
                                drawPath(
                                    path = outline.path,
                                    color = hairline,
                                    style = Stroke(width = strokePx),
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
        },
    ) {
        BlurBehindWindow()
        if (eyebrow != null || title != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.Large)
                    .padding(bottom = Spacing.Small),
            ) {
                if (eyebrow != null) {
                    Text(
                        text = eyebrow.uppercase(),
                        style = EyebrowStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = if (eyebrow != null) 2.dp else 0.dp),
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = hairline)
        }
        content()
    }
}
