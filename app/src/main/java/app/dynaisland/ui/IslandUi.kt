package app.dynaisland.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.layout.sizeIn
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.roundToInt
import app.dynaisland.engine.Torch
import app.dynaisland.engine.Haptics
import app.dynaisland.engine.AudioViz
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dynaisland.DynaApp
import app.dynaisland.data.ActionType
import app.dynaisland.data.ActivityAction
import app.dynaisland.data.ControlItem
import app.dynaisland.data.IslandActivity
import app.dynaisland.data.Kind
import app.dynaisland.data.Prefs
import app.dynaisland.data.Tone
import app.dynaisland.engine.Actions
import app.dynaisland.engine.AppInfo
import app.dynaisland.engine.Demo
import app.dynaisland.engine.Env
import app.dynaisland.engine.Island
import app.dynaisland.engine.IslandState
import app.dynaisland.engine.TimerEngine
import kotlinx.coroutines.delay

interface IslandHost {
    fun setFocusable(focusable: Boolean)

    /** Resizing hosts: make the window at least this big right now (used before an animation grows the island). */
    fun reserve(widthPx: Int, heightPx: Int) {}

    /** Resizing hosts: shrink the window to this size once the animation has settled. */
    fun fit(widthPx: Int, heightPx: Int) {}

    /** True when the island draws in a fixed full-width canvas that never resizes. */
    val canvas: Boolean get() = false

    /** Canvas hosts: the part of the canvas (in its own px) that should catch touches. Empty = none. */
    fun setTouchRect(r: androidx.compose.ui.geometry.Rect) {}
}

/** Passes everything through except touch areas, so a fading-out island can't be tapped. */
private class NoTouchHost(val inner: IslandHost) : IslandHost {
    override fun setFocusable(focusable: Boolean) = inner.setFocusable(focusable)
    override fun reserve(widthPx: Int, heightPx: Int) = inner.reserve(widthPx, heightPx)
    override fun fit(widthPx: Int, heightPx: Int) = inner.fit(widthPx, heightPx)
    override val canvas: Boolean get() = inner.canvas
    override fun setTouchRect(r: androidx.compose.ui.geometry.Rect) = inner.setTouchRect(androidx.compose.ui.geometry.Rect.Zero)
}

object NoHost : IslandHost {
    override fun setFocusable(focusable: Boolean) {}
}

enum class Mode { IDLE, COMPACT, PEEK, EXPANDED }
enum class Gest { TAP, DOUBLE, LONG, LEFT, RIGHT, DOWN, UP }

private val SOFT = Color(0xFFB4B4BC)
private val CHIP = Color(0x26FFFFFF)

fun accentOf(a: IslandActivity?, s: Prefs): Color {
    // Follow the phone's Material You colours, except for urgent things (ringing alarms, calls) that keep their own colour
    // music always takes its album-art colour
    if (a != null && a.kind == Kind.MEDIA && a.accent != 0 && s.accentMode != "FIXED") return Color(a.accent)
    val sys = if (s.systemColors) Env.systemAccent() else null
    if (sys != null && (a == null || !a.alert)) return sys
    if (a == null || s.accentMode == "FIXED") return Color(s.accent)
    return if (a.accent != 0) Color(a.accent) else Color(a.kind.color)
}

/** The Dynamic Island. [maxWidthDp] is only used by in-app previews to stay inside their card. */
@Composable
fun IslandUi(
    state: IslandState,
    host: IslandHost = NoHost,
    preview: Boolean = false,
    maxWidthDp: Float? = null,
) {
    val s = DynaApp.prefs
    val hiddenByEnv = !preview && (
        (s.hideLandscape && Env.landscape) ||
            (s.hideFullscreen && Env.fullscreen) ||
            (!s.showOnLock && Env.keyguardLocked) ||
            (s.hideOnHome && Env.onHome) ||
            (Env.foregroundPkg.isNotEmpty() && Env.foregroundPkg in s.hiddenApps())
        )
    val gone = (hiddenByEnv || (!preview && Env.shadeOpen)) && state.activities.none { it.alert }
    // fade and shrink away (shade pulled down, hidden app...) instead of vanishing at once
    val vis by animateFloatAsState(if (gone) 0f else 1f, tween(if (gone) 180 else 240, easing = FastOutSlowInEasing), label = "vis")
    if (gone) SideEffect { host.setTouchRect(androidx.compose.ui.geometry.Rect.Zero) }
    if (gone && vis == 0f) {
        SideEffect { host.fit(1, 1) }
        return
    }

    val base = LocalDensity.current
    val scale = s.scale / 100f
    val dens = remember(base, scale, s.textScale) {
        Density(base.density * scale, base.fontScale * s.textScale / 100f)
    }
    CompositionLocalProvider(LocalDensity provides dens) {
        Box(
            Modifier.graphicsLayer {
                alpha = vis
                val k = 0.85f + 0.15f * vis
                scaleX = k; scaleY = k
                transformOrigin = TransformOrigin(0.5f, 0f)
            },
        ) {
            IslandContent(state, if (gone) NoTouchHost(host) else host, preview, scale, maxWidthDp)
        }
    }
}

/**
 * Quick tap = open. Press and hold a notification: it shrinks and buzzes harder and harder, then pops
 * (gone from the island and the shade). Let go early and it springs back. Moving the finger cancels.
 */
@Composable
private fun Modifier.popOrOpen(a: IslandActivity, view: android.view.View, onOpen: () -> Unit, onPop: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val hold = remember(a.id) { androidx.compose.animation.core.Animatable(0f) }
    val burst = remember(a.id) { androidx.compose.animation.core.Animatable(0f) }
    val canPop = a.kind == Kind.NOTIF
    val open by rememberUpdatedState(onOpen)
    val pop by rememberUpdatedState(onPop)
    return this
        .graphicsLayer {
            val h = hold.value
            val b = burst.value
            val k = 1f - 0.14f * h + 0.18f * b
            scaleX = k; scaleY = k
            alpha = 1f - b
            // the shiver gets stronger as it gets closer to popping
            translationX = if (h > 0f && b == 0f) kotlin.math.sin(h * 90f) * 2.2f * h * density else 0f
        }
        .pointerInput(a.id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var popped = false
                var job: kotlinx.coroutines.Job? = null
                if (canPop) job = scope.launch {
                    delay(220)
                    var step = 0
                    hold.animateTo(1f, tween(800, easing = LinearEasing)) {
                        val n = (value * 8).toInt()
                        if (n > step) { step = n; if (n % 2 == 0) Haptics.click(view) else Haptics.tick(view) }
                    }
                    popped = true
                    Haptics.heavy(view)
                    burst.animateTo(1f, tween(150, easing = FastOutSlowInEasing))
                    pop()
                }
                var moved = false
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!moved && (ch.isConsumed || (ch.position - down.position).getDistance() > viewConfiguration.touchSlop)) {
                        moved = true
                        if (!popped) { job?.cancel(); scope.launch { hold.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 700f)) } }
                    }
                    if (!ch.pressed) {
                        if (!popped) {
                            job?.cancel()
                            if (!moved && ch.uptimeMillis - down.uptimeMillis <= 300) {
                                Haptics.click(view)
                                open()
                            }
                            scope.launch { hold.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 600f)) }
                        }
                        break
                    }
                }
            }
        }
}

/** A sweep gradient turned by [deg] degrees around [c]. */
fun rotatedSweep(colors: List<Color>, deg: Float, c: Offset): Brush = object : androidx.compose.ui.graphics.ShaderBrush() {
    override fun createShader(size: Size): androidx.compose.ui.graphics.Shader =
        android.graphics.SweepGradient(c.x, c.y, colors.map { it.toArgb() }.toIntArray(), null).apply {
            setLocalMatrix(android.graphics.Matrix().apply { setRotate(deg, c.x, c.y) })
        }
}

