package com.oakstack.composekit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.oakstack.composekit.theme.KitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SwipeAndSkeletonTest {
    /** The switch "remove animations" in the system arrives here as 0. */
    private val motion = object : MotionDurationScale {
        override var scaleFactor = 1f
    }

    @get:Rule
    val screen = createAndroidComposeRule<ComponentActivity>(motion)

    private val done = mutableListOf<String>()
    private val group = RevealGroup()

    private fun showTwoRows(direction: LayoutDirection = LayoutDirection.Ltr) = screen.setContent {
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            Column(Modifier.testTag("window").background(Color.Blue).padding(horizontal = 40.dp)) {
                for (row in listOf("A", "B")) {
                    val actions = listOf("Archive", "Delete").map { name ->
                        RevealAction("$name $row", Color.Red, Color.White) { done += "$name $row" }
                    }
                    SwipeToReveal(actions, Modifier.testTag(row), group) {
                        Text("Row $row", Modifier.fillMaxWidth().height(56.dp).background(Color.White))
                    }
                }
            }
        }
    }

    private fun button(name: String) = screen.onNodeWithText(name)

    @Test
    fun `the buttons exist only while the row is open`() {
        showTwoRows()
        button("Delete A").assertDoesNotExist()
        screen.onNodeWithTag("A").performTouchInput { swipeLeft() }
        button("Delete A").performClick()
        screen.waitForIdle()
        assertEquals(listOf("Delete A"), done)
        button("Delete A").assertDoesNotExist()
    }

    @Test
    fun `opening a row closes the other one`() {
        showTwoRows()
        screen.onNodeWithTag("A").performTouchInput { swipeLeft() }
        button("Delete A").assertExists()
        screen.onNodeWithTag("B").performTouchInput { swipeLeft() }
        screen.waitForIdle()
        button("Delete B").assertExists()
        button("Delete A").assertDoesNotExist()
        screen.onNodeWithTag("A").performTouchInput { swipeLeft() }
        screen.waitForIdle()
        button("Delete A").assertExists()
        button("Delete B").assertDoesNotExist()
    }

    @Test
    fun `a row that was caught by the finger while it closed still closes for the next one`() {
        showTwoRows()
        val a = screen.onNodeWithTag("A")
        a.performTouchInput { swipeLeft() }
        screen.mainClock.autoAdvance = false
        screen.runOnUiThread { group.close() }
        screen.mainClock.advanceTimeBy(80)
        a.performTouchInput { down(centerLeft); moveBy(Offset(-width / 2f, 0f)) }
        screen.mainClock.advanceTimeBy(80)
        a.performTouchInput { up() }
        screen.mainClock.autoAdvance = true
        button("Delete A").assertExists()

        screen.onNodeWithTag("B").performTouchInput { swipeLeft() }
        button("Delete B").assertExists()
        button("Delete A").assertDoesNotExist()
    }

    @Test
    fun `an open row does not reach out of its frame`() {
        showTwoRows()
        screen.onNodeWithTag("A").performTouchInput { swipeLeft() }
        button("Delete A").assertExists()
        val whole = screen.pictureOf("window")
        val row = screen.onNodeWithTag("A").fetchSemanticsNode().boundsInWindow
        assertEquals(Color.White, whole[row.left.toInt() + 2, row.top.toInt() + 2])
        assertEquals(Color.Blue, whole[row.left.toInt() - 3, row.top.toInt() + 2])
    }

    @Test
    fun `a short movement does not open it and from right to left it is mirrored`() {
        showTwoRows(LayoutDirection.Rtl)
        screen.onNodeWithTag("A").performTouchInput { swipeLeft() }
        button("Delete A").assertDoesNotExist()
        screen.onNodeWithTag("A").performTouchInput { swipeRight(startX = 0f, endX = 40f, durationMillis = 1000) }
        screen.waitForIdle()
        button("Delete A").assertDoesNotExist()
        screen.onNodeWithTag("A").performTouchInput { swipeRight() }
        button("Delete A").assertExists()
    }

    @Test
    fun `a screen reader reaches the actions without swiping`() {
        showTwoRows()
        val actions = screen.onNodeWithText("Row A").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Archive A", "Delete A"), actions.map { it.label })
        screen.runOnIdle { actions[0].action() }
        assertEquals(listOf("Archive A"), done)
    }

    @Test
    fun `a skeleton hides the sample text from the eye and from the screen reader`() {
        var loading by mutableStateOf(true)
        screen.setContent {
            KitTheme {
                Box(Modifier.size(100.dp).background(Color.White).testTag("box")) {
                    Text("Sample", Modifier.skeleton(loading, CircleShape).size(100.dp).background(Color.Red))
                }
            }
        }
        screen.onNodeWithText("Sample").assertDoesNotExist()
        screen.onNodeWithContentDescription("Loading").assertExists()
        fun red() = screen.pictureOf("box").let { it[it.width / 2, it.height * 3 / 4] == Color.Red }
        assertEquals(false, red())
        loading = false
        screen.onNodeWithText("Sample").assertExists()
        assertEquals(true, red())
    }

    /** Colors at one place of a placeholder during one passage of the light. */
    private fun colorsInTime(): Set<Color> {
        screen.mainClock.autoAdvance = false
        screen.setContent {
            KitTheme { Box(Modifier.testTag("box")) { Box(Modifier.skeleton(loading = true).size(100.dp)) } }
        }
        return (0..16).map {
            screen.mainClock.advanceTimeBy(100)
            screen.pictureOf("box").let { it[it.width / 2, it.height / 2] }
        }.toSet()
    }

    @Test
    fun `the light moves`() = assertTrue(colorsInTime().size > 2)

    @Test
    fun `the light stands still when animations are switched off`() {
        motion.scaleFactor = 0f
        assertEquals(1, colorsInTime().size)
    }

    @Test
    fun `the light crosses the window from outside to outside`() {
        assertEquals(-180f, sweepPosition(0f, windowWidth = 400f, band = 180f), 0f)
        assertEquals(400f, sweepPosition(1f, windowWidth = 400f, band = 180f), 0f)
        assertEquals("the same frame gives the same place", sweepProgress(10_000), sweepProgress(10_000 + 1600), 0f)
        assertNotEquals(sweepProgress(10_000), sweepProgress(10_100))
        // Days of uptime must not cost precision: two frames still differ.
        assertTrue(sweepProgress(90L * 24 * 3600 * 1000 + 16) > sweepProgress(90L * 24 * 3600 * 1000))
    }
}
