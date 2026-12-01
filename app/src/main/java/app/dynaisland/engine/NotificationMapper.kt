package app.dynaisland.engine

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import app.dynaisland.DynaApp
import app.dynaisland.data.ActivityAction
import app.dynaisland.data.IslandActivity
import app.dynaisland.data.Kind
import app.dynaisland.data.Tone

/** Turns Android notifications into live activities: calls, timers, navigation, downloads, messages. */
object NotificationMapper {
    class Mapped(val activity: IslandActivity, val spotlight: Boolean)

    private val seenAt = HashMap<String, Long>()

    /** A messaging notification's history (MessagingStyle), or just its title and text. */
    private fun readMessages(extras: android.os.Bundle, title: String, text: String, posted: Long): List<app.dynaisland.data.ChatLine> {
        val out = ArrayList<app.dynaisland.data.ChatLine>()
        try {
            @Suppress("DEPRECATION")
            val arr = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            if (arr != null) for (o in arr) {
                val b = o as? android.os.Bundle ?: continue
                val t = b.getCharSequence("text")?.toString() ?: continue
                val time = b.getLong("time", posted)
                var sender = b.getCharSequence("sender")?.toString()
                if (sender == null && android.os.Build.VERSION.SDK_INT >= 28) {
                    @Suppress("DEPRECATION")
                    sender = (b.getParcelable("sender_person") as? android.app.Person)?.name?.toString()
                }
                // messages with no sender are the phone owner's own replies
                out += app.dynaisland.data.ChatLine(sender ?: "You", t, time, me = sender == null)
            }
        } catch (_: Throwable) {
        }
        if (out.isEmpty() && text.isNotBlank()) out += app.dynaisland.data.ChatLine(title, text, posted)
        return out
    }
    private val totals = HashMap<String, Long>()

    private class Chrono(val base: Long, val countDown: Boolean, val text: String)

