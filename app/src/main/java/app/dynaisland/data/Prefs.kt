package app.dynaisland.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import kotlin.reflect.KProperty

/** A SharedPreferences-backed value that is also Compose state, so the UI and the live overlay update instantly. */
@Suppress("UNCHECKED_CAST")
class Pref<T : Any>(
    private val sp: SharedPreferences,
    private val key: String,
    private val def: T,
) {
    private var state: T by mutableStateOf(read())

    private fun read(): T = when (def) {
        is Boolean -> sp.getBoolean(key, def) as T
        is Int -> sp.getInt(key, def) as T
        is Float -> sp.getFloat(key, def) as T
        is String -> (sp.getString(key, def) ?: def) as T
        else -> def
    }

    operator fun getValue(thisRef: Any?, property: KProperty<*>): T = state

    operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        state = value
        val e = sp.edit()
        when (value) {
            is Boolean -> e.putBoolean(key, value)
            is Int -> e.putInt(key, value)
            is Float -> e.putFloat(key, value)
            is String -> e.putString(key, value)
            else -> {}
        }
        e.apply()
    }
}

data class AppRule(val pkg: String, val enabled: Boolean = true, val accent: Int = 0)

class Prefs(ctx: Context) {
    private val sp: SharedPreferences = ctx.getSharedPreferences("dyna_settings", Context.MODE_PRIVATE)
    private fun <T : Any> p(key: String, def: T) = Pref(sp, key, def)

    // ---- general
    var enabled: Boolean by p("enabled", true)
    var mode: String by p("mode", "AUTO") // AUTO | ACCESSIBILITY | OVERLAY
    var startOnBoot: Boolean by p("startOnBoot", true)
    var haptics: Boolean by p("haptics", true)
    var onboardingDone: Boolean by p("onboardingDone", false)
    var allowExternal: Boolean by p("allowExternal", true)
    var schema: Int by p("schema", 1)
    var hidePopups: Boolean by p("hidePopups", true)
    var systemColors: Boolean by p("systemColors", true)
    var useClockApp: Boolean by p("useClockApp", true)
    var realViz: Boolean by p("realViz", true)
    /** Without perfect mode: tuck banners away by snoozing them (they come back to the shade later). Off by default. */
    var tuckBanners: Boolean by p("tuckBanners", false)
    /** Notifications stay in the island until you pop them (hold one in the open island). */
    var keepNotifs: Boolean by p("keepNotifs", true)
    var hideMinutes: Int by p("hideMinutes", 2)

    // ---- position & size
    var autoAlign: Boolean by p("autoAlign", true)
    var autoSize: Boolean by p("autoSize", false)
    var offsetX: Int by p("offsetX", 0)
    /** Fine-tunes the music ring around the camera, in dp from the pill's centre. */
    var ringOffsetX: Float by p("ringOffsetX", -1.5f)
    var offsetY: Int by p("offsetY", 0)
    var idleW: Int by p("idleW", 96)
    var idleH: Int by p("idleH", 32)
    var compactW: Int by p("compactW", 186)
    var expandedW: Int by p("expandedW", 336)
    var scale: Int by p("scale", 100)
    var textScale: Int by p("textScale", 100)
    var idleMode: String by p("idleMode", "MINI") // MINI | HIDDEN

    // ---- style
    var preset: String by p("preset", "IOS")
    var bgColor: Int by p("bgColor", 0xFF000000.toInt())
    var bgAlpha: Int by p("bgAlpha", 100)
    var roundness: Int by p("roundness", 100)
    var accentMode: String by p("accentMode", "AUTO") // AUTO | FIXED
    var accent: Int by p("accent", 0xFF0A84FF.toInt())
    var borderMode: String by p("borderMode", "NONE") // NONE | ACCENT | GRADIENT
    var waveform: Boolean by p("waveform", true)

    // ---- motion
    var damping: Float by p("damping", 0.9f)
    var stiffness: Float by p("stiffness", 800f)
    var autoCollapseSec: Int by p("autoCollapseSec", 10)
    var peekSec: Int by p("peekSec", 5)
    var bubble: Boolean by p("bubble", true)

