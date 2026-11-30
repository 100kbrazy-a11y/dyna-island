package app.dynaisland.engine

import android.content.Context
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import app.dynaisland.DynaApp
import app.dynaisland.data.ActivityAction
import app.dynaisland.data.IslandActivity
import app.dynaisland.data.Kind
import app.dynaisland.data.Tone

/** Built-in timers and stopwatches that live in the island. */
object TimerEngine {
    private class T(
        val id: String,
        var label: String,
        val countDown: Boolean,
        var total: Long,
        var endAt: Long,
        var startAt: Long,
        var paused: Boolean,
        var frozen: Long,
    )

    private val items = LinkedHashMap<String, T>()
    private val handlers = HashMap<String, Runnable>()
    private val main = Handler(Looper.getMainLooper())
    private var counter = 0

    private var requestedMs = 0L
    private var requestedAt = 0L

    /** If we just asked the Clock app for a timer, its full length (so the ring starts full and drains correctly). */
    fun requestedFor(leftMs: Long): Long {
        val since = System.currentTimeMillis() - requestedAt
        return if (requestedMs > 0 && since in 0..20_000 && leftMs in (requestedMs - since - 5000)..requestedMs) requestedMs else 0L
    }

    /** Time left on the timer we most recently asked the Clock app for, if that was within the last hour. */
    fun lastRequestLeft(): Long? {
        if (requestedMs <= 0) return null
        val left = requestedMs - (System.currentTimeMillis() - requestedAt)
        return if (left > -60_000 && System.currentTimeMillis() - requestedAt < 3_600_000) left else null
    }

    fun startCountdown(ctx: Context, ms: Long, label: String = "Timer"): String {
        // Prefer the phone's Clock app: its timers keep exact time with the screen off and survive restarts,
        // and the island shows them from Clock's notification (ring + time left).
        if (DynaApp.prefs.useClockApp && ms >= 1000) {
            val i = android.content.Intent(android.provider.AlarmClock.ACTION_SET_TIMER)
                .putExtra(android.provider.AlarmClock.EXTRA_LENGTH, (ms / 1000).toInt())
                .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, label)
                .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                if (i.resolveActivity(ctx.packageManager) != null) {
                    requestedMs = ms
                    requestedAt = System.currentTimeMillis()
                    ctx.startActivity(i)
                    Island.setExpanded(false)
                    return "clock"
                }
            } catch (_: Throwable) {
            }
        }
        val id = "timer:${++counter}"
        val now = System.currentTimeMillis()
        val t = T(id, label, true, ms, now + ms, now, false, ms)
        items[id] = t
        arm(ctx.applicationContext, t)
        publish(ctx.applicationContext, t, spotlight = true)
        return id
    }

    fun startStopwatch(ctx: Context): String {
        val id = "timer:${++counter}"
        val now = System.currentTimeMillis()
        val t = T(id, "Stopwatch", false, 0, 0, now, false, 0)
        items[id] = t
        publish(ctx.applicationContext, t, spotlight = true)
        return id
    }

    fun pause(ctx: Context, id: String) {
        val t = items[id] ?: return
        if (t.paused) return
        val now = System.currentTimeMillis()
        t.paused = true
        t.frozen = if (t.countDown) (t.endAt - now).coerceAtLeast(0) else now - t.startAt
        disarm(t)
        publish(ctx.applicationContext, t, spotlight = false)
    }

    fun resume(ctx: Context, id: String) {
        val t = items[id] ?: return
        if (!t.paused) return
        val now = System.currentTimeMillis()
        t.paused = false
        if (t.countDown) { t.endAt = now + t.frozen; arm(ctx.applicationContext, t) } else t.startAt = now - t.frozen
        publish(ctx.applicationContext, t, spotlight = false)
    }

    fun addTime(ctx: Context, id: String, ms: Long) {
        val t = items[id] ?: return
        val now = System.currentTimeMillis()
        if (t.paused) t.frozen += ms else { t.endAt = maxOf(t.endAt, now) + ms; arm(ctx.applicationContext, t) }
        t.total += ms
        publish(ctx.applicationContext, t, spotlight = true)
    }

    fun cancel(id: String) {
        items.remove(id)?.let { disarm(it) }
        Island.remove(id)
    }

    private fun arm(ctx: Context, t: T) {
        disarm(t)
        val delay = (t.endAt - System.currentTimeMillis()).coerceAtLeast(0)
        val r = Runnable { finish(ctx, t.id) }
        handlers[t.id] = r
        main.postDelayed(r, delay)
    }

    private fun disarm(t: T) {
        handlers.remove(t.id)?.let { main.removeCallbacks(it) }
    }

    private fun finish(ctx: Context, id: String) {
        val t = items[id] ?: return
        disarm(t)
        items.remove(id)
        val done = IslandActivity(
            id = id, kind = Kind.TIMER, title = "Time's up", text = t.label, glyph = "⏰",
            accent = 0xFFFF453A.toInt(), alert = true,
            expiresAt = System.currentTimeMillis() + 120_000,
            actions = listOf(
                ActivityAction("+1 min", Tone.NEUTRAL) {
                    Island.remove(id)
                    startCountdown(ctx, 60_000, t.label)
                },
                ActivityAction("Dismiss", Tone.BAD) { Island.remove(id) },
            ),
        )
        Island.post(done, spotlight = true)
        try {
            val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300, 150, 500), -1))
            if (DynaApp.prefs.timerSound) {
                RingtoneManager.getRingtone(ctx, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
            }
        } catch (_: Throwable) {
        }
    }

    private fun publish(ctx: Context, t: T, spotlight: Boolean) {
        val toggle = ActivityAction(if (t.paused) "Resume" else "Pause", Tone.NEUTRAL) {
            if (t.paused) resume(ctx, t.id) else pause(ctx, t.id)
        }
        val stop = ActivityAction("Stop", Tone.BAD) { cancel(t.id) }
        val a = IslandActivity(
            id = t.id,
            kind = Kind.TIMER,
            title = t.label,
            glyph = "⏱️",
            countDown = t.countDown,
            timerEnd = t.endAt,
            timerStart = t.startAt,
            timerPaused = t.paused,
            timerFrozenMs = t.frozen,
            timerTotalMs = t.total,
            actions = listOf(toggle, stop),
        )
        Island.post(a, spotlight)
    }
}
