package com.oakstack.composekit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

public class RevealAction(
    public val label: String,
    public val background: Color,
    public val foreground: Color,
    public val onClick: () -> Unit,
)

/** Shared by the rows of a list, so that at most one of them is open. */
@Stable
public class RevealGroup {
    internal var open: Any? by mutableStateOf(null)

    /** For example when the list starts to scroll. */
    public fun close() {
        open = null
    }
}

@Composable
public fun rememberRevealGroup(): RevealGroup = remember { RevealGroup() }

private enum class Reveal { Closed, Open }

private val ACTION_WIDTH = 88.dp

/**
 * A row that slides aside, towards the start of the line, and shows [actions] behind its end.
 *
 * Whoever cannot swipe gets the same actions from the menu of the screen reader. While the row is
 * closed the buttons do not exist, so neither the keyboard nor a screen reader can land on them.
 */
@Composable
public fun SwipeToReveal(
    actions: List<RevealAction>,
    modifier: Modifier = Modifier,
    group: RevealGroup = rememberRevealGroup(),
    content: @Composable () -> Unit,
) {
    val state = remember { AnchoredDraggableState(Reveal.Closed) }
    val scope = rememberCoroutineScope()
    val me = remember { Any() }
    val density = LocalDensity.current
    val width = with(density) { (ACTION_WIDTH * actions.size).toPx() }
    SideEffect {
        state.updateAnchors(
            DraggableAnchors {
                Reveal.Closed at 0f
                if (width > 0f) Reveal.Open at -width
            },
        )
    }

    LaunchedEffect(group) {
        launch {
            snapshotFlow { state.targetValue }.drop(1).collect { target ->
                if (target == Reveal.Open) group.open = me else if (group.open === me) group.open = null
            }
        }
        snapshotFlow { group.open }.collect { open ->
            // In a coroutine of its own: a finger that catches the row cancels the animation, and would
            // end this collection with it.
            if (open !== me && state.targetValue == Reveal.Open) launch { state.animateTo(Reveal.Closed) }
        }
    }

    Box(modifier.clipToBounds()) {
        val showsActions by remember { derivedStateOf { state.offset < 0f } }
        if (showsActions) {
            Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
                for (action in actions) {
                    Box(
                        Modifier
                            .width(ACTION_WIDTH)
                            .fillMaxHeight()
                            .background(action.background)
                            .clickable(role = Role.Button) {
                                scope.launch { state.animateTo(Reveal.Closed) }
                                action.onClick()
                            },
                        contentAlignment = Alignment.Center,
                    ) { Text(action.label, color = action.foreground, maxLines = 1) }
                }
            }
        }
        Box(
            Modifier
                .offset { IntOffset(state.offset.takeUnless(Float::isNaN)?.roundToInt() ?: 0, 0) }
                .anchoredDraggable(state, Orientation.Horizontal)
                .semantics(mergeDescendants = true) {
                    customActions = actions.map { action ->
                        CustomAccessibilityAction(action.label) {
                            action.onClick()
                            true
                        }
                    }
                },
            propagateMinConstraints = true,
        ) { content() }
    }
}
