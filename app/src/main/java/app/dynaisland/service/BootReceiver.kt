package app.dynaisland.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.dynaisland.DynaApp
import app.dynaisland.overlay.Coordinator

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            if (DynaApp.prefs.startOnBoot) Coordinator.refresh(ctx.applicationContext)
        }
    }
}
