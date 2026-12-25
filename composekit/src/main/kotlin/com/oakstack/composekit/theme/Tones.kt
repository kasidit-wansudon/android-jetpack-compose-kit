package com.oakstack.composekit.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * All shades of one color. A shade is asked for by its tone, the lightness L* from 0 (black) to 100
 * (white). Two colors whose tones are 50 apart always have a contrast of at least 4.5:1, whatever
 * their hue is; that is what makes a scheme from any seed color readable.
 *
 * Hue and chroma are held in OKLCH, where a blue does not turn purple on the way to white.
 */
internal class Tones(private val hue: Double, private val chroma: Double) {
    /** The strongest color of this hue that has the asked lightness and exists on a screen. */
    fun tone(tone: Int): Color {
        require(tone in 0..100) { "a tone is between 0 and 100" }
        if (tone == 0) return Color.Black
        if (tone == 100) return Color.White
        val luminance = luminanceOf(tone)
        var low = 0.0
        var high = chroma
        shade(chroma, luminance)?.let { return it }
        repeat(STEPS) {
            val middle = (low + high) / 2
            if (shade(middle, luminance) != null) low = middle else high = middle
        }
        return checkNotNull(shade(low, luminance) ?: shade(0.0, luminance))
    }

    /** Null if no screen can show this chroma at this luminance. */
    private fun shade(chroma: Double, luminance: Double): Color? {
        val a = chroma * cos(hue)
        val b = chroma * sin(hue)
        var low = 0.0
        var high = 1.0
        repeat(STEPS) {
            val middle = (low + high) / 2
            if (linearRgb(middle, a, b).let(::luminanceOf) < luminance) low = middle else high = middle
        }
        val rgb = linearRgb((low + high) / 2, a, b)
        if (rgb.any { it < -TOLERANCE || it > 1 + TOLERANCE }) return null
        val (red, green, blue) = rgb.map { encode(it.coerceIn(0.0, 1.0)).toFloat() }
        return Color(red, green, blue)
    }

    companion object {
        private const val STEPS = 24
        private const val TOLERANCE = 0.0005

        fun of(color: Color, chroma: (Double) -> Double = { it }, turnDegrees: Double = 0.0): Tones {
            val red = decode(color.red.toDouble())
            val green = decode(color.green.toDouble())
            val blue = decode(color.blue.toDouble())
            val l = cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue)
            val m = cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue)
            val s = cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue)
            val a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
            val b = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
            return Tones(atan2(b, a) + turnDegrees * PI / 180, chroma(hypot(a, b)))
        }

        private fun linearRgb(lightness: Double, a: Double, b: Double): DoubleArray {
            val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
            val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
            val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
            return doubleArrayOf(
                4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
                -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
                -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s,
            )
        }

        private fun luminanceOf(rgb: DoubleArray) = 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]

        /** CIE L* to relative luminance. */
        private fun luminanceOf(tone: Int): Double =
            if (tone > 8) ((tone + 16) / 116.0).pow(3) else tone / 903.2962962

        private fun decode(value: Double) = if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)

        private fun encode(value: Double) = if (value <= 0.0031308) value * 12.92 else 1.055 * value.pow(1 / 2.4) - 0.055
    }
}
