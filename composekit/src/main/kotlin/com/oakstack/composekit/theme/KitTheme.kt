package com.oakstack.composekit.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

public enum class ThemeMode { System, Light, Dark }

/** What a user can choose. Save it with [ThemeStore]. */
@Immutable
public data class ThemePreferences(
    val seed: Color = Color(0xFF6750A4),
    val mode: ThemeMode = ThemeMode.System,
    /** Multiplies the font size set in the system, it does not replace it. */
    val fontScale: Float = 1f,
) {
    init {
        require(fontScale in FONT_SCALES) { "fontScale must be in $FONT_SCALES" }
    }

    public companion object {
        public val FONT_SCALES: ClosedFloatingPointRange<Float> = 0.85f..1.5f
    }
}

/** Material 3 with a complete color scheme made from one color. */
@Composable
public fun KitTheme(
    preferences: ThemePreferences = ThemePreferences(),
    typography: Typography = MaterialTheme.typography,
    content: @Composable () -> Unit,
) {
    val dark = when (preferences.mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val scheme = remember(preferences.seed, dark) { colorSchemeFrom(preferences.seed, dark) }
    val series = remember(preferences.seed, dark) { seriesColors(preferences.seed, dark) }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalSeriesColors provides series,
        LocalDensity provides Density(density.density, density.fontScale * preferences.fontScale),
    ) {
        MaterialTheme(scheme, typography = typography, content = content)
    }
}

/** Colors for the lines, bars and slices of charts, in the order in which they should be used. */
public val LocalSeriesColors: ProvidableCompositionLocal<List<Color>> =
    staticCompositionLocalOf { seriesColors(ThemePreferences().seed, dark = false) }

/** The tones are the ones of the Material 3 specification, the shades come from [Tones]. */
public fun colorSchemeFrom(seed: Color, dark: Boolean): ColorScheme {
    val primary = Tones.of(seed)
    val secondary = Tones.of(seed, { it * 0.35 })
    val tertiary = Tones.of(seed, { it * 0.6 }, turnDegrees = 60.0)
    val neutral = Tones.of(seed, { minOf(it * 0.06, 0.008) })
    val variant = Tones.of(seed, { minOf(it * 0.12, 0.016) })
    val error = Tones.of(Color(0xFFBA1A1A))
    val base = if (dark) {
        darkColorScheme(
            primary = primary.tone(80), onPrimary = primary.tone(20),
            primaryContainer = primary.tone(30), onPrimaryContainer = primary.tone(90),
            inversePrimary = primary.tone(40),
            secondary = secondary.tone(80), onSecondary = secondary.tone(20),
            secondaryContainer = secondary.tone(30), onSecondaryContainer = secondary.tone(90),
            tertiary = tertiary.tone(80), onTertiary = tertiary.tone(20),
            tertiaryContainer = tertiary.tone(30), onTertiaryContainer = tertiary.tone(90),
            error = error.tone(80), onError = error.tone(20),
            errorContainer = error.tone(30), onErrorContainer = error.tone(90),
            background = neutral.tone(6), onBackground = neutral.tone(90),
            surface = neutral.tone(6), onSurface = neutral.tone(90),
            surfaceVariant = variant.tone(30), onSurfaceVariant = variant.tone(80),
            surfaceTint = primary.tone(80),
            inverseSurface = neutral.tone(90), inverseOnSurface = neutral.tone(20),
            outline = variant.tone(60), outlineVariant = variant.tone(30),
            surfaceDim = neutral.tone(6), surfaceBright = neutral.tone(24),
            surfaceContainerLowest = neutral.tone(4), surfaceContainerLow = neutral.tone(10),
            surfaceContainer = neutral.tone(12), surfaceContainerHigh = neutral.tone(17),
            surfaceContainerHighest = neutral.tone(22),
        )
    } else {
        lightColorScheme(
            primary = primary.tone(40), onPrimary = primary.tone(100),
            primaryContainer = primary.tone(90), onPrimaryContainer = primary.tone(10),
            inversePrimary = primary.tone(80),
            secondary = secondary.tone(40), onSecondary = secondary.tone(100),
            secondaryContainer = secondary.tone(90), onSecondaryContainer = secondary.tone(10),
            tertiary = tertiary.tone(40), onTertiary = tertiary.tone(100),
            tertiaryContainer = tertiary.tone(90), onTertiaryContainer = tertiary.tone(10),
            error = error.tone(40), onError = error.tone(100),
            errorContainer = error.tone(90), onErrorContainer = error.tone(10),
            background = neutral.tone(98), onBackground = neutral.tone(10),
            surface = neutral.tone(98), onSurface = neutral.tone(10),
            surfaceVariant = variant.tone(90), onSurfaceVariant = variant.tone(30),
            surfaceTint = primary.tone(40),
            inverseSurface = neutral.tone(20), inverseOnSurface = neutral.tone(95),
            outline = variant.tone(50), outlineVariant = variant.tone(80),
            surfaceDim = neutral.tone(87), surfaceBright = neutral.tone(98),
            surfaceContainerLowest = neutral.tone(100), surfaceContainerLow = neutral.tone(96),
            surfaceContainer = neutral.tone(94), surfaceContainerHigh = neutral.tone(92),
            surfaceContainerHighest = neutral.tone(90),
        )
    }
    // "Fixed" colors are the same in light and dark. Left out, they would stay Material's violet.
    return base.copy(
        primaryFixed = primary.tone(90), primaryFixedDim = primary.tone(80),
        onPrimaryFixed = primary.tone(10), onPrimaryFixedVariant = primary.tone(30),
        secondaryFixed = secondary.tone(90), secondaryFixedDim = secondary.tone(80),
        onSecondaryFixed = secondary.tone(10), onSecondaryFixedVariant = secondary.tone(30),
        tertiaryFixed = tertiary.tone(90), tertiaryFixedDim = tertiary.tone(80),
        onTertiaryFixed = tertiary.tone(10), onTertiaryFixedVariant = tertiary.tone(30),
    )
}

/**
 * Neighbours differ in hue and in lightness, so they can also be told apart in gray or by people who
 * do not see red and green. Every one has a contrast of at least 3:1 to the background.
 */
internal fun seriesColors(seed: Color, dark: Boolean): List<Color> {
    val tones = if (dark) listOf(80, 62) else listOf(35, 55)
    return List(6) { i ->
        Tones.of(seed, { it.coerceIn(0.10, 0.16) }, turnDegrees = i * 137.5).tone(tones[i % 2])
    }
}