    // ---- activities
    var notifEnabled: Boolean by p("notifEnabled", true)
    var mediaEnabled: Boolean by p("mediaEnabled", true)
    var callEnabled: Boolean by p("callEnabled", true)
    var timerEnabled: Boolean by p("timerEnabled", true)
    var navEnabled: Boolean by p("navEnabled", true)
    var progressEnabled: Boolean by p("progressEnabled", true)
    var chargingEnabled: Boolean by p("chargingEnabled", true)
    var lowBatteryEnabled: Boolean by p("lowBatteryEnabled", true)
    var volumeEnabled: Boolean by p("volumeEnabled", false)
    var ringerEnabled: Boolean by p("ringerEnabled", false)
    var btEnabled: Boolean by p("btEnabled", true)
    var airplaneEnabled: Boolean by p("airplaneEnabled", true)
    var dndEnabled: Boolean by p("dndEnabled", true)
    var flashEnabled: Boolean by p("flashEnabled", true)
    var popSilent: Boolean by p("popSilent", false)
    var showOngoing: Boolean by p("showOngoing", true)
    var chargingMode: String by p("chargingMode", "BRIEF") // BRIEF | KEEP
    var timerSound: Boolean by p("timerSound", true)
    var notifPrivacy: String by p("notifPrivacy", "SHOW") // SHOW | HIDE_TEXT
    var maxActivities: Int by p("maxActivities", 4)
    var keepPausedSec: Int by p("keepPausedSec", 300)

    // ---- visibility
    var hideLandscape: Boolean by p("hideLandscape", true)
    var hideFullscreen: Boolean by p("hideFullscreen", false)
    var hideOnHome: Boolean by p("hideOnHome", false)
    var showOnLock: Boolean by p("showOnLock", true)
    var hideApps: String by p("hideApps", "")

    // ---- gestures (active activity)
    var gTap: String by p("gTap", "OPEN_ACTIVITY_APP")
    var gDouble: String by p("gDouble", "PLAY_PAUSE")
    var gLong: String by p("gLong", "NONE")
    var gSwipeL: String by p("gSwipeL", "SMART_NEXT")
    var gSwipeR: String by p("gSwipeR", "SMART_PREV")
    var gSwipeDown: String by p("gSwipeDown", "EXPAND")
    var gSwipeUp: String by p("gSwipeUp", "DISMISS_CURRENT")

    // ---- gestures (idle pill)
    var iTap: String by p("iTap", "NONE")
    var iDouble: String by p("iDouble", "NOTIFICATIONS")
    var iLong: String by p("iLong", "NONE")
    var iSwipeDown: String by p("iSwipeDown", "EXPAND")

    // ---- custom controls
    var showControlsBar: Boolean by p("showControlsBar", true)
    var controls: String by p("controls", "FLASHLIGHT|\nTIMER_5|\nRINGER|\nLOCK_SCREEN|")

    // ---- apps & integrations
    var appRules: String by p("appRules", "")
    var trusted: String by p("trusted", "")

    // ---- helpers
    fun controlItems(): List<ControlItem> = controls.split('\n').mapNotNull { ControlItem.decode(it) }
    fun setControlItems(list: List<ControlItem>) { controls = list.joinToString("\n") { it.encode() } }

    fun gesture(raw: String): ControlItem = ControlItem.decode(raw) ?: ControlItem(ActionType.NONE)

    fun rules(): Map<String, AppRule> = appRules.lines().mapNotNull { line ->
        val parts = line.split('|')
        if (parts.size < 3 || parts[0].isBlank()) null
        else AppRule(parts[0], parts[1] == "1", parts[2].toIntOrNull() ?: 0)
    }.associateBy { it.pkg }

    fun rule(pkg: String): AppRule = rules()[pkg] ?: AppRule(pkg)

    fun setRule(r: AppRule) {
        val m = rules().toMutableMap()
        if (r.enabled && r.accent == 0) m.remove(r.pkg) else m[r.pkg] = r
        appRules = m.values.joinToString("\n") { "${it.pkg}|${if (it.enabled) 1 else 0}|${it.accent}" }
    }

