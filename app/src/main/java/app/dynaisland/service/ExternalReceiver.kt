package app.dynaisland.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.IntentCompat
import app.dynaisland.DynaApp
import app.dynaisland.data.ActivityAction
import app.dynaisland.data.IslandActivity
import app.dynaisland.data.Kind
import app.dynaisland.engine.AppInfo
import app.dynaisland.engine.Island
import app.dynaisland.engine.TimerEngine

/**
 * Public API so any app (Strata Music, Home, Tasker, your own apps) can put a live activity in the island.
 * See docs/INTEGRATION.md. Callers need <uses-permission android:name="app.dynaisland.permission.POST"/>.
 */
class ExternalReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_POST = "app.dynaisland.action.POST"
        const val ACTION_CANCEL = "app.dynaisland.action.CANCEL"
        const val ACTION_TIMER = "app.dynaisland.action.TIMER"
    }

    override fun onReceive(ctx: Context, i: Intent) {
        val p = DynaApp.prefs
        if (!p.allowExternal || !p.enabled) return
        val pkg = i.getStringExtra("package").orEmpty()
        when (i.action) {
            ACTION_POST -> {
                val id = i.getStringExtra("id") ?: return
                val fullId = "ext:$pkg:$id"
                val dur = i.getLongExtra("duration_ms", 0L)
                val alert = i.getBooleanExtra("alert", false)
                val actions = ArrayList<ActivityAction>()
                for (n in 1..3) {
                    val label = i.getStringExtra("action${n}_label") ?: continue
                    val pi = IntentCompat.getParcelableExtra(i, "action${n}_intent", PendingIntent::class.java)
                    actions.add(ActivityAction(label) { try { pi?.send() } catch (_: Throwable) {} })
                }
                val content = IntentCompat.getParcelableExtra(i, "content_intent", PendingIntent::class.java)
                val a = IslandActivity(
                    id = fullId,
                    kind = Kind.EXTERNAL,
                    pkg = pkg.ifBlank { null },
                    appName = if (pkg.isBlank()) "" else AppInfo.label(ctx, pkg),
                    title = i.getStringExtra("title").orEmpty(),
                    text = i.getStringExtra("text").orEmpty(),
                    glyph = i.getStringExtra("glyph") ?: "✨",
                    icon = if (pkg.isBlank()) null else AppInfo.icon(ctx, pkg),
                    accent = i.getIntExtra("accent", 0),
                    progress = i.getFloatExtra("progress", -1f),
                    timerEnd = i.getLongExtra("timer_end", 0L),
                    countDown = i.hasExtra("timer_end"),
                    transient = dur > 0,
                    expiresAt = if (dur > 0) System.currentTimeMillis() + dur else 0L,
                    alert = alert,
                    actions = actions,
                    open = if (content == null) null else { { try { content.send() } catch (_: Throwable) {} } },
                    boost = if (pkg in p.trustedApps()) 6 else 0,
                )
                Island.post(a, spotlight = dur > 0 || alert)
            }
            ACTION_CANCEL -> {
                val id = i.getStringExtra("id") ?: return
                Island.remove("ext:$pkg:$id")
            }
            ACTION_TIMER -> {
                val ms = i.getLongExtra("duration_ms", 0L)
                if (ms > 0) TimerEngine.startCountdown(ctx, ms, i.getStringExtra("label") ?: "Timer")
            }
        }
    }
}
