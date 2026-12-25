package com.oakstack.composekit.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Remembers the [ThemePreferences] of every user of the app on this device. Who has not chosen anything
 * yet gets [default], the colors of the brand.
 */
public class ThemeStore(context: Context, private val default: ThemePreferences = ThemePreferences()) {
    private val file: SharedPreferences =
        context.applicationContext.getSharedPreferences("composekit_theme", Context.MODE_PRIVATE)

    /** Unreadable values, for example from another version of the app, count as not set. */
    public fun load(userId: String): ThemePreferences {
        val parts = file.getString(userId, null)?.split('|') ?: return default
        return ThemePreferences(
            seed = parts.getOrNull(0)?.toLongOrNull(16)?.let { Color(it) } ?: default.seed,
            mode = ThemeMode.entries.find { it.key == parts.getOrNull(1) } ?: default.mode,
            fontScale = parts.getOrNull(2)?.toFloatOrNull()?.takeIf { it in ThemePreferences.FONT_SCALES }
                ?: default.fontScale,
        )
    }

    public fun save(userId: String, preferences: ThemePreferences) {
        // One value for all three: a reader never sees the new color with the old mode.
        val value = listOf(
            "%08x".format(preferences.seed.toArgb()),
            preferences.mode.key,
            preferences.fontScale.toString(),
        ).joinToString("|")
        file.edit().putString(userId, value).apply()
    }

    /** The current value, then every change. */
    public fun watch(userId: String): Flow<ThemePreferences> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (changed == userId || changed == null) trySend(load(userId))
        }
        file.registerOnSharedPreferenceChangeListener(listener)
        send(load(userId))
        awaitClose { file.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().distinctUntilChanged()

    private val ThemeMode.key
        get() = when (this) {
            ThemeMode.System -> "system"
            ThemeMode.Light -> "light"
            ThemeMode.Dark -> "dark"
        }
}
