package app.dynaisland

import android.app.Application
import app.dynaisland.data.Prefs
import app.dynaisland.engine.Env
import app.dynaisland.engine.AppInfo
import app.dynaisland.engine.Island
import app.dynaisland.engine.Monitors
import app.dynaisland.overlay.Coordinator

class DynaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        Env.appCtx = this
        prefs.migrate()
        Island.init(this)
        Env.homePackages = AppInfo.homePackages(this)
        Monitors.start(this)
        Coordinator.refresh(this)
    }

    companion object {
        lateinit var prefs: Prefs
    }
}
