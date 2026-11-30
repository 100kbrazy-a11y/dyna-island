package app.dynaisland.engine

import android.app.KeyguardManager
import android.app.NotificationManager
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import app.dynaisland.DynaApp
import app.dynaisland.data.IslandActivity
import app.dynaisland.data.Kind

/** System events that become little live activities: charging, volume, ringer, Bluetooth, airplane, DND, flashlight... */
object Monitors {
    private var started = false
    private var appCtx: Context? = null

    fun start(ctx: Context) {
        if (started) return
        started = true
        val app = ctx.applicationContext
        appCtx = app
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(app, receiver, f, ContextCompat.RECEIVER_EXPORTED)
        Torch.register(app)
        try { Env.ringerMode = (app.getSystemService(Context.AUDIO_SERVICE) as AudioManager).ringerMode } catch (_: Throwable) {}
        updateKeyguard(app)
    }

    private fun updateKeyguard(ctx: Context) {
        val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        Env.keyguardLocked = km.isKeyguardLocked
    }

    private fun sys(id: String, glyph: String, title: String, text: String = "", accent: Long = 0, ms: Long = 0): IslandActivity =
        IslandActivity(
            id = id, kind = Kind.SYSTEM, glyph = glyph, title = title, text = text,
            accent = accent.toInt(), transient = true,
            expiresAt = if (ms > 0) System.currentTimeMillis() + ms else 0L,
        )

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val p = DynaApp.prefs
            if (!p.enabled) return
            when (i.action) {
                Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT -> {
                    // locking the phone always closes the island, so it's tidy when you turn it back on
                    if (i.action == Intent.ACTION_SCREEN_OFF) Island.setExpanded(false)
                    updateKeyguard(c)
                }

                Intent.ACTION_POWER_CONNECTED -> if (p.chargingEnabled) charging(c, i, fresh = true)
                Intent.ACTION_POWER_DISCONNECTED -> Island.remove("charging")
                Intent.ACTION_BATTERY_CHANGED -> {
                    if (p.chargingEnabled && p.chargingMode == "KEEP" && Island.get("charging") != null) charging(c, i, fresh = false)
                }
                Intent.ACTION_BATTERY_LOW -> if (p.lowBatteryEnabled) {
                    Island.post(sys("lowbat", "🪫", "Battery low", "Plug in soon", 0xFFFF453A, 6000))
                }

                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    Env.ringerMode = am.ringerMode
                    if (!p.ringerEnabled) return
                    val (g, t) = when (am.ringerMode) {
                        AudioManager.RINGER_MODE_SILENT -> "🔕" to "Silent"
                        AudioManager.RINGER_MODE_VIBRATE -> "📳" to "Vibrate"
                        else -> "🔔" to "Ring"
                    }
                    Island.post(sys("ringer", g, t, "", 0, 2500))
                }

                "android.media.VOLUME_CHANGED_ACTION" -> if (p.volumeEnabled) {
                    val stream = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                    if (stream == AudioManager.STREAM_MUSIC || stream == AudioManager.STREAM_RING) {
                        val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        val v = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", 0)
                        val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
                        val g = when {
                            v == 0 -> "🔇"
                            v * 3 < max -> "🔈"
                            v * 3 < max * 2 -> "🔉"
                            else -> "🔊"
                        }
                        Island.post(
                            sys("volume", g, if (stream == AudioManager.STREAM_RING) "Ringer volume" else "Volume", "${v * 100 / max}%", 0, 1800)
                                .copy(progress = v.toFloat() / max)
                        )
                    }
                }

                Intent.ACTION_AIRPLANE_MODE_CHANGED -> if (p.airplaneEnabled) {
                    val on = i.getBooleanExtra("state", false)
                    Island.post(sys("airplane", "✈️", "Airplane mode", if (on) "On" else "Off", 0xFFFF9F0A, 2500))
                }

                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> if (p.dndEnabled) {
                    val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    val on = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                    Island.post(sys("dnd", "🌙", "Do Not Disturb", if (on) "On" else "Off", 0xFF5E5CE6, 2500))
                }

                BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> if (p.btEnabled) {
                    val connected = i.action == BluetoothDevice.ACTION_ACL_CONNECTED
                    val dev = IntentCompat.getParcelableExtra(i, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    val name = try { dev?.name } catch (_: Throwable) { null }
                    val audio = try {
                        dev?.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO
                    } catch (_: Throwable) { false }
                    Island.post(
                        sys(
                            "bt:${dev?.address ?: "x"}", if (audio) "🎧" else "🔵",
                            name ?: "Bluetooth device", if (connected) "Connected" else "Disconnected",
                            0xFF0A84FF, 3500,
                        )
                    )
                }
            }
        }
    }

    private fun charging(c: Context, i: Intent, fresh: Boolean) {
        val bi = if (i.action == Intent.ACTION_BATTERY_CHANGED) i else c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bi?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bi?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plug = bi?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val status = bi?.getIntExtra(BatteryManager.EXTRA_STATUS, 0) ?: 0
        val pct = if (level >= 0) level * 100 / scale.coerceAtLeast(1) else 0
        val how = when (plug) {
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_AC -> "Fast charge"
            else -> "Plugged in"
        }
        val full = status == BatteryManager.BATTERY_STATUS_FULL || pct >= 100
        val keep = DynaApp.prefs.chargingMode == "KEEP"
        val a = IslandActivity(
            id = "charging", kind = Kind.CHARGING, glyph = "⚡",
            title = if (full) "Fully charged" else "Charging", text = "$pct% · $how",
            progress = pct / 100f, accent = 0xFF34C759.toInt(),
            transient = !keep,
        )
        Island.post(a, spotlight = fresh)
    }
}
