package app.dynaisland.engine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Live facts about the device that the island reacts to. All values are Compose state. */
object Env {
    var landscape by mutableStateOf(false)
    var keyguardLocked by mutableStateOf(false)
    var foregroundPkg by mutableStateOf("")
    var fullscreen by mutableStateOf(false)
    var onHome by mutableStateOf(false)

    /** The notification shade / quick settings is pulled down. */
    var shadeOpen by mutableStateOf(false)

    /** Current AudioManager ringer mode, so controls can show the real status. */
    var ringerMode by androidx.compose.runtime.mutableIntStateOf(2)

    /** Camera cut-out size in dp (0 when the phone has none). */
    var cutoutWdp by mutableFloatStateOf(0f)
    var cutoutHdp by mutableFloatStateOf(0f)

    /** Bottom edge of the camera cut-out, in dp from the top of the screen. */
    var cutoutBottomDp by mutableFloatStateOf(0f)
    var screenWdp by mutableFloatStateOf(400f)
    var screenHdp by mutableFloatStateOf(800f)

    /** Horizontal offset of the pill from the screen centre (camera position + user nudge), in dp. */
    var pillOffsetXdp by mutableFloatStateOf(0f)

    /** Distance from the top of the screen to the top of the pill, in dp. The overlay window itself starts at y = 0. */
    var pillTopDp by mutableFloatStateOf(4f)

    var homePackages: Set<String> = emptySet()

    var appCtx: android.content.Context? = null

    /**
     * The phone's Material You colour (Android 12+). [n] picks accent 1 (main), 2 (neutral-ish) or 3 (tertiary).
     * Light tone for the dark island, a mid tone for fills in the settings app. Null on older phones.
     */
    fun systemAccent(n: Int = 1, light: Boolean = true): Color? {
        val c = appCtx ?: return null
        if (android.os.Build.VERSION.SDK_INT < 31) return null
        val id = when (n) {
            2 -> if (light) android.R.color.system_accent2_200 else android.R.color.system_accent2_500
            3 -> if (light) android.R.color.system_accent3_200 else android.R.color.system_accent3_500
            else -> if (light) android.R.color.system_accent1_200 else android.R.color.system_accent1_500
        }
        return try { Color(c.getColor(id)) } catch (_: Throwable) { null }
    }
}