/** The border's colours and current spin, so the camera ring can paint with exactly the same gradient. */
val LocalRingPaint = androidx.compose.runtime.staticCompositionLocalOf<() -> Pair<List<Color>, Float>?> { { null } }

/** The pill's sideways drag (px) and stretch, so things pinned to the camera can stay put. */
val LocalPillDrag = androidx.compose.runtime.staticCompositionLocalOf<() -> Pair<Float, Float>> { { 0f to 1f } }

private data class Face(val mode: Mode, val id: String?)

private fun Mode.rank() = when (this) { Mode.IDLE -> 0; Mode.COMPACT -> 1; Mode.PEEK -> 2; Mode.EXPANDED -> 3 }

@Composable
private fun IslandContent(state: IslandState, host: IslandHost, preview: Boolean, scale: Float, maxWidthDp: Float?) {
    val s = DynaApp.prefs
    val ctx = LocalContext.current
    val view = LocalView.current
    val dn = LocalDensity.current

    // a firm tick when the island opens, a light one when it closes, however it happened
    var wasOpen by remember { mutableStateOf(state.expanded) }
    LaunchedEffect(state.expanded) {
        if (state.expanded != wasOpen) {
            if (state.expanded) Haptics.open(view) else Haptics.close(view)
            wasOpen = state.expanded
        }
    }

    val ordered = state.ordered()
    val primary = ordered.firstOrNull()
    // Music + a running timer share the compact pill: music on the left, the timer's ring and time on the right.
    val mediaAct = ordered.firstOrNull { it.kind == Kind.MEDIA }
    val timerAct = ordered.firstOrNull { it.kind == Kind.TIMER && !isStaticTimer(it) }
    val targetMode = when {
        state.expanded -> Mode.EXPANDED
        primary == null -> Mode.IDLE
        state.spotlightId != null && primary.id == state.spotlightId -> Mode.PEEK
        else -> Mode.COMPACT
    }
    // Resizing (overlay-permission) hosts: grow the window a beat before the island grows.
    var shownMode by remember { mutableStateOf(targetMode) }
    LaunchedEffect(targetMode) {
        if (!preview && !host.canvas && targetMode == Mode.EXPANDED && shownMode != Mode.EXPANDED) {
            host.reserve(
                with(dn) { (s.expandedW + 40f).dp.roundToPx() },
                with(dn) { (Env.pillTopDp / scale + 460f).dp.roundToPx() },
            )
            delay(48)
        }
        shownMode = targetMode
    }
    val mode = if (host.canvas || preview) targetMode else shownMode
    // with the side bubble on, music and a timer each get their own spot instead of sharing the pill
    val merged = mode == Mode.COMPACT && mediaAct != null && timerAct != null && !s.bubble
    val pillTop = if (preview) 0f else Env.pillTopDp / scale
    val offX = if (host.canvas && !preview) Env.pillOffsetXdp / scale else 0f

    // Hidden-when-idle: the camera hole stays tappable. A tap brings the pill back for a few seconds, a swipe down opens it.
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(revealed) {
        if (revealed) {
            var last = state.lastInteraction
            while (true) {
                delay(4000)
                if (state.lastInteraction == last) { revealed = false; break }
                last = state.lastInteraction
            }
        }
    }
    // Hidden when idle: the island shrinks into the camera hole (and fades) instead of vanishing, so anything
    // new grows smoothly out of the camera. A tap brings the pill back for a few seconds, a swipe down opens it.
    val hiddenIdle = primary == null && !state.expanded && s.idleMode == "HIDDEN" && !preview && !revealed

    LaunchedEffect(mode) { if (mode != Mode.EXPANDED) host.setFocusable(false) }

    // ---- sizes (dp), all fixed per mode so the morph has exact targets
    val auto = s.autoSize && Env.cutoutHdp > 0f && !preview
    val idleW = if (auto) (Env.cutoutWdp + 18f) / scale else s.idleW.toFloat()
    val idleH = if (auto) (Env.cutoutHdp + 8f) / scale else s.idleH.toFloat()
    val screenMax = (maxWidthDp ?: (Env.screenWdp / scale)) - 12f
    val compactW = maxOf(s.compactW.toFloat(), idleW + 66f).coerceAtMost(screenMax)
    val peekW = (s.expandedW - 24f).coerceAtMost(screenMax)
    val peekH = maxOf(idleH + 30f, 62f)
    val expandedW = s.expandedW.toFloat().coerceAtMost(screenMax)
    // the "into the camera" size used when hidden
    val dot = if (Env.cutoutWdp > 0f && !preview) (minOf(Env.cutoutWdp, Env.cutoutHdp) * 0.5f / scale).coerceIn(10f, 24f) else 14f
    val cornerTarget = run {
        val roundness = s.roundness / 100f
        when (mode) {
            Mode.EXPANDED -> 16f + 22f * roundness
            Mode.PEEK -> (peekH / 2f) * (0.3f + 0.7f * roundness)
            else -> if (hiddenIdle) dot / 2f else (idleH / 2f) * (0.3f + 0.7f * roundness)
        }
    }
    val springDp = spring<Dp>(dampingRatio = s.damping, stiffness = s.stiffness)
    val corner by animateDpAsState(cornerTarget.dp, springDp, label = "corner")
    val shape = RoundedCornerShape(corner)
    val shownA by animateFloatAsState(if (hiddenIdle) 0f else 1f, tween(if (hiddenIdle) 260 else 140), label = "shown")
    val bg = Color(s.bgColor).copy(alpha = s.bgAlpha / 100f * shownA)
    val accent = accentOf(primary, s)

    // border colours, shared with the camera ring so both match exactly
    val ringColors: List<Color>? = when (s.borderMode) {
        "ACCENT" -> listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.85f))
        "GRADIENT" -> if (s.systemColors && Env.systemAccent() != null) {
            listOf(accent, Env.systemAccent(3) ?: accent, Env.systemAccent(2) ?: accent, accent)
        } else {
            listOf(accent, Color(0xFFBF5AF2), Color(0xFF0A84FF), accent)
        }
        else -> null
    }
    // the gradient spins once whenever something happens: a new activity, a peek, opening or closing
    val spin = remember { androidx.compose.animation.core.Animatable(0f) }
    var seen by remember { mutableStateOf<Any?>(null) }
    val eventKey = Triple(state.activities.size, state.spotlightId, state.expanded)
    LaunchedEffect(eventKey) {
        if (seen != null && seen != eventKey && s.borderMode == "GRADIENT") {
            spin.animateTo(spin.value + 360f, tween(1100, easing = FastOutSlowInEasing))
        }
        seen = eventKey
    }
    val borderMod = if (hiddenIdle || ringColors == null) Modifier else Modifier.drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        // drawn inside the clip, so twice the width shows as 1.5dp
        drawOutline(outline, rotatedSweep(ringColors, spin.value, center), style = Stroke(3.dp.toPx()))
    }
    val ringPaint: () -> Pair<List<Color>, Float>? = { ringColors?.let { it to spin.value } }

    // ---- gestures on the pill
    val onGesture by rememberUpdatedState<(Gest) -> Unit> { g ->
        Island.touch(state)
        if (hiddenIdle && g == Gest.TAP) {
            Haptics.tick(view)
            revealed = true
            return@rememberUpdatedState
        }
        val raw = if (primary == null) {
            when (g) {
                Gest.TAP -> s.iTap
                Gest.DOUBLE -> s.iDouble
                Gest.LONG -> s.iLong
                Gest.DOWN -> s.iSwipeDown
                else -> "NONE"
            }
        } else {
            when (g) {
                Gest.TAP -> s.gTap
                Gest.DOUBLE -> s.gDouble
                Gest.LONG -> s.gLong
                Gest.LEFT -> s.gSwipeL
                Gest.RIGHT -> s.gSwipeR
                Gest.DOWN -> s.gSwipeDown
                Gest.UP -> s.gSwipeUp
            }
        }
        val action = s.gesture(raw)
        // opening/closing has its own haptic (below); everything else gets a click
        if (action.type != ActionType.NONE && action.type != ActionType.EXPAND && action.type != ActionType.COLLAPSE) {
            if (g == Gest.LONG) Haptics.heavy(view) else Haptics.click(view)
        }
        Actions.run(ctx, action, if (merged) mediaAct else primary, state, preview)
    }
    val hasDouble = if (primary == null) s.gesture(s.iDouble).type != ActionType.NONE else s.gesture(s.gDouble).type != ActionType.NONE
    val hasLong = if (primary == null) s.gesture(s.iLong).type != ActionType.NONE else s.gesture(s.gLong).type != ActionType.NONE
    val expanded = mode == Mode.EXPANDED
    val modeNow by rememberUpdatedState(mode)
    val hasLongNow by rememberUpdatedState(hasLong)
    // Dragging the pill sideways moves it with your finger (with resistance) and it springs back on release,
    // using the same spring as the rest of the island, so the "animation style" setting shapes the bounce.
    var dragPx by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val maxPull = with(dn) { 34.dp.toPx() }
    fun rubber(x: Float): Float = kotlin.math.sign(x) * maxPull * (1f - kotlin.math.exp(-kotlin.math.abs(x) / (maxPull * 1.6f)))
    // read lazily (only while drawing), so dragging never recomposes the island
    val dragInfo: () -> Pair<Float, Float> = remember { { dragPx to (1f + kotlin.math.abs(dragPx) / (maxPull * 14f)) } }
    fun springBack() {
        val from = dragPx
        if (from == 0f) return
        scope.launch {
            androidx.compose.animation.core.animate(from, 0f, animationSpec = spring(dampingRatio = s.damping, stiffness = s.stiffness * 0.8f)) { v, _ -> dragPx = v }
        }
    }

    // One gesture = at most one action. Opening reacts as soon as the finger moves down (slow or fast);
    // once the island has opened or closed, the rest of that same touch is ignored.
    val swipeMod = Modifier.pointerInput(Unit) {
        val pull = 7.dp.toPx()
        val flick = 20.dp.toPx()
        val closeAt = 22.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startedOpen = modeNow == Mode.EXPANDED
            val vt = VelocityTracker()
            vt.addPosition(down.uptimeMillis, down.position)
            var dx = 0f
            var dy = 0f
            var done = false
            var axis = 0 // 0 = not decided, 1 = sideways, 2 = up/down: once sideways, it can't turn into an open
            val holdMs = viewConfiguration.longPressTimeoutMillis
            while (true) {
                val waitHold = !startedOpen && !done && axis == 0 && hasLongNow
                val ev = if (waitHold) {
                    val left = holdMs - (SystemClock.uptimeMillis() - down.uptimeMillis)
                    if (left <= 0) null else withTimeoutOrNull(left) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }
                if (ev == null) {
                    // held still long enough: that's a press-and-hold, never a tap
                    done = true
                    onGesture(Gest.LONG)
                    continue
                }
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                vt.addPosition(ch.uptimeMillis, ch.position)
                if (!ch.pressed) {
                    springBack()
                    if (!done) {
                        val v = vt.calculateVelocity()
                        val ax = kotlin.math.abs(dx)
                        val ay = kotlin.math.abs(dy)
                        if (!startedOpen && axis == 0 && ch.uptimeMillis - down.uptimeMillis <= 300) {
                            onGesture(Gest.TAP) // a quick, deliberate press and release
                        } else if (!startedOpen && axis == 1) {
                            if (ax > flick) onGesture(if (dx < 0) Gest.LEFT else Gest.RIGHT)
                        } else if (!startedOpen && axis == 2) {
                            if (dy > 3.dp.toPx() && (v.y > 500f || dy > flick)) onGesture(Gest.DOWN)
                            else if (ax > flick && ax > ay) onGesture(if (dx < 0) Gest.LEFT else Gest.RIGHT)
                            else if (dy < -flick && ay > ax) onGesture(Gest.UP)
                        } else if (!ch.isConsumed && dy < -6.dp.toPx() && ay > ax && v.y < -600f) {
                            Island.setExpanded(state, false)
                        }
                    }
                    break
                }
                val d = ch.positionChange()
                dx += d.x
                dy += d.y
                if (done) { ch.consume(); continue }
                // the slightest sideways start locks the gesture sideways; down has to be clearly down
                if (axis == 0) {
                    val ax0 = kotlin.math.abs(dx)
                    val ay0 = kotlin.math.abs(dy)
                    if (ax0 > 4.dp.toPx() && ax0 > ay0 * 0.7f) axis = 1
                    else if (ay0 > pull && ay0 > ax0 * 1.8f) axis = 2
                    else if (ax0 > pull || ay0 > pull) axis = 1
                }
                if (!startedOpen && axis == 1) {
                    ch.consume()
                    if (!hiddenIdle) dragPx = rubber(dx)
                } else if (!startedOpen && axis == 2) {
                    if (dy > pull) {
                        done = true
                        ch.consume()
                        springBack()
                        onGesture(Gest.DOWN)
                    } else if (kotlin.math.abs(dx) > pull || kotlin.math.abs(dy) > pull) {
                        ch.consume() // it's a swipe, not a tap
                        if (kotlin.math.abs(dx) > kotlin.math.abs(dy) && !hiddenIdle) dragPx = rubber(dx)
                    }
                } else if (!ch.isConsumed && dy < -closeAt && -dy > kotlin.math.abs(dx) * 1.2f) {
                    done = true
                    ch.consume()
                    Island.setExpanded(state, false)
                }
            }
        }
    }
    val gestureMod = swipeMod

    val showBubble = mode == Mode.COMPACT && s.bubble && ordered.size > 1 && !merged
    val bubbleExtra by animateDpAsState(if (showBubble) (idleH + 6f).dp else 0.dp, springDp, label = "bubble")

    // Resizing hosts only: size the window ahead of the animation, tighten it afterwards.
    if (!preview && !host.canvas) {
        LaunchedEffect(mode, showBubble) {
            val w = with(dn) { (expandedW.coerceAtLeast(compactW) + (if (showBubble) idleH + 6f else 0f) + 40f).dp.roundToPx() }
            val h = with(dn) { (pillTop + (if (mode == Mode.EXPANDED) 460f else maxOf(peekH, 40f) + 30f)).dp.roundToPx() }
            host.reserve(w, h)
        }
    }
    val pad = with(dn) { 8.dp.roundToPx() }

    val face = when (mode) {
        Mode.EXPANDED -> Face(mode, null)
        Mode.IDLE -> Face(mode, if (hiddenIdle) "hidden" else null)
        else -> Face(mode, if (merged) "merged" else primary?.id)
    }
    val slop = if (expanded) 0.dp else if (hiddenIdle) 30.dp else 14.dp
    // never smaller than the pill around the camera, so a springy shrink can't dip and show the hole
    val minW = if (hiddenIdle) dot else idleW
    val minH = if (hiddenIdle) dot else idleH

    Box(if (preview) Modifier else Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Row(
            Modifier
                .offset(x = offX.dp)
                .onSizeChanged { if (!preview && !host.canvas) host.fit(it.width + pad * 2, it.height + pad) }
                .onGloballyPositioned { if (!preview) host.setTouchRect(it.boundsInWindow()) },
            verticalAlignment = Alignment.Top,
        ) {
            Spacer(Modifier.width(bubbleExtra))
            // invisible touch margin around the pill, reaching up to the top edge of the screen
            Box(
                Modifier
                    .then(gestureMod)
                    .padding(start = slop, end = slop, bottom = slop)
                    .graphicsLayer {
                        translationX = dragPx
                        // a little stretch in the direction of the pull
                        scaleX = 1f + kotlin.math.abs(dragPx) / (maxPull * 14f)
                    },
            ) {
                CompositionLocalProvider(LocalPillDrag provides dragInfo, LocalRingPaint provides ringPaint) {
                AnimatedContent(
                    targetState = face,
                    modifier = Modifier
                        .padding(top = if (hiddenIdle) (pillTop + (idleH - dot) / 2f).coerceAtLeast(0f).dp else pillTop.dp)
                        .sizeIn(minWidth = minW.dp, minHeight = minH.dp)
                        .clip(shape)
                        .background(bg)
                        .then(borderMod)
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Initial)
                                    Island.touch(state)
                                }
                            }
                        },
                    contentAlignment = Alignment.TopCenter,
                    transitionSpec = {
                        val grow = targetState.mode.rank() > initialState.mode.rank()
                        val same = targetState.mode == initialState.mode
                        val origin = TransformOrigin(0.5f, 0f)
                        // growing: content scales in with the shape; shrinking: it simply fades in, perfectly still
                        val enter = if (grow) {
                            fadeIn(tween(200, delayMillis = 70)) +
                                scaleIn(tween(320, easing = FastOutSlowInEasing), initialScale = 0.9f, transformOrigin = origin)
                        } else {
                            fadeIn(tween(160, delayMillis = if (same) 0 else 60))
                        }
                        val exit = fadeOut(tween(if (grow) 90 else 110)) +
                            scaleOut(tween(220, easing = FastOutSlowInEasing), targetScale = if (grow) 1.06f else 0.9f, transformOrigin = origin)
                        (enter togetherWith exit).using(
                            SizeTransform(clip = true) { _, _ ->
                                spring(dampingRatio = s.damping, stiffness = s.stiffness, visibilityThreshold = IntSize.VisibilityThreshold)
                            },
                        )
                    },
                    label = "island",
                ) { f ->
                    when (f.mode) {
                        Mode.IDLE -> if (f.id == "hidden") Spacer(Modifier.size(dot.dp)) else Spacer(Modifier.size(idleW.dp, idleH.dp))
                        Mode.COMPACT -> Box(Modifier.size(compactW.dp, idleH.dp)) {
                            if (f.id == "merged" && mediaAct != null && timerAct != null) {
                                MergedCompact(mediaAct, timerAct, s)
                            } else {
                                val a = state.activities.firstOrNull { it.id == f.id }
                                if (a != null) CompactContent(a, accentOf(a, s), s)
                            }
                        }
                        Mode.PEEK -> Box(Modifier.size(peekW.dp, peekH.dp)) {
                            val a = state.activities.firstOrNull { it.id == f.id }
                            if (a != null) PeekContent(a, accentOf(a, s), s)
                        }
                        Mode.EXPANDED -> Column(
                            Modifier.width(expandedW.dp).animateContentSize(
                                spring(dampingRatio = 1f, stiffness = s.stiffness, visibilityThreshold = IntSize.VisibilityThreshold),
                            ),
                        ) {
                            // the top row sits beside the camera hole: controls left and right of it, content below
                            val camInset = if (preview || Env.cutoutBottomDp <= 0f) 0f
                            else ((Env.cutoutBottomDp + 4f) - Env.pillTopDp).coerceAtLeast(0f) / scale
                            val gap = if (preview || Env.cutoutWdp <= 0f) 36f else Env.cutoutWdp / scale + 34f
                            ExpandedContent(state, host, preview, maxOf(camInset, 40f), gap)
                        }
                    }
                }
                }
            }
            Box(Modifier.width(bubbleExtra).padding(top = pillTop.dp).height(idleH.dp)) {
                val second = ordered.getOrNull(1)
                if (showBubble && second != null) {
                    Box(
                        Modifier
                            .padding(start = 6.dp)
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(bg)
                            .tap { Island.touch(state); state.selectedId = second.id; state.spotlightId = null },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (second.kind == Kind.TIMER && !isStaticTimer(second)) {
                            // a timer in the bubble is just its draining ring
                            val now = rememberNow(!second.timerPaused)
                            HollowRing(timerFrac(second, now), accentOf(second, s), (idleH * 0.56f).dp, 2.6.dp)
                        } else {
                            LeadingGlyph(second, accentOf(second, s), 20.dp)
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ helpers

@Composable
fun Modifier.tap(onClick: () -> Unit): Modifier {
    val view = LocalView.current
    return this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
        Haptics.click(view)
        onClick()
    }
}

@Composable
fun T(
    text: String,
    size: Int = 14,
    color: Color = Color.White,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
) {
    Text(
        text = text, modifier = modifier, color = color, fontSize = size.sp, fontWeight = weight,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = align,
        style = TextStyle(lineHeight = (size * 1.22f).sp),
    )
}

@Composable
fun Pic(bmp: Bitmap, size: Dp, corner: Dp) {
    val ib = remember(bmp) { bmp.asImageBitmap() }
    Image(ib, null, Modifier.size(size).clip(RoundedCornerShape(corner)), contentScale = ContentScale.Crop)
}

@Composable
fun rememberNow(active: Boolean = true, step: Long = 250): Long {
    val st = produceState(System.currentTimeMillis(), active) {
        value = System.currentTimeMillis()
        while (active) {
            delay(step)
            value = System.currentTimeMillis()
        }
    }
    return st.value
}

fun fmtClock(ms: Long, ceil: Boolean): String {
    val total = (if (ceil) (ms.coerceAtLeast(0) + 999) else ms.coerceAtLeast(0)) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val sec = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

/** A timer-like notification without a running clock (a paused timer, a ringing alarm). */
fun isStaticTimer(a: IslandActivity): Boolean = !a.countDown && a.timerStart == 0L && !a.timerPaused

/** Remaining (countdown) or elapsed (stopwatch / call) milliseconds for a timer-like activity. */
fun timerValue(a: IslandActivity, now: Long): Long = when {
    a.timerPaused -> a.timerFrozenMs
    a.countDown -> a.timerEnd - now
    a.timerStart > 0 -> now - a.timerStart
    else -> 0L
}

@Composable
fun Ring(progress: Float, color: Color, size: Dp, stroke: Dp = 3.dp, track: Color = Color(0x33FFFFFF)) {
    val inf = rememberInfiniteTransition(label = "ring")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "spin")
    Canvas(Modifier.size(size)) {
        val w = stroke.toPx()
        val tl = Offset(w / 2, w / 2)
        val sz = Size(this.size.width - w, this.size.height - w)
        drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(w))
        if (progress < 0f) drawArc(color, spin, 100f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
        else drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
    }
}

@Composable
fun Bar(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "bar")
    val sweep by inf.animateFloat(-0.4f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "sweep")
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val h = this.size.height
        val r = CornerRadius(h / 2, h / 2)
        drawRoundRect(Color(0x33FFFFFF), Offset.Zero, this.size, r)
        if (progress < 0f) {
            val x = sweep * this.size.width
            val w = this.size.width * 0.4f
            val left = x.coerceAtLeast(0f)
            val right = (x + w).coerceAtMost(this.size.width)
            if (right > left) drawRoundRect(color, Offset(left, 0f), Size(right - left, h), r)
        } else {
            drawRoundRect(color, Offset.Zero, Size(this.size.width * progress.coerceIn(0f, 1f), h), r)
        }
    }
}

@Composable
fun Equalizer(playing: Boolean, color: Color) {
    val ctx = LocalContext.current
    // real levels from the audio output when allowed, a gentle fake animation otherwise
    DisposableEffect(playing) {
        if (playing) AudioViz.acquire(ctx)
        onDispose { if (playing) AudioViz.release() }
    }
    val real = AudioViz.live && playing
    val inf = rememberInfiniteTransition(label = "eq")
    val f0 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "a")
    val f1 by inf.animateFloat(0.3f, 1f, infiniteRepeatable(tween(560), RepeatMode.Reverse), label = "b")
    val f2 by inf.animateFloat(0.2f, 1f, infiniteRepeatable(tween(350), RepeatMode.Reverse), label = "c")
    val f3 by inf.animateFloat(0.3f, 0.9f, infiniteRepeatable(tween(480), RepeatMode.Reverse), label = "d")
    val bands = AudioViz.bands
    // every bar goes through a spring, so stopping lets them fall instead of snapping
    val sp = if (playing) spring<Float>(dampingRatio = 0.7f, stiffness = 2600f) else spring(dampingRatio = 1f, stiffness = 120f)
    fun target(i: Int): Float = when {
        !playing -> 0f
        real -> bands[i]
        else -> when (i) { 0 -> f0; 1 -> f1; 2 -> f2; else -> f3 }
    }
    val r0 by animateFloatAsState(target(0), sp, label = "r0")
    val r1 by animateFloatAsState(target(1), sp, label = "r1")
    val r2 by animateFloatAsState(target(2), sp, label = "r2")
    val r3 by animateFloatAsState(target(3), sp, label = "r3")
    Row(Modifier.height(16.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (idx in 0..3) {
            // scaled on the GPU layer: animating it never re-measures anything
            Box(
                Modifier.width(3.dp).fillMaxHeight()
                    .graphicsLayer {
                        val v = when (idx) { 0 -> r0; 1 -> r1; 2 -> r2; else -> r3 }
                        scaleY = 0.16f + 0.84f * v.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .background(color, RoundedCornerShape(2.dp)),
            )
        }
    }
}

// ------------------------------------------------------------------ compact / peek

@Composable
fun LeadingGlyph(a: IslandActivity, accent: Color, size: Dp = 24.dp) {
    val img: Bitmap? = if (a.kind == Kind.MEDIA) (a.art ?: a.icon) else (a.icon ?: a.art)
    val showImg = img != null && a.kind in listOf(Kind.MEDIA, Kind.NOTIF, Kind.EXTERNAL, Kind.PROGRESS, Kind.NAV)
    if (showImg && img != null) {
        Pic(img, size, size / 3.4f)
    } else {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Glyph(a.glyph ?: a.kind.glyph, accent, size * 0.82f, 1.9f)
        }
    }
}

/** Music on the left; where the visualizer would be there is a ring that empties as the timer runs down, with the time beside it. */
@Composable
private fun MergedCompact(m: IslandActivity, t: IslandActivity, s: Prefs) {
    val tAccent = accentOf(t, s)
    val now = rememberNow(!t.timerPaused)
    val v = timerValue(t, now)
    val frac = when {
        t.countDown && t.timerTotalMs > 0 -> (v.toFloat() / t.timerTotalMs).coerceIn(0f, 1f)
        t.countDown -> 1f
        else -> ((v % 60_000L) / 60_000f)
    }
    Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        LeadingGlyph(m, accentOf(m, s), 20.dp)
        Spacer(Modifier.weight(1f))
        HollowRing(frac, tAccent, 17.dp)
        Spacer(Modifier.width(6.dp))
        T(fmtClock(v, t.countDown), 12, tAccent, FontWeight.SemiBold)
    }
}

