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
 * Picks how the island is drawn. With the accessibility service on, [CanvasHost] draws it in a window that never
 * resizes (smooth). Without it, a "display over other apps" window is used, which has to resize as the island
 * changes shape (works, but less smooth). Only one is ever shown.
 */
object Coordinator {
    private var a11yHost: CanvasHost? = null

    /** Called by the services / settings whenever something that affects drawing changes. */
    fun refresh(ctx: Context) = Island.onMain { doRefresh(ctx.applicationContext) }

    private fun doRefresh(ctx: Context) {
        val s = DynaApp.prefs
        val svc = IslandAccessibilityService.instance
        val useA11y = s.enabled && svc != null && s.mode != "OVERLAY"
        val useOverlay = s.enabled && !useA11y && s.mode != "ACCESSIBILITY" && Perms.overlay(ctx)

        // accessibility-hosted island
        if (useA11y && svc != null) {
            if (a11yHost == null) a11yHost = CanvasHost(svc)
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
        app.dynaisland.engine.Popups.sync(ctx)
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
