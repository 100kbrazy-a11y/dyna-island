package app.dynaisland.overlay

import android.content.Context
import android.content.Intent
import android.view.WindowManager
import androidx.core.content.ContextCompat
import app.dynaisland.DynaApp
import app.dynaisland.engine.Island
import app.dynaisland.engine.Perms
import app.dynaisland.service.IslandAccessibilityService
import app.dynaisland.service.IslandOverlayService

/**
 * The island is DRAWN by a regular "display over other apps" overlay window (fast, and it stays put), and is
 * CONTROLLED by the accessibility service (global actions, which app is in front, screenshots, lock, etc.).
 * If the overlay permission is missing, the accessibility service draws it as a fallback. Only one is ever shown.
 */
object Coordinator {
    private var a11yHost: OverlayHost? = null

    /** Called by the services / settings whenever something that affects drawing changes. */
    fun refresh(ctx: Context) = Island.onMain { doRefresh(ctx.applicationContext) }

    private fun doRefresh(ctx: Context) {
        val s = DynaApp.prefs
        val svc = IslandAccessibilityService.instance
        val useOverlay = s.enabled && s.mode != "ACCESSIBILITY" && Perms.overlay(ctx)
        val useA11y = s.enabled && !useOverlay && svc != null && s.mode != "OVERLAY"

        // accessibility-hosted island
        if (useA11y && svc != null) {
            if (a11yHost == null) a11yHost = OverlayHost(svc, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
            a11yHost?.show()
            a11yHost?.refreshGeometry()
        } else {
            a11yHost?.hide()
            if (svc == null) a11yHost = null
        }

        // overlay-permission island
        val intent = Intent(ctx, IslandOverlayService::class.java)
        if (useOverlay) {
            try { ContextCompat.startForegroundService(ctx, intent) } catch (_: Throwable) {}
        } else {
            ctx.stopService(intent)
        }
    }

    fun relayout() = Island.onMain {
        a11yHost?.refreshGeometry()
        IslandOverlayService.instance?.host?.refreshGeometry()
    }

    fun onA11yGone() = Island.onMain {
        a11yHost?.hide()
        a11yHost = null
    }
}
