package app.dynaisland.engine

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import app.dynaisland.MainActivity
import app.dynaisland.data.ActionType
import app.dynaisland.data.ControlItem
import app.dynaisland.data.IslandActivity
import app.dynaisland.data.Kind
import app.dynaisland.service.IslandAccessibilityService

/** Runs gestures and custom controls. Works for the real island and for the in-app preview. */
object Actions {
    fun run(ctx: Context, item: ControlItem, a: IslandActivity?, st: IslandState = Island.state, preview: Boolean = false) {
        val app = ctx.applicationContext
        when (item.type) {
            ActionType.NONE -> {}
            ActionType.EXPAND -> Island.setExpanded(st, true)
            ActionType.COLLAPSE -> Island.setExpanded(st, false)
            ActionType.DISMISS_CURRENT -> {
                val cur = a ?: st.ordered().firstOrNull()
                if (cur != null) {
                    // Dismissing something that has its own lifecycle (timer, flashlight) also stops it.
                    if (cur.id.startsWith("timer:") && !preview) TimerEngine.cancel(cur.id) else Island.removeFrom(st, cur.id)
                }
            }
            ActionType.NEXT_ACTIVITY -> Island.cycle(st, 1)
            ActionType.PREV_ACTIVITY -> Island.cycle(st, -1)
            ActionType.SMART_NEXT -> if (a?.kind == Kind.MEDIA) { if (!preview) MediaWatcher.next() } else Island.cycle(st, 1)
            ActionType.SMART_PREV -> if (a?.kind == Kind.MEDIA) { if (!preview) MediaWatcher.previous() } else Island.cycle(st, -1)
            ActionType.OPEN_ACTIVITY_APP -> {
                val cur = a ?: st.ordered().firstOrNull()
                if (cur != null && !preview) openActivityApp(app, cur)
                Island.setExpanded(st, false)
            }
            else -> if (!preview) system(app, item, a)
        }
    }

    private fun openActivityApp(ctx: Context, a: IslandActivity) {
        val open = a.open
        if (open != null) {
            try { open(); return } catch (_: Throwable) {}
        }
        val pkg = a.pkg ?: a.media?.packageName
        if (pkg != null) {
            val pi = a.media?.controller?.sessionActivity
            if (pi != null) {
                try { pi.send(); return } catch (_: Throwable) {}
            }
            AppInfo.launch(ctx, pkg)
        }
    }

    private fun a11y(ctx: Context, action: Int) {
        val svc = IslandAccessibilityService.instance
        if (svc == null) {
            toast(ctx, "Turn on the Dyna Island accessibility service for this action")
            return
        }
        svc.performGlobalAction(action)
    }

    private fun toast(ctx: Context, msg: String) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }

    private fun system(ctx: Context, item: ControlItem, a: IslandActivity?) {
        val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        when (item.type) {
            ActionType.PLAY_PAUSE -> MediaWatcher.togglePlayPause()
            ActionType.MEDIA_NEXT -> MediaWatcher.next()
            ActionType.MEDIA_PREV -> MediaWatcher.previous()
            ActionType.OPEN_SETTINGS -> {
                Island.setExpanded(false)
                ctx.startActivity(
                    Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                )
            }
            ActionType.FLASHLIGHT -> Torch.toggle(ctx)
            ActionType.SCREENSHOT ->
                if (Build.VERSION.SDK_INT >= 28) a11y(ctx, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                else toast(ctx, "Screenshot needs Android 9 or newer")
            ActionType.LOCK_SCREEN ->
                if (Build.VERSION.SDK_INT >= 28) {
                    Island.setExpanded(false)
                    a11y(ctx, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                }
                else toast(ctx, "Lock screen needs Android 9 or newer")
            ActionType.BACK -> a11y(ctx, AccessibilityService.GLOBAL_ACTION_BACK)
            ActionType.HOME -> a11y(ctx, AccessibilityService.GLOBAL_ACTION_HOME)
            ActionType.RECENTS -> a11y(ctx, AccessibilityService.GLOBAL_ACTION_RECENTS)
            ActionType.NOTIFICATIONS -> a11y(ctx, AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            ActionType.QUICK_SETTINGS -> a11y(ctx, AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            ActionType.POWER_MENU -> a11y(ctx, AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            ActionType.VOLUME_UP -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            ActionType.VOLUME_DOWN -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            ActionType.RINGER -> {
                // a plain toggle: sound on <-> vibrate. The button's icon shows which one you're in.
                try {
                    audio.ringerMode = if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                        AudioManager.RINGER_MODE_VIBRATE
                    } else {
                        AudioManager.RINGER_MODE_NORMAL
                    }
                    Env.ringerMode = audio.ringerMode
                } catch (_: Throwable) {
                    toast(ctx, "Couldn't change the ringer mode")
                }
            }
            ActionType.TIMER_1 -> TimerEngine.startCountdown(ctx, 60_000L, "1 minute")
            ActionType.TIMER_5 -> TimerEngine.startCountdown(ctx, 5 * 60_000L, "5 minutes")
            ActionType.TIMER_10 -> TimerEngine.startCountdown(ctx, 10 * 60_000L, "10 minutes")
            ActionType.STOPWATCH -> TimerEngine.startStopwatch(ctx)
            ActionType.CAMERA -> try {
                ctx.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Throwable) {
                toast(ctx, "No camera app found")
            }
            ActionType.OPEN_APP ->
                if (item.param.isBlank() || !AppInfo.launch(ctx, item.param)) toast(ctx, "App not found")
            ActionType.OPEN_URL -> try {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.param)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Throwable) {
                toast(ctx, "Couldn't open that link")
            }
            else -> {}
        }
    }
}
