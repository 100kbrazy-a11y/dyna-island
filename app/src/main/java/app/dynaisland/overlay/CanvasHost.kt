package app.dynaisland.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams as LP
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.dynaisland.DynaApp
import app.dynaisland.engine.Env
import app.dynaisland.engine.Island
import app.dynaisland.ui.IslandHost
import app.dynaisland.ui.IslandUi
import kotlin.math.ceil

/**
 * The smooth way to draw the island, used whenever the accessibility service is on.
 *
 * Two windows:
 *  1. A full-width **canvas** that never changes size. It draws the island and lets every touch fall straight
 *     through. Because it is never resized, the island's morph animation runs purely on the GPU, with no
 *     window re-layout per frame (that is what made earlier versions stutter).
 *     Only accessibility windows may let touches pass through like this: Android 12+ blocks touches that go
 *     through a normal "display over other apps" window.
 *  2. A tiny invisible **touch** window that sits exactly over the pill and forwards finger input to the canvas.
 *     It is the only part that moves, and it draws nothing, so moving it costs nothing visible.
 */
class CanvasHost(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())

    private var canvas: ComposeView? = null
    private var canvasLp: LP? = null
    private var touch: View? = null
    private var touchLp: LP? = null
    private var owner: HostLifecycle? = null
    private var focusable = false
    private var downY = 0f
    private var maxDy = 0f
    private var openAtDown = false

    private var wanted: android.graphics.Rect? = null
    private var lastApply = 0L
    private val applyTask = Runnable { applyTouchRect() }

    private val host = object : IslandHost {
        override val canvas: Boolean get() = true
        override fun setFocusable(focusable: Boolean) = this@CanvasHost.setFocusable(focusable)
        override fun setTouchRect(r: Rect) = this@CanvasHost.setTouchRect(r)
    }

    private val type = LP.TYPE_ACCESSIBILITY_OVERLAY

    private fun canvasHeightPx(): Int {
        val dm = ctx.resources.displayMetrics
        val scale = DynaApp.prefs.scale / 100f
        val wantDp = Env.pillTopDp + 540f * scale
        return (wantDp * dm.density).toInt().coerceAtMost((dm.heightPixels * 0.8f).toInt())
    }

    private fun LP.cutoutAlways() {
        layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) {
            LP.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            LP.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    fun show() {
        if (canvas != null) return
        measureIsland(ctx, wm, null)
        val cLp = LP(
            LP.MATCH_PARENT, canvasHeightPx(), type,
            LP.FLAG_NOT_FOCUSABLE or LP.FLAG_NOT_TOUCHABLE or LP.FLAG_LAYOUT_IN_SCREEN or
                LP.FLAG_LAYOUT_NO_LIMITS or LP.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = 0; y = 0
            cutoutAlways()
            title = "DynaIsland"
        }
        val o = HostLifecycle()
        val c = ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setViewTreeViewModelStoreOwner(o)
            setContent { IslandUi(state = Island.state, host = host) }
        }
        o.start()
        try {
            wm.addView(c, cLp)
        } catch (_: Throwable) {
            o.stop()
            return
        }
        owner = o
        canvas = c
        canvasLp = cLp

        val tLp = LP(
            1, 1, type,
            LP.FLAG_NOT_FOCUSABLE or LP.FLAG_NOT_TOUCH_MODAL or LP.FLAG_WATCH_OUTSIDE_TOUCH or
                LP.FLAG_LAYOUT_IN_SCREEN or LP.FLAG_LAYOUT_NO_LIMITS or LP.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = 0; y = 0
            cutoutAlways()
            title = "DynaIsland touch"
        }
        val t = object : View(ctx) {
            override fun onTouchEvent(e: MotionEvent): Boolean {
                forward(e)
                return true
            }
        }
        try {
            wm.addView(t, tLp)
            touch = t
            touchLp = tLp
        } catch (_: Throwable) {
        }
        focusable = false
        refreshGeometry()
    }

    private fun forward(e: MotionEvent) {
        if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            // tapping anywhere else closes the expanded island, like on iPhone
            if (Island.state.expanded && !Island.state.typing) Island.setExpanded(false)
            return
        }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downY = e.rawY; maxDy = 0f; openAtDown = Island.state.expanded }
            MotionEvent.ACTION_MOVE -> maxDy = maxOf(maxDy, e.rawY - downY)
            MotionEvent.ACTION_CANCEL -> {
                // a quick flick from the top can be taken over by the system mid-gesture; it was still a swipe down
                val d = ctx.resources.displayMetrics.density
                if (!openAtDown && !Island.state.expanded && maxDy > 4 * d) Island.setExpanded(true)
            }
        }
        val c = canvas ?: return
        val copy = MotionEvent.obtain(e)
        // raw - local = where the touch window is on screen; the canvas sits at (0, 0)
        copy.offsetLocation(e.rawX - e.x, e.rawY - e.y)
        c.dispatchTouchEvent(copy)
        copy.recycle()
    }

    private fun setTouchRect(r: Rect) {
        val rr = if (r.isEmpty || r.width < 2f) {
            null
        } else {
            android.graphics.Rect(r.left.toInt(), r.top.toInt().coerceAtLeast(0), ceil(r.right).toInt(), ceil(r.bottom).toInt())
        }
        wanted = rr
        main.removeCallbacks(applyTask)
        // at most ~20 updates a second while the island animates; the final position is always applied
        if (SystemClock.uptimeMillis() - lastApply > 50) applyTouchRect() else main.postDelayed(applyTask, 50)
    }

    private fun applyTouchRect() {
        val t = touch ?: return
        val p = touchLp ?: return
        lastApply = SystemClock.uptimeMillis()
        val r = wanted
        val off = r == null || focusable
        val flags = if (off) p.flags or LP.FLAG_NOT_TOUCHABLE else p.flags and LP.FLAG_NOT_TOUCHABLE.inv()
        val nx = r?.left ?: 0
        val ny = r?.top ?: 0
        val nw = r?.width()?.coerceAtLeast(1) ?: 1
        val nh = r?.height()?.coerceAtLeast(1) ?: 1
        if (flags == p.flags && nx == p.x && ny == p.y && nw == p.width && nh == p.height) return
        p.flags = flags; p.x = nx; p.y = ny; p.width = nw; p.height = nh
        try { wm.updateViewLayout(t, p) } catch (_: Throwable) {}
    }

    /** While typing a reply the canvas takes input directly (it needs focus for the keyboard). */
    private fun setFocusable(f: Boolean) {
        val c = canvas ?: return
        val p = canvasLp ?: return
        if (f == focusable) return
        focusable = f
        p.flags = if (f) {
            (p.flags and LP.FLAG_NOT_FOCUSABLE.inv() and LP.FLAG_NOT_TOUCHABLE.inv()) or LP.FLAG_NOT_TOUCH_MODAL
        } else {
            (p.flags or LP.FLAG_NOT_FOCUSABLE or LP.FLAG_NOT_TOUCHABLE) and LP.FLAG_NOT_TOUCH_MODAL.inv()
        }
        p.softInputMode = if (f) LP.SOFT_INPUT_ADJUST_NOTHING else LP.SOFT_INPUT_ADJUST_UNSPECIFIED
        try { wm.updateViewLayout(c, p) } catch (_: Throwable) {}
        applyTouchRect()
    }

    fun refreshGeometry() {
        val c = canvas ?: return
        val p = canvasLp ?: return
        measureIsland(ctx, wm, c)
        val h = canvasHeightPx()
        if (p.height != h) {
            p.height = h
            try { wm.updateViewLayout(c, p) } catch (_: Throwable) {}
        }
    }

    fun hide() {
        main.removeCallbacks(applyTask)
        touch?.let { try { wm.removeViewImmediate(it) } catch (_: Throwable) {} }
        canvas?.let { try { wm.removeViewImmediate(it) } catch (_: Throwable) {} }
        owner?.stop()
        owner = null
        touch = null; touchLp = null
        canvas = null; canvasLp = null
    }
}
