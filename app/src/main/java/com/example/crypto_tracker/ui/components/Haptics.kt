package com.example.crypto_tracker.ui.components

import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.VibratorManager
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import com.example.crypto_tracker.config.AppConfig

/**
 * What the user should feel, named after the action. [constant] is Android's own effect for it, which each maker
 * tunes for its motor and which falls back by itself on older versions.
 */
enum class Haptic(val constant: Int) {
    SWITCH_ON(HapticFeedbackConstantsCompat.TOGGLE_ON),
    SWITCH_OFF(HapticFeedbackConstantsCompat.TOGGLE_OFF),

    /** A card opens or closes: with a capable motor, a short swell or fall that follows the movement. */
    EXPAND(HapticFeedbackConstantsCompat.GESTURE_THRESHOLD_ACTIVATE),
    COLLAPSE(HapticFeedbackConstantsCompat.SEGMENT_TICK),

    /** Another option of a list became the chosen one. */
    SELECT(HapticFeedbackConstantsCompat.SEGMENT_TICK),

    /** Another screen; the lightest one, as it happens the most. */
    NAVIGATE(HapticFeedbackConstantsCompat.SEGMENT_FREQUENT_TICK),

    /** Something was created. */
    CONFIRM(HapticFeedbackConstantsCompat.CONFIRM),

    /** Something was deleted. */
    REMOVE(HapticFeedbackConstantsCompat.CONTEXT_CLICK),

    /** The app refused what was asked. */
    REJECT(HapticFeedbackConstantsCompat.REJECT)
}

/**
 * Plays [Haptic]s. Only for something the user just did, never for scrolling, refreshes or animations.
 *
 * The system has the last word: with touch feedback off in the phone's settings nothing is played, and its
 * chosen intensity applies to every effect.
 */
class Haptics(private val view: View) {

    fun perform(haptic: Haptic) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && playMovement(haptic)) return
        ViewCompat.performHapticFeedback(view, haptic.constant)
    }

    /** False when [haptic] has no movement of its own or the motor cannot play it. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU) // The first version where an effect can be marked as touch feedback
    private fun playMovement(haptic: Haptic): Boolean {
        val steps = movementOf(haptic)
        if (steps.isEmpty() || !view.isHapticFeedbackEnabled) return false
        val vibrator = view.context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return false
        if (!vibrator.areAllPrimitivesSupported(*steps.map { it.primitive }.toIntArray())) return false

        val effect = VibrationEffect.startComposition()
        steps.forEach { effect.addPrimitive(it.primitive, it.scale) }
        vibrator.vibrate(effect.compose(), VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        return true
    }
}

private class Step(val primitive: Int, val scale: Float)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun movementOf(haptic: Haptic): List<Step> = with(AppConfig.Haptics) {
    when (haptic) {
        Haptic.EXPAND -> listOf(
            Step(Composition.PRIMITIVE_LOW_TICK, TICK_SCALE),
            Step(Composition.PRIMITIVE_QUICK_RISE, MOVEMENT_SCALE)
        )
        Haptic.COLLAPSE -> listOf(
            Step(Composition.PRIMITIVE_QUICK_FALL, MOVEMENT_SCALE),
            Step(Composition.PRIMITIVE_LOW_TICK, TICK_SCALE)
        )
        else -> emptyList()
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
