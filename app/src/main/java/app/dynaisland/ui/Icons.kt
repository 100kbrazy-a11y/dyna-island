package app.dynaisland.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dyna Island's own icon set. Every icon is drawn by hand on a 24 x 24 grid with rounded strokes,
 * so the whole app shares one look instead of mixing in the system's emoji.
 */
enum class Ic {
    PHONE, STOPWATCH, ALARM, COMPASS, SPARK, NOTE, DOWNLOAD, UPLOAD, TORCH, BOLT, BELL, BELL_OFF, GEAR, BLOCK,
    CHEV_DOWN, CLOSE, ARROW_R, ARROW_L, PLAY, PAUSE, NEXT, PREV, PLAY_PAUSE, CAMERA, SCREENSHOT, LOCK, UNLOCK,
    HOME, LAYERS, SLIDERS, POWER, VOL_HI, VOL_LO, VOL_OFF, VIBRATE, HOURGLASS, ROCKET, LINK, CHAT, BATT, BATT_LOW,
    PLANE, MOON, HEADPHONES, BLUETOOTH, MIC, RECORD, CHECK, CHECK_RING, PALETTE, ACCESS, EYE, EYE_OFF, SEARCH,
    PUZZLE, PLUG, FLASK, REFRESH, DEVICE, WRENCH, SIGNAL, TARGET, BUBBLES, PIN, TV, CLAPPER, PLUS, WAND, TOUCH,
    TOUCH_DOWN, RULER, SWIRL, CODE, MEGAPHONE, ISLAND, WINDOW,
}

/** Maps the emoji strings used around the code base (and by other apps through the public API) to our own icons. */
fun icOf(glyph: String?): Ic? {
    if (glyph == null) return null
    return when (glyph.replace("️", "").trim()) {
        "📞" -> Ic.PHONE
        "⏱" -> Ic.STOPWATCH
        "⏰" -> Ic.ALARM
        "🧭" -> Ic.COMPASS
        "✨" -> Ic.SPARK
        "🎵" -> Ic.NOTE
        "⬇", "📥" -> Ic.DOWNLOAD
        "📤" -> Ic.UPLOAD
        "🔦" -> Ic.TORCH
        "⚡" -> Ic.BOLT
        "🔔" -> Ic.BELL
        "🔕" -> Ic.BELL_OFF
        "⚙" -> Ic.GEAR
        "🚫" -> Ic.BLOCK
        "🔽" -> Ic.CHEV_DOWN
        "✖", "✕" -> Ic.CLOSE
        "➡" -> Ic.ARROW_R
        "⬅" -> Ic.ARROW_L
        "⏯" -> Ic.PLAY_PAUSE
        "⏸" -> Ic.PAUSE
        "⏭" -> Ic.NEXT
        "⏮" -> Ic.PREV
        "📷" -> Ic.CAMERA
        "📸" -> Ic.SCREENSHOT
        "🔒" -> Ic.LOCK
        "🔓" -> Ic.UNLOCK
        "🏠" -> Ic.HOME
        "🗂" -> Ic.LAYERS
        "🎛" -> Ic.SLIDERS
        "⏻" -> Ic.POWER
        "🔊" -> Ic.VOL_HI
        "🔉", "🔈" -> Ic.VOL_LO
        "🔇" -> Ic.VOL_OFF
        "📳" -> Ic.VIBRATE
        "⏲" -> Ic.HOURGLASS
        "🚀" -> Ic.ROCKET
        "🔗" -> Ic.LINK
        "💬" -> Ic.CHAT
        "🔋" -> Ic.BATT
        "🪫" -> Ic.BATT_LOW
        "✈" -> Ic.PLANE
        "🌙" -> Ic.MOON
        "🎧" -> Ic.HEADPHONES
        "🔵" -> Ic.BLUETOOTH
        "🎙" -> Ic.MIC
        "🔴" -> Ic.RECORD
        "✅" -> Ic.CHECK_RING
        "👇" -> Ic.TOUCH_DOWN
        "👆" -> Ic.TOUCH
        "🎨" -> Ic.PALETTE
        "♿" -> Ic.ACCESS
        "🪟" -> Ic.WINDOW
        "📣" -> Ic.MEGAPHONE
        "🏝" -> Ic.ISLAND
        "📐" -> Ic.RULER
        "🌀" -> Ic.SWIRL
        "📱" -> Ic.DEVICE
        "🙈" -> Ic.EYE_OFF
        "👁" -> Ic.EYE
        "🛠" -> Ic.WRENCH
        "📶" -> Ic.SIGNAL
        "🎯" -> Ic.TARGET
        "🫧" -> Ic.BUBBLES
        "📌" -> Ic.PIN
        "📺" -> Ic.TV
        "🎬" -> Ic.CLAPPER
        "➕" -> Ic.PLUS
        "🔎" -> Ic.SEARCH
        "🧩" -> Ic.PUZZLE
        "🔌" -> Ic.PLUG
        "🧪" -> Ic.FLASK
        "🔄", "♻" -> Ic.REFRESH
        "🐙" -> Ic.CODE
        "↕" -> Ic.CHEV_DOWN
        "↗" -> Ic.ARROW_R
        "◀" -> Ic.ARROW_L
        else -> null
    }
}

