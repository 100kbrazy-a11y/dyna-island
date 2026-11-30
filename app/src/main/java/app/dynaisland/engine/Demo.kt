package app.dynaisland.engine

import android.os.SystemClock
import app.dynaisland.data.ActivityAction
import app.dynaisland.data.IslandActivity
import app.dynaisland.data.Kind
import app.dynaisland.data.MediaData
import app.dynaisland.data.Tone

/** Fake activities for the in-app preview and the "try it" buttons. */
object Demo {
    val names = listOf("Music", "Call", "Timer", "Message", "Download", "Charging", "Navigation")

    fun make(name: String, remove: (String) -> Unit): IslandActivity {
        val now = System.currentTimeMillis()
        return when (name) {
            "Music" -> IslandActivity(
                id = "demo:media", kind = Kind.MEDIA, appName = "Strata Music", title = "Midnight City", text = "M83",
                accent = 0xFFFF375F.toInt(),
                media = MediaData(null, "demo", "Midnight City", "M83", null, true, 61_000, 243_000, 1f, SystemClock.elapsedRealtime()),
            )
            "Call" -> IslandActivity(
                id = "demo:call", kind = Kind.CALL, title = "Alex Morgan", text = "Incoming call", alert = true,
                actions = listOf(
                    ActivityAction("Decline", Tone.BAD) { remove("demo:call") },
                    ActivityAction("Answer", Tone.GOOD) { remove("demo:call") },
                ),
            )
            "Timer" -> IslandActivity(
                id = "demo:timer", kind = Kind.TIMER, title = "Pasta", glyph = "⏱️", countDown = true,
                timerEnd = now + 90_000, timerStart = now, timerTotalMs = 90_000,
                actions = listOf(ActivityAction("Stop", Tone.BAD) { remove("demo:timer") }),
            )
            "Message" -> IslandActivity(
                id = "demo:msg", kind = Kind.NOTIF, appName = "Messages", title = "Sam", glyph = "💬",
                text = "Are we still on for tonight? I booked the table for 8.", transient = true,
                actions = listOf(ActivityAction("Mark read") { remove("demo:msg") }),
                reply = { remove("demo:msg") },
            )
            "Download" -> IslandActivity(
                id = "demo:dl", kind = Kind.PROGRESS, appName = "Downloads", title = "strata-update.apk", text = "62% · 12 MB/s",
                progress = 0.62f, glyph = "⬇️",
                actions = listOf(ActivityAction("Cancel", Tone.BAD) { remove("demo:dl") }),
            )
            "Charging" -> IslandActivity(
                id = "demo:chg", kind = Kind.CHARGING, title = "Charging", text = "64% · Fast charge",
                progress = 0.64f, accent = 0xFF34C759.toInt(), transient = true,
            )
            else -> IslandActivity(
                id = "demo:nav", kind = Kind.NAV, appName = "Maps", title = "Turn left onto Elm St", text = "400 m · 6 min", glyph = "🧭",
            )
        }
    }

    fun fireReal(name: String) {
        Island.post(make(name) { Island.remove(it) })
    }

    fun firePreview(st: IslandState, name: String) {
        val a = make(name) { Island.removeFrom(st, it) }
        Island.upsert(st, a, a.transient || a.alert || true, false)
    }
}
