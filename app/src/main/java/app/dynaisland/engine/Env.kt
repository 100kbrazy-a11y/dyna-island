package app.dynaisland.engine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Live facts about the device that the island reacts to. All values are Compose state. */
object Env {
    var landscape by mutableStateOf(false)
    var keyguardLocked by mutableStateOf(false)
    var foregroundPkg by mutableStateOf("")
    var fullscreen by mutableStateOf(false)
    var onHome by mutableStateOf(false)

    /** Camera cut-out size in dp (0 when the phone has none). */
    var cutoutWdp by mutableFloatStateOf(0f)
    var cutoutHdp by mutableFloatStateOf(0f)

    /** Bottom edge of the camera cut-out, in dp from the top of the screen. */
    var cutoutBottomDp by mutableFloatStateOf(0f)
    var screenWdp by mutableFloatStateOf(400f)

    /** Distance from the top of the screen to the top of the pill, in dp. The overlay window itself starts at y = 0. */
    var pillTopDp by mutableFloatStateOf(4f)

    var homePackages: Set<String> = emptySet()
}
