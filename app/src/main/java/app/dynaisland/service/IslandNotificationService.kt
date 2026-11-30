package app.dynaisland.service

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.dynaisland.DynaApp
import app.dynaisland.engine.Island
import app.dynaisland.engine.MediaWatcher
import app.dynaisland.engine.Monitors
import app.dynaisland.engine.NotificationMapper

/** Reads notifications (calls, messages, downloads, timers) and music sessions. */
class IslandNotificationService : NotificationListenerService() {
    companion object {
        @Volatile var instance: IslandNotificationService? = null
    }

    override fun onListenerConnected() {
        instance = this
        Monitors.start(applicationContext)
        Island.onMain {
            MediaWatcher.start(applicationContext, ComponentName(this, IslandNotificationService::class.java))
        }
        try {
            activeNotifications?.forEach { handle(it, initial = true) }
        } catch (_: Throwable) {
        }
    }

    override fun onListenerDisconnected() {
        instance = null
        Island.onMain { MediaWatcher.stop() }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn, initial = false)

    /** key -> when the snooze ends. Used so a snoozed message stays on the island and doesn't peek twice. */
    private val snoozed = HashMap<String, Long>()

    /** Pops an entry: removes it from the island and clears its notifications from the shade too. */
    fun pop(id: String) {
        val keys = feeds.remove(id) ?: if (id.startsWith("n:")) mutableSetOf(id.removePrefix("n:")) else mutableSetOf()
        Island.remove(id)
        if (keys.isNotEmpty()) try { cancelNotifications(keys.toTypedArray()) } catch (_: Throwable) {}
    }

    /** island id -> notification keys feeding it (clock apps can post more than one notification per timer) */
    private val feeds = HashMap<String, MutableSet<String>>()

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.notification?.extras?.containsKey(android.app.Notification.EXTRA_MEDIA_SESSION) == true) MediaWatcher.refresh()
        if (snoozed.containsKey(sbn.key)) return // we hid it ourselves; the island keeps showing it
        val id = feeds.entries.firstOrNull { sbn.key in it.value }?.key
        if (id != null) {
            val keys = feeds[id]!!
            keys.remove(sbn.key)
            if (keys.isEmpty()) { feeds.remove(id); Island.remove(id) }
        } else {
            Island.remove("n:${sbn.key}")
        }
    }

    private fun shouldHidePopup(sbn: StatusBarNotification, m: NotificationMapper.Mapped): Boolean {
        val p = DynaApp.prefs
        if (!p.hidePopups) return false
        if (app.dynaisland.engine.Popups.perfect(this)) return false // banners are switched off system-wide instead
        if (!p.tuckBanners) return false // the old snooze trick is opt-in: it makes messages show up in the shade late
        val a = m.activity
        if (a.kind != app.dynaisland.data.Kind.NOTIF || !a.transient) return false
        val n = sbn.notification
        if (n.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0) return false
        if (n.flags and android.app.Notification.FLAG_FOREGROUND_SERVICE != 0) return false
        if (n.category == android.app.Notification.CATEGORY_CALL || n.category == android.app.Notification.CATEGORY_ALARM) return false
        if (n.fullScreenIntent != null) return false
        if (!NotificationMapper.isHeadsUp(this, sbn)) return false
        // only while someone is actually looking at the phone, never on the lock screen
        val pm = getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
        val km = getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        return pm.isInteractive && !km.isKeyguardLocked
    }

    private fun handle(sbn: StatusBarNotification, initial: Boolean) {
        if (!DynaApp.prefs.enabled) return
        if (sbn.notification?.extras?.containsKey(android.app.Notification.EXTRA_MEDIA_SESSION) == true) {
            MediaWatcher.refresh() // the player's notification may carry the album art
        }
        var m = try {
            NotificationMapper.map(applicationContext, this, sbn, initial)
        } catch (_: Throwable) {
            null
        } ?: return
        if (m.activity.kind == app.dynaisland.data.Kind.TIMER && sbn.packageName.contains("clock", true)) {
            // one island entry per clock app, however many notifications it posts for the same timer
            m = NotificationMapper.Mapped(m.activity.copy(id = "clock:${sbn.packageName}"), m.spotlight)
        }
        // remember which shade notifications feed each island entry (stacked chats, clock timers)
        if (m.activity.id != "n:${sbn.key}") feeds.getOrPut(m.activity.id) { HashSet() }.add(sbn.key)
        val now = System.currentTimeMillis()
        val until = snoozed[sbn.key]
        if (until != null) {
            if (now >= until - 3000) { snoozed.remove(sbn.key); return } // our snooze ended and it came back: no second peek
            snoozed.remove(sbn.key) // the app updated it while hidden: treat as new
        }
        Island.post(m.activity, m.spotlight)
        if (!initial && shouldHidePopup(sbn, m)) {
            val ms = DynaApp.prefs.hideMinutes * 60_000L
            try {
                snoozed[sbn.key] = now + ms
                snoozeNotification(sbn.key, ms)
            } catch (_: Throwable) {
                snoozed.remove(sbn.key)
            }
            if (snoozed.size > 50) snoozed.entries.removeAll { it.value < now }
        }
    }
}
