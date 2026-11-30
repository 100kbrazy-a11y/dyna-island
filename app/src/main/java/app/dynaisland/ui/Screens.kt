package app.dynaisland.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dynaisland.BuildConfig
import app.dynaisland.DynaApp
import app.dynaisland.MainActivity
import app.dynaisland.data.ActionType
import app.dynaisland.data.AppRule
import app.dynaisland.data.ControlItem
import app.dynaisland.engine.AppInfo
import app.dynaisland.engine.Env
import app.dynaisland.engine.Perms
import app.dynaisland.overlay.Coordinator
import app.dynaisland.service.ExternalReceiver

data class PermState(
    val a11y: Boolean,
    val overlay: Boolean,
    val notifAccess: Boolean,
    val post: Boolean,
    val battery: Boolean,
    val bt: Boolean,
) {
    val canDraw: Boolean get() = a11y || overlay
    val ready: Boolean get() = canDraw && notifAccess
}

@Composable
fun rememberPermState(): PermState {
    val ctx = LocalContext.current
    val tick = MainActivity.resumeTick
    return remember(tick) {
        PermState(
            Perms.accessibility(ctx), Perms.overlay(ctx), Perms.notificationAccess(ctx),
            Perms.postNotifications(ctx), Perms.batteryUnrestricted(ctx), Perms.bluetooth(ctx),
        )
    }
}

