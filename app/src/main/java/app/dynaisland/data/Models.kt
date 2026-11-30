package app.dynaisland.data

import android.graphics.Bitmap
import android.media.session.MediaController

enum class Kind(val priority: Int, val glyph: String, val color: Long) {
    CALL(100, "📞", 0xFF34C759),
    TIMER(70, "⏱️", 0xFFFF9F0A),
    NAV(60, "🧭", 0xFF0A84FF),
    EXTERNAL(55, "✨", 0xFFBF5AF2),
    MEDIA(50, "🎵", 0xFFFF375F),
    PROGRESS(40, "⬇️", 0xFF30D5C8),
    FLASH(35, "🔦", 0xFFFFD60A),
    CHARGING(30, "⚡", 0xFF34C759),
    NOTIF(25, "🔔", 0xFF0A84FF),
    SYSTEM(20, "⚙️", 0xFF8E8E93),
}

enum class Tone { NEUTRAL, GOOD, BAD }

data class ActivityAction(val label: String, val tone: Tone = Tone.NEUTRAL, val run: () -> Unit)

/** Snapshot of a playing media session. Position is extrapolated in the UI from [stamp]. */
class MediaData(
    val controller: MediaController?,
    val packageName: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val position: Long,
    val duration: Long,
    val speed: Float,
    val stamp: Long,
)

data class IslandActivity(
    val id: String,
    val kind: Kind,
    val pkg: String? = null,
    val appName: String = "",
    val title: String = "",
    val text: String = "",
    val glyph: String? = null,
    val icon: Bitmap? = null,
    val art: Bitmap? = null,
    val accent: Int = 0,
    val progress: Float = -1f,
    val indeterminate: Boolean = false,
    // timers / calls
    val timerEnd: Long = 0L,
    val timerStart: Long = 0L,
    val countDown: Boolean = false,
    val timerPaused: Boolean = false,
    val timerFrozenMs: Long = 0L,
    val timerTotalMs: Long = 0L,
    // lifecycle
    val transient: Boolean = false,
    val expiresAt: Long = 0L,
    val alert: Boolean = false,
    val boost: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    // behaviour
    val actions: List<ActivityAction> = emptyList(),
    val open: (() -> Unit)? = null,
    val reply: ((String) -> Unit)? = null,
    val media: MediaData? = null,
    /** A conversation's recent messages, oldest first (messaging notifications stack into one entry). */
    val messages: List<ChatLine> = emptyList(),
)

/** One message in a stacked conversation. */
data class ChatLine(val sender: String, val text: String, val time: Long, val me: Boolean = false)

/** One configurable control or gesture binding: an action plus an optional parameter (package name, URL...). */
data class ControlItem(val type: ActionType, val param: String = "") {
    fun encode(): String = "${type.name}|$param"

    companion object {
        fun decode(raw: String): ControlItem? {
            if (raw.isBlank()) return null
            val i = raw.indexOf('|')
            val name = if (i >= 0) raw.substring(0, i) else raw
            val param = if (i >= 0) raw.substring(i + 1) else ""
            val t = ActionType.values().firstOrNull { it.name == name } ?: return null
            return ControlItem(t, param)
        }
    }
}

enum class ActionType(
    val label: String,
    val glyph: String,
    val needsParam: Boolean = false,
    val needsA11y: Boolean = false,
    val inBar: Boolean = true,
) {
    NONE("Do nothing", "🚫", inBar = false),
    EXPAND("Expand the island", "↕️", inBar = false),
    COLLAPSE("Collapse the island", "🔽", inBar = false),
    DISMISS_CURRENT("Dismiss current activity", "✖️", inBar = false),
    NEXT_ACTIVITY("Next activity", "➡️", inBar = false),
    PREV_ACTIVITY("Previous activity", "⬅️", inBar = false),
    SMART_NEXT("Next track (or next activity)", "⏭️", inBar = false),
    SMART_PREV("Previous track (or previous activity)", "⏮️", inBar = false),
    OPEN_ACTIVITY_APP("Open the activity's app", "↗️", inBar = false),
    PLAY_PAUSE("Play / pause music", "⏯️"),
    MEDIA_NEXT("Next track", "⏭️"),
    MEDIA_PREV("Previous track", "⏮️"),
    OPEN_SETTINGS("Open Dyna Island settings", "⚙️"),
    FLASHLIGHT("Flashlight", "🔦"),
    SCREENSHOT("Screenshot", "📸", needsA11y = true),
    LOCK_SCREEN("Lock screen", "🔒", needsA11y = true),
    BACK("Back", "◀️", needsA11y = true),
    HOME("Home", "🏠", needsA11y = true),
    RECENTS("Recent apps", "🗂️", needsA11y = true),
    NOTIFICATIONS("Notification shade", "🔔", needsA11y = true),
    QUICK_SETTINGS("Quick settings", "🎛️", needsA11y = true),
    POWER_MENU("Power menu", "⏻", needsA11y = true),
    VOLUME_UP("Volume up", "🔊"),
    VOLUME_DOWN("Volume down", "🔉"),
    RINGER("Sound / vibrate toggle", "📳"),
    TIMER_1("Start 1 min timer", "⏱️"),
    TIMER_5("Start 5 min timer", "⏲️"),
    TIMER_10("Start 10 min timer", "⏲️"),
    STOPWATCH("Start stopwatch", "⏱️"),
    CAMERA("Camera", "📷"),
    OPEN_APP("Open an app…", "🚀", needsParam = true),
    OPEN_URL("Open a link…", "🔗", needsParam = true),
}
