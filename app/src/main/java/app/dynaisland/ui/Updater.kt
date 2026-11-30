package app.dynaisland.ui

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Checks GitHub Releases for a newer Dyna Island. */
object Updater {
    const val REPO = "100kbrazy-a11y/dyna-island"

    data class Release(val tag: String, val name: String, val notes: String, val pageUrl: String, val apkUrl: String?)

    fun latest(onDone: (Release?, String?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        Thread {
            try {
                val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
                c.connectTimeout = 10_000
                c.readTimeout = 10_000
                c.setRequestProperty("Accept", "application/vnd.github+json")
                if (c.responseCode != 200) {
                    main.post { onDone(null, "No release found yet (HTTP ${c.responseCode})") }
                    return@Thread
                }
                val o = JSONObject(c.inputStream.bufferedReader().readText())
                var apk: String? = null
                val assets = o.optJSONArray("assets")
                if (assets != null) for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) apk = a.optString("browser_download_url")
                }
                val r = Release(o.optString("tag_name"), o.optString("name"), o.optString("body"), o.optString("html_url"), apk)
                main.post { onDone(r, null) }
            } catch (t: Throwable) {
                main.post { onDone(null, "Couldn't reach GitHub") }
            }
        }.start()
    }

    fun isNewer(tag: String, current: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").split('.', '-', ' ').mapNotNull { it.toIntOrNull() }
        val a = parts(tag)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