@Composable
fun StatusPill(ok: Boolean, yes: String, no: String) {
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).background(if (ok) Good.copy(alpha = 0.18f) else Warn.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp)
    ) { Text(if (ok) yes else no, color = if (ok) Good else Warn, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun PermRow(glyph: String, title: String, desc: String, granted: Boolean, action: String, optional: Boolean = false, onAction: () -> Unit) {
    Row2(title, desc, glyph, onClick = if (granted) null else onAction) {
        if (granted) StatusPill(true, "On", "")
        else SmallButton(if (optional) "Optional · $action" else action, Blue, onAction)
    }
}

/** All the permission cards, shared by setup and the home screen. */
@Composable
fun PermissionCards(p: PermState) {
    val ctx = LocalContext.current
    val askPost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val askBt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    Card(
        "Show the island",
        "Pick one. Accessibility draws over everything and enables back / home / screenshot controls. " +
            "On Android 13+ a sideloaded app may need “Allow restricted settings” first (App info → ⋮ menu).",
    ) {
        PermRow("♿", "Accessibility service", "Draws above every app, tracks the app in front, powers system controls", p.a11y, "Enable") {
            Perms.openAccessibility(ctx)
        }
        Divider()
        PermRow("🪟", "Display over other apps", "Alternative without accessibility", p.overlay, "Allow", optional = p.a11y) {
            Perms.openOverlay(ctx)
        }
        if (!p.a11y) {
            Divider()
            Row2("Can't turn it on?", "Android blocks sideloaded apps until you allow restricted settings.", "🔓", onClick = { Perms.openAppInfo(ctx) }) {
                SmallButton("App info") { Perms.openAppInfo(ctx) }
            }
        }
    }
    Card("Live activities", "Needed for music, calls, messages, timers and downloads.") {
        PermRow("🔔", "Notification access", "Lets the island read notifications and music sessions", p.notifAccess, "Allow") {
            Perms.openNotificationAccess(ctx)
        }
        Divider()
        PermRow("📣", "Post notifications", "Needed by Android for the background service", p.post, "Allow", optional = true) {
            askPost.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        Divider()
        PermRow("🎧", "Bluetooth names", "Show which headphones connected", p.bt, "Allow", optional = true) {
            askBt.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
        }
        Divider()
        PermRow("🔋", "Unrestricted battery", "Keeps the island alive on aggressive phones", p.battery, "Allow", optional = true) {
            Perms.requestBattery(ctx)
        }
    }
}

// ============================================================ HOME

@Composable
fun HomeScreen(go: (String) -> Unit) {
    val s = DynaApp.prefs
    val ctx = LocalContext.current
    val p = rememberPermState()
    Screen("Dyna Island", null) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusPill(p.ready && s.enabled, "Running", if (!p.canDraw) "Needs setup" else if (!p.notifAccess) "Needs notification access" else "Paused")
        }
        LivePreview(first = "Music", cycle = false)
        Card {
            SwitchRow("Dyna Island", "Turn the whole island on or off", "🏝️", s.enabled) {
                s.enabled = it
                Coordinator.refresh(ctx)
            }
        }
        if (!p.ready) PermissionCards(p)
        Card("Make it yours") {
            NavRow("Style", "Presets, colour, border, glow", "🎨", "style", go); Divider()
            NavRow("Position & size", "Camera alignment, scale, idle look", "📐", "layout", go); Divider()
            NavRow("Motion", "Spring, timings, haptics", "🌀", "motion", go); Divider()
            NavRow("Live activities", "Choose what the island shows", "⚡", "activities", go); Divider()
            NavRow("Gestures", "Tap, swipe, long-press actions", "👆", "gestures", go); Divider()
            NavRow("Custom controls", "Build your own quick-action bar", "🎛️", "controls", go); Divider()
            NavRow("Apps", "Per-app rules and colours", "📱", "apps", go); Divider()
            NavRow("Visibility", "When to hide the island", "🙈", "visibility", go)
        }
        Card("Works with") {
            NavRow("Integrations", "Strata Music, Home launcher, your own apps", "🔗", "integrations", go); Divider()
            NavRow("Setup & permissions", "Re-run the welcome guide or fix a permission", "🧭", "setup", go); Divider()
            NavRow("Advanced", "Engine mode, backup, reset", "🛠️", "advanced", go); Divider()
            NavRow("About & updates", "Version ${BuildConfig.VERSION_NAME}", "ℹ️", "about", go)
        }
    }
}

@Composable
fun NavRow(title: String, desc: String, glyph: String, to: String, go: (String) -> Unit) {
    Row2(title, desc, glyph, onClick = { go(to) }) { Text("›", color = Muted, fontSize = 22.sp) }
}

// ============================================================ STYLE

@Composable
fun StyleScreen(back: () -> Unit) {
    val s = DynaApp.prefs
    Screen("Style", back) {
        LivePreview(first = "Music", height = 300.dp)
        Card("Look") {
            ChoiceRow(
                "Preset", "Start from a look, then tweak anything below.",
                listOf("IOS" to "iOS", "HYPER" to "HyperOS", "MINIMAL" to "Minimal", "CUSTOM" to "Custom"), s.preset,
            ) { if (it == "CUSTOM") s.preset = "CUSTOM" else s.applyPreset(it) }
            Divider()
            ColorRow("Island colour", s.bgColor, listOf(0xFF000000, 0xFF0B0B10, 0xFF1C1C1E, 0xFF14213D, 0xFF2B1B3D, 0xFF10261C, 0xFF3A0F1A).map { it.toInt() }) {
                s.bgColor = it; s.preset = "CUSTOM"
            }
            Divider()
            IntSlider("Opacity", s.bgAlpha, 40, 100, "%") { s.bgAlpha = it; s.preset = "CUSTOM" }
            Divider()
            IntSlider("Roundness", s.roundness, 0, 100, "%", "Lower = squarer corners") { s.roundness = it; s.preset = "CUSTOM" }
        }
        Card("Accent & border") {
            SwitchRow("Match my phone's colours", "Follows your Material You wallpaper colours. Turn off to pick your own.", "🎨", s.systemColors) { s.systemColors = it }
            Divider()
            ChoiceRow(
                "Accent colour", "Auto picks it from album art, the app or the activity.",
                listOf("AUTO" to "Auto", "FIXED" to "Always the same"), s.accentMode,
            ) { s.accentMode = it }
            if (s.accentMode == "FIXED") { Divider(); ColorRow("Accent", s.accent) { s.accent = it } }
            Divider()
            ChoiceRow(
                "Border", null,
                listOf("NONE" to "None", "ACCENT" to "Accent", "GRADIENT" to "Gradient glow"), s.borderMode,
            ) { s.borderMode = it; s.preset = "CUSTOM" }
            Divider()
            SwitchRow("Music equalizer", "Animated bars while music plays", "📶", s.waveform) { s.waveform = it }
        }
    }
}

// ============================================================ LAYOUT

@Composable
fun LayoutControls() {
    val s = DynaApp.prefs
    LaunchedEffect(s.offsetX, s.offsetY, s.autoAlign, s.autoSize, s.idleH, s.idleW, s.scale) { Coordinator.relayout() }
    Card("Position", "With a punch-hole or notch camera the island hugs the camera automatically.") {
        SwitchRow("Align to the camera", "Detects your cut-out and sits on top of it", "📷", s.autoAlign) { s.autoAlign = it }
        Divider()
        SwitchRow("Match the camera size", "Idle pill follows the cut-out's size", "🎯", s.autoSize) { s.autoSize = it }
        Divider()
        IntSlider("Move left / right", s.offsetX, -200, 200, " dp") { s.offsetX = it }
        Divider()
        SliderRow("Camera ring left / right", s.ringOffsetX, -10f..10f, "%.1f dp".format(s.ringOffsetX), "Centres the music ring on your camera hole") {
            s.ringOffsetX = (Math.round(it * 2f) / 2f)
        }
        Divider()
        IntSlider("Move up / down", s.offsetY, -30, 160, " dp") { s.offsetY = it }
        if (Env.cutoutWdp > 0f) {
            Divider()
            Row2("Camera detected", "${Env.cutoutWdp.toInt()} × ${Env.cutoutHdp.toInt()} dp cut-out")
        }
    }
}

@Composable
fun LayoutScreen(back: () -> Unit) {
    val s = DynaApp.prefs
    Screen("Position & size", back) {
        LivePreview(first = "Music", height = 300.dp)
        LayoutControls()
        Card("Size") {
            if (!s.autoSize) {
                IntSlider("Idle width", s.idleW, 60, 220, " dp") { s.idleW = it }
                Divider()
                IntSlider("Idle height", s.idleH, 20, 60, " dp") { s.idleH = it }
                Divider()
            }
            IntSlider("Compact width", s.compactW, 150, 320, " dp", "Width while something is live") { s.compactW = it }
            Divider()
            IntSlider("Expanded width", s.expandedW, 260, 440, " dp") { s.expandedW = it }
            Divider()
            IntSlider("Overall scale", s.scale, 70, 140, "%") { s.scale = it }
            Divider()
            IntSlider("Text size", s.textScale, 80, 130, "%") { s.textScale = it }
        }
        Card("When nothing is happening") {
            ChoiceRow(
                "Idle look", "A small black pill over the camera makes it feel like the real thing.",
                listOf("MINI" to "Show the pill", "HIDDEN" to "Hide completely"), s.idleMode,
            ) { s.idleMode = it }
        }
    }
}

// ============================================================ MOTION

@Composable
fun MotionScreen(back: () -> Unit) {
    val s = DynaApp.prefs
    Screen("Motion", back) {
        LivePreview(first = "Message", height = 300.dp)
        Card("Spring") {
            ChoiceRow(
                "Feel", null,
                listOf("bouncy" to "Bouncy", "smooth" to "Smooth", "snappy" to "Snappy"),
                when {
                    s.damping < 0.7f -> "bouncy"; s.damping < 0.9f -> "smooth"; else -> "snappy"
                },
            ) {
                when (it) {
                    "bouncy" -> { s.damping = 0.62f; s.stiffness = 520f }
                    "smooth" -> { s.damping = 0.85f; s.stiffness = 450f }
                    else -> { s.damping = 0.9f; s.stiffness = 900f }
                }
                s.preset = "CUSTOM"
            }
            Divider()
            SliderRow("Bounce", s.damping, 0.3f..1f, "%.2f".format(s.damping), "Lower bounces more") { s.damping = it; s.preset = "CUSTOM" }
            Divider()
            SliderRow("Speed", s.stiffness, 200f..1500f, s.stiffness.toInt().toString()) { s.stiffness = it; s.preset = "CUSTOM" }
        }
        Card("Timing") {
            IntSlider("Peek time", s.peekSec, 2, 12, " s", "How long a new message stays open") { s.peekSec = it }
            Divider()
            IntSlider("Auto-collapse", s.autoCollapseSec, 0, 30, " s", "0 keeps it open until you close it") { s.autoCollapseSec = it }
            Divider()
            SwitchRow("Side bubble", "Show a second activity as a small bubble beside the island", "🫧", s.bubble) { s.bubble = it }
            Divider()
            SwitchRow("Haptics", "A tiny tap when something new arrives", "📳", s.haptics) { s.haptics = it }
        }
    }
}

// ============================================================ ACTIVITIES

@Composable
fun ActivitiesScreen(back: () -> Unit) {
    val s = DynaApp.prefs
    Screen("Live activities", back) {
        Card("Apps & calls") {
            SwitchRow("Music", "Any player: Strata Music, Spotify, YouTube Music…", "🎵", s.mediaEnabled) { s.mediaEnabled = it; app.dynaisland.engine.MediaWatcher.refresh() }; Divider()
            RealVizRow(); Divider()
            SwitchRow("Calls", "Incoming and ongoing, with answer / decline", "📞", s.callEnabled) { s.callEnabled = it }; Divider()
            SwitchRow("Timers", "Clock app timers and the island's own", "⏱️", s.timerEnabled) { s.timerEnabled = it }; Divider()
            SwitchRow("Navigation", "Turn-by-turn from maps", "🧭", s.navEnabled) { s.navEnabled = it }; Divider()
            SwitchRow("Downloads & progress", "Anything with a progress bar", "⬇️", s.progressEnabled) { s.progressEnabled = it }; Divider()
            SwitchRow("Notifications", "Messages and alerts peek in the island", "💬", s.notifEnabled) { s.notifEnabled = it }; Divider()
            SwitchRow("Keep until popped", "Notifications stay in the island until you open them, or hold one in the open island until it pops. Messages from the same chat stack together.", "📌", s.keepNotifs) { s.keepNotifs = it }
        }
        Card("System") {
            SwitchRow("Charging", null, "⚡", s.chargingEnabled) { s.chargingEnabled = it }; Divider()
            SwitchRow("Low battery", null, "🪫", s.lowBatteryEnabled) { s.lowBatteryEnabled = it }; Divider()
            SwitchRow("Ringer mode", "Silent / vibrate / ring", "🔕", s.ringerEnabled) { s.ringerEnabled = it }; Divider()
            SwitchRow("Volume", "Shows a level bar (Android also shows its own)", "🔊", s.volumeEnabled) { s.volumeEnabled = it }; Divider()
            SwitchRow("Bluetooth devices", null, "🎧", s.btEnabled) { s.btEnabled = it }; Divider()
            SwitchRow("Airplane mode", null, "✈️", s.airplaneEnabled) { s.airplaneEnabled = it }; Divider()
            SwitchRow("Do Not Disturb", null, "🌙", s.dndEnabled) { s.dndEnabled = it }; Divider()
            SwitchRow("Flashlight", "Stays in the island while it is on", "🔦", s.flashEnabled) { s.flashEnabled = it }
        }
        Card("Details") {
            ChoiceRow(
                "Charging style", null,
                listOf("BRIEF" to "Quick flash", "KEEP" to "Stay while charging"), s.chargingMode,
            ) { s.chargingMode = it }
            Divider()
            ChoiceRow(
                "Message privacy", "Hide the text when people can see your screen.",
                listOf("SHOW" to "Show message text", "HIDE_TEXT" to "Hide text"), s.notifPrivacy,
            ) { s.notifPrivacy = it }
            Divider()
            PopupsRows(); Divider()
            SwitchRow("Silent notifications too", "Also peek for low-importance notifications", "🔈", s.popSilent) { s.popSilent = it }; Divider()
            SwitchRow("Ongoing notifications", "Show persistent ones such as services", "📌", s.showOngoing) { s.showOngoing = it }; Divider()
            SwitchRow("Use my Clock app for timers", "Exact even with the screen off. Off = Dyna Island's own timers.", "⏰", s.useClockApp) { s.useClockApp = it }; Divider()
            SwitchRow("Timer sound", "Chime when a built-in timer ends", "⏰", s.timerSound) { s.timerSound = it }; Divider()
            IntSlider("At most this many at once", s.maxActivities, 1, 6) { s.maxActivities = it }; Divider()
            SliderRow("Keep paused music", s.keepPausedSec.toFloat(), 0f..300f, if (s.keepPausedSec >= 300) "Until the app closes" else "${s.keepPausedSec} s", "How long paused music stays in the island") { s.keepPausedSec = it.toInt() }
        }
    }
}

// ============================================================ VISIBILITY

@Composable
fun VisibilityScreen(back: () -> Unit, go: (String) -> Unit) {
    val s = DynaApp.prefs
    Screen("Visibility", back) {
        Card("Hide the island when…") {
            SwitchRow("Phone is sideways", "Videos and games in landscape", "📺", s.hideLandscape) { s.hideLandscape = it }; Divider()
            SwitchRow("You're on the home screen", "Useful with your own launcher's status bar", "🏠", s.hideOnHome) { s.hideOnHome = it }; Divider()
            Row2("In chosen apps", "${s.hiddenApps().size} apps · pick them in Apps", "🙈", onClick = { go("apps") }) { Text("›", color = Muted, fontSize = 22.sp) }
        }
        Card("Lock screen") {
            SwitchRow("Show on the lock screen", "Calls and music controls while locked", "🔒", s.showOnLock) { s.showOnLock = it }
        }
    }
}

// ============================================================ GESTURES

@Composable
fun GesturesScreen(back: () -> Unit) {
    val s = DynaApp.prefs
    Screen("Gestures", back) {
        LivePreview(first = "Music", height = 280.dp)
        Card("While something is live") {
            ActionPickerRow("Tap", s.gTap) { s.gTap = it }; Divider()
            ActionPickerRow("Long press", s.gLong) { s.gLong = it }; Divider()
            ActionPickerRow("Swipe left", s.gSwipeL) { s.gSwipeL = it }; Divider()
            ActionPickerRow("Swipe right", s.gSwipeR) { s.gSwipeR = it }; Divider()
            ActionPickerRow("Swipe down", s.gSwipeDown) { s.gSwipeDown = it }; Divider()
            ActionPickerRow("Swipe up", s.gSwipeUp) { s.gSwipeUp = it }
        }
        Card("On the idle pill", "What the quiet pill does when nothing is going on.") {
            ActionPickerRow("Tap", s.iTap) { s.iTap = it }; Divider()
            ActionPickerRow("Long press", s.iLong) { s.iLong = it }; Divider()
            ActionPickerRow("Swipe down", s.iSwipeDown) { s.iSwipeDown = it }
        }
    }
}

// ============================================================ CONTROLS

@Composable
fun ControlsScreen(back: () -> Unit) {
    val s = DynaApp.prefs
    val ctx = LocalContext.current
    var adding by remember { mutableStateOf(false) }
    val items = s.controlItems()
    Screen("Custom controls", back) {
        LivePreview(first = "Music", height = 360.dp, buttons = false)
        Card(null, "Swipe down on the island above to open it and try your controls. Up to six fit on the bar.") {
            SwitchRow("Show the control bar", "Appears at the bottom of the expanded island", "🎛️", s.showControlsBar) { s.showControlsBar = it }
        }
        Card("Your controls") {
            if (items.isEmpty()) Row2("Nothing yet", "Add your first control below", "➕")
            items.forEachIndexed { i, it ->
                if (i > 0) Divider()
                val label = when (it.type) {
                    ActionType.OPEN_APP -> AppInfo.label(ctx, it.param)
                    ActionType.OPEN_URL -> it.param
                    else -> it.type.label
                }
                Row2(label, if (it.type.needsA11y) "Uses the accessibility service" else null, it.type.glyph) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (i > 0) SmallButton("↑") { s.setControlItems(items.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) }
                        if (i < items.size - 1) SmallButton("↓") { s.setControlItems(items.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }) }
                        SmallButton("Remove", Bad.copy(alpha = 0.55f)) { s.setControlItems(items.toMutableList().also { l -> l.removeAt(i) }) }
                    }
                }
            }
            Divider()
            Row2("Add a control", "Flashlight, timers, screenshot, any app, any link…", "➕", onClick = { adding = true }) {
                Text("›", color = Muted, fontSize = 22.sp)
            }
        }
        Card("Ideas") {
            Row2("Open your launcher or music app", "Add “Open an app…” and pick Home or Strata Music", "🚀")
            Divider()
            Row2("Quick timers", "5 and 10 minute timers become live activities", "⏲️")
        }
    }
    if (adding) ActionDialog(ControlItem(ActionType.NONE), forBar = true, onDismiss = { adding = false }) { picked ->
        if (items.size < 6) s.setControlItems(items + picked) else Toast.makeText(ctx, "The bar holds six controls", Toast.LENGTH_SHORT).show()
        adding = false
    }
}

