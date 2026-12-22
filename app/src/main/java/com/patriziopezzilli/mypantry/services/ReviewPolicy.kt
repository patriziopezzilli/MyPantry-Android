package com.patriziopezzilli.mypantry.services

import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.random.Random

class ReviewPolicy(
    private val prefs: AppPreferences,
    private val clock: AppClock = AppClock.system,
    private val appVersion: String = "1.0.0",
    private val roll: () -> Boolean = { Random.nextInt(3) == 0 }
) {
    enum class HappyMoment(val rawValue: String) {
        WASTE_FREE_WEEK("waste_free_week"),
        STREAK_MILESTONE("streak_milestone"),
        RECIPE_COOKED("recipe_cooked"),
        EXPIRING_CLEARED("expiring_cleared")
    }

    object Key {
        const val APP_OPENS = "review_app_opens"
        const val INTERACTIONS = "review_interactions"
        const val POSITIVE_ACTIONS = "review_positive_actions"
        const val INSTALL_DATE = "review_install_date"
        const val LAST_PROMPT_DATE = "review_last_prompt_date"
        const val LAST_PROMPT_VERSION = "review_last_prompt_version"
    }

    private val _shouldRequestReview = MutableStateFlow(false)
    val shouldRequestReview: StateFlow<Boolean> = _shouldRequestReview.asStateFlow()

    var trigger: String? = null
        private set

    init {
        if (!prefs.hasKey(Key.INSTALL_DATE)) {
            prefs.setLong(Key.INSTALL_DATE, clock.now())
        }
    }

    fun recordAppOpen() {
        increment(Key.APP_OPENS)
        if (roll()) evaluate("app_open")
    }

    fun recordInteraction() {
        increment(Key.INTERACTIONS)
    }

    fun recordPositiveAction() {
        increment(Key.POSITIVE_ACTIONS)
    }

    fun recordHappyMoment(moment: HappyMoment) {
        increment(Key.POSITIVE_ACTIONS)
        evaluate(moment.rawValue)
    }

    fun didRequestReview() {
        _shouldRequestReview.value = false
        trigger = null
        prefs.setLong(Key.LAST_PROMPT_DATE, clock.now())
        prefs.setString(Key.LAST_PROMPT_VERSION, appVersion)
    }

    val meetsConditions: Boolean
        get() {
            if (prefs.getString(Key.LAST_PROMPT_VERSION) == appVersion) return false
            if (prefs.getInt(Key.APP_OPENS) < MIN_APP_OPENS ||
                prefs.getInt(Key.INTERACTIONS) < MIN_INTERACTIONS ||
                prefs.getInt(Key.POSITIVE_ACTIONS) < MIN_POSITIVE_ACTIONS
            ) return false
            val installDate = prefs.getLong(Key.INSTALL_DATE, 0L)
            if (installDate > 0L && daysSince(installDate) < MIN_DAYS_SINCE_INSTALL) return false
            val lastPrompt = prefs.getLong(Key.LAST_PROMPT_DATE, 0L)
            if (lastPrompt > 0L && daysSince(lastPrompt) < MIN_DAYS_BETWEEN_PROMPTS) return false
            return true
        }

    private fun evaluate(triggerName: String) {
        if (_shouldRequestReview.value || !meetsConditions) return
        trigger = triggerName
        _shouldRequestReview.value = true
    }

    private fun increment(key: String) {
        prefs.setInt(key, prefs.getInt(key) + 1)
    }

    private fun daysSince(millis: Long): Long {
        val zone = ZoneId.systemDefault()
        val d1 = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val d2 = Instant.ofEpochMilli(clock.now()).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(d1, d2)
    }

    companion object {
        const val MIN_APP_OPENS = 3
        const val MIN_INTERACTIONS = 10
        const val MIN_POSITIVE_ACTIONS = 2
        const val MIN_DAYS_SINCE_INSTALL = 3
        const val MIN_DAYS_BETWEEN_PROMPTS = 60
        const val MIN_STREAK_FOR_REVIEW = 7
    }
}
