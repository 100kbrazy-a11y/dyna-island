package app.dynaisland.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dynaisland.engine.Demo
import app.dynaisland.engine.Island
import app.dynaisland.engine.IslandState
import app.dynaisland.engine.Perms
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

/**
 * A live island inside the app: it uses the exact same UI and settings as the real one, so every slider
 * you move changes it immediately. Buttons also send the demo to your real island when it is running.
 */
@Composable
fun LivePreview(
    first: String? = "Music",
    height: Dp = 320.dp,
    buttons: Boolean = true,
    cycle: Boolean = false,
) {
    val ctx = LocalContext.current
    val st = remember { IslandState() }
    LaunchedEffect(Unit) {
        if (first != null) Demo.firePreview(st, first)
        var i = 0
        var ticks = 0
        while (true) {
            delay(400)
            Island.tickState(st)
            ticks++
            if (cycle && ticks % 11 == 0) {
                i = (i + 1) % Demo.names.size
                Demo.firePreview(st, Demo.names[i])
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1C2B52), Color(0xFF45215F), Color(0xFF12121A))))
        ) {
            val boxWidth = maxWidth.value
            Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp)) {
                IslandUi(state = st, preview = true, maxWidthDp = boxWidth)
            }
            Text(
                "Tap · long-press · swipe the island",
                color = Color(0x66FFFFFF), fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
            )
        }
        if (buttons) {
            Box(Modifier.padding(top = 10.dp)) {
                Chips(Demo.names.map { it to it }, selected = "") { name ->
                    Demo.firePreview(st, name)
                    if (Perms.canDraw(ctx)) Demo.fireReal(name)
                }
            }
        }
    }
}
