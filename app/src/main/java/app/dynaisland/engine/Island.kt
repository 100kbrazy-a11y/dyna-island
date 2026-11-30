package app.dynaisland.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.dynaisland.DynaApp
import app.dynaisland.data.IslandActivity

/** The visible state of one island (the real overlay, or the preview inside the app). */
class IslandState {
    var activities by mutableStateOf<List<IslandActivity>>(emptyList())
    var expanded by mutableStateOf(false)
    var selectedId by mutableStateOf<String?>(null)
    var spotlightId by mutableStateOf<String?>(null)
    var spotlightUntil by mutableLongStateOf(0L)
    var lastInteraction by mutableLongStateOf(0L)
    var typing by mutableStateOf(false)

    private fun score(a: IslandActivity) = a.kind.priority + a.boost

    /** Stable order: highest priority first, then newest first. */
    fun sorted(): List<IslandActivity> =
        activities.sortedWith(compareByDescending<IslandActivity> { score(it) }.thenByDescending { it.createdAt })

    /** Display order for the compact pill: spotlighted / user-picked activity first. */
    fun ordered(): List<IslandActivity> {
        val s = sorted()
        val pin = spotlightId ?: selectedId
        val p = if (pin == null) null else s.firstOrNull { it.id == pin }
        return if (p == null) s else listOf(p) + s.filter { it.id != p.id }
    }
}

object Island {
    val state = IslandState()
    private val main = Handler(Looper.getMainLooper())
    private var ctx: Context? = null
    private var ticking = false

    fun init(c: Context) { ctx = c.applicationContext }

    fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    fun post(a0: IslandActivity, spotlight: Boolean = a0.transient || a0.alert) = onMain { upsert(state, a0, spotlight, true) }

    /** Shared by the real island and previews. */
    fun upsert(st: IslandState, a0: IslandActivity, spotlight: Boolean, real: Boolean) {
        val s = DynaApp.prefs
        val now = System.currentTimeMillis()
        var a = a0
        if (a.transient && a.expiresAt == 0L) a = a.copy(expiresAt = now + s.peekSec * 1000L)
        val list = st.activities.toMutableList()
        val i = list.indexOfFirst { it.id == a.id }
        if (i >= 0) {
            list[i] = a.copy(createdAt = list[i].createdAt)
        } else {
            list.add(a)
            if (real) haptic()
        }
        while (list.size > s.maxActivities.coerceAtLeast(1)) {
            val victim = list.filter { it.id != a.id }.minWithOrNull(
                compareBy<IslandActivity> { it.kind.priority + it.boost }.thenBy { it.createdAt }
            ) ?: break
            list.remove(victim)
        }
        st.activities = list
        if (spotlight) {
            st.spotlightId = a.id
            st.spotlightUntil = if (a.alert) 0L else now + s.peekSec * 1000L
            st.selectedId = null
            if (a.alert) {
                st.selectedId = a.id
                st.expanded = true
            }
            st.lastInteraction = now
        }
        if (real) scheduleTick()
    }

    fun remove(id: String) = onMain { removeFrom(state, id) }

    fun removeFrom(st: IslandState, id: String) {
        val existed = st.activities.any { it.id == id }
        st.activities = st.activities.filter { it.id != id }
        if (st.spotlightId == id) { st.spotlightId = null; st.spotlightUntil = 0L }
        if (st.selectedId == id) st.selectedId = null
        if (existed && st.activities.isEmpty()) st.expanded = false
    }

    fun removePrefix(prefix: String) = onMain {
        state.activities.filter { it.id.startsWith(prefix) }.forEach { removeFrom(state, it.id) }
    }

    fun get(id: String): IslandActivity? = state.activities.firstOrNull { it.id == id }

    fun setExpanded(v: Boolean) = onMain { setExpanded(state, v) }

    fun setExpanded(st: IslandState, v: Boolean) {
        st.expanded = v
        st.lastInteraction = System.currentTimeMillis()
        if (!st.expanded) st.typing = false
        scheduleTick()
    }

    fun touch(st: IslandState = state) {
        val now = System.currentTimeMillis()
        // throttled: this is called for every touch event and each write wakes up the UI
        if (now - st.lastInteraction > 250) st.lastInteraction = now
    }

    fun cycle(st: IslandState, dir: Int) {
        val list = st.sorted()
        if (list.size < 2) return
        val cur = st.ordered().firstOrNull()?.id
        val idx = list.indexOfFirst { it.id == cur }.coerceAtLeast(0)
        val next = list[(idx + dir + list.size) % list.size]
        st.selectedId = next.id
        st.spotlightId = null
        st.spotlightUntil = 0L
        touch(st)
    }

    private fun haptic() {
        val c = ctx ?: return
        if (!DynaApp.prefs.haptics) return
        try {
            @Suppress("DEPRECATION")
            val v = c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createOneShot(14, 90))
        } catch (_: Throwable) {
        }
    }

    // ---- expiry / auto-collapse ticker (runs only while something needs it)
    private val tickRunnable = object : Runnable {
        override fun run() {
            ticking = false
            tickState(state)
            if (needsTick()) schedule()
        }
    }

    private fun schedule() {
        if (ticking) return
        ticking = true
        main.postDelayed(tickRunnable, 400)
    }

    fun scheduleTick() = onMain { schedule() }

    private fun needsTick(): Boolean =
        state.spotlightId != null || state.expanded || state.activities.any { it.expiresAt > 0L }

    /** Expires transient activities and auto-collapses. Used by the real island and by previews. */
    fun tickState(st: IslandState) {
        val now = System.currentTimeMillis()
        if (st.spotlightId != null && st.spotlightUntil in 1..now && !st.expanded) {
            st.spotlightId = null
            st.spotlightUntil = 0L
        }
        run {
            val gone = st.activities.filter {
                it.expiresAt in 1..now && !(st.expanded && it.id == st.selectedId && it.kind != app.dynaisland.data.Kind.SYSTEM)
            }
            if (gone.isNotEmpty()) {
                st.activities = st.activities.filter { a -> gone.none { it.id == a.id } }
                if (st.selectedId != null && st.activities.none { it.id == st.selectedId }) st.selectedId = null
                if (st.spotlightId != null && st.activities.none { it.id == st.spotlightId }) st.spotlightId = null
                if (st.activities.isEmpty()) st.expanded = false
            }
        }
        if (st.expanded) {
            val sec = DynaApp.prefs.autoCollapseSec
            val urgent = st.activities.any { it.alert }
            if (sec > 0 && !urgent && !st.typing && now - st.lastInteraction > sec * 1000L) {
                st.expanded = false
            }
        }
    }
}
