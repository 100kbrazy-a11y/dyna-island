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

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        Island.remove("n:${sbn.key}")
    }

    private fun handle(sbn: StatusBarNotification, initial: Boolean) {
        if (!DynaApp.prefs.enabled) return
        val m = try {
            NotificationMapper.map(applicationContext, this, sbn, initial)
        } catch (_: Throwable) {
            null
        } ?: return
        Island.post(m.activity, m.spotlight)
    }
}
