package app.dynaisland.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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
import app.dynaisland.data.ActionType
import app.dynaisland.data.ControlItem
import app.dynaisland.engine.AppInfo

val Bg = Color(0xFF000000)
val CardBg = Color(0xFF151518)
val Line = Color(0xFF26262B)
/** The app's main colour: the phone's Material You colour when that is on, otherwise iOS blue. */
val Blue: Color
    get() = if (app.dynaisland.DynaApp.prefs.systemColors) (app.dynaisland.engine.Env.systemAccent(1, light = false) ?: Color(0xFF0A84FF)) else Color(0xFF0A84FF)
val Muted = Color(0xFF9A9AA3)
/** Main button colour: the phone's Material You colour (the island border's colour), or your accent. */
val Good: Color
    get() = if (app.dynaisland.DynaApp.prefs.systemColors) (app.dynaisland.engine.Env.systemAccent(1) ?: Color(app.dynaisland.DynaApp.prefs.accent))
    else Color(app.dynaisland.DynaApp.prefs.accent)
val Warn = Color(0xFFFF9F0A)
/** Second button colour (stop, remove, decline): the theme's other border colour instead of bright red. */
val Bad: Color
    get() = if (app.dynaisland.DynaApp.prefs.systemColors) (app.dynaisland.engine.Env.systemAccent(3) ?: Good)
    else Good.copy(alpha = 0.7f)

@Composable
fun DynaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue, onPrimary = Color.White, background = Bg, onBackground = Color.White,
            surface = CardBg, onSurface = Color.White, secondary = Blue, surfaceVariant = Line,
        ),
        content = content,
    )
}

@Composable
fun Screen(title: String, onBack: (() -> Unit)?, scroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(Modifier.size(44.dp).clip(CircleShape).tap(onBack), contentAlignment = Alignment.Center) {
                    Text("‹", fontSize = 30.sp, color = Blue)
                }
            } else Spacer(Modifier.width(12.dp))
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        val mod = Modifier.fillMaxWidth().weight(1f).then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
        Column(mod.padding(horizontal = 16.dp).navigationBarsPadding()) {
            content()
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun Card(title: String? = null, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        if (title != null) Text(title.uppercase(), fontSize = 12.sp, color = Muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, bottom = 7.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardBg).padding(vertical = 4.dp), content = content)
        if (note != null) Text(note, fontSize = 12.sp, color = Muted, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 7.dp))
    }
}

@Composable
fun Divider() { Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(Line)) }

@Composable
fun Row2(
    title: String,
    desc: String? = null,
    glyph: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.tap(onClick) else Modifier).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (glyph != null) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(Color(0x1FFFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Glyph(glyph, accentOf(null, app.dynaisland.DynaApp.prefs), 19.dp, 1.8f) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = Color.White)
            if (desc != null) Text(desc, fontSize = 12.5.sp, color = Muted, modifier = Modifier.padding(top = 2.dp))
        }
        trailing()
    }
}

@Composable
fun SwitchRow(title: String, desc: String? = null, glyph: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row2(title, desc, glyph, onClick = { onChange(!checked) }) {
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Good, checkedThumbColor = Color.White, uncheckedTrackColor = Line, uncheckedThumbColor = Muted, uncheckedBorderColor = Line),
        )
    }
}

@Composable
fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, desc: String? = null, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 16.sp, color = Color.White, modifier = Modifier.weight(1f))
            Text(label, fontSize = 14.sp, color = Blue, fontWeight = FontWeight.SemiBold)
        }
        if (desc != null) Text(desc, fontSize = 12.5.sp, color = Muted)
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

@Composable
fun IntSlider(title: String, value: Int, min: Int, max: Int, unit: String = "", desc: String? = null, onChange: (Int) -> Unit) {
    SliderRow(title, value.toFloat(), min.toFloat()..max.toFloat(), "$value$unit", desc) { onChange(it.toInt()) }
}

@Composable
fun Chips(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((key, label) in options) {
            val on = key == selected
            Box(
                Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) Blue else Line).tap { onSelect(key) }.padding(horizontal = 15.dp, vertical = 9.dp)
            ) { Text(label, fontSize = 14.sp, color = Color.White, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal) }
        }
    }
}

@Composable
fun ChoiceRow(title: String, desc: String? = null, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 9.dp)) {
            Text(title, fontSize = 16.sp, color = Color.White)
            if (desc != null) Text(desc, fontSize = 12.5.sp, color = Muted, modifier = Modifier.padding(top = 2.dp))
        }
        Chips(options, selected, onSelect)
    }
}

