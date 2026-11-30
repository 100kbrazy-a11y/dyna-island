package app.dynaisland.engine

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import app.dynaisland.DynaApp
import app.dynaisland.data.ActivityAction
import app.dynaisland.data.IslandActivity
import app.dynaisland.data.Kind
import app.dynaisland.data.Tone

/** Flashlight control + live "flashlight is on" activity. */
object Torch {
    /** Compose state so the flashlight control can light up while it is on. */
    var on by androidx.compose.runtime.mutableStateOf(false)
    /** Brightness 1..[max] while on (Android 13+ phones that support it, like Pixels). */
    var level by androidx.compose.runtime.mutableIntStateOf(1)
    var max by androidx.compose.runtime.mutableIntStateOf(1)
    private var cameraId: String? = null
    private var registered = false

    private fun manager(ctx: Context) = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private fun findId(ctx: Context): String? {
        cameraId?.let { return it }
        return try {
            val m = manager(ctx)
            m.cameraIdList.firstOrNull { id ->
                val c = m.getCameraCharacteristics(id)
                c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }.also { id ->
                cameraId = id
                if (id != null && android.os.Build.VERSION.SDK_INT >= 33) {
                    max = (m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1).coerceAtLeast(1)
                    level = (m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) ?: max).coerceIn(1, max)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun register(ctx: Context) {
        if (registered) return
        registered = true
        try {
            manager(ctx).registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchStrengthLevelChanged(id: String, newStrengthLevel: Int) {
                    if (id == findId(ctx)) level = newStrengthLevel.coerceAtLeast(1)
                }

                override fun onTorchModeChanged(id: String, enabled: Boolean) {
                    if (id != findId(ctx)) return
                    on = enabled
                    if (enabled && DynaApp.prefs.flashEnabled) {
                        Island.post(
                            IslandActivity(
                                id = "flash", kind = Kind.FLASH, title = "Flashlight", text = "On", glyph = "🔦",
                                accent = 0xFFFFD60A.toInt(),
                                actions = listOf(ActivityAction("Turn off", Tone.BAD) { set(ctx, false) }),
                            ),
                            spotlight = true,
                        )
                    } else {
                        Island.remove("flash")
                    }
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: Throwable) {
        }
    }

    fun set(ctx: Context, enable: Boolean) {
        val id = findId(ctx) ?: return
        try { manager(ctx).setTorchMode(id, enable) } catch (_: Throwable) {}
    }

    fun toggle(ctx: Context) = set(ctx, !on)

    val adjustable: Boolean get() = android.os.Build.VERSION.SDK_INT >= 33 && max > 1

    /** Sets the brightness (and turns the light on). */
    fun setLevel(ctx: Context, lv: Int) {
        val id = findId(ctx) ?: return
        val v = lv.coerceIn(1, max)
        level = v
        if (android.os.Build.VERSION.SDK_INT >= 33 && max > 1) {
            try { manager(ctx).turnOnTorchWithStrengthLevel(id, v) } catch (_: Throwable) {}
        } else {
            set(ctx, true)
        }
    }
}
