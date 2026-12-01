package com.example.crypto_tracker.data.preferences

import android.content.Context
import com.example.crypto_tracker.config.AppConfig

/**
 * Appearance modes, in the order they are shown in Settings.
 */
enum class ThemeMode {
    SYSTEM, // Auto: follows the system light/dark preference
    LIGHT,
    DARK,
    OLED;   // Dark with a true black background

    /** Whether this mode draws dark, given the current system preference. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK, OLED -> true
    }

    companion object {
        /** Maps a stored name to a mode; a missing or unknown value means [SYSTEM]. */
        fun fromStored(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/** Contract for persisting the user's appearance choices. */
interface ThemeStore {
    fun getThemeMode(): ThemeMode
    fun setThemeMode(mode: ThemeMode)

    /** Whether colors follow the wallpaper (only has an effect on Android 12+). */
    fun getDynamicColor(): Boolean
    fun setDynamicColor(enabled: Boolean)
}

/** [ThemeStore] backed by SharedPreferences. */
class ThemePreferences(context: Context) : ThemeStore {
    private val prefs = context.getSharedPreferences(AppConfig.Storage.PREF_NAME_THEME, Context.MODE_PRIVATE)

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    }

    /**
     * Retrieves the saved theme mode. Defaults to [ThemeMode.SYSTEM].
     */
    override fun getThemeMode(): ThemeMode = ThemeMode.fromStored(prefs.getString(KEY_THEME_MODE, null))

    /**
     * Saves the selected theme mode.
     */
    override fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    override fun getDynamicColor(): Boolean = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)

    override fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }
}
