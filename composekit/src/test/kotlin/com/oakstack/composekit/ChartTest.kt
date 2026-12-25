package com.oakstack.composekit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.oakstack.composekit.charts.BarChart
import com.oakstack.composekit.charts.DonutChart
import com.oakstack.composekit.charts.LineChart
import com.oakstack.composekit.charts.Scale
import com.oakstack.composekit.charts.Series
import com.oakstack.composekit.charts.Slice
import com.oakstack.composekit.charts.decimalsFor
import com.oakstack.composekit.charts.labelStep
import com.oakstack.composekit.charts.percentages
import com.oakstack.composekit.charts.unbroken
import com.oakstack.composekit.theme.LocalSeriesColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class ChartTest {
    @get:Rule
    val screen = createAndroidComposeRule<ComponentActivity>()

    private fun ticks(vararg values: Float, fromZero: Boolean = false) =
        Scale.around(values.asList(), fromZero).ticks.map { it.toFloat() }

    @Test
    fun `the axis has round numbers around the values`() {
        assertEquals(listOf(0f, 20f, 40f, 60f, 80f), ticks(3f, 78f))
        assertEquals(listOf(94f, 96f, 98f, 100f, 102f), ticks(95f, 101f))
        assertEquals(listOf(0f, 50f, 100f, 150f), ticks(95f, 101f, fromZero = true))
        assertEquals(listOf(-10f, -5f, 0f, 5f), ticks(-7f, 4f, fromZero = true))
        assertEquals(listOf(-10f, -5f, 0f), ticks(-9f, -8f, fromZero = true).filter { it % 5 == 0f })
        assertEquals(listOf(0f, 0.001f, 0.002f, 0.003f), ticks(0.0002f, 0.0029f))
    }

    @Test
    fun `any values fit on their axis, with few ticks`() {
        val random = Random(1)
        repeat(5000) {
            val size = Math.pow(10.0, random.nextDouble(-4.0, 6.0)).toFloat()
            val values = List(random.nextInt(1, 9)) { (random.nextFloat() - 0.3f) * size }
            for (fromZero in listOf(false, true)) {
                val scale = Scale.around(values, fromZero)
                assertTrue("$values", values.all { scale.position(it) in -0.001f..1.001f })
                assertTrue("$values: ${scale.ticks}", scale.ticks.size in 2..7)
                if (fromZero) assertTrue("$values: ${scale.ticks}", 0.0 in scale.ticks)
            }
        }
    }

    @Test
    fun `no values, zeros and equal values do not break the axis`() {
        for (values in listOf(floatArrayOf(), floatArrayOf(0f), floatArrayOf(5f, 5f), floatArrayOf(-5f), floatArrayOf(Float.NaN))) {
            for (fromZero in listOf(false, true)) {
                val axis = ticks(*values, fromZero = fromZero)
                assertTrue("${values.toList()}: $axis", axis.size >= 2 && axis.all { it.isFinite() })
            }
        }
    }

    @Test
    fun `small helpers`() {
        assertEquals(listOf(1..2, 4..4), unbroken(listOf(null, 1f, 2f, Float.NaN, 3f, null)))
        assertEquals(listOf(34, 33, 33), percentages(listOf(1f, 1f, 1f)))
        assertEquals(listOf(0, 0), percentages(listOf(0f, 0f)))
        assertEquals(100, percentages(listOf(12.5f, 12.5f, 25.4f, 49.6f)).sum())
        assertEquals(3, labelStep(count = 30, widest = 40, available = 400))
        assertEquals(1, labelStep(count = 3, widest = 40, available = 400))
        assertEquals(listOf(2, 2, 2, 4), listOf(12.34f, 0f, 0.5f, 0.004f).map(::decimalsFor))
    }

    private val week = listOf("Mon", "Tue", "Wed")

    @Test
    fun `a missing value leaves a hole in the line`() {
        screen.setContent {
            CompositionLocalProvider(LocalSeriesColors provides listOf(Color.Red)) {
                LineChart(
                    listOf("a", "b", "c", "d"),
                    listOf(Series("s", listOf(10f, 10f, null, 10f))),
                    Modifier.width(300.dp).background(Color.White).testTag("chart"),
                )
            }
        }
        val picture = screen.pictureOf("chart")
        val red = (0 until picture.width).filter { x ->
            (0 until picture.height).any { y -> picture[x, y].let { it.red > 0.9f && it.green < 0.2f && it.blue < 0.2f } }
        }
        val holes = red.zipWithNext { a, b -> b - a }.filter { it > 1 }
        assertEquals("one hole: $red", 1, holes.size)
        assertTrue("about two of four steps wide: $holes of ${picture.width}", holes.single() > picture.width / 3)
    }

    @Test
    fun `the length of a bar is in proportion to its value`() {
        screen.setContent {
            CompositionLocalProvider(LocalSeriesColors provides listOf(Color.Red)) {
                BarChart(listOf("a", "b"), listOf(Series("s", listOf(90f, 99f))), Modifier.width(300.dp).background(Color.White).testTag("chart"))
            }
        }
        val picture = screen.pictureOf("chart")
        val lengths = listOf("a: 90", "b: 99").map { strip ->
            val x = screen.onNodeWithContentDescription(strip).fetchSemanticsNode().boundsInRoot.center.x.toInt()
            (0 until picture.height).count { y -> picture[x, y].let { it.red > 0.9f && it.green < 0.1f } }
        }
        assertEquals("lengths $lengths", 90f / 99f, lengths[0] / lengths[1].toFloat(), 0.03f)
    }

    @Test
    fun `every value can be read by a screen reader and shown by a tap`() {
        screen.setContent {
            BarChart(week, listOf(Series("Cups", listOf(3f, null, -1.5f)), Series("Cakes", listOf(1f, 2f, 1200f))), format = { "<$it>" })
        }
        screen.onNodeWithContentDescription("Tue: Cups no value, Cakes <2.0>").assertExists()
        screen.onNodeWithContentDescription("Wed: Cups <-1.5>, Cakes <1200.0>").performClick()
        screen.onNodeWithText("Wed: Cups <-1.5>, Cakes <1200.0>").assertExists()
    }

    @Test
    fun `values close to each other are not all written the same`() {
        screen.setContent { LineChart(week, listOf(Series("EUR in USD", listOf(1.0812f, 1.0831f, 1.0824f)))) }
        for (text in listOf("Mon: 1.0812", "Tue: 1.0831", "Wed: 1.0824")) screen.onNodeWithContentDescription(text).assertExists()
    }

    @Test
    fun `strips and bars are both mirrored from right to left`() {
        screen.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalSeriesColors provides listOf(Color.Red),
            ) {
                BarChart(week, listOf(Series("s", listOf(10f, 0f, 0f))), Modifier.width(300.dp).background(Color.White).testTag("chart"))
            }
        }
        val strip = screen.onNodeWithContentDescription("Mon: 10").fetchSemanticsNode().boundsInRoot
        val picture = screen.pictureOf("chart")
        val y = strip.center.y.toInt()
        assertTrue(strip.left > picture.width / 2)
        assertTrue("the bar of Monday is under its strip", picture[strip.center.x.toInt(), y].let { it.red > 0.9f && it.green < 0.1f })
        val besideThePlot = (strip.right.toInt() + 1 until picture.width).flatMap { x -> (0 until picture.height).map { picture[x, it] } }
        assertTrue("the numbers of the axis stand on the right", besideThePlot.any { it != Color.White })
    }

    @Test
    fun `slices follow each other clockwise from the top`() {
        screen.setContent {
            CompositionLocalProvider(LocalSeriesColors provides listOf(Color.Red, Color.Blue, Color.Green)) {
                DonutChart(listOf(Slice("a", 2f), Slice("b", 1f), Slice("c", 1f)), Modifier.testTag("donut"))
            }
        }
        val picture = screen.pictureOf("donut")
        val diameter = picture.height
        fun ring(x: Double, y: Double) = picture[(x * diameter).toInt(), (y * diameter).toInt()]
        assertEquals(listOf(Color.Red, Color.Red), listOf(ring(0.79, 0.21), ring(0.79, 0.79)))
        assertEquals(listOf(Color.Blue, Color.Green), listOf(ring(0.21, 0.79), ring(0.21, 0.21)))
    }

    @Test
    fun `charts without data can be drawn`() {
        screen.setContent {
            Column(Modifier.testTag("all")) {
                LineChart(emptyList(), emptyList())
                BarChart(emptyList(), listOf(Series("s", emptyList())))
                DonutChart(emptyList())
                DonutChart(listOf(Slice("none", 0f)))
            }
        }
        screen.pictureOf("all")
        screen.onNodeWithText("none  0  (0 %)").assertExists()
    }
}
