package com.example.crypto_tracker.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.crypto_tracker.R
import com.example.crypto_tracker.notification.isBatteryOptimized
import com.example.crypto_tracker.notification.openBatterySettings
import com.example.crypto_tracker.notification.opensAppInfoForBattery
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.SwitchCard

/**
 * On while Android does not optimize the app's battery use, which is what the fixed notification needs. Only the user
 * can change it, in the system settings, so a tap opens them and the switch follows what was chosen there.
 */
@Composable
internal fun BatterySection() {
    val context = LocalContext.current
    var optimized by remember { mutableStateOf(isBatteryOptimized(context)) }
    LifecycleResumeEffect(Unit) {
        optimized = isBatteryOptimized(context)
        onPauseOrDispose {}
    }
    CardGroup {
        SwitchCard(
            icon = Icons.Outlined.BatterySaver,
            title = stringResource(R.string.battery_title),
            description = stringResource(
                when {
                    !optimized -> R.string.battery_unrestricted
                    opensAppInfoForBattery() -> R.string.battery_optimized_app_info
                    else -> R.string.battery_optimized
                }
            ),
            checked = !optimized,
            onCheckedChange = { openBatterySettings(context) },
            checkedIcon = Icons.Default.BatteryFull,
            uncheckedIcon = Icons.Outlined.BatteryAlert
        )
    }
}
