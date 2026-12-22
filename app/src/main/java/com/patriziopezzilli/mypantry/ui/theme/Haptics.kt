package com.patriziopezzilli.mypantry.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

object Haptics {
    enum class Feedback {
        TAP,
        PRESS,
        SELECT,
        SUCCESS,
        STAMP,
        DESTRUCTIVE,
        ERROR,
        CELEBRATE
    }

    private const val ENABLED_KEY = "hapticsEnabled"
    private var prefs: SharedPreferences? = null
    private var appContext: Context? = null
    var player: ((Feedback) -> Unit)? = null

    fun init(context: Context, preferences: SharedPreferences) {
        appContext = context.applicationContext
        prefs = preferences
    }

    var isEnabled: Boolean
        get() = prefs?.getBoolean(ENABLED_KEY, true) ?: true
        set(value) {
            prefs?.edit()?.putBoolean(ENABLED_KEY, value)?.apply()
        }

    fun play(feedback: Feedback, view: View? = null) {
        if (!isEnabled) return
        player?.let {
            it(feedback)
            return
        }
        if (view != null && performViewHaptic(view, feedback)) return
        performVibratorHaptic(feedback)
    }

    fun perform(view: View?, feedback: Feedback) = play(feedback, view)

    val TAP = Feedback.TAP
    val PRESS = Feedback.PRESS
    val SELECT = Feedback.SELECT
    val SUCCESS = Feedback.SUCCESS
    val STAMP = Feedback.STAMP
    val DESTRUCTIVE = Feedback.DESTRUCTIVE
    val ERROR = Feedback.ERROR
    val CELEBRATE = Feedback.CELEBRATE

    fun tap(view: View? = null) = play(Feedback.TAP, view)
    fun press(view: View? = null) = play(Feedback.PRESS, view)
    fun select(view: View? = null) = play(Feedback.SELECT, view)
    fun success(view: View? = null) = play(Feedback.SUCCESS, view)
    fun stamp(view: View? = null) = play(Feedback.STAMP, view)
    fun destructive(view: View? = null) = play(Feedback.DESTRUCTIVE, view)
    fun error(view: View? = null) = play(Feedback.ERROR, view)
    fun celebrate(view: View? = null) = play(Feedback.CELEBRATE, view)

    fun streakFeedback(old: Int, new: Int): Feedback? {
        if (new == 0 && old > 0) return Feedback.DESTRUCTIVE
        if (new > old && MILESTONES.contains(new)) return Feedback.CELEBRATE
        return null
    }

    private val MILESTONES = setOf(3, 7, 14, 30, 60, 100, 180, 365)

    private fun performViewHaptic(view: View, feedback: Feedback): Boolean {
        return when (feedback) {
            Feedback.TAP -> view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            Feedback.SELECT -> view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            Feedback.PRESS -> view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            Feedback.SUCCESS -> if (Build.VERSION.SDK_INT >= 30) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            }
            Feedback.ERROR, Feedback.DESTRUCTIVE -> if (Build.VERSION.SDK_INT >= 30) {
                view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            Feedback.STAMP, Feedback.CELEBRATE -> false
        }
    }

    @Suppress("DEPRECATION")
    private fun performVibratorHaptic(feedback: Feedback) {
        val ctx = appContext ?: return
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return

        when (feedback) {
            Feedback.TAP -> vibrator.vibrate(VibrationEffect.createOneShot(12, 80))
            Feedback.PRESS -> vibrator.vibrate(VibrationEffect.createOneShot(18, 130))
            Feedback.SELECT -> vibrator.vibrate(VibrationEffect.createOneShot(10, 90))
            Feedback.SUCCESS -> vibrator.vibrate(VibrationEffect.createOneShot(25, 160))
            Feedback.STAMP -> vibrator.vibrate(VibrationEffect.createOneShot(32, 230))
            Feedback.DESTRUCTIVE -> vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 20, 40, 25), intArrayOf(0, 140, 0, 180), -1))
            Feedback.ERROR -> vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 25, 45, 25, 45, 30), intArrayOf(0, 180, 0, 180, 0, 200), -1))
            Feedback.CELEBRATE -> {
                vibrator.vibrate(VibrationEffect.createOneShot(25, 170))
                Handler(Looper.getMainLooper()).postDelayed({
                    vibrator.vibrate(VibrationEffect.createOneShot(40, 255))
                }, 180)
            }
        }
    }
}