val Swatches = listOf(
    0xFF0A84FF, 0xFF5E5CE6, 0xFFBF5AF2, 0xFFFF375F, 0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF30D158, 0xFF30D5C8, 0xFFFFFFFF,
).map { it.toInt() }

@Composable
fun ColorRow(title: String, selected: Int, colors: List<Int> = Swatches, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(title, fontSize = 16.sp, color = Color.White, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 9.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in colors) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                        .then(if (c == selected) Modifier.border(3.dp, Color.White, CircleShape) else Modifier.border(1.dp, Line, CircleShape))
                        .tap { onSelect(c) }
                )
            }
        }
    }
}

@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, color: Color = Blue, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(16.dp)).background(color).tap(onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun SmallButton(label: String, color: Color = Line, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(color).tap(onClick).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Dialog to choose an action (+ app or link when needed). */
@Composable
fun ActionDialog(
    initial: ControlItem,
    forBar: Boolean,
    onDismiss: () -> Unit,
    onPick: (ControlItem) -> Unit,
) {
    val ctx = LocalContext.current
    var pendingApp by remember { mutableStateOf(false) }
    var pendingUrl by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf(if (initial.type == ActionType.OPEN_URL) initial.param else "https://") }

    if (pendingApp) {
        AppPickerDialog(onDismiss = { pendingApp = false }) { pkg -> onPick(ControlItem(ActionType.OPEN_APP, pkg)) }
        return
    }
    if (pendingUrl) {
        AlertDialog(
            onDismissRequest = { pendingUrl = false },
            title = { Text("Open a link") },
            text = { OutlinedTextField(value = url, onValueChange = { url = it }, singleLine = true) },
            confirmButton = { TextButton({ onPick(ControlItem(ActionType.OPEN_URL, url.trim())) }) { Text("Done") } },
            dismissButton = { TextButton({ pendingUrl = false }) { Text("Back") } },
        )
        return
    }
    // settings first, it's the one people look for
    val options = ActionType.values().filter { if (forBar) it.inBar else true }
        .sortedBy { if (it == ActionType.OPEN_SETTINGS) 0 else 1 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (forBar) "Add a control" else "Choose an action") },
        text = {
            Column(Modifier.height(380.dp).verticalScroll(rememberScrollState())) {
                for (t in options) {
                    Row(
                        Modifier.fillMaxWidth().tap {
                            when {
                                t == ActionType.OPEN_APP -> pendingApp = true
                                t == ActionType.OPEN_URL -> pendingUrl = true
                                else -> onPick(ControlItem(t))
                            }
                        }.padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(t.glyph, Color.White, 22.dp)
                        Text(t.label, fontSize = 15.sp, color = Color.White, modifier = Modifier.weight(1f))
                        if (t.needsA11y) Text("needs accessibility", fontSize = 10.sp, color = Muted)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun AppPickerDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val apps = remember { AppInfo.launchable(ctx) }
    var q by remember { mutableStateOf("") }
    val shown = apps.filter { it.label.contains(q, true) || it.pkg.contains(q, true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick an app") },
        text = {
            Column {
                OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Search") })
                LazyColumn(Modifier.height(320.dp)) {
                    items(shown, key = { it.pkg }) { app ->
                        Row(
                            Modifier.fillMaxWidth().tap { onPick(app.pkg) }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val icon = AppInfo.icon(ctx, app.pkg, 72)
                            if (icon != null) Pic(icon, 34.dp, 9.dp) else Spacer(Modifier.size(34.dp))
                            Text(app.label, color = Color.White, fontSize = 15.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** A row that shows the current action and opens [ActionDialog] when tapped. */
@Composable
fun ActionPickerRow(title: String, raw: String, onChange: (String) -> Unit) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val item = ControlItem.decode(raw) ?: ControlItem(ActionType.NONE)
    val sub = when (item.type) {
        ActionType.OPEN_APP -> "Open " + AppInfo.label(ctx, item.param)
        ActionType.OPEN_URL -> item.param
        else -> item.type.label
    }
    Row2(title, sub, item.type.glyph, onClick = { open = true }) { Text("›", color = Muted, fontSize = 22.sp) }
    if (open) ActionDialog(item, forBar = false, onDismiss = { open = false }) { picked ->
        onChange(picked.encode()); open = false
    }
}
