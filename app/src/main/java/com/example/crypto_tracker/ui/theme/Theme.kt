package com.example.crypto_tracker.ui.theme

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.example.crypto_tracker.data.preferences.ThemeMode

/** Wallpaper-derived (Monet) colors exist from Android 12 on. */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
val supportsDynamicColor: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * The app theme every screen is drawn with. Material 3 default typography and shapes; colors come from
 * the wallpaper when [dynamicColor] is on and the device supports it, otherwise from the fallback schemes.
 * A wallpaper change recreates the Activity, so the new colors are picked up here.
 *
 * @param themeMode Auto, Light, Dark or OLED, as picked in Settings.
 * @param dynamicColor Whether to follow the wallpaper colors.
 */
@Composable
fun CryptotrackerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val dark = themeMode.isDark(isSystemInDarkTheme())
    val context = LocalContext.current
    val base = when {
        dynamicColor && supportsDynamicColor ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> FallbackDarkColorScheme
        else -> FallbackLightColorScheme
    }

    MaterialTheme(
        colorScheme = if (themeMode == ThemeMode.OLED) base.toOled() else base,
        typography = Typography,
        content = content
    )
}