    /** Finds a Chronometer inside the notification's own custom view. */
    private fun readChrono(ctx: Context, n: Notification): Chrono? {
        @Suppress("DEPRECATION")
        val views = listOfNotNull(n.contentView, n.bigContentView, n.headsUpContentView)
        for (rv in views) {
            try {
                val root = rv.apply(ctx, android.widget.FrameLayout(ctx))
                val ch = findChrono(root) ?: continue
                val cd = if (android.os.Build.VERSION.SDK_INT >= 24) ch.isCountDown else false
                return Chrono(ch.base, cd, ch.text?.toString().orEmpty())
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun findChrono(v: android.view.View): android.widget.Chronometer? {
        if (v is android.widget.Chronometer) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findChrono(v.getChildAt(i))?.let { return it }
        return null
    }

    /** "4:59", "1:02:03", "−0:05" -> milliseconds (negative when the timer has run over). */
    private fun parseClock(t: String): Long? {
        val neg = t.trim().startsWith("-") || t.trim().startsWith("\u2212")
        val parts = t.filter { it.isDigit() || it == ':' }.split(':').mapNotNull { it.toLongOrNull() }
        if (parts.isEmpty() || parts.size > 3) return null
        var sec = 0L
        for (x in parts) sec = sec * 60 + x
        return (if (neg) -sec else sec) * 1000
    }
    private val SYSTEM_PKGS = setOf("android", "com.android.systemui", "com.google.android.gms", "com.android.providers.downloads")
    private val NEGATIVE = listOf("decline", "reject", "hang", "end call", "dismiss", "stop", "cancel", "delete", "ignore", "refus")
    private val POSITIVE = listOf("answer", "accept", "pick", "resume", "start")

    private fun tone(label: String): Tone {
        val l = label.lowercase()
        return when {
            NEGATIVE.any { l.contains(it) } -> Tone.BAD
            POSITIVE.any { l.contains(it) } -> Tone.GOOD
            else -> Tone.NEUTRAL
        }
    }

    private fun importanceOf(svc: NotificationListenerService, sbn: StatusBarNotification): Int = try {
        val r = NotificationListenerService.Ranking()
        svc.currentRanking.getRanking(sbn.key, r)
        r.importance
    } catch (_: Throwable) {
        NotificationManager.IMPORTANCE_DEFAULT
    }

    fun map(ctx: Context, svc: NotificationListenerService, sbn: StatusBarNotification, initial: Boolean): Mapped? {
        val p = DynaApp.prefs
        if (!p.enabled) return null
        val pkg = sbn.packageName
        if (pkg == ctx.packageName) return null
        val rule = p.rule(pkg)
        if (!rule.enabled) return null
        val n = sbn.notification ?: return null
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val extras = n.extras ?: Bundle()
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return null // the music engine handles these
        if (n.category == Notification.CATEGORY_TRANSPORT) return null

        val cat = n.category ?: ""
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        var text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        @Suppress("DEPRECATION")
        val last = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle
        last?.getCharSequence("text")?.toString()?.let { if (it.isNotBlank()) text = it }

        val chrono = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        val countDown = extras.getBoolean("android.chronometerCountDown")
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX)
        val prog = extras.getInt(Notification.EXTRA_PROGRESS)
        val indet = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)
        val ongoing = n.flags and Notification.FLAG_ONGOING_EVENT != 0

        val large: Bitmap? = try {
            n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap(128, 128)
        } catch (_: Throwable) {
            null
        }
        val appName = AppInfo.label(ctx, pkg)
        val appIcon = AppInfo.icon(ctx, pkg)

        // actions: up to three buttons + an inline reply
        val acts = ArrayList<ActivityAction>()
        var reply: ((String) -> Unit)? = null
        val clockApp = pkg.contains("clock", true)
        n.actions?.forEach { act ->
            val ri = act.remoteInputs
            if (ri != null && ri.isNotEmpty()) {
                if (reply == null) reply = { txt -> sendReply(ctx, act, txt) }
            } else if (acts.size < 3) {
                var label = act.title?.toString().orEmpty().ifBlank { "Action" }
                val low = label.lowercase()
                if (clockApp && (low.contains("+") || low.contains("add") || low.contains("1 min") || low.contains("minute"))) return@forEach
                var tone = tone(label)
                if (clockApp && low.contains("reset")) {
                    // "Reset" on a timer the island started deletes it in Google Clock; either way it's gone from here
                    label = when {
                        low.contains("both") -> "Remove both"
                        low.contains("all") -> "Remove all"
                        else -> "Remove"
                    }
                    tone = Tone.BAD
                }
                acts.add(ActivityAction(label, tone) { try { act.actionIntent?.send() } catch (_: Throwable) {} })
            }
        }
        val open: () -> Unit = { openLikeATap(ctx, svc, sbn) }
        val id = "n:${sbn.key}"
        val accent = rule.accent

        fun base(kind: Kind) = IslandActivity(
            id = id, kind = kind, pkg = pkg, appName = appName,
            title = title.ifBlank { appName }, text = text,
            icon = appIcon, art = large, accent = accent,
            actions = acts, open = open, reply = reply,
        )

        // ---- calls
        if (cat == Notification.CATEGORY_CALL) {
            if (!p.callEnabled) return null
            val incoming = n.fullScreenIntent != null || !chrono
            val a = base(Kind.CALL).copy(
                text = if (incoming) "Incoming call" else "On call",
                glyph = "📞",
                timerStart = if (chrono) n.`when` else 0L,
                alert = incoming && !initial,
            )
            return Mapped(a, spotlight = incoming && !initial)
        }
        // ---- alarms ringing, timers, stopwatches, recordings (anything with a running clock)
        val isClock = pkg.contains("clock", true)
        if (p.timerEnabled && isClock && cat == Notification.CATEGORY_ALARM && n.fullScreenIntent != null) {
            val a = base(Kind.TIMER).copy(
                glyph = "⏰", title = title.ifBlank { "Alarm" }, accent = 0xFFFF453A.toInt(), alert = !initial,
            )
            return Mapped(a, spotlight = !initial)
        }
        // (the system screen recorder already has its own red chip, so it is left out)
        if (p.timerEnabled && chrono && pkg != "com.android.systemui" && pkg != "android") {
            val glyph = when {
                pkg.contains("record", true) -> "🎙️"
                isClock -> "⏱️"
                else -> "🔴"
            }
            val nowMs = System.currentTimeMillis()
            val firstSeen = if (countDown) seenAt.getOrPut(id) { nowMs } else 0L
            if (seenAt.size > 40) seenAt.entries.removeAll { nowMs - it.value > 12 * 3600_000L }
            val total = if (countDown) (n.`when` - firstSeen).coerceAtLeast(n.`when` - nowMs).coerceAtLeast(1000L) else 0L
            val a = base(Kind.TIMER).copy(
                glyph = glyph, countDown = countDown,
                timerEnd = if (countDown) n.`when` else 0L,
                timerStart = if (countDown) 0L else n.`when`,
                timerTotalMs = total,
            )
            return Mapped(a, spotlight = false)
        }
        // Clock apps (Google Clock included) draw their timer with a custom view, so the time isn't in the
        // notification's text. Inflate that view and read its chronometer, the same way the shade shows it.
        if (p.timerEnabled && isClock && ongoing) {
            val c = readChrono(ctx, n)
            val labels = n.actions?.map { it.title?.toString()?.lowercase().orEmpty() }.orEmpty()
            val running = when {
                labels.any { it.contains("pause") } -> true
                labels.any { it.contains("resume") || it.contains("start") } -> false
                else -> true
            }
            if (c != null) {
                val nowMs = System.currentTimeMillis()
                val rawLeft = c.base - android.os.SystemClock.elapsedRealtime()
                val left = if (running) rawLeft else (parseClock(c.text) ?: rawLeft)
                if (c.countDown || left > 0) {
                    val total = maxOf(totals[id] ?: 0L, TimerEngine.requestedFor(left), left).coerceAtLeast(1000L)
                    totals[id] = total
                    if (totals.size > 30) totals.clear()
                    val a = base(Kind.TIMER).copy(
                        glyph = "⏱️", countDown = true,
                        timerEnd = nowMs + left,
                        timerPaused = !running, timerFrozenMs = left.coerceAtLeast(0),
                        timerTotalMs = total,
                        title = title.ifBlank { "Timer" },
                    )
                    return Mapped(a, spotlight = false)
                }
                // a stopwatch: counts up from its base
                val a = base(Kind.TIMER).copy(
                    glyph = "⏱️", countDown = false,
                    timerStart = nowMs - (android.os.SystemClock.elapsedRealtime() - c.base),
                    timerPaused = !running,
                    timerFrozenMs = parseClock(c.text) ?: 0L,
                    title = title.ifBlank { "Stopwatch" },
                )
                return Mapped(a, spotlight = false)
            }
            // no chronometer view: look for a time in the text ("4:59", "Timer · 1:02:03"),
            // or fall back to the timer we just asked the Clock app to start
            val nowMs = System.currentTimeMillis()
            val sub = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
            val found = Regex("""-?\u2212?\d{1,2}:\d{2}(:\d{2})?""").find("$title $text $sub")?.value
            val left = found?.let { parseClock(it) } ?: TimerEngine.lastRequestLeft()
            if (left != null) {
                val total = maxOf(totals[id] ?: 0L, TimerEngine.requestedFor(left), left).coerceAtLeast(1000L)
                totals[id] = total
                val a = base(Kind.TIMER).copy(
                    glyph = "⏱️", countDown = true,
                    timerEnd = nowMs + left,
                    timerPaused = !running, timerFrozenMs = left.coerceAtLeast(0),
                    timerTotalMs = total,
                    title = title.ifBlank { "Timer" },
                )
                return Mapped(a, spotlight = false)
            }
            return Mapped(base(Kind.TIMER).copy(glyph = "⏱️"), spotlight = false)
        }
        // ---- downloads / uploads
        if ((max > 0 || indet) && p.progressEnabled) {
            val a = base(Kind.PROGRESS).copy(
                glyph = "⬇️", progress = if (max > 0) prog.toFloat() / max else -1f, indeterminate = indet || max <= 0,
            )
            return Mapped(a, spotlight = false)
        }
        // ---- navigation
        if ((cat == "navigation" || (pkg == "com.google.android.apps.maps" && ongoing)) && p.navEnabled) {
            return Mapped(base(Kind.NAV).copy(glyph = "🧭"), spotlight = false)
        }
        // ---- everything else
        val old = Island.get(id)
        if (ongoing) {
            if (!p.showOngoing || pkg in SYSTEM_PKGS) return null
            if (importanceOf(svc, sbn) < NotificationManager.IMPORTANCE_DEFAULT) return null
            if (title.isBlank() && text.isBlank()) return null
            return Mapped(base(Kind.NOTIF), spotlight = !initial && old == null)
        }
        if (!p.notifEnabled || initial) return null
        if (importanceOf(svc, sbn) <= NotificationManager.IMPORTANCE_LOW && !p.popSilent) return null
        if (title.isBlank() && text.isBlank()) return null
        val hide = p.notifPrivacy == "HIDE_TEXT"
        // one entry per conversation: new messages from the same chat stack instead of piling up
        val conv = n.shortcutId?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?: title
        val sid = "chat:$pkg:$conv"
        val prev = Island.get(sid)
        val incoming = if (hide) emptyList() else readMessages(extras, title, text, sbn.postTime)
        val lines = (prev?.messages.orEmpty() + incoming)
            .distinctBy { Triple(it.time / 1000, it.sender, it.text) }
            .sortedBy { it.time }
            .takeLast(8)
        val shown = if (hide) "New notification" else (lines.lastOrNull()?.text ?: text)
        val a = base(Kind.NOTIF).copy(
            id = sid,
            text = shown,
            messages = lines,
            transient = !p.keepNotifs,
            reply = if (hide) null else reply,
        )
        return Mapped(a, spotlight = prev == null || prev.text != shown)
    }

    /** Does exactly what tapping the real notification does: opens the chat/screen it points to, then clears it if it auto-cancels. */
    fun openLikeATap(ctx: Context, svc: NotificationListenerService, sbn: StatusBarNotification) {
        val n = sbn.notification
        var opened = false
        val ci = n.contentIntent
        if (ci != null) {
            try {
                if (android.os.Build.VERSION.SDK_INT >= 34) {
                    val o = android.app.ActivityOptions.makeBasic()
                    o.setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    ci.send(ctx, 0, null, null, null, null, o.toBundle())
                } else {
                    ci.send()
                }
                opened = true
            } catch (_: Throwable) {
            }
        }
        if (!opened) {
            AppInfo.launch(ctx, sbn.packageName)
            return
        }
        if (n.flags and Notification.FLAG_AUTO_CANCEL != 0) {
            try { svc.cancelNotification(sbn.key) } catch (_: Throwable) {}
        }
    }

    /** True for the loud, heads-up kind of notification that would pop over the island. */
    fun isHeadsUp(svc: NotificationListenerService, sbn: StatusBarNotification): Boolean =
        importanceOf(svc, sbn) >= NotificationManager.IMPORTANCE_HIGH

    private fun sendReply(ctx: Context, act: Notification.Action, text: String) {
        try {
            val inputs = act.remoteInputs ?: return
            val results = Bundle()
            for (r in inputs) results.putCharSequence(r.resultKey, text)
            val i = Intent()
            android.app.RemoteInput.addResultsToIntent(inputs, i, results)
            act.actionIntent.send(ctx, 0, i)
        } catch (_: Throwable) {
        }
    }
}
