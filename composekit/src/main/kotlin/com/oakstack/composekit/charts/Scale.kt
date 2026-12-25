package com.oakstack.composekit.charts

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** The value axis: round numbers that enclose all values, and the decimals needed to write them. */
internal class Scale private constructor(val ticks: List<Double>, val decimals: Int) {
    val min get() = ticks.first()
    val max get() = ticks.last()

    /** 0 at the bottom of the chart, 1 at the top. */
    fun position(value: Float): Float = ((value - min) / (max - min)).toFloat()

    companion object {
        /**
         * Steps of 1, 2 or 5 times a power of ten, about [wanted] of them. [fromZero] is for bars, whose
         * length is only honest if it begins at zero.
         */
        fun around(values: List<Float>, fromZero: Boolean, wanted: Int = 4): Scale {
            val finite = values.filter { it.isFinite() }
            var low = (finite.minOrNull() ?: 0f).toDouble()
            var high = (finite.maxOrNull() ?: 0f).toDouble()
            if (fromZero) {
                low = minOf(low, 0.0)
                high = maxOf(high, 0.0)
            }
            if (low == high) { // One value, or all the same: leave room on the side where zero is not.
                val room = if (low == 0.0) 1.0 else abs(low) * 0.1
                if (!fromZero) low -= room
                high += room
            }
            val rough = (high - low) / wanted
            val power = 10.0.pow(floor(log10(rough)))
            val step = power * when {
                rough / power <= 1.0 -> 1
                rough / power <= 2.0 -> 2
                rough / power <= 5.0 -> 5
                else -> 10
            }
            // Counted in whole steps: adding them up would collect rounding errors, and zero would not be zero.
            val first = floor(low / step + 1e-9).toLong()
            val last = ceil(high / step - 1e-9).toLong()
            return Scale((first..last).map { it * step }, decimals = maxOf(2, -log10(power).roundToInt()))
        }
    }
}

/** Splits a line where a value is missing. A gap is not a zero and not a straight line to the next value. */
internal fun unbroken(values: List<Float?>): List<IntRange> = buildList {
    var start = -1
    for (i in 0..values.size) {
        val present = values.getOrNull(i)?.isFinite() == true
        if (present && start < 0) start = i
        if (!present && start >= 0) {
            add(start until i)
            start = -1
        }
    }
}

/** Every how many labels one can be written without touching the next. */
internal fun labelStep(count: Int, widest: Int, available: Int): Int =
    if (count == 0 || available <= 0) 1 else ceil(count * widest / available.toDouble()).toInt().coerceAtLeast(1)

/** Whole percentages that add up to 100: what rounding down loses goes to the largest remainders. */
internal fun percentages(values: List<Float>): List<Int> {
    val total = values.sumOf { it.toDouble() }
    if (total <= 0.0) return values.map { 0 }
    val exact = values.map { it * 100.0 / total }
    val rounded = exact.map { floor(it).toInt() }.toMutableList()
    val missing = 100 - rounded.sum()
    exact.indices.sortedByDescending { exact[it] - rounded[it] }.take(missing).forEach { rounded[it]++ }
    return rounded
}

/** Two decimals are enough for 12.34, but would turn 0.004 into nothing. */
internal fun decimalsFor(value: Float): Int {
    val size = abs(value)
    return if (size >= 1f || size == 0f || !size.isFinite()) 2 else 1 - floor(log10(size)).toInt()
}
