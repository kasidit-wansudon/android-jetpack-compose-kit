package com.oakstack.composekit.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.oakstack.composekit.theme.LocalSeriesColors
import java.text.NumberFormat
import kotlin.math.abs

/** One value per label of the chart; null where nothing was measured. */
@Immutable
public data class Series(val name: String, val values: List<Float?>)

@Immutable
public data class Slice(val name: String, val value: Float)

/**
 * The axis does not have to begin at zero here: a line shows change, not size. Without [format], numbers
 * get as many decimals as it takes to tell the marks of the axis apart.
 */
@Composable
public fun LineChart(
    labels: List<String>,
    series: List<Series>,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
    format: ((Float) -> String)? = null,
) {
    CategoryChart(labels, series, modifier, height, format, fromZero = false) { scale, colors, selected ->
        series.forEachIndexed { index, line ->
            val color = colors[index % colors.size]
            fun point(i: Int) = Offset(centerOf(i, labels.size), size.height * (1 - scale.position(line.values[i]!!)))
            for (run in unbroken(line.values)) {
                // A value without neighbours has no line, only its dot.
                if (run.first == run.last) drawCircle(color, 3.dp.toPx(), point(run.first))
                val path = Path().apply {
                    run.forEach { i -> point(i).let { if (i == run.first) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                }
                drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            if (line.values.getOrNull(selected)?.isFinite() == true) drawCircle(color, 5.dp.toPx(), point(selected))
        }
    }
}

/** Bars begin at zero; negative values hang below it. */
@Composable
public fun BarChart(
    labels: List<String>,
    series: List<Series>,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
    format: ((Float) -> String)? = null,
) {
    CategoryChart(labels, series, modifier, height, format, fromZero = true) { scale, colors, selected ->
        val zero = size.height * (1 - scale.position(0f))
        val group = size.width / labels.size * 0.7f
        val bar = group / series.size
        for (i in labels.indices) series.forEachIndexed { index, bars ->
            val value = bars.values[i]?.takeIf { it.isFinite() } ?: return@forEachIndexed
            val end = size.height * (1 - scale.position(value))
            val position = if (layoutDirection == LayoutDirection.Rtl) series.lastIndex - index else index
            drawRoundRect(
                color = colors[index % colors.size].copy(alpha = if (selected < 0 || selected == i) 1f else 0.4f),
                topLeft = Offset(centerOf(i, labels.size) - group / 2 + position * bar, minOf(zero, end)),
                size = Size((bar - 1.dp.toPx()).coerceAtLeast(1f), abs(end - zero)),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

/**
 * Axis, labels, legend and selection. Over every label lies an invisible strip that can be tapped and
 * that a screen reader finds under the name and the values it stands for.
 */
@Composable
private fun CategoryChart(
    labels: List<String>,
    series: List<Series>,
    modifier: Modifier,
    height: Dp,
    ownFormat: ((Float) -> String)?,
    fromZero: Boolean,
    plot: DrawScope.(scale: Scale, colors: List<Color>, selected: Int) -> Unit,
) {
    for (line in series) {
        require(line.values.size == labels.size) { "${line.name} has ${line.values.size} values for ${labels.size} labels" }
    }
    val scale = remember(series, fromZero) { Scale.around(series.flatMap { it.values.filterNotNull() }, fromZero) }
    val format = ownFormat ?: rememberNumberFormat(scale.decimals)
    val colors = LocalSeriesColors.current
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val textStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val tickTexts = remember(scale, format, textStyle) { scale.ticks.map { measurer.measure(format(it.toFloat()), textStyle) } }
    val labelTexts = remember(labels, textStyle) { labels.map { measurer.measure(it, textStyle, maxLines = 1) } }
    var selected by rememberSaveable(labels) { mutableIntStateOf(-1) }

    fun valuesAt(i: Int) = series.joinToString { line ->
        val value = line.values[i]?.takeIf { it.isFinite() }?.let(format) ?: "no value"
        if (series.size == 1) value else "${line.name} $value"
    }

    Column(modifier) {
        Text(
            if (selected in labels.indices) "${labels[selected]}: ${valuesAt(selected)}" else "",
            style = MaterialTheme.typography.labelMedium,
        )
        val density = LocalDensity.current
        val gutter = with(density) { (tickTexts.maxOfOrNull { it.size.width } ?: 0).toDp() } + 8.dp
        val foot = with(density) { (labelTexts.maxOfOrNull { it.size.height } ?: 0).toDp() } + 4.dp
        val half = with(density) { ((tickTexts.firstOrNull()?.size?.height ?: 0) / 2).toDp() }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Box(Modifier.fillMaxWidth().height(height).padding(top = half)) {
            Canvas(Modifier.fillMaxSize().padding(start = gutter, bottom = foot)) {
                scale.ticks.forEachIndexed { i, tick ->
                    val y = size.height * (1 - scale.position(tick.toFloat()))
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), if (tick == 0.0) 1.5.dp.toPx() else 1f)
                    val text = tickTexts[i]
                    val x = if (rtl) size.width + 8.dp.toPx() else -8.dp.toPx() - text.size.width
                    drawText(text, topLeft = Offset(x, y - text.size.height / 2))
                }
                val step = labelStep(labels.size, (labelTexts.maxOfOrNull { it.size.width } ?: 0) + 6.dp.roundToPx(), size.width.toInt())
                for (i in labels.indices step step) {
                    val x = centerOf(i, labels.size) - labelTexts[i].size.width / 2f
                    drawText(labelTexts[i], topLeft = Offset(x, size.height + 4.dp.toPx()))
                }
                if (selected in labels.indices) {
                    val x = centerOf(selected, labels.size)
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
                plot(scale, colors, selected)
            }
            Row(Modifier.fillMaxSize().padding(start = gutter)) {
                labels.forEachIndexed { i, label ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected == i, interactionSource = null, indication = null) {
                                selected = if (selected == i) -1 else i
                            }
                            .semantics { contentDescription = "$label: ${valuesAt(i)}" },
                    )
                }
            }
        }
        if (series.size > 1) {
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                series.forEachIndexed { i, line -> LegendEntry(colors[i % colors.size], line.name) }
            }
        }
    }
}

/** A pie with a hole. The legend carries the numbers, because angles are hard to compare. */
@Composable
public fun DonutChart(
    slices: List<Slice>,
    modifier: Modifier = Modifier,
    diameter: Dp = 140.dp,
    format: (Float) -> String = rememberNumberFormat(),
) {
    require(slices.all { it.value.isFinite() && it.value >= 0f }) { "a slice cannot be negative" }
    val colors = LocalSeriesColors.current
    val percent = remember(slices) { percentages(slices.map { it.value }) }
    val empty = MaterialTheme.colorScheme.outlineVariant
    Row(modifier, Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
        Canvas(Modifier.size(diameter)) {
            val stroke = size.minDimension * 0.18f
            val ring = Rect(Offset.Zero, size).deflate(stroke / 2)
            val total = slices.sumOf { it.value.toDouble() }.toFloat()
            if (total <= 0f) drawArc(empty, 0f, 360f, false, ring.topLeft, ring.size, style = Stroke(stroke))
            var start = -90f
            slices.forEachIndexed { i, slice ->
                val sweep = if (total > 0f) slice.value / total * 360f else 0f
                // The gap is taken from the slice itself, but never more than the slice has.
                val gap = if (sweep < 360f) minOf(1.5f, sweep / 2) else 0f
                if (sweep > 0f) {
                    drawArc(colors[i % colors.size], start + gap / 2, sweep - gap, false, ring.topLeft, ring.size, style = Stroke(stroke))
                }
                start += sweep
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            slices.forEachIndexed { i, slice ->
                LegendEntry(colors[i % colors.size], "${slice.name}  ${format(slice.value)}  (${percent[i]} %)")
            }
        }
    }
}

@Composable
private fun LegendEntry(color: Color, text: String) =
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }

/** Numbers as people write them where the phone is set to live. */
@Composable
private fun rememberNumberFormat(decimals: Int = 2): (Float) -> String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, decimals) {
        val format = NumberFormat.getNumberInstance(locale)
        ({ value: Float ->
            format.maximumFractionDigits = maxOf(decimals, decimalsFor(value))
            format.format(value)
        })
    }
}

private fun DrawScope.centerOf(index: Int, count: Int): Float {
    val fromStart = size.width * (index + 0.5f) / count
    return if (layoutDirection == LayoutDirection.Rtl) size.width - fromStart else fromStart
}
