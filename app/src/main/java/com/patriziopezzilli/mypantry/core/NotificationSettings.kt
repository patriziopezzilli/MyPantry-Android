package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId

class NotificationSettings(private val prefs: AppPreferences) {
    object Key {
        const val HOUR = "notificationHour"
        const val MINUTE = "notificationMinute"
        const val DIGEST = "notificationDigestEnabled"
        const val DEFAULT_DAYS = "notificationDefaultReminderDays"
        const val WEEKLY_RECAP = "notificationWeeklyRecapEnabled"
    }

    private val _reminderHour = MutableStateFlow(
        if (prefs.hasKey(Key.HOUR)) prefs.getInt(Key.HOUR, DEFAULT_HOUR) else DEFAULT_HOUR
    )
    val reminderHourFlow: StateFlow<Int> = _reminderHour.asStateFlow()

    private val _reminderMinute = MutableStateFlow(
        if (prefs.hasKey(Key.MINUTE)) prefs.getInt(Key.MINUTE, 0) else 0
    )
    val reminderMinuteFlow: StateFlow<Int> = _reminderMinute.asStateFlow()

    private val _digestEnabled = MutableStateFlow(
        if (prefs.hasKey(Key.DIGEST)) prefs.getBoolean(Key.DIGEST, true) else true
    )
    val digestEnabledFlow: StateFlow<Boolean> = _digestEnabled.asStateFlow()

    private val _weeklyRecapEnabled = MutableStateFlow(
        if (prefs.hasKey(Key.WEEKLY_RECAP)) prefs.getBoolean(Key.WEEKLY_RECAP, true) else true
    )
    val weeklyRecapEnabledFlow: StateFlow<Boolean> = _weeklyRecapEnabled.asStateFlow()

    private val _defaultReminderDays = MutableStateFlow(loadDefaultDays())
    val defaultReminderDaysFlow: StateFlow<List<Int>> = _defaultReminderDays.asStateFlow()

    val reminderHour: Int get() = _reminderHour.value
    val reminderMinute: Int get() = _reminderMinute.value
    val digestEnabled: Boolean get() = _digestEnabled.value
    val weeklyRecapEnabled: Boolean get() = _weeklyRecapEnabled.value
    val defaultReminderDays: List<Int> get() = _defaultReminderDays.value

    private fun loadDefaultDays(): List<Int> {
        val raw = prefs.getString(Key.DEFAULT_DAYS) ?: return DEFAULT_REMINDER_DAYS
        val parsed = raw.split(",").mapNotNull { it.trim().toIntOrNull() }.distinct().sorted()
        return parsed
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        _reminderHour.value = h
        _reminderMinute.value = m
        prefs.setInt(Key.HOUR, h)
        prefs.setInt(Key.MINUTE, m)
    }

    fun setDigestEnabled(enabled: Boolean) {
        _digestEnabled.value = enabled
        prefs.setBoolean(Key.DIGEST, enabled)
    }

    fun setWeeklyRecapEnabled(enabled: Boolean) {
        _weeklyRecapEnabled.value = enabled
        prefs.setBoolean(Key.WEEKLY_RECAP, enabled)
    }

    fun setDefaultReminderDays(days: List<Int>) {
        val cleaned = days.distinct().sorted()
        _defaultReminderDays.value = cleaned
        prefs.setString(Key.DEFAULT_DAYS, cleaned.joinToString(","))
    }

    fun reminderTimeMillis(dayMillis: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Long {
        val date = Instant.ofEpochMilli(dayMillis).atZone(zone).toLocalDate()
        return date.atTime(reminderHour, reminderMinute, 0).atZone(zone).toInstant().toEpochMilli()
    }

    companion object {
        const val DEFAULT_HOUR = 9
        val DEFAULT_REMINDER_DAYS = listOf(0, 1, 3)
        val AVAILABLE_REMINDER_DAYS = listOf(0, 1, 3, 7)
    }
}