@Composable
fun Ico(ic: Ic, tint: Color = Color.White, size: Dp = 24.dp, weight: Float = 1.9f) {
    Canvas(Modifier.size(size)) {
        Pen(this, this.size.minDimension / 24f, tint, weight).draw(ic)
    }
}

/** Draws our icon for a glyph string; unknown strings (custom text from other apps) fall back to plain text. */
@Composable
fun Glyph(glyph: String?, tint: Color = Color.White, size: Dp = 24.dp, weight: Float = 1.9f) {
    val ic = icOf(glyph)
    if (ic != null) Ico(ic, tint, size, weight)
    else if (!glyph.isNullOrBlank()) Text(glyph, fontSize = (size.value * 0.78f).sp, color = tint, maxLines = 1)
    else Spacer(Modifier.size(size))
}

class PB(private val p: Path, private val u: Float) {
    fun m(x: Number, y: Number) = p.moveTo(x.toFloat() * u, y.toFloat() * u)
    fun l(x: Number, y: Number) = p.lineTo(x.toFloat() * u, y.toFloat() * u)
    fun q(cx: Number, cy: Number, x: Number, y: Number) =
        p.quadraticBezierTo(cx.toFloat() * u, cy.toFloat() * u, x.toFloat() * u, y.toFloat() * u)
    fun c(x1: Number, y1: Number, x2: Number, y2: Number, x: Number, y: Number) =
        p.cubicTo(x1.toFloat() * u, y1.toFloat() * u, x2.toFloat() * u, y2.toFloat() * u, x.toFloat() * u, y.toFloat() * u)
    fun close() = p.close()
}

