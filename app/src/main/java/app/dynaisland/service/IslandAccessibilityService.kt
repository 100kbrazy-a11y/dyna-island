package app.dynaisland.service

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import app.dynaisland.engine.AppInfo
import app.dynaisland.engine.Env
import app.dynaisland.overlay.Coordinator

/**
 * Hosts the island overlay (TYPE_ACCESSIBILITY_OVERLAY draws above everything, even without the overlay permission),
 * tells the island which app is in front so it can hide itself where you want, and performs global actions
 * such as back / home / screenshot for custom controls. It never reads screen content.
 */
class IslandAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var instance: IslandAccessibilityService? = null
    }

    private var keyboardPkg: String = ""

    override fun onServiceConnected() {
        instance = this
        Env.homePackages = AppInfo.homePackages(this)
        keyboardPkg = currentKeyboard()
        Coordinator.refresh(applicationContext)
    }

    private fun currentKeyboard(): String = try {
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/').orEmpty()
    } catch (_: Throwable) {
        ""
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == "com.android.systemui" || pkg == keyboardPkg || pkg == "android") return
        if (pkg != Env.foregroundPkg) {
            Env.foregroundPkg = pkg
            Env.onHome = pkg in Env.homePackages
            app.dynaisland.engine.Popups.sync(applicationContext)
        }
    }

    override fun onInterrupt() {}

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Coordinator.relayout()
        app.dynaisland.engine.Popups.sync(applicationContext)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        Coordinator.onA11yGone()
        Coordinator.refresh(applicationContext)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }
}
