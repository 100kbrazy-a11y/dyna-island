package app.dynaisland.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import app.dynaisland.DynaApp
import app.dynaisland.service.IslandAccessibilityService
import app.dynaisland.service.IslandOverlayService

/**
 * "Perfect" banner mode. Android doesn't let normal apps turn off other apps' pop-up banners, but with the
 * WRITE_SECURE_SETTINGS permission (granted once over adb) Dyna Island can switch the system's heads-up
 * banners off while the island is on screen. Notifications then go straight to the shade, untouched,
 * and the island shows them instead of the banner. Banners come back whenever the island can't show.
 */
object Popups {
    private const val KEY = "heads_up_notifications_enabled"
    const val ADB = "adb shell pm grant app.dynaisland android.permission.WRITE_SECURE_SETTINGS"

    fun perfect(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Turn system banners off while the island is visible and hiding them is wanted; on otherwise. */
    fun sync(ctx: Context) {
        if (!perfect(ctx)) return
        val s = DynaApp.prefs
        val islandUp = s.enabled && (IslandAccessibilityService.instance != null || IslandOverlayService.instance != null)
        val hidden = (s.hideLandscape && Env.landscape) ||
            (s.hideOnHome && Env.onHome) ||
            (Env.foregroundPkg.isNotEmpty() && Env.foregroundPkg in s.hiddenApps())
        val banners = if (s.hidePopups && islandUp && !hidden) 0 else 1
        try {
            if (Settings.Global.getInt(ctx.contentResolver, KEY, 1) != banners) {
                Settings.Global.putInt(ctx.contentResolver, KEY, banners)
            }
        } catch (_: Throwable) {
        }
    }

    /** Always give the user their banners back (used when the island is turned off). */
    fun restore(ctx: Context) {
        if (!perfect(ctx)) return
        try { Settings.Global.putInt(ctx.contentResolver, KEY, 1) } catch (_: Throwable) {}
    }
}