/** An outline ring: full at the start, draining clockwise as [fraction] falls to zero. */
@Composable
fun HollowRing(fraction: Float, color: Color, size: Dp, stroke: Dp = 2.4.dp) {
    Canvas(Modifier.size(size)) {
        val w = stroke.toPx()
        val tl = Offset(w / 2, w / 2)
        val sz = Size(this.size.width - w, this.size.height - w)
        drawArc(color.copy(alpha = 0.22f), 0f, 360f, false, tl, sz, style = Stroke(w))
        if (fraction > 0f) drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
    }
}

/** How much of a timer is left, 0..1 (a stopwatch sweeps once a minute). */
fun timerFrac(t: IslandActivity, now: Long): Float {
    val v = timerValue(t, now)
    return when {
        t.countDown && t.timerTotalMs > 0 -> (v.toFloat() / t.timerTotalMs).coerceIn(0f, 1f)
        t.countDown -> 1f
        else -> (v % 60_000L) / 60_000f
    }
}

/**
 * A thin ring around the camera hole that fills as the song plays, with the album colour fading along it.
 * The pill is centred on the camera, so the ring is drawn at the pill's centre.
 */
/** Where the song is right now, in ms, ticking while it plays. */
@Composable
fun rememberSongPos(m: app.dynaisland.data.MediaData): Long {
    val playing = m.playing
    fun at(e: Long): Long {
        val p = if (playing) m.position + ((e - m.stamp) * m.speed).toLong() else m.position
        return if (m.duration > 0) p.coerceIn(0, m.duration) else p.coerceAtLeast(0)
    }
    val nowE = produceState(SystemClock.elapsedRealtime(), playing, m.position, m.stamp) {
        value = SystemClock.elapsedRealtime()
        while (playing) {
            // wake right after the song crosses its next whole second, so every clock flips together
            val p = at(SystemClock.elapsedRealtime())
            delay(((1000 - p % 1000) / m.speed.coerceAtLeast(0.1f)).toLong().coerceIn(16, 1000) + 8)
            value = SystemClock.elapsedRealtime()
        }
    }.value
    return at(nowE)
}

