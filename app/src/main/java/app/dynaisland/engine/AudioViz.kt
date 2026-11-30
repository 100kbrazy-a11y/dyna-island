package app.dynaisland.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import app.dynaisland.DynaApp
import kotlin.math.hypot
import kotlin.math.log10

/**
 * Reads what the phone is actually playing (the system output mix) and turns it into four bar levels,
 * so the island's visualizer moves with the music. Needs the "microphone" permission because that is how
 * Android gates audio visualisation; nothing is recorded or stored.
 */
object AudioViz {
    /** Four bar heights, 0..1 (bass to treble). */
    var bands by mutableStateOf(floatArrayOf(0f, 0f, 0f, 0f))
        private set

    /** True while real audio data is flowing. */
    var live by mutableStateOf(false)
        private set

    private var viz: Visualizer? = null
    private var users = 0
    private val smooth = FloatArray(4)

    fun allowed(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun acquire(ctx: Context) = Island.onMain {
        users++
        if (viz == null) start(ctx.applicationContext)
    }

    fun release() = Island.onMain {
        users = (users - 1).coerceAtLeast(0)
        if (users == 0) stop()
    }

    /** Call after the permission is granted or the setting changes. */
    fun restart(ctx: Context) = Island.onMain {
        stop()
        if (users > 0) start(ctx.applicationContext)
    }

    private fun start(ctx: Context) {
        if (!DynaApp.prefs.realViz || !allowed(ctx)) { live = false; return }
        try {
            val v = Visualizer(0)
            v.enabled = false
            val range = Visualizer.getCaptureSizeRange()
            v.captureSize = 512.coerceIn(range[0], range[1])
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(vz: Visualizer?, w: ByteArray?, rate: Int) {}
                override fun onFftDataCapture(vz: Visualizer?, fft: ByteArray?, rate: Int) {
                    if (fft != null) onFft(fft, rate)
                }
            }, Visualizer.getMaxCaptureRate(), false, true)
            v.enabled = true
            viz = v
            live = true
        } catch (_: Throwable) {
            viz = null
            live = false
        }
    }

    private fun stop() {
        try { viz?.enabled = false } catch (_: Throwable) {}
        try { viz?.release() } catch (_: Throwable) {}
        viz = null
        live = false
        for (i in smooth.indices) smooth[i] = 0f
        bands = floatArrayOf(0f, 0f, 0f, 0f)
    }

    // band edges in Hz: bass, low-mid, high-mid, treble
    private val edges = floatArrayOf(40f, 150f, 600f, 2500f, 10000f)

    // Self-adjusting range per band: the loudest and quietest recent levels, so loud masters don't pin the
    // bars to the top and quiet songs still move. Plus a "kick" term that jumps on sudden hits.
    private val hiDb = FloatArray(4) { 30f }
    private val loDb = FloatArray(4) { 0f }
    private val avgDb = FloatArray(4)

    private fun onFft(fft: ByteArray, rateMilliHz: Int) {
        val n = fft.size / 2
        if (n < 4) return
        val sampleRate = rateMilliHz / 1000f
        val binHz = (sampleRate / 2f) / n
        val out = FloatArray(4)
        for (b in 0 until 4) {
            val lo = (edges[b] / binHz).toInt().coerceIn(1, n - 1)
            val hi = (edges[b + 1] / binHz).toInt().coerceIn(lo + 1, n)
            var energy = 0.0
            for (k in lo until hi) {
                val re = fft[2 * k].toDouble()
                val im = fft[2 * k + 1].toDouble()
                energy += re * re + im * im
            }
            val db = (10 * log10(energy / (hi - lo) + 1e-6)).toFloat()

            // the range follows the music: the ceiling falls slowly, the floor rises slowly
            hiDb[b] = if (db > hiDb[b]) db else hiDb[b] - 0.12f
            loDb[b] = if (db < loDb[b]) db else loDb[b] + 0.05f
            if (hiDb[b] - loDb[b] < 12f) loDb[b] = hiDb[b] - 12f
            val norm = ((db - loDb[b]) / (hiDb[b] - loDb[b])).coerceIn(0f, 1f)

            // sudden hits (kick, snare) pop above the running average
            avgDb[b] = avgDb[b] * 0.9f + db * 0.1f
            val kick = ((db - avgDb[b]) / 6f).coerceIn(0f, 1f)

            // a curve that keeps the middle low so peaks stand out
            val v = (norm * norm * 0.75f + kick * 0.55f).coerceIn(0f, 1f)
            // instant rise, quick fall so every beat reads as a bounce
            smooth[b] = if (v > smooth[b]) v else smooth[b] * 0.55f + v * 0.45f
            out[b] = smooth[b]
        }
        bands = out
    }
}