// ============================================================ APPS

private val AppColors = listOf(0) + Swatches

@Composable
fun AppsScreen(back: () -> Unit) {
    val s = DynaApp.prefs
    val ctx = LocalContext.current
    val apps = remember { AppInfo.launchable(ctx) }
    var q by remember { mutableStateOf("") }
    val shown = apps.filter { it.label.contains(q, true) || it.pkg.contains(q, true) }
    Screen("Apps", back, scroll = false) {
        Text(
            "Choose which apps can use the island, give them their own colour, or hide the island while you're inside them.",
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        )
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Search apps") },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.pkg }) { app ->
                val rule = s.rule(app.pkg)
                val hidden = app.pkg in s.hiddenApps()
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val icon = AppInfo.icon(ctx, app.pkg, 80)
                    if (icon != null) Pic(icon, 40.dp, 10.dp) else Spacer(Modifier.size(40.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = Color.White, fontSize = 15.sp, maxLines = 1)
                        Text(if (hidden) "Island hidden inside" else "", color = Warn, fontSize = 11.sp)
                    }
                    Box(
                        Modifier.size(26.dp).clip(CircleShape)
                            .background(if (rule.accent == 0) Line else Color(rule.accent))
                            .tap {
                                val i = AppColors.indexOf(rule.accent).coerceAtLeast(0)
                                s.setRule(rule.copy(accent = AppColors[(i + 1) % AppColors.size]))
                            }
                    )
                    Box(Modifier.tap { s.toggleHiddenApp(app.pkg) }.padding(6.dp)) { Ico(if (hidden) Ic.EYE_OFF else Ic.EYE, if (hidden) Muted else Color.White, 22.dp) }
                    Switch(
                        checked = rule.enabled, onCheckedChange = { s.setRule(rule.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = Good, checkedThumbColor = Color.White, uncheckedTrackColor = Line, uncheckedThumbColor = Muted, uncheckedBorderColor = Line),
                    )
                }
            }
        }
    }
}

