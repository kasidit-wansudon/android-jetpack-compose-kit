package com.oakstack.composekit

import android.app.Application
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.oakstack.composekit.theme.KitTheme
import com.oakstack.composekit.theme.ThemeMode
import com.oakstack.composekit.theme.ThemePreferences
import com.oakstack.composekit.theme.ThemeStore
import com.oakstack.composekit.theme.Tones
import com.oakstack.composekit.theme.colorSchemeFrom
import com.oakstack.composekit.theme.seriesColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private fun contrast(a: Color, b: Color): Float {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05f) / (dark + 0.05f)
}

@RunWith(RobolectricTestRunner::class)
class ThemeTest {
    @get:Rule
    val screen = createComposeRule()

    private val seeds = buildList {
        for (hue in 0 until 360 step 15) for (saturation in listOf(0.2f, 0.6f, 1f)) for (value in listOf(0.2f, 0.6f, 1f)) {
            add(Color.hsv(hue.toFloat(), saturation, value))
        }
        addAll(listOf(Color.Black, Color.White, Color.Gray))
    }

    private fun everyScheme(check: (name: String, ColorScheme, dark: Boolean) -> Unit) {
        for (seed in seeds) for (dark in listOf(false, true)) {
            check("seed %08x dark=$dark".format(seed.toArgb()), colorSchemeFrom(seed, dark), dark)
        }
    }

    @Test
    fun `text is readable with every seed color`() = everyScheme { name, scheme, _ ->
        with(scheme) {
            val pairs = mapOf(
                "primary" to (onPrimary to primary),
                "primaryContainer" to (onPrimaryContainer to primaryContainer),
                "primary as text" to (primary to surface),
                "secondary" to (onSecondary to secondary),
                "secondaryContainer" to (onSecondaryContainer to secondaryContainer),
                "tertiary" to (onTertiary to tertiary),
                "tertiaryContainer" to (onTertiaryContainer to tertiaryContainer),
                "error" to (onError to error),
                "errorContainer" to (onErrorContainer to errorContainer),
                "surface" to (onSurface to surface),
                "highest container" to (onSurface to surfaceContainerHighest),
                "variant on highest container" to (onSurfaceVariant to surfaceContainerHighest),
                "surfaceVariant" to (onSurfaceVariant to surfaceVariant),
                "inverse" to (inverseOnSurface to inverseSurface),
                "fixed" to (onPrimaryFixedVariant to primaryFixedDim),
            )
            for ((pair, colors) in pairs) {
                val found = contrast(colors.first, colors.second)
                assertTrue("$name, $pair: $found", found >= 4.5f)
            }
            assertTrue("$name, outline", contrast(outline, surface) >= 3f)
        }
    }

    @Test
    fun `chart colors stand out from the background and from their neighbour in gray`() = everyScheme { name, scheme, dark ->
        // The seed is lost in the scheme; its hue is what matters and that is kept by primary.
        val series = seriesColors(scheme.primary, dark)
        series.forEach { assertTrue("$name: ${contrast(it, scheme.surface)}", contrast(it, scheme.surface) >= 3f) }
        series.zipWithNext().forEach { (a, b) -> assertTrue("$name, neighbours", contrast(a, b) >= 1.5f) }
    }

    @Test
    fun `nothing of Material's violet is left`() {
        val defaults = mapOf(false to lightColorScheme(), true to darkColorScheme())
        for ((dark, default) in defaults) {
            val ours = colorSchemeFrom(Color(0xFF00695C), dark).roles()
            val left = default.roles().filter { (role, color) ->
                ours[role] == color && role != "scrim" && color != Color.White && color != Color.Black
            }
            assertEquals("dark=$dark", emptyMap<String, Color>(), left)
        }
    }

    /** All roles by reflection, so that one that Material adds later is not forgotten. */
    private fun ColorScheme.roles(): Map<String, Color> = ColorScheme::class.java.methods
        .filter { it.name.startsWith("get") && it.name.contains("-0d7_KjU") && it.parameterCount == 0 }
        .associate { it.name.substringAfter("get").substringBefore("-").replaceFirstChar(Char::lowercase) to Color((it.invoke(this) as Long).toULong()) }
        .also { check(it.size > 40) { "found only ${it.keys}" } }

    @Test
    fun `a tone has the asked lightness, also where the color has to be weakened`() {
        val blue = Tones.of(Color.Blue)
        var last = -1f
        for (tone in 0..100) {
            val luminance = blue.tone(tone).luminance()
            val expected = if (tone > 8) Math.pow((tone + 16) / 116.0, 3.0) else tone / 903.3
            assertEquals("tone $tone", expected.toFloat(), luminance, 0.006f)
            assertTrue(luminance > last)
            last = luminance
        }
        val light = blue.tone(90)
        assertTrue("still blue: $light", light.blue > light.red && light.blue > light.green)
        assertTrue("gray stays gray", Tones.of(Color.Gray).tone(40).let { maxOf(it.red, it.green, it.blue) - minOf(it.red, it.green, it.blue) } < 0.01f)
    }

    @Test
    fun `preferences are kept per user and broken ones are ignored`() {
        val app: Application = RuntimeEnvironment.getApplication()
        val mint = ThemePreferences(Color(0xFF00695C), ThemeMode.Dark, 1.25f)
        ThemeStore(app).save("somchai", mint)
        assertEquals(mint, ThemeStore(app).load("somchai"))
        assertEquals(ThemePreferences(), ThemeStore(app).load("malee"))
        assertEquals("the brand's own default", mint, ThemeStore(app, default = mint).load("malee"))

        val file = app.getSharedPreferences("composekit_theme", Context.MODE_PRIVATE)
        for (broken in listOf("", "|", "zz|blue|NaN", "||9.0", "ff00695c")) {
            file.edit().putString("malee", broken).commit()
            val loaded = ThemeStore(app).load("malee")
            assertEquals(broken, ThemePreferences().copy(seed = loaded.seed), loaded)
        }
    }

    @Test
    fun `a change is reported to whoever watches`() {
        val store = ThemeStore(RuntimeEnvironment.getApplication())
        val seen = mutableListOf<ThemeMode>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { store.watch("somchai").collect { seen += it.mode } }
        store.save("malee", ThemePreferences(mode = ThemeMode.Light))
        store.save("somchai", ThemePreferences(mode = ThemeMode.Dark))
        screen.waitForIdle()
        scope.cancel()
        assertEquals(listOf(ThemeMode.System, ThemeMode.Dark), seen)
    }

    @Test
    @Config(fontScale = 1.3f)
    fun `the font size of the user is multiplied with the one of the system`() {
        var scale = 0f
        screen.setContent { KitTheme(ThemePreferences(fontScale = 1.5f)) { scale = LocalDensity.current.fontScale } }
        screen.waitForIdle()
        assertEquals(1.95f, scale, 0.001f)
    }
}
