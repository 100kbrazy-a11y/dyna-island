package app.dynaisland.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dynaisland.DynaApp
import app.dynaisland.overlay.Coordinator

@Composable
fun AppRoot() {
    val s = DynaApp.prefs
    val ctx = LocalContext.current
    var screen by rememberSaveable { mutableStateOf("home") }
    if (!s.onboardingDone || screen == "setup") {
        Onboarding(
            onDone = {
                s.onboardingDone = true
                screen = "home"
                Coordinator.refresh(ctx)
            }
        )
        BackHandler(enabled = screen == "setup" && s.onboardingDone) { screen = "home" }
        return
    }
    BackHandler(enabled = screen != "home") { screen = "home" }
    val back = { screen = "home" }
    when (screen) {
        "style" -> StyleScreen(back)
        "layout" -> LayoutScreen(back)
        "motion" -> MotionScreen(back)
        "activities" -> ActivitiesScreen(back)
        "visibility" -> VisibilityScreen(back) { screen = it }
        "gestures" -> GesturesScreen(back)
        "controls" -> ControlsScreen(back)
        "apps" -> AppsScreen(back)
        "integrations" -> IntegrationsScreen(back)
        "advanced" -> AdvancedScreen(back)
        "about" -> AboutScreen(back)
        else -> HomeScreen { screen = it }
    }
}

private const val STEPS = 7

@Composable
fun Onboarding(onDone: () -> Unit) {
    val s = DynaApp.prefs
    var step by rememberSaveable { mutableIntStateOf(0) }
    val p = rememberPermState()
    BackHandler(enabled = step > 0) { step-- }

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
                }
            },
            label = "step",
        ) { st ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
                when (st) {
                    0 -> Welcome()
                    1 -> Features()
                    2 -> PermissionStep(p)
                    3 -> StyleStep()
                    4 -> PlaceStep()
                    5 -> FriendsStep()
                    else -> DoneStep()
                }
            }
        }
        // bottom bar
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (step > 0) SmallButton("Back") { step-- }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0 until STEPS) Box(Modifier.size(if (i == step) 9.dp else 6.dp).background(if (i == step) Blue else Line, CircleShape))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                val last = step == STEPS - 1
                val label = when {
                    step == 0 -> "Get started"
                    last -> "Finish"
                    step == 2 && !p.ready -> "Skip for now"
                    else -> "Continue"
                }
                PrimaryButton(label, color = if (step == 2 && !p.ready) Line else Blue) {
                    if (last) onDone() else step++
                }
            }
        }
    }
}

@Composable
private fun Title(big: String, small: String) {
    Text(big, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(top = 8.dp))
    Text(small, fontSize = 16.sp, color = Muted, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
}

@Composable
private fun Welcome() {
    Spacer(Modifier.height(8.dp))
    Text("Welcome to", fontSize = 18.sp, color = Muted)
    Text("Dyna Island", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Color.White)
    Text(
        "A living, breathing Dynamic Island for your Android. Music, calls, timers, messages, downloads — all in one place at the top of your screen.",
        fontSize = 16.sp, color = Muted, modifier = Modifier.padding(top = 10.dp, bottom = 14.dp),
    )
    LivePreview(first = "Music", height = 330.dp, buttons = false, cycle = true)
    Text("Setup takes about a minute. You can change everything later.", fontSize = 13.sp, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
}

@Composable
private fun Features() {
    Title("What it does", "Many things can be live at once. Swipe between them.")
    Card {
        Row2("Music, anywhere", "Works with Strata Music, Spotify, YouTube Music, podcasts — artwork, seek bar and controls.", "🎵"); Divider()
        Row2("Calls & messages", "Answer or decline right from the island. Reply to a message without leaving your app.", "📞"); Divider()
        Row2("Timers & stopwatch", "Built-in and from your clock app, with a live countdown.", "⏱️"); Divider()
        Row2("Downloads & maps", "Progress bars and turn-by-turn directions stay visible.", "🧭"); Divider()
        Row2("System moments", "Charging, Bluetooth, silent mode, flashlight, Do Not Disturb.", "⚡"); Divider()
        Row2("Your controls", "Build a quick-action bar and map every gesture.", "🎛️")
    }
}

@Composable
private fun PermissionStep(p: PermState) {
    Title("Let it in", "Dyna Island needs two things: a way to draw on top of apps, and access to notifications.")
    if (p.ready) {
        Card { Row2("You're all set", "Both required permissions are on.", "✅") }
    }
    PermissionCards(p)
}

@Composable
private fun StyleStep() {
    val s = DynaApp.prefs
    Title("Pick a look", "Start with a preset. Fine-tune it in Settings any time.")
    LivePreview(first = "Message", height = 280.dp, buttons = false)
    Card {
        ChoiceRow(
            "Preset", null,
            listOf("IOS" to "iOS", "HYPER" to "HyperOS", "MINIMAL" to "Minimal"), s.preset,
        ) { s.applyPreset(it) }
        Divider()
        ChoiceRow(
            "When idle", "A little pill over the camera, or nothing at all.",
            listOf("MINI" to "Show pill", "HIDDEN" to "Hide"), s.idleMode,
        ) { s.idleMode = it }
    }
}

@Composable
private fun PlaceStep() {
    Title("Line it up", "If you have a punch-hole camera it snaps right onto it. Nudge it if it's off.")
    LivePreview(first = "Timer", height = 280.dp, buttons = false)
    LayoutControls()
}

@Composable
private fun FriendsStep() {
    Title("Plays well with others", "Dyna Island sits on top of your launcher and picks up music from any player.")
    IntegrationsContent()
}

@Composable
private fun DoneStep() {
    Title("You're ready", "Here's your island. Swipe down to open it, swipe up to close, swipe sideways to skip songs, tap to open the app.")
    LivePreview(first = "Call", height = 340.dp, buttons = true)
    Card("Good to know") {
        Row2("Swipe down on the quiet pill", "Opens quick timers and your controls.", "👇"); Divider()
        Row2("Double-tap the quiet pill", "Pulls the notification shade (needs the accessibility service).", "⚙️"); Divider()
        Row2("Everything is customisable", "Style, motion, gestures, controls, per-app rules.", "🎨")
    }
}