// ============================================================ INTEGRATIONS

private val KNOWN = listOf("strata", "auraos", "ioslike", "islandos")

@Composable
fun IntegrationsContent() {
    val s = DynaApp.prefs
    val ctx = LocalContext.current
    val apps = remember { AppInfo.launchable(ctx) }
    val homes = remember { AppInfo.homePackages(ctx) }
    val mine = apps.filter { a ->
        val l = a.label.lowercase()
        val k = a.pkg.lowercase()
        KNOWN.any { l.contains(it) || k.contains(it) } || l == "home" || l == "home launcher"
    }
    Card(
        "Strata Music & Home",
        "Dyna Island follows Android's standard media session, so Strata Music (or any player) shows track, artwork, " +
            "seek bar and controls automatically. Mark your apps as favourites to give them priority in the island.",
    ) {
        if (mine.isEmpty()) Row2("None detected yet", "Install Strata Music or Home and they'll appear here", "🔎")
        mine.forEachIndexed { i, app ->
            if (i > 0) Divider()
            val fav = app.pkg in s.trustedApps()
            Row2(
                app.label,
                (if (app.pkg in homes) "Launcher · " else "") + app.pkg,
                if (app.pkg in homes) "🏠" else "🎵",
                onClick = { s.toggleTrusted(app.pkg) },
            ) {
                Switch(
                    checked = fav, onCheckedChange = { s.toggleTrusted(app.pkg) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Blue, checkedThumbColor = Color.White, uncheckedTrackColor = Line, uncheckedThumbColor = Muted, uncheckedBorderColor = Line),
                )
            }
        }
    }
    Card("Launchers", "The island floats above every launcher, so Home keeps working exactly as before.") {
        SwitchRow("Hide on the home screen", "If your launcher draws its own status bar clock", "🏠", s.hideOnHome) { s.hideOnHome = it }
        Divider()
        Row2("Detected launchers", homes.joinToString { AppInfo.label(ctx, it) }.ifBlank { "—" }, "🧩")
    }
    Card("Let other apps use the island", "Any app can post a live activity with a broadcast — see docs/INTEGRATION.md on GitHub.") {
        SwitchRow("Allow other apps to post", "They need the app.dynaisland.permission.POST permission", "🔌", s.allowExternal) { s.allowExternal = it }
        Divider()
        val sendTest = {
            val i = Intent(ExternalReceiver.ACTION_POST).setPackage(ctx.packageName)
                .putExtra("id", "test").putExtra("package", ctx.packageName)
                .putExtra("title", "Hello from the API").putExtra("text", "Posted via broadcast").putExtra("glyph", "🧪")
                .putExtra("progress", 0.4f).putExtra("duration_ms", 6000L).putExtra("accent", 0xFFBF5AF2.toInt())
            ctx.sendBroadcast(i)
        }
        Row2("Send a test from outside", "Fires the public broadcast API at this app", "🧪", onClick = { sendTest() }) {
            SmallButton("Send") { sendTest() }
        }
    }
}

