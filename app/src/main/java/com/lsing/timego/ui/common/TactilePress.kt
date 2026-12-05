package com.lsing.timego.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch

/**
 * Zero-recomposition RenderNode tactile press feedback: animates hardware layer scale directly
 * from a [Modifier.Node] without slot-table state or remeasurement.
 * Automatically releases if a parent scroll container consumes the pointer gesture.
 */
fun Modifier.tactilePress(pressedScale: Float = 0.96f): Modifier =
    this.then(TactilePressElement(pressedScale))

@Suppress("UNUSED_PARAMETER")
fun Modifier.tactilePress(
    interactionSource: androidx.compose.foundation.interaction.InteractionSource,
    pressedScale: Float = 0.96f,
): Modifier = tactilePress(pressedScale)

private data class TactilePressElement(
    val pressedScale: Float,
) : ModifierNodeElement<TactilePressNode>() {
    override fun create(): TactilePressNode = TactilePressNode(pressedScale)

    override fun update(node: TactilePressNode) {
        node.pressedScale = pressedScale
    }
}

private class TactilePressNode(
    var pressedScale: Float,
) : Modifier.Node(), PointerInputModifierNode, LayoutModifierNode {
    private val scale = Animatable(1f)
    private var isPressed = false

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scale.value
                scaleX = s
                scaleY = s
            }
        }
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass != PointerEventPass.Main) return
        val changes = pointerEvent.changes
        val anyDown = changes.any { it.pressed }
        val movedAndConsumed = changes.any { it.positionChanged() && it.isConsumed }

        if (anyDown && !movedAndConsumed && !isPressed) {
            isPressed = true
            coroutineScope.launch {
                scale.animateTo(
                    targetValue = pressedScale,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                )
            }
        } else if ((!anyDown || movedAndConsumed) && isPressed) {
            isPressed = false
            coroutineScope.launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                )
            }
        }
    }

    override fun onCancelPointerInput() {
        if (isPressed) {
            isPressed = false
            coroutineScope.launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                )
            }
        }
    }

    override fun onDetach() {
        isPressed = false
    }
}