class Pen(private val ds: DrawScope, private val u: Float, private val col: Color, private val sw: Float) {
    private fun f(n: Number) = n.toFloat() * u
    private fun pt(x: Number, y: Number) = Offset(f(x), f(y))
    private val line = Stroke(sw * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun ln(x1: Number, y1: Number, x2: Number, y2: Number, w: Number = sw) =
        ds.drawLine(col, pt(x1, y1), pt(x2, y2), w.toFloat() * u, StrokeCap.Round)

    fun ring(cx: Number, cy: Number, r: Number) = ds.drawCircle(col, f(r), pt(cx, cy), style = line)
    fun dot(cx: Number, cy: Number, r: Number) = ds.drawCircle(col, f(r), pt(cx, cy))
    fun box(l: Number, t: Number, r: Number, b: Number, rad: Number = 2) =
        ds.drawRoundRect(col, pt(l, t), Size(f(r) - f(l), f(b) - f(t)), CornerRadius(f(rad)), style = line)

    fun slab(l: Number, t: Number, r: Number, b: Number, rad: Number = 1) =
        ds.drawRoundRect(col, pt(l, t), Size(f(r) - f(l), f(b) - f(t)), CornerRadius(f(rad)))

    fun arc(cx: Number, cy: Number, r: Number, start: Number, sweep: Number) =
        ds.drawArc(
            col, start.toFloat(), sweep.toFloat(), false,
            Offset(f(cx) - f(r), f(cy) - f(r)), Size(f(r) * 2, f(r) * 2), style = line,
        )

    /** mode 0 = outline, 1 = solid, 2 = solid with a soft rounded edge */
    fun path(mode: Int = 0, b: PB.() -> Unit) {
        val p = Path()
        PB(p, u).b()
        when (mode) {
            0 -> ds.drawPath(p, col, style = line)
            1 -> ds.drawPath(p, col, style = Fill)
            else -> {
                ds.drawPath(p, col, style = Fill)
                ds.drawPath(p, col, style = Stroke(sw * u * 0.55f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }

    fun poly(vararg v: Number, close: Boolean = false, mode: Int = 0) = path(mode) {
        m(v[0], v[1])
        var i = 2
        while (i + 1 < v.size) { l(v[i], v[i + 1]); i += 2 }
        if (close) close()
    }

    fun star(cx: Number, cy: Number, r: Number) = path(1) {
        val x = cx.toFloat(); val y = cy.toFloat(); val k = r.toFloat()
        m(x, y - k); q(x + k * 0.12f, y - k * 0.12f, x + k, y); q(x + k * 0.12f, y + k * 0.12f, x, y + k)
        q(x - k * 0.12f, y + k * 0.12f, x - k, y); q(x - k * 0.12f, y - k * 0.12f, x, y - k); close()
    }

    fun draw(ic: Ic) {
        when (ic) {
            Ic.PHONE -> path {
                m(6.6, 3.5); c(7.2, 3.3, 7.9, 3.6, 8.2, 4.2); l(9.6, 7.1); c(9.8, 7.6, 9.7, 8.1, 9.3, 8.5); l(8, 9.7)
                c(9.1, 12, 11.3, 14.1, 13.7, 15.3); l(15, 14); c(15.4, 13.6, 15.9, 13.5, 16.4, 13.7); l(19.3, 15.1)
                c(19.9, 15.4, 20.2, 16, 20, 16.7); c(19.6, 18.5, 18.2, 19.6, 16.5, 19.5)
                c(9.7, 19, 4.9, 14.2, 4.5, 7.5); c(4.4, 5.8, 5.5, 4.1, 6.6, 3.5); close()
            }
            Ic.STOPWATCH -> {
                ring(12, 13.5, 7.2); ln(12, 13.5, 12, 9.6); ln(9.5, 3, 14.5, 3); ln(12, 3, 12, 6.2); ln(18.2, 6.8, 19.4, 5.6)
            }
            Ic.ALARM -> {
                ring(12, 13, 7); ln(12, 13, 12, 9.4); ln(12, 13, 14.6, 14.6); ln(4.3, 7.2, 7, 4.5); ln(19.7, 7.2, 17, 4.5)
            }
            Ic.COMPASS -> path(2) { m(12, 3.2); l(19, 20); l(12, 16); l(5, 20); close() }
            Ic.SPARK -> { star(12, 12, 9); star(19, 5, 3); star(5.5, 19, 2.6) }
            Ic.NOTE -> {
                dot(8, 17.5, 3); dot(17, 15.5, 3); ln(10.9, 17.5, 10.9, 6.2, 2.2); ln(19.9, 15.5, 19.9, 4.2, 2.2)
                path(1) { m(10.9, 5.2); l(19.9, 3.2); l(19.9, 6.4); l(10.9, 8.4); close() }
            }
            Ic.DOWNLOAD -> { ln(12, 4, 12, 15); poly(7.2, 10.5, 12, 15.2, 16.8, 10.5); ln(5, 19.5, 19, 19.5) }
            Ic.UPLOAD -> { ln(12, 15.5, 12, 4.5); poly(7.2, 9, 12, 4.3, 16.8, 9); ln(5, 19.5, 19, 19.5) }
            Ic.TORCH -> {
                path(0) { m(8, 3); l(16, 3); l(14.8, 8.5); l(9.2, 8.5); close() }
                box(9.2, 8.5, 14.8, 21, 1.8); dot(12, 13, 1.1)
            }
            Ic.BOLT -> path(2) { m(13.2, 2.8); l(5.8, 13.4); l(11.2, 13.4); l(10.2, 21.2); l(18.2, 10.2); l(12.6, 10.2); close() }
            Ic.BELL -> {
                path {
                    m(5.5, 17.5); c(6.5, 16.5, 7, 15, 7, 12.5); l(7, 10.5); c(7, 7.7, 9.2, 5.5, 12, 5.5)
                    c(14.8, 5.5, 17, 7.7, 17, 10.5); l(17, 12.5); c(17, 15, 17.5, 16.5, 18.5, 17.5); close()
                }
                path { m(10.2, 20.2); q(12, 22, 13.8, 20.2) }
                ln(12, 3.2, 12, 5.5)
            }
            Ic.BELL_OFF -> { draw(Ic.BELL); ln(4.5, 4.5, 19.5, 19.5, sw + 0.4f) }
            Ic.GEAR -> {
                ring(12, 12, 6.2); ring(12, 12, 2.6)
                for (i in 0 until 8) {
                    val a = i * PI / 4
                    ln(12 + 6.9 * cos(a), 12 + 6.9 * sin(a), 12 + 9.2 * cos(a), 12 + 9.2 * sin(a), sw * 1.5f)
                }
            }
            Ic.BLOCK -> { ring(12, 12, 8.6); ln(6, 6, 18, 18) }
            Ic.CHEV_DOWN -> poly(6, 9, 12, 15, 18, 9)
            Ic.CLOSE -> { ln(6, 6, 18, 18); ln(18, 6, 6, 18) }
            Ic.ARROW_R -> { ln(5, 12, 19, 12); poly(13, 6, 19, 12, 13, 18) }
            Ic.ARROW_L -> { ln(19, 12, 5, 12); poly(11, 6, 5, 12, 11, 18) }
            Ic.PLAY -> path(2) { m(8, 5); l(19, 12); l(8, 19); close() }
            Ic.PAUSE -> { slab(6.5, 5, 10.2, 19, 1.4); slab(13.8, 5, 17.5, 19, 1.4) }
            Ic.NEXT -> { path(2) { m(5.5, 5.5); l(15.5, 12); l(5.5, 18.5); close() }; ln(18.5, 5.5, 18.5, 18.5, 2.3) }
            Ic.PREV -> { path(2) { m(18.5, 5.5); l(8.5, 12); l(18.5, 18.5); close() }; ln(5.5, 5.5, 5.5, 18.5, 2.3) }
            Ic.PLAY_PAUSE -> {
                path(2) { m(3.5, 6); l(12, 12); l(3.5, 18); close() }
                slab(14.5, 6, 17, 18, 1); slab(19, 6, 21.5, 18, 1)
            }
            Ic.CAMERA -> {
                box(3.5, 7.2, 20.5, 19.5, 3); ring(12, 13.3, 3.6)
                path { m(8.3, 7.2); l(9.6, 4.6); l(14.4, 4.6); l(15.7, 7.2) }
            }
            Ic.SCREENSHOT -> {
                poly(4, 9, 4, 4, 9, 4); poly(15, 4, 20, 4, 20, 9); poly(20, 15, 20, 20, 15, 20); poly(9, 20, 4, 20, 4, 15)
                dot(12, 12, 2.2)
            }
            Ic.LOCK -> {
                box(5.5, 10.5, 18.5, 20.5, 2.8)
                path { m(8.5, 10.5); l(8.5, 8); c(8.5, 4.7, 15.5, 4.7, 15.5, 8); l(15.5, 10.5) }
                dot(12, 15.5, 1.5)
            }
            Ic.UNLOCK -> {
                box(5.5, 10.5, 18.5, 20.5, 2.8)
                path { m(8.5, 10.5); l(8.5, 7.6); c(8.5, 4.3, 15.5, 4.3, 15.5, 7) }
                dot(12, 15.5, 1.5)
            }
            Ic.HOME -> {
                poly(3.8, 11.3, 12, 4, 20.2, 11.3)
                path { m(6.2, 10); l(6.2, 19.2); q(6.2, 20.2, 7.2, 20.2); l(16.8, 20.2); q(17.8, 20.2, 17.8, 19.2); l(17.8, 10) }
                poly(10, 20.2, 10, 14.8, 14, 14.8, 14, 20.2)
            }
            Ic.LAYERS -> {
                path {
                    m(8, 7.5); l(8, 6.8); q(8, 4, 10.8, 4); l(17.2, 4); q(20, 4, 20, 6.8); l(20, 13.2); q(20, 16, 17.2, 16); l(16.5, 16)
                }
                box(4, 8, 16, 20, 2.8)
            }
            Ic.SLIDERS -> {
                ln(6, 4, 6, 8.2); ln(6, 12.6, 6, 20); ring(6, 10.4, 2.2)
                ln(12, 4, 12, 13.2); ln(12, 17.6, 12, 20); ring(12, 15.4, 2.2)
                ln(18, 4, 18, 6.2); ln(18, 10.6, 18, 20); ring(18, 8.4, 2.2)
            }
            Ic.POWER -> { arc(12, 13, 7.6, -55, 290); ln(12, 3.5, 12, 11.5) }
            Ic.VOL_HI -> { spk(); arc(12, 12, 5.2, -42, 84); arc(12, 12, 8.8, -44, 88) }
            Ic.VOL_LO -> { spk(); arc(12, 12, 5.4, -42, 84) }
            Ic.VOL_OFF -> { spk(); ln(16.2, 9.5, 21, 14.5); ln(21, 9.5, 16.2, 14.5) }
            Ic.VIBRATE -> {
                box(8, 4.5, 16, 19.5, 2.2); ln(4.6, 9, 4.6, 15); ln(19.4, 9, 19.4, 15); ln(2, 10.8, 2, 13.2); ln(22, 10.8, 22, 13.2)
            }
            Ic.HOURGLASS -> {
                ln(6.5, 3.5, 17.5, 3.5); ln(6.5, 20.5, 17.5, 20.5)
                path { m(8, 3.5); l(8, 7); c(8, 10, 12, 11, 12, 12); c(12, 13, 8, 14, 8, 17); l(8, 20.5) }
                path { m(16, 3.5); l(16, 7); c(16, 10, 12, 11, 12, 12); c(12, 13, 16, 14, 16, 17); l(16, 20.5) }
            }
            Ic.ROCKET -> {
                path { m(12, 2.8); c(16.2, 5, 17.2, 9.5, 16, 14.5); l(8, 14.5); c(6.8, 9.5, 7.8, 5, 12, 2.8); close() }
                ring(12, 9, 1.8); poly(8.2, 11.5, 5, 15.5, 8.4, 15.2); poly(15.8, 11.5, 19, 15.5, 15.6, 15.2)
                poly(10.3, 17.2, 12, 21.4, 13.7, 17.2)
            }
            Ic.LINK -> ds.rotate(-45f, Offset(12 * u, 12 * u)) {
                box(2.5, 8.7, 13, 15.3, 3.3); box(11, 8.7, 21.5, 15.3, 3.3)
            }
            Ic.CHAT -> { box(3.8, 4.5, 20.2, 16.5, 4.5); poly(8.5, 16.3, 7, 20.5, 12.3, 16.3) }
            Ic.BATT -> { box(3, 7.5, 18, 16.5, 2.4); ln(20.6, 10.6, 20.6, 13.4); slab(5.2, 9.7, 13.2, 14.3, 0.9) }
            Ic.BATT_LOW -> { box(3, 7.5, 18, 16.5, 2.4); ln(20.6, 10.6, 20.6, 13.4); slab(5.2, 9.7, 8.2, 14.3, 0.9) }
            Ic.PLANE -> path(1) {
                m(12, 2.8); c(12.9, 2.8, 13.5, 3.5, 13.5, 4.5); l(13.5, 9.4); l(21.2, 14); l(21.2, 16.2); l(13.5, 13.8); l(13.5, 18)
                l(15.6, 19.6); l(15.6, 21.2); l(12, 20.2); l(8.4, 21.2); l(8.4, 19.6); l(10.5, 18); l(10.5, 13.8); l(2.8, 16.2)
                l(2.8, 14); l(10.5, 9.4); l(10.5, 4.5); c(10.5, 3.5, 11.1, 2.8, 12, 2.8); close()
            }
            Ic.MOON -> {
                val a = Path().apply { addOval(Rect(Offset(f(3.2), f(3.2)), Size(f(17.6), f(17.6)))) }
                val b = Path().apply { addOval(Rect(Offset(f(9.4), f(0.6)), Size(f(14.4), f(14.4)))) }
                ds.drawPath(Path.combine(PathOperation.Difference, a, b), col)
            }
            Ic.HEADPHONES -> { arc(12, 13, 7.6, 180, 180); slab(3.8, 12.8, 8.2, 20, 2.2); slab(15.8, 12.8, 20.2, 20, 2.2) }
            Ic.BLUETOOTH -> poly(6.8, 7.6, 17, 16.4, 12, 21, 12, 3, 17, 7.6, 6.8, 16.4)
            Ic.MIC -> {
                box(9, 3.2, 15, 14.2, 3); path { m(5.8, 11); c(5.8, 14.8, 8.5, 17.6, 12, 17.6); c(15.5, 17.6, 18.2, 14.8, 18.2, 11) }
                ln(12, 17.6, 12, 21)
            }
            Ic.RECORD -> { ring(12, 12, 8.6); dot(12, 12, 4.6) }
            Ic.CHECK -> poly(5, 12.6, 10, 17.6, 19, 7.2)
            Ic.CHECK_RING -> { ring(12, 12, 9); poly(7.8, 12.4, 10.8, 15.4, 16.4, 9.2) }
            Ic.PALETTE -> {
                path {
                    m(12, 3.5); c(7, 3.5, 3.5, 7.2, 3.5, 11.8); c(3.5, 16.5, 7.2, 20.5, 12, 20.5)
                    c(13.6, 20.5, 14.3, 19.4, 13.7, 18.2); c(13, 16.8, 14, 15.5, 15.4, 15.5); l(17.6, 15.5)
                    c(19.7, 15.5, 20.5, 14.2, 20.5, 12.4); c(20.5, 7.4, 17, 3.5, 12, 3.5); close()
                }
                dot(8, 10.8, 1.2); dot(11.4, 7.6, 1.2); dot(15.6, 8.4, 1.2)
            }
            Ic.ACCESS -> {
                ring(12, 12, 9); dot(12, 7.6, 1.3); ln(7.4, 10.6, 16.6, 10.6); ln(12, 10.6, 12, 14.2)
                ln(12, 14.2, 9.6, 18.4); ln(12, 14.2, 14.4, 18.4)
            }
            Ic.EYE -> eye()
            Ic.EYE_OFF -> { eye(); ln(4.5, 4.5, 19.5, 19.5, sw + 0.4f) }
            Ic.SEARCH -> { ring(10.6, 10.6, 6.4); ln(15.4, 15.4, 20.2, 20.2) }
            Ic.PUZZLE -> {
                path {
                    m(4.5, 8); l(9.2, 8); c(8.2, 4.4, 14.2, 4.4, 13.2, 8); l(19.5, 8); l(19.5, 12.2)
                    c(23, 11.2, 23, 17, 19.5, 16); l(19.5, 20); l(4.5, 20); close()
                }
            }
            Ic.PLUG -> {
                ln(9, 3, 9, 7.5); ln(15, 3, 15, 7.5); box(6.2, 7.5, 17.8, 14, 2.4); path { m(12, 14); l(12, 21) }
            }
            Ic.FLASK -> {
                ln(9.4, 3.5, 14.6, 3.5)
                path { m(10.4, 3.5); l(10.4, 9.6); l(4.9, 18.8); q(4.2, 20.5, 6.1, 20.5); l(17.9, 20.5); q(19.8, 20.5, 19.1, 18.8); l(13.6, 9.6); l(13.6, 3.5) }
                ln(7.6, 15, 16.4, 15)
            }
            Ic.REFRESH -> {
                arc(12, 12, 7.5, -60, 300)
                val a = 240.0 * PI / 180
                val ex = 12 + 7.5 * cos(a); val ey = 12 + 7.5 * sin(a)
                val tx = -sin(a); val ty = cos(a); val nx = cos(a); val ny = sin(a)
                path(1) {
                    m(ex + tx * 3.6, ey + ty * 3.6); l(ex + nx * 3.2, ey + ny * 3.2); l(ex - nx * 3.2, ey - ny * 3.2); close()
                }
            }
            Ic.DEVICE -> { box(7, 3, 17, 21, 2.8); ln(10.6, 18, 13.4, 18) }
            Ic.WRENCH -> {
                ln(4.8, 19.2, 12.2, 11.8, sw * 1.5f)
                path { m(14.2, 5.2); c(16.5, 3.8, 19.5, 5, 20.2, 7.6); c(20.6, 9.2, 20, 10.5, 19, 11.4); c(17.8, 12.4, 16, 12.5, 14.8, 11.4); c(13.5, 10.2, 13.3, 6.4, 14.2, 5.2) }
            }
            Ic.SIGNAL -> { slab(4, 14, 7, 20, 1.2); slab(9.7, 10.5, 12.7, 20, 1.2); slab(15.4, 7, 18.4, 20, 1.2); ln(21, 4, 21, 4.01, 2.4) }
            Ic.TARGET -> { ring(12, 12, 9); ring(12, 12, 5); dot(12, 12, 1.7) }
            Ic.BUBBLES -> { ring(9, 14.5, 5.6); ring(17, 7.5, 3.2); ring(18, 17, 2.2) }
            Ic.PIN -> { path(2) { m(8.8, 3.8); l(15.2, 3.8); l(14.4, 9); l(17.6, 13.2); l(6.4, 13.2); l(9.6, 9); close() }; ln(12, 13.2, 12, 20.6) }
            Ic.TV -> { box(3, 5, 21, 16.5, 2.8); ln(8, 20, 16, 20); ln(12, 16.5, 12, 20) }
            Ic.CLAPPER -> {
                box(3.5, 10, 20.5, 20.5, 2.2)
                path { m(3.5, 10); l(4.4, 5.6); l(20.2, 4); l(20.5, 10) }
                ln(8.5, 5.2, 10.2, 10); ln(13.8, 4.6, 15.5, 10)
            }
            Ic.PLUS -> { ln(12, 5, 12, 19); ln(5, 12, 19, 12) }
            Ic.WAND -> { ln(4.5, 19.5, 14.5, 9.5, sw * 1.4f); star(17.8, 6.2, 3.6); star(7.2, 6, 2.2); star(19, 16.5, 1.8) }
            Ic.TOUCH -> {
                box(9.8, 3.2, 14.2, 13, 2.2)
                path { m(9.8, 9.4); l(7.6, 9.4); c(6.3, 9.4, 5.6, 10.7, 6.2, 11.8); l(8.4, 16.2); c(9.3, 18.6, 10.6, 20.8, 13.4, 20.8); l(15, 20.8); c(17.8, 20.8, 18.8, 18.8, 18.8, 16.6); l(18.8, 12.6); c(18.8, 11, 17.8, 10.4, 16.6, 10.4); l(14.2, 10.4) }
            }
            Ic.TOUCH_DOWN -> ds.rotate(180f, Offset(12 * u, 12 * u)) { draw(Ic.TOUCH) }
            Ic.RULER -> {
                box(3, 8, 21, 16, 2.2); ln(7.5, 8, 7.5, 11.6); ln(12, 8, 12, 13); ln(16.5, 8, 16.5, 11.6)
            }
            Ic.SWIRL -> {
                path {
                    for (i in 0..90) {
                        val t = i / 90.0
                        val a = t * 4.2 * PI
                        val r = 1 + t * 8.6
                        val x = 12 + r * cos(a); val y = 12 + r * sin(a)
                        if (i == 0) m(x, y) else l(x, y)
                    }
                }
            }
            Ic.CODE -> { poly(8.5, 7, 3.5, 12, 8.5, 17); poly(15.5, 7, 20.5, 12, 15.5, 17); ln(13.6, 5, 10.4, 19) }
            Ic.MEGAPHONE -> {
                path(0) { m(4, 9.6); l(4, 14.4); l(8, 14.4); l(15.5, 19); l(15.5, 5); l(8, 9.6); close() }
                ln(18.6, 9, 20.6, 8); ln(18.6, 12, 21, 12); ln(18.6, 15, 20.6, 16); ln(8, 14.4, 9, 19.4)
            }
            Ic.ISLAND -> { box(2.8, 8.6, 21.2, 15.4, 3.4); dot(12, 12, 1.7) }
            Ic.WINDOW -> { box(4, 4.5, 20, 19.5, 3); ln(4, 9.5, 20, 9.5) }
        }
    }

    private fun spk() = path(2) { m(4, 9.6); l(7.8, 9.6); l(12.4, 5.6); l(12.4, 18.4); l(7.8, 14.4); l(4, 14.4); close() }

    private fun eye() {
        path {
            m(2.5, 12); c(5, 7.5, 8.5, 5.5, 12, 5.5); c(15.5, 5.5, 19, 7.5, 21.5, 12)
            c(19, 16.5, 15.5, 18.5, 12, 18.5); c(8.5, 18.5, 5, 16.5, 2.5, 12); close()
        }
        ring(12, 12, 3)
    }
}
