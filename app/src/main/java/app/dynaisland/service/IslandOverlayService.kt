package app.dynaisland.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import android.view.WindowManager
import androidx.core.app.ServiceCompat
import app.dynaisland.MainActivity
import app.dynaisland.R
import app.dynaisland.overlay.OverlayHost

/** Hosts the island when only the "display over other apps" permission is available. */
class IslandOverlayService : Service() {
    companion object {
        @Volatile var instance: IslandOverlayService? = null
        private const val CHANNEL = "service"
        private const val NOTIF_ID = 4242
    }

    var host: OverlayHost? = null
        private set

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.service_channel), NotificationManager.IMPORTANCE_MIN))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CHANNEL)
            .setContentTitle("Dyna Island is running")
            .setContentText("Tap to open settings")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
        try {
            ServiceCompat.startForeground(
                this, NOTIF_ID, n,
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
            )
        } catch (_: Throwable) {
            stopSelf()
            return
        }
        host = OverlayHost(this, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY).also { it.show() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        host?.refreshGeometry()
    }

    override fun onDestroy() {
        host?.hide()
        host = null
        instance = null
        super.onDestroy()
    }
}
