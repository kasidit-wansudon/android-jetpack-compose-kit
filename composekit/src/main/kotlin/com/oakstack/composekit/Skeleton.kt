package com.oakstack.composekit

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Covers the content with a gray shape and a passing light while [loading]. Put it on the real layout
 * filled with sample text: the placeholder then has the size of what will appear.
 *
 * The light is one band across the whole window, not one per element, and it only redraws; nothing is
 * composed again while it moves. With animations switched off in the system it stands still.
 */
@Composable
public fun Modifier.skeleton(
    loading: Boolean,
    shape: Shape = RoundedCornerShape(6.dp),
    description: String = "Loading",
): Modifier = if (loading) {
    // The sample text must not be read out as if it were the content.
    clearAndSetSemantics { contentDescription = description }.then(
        SkeletonElement(
            base = MaterialTheme.colorScheme.surfaceContainerHighest,
            light = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = shape,
        ),
    )
} else {
    this
}

private data class SkeletonElement(val base: Color, val light: Color, val shape: Shape) :
    ModifierNodeElement<SkeletonNode>() {
    override fun create() = SkeletonNode(base, light, shape)

    override fun update(node: SkeletonNode) {
        node.base = base
        node.light = light
        node.shape = shape
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "skeleton"
    }
}

private class SkeletonNode(var base: Color, var light: Color, var shape: Shape) :
    Modifier.Node(), DrawModifierNode, LayoutAwareModifierNode {
    private var leftInWindow = 0f
    private var windowWidth = 0f
    private var progress = -1f

    override fun onAttach() {
        coroutineScope.launch {
            if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@launch
            while (isActive) {
                // The time of the frame is the same for everybody, that keeps all elements in step.
                progress = withInfiniteAnimationFrameMillis { sweepProgress(it) }
                invalidateDraw()
            }
        }
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        leftInWindow = coordinates.positionInWindow().x
        windowWidth = coordinates.findRootCoordinates().size.width.toFloat()
    }

    override fun ContentDrawScope.draw() {
        val outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(outline, base)
        if (progress < 0f) return
        val band = BAND.toPx()
        val start = sweepPosition(progress, windowWidth, band) - leftInWindow
        drawOutline(
            outline,
            Brush.linearGradient(
                listOf(Color.Transparent, light, Color.Transparent),
                start = Offset(start, 0f),
                end = Offset(start + band, band / 4),
            ),
        )
    }

    private companion object {
        val BAND = 180.dp
    }
}

private const val SWEEP_MILLIS = 1600L

internal fun sweepProgress(frameMillis: Long): Float = frameMillis.mod(SWEEP_MILLIS) / SWEEP_MILLIS.toFloat()

/** Left edge of the light in the window; it starts and ends out of sight. */
internal fun sweepPosition(progress: Float, windowWidth: Float, band: Float): Float = -band + progress * (windowWidth + band)