@Composable
fun IntegrationsScreen(back: () -> Unit) {
    Screen("Integrations", back) { IntegrationsContent() }
}

// ============================================================ ADVANCED

@Composable
fun AdvancedScreen(back: () -> Unit) {
    val s = DynaApp.prefs
    val ctx = LocalContext.current
    var importing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }
    Screen("Advanced", back) {
        Card("Engine") {
            ChoiceRow(
                "How the island is drawn", "Automatic uses the accessibility service when it's on (smoothest), otherwise the overlay permission.",
                listOf("AUTO" to "Automatic", "ACCESSIBILITY" to "Accessibility only", "OVERLAY" to "Overlay only"), s.mode,
            ) { s.mode = it; Coordinator.refresh(ctx) }
            Divider()
            SwitchRow("Start when the phone boots", null, "🚀", s.startOnBoot) { s.startOnBoot = it }
            Divider()
            Row2("Restart the island", "If it ever looks stuck", "🔄", onClick = {
                s.enabled = false; Coordinator.refresh(ctx); s.enabled = true; Coordinator.refresh(ctx)
            }) { SmallButton("Restart") { s.enabled = false; Coordinator.refresh(ctx); s.enabled = true; Coordinator.refresh(ctx) } }
        }
        Card("Backup") {
            Row2("Export settings", "Share everything as text", "📤", onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s.exportJson())
                ctx.startActivity(Intent.createChooser(send, "Export Dyna Island settings").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("›", color = Muted, fontSize = 22.sp) }
            Divider()
            Row2("Import settings", "Paste a backup", "📥", onClick = { importing = true }) { Text("›", color = Muted, fontSize = 22.sp) }
            Divider()
            Row2("Reset everything", "Back to factory defaults", "♻️", onClick = { confirmReset = true }) { Text("›", color = Bad, fontSize = 22.sp) }
        }
        PermissionCards(rememberPermState())
    }
    if (importing) AlertDialog(
        onDismissRequest = { importing = false },
        title = { Text("Import settings") },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, placeholder = { Text("Paste backup here") }, modifier = Modifier.height(180.dp)) },
        confirmButton = {
            TextButton({
                val ok = s.importJson(text)
                Toast.makeText(ctx, if (ok) "Imported — restart the app to see everything" else "That doesn't look like a backup", Toast.LENGTH_LONG).show()
                importing = false
                Coordinator.refresh(ctx)
            }) { Text("Import") }
        },
        dismissButton = { TextButton({ importing = false }) { Text("Cancel") } },
    )
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Reset everything?") },
        text = { Text("All your settings go back to the defaults. The setup guide will run again.") },
        confirmButton = {
            TextButton({
                s.reset()
                Toast.makeText(ctx, "Reset — reopen the app", Toast.LENGTH_LONG).show()
                confirmReset = false
            }) { Text("Reset", color = Bad) }
        },
        dismissButton = { TextButton({ confirmReset = false }) { Text("Cancel") } },
    )
}

