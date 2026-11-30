package app.dynaisland.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.dynaisland.DynaApp
import app.dynaisland.engine.Env
import app.dynaisland.engine.Island
import app.dynaisland.ui.IslandHost
import app.dynaisland.ui.IslandUi
import kotlin.math.abs

/** Lifecycle needed so Compose can run inside a WindowManager window owned by a Service. */
class HostLifecycle : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val reg = LifecycleRegistry(this)
    private val ssc = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    init {
        ssc.performAttach()
        ssc.performRestore(null)
    }

    override val lifecycle: Lifecycle get() = reg
    override val savedStateRegistry: SavedStateRegistry get() = ssc.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun start() {
        reg.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        reg.handleLifecycleEvent(Lifecycle.Event.ON_START)
        reg.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun stop() {
        reg.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        reg.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        reg.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}

/** Puts the island in a window above every app. */
class OverlayHost(private val ctx: Context, private val windowType: Int) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: ComposeView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var lifecycleOwner: HostLifecycle? = null
    private var focusable = false

    val isShown: Boolean get() = view != null

    private val host = object : IslandHost {
        override fun setFocusable(focusable: Boolean) = this@OverlayHost.setFocusable(focusable)
        override fun reserve(widthPx: Int, heightPx: Int) = this@OverlayHost.reserve(widthPx, heightPx)
        override fun fit(widthPx: Int, heightPx: Int) = this@OverlayHost.fit(widthPx, heightPx)
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var fitTask: Runnable? = null

    private fun applySize(w: Int, h: Int) {
        val v = view ?: return
        val p = lp ?: return
        if (p.width == w && p.height == h) return
        p.width = w
        p.height = h
        try { wm.updateViewLayout(v, p) } catch (_: Throwable) {}
    }

    /** Grow immediately (never shrink), so the content can animate without the window getting in the way. */
    fun reserve(w: Int, h: Int) {
        val p = lp ?: return
        fitTask?.let { handler.removeCallbacks(it) }
        fitTask = null
        applySize(maxOf(p.width, w), maxOf(p.height, h))
    }

    /** Shrink to the real content size once things stop moving. */
    fun fit(w: Int, h: Int) {
        fitTask?.let { handler.removeCallbacks(it) }
        val t = Runnable { applySize(w.coerceAtLeast(1), h.coerceAtLeast(1)); fitTask = null }
        fitTask = t
        handler.postDelayed(t, 420)
    }

    fun show() {
        if (view != null) return
        val dens = ctx.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            (300 * dens).toInt(),
            (90 * dens).toInt(),
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            title = "DynaIsland"
        }
        val owner = HostLifecycle()
        val v = ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent { IslandUi(state = Island.state, host = host) }
            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_OUTSIDE) Island.setExpanded(false)
                false
            }
        }
        owner.start()
        try {
            wm.addView(v, params)
        } catch (t: Throwable) {
            owner.stop()
            return
        }
        lifecycleOwner = owner
        view = v
        lp = params
        focusable = false
        refreshGeometry()
        v.postDelayed({ refreshGeometry() }, 500)
    }

    fun hide() {
        val v = view ?: return
        try { wm.removeViewImmediate(v) } catch (_: Throwable) {}
        fitTask?.let { handler.removeCallbacks(it) }
        fitTask = null
        lifecycleOwner?.stop()
        lifecycleOwner = null
        view = null
        lp = null
    }

    fun setFocusable(f: Boolean) {
        val v = view ?: return
        val p = lp ?: return
        if (f == focusable) return
        focusable = f
        p.flags = if (f) {
            p.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            p.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        p.softInputMode = if (f) WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING else WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED
        try { wm.updateViewLayout(v, p) } catch (_: Throwable) {}
    }

    /** Re-read screen / cut-out info and place the window. Call after rotation or settings changes. */
    fun refreshGeometry() {
        val v = view ?: return
        val p = lp ?: return
        val x = measureIsland(ctx, wm, v)
        p.x = x
        p.y = 0 // the window starts at the very top edge, so swipes that begin above the pill still reach the island
        try { wm.updateViewLayout(v, p) } catch (_: Throwable) {}
    }
}

/**
 * Reads the screen and camera cut-out, fills in [Env] (pill top, cut-out size, horizontal offset) and returns the
 * horizontal offset of the pill from the screen centre, in px. Shared by both window hosts.
 */
fun measureIsland(ctx: Context, wm: WindowManager, v: View?): Int {
    val dm = ctx.resources.displayMetrics
    val density = dm.density
    Env.landscape = ctx.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    Env.screenWdp = dm.widthPixels / density
    Env.screenHdp = dm.heightPixels / density

    val screenW = dm.widthPixels
    val rects: List<Rect> = try {
        if (Build.VERSION.SDK_INT >= 30) {
            wm.currentWindowMetrics.windowInsets.displayCutout?.boundingRects ?: emptyList()
        } else {
            v?.rootWindowInsets?.displayCutout?.boundingRects ?: emptyList()
        }
    } catch (_: Throwable) {
        emptyList()
    }
    val cut = rects.filter { it.top <= 2 && it.width() > 0 && it.height() > 0 }
        .minByOrNull { abs(it.centerX() - screenW / 2) }
    if (cut != null) {
        Env.cutoutWdp = cut.width() / density
        Env.cutoutHdp = cut.height() / density
        Env.cutoutBottomDp = cut.bottom / density
    } else {
        Env.cutoutWdp = 0f
        Env.cutoutHdp = 0f
        Env.cutoutBottomDp = 0f
    }

    val s = DynaApp.prefs
    val scale = (s.scale / 100f).coerceAtLeast(0.1f)
    // the pill's real height on screen includes the size setting
    val idleHdp = (if (s.autoSize && Env.cutoutHdp > 0f) Env.cutoutHdp + 8f else s.idleH.toFloat()) * scale
    var x = (s.offsetX * density).toInt()
    var y: Int
    if (cut != null && s.autoAlign) {
        val dx = cut.centerX() - screenW / 2
        if (abs(dx) < screenW * 0.2f) x += dx
        y = (cut.centerY() - idleHdp * density / 2f).toInt().coerceAtLeast(0)
    } else {
        y = (8 * density).toInt()
    }
    y += (s.offsetY * density).toInt()
    Env.pillTopDp = y / density
    Env.pillOffsetXdp = x / density
    return x
}
