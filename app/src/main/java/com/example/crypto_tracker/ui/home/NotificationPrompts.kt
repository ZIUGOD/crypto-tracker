package com.example.crypto_tracker.ui.home

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.BatteryReminderStore
import com.example.crypto_tracker.data.preferences.NotificationPromptStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the Home screen has to ask the user about notifications right now. */
enum class NotificationPrompt {
    NONE,

    /** Open Android's own permission dialog. */
    SYSTEM_PERMISSION,

    /** Show the app's dialog asking to turn notifications on. */
    REMINDER,

    /** Show the app's dialog about battery optimization, which can stop the fixed notification. */
    BATTERY
}

/**
 * [blocked] means notifications cannot be shown right now. [awaitingFirstAnswer] is true while the
 * permission request the app opened by itself has not been answered yet.
 */
data class NotificationUiState(
    val blocked: Boolean = false,
    val prompt: NotificationPrompt = NotificationPrompt.NONE,
    val awaitingFirstAnswer: Boolean = false
) {
    /** The warning card stays for as long as notifications are blocked, but never before the user chose. */
    val showCard: Boolean get() = blocked && !awaitingFirstAnswer
}

/**
 * Decides what to ask the user about notifications, and when: each unprompted question comes once per session. The
 * ViewModel that has it outlives tab switches and rotations.
 *
 * @param hasFixedNotification Whether there is a fixed notification, which battery optimization could stop.
 */
internal class NotificationPrompts(
    private val promptStore: NotificationPromptStore,
    private val batteryReminder: BatteryReminderStore,
    private val hasFixedNotification: () -> Boolean
) {
    private val _state = MutableStateFlow(NotificationUiState())
    val state: StateFlow<NotificationUiState> = _state.asStateFlow()

    private var launchPromptHandled = false
    private var batteryPromptHandled = false

    /** The user just asked for something that arrives as a notification. */
    fun remindIfBlocked() = _state.update { if (it.blocked) it.copy(prompt = NotificationPrompt.REMINDER) else it }

    /** @return whether notifications were blocked until now and no longer are. */
    fun onAccessChecked(blocked: Boolean, canRequestPermission: Boolean): Boolean {
        val wasBlocked = _state.value.blocked
        if (!blocked) {
            _state.update { NotificationUiState(prompt = it.prompt.takeIf { shown -> shown == NotificationPrompt.BATTERY } ?: NotificationPrompt.NONE) }
            return wasBlocked
        }
        if (launchPromptHandled) {
            _state.update { it.copy(blocked = true) }
            return false
        }
        launchPromptHandled = true
        val prompt = launchPrompt(canRequestPermission)
        _state.value = NotificationUiState(
            blocked = true,
            prompt = prompt,
            awaitingFirstAnswer = prompt == NotificationPrompt.SYSTEM_PERMISSION
        )
        return false
    }

    private fun launchPrompt(canRequestPermission: Boolean) = when {
        canRequestPermission && !promptStore.wasPermissionRequested() -> NotificationPrompt.SYSTEM_PERMISSION
        AppConfig.Notifications.REMIND_BLOCKED_ON_LAUNCH -> NotificationPrompt.REMINDER
        else -> NotificationPrompt.NONE
    }

    /** Warns only when there is a fixed notification to lose. */
    fun onBatteryChecked(optimized: Boolean) {
        if (!optimized && _state.value.prompt == NotificationPrompt.BATTERY) dismiss()
        val shown = _state.value
        if (batteryPromptHandled || !optimized || !batteryReminder.isDue()) return
        if (shown.blocked || shown.prompt != NotificationPrompt.NONE || !hasFixedNotification()) return
        batteryPromptHandled = true
        batteryReminder.markShown()
        _state.update { it.copy(prompt = NotificationPrompt.BATTERY) }
    }

    fun refuseBattery() {
        batteryReminder.markRefused()
        dismiss()
    }

    fun onPermissionRequested() {
        promptStore.markPermissionRequested()
        dismiss()
    }

    fun onPermissionAnswered() = _state.update { it.copy(awaitingFirstAnswer = false) }

    fun dismiss() = _state.update { it.copy(prompt = NotificationPrompt.NONE) }
}
