package app.dynaisland.engine

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.view.View
import app.dynaisland.DynaApp

/**
 * Small, crisp haptics for every interaction. Tries the view's own haptic feedback first (it follows the
 * phone's haptic style), and falls back to the vibrator if the system declines it for an overlay window.
 */
object Haptics {
    private fun on() = try { DynaApp.prefs.haptics } catch (_: Throwable) { true }

    private fun viaView(v: View?, kind: Int): Boolean = try { v?.performHapticFeedback(kind) == true } catch (_: Throwable) { false }

    private fun viaVibrator(v: View?, effect: Int, fallbackMs: Long, amp: Int) {
        val ctx: Context = v?.context ?: return
        try {
            @Suppress("DEPRECATION")
            val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 29) vib.vibrate(VibrationEffect.createPredefined(effect))
            else vib.vibrate(VibrationEffect.createOneShot(fallbackMs, amp))
        } catch (_: Throwable) {
        }
    }

    /** Buttons and taps. */
    fun click(v: View?) {
        if (!on()) return
        if (!viaView(v, HapticFeedbackConstants.VIRTUAL_KEY)) viaVibrator(v, VibrationEffect.EFFECT_CLICK, 12, 120)
    }

    /** Light tick: closing, paging. */
    fun tick(v: View?) {
        if (!on()) return
        if (!viaView(v, HapticFeedbackConstants.CLOCK_TICK)) viaVibrator(v, VibrationEffect.EFFECT_TICK, 8, 80)
    }

    fun open(v: View?) {
        if (!on()) return
        val k = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.GESTURE_START else HapticFeedbackConstants.VIRTUAL_KEY
        if (!viaView(v, k)) viaVibrator(v, VibrationEffect.EFFECT_CLICK, 14, 150)
    }

    fun close(v: View?) {
        if (!on()) return
        val k = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.GESTURE_END else HapticFeedbackConstants.CLOCK_TICK
        if (!viaView(v, k)) viaVibrator(v, VibrationEffect.EFFECT_TICK, 8, 90)
    }

    fun heavy(v: View?) {
        if (!on()) return
        if (!viaView(v, HapticFeedbackConstants.LONG_PRESS)) viaVibrator(v, VibrationEffect.EFFECT_HEAVY_CLICK, 20, 200)
    }
}