// ============================================================ ABOUT

@Composable
fun AboutScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    var status by remember { mutableStateOf<String?>(null) }
    var release by remember { mutableStateOf<Updater.Release?>(null) }
    Screen("About", back) {
        Card {
            Row2("Dyna Island", "Version ${BuildConfig.VERSION_NAME}", "🏝️")
            Divider()
            Row2("Source code", "github.com/${Updater.REPO}", "🐙", onClick = {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${Updater.REPO}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("›", color = Muted, fontSize = 22.sp) }
        }
        Card("Updates") {
            Row2("Check for updates", status ?: "Looks at the latest GitHub release", "🔄", onClick = {
                status = "Checking…"
                Updater.latest { r, err ->
                    release = r
                    status = when {
                        r == null -> err
                        Updater.isNewer(r.tag, BuildConfig.VERSION_NAME) -> "New version: ${r.name.ifBlank { r.tag }}"
                        else -> "You're up to date (${r.tag})"
                    }
                }
            }) { Text("›", color = Muted, fontSize = 22.sp) }
            val r = release
            if (r != null && Updater.isNewer(r.tag, BuildConfig.VERSION_NAME)) {
                Divider()
                Row2("Download ${r.tag}", r.notes.take(160), "⬇️", onClick = {
                    val url = r.apkUrl ?: r.pageUrl
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text("›", color = Muted, fontSize = 22.sp) }
            }
        }
    }
}


/** Real-time visualizer: reads the sound the phone is playing (Android calls this the microphone permission). */
@Composable
private fun RealVizRow() {
    val s = app.dynaisland.DynaApp.prefs
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var granted by remember { mutableStateOf(app.dynaisland.engine.AudioViz.allowed(ctx)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (ok) { s.realViz = true; app.dynaisland.engine.AudioViz.restart(ctx) }
    }
    SwitchRow(
        "Real music visualizer",
        if (granted) "The bars move with the actual sound, in the album's colour"
        else "Needs Android's microphone permission to read the sound playing. Nothing is recorded.",
        "📶", s.realViz && granted,
    ) { on ->
        if (on && !granted) ask.launch(android.Manifest.permission.RECORD_AUDIO)
        else { s.realViz = on; app.dynaisland.engine.AudioViz.restart(ctx) }
    }
}


/**
 * Banner hiding. The real fix ("perfect mode") switches the system's pop-up banners off while the island is
 * showing, so notifications land in the shade right away with no banner, ever. Android only allows that after
 * a one-time permission grant from a computer. The old snooze trick stays available as an opt-in.
 */
@Composable
private fun PopupsRows() {
    val s = app.dynaisland.DynaApp.prefs
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var perfect by remember { mutableStateOf(app.dynaisland.engine.Popups.perfect(ctx)) }
    LaunchedEffect(Unit) {
        // notice the grant as soon as it happens, without restarting the app
        while (!perfect) {
            kotlinx.coroutines.delay(1500)
            perfect = app.dynaisland.engine.Popups.perfect(ctx)
            if (perfect) app.dynaisland.engine.Popups.sync(ctx)
        }
    }
    SwitchRow(
        "Hide system pop-up banners",
        if (perfect) "Perfect mode is on: no banners while the island is showing. Notifications go straight into your shade at the same moment."
        else "Needs perfect mode (below) to work properly.",
        "🙈", s.hidePopups,
    ) { s.hidePopups = it; app.dynaisland.engine.Popups.sync(ctx) }
    if (perfect) {
        Divider()
        val off = try { android.provider.Settings.Global.getInt(ctx.contentResolver, "heads_up_notifications_enabled", 1) == 0 } catch (_: Throwable) { false }
        Row2("Perfect mode: unlocked", if (off) "System banners are switched off right now." else "System banners are on right now (the island is hidden or this switch is off).", "✅")
    }
    if (!perfect) {
        Divider()
        Row2(
            "Unlock perfect mode (one time)",
            "Android only lets an app turn banners off after this one-time step from a computer:\n" +
                "1. On the phone: Settings → About phone → tap Build number 7 times, then Developer options → USB debugging on.\n" +
                "2. On your Mac: install adb (Terminal: brew install android-platform-tools).\n" +
                "3. Plug the phone in, allow the prompt, and run the command below. Tap here to copy it.\n" +
                app.dynaisland.engine.Popups.ADB,
            "🔓",
            onClick = {
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("adb", app.dynaisland.engine.Popups.ADB))
                Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
            },
        )
        Divider()
        SwitchRow(
            "Tuck banners away instead",
            "Without perfect mode: hides the banner by snoozing it. The message only reaches your shade after the delay below and may pop up again then.",
            "⏳", s.tuckBanners,
        ) { s.tuckBanners = it }
        if (s.tuckBanners) {
            Divider()
            IntSlider("Back in the shade after", s.hideMinutes, 1, 15, " min") { s.hideMinutes = it }
        }
    }
}