/** Played and left, in whole seconds that always add up to the song's length. */
fun songClocks(pos: Long, duration: Long): Pair<Long, Long> {
    val played = pos / 1000
    val total = (duration + 500) / 1000
    return played * 1000 to (total - played).coerceAtLeast(0) * 1000
}

/** 1:05 / 12:30 / 1:02:03, no leading zero, for the small pill. */
fun fmtShort(ms: Long): String {
    val t = ms.coerceAtLeast(0) / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val sec = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

@Composable
private fun CameraRing(a: IslandActivity, accent: Color) {
    val m = a.media ?: return
    if (m.duration <= 0) return
    val pos = rememberSongPos(m)
    val target = pos.toFloat() / m.duration
    val frac by animateFloatAsState(target, tween(500, easing = LinearEasing), label = "camring")
    val scale = DynaApp.prefs.scale / 100f
    val holeDp = if (Env.cutoutWdp > 0f) (minOf(Env.cutoutWdp, Env.cutoutHdp) * 0.42f / scale).coerceIn(9f, 20f) else 12f
    // a second colour: the album colour shifted a little in hue and brightness, for the fade along the ring
    val second = remember(accent) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
        hsv[0] = (hsv[0] + 40f) % 360f
        hsv[2] = (hsv[2] * 1.1f).coerceAtMost(1f)
        Color(android.graphics.Color.HSVToColor(hsv))
    }
    val drag = LocalPillDrag.current
    val ringPaint = LocalRingPaint.current
    // stays put over the camera while the pill is dragged sideways
    Canvas(Modifier.fillMaxSize().graphicsLayer {
        val (px, sx) = drag()
        translationX = -px / sx
        scaleX = 1f / sx
    }) {
        val r = holeDp.dp.toPx() / 2f + 3.5.dp.toPx()
        val c = Offset(size.width / 2f + (DynaApp.prefs.ringOffsetX / scale).dp.toPx(), size.height / 2f)
        val w = 2.4.dp.toPx()
        val tl = Offset(c.x - r, c.y - r)
        val sz = Size(r * 2, r * 2)
        drawArc(accent.copy(alpha = 0.16f), 0f, 360f, false, tl, sz, style = Stroke(w))
        val paint = ringPaint()
        if (paint != null && frac > 0f) {
            // same colours at the same angles as the border around it
            drawArc(rotatedSweep(paint.first, paint.second, c), -90f, 360f * frac, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
        } else if (frac > 0f) {
            rotate(-90f, c) {
                drawArc(
                    Brush.sweepGradient(
                        0f to second.copy(alpha = 0.25f),
                        (frac * 0.6f) to second,
                        frac to accent,
                        center = c,
                    ),
                    0f, 360f * frac, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
private fun CompactContent(a: IslandActivity, accent: Color, s: Prefs) {
    if (a.kind == Kind.MEDIA) CameraRing(a, accent)
    if (a.kind == Kind.TIMER && !isStaticTimer(a)) {
        // timer in the pill: time left on the left, the draining ring on the right
        val now = rememberNow(!a.timerPaused)
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            T(fmtClock(timerValue(a, now), a.countDown), 13, if (a.timerPaused) SOFT else accent, FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            HollowRing(timerFrac(a, now), accent, 17.dp)
        }
        return
    }
    val m = a.media
    if (a.kind == Kind.MEDIA && m != null && m.duration > 0) {
        // music: art + time played on the left, time left + visualizer on the right, ring around the camera between
        val pos = rememberSongPos(m)
        Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            LeadingGlyph(a, accent, 20.dp)
            Spacer(Modifier.width(6.dp))
            val (played, left) = songClocks(pos, m.duration)
            T(fmtShort(played), 11, SOFT, FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            T("-" + fmtShort(left), 11, SOFT, FontWeight.Medium)
            Spacer(Modifier.width(6.dp))
            Trailing(a, accent, s)
        }
        return
    }
    Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        LeadingGlyph(a, accent, 20.dp)
        Spacer(Modifier.weight(1f))
        Trailing(a, accent, s)
    }
}

@Composable
private fun Trailing(a: IslandActivity, accent: Color, s: Prefs) {
    when (a.kind) {
        Kind.MEDIA -> if (s.waveform) Equalizer(a.media?.playing == true, accent) else Ico(if (a.media?.playing == true) Ic.PLAY else Ic.PAUSE, accent, 14.dp)
        Kind.CALL -> {
            val now = rememberNow(a.timerStart > 0)
            T(if (a.timerStart > 0) fmtClock(now - a.timerStart, false) else "…", 12, accent, FontWeight.SemiBold)
        }
        Kind.TIMER -> if (isStaticTimer(a)) {
            if (a.text.isBlank()) Glyph(a.glyph ?: "⏱️", accent, 16.dp) else T(a.text.take(9), 11, accent, FontWeight.SemiBold)
        } else {
            val now = rememberNow(!a.timerPaused)
            val v = timerValue(a, now)
            T(fmtClock(v, a.countDown), 11, accent, FontWeight.SemiBold)
        }
        Kind.PROGRESS -> Ring(a.progress, accent, 18.dp, 2.5.dp)
        Kind.CHARGING -> T("${(a.progress * 100).toInt()}%", 12, accent, FontWeight.SemiBold)
        Kind.FLASH -> T("On", 12, accent, FontWeight.SemiBold)
        Kind.NOTIF -> Box(Modifier.size(8.dp).background(accent, CircleShape))
        else -> {
            if (a.progress >= 0f) Ring(a.progress, accent, 18.dp, 2.5.dp)
            else if (a.timerEnd > 0L) {
                val now = rememberNow(true)
                T(fmtClock(a.timerEnd - now, true), 12, accent, FontWeight.SemiBold)
            } else T(a.text.take(10), 11, SOFT)
        }
    }
}

@Composable
private fun PeekContent(a: IslandActivity, accent: Color, s: Prefs) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LeadingGlyph(a, accent, 38.dp)
        Column(Modifier.weight(1f)) {
            T(a.title.ifBlank { a.appName }, 14, Color.White, FontWeight.SemiBold)
            if (a.text.isNotBlank()) T(a.text, 12, SOFT)
        }
        Trailing(a, accent, s)
    }
}

// ------------------------------------------------------------------ expanded

@Composable
private fun ExpandedContent(state: IslandState, host: IslandHost, preview: Boolean, topH: Float, gap: Float) {
    val s = DynaApp.prefs
    val ctx = LocalContext.current
    // quick system blips (ringer, Bluetooth, DND...) are not worth a page of their own
    val all = state.sorted()
    val list = all.filter { !(it.kind == Kind.SYSTEM && it.expiresAt > 0L && !it.alert) }.ifEmpty { all }
    if (list.isEmpty()) { QuickPanel(state, preview, topH, gap); return }
    val listNow by rememberUpdatedState(list)
    val view = LocalView.current
    val startIdx = list.indexOfFirst { it.id == (state.selectedId ?: state.spotlightId) }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = startIdx) { list.size }

    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { i ->
            if (listNow.getOrNull(i)?.id != state.selectedId && state.selectedId != null) Haptics.tick(view)
            listNow.getOrNull(i)?.let { state.selectedId = it.id }
        }
    }
    val target = list.indexOfFirst { it.id == state.selectedId }
    LaunchedEffect(state.selectedId, list.size) {
        if (target >= 0 && target != pager.currentPage && target < pager.pageCount) pager.animateScrollToPage(target)
    }

    val run: (ControlItem, IslandActivity?) -> Unit = { item, act ->
        Island.touch(state)
        Actions.run(ctx, item, act, state, preview)
    }
    val current = list.getOrNull(pager.currentPage.coerceIn(0, list.size - 1))

    Column(Modifier.fillMaxWidth()) {
        TopControls(s.controlItems(), current, run, topH, gap, s.showControlsBar)

        HorizontalPager(
            state = pager,
            modifier = Modifier.heightIn(min = 118.dp),
            userScrollEnabled = list.size > 1,
            pageSpacing = 12.dp,
            verticalAlignment = Alignment.Top,
        ) { i ->
            val a = list.getOrNull(i)
            if (a != null) Box(
                Modifier
                    .fillMaxWidth()
                    .popOrOpen(a, view, onOpen = {
                        // a quick tap on the card opens it, just like tapping the pill
                        Actions.run(ctx, ControlItem(ActionType.OPEN_ACTIVITY_APP), a, state, preview)
                    }, onPop = {
                        if (preview) Island.removeFrom(state, a.id) else app.dynaisland.service.IslandNotificationService.instance?.pop(a.id) ?: Island.remove(a.id)
                    })
                    .padding(horizontal = 18.dp),
            ) {
                ExpandedCard(a, accentOf(a, s), preview, host, state)
            }
        }

        if (list.size > 1) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
                list.forEachIndexed { i, a ->
                    val on = i == pager.currentPage
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (on) 7.dp else 5.dp)
                            .background(if (on) accentOf(a, s) else Color(0x55FFFFFF), CircleShape)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}

/** What opens when you pull down the idle island: quick timers and your control bar. */
@Composable
private fun QuickPanel(state: IslandState, preview: Boolean, topH: Float, gap: Float) {
    val s = DynaApp.prefs
    val ctx = LocalContext.current
    val run: (ControlItem, IslandActivity?) -> Unit = { item, act ->
        Island.touch(state)
        Actions.run(ctx, item, act, state, preview)
    }
    fun start(label: String, ms: Long) {
        Island.touch(state)
        if (preview) Demo.firePreview(state, "Timer") else TimerEngine.startCountdown(ctx, ms, label)
    }
    Column(Modifier.fillMaxWidth()) {
        TopControls(s.controlItems(), null, run, topH, gap, s.showControlsBar)
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            T("Start a timer", 13, SOFT, FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(Modifier.size(32.dp).clip(CircleShape).background(CHIP).tap { run(ControlItem(ActionType.OPEN_SETTINGS), null) }, contentAlignment = Alignment.Center) {
                Ico(Ic.GEAR, Color.White, 17.dp, 1.8f)
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for ((label, ms) in listOf("1 min" to 60_000L, "5 min" to 300_000L, "10 min" to 600_000L, "15 min" to 900_000L, "30 min" to 1_800_000L, "1 hour" to 3_600_000L)) {
                ActionChip(label, Tone.NEUTRAL) { start(label, ms) }
            }
            ActionChip("Stopwatch", Tone.NEUTRAL) {
                Island.touch(state)
                if (preview) Demo.firePreview(state, "Timer") else TimerEngine.startStopwatch(ctx)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** The controls row at the top of the open island: plain icons, split around the camera hole. */
@Composable
private fun TopControls(
    items: List<ControlItem>,
    a: IslandActivity?,
    run: (ControlItem, IslandActivity?) -> Unit,
    height: Float,
    gap: Float,
    show: Boolean,
) {
    val list = if (show) items.take(6) else emptyList()
    if (list.isEmpty()) { Spacer(Modifier.height(height.dp)); return }
    val half = (list.size + 1) / 2
    Row(Modifier.fillMaxWidth().height(height.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (it in list.take(half)) ControlIcon(it, a, run)
        }
        Spacer(Modifier.width(gap.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (it in list.drop(half)) ControlIcon(it, a, run)
        }
    }
}

@Composable
private fun ControlIcon(it: ControlItem, a: IslandActivity?, run: (ControlItem, IslandActivity?) -> Unit) {
    val ctx = LocalContext.current
    Box(Modifier.size(40.dp).tap { run(it, a) }, contentAlignment = Alignment.Center) {
        val icon = if (it.type == ActionType.OPEN_APP && it.param.isNotBlank()) AppInfo.icon(ctx, it.param) else null
        when {
            it.type == ActionType.RINGER -> {
                // shows what the phone is doing right now: sound on, vibrate or silent
                val rm = Env.ringerMode
                Ico(
                    when (rm) { 0 -> Ic.BELL_OFF; 1 -> Ic.VIBRATE; else -> Ic.BELL },
                    if (rm == 1) accentOf(null, DynaApp.prefs) else Color.White, 22.dp, 1.8f,
                )
            }
            it.type == ActionType.FLASHLIGHT && app.dynaisland.engine.Torch.on ->
                Ico(Ic.TORCH, accentOf(null, DynaApp.prefs), 22.dp, 1.8f)
            icon != null -> Pic(icon, 22.dp, 6.dp)
            else -> Glyph(it.type.glyph, Color.White, 22.dp, 1.8f)
        }
    }
}

@Composable
fun ActionChip(label: String, tone: Tone, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // buttons follow the theme (and the island's border) instead of bright green and red
    val bg = when (tone) {
        Tone.GOOD -> Good
        Tone.BAD -> Bad
        Tone.NEUTRAL -> CHIP
    }
    val fg = if (tone != Tone.NEUTRAL && bg.luminance() > 0.45f) Color(0xFF1B1B1F) else Color.White
    Box(
        modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(bg).tap(onClick),
        contentAlignment = Alignment.Center,
    ) { T(label, 14, fg, FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp)) }
}

@Composable
private fun ActionRow(actions: List<ActivityAction>, extra: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (act in actions.take(3)) ActionChip(act.label, act.tone, Modifier.weight(1f)) { act.run() }
        extra()
    }
}

@Composable
private fun ExpandedCard(a: IslandActivity, accent: Color, preview: Boolean, host: IslandHost, state: IslandState) {
    when (a.kind) {
        Kind.MEDIA -> MediaCard(a, accent)
        Kind.CALL -> CallCard(a, accent)
        Kind.TIMER -> TimerCard(a, accent)
        Kind.CHARGING -> ChargingCard(a, accent)
        Kind.FLASH -> FlashCard(state)
        else -> GenericCard(a, accent, host, state)
    }
}

// ---- music
@Composable
private fun MediaCard(a: IslandActivity, accent: Color) {
    val m = a.media
    if (m == null) { GenericCard(a, accent, NoHost, null); return }
    val pos = rememberSongPos(m)
    val frac = if (m.duration > 0) pos.toFloat() / m.duration else 0f
    val tc = m.controller?.transportControls

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (a.art != null) Pic(a.art, 54.dp, 12.dp) else Box(
                Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(CHIP), contentAlignment = Alignment.Center
            ) { Ico(Ic.NOTE, SOFT, 26.dp, 1.8f) }
            Column(Modifier.weight(1f)) {
                T(m.title, 16, Color.White, FontWeight.Bold)
                T(m.artist, 14, SOFT)
                if (a.appName.isNotBlank()) T(a.appName, 11, accent.copy(alpha = 0.9f))
            }
            Equalizer(m.playing, accent)
        }
        Spacer(Modifier.height(10.dp))
        SeekBar(frac, accent, m.duration > 0, m.playing) { f -> tc?.seekTo((f * m.duration).toLong()) }
        Row(Modifier.fillMaxWidth()) {
            val (played, left) = songClocks(pos, m.duration)
            T(fmtShort(played), 11, SOFT)
            Spacer(Modifier.weight(1f))
            T(if (m.duration > 0) "-" + fmtShort(left) else "", 11, SOFT)
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).tap { tc?.skipToPrevious() }, contentAlignment = Alignment.Center) { MediaIcon(0, Color.White, 24.dp) }
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(Color.White).tap {
                    if (m.playing) tc?.pause() else tc?.play()
                },
                contentAlignment = Alignment.Center,
            ) { MediaIcon(if (m.playing) 2 else 1, Color.Black, 22.dp) }
            Box(Modifier.size(46.dp).tap { tc?.skipToNext() }, contentAlignment = Alignment.Center) { MediaIcon(3, Color.White, 24.dp) }
        }
    }
}

/**
 * Material You seek bar, like the Pixel's media player: the played part is a wave that flows while music
 * plays and flattens out when paused, then a short upright thumb, then a thin track.
 */
@Composable
private fun SeekBar(frac: Float, accent: Color, enabled: Boolean, playing: Boolean, onSeek: (Float) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val view = LocalView.current
    val shown = drag ?: frac
    val inf = rememberInfiniteTransition(label = "wave")
    val phase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    val amp by animateFloatAsState(if (playing && drag == null) 1f else 0f, tween(450, easing = FastOutSlowInEasing), label = "amp")
    Box(
        Modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(enabled) {
                if (enabled) detectTapGestures { o -> Haptics.tick(view); seek((o.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(enabled) {
                if (enabled) detectHorizontalDragGestures(
                    onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { drag?.let { seek(it) }; drag = null; Haptics.tick(view) },
                    onDragCancel = { drag = null },
                    onHorizontalDrag = { change, _ -> change.consume(); drag = (change.position.x / size.width).coerceIn(0f, 1f) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            val w = size.width
            val cy = size.height / 2
            val x = w * shown.coerceIn(0f, 1f)
            val stroke = 3.dp.toPx()
            val gapPx = 5.dp.toPx()
            val wave = 3.dp.toPx() * amp
            val wl = 22.dp.toPx()
            // played: a flowing sine wave
            if (x > gapPx) {
                val p = Path()
                var px = 0f
                val end = x - gapPx
                p.moveTo(0f, cy)
                while (px <= end) {
                    val y = cy + wave * kotlin.math.sin(((px / wl) - phase) * 2f * Math.PI.toFloat())
                    p.lineTo(px, y)
                    px += 2f
                }
                drawPath(p, accent, style = Stroke(stroke, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            // remaining: a thin flat track
            if (x + gapPx < w) {
                drawLine(Color(0x40FFFFFF), Offset(x + gapPx, cy), Offset(w, cy), 2.dp.toPx(), StrokeCap.Round)
            }
            // thumb: a short upright bar
            val th = if (drag != null) 22.dp.toPx() else 16.dp.toPx()
            drawLine(accent, Offset(x, cy - th / 2), Offset(x, cy + th / 2), 4.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
fun MediaIcon(kind: Int, color: Color, dp: Dp) {
    Ico(
        when (kind) { 0 -> Ic.PREV; 1 -> Ic.PLAY; 2 -> Ic.PAUSE; else -> Ic.NEXT },
        color, dp, 1.6f,
    )
}

// ---- calls
@Composable
private fun CallCard(a: IslandActivity, accent: Color) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (a.art != null) Pic(a.art, 56.dp, 28.dp) else Box(
                Modifier.size(56.dp).clip(CircleShape).background(Good), contentAlignment = Alignment.Center
            ) { Ico(Ic.PHONE, Color.White, 24.dp, 1.9f) }
            Column(Modifier.weight(1f)) {
                T(a.title, 19, Color.White, FontWeight.Bold)
                if (a.timerStart > 0) {
                    val now = rememberNow(true)
                    T(fmtClock(now - a.timerStart, false), 15, Good)
                } else T(a.text.ifBlank { "Incoming call" }, 14, SOFT)
            }
        }
        if (a.actions.isNotEmpty()) ActionRow(a.actions)
        else if (a.open != null) ActionRow(listOf(ActivityAction("Open", Tone.GOOD) { a.open.invoke() }))
    }
}

// ---- timers
@Composable
private fun TimerCard(a: IslandActivity, accent: Color) {
    val now = rememberNow(!a.timerPaused && !isStaticTimer(a), 200)
    val v = timerValue(a, now)
    val static = isStaticTimer(a)
    val done = a.alert
    val frac = if (a.countDown && a.timerTotalMs > 0) (v.toFloat() / a.timerTotalMs).coerceIn(0f, 1f) else -2f
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(contentAlignment = Alignment.Center) {
                if (frac >= 0f && !done) Ring(frac, accent, 56.dp, 5.dp) else Box(Modifier.size(56.dp).clip(CircleShape).background(CHIP))
                Glyph(a.glyph ?: "⏱️", Color.White, 24.dp)
            }
            Column(Modifier.weight(1f)) {
                T(a.title, 14, SOFT)
                if (done) T(a.text.ifBlank { a.title }, 26, accent, FontWeight.Bold)
                else if (static) T(a.text.ifBlank { "Paused" }, 24, Color.White, FontWeight.Bold)
                else T(fmtClock(v, a.countDown), 32, if (a.timerPaused) SOFT else Color.White, FontWeight.Bold)
            }
        }
        if (a.actions.isNotEmpty()) ActionRow(a.actions)
    }
}

// ---- flashlight: drag the beam to change the strength, like the Pixel's own flashlight panel
@Composable
private fun FlashCard(state: IslandState) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val warm = Color(0xFFFFC9A8)
    val max = Torch.max
    val frac = if (Torch.adjustable) Torch.level.toFloat() / max else 1f
    val shown by animateFloatAsState(frac, spring(dampingRatio = 0.9f, stiffness = 900f), label = "flash")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(
            Modifier
                .width(84.dp)
                .height(150.dp)
                .pointerInput(Torch.adjustable) {
                    if (!Torch.adjustable) return@pointerInput
                    var last = -1
                    fun at(y: Float) {
                        val f = (1f - (y / size.height)).coerceIn(0f, 1f)
                        val lv = (1 + (f * (max - 1)).roundToInt()).coerceIn(1, max)
                        if (lv != last) { last = lv; Torch.setLevel(ctx, lv); Haptics.tick(view) }
                        Island.touch(state)
                    }
                    detectVerticalDragGestures(
                        onDragStart = { at(it.y) },
                        onVerticalDrag = { ch, _ -> ch.consume(); at(ch.position.y) },
                    )
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val bodyTop = h - 34.dp.toPx()
                // the beam: a soft cone whose height and glow follow the strength
                val top = bodyTop - (bodyTop - 4.dp.toPx()) * (0.15f + 0.85f * shown)
                val beam = Path().apply {
                    moveTo(w * 0.5f - 10.dp.toPx(), bodyTop - 4.dp.toPx())
                    lineTo(w * 0.5f + 10.dp.toPx(), bodyTop - 4.dp.toPx())
                    lineTo(w * 0.5f + w * 0.42f * (0.5f + 0.5f * shown), top)
                    lineTo(w * 0.5f - w * 0.42f * (0.5f + 0.5f * shown), top)
                    close()
                }
                drawPath(
                    beam,
                    Brush.verticalGradient(
                        listOf(warm.copy(alpha = 0f), warm.copy(alpha = 0.35f + 0.6f * shown)),
                        startY = top, endY = bodyTop,
                    ),
                )
            }
            Box(Modifier.padding(bottom = 2.dp)) { Ico(Ic.TORCH, warm, 30.dp, 2f) }
        }
        Column(Modifier.weight(1f)) {
            T("Flashlight", 18, Color.White, FontWeight.Bold)
            T(if (Torch.adjustable) "Strength ${(frac * 100).roundToInt()}%" else "On", 14, SOFT)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).border(1.5.dp, warm, RoundedCornerShape(20.dp))
                        .tap { Torch.set(ctx, false) }.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { T("Turn off", 14, warm, FontWeight.SemiBold) }
                Box(
                    Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(warm)
                        .tap { Island.setExpanded(state, false) }.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { T("Done", 14, Color(0xFF3A1D0A), FontWeight.SemiBold) }
            }
        }
    }
}

// ---- charging
@Composable
private fun ChargingCard(a: IslandActivity, accent: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Ring(a.progress.coerceAtLeast(0f), accent, 64.dp, 6.dp)
            Ico(Ic.BOLT, Color.White, 24.dp, 1.8f)
        }
        Column(Modifier.weight(1f)) {
            T(a.title, 18, Color.White, FontWeight.Bold)
            T(a.text, 14, SOFT)
        }
        T("${(a.progress * 100).toInt()}%", 30, accent, FontWeight.Bold)
    }
}

// ---- everything else (messages, downloads, navigation, system, external)
@Composable
private fun GenericCard(a: IslandActivity, accent: Color, host: IslandHost, state: IslandState?) {
    var replying by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }

    LaunchedEffect(replying) {
        state?.typing = replying
        host.setFocusable(replying)
        if (replying) {
            delay(200)
            try { focus.requestFocus() } catch (_: Throwable) {}
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LeadingGlyph(a, accent, 46.dp)
            Column(Modifier.weight(1f)) {
                if (a.appName.isNotBlank() && a.kind != Kind.SYSTEM) T(a.appName, 11, accent.copy(alpha = 0.95f), FontWeight.SemiBold)
                T(a.title, 16, Color.White, FontWeight.Bold)
                if (a.text.isNotBlank() && a.messages.size <= 1) T(a.text, 13, SOFT, maxLines = 3)
            }
            if (a.timerEnd > 0L) {
                val now = rememberNow(true)
                T(fmtClock(a.timerEnd - now, true), 18, accent, FontWeight.Bold)
            }
        }
        if (a.progress >= 0f || a.indeterminate) {
            Spacer(Modifier.height(10.dp))
            Bar(if (a.indeterminate) -1f else a.progress, accent)
        }
        if (a.messages.size > 1) {
            // the conversation so far, newest at the bottom, like a chat
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (m in a.messages.takeLast(4)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.me) Arrangement.End else Arrangement.Start) {
                        Column(
                            Modifier
                                .widthIn(max = 250.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (m.me) accent.copy(alpha = 0.85f) else CHIP)
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            if (!m.me && m.sender != a.title) T(m.sender, 10, accent, FontWeight.SemiBold)
                            T(m.text, 13, if (m.me) Color.Black else Color.White, maxLines = 4)
                        }
                    }
                }
            }
        }
        if (replying) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp)).background(CHIP).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                    BasicTextField(
                        value = draft, onValueChange = { draft = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(accent), singleLine = true,
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                    if (draft.isEmpty()) T("Reply…", 14, Color(0x88FFFFFF))
                }
                ActionChip("Send", Tone.GOOD) {
                    // stays open so you can keep chatting; swipe up or tap away to close
                    if (draft.isNotBlank()) a.reply?.invoke(draft.trim())
                    draft = ""
                }
            }
        } else if (a.actions.isNotEmpty() || a.reply != null) {
            ActionRow(a.actions.take(if (a.reply != null) 2 else 3)) {
                if (a.reply != null) ActionChip("Reply", Tone.GOOD, Modifier.weight(1f)) { replying = true }
            }
        }
    }
}