    fun hiddenApps(): Set<String> = hideApps.lines().filter { it.isNotBlank() }.toSet()
    fun toggleHiddenApp(pkg: String) {
        val s = hiddenApps().toMutableSet()
        if (!s.add(pkg)) s.remove(pkg)
        hideApps = s.joinToString("\n")
    }

    fun trustedApps(): Set<String> = trusted.lines().filter { it.isNotBlank() }.toSet()
    fun toggleTrusted(pkg: String) {
        val s = trustedApps().toMutableSet()
        if (!s.add(pkg)) s.remove(pkg)
        trusted = s.joinToString("\n")
    }

    fun applyPreset(name: String) {
        preset = name
        when (name) {
            "IOS" -> {
                bgColor = 0xFF000000.toInt(); bgAlpha = 100; roundness = 100; borderMode = "NONE"
                damping = 0.8f; stiffness = 700f; waveform = true; accentMode = "AUTO"
            }
            "HYPER" -> {
                bgColor = 0xFF000000.toInt(); bgAlpha = 100; roundness = 100; borderMode = "NONE"
                damping = 0.85f; stiffness = 800f; waveform = true; accentMode = "AUTO"
            }
            "MINIMAL" -> {
                bgColor = 0xFF000000.toInt(); bgAlpha = 100; roundness = 85; borderMode = "NONE"
                damping = 0.95f; stiffness = 1000f; waveform = false; accentMode = "FIXED"
            }
        }
    }

    /** Backup: every stored value as JSON. */
    fun exportJson(): String {
        val o = JSONObject()
        for ((k, v) in sp.all) o.put(k, v)
        return o.toString(2)
    }

    /** Restore from [exportJson]. Returns false if the text is not valid. */
    fun importJson(text: String): Boolean = try {
        val o = JSONObject(text)
        val e = sp.edit()
        for (k in o.keys()) {
            when (val v = o.get(k)) {
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putInt(k, v.toInt())
                is Double -> e.putFloat(k, v.toFloat())
                is String -> e.putString(k, v)
            }
        }
        e.apply()
        true
    } catch (t: Throwable) {
        false
    }

    fun reset() { sp.edit().clear().apply() }

    /** 0.1.1: the first version sized the island from the camera cut-out box, which was far too big. Reset those values once. */
    fun migrate() {
        migrateOld()
        if (schema < 7) {
            // 0.2.1: pure black so the pill blends into the camera hole; four controls without the screenshot one
            bgColor = 0xFF000000.toInt(); bgAlpha = 100; borderMode = "NONE"
            controls = controls.split("\n").filter { it.isNotBlank() && !it.startsWith("SCREENSHOT") }.joinToString("\n")
            schema = 7
        }
        if (schema < 8) {
            keepPausedSec = 300 // paused music stays until the app closes
            schema = 8
        }
        if (schema < 9) {
            // press and hold opens Dyna Island's settings (unless you'd set something else)
            if (gLong == "NONE") gLong = "OPEN_SETTINGS"
            if (iLong == "NONE") iLong = "OPEN_SETTINGS"
            schema = 9
        }
    }

    private fun migrateOld() {
        if (schema >= 6) return
        if (schema >= 2) {
            hidePopups = true
            gLong = "NONE"; iLong = "NONE"; gSwipeL = "SMART_NEXT"; gSwipeR = "SMART_PREV"
            iSwipeDown = "EXPAND"; gSwipeDown = "EXPAND"
            ringerEnabled = false; damping = 0.9f; stiffness = 800f
            schema = 6
            return
        }
        sp.edit()
            .remove("autoSize").remove("idleW").remove("idleH").remove("compactW").remove("expandedW")
            .remove("damping").remove("stiffness").remove("showOngoing")
            .remove("iDouble").remove("iLong").remove("iSwipeDown")
            .apply()
        autoSize = false; idleW = 96; idleH = 32; compactW = 186; expandedW = 336
        damping = 0.8f; stiffness = 700f; showOngoing = true
        iDouble = "NOTIFICATIONS"; iLong = "EXPAND"; iSwipeDown = "EXPAND"
        hidePopups = true
        ringerEnabled = false
        schema = 6
    }
}
