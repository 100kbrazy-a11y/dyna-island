package app.dynaisland.engine

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.core.graphics.drawable.toBitmap
import app.dynaisland.DynaApp
import app.dynaisland.data.IslandActivity
import app.dynaisland.data.Kind
import app.dynaisland.data.MediaData

/**
 * Follows every media session on the phone (Strata Music, Spotify, YouTube Music, podcasts...)
 * and mirrors the best one into the island. This is how Dyna Island works with any music app.
 */
object MediaWatcher {
    private val main = Handler(Looper.getMainLooper())
    private var msm: MediaSessionManager? = null
    private var appCtx: Context? = null
    private val callbacks = HashMap<MediaSession.Token, MediaController.Callback>()
    private val controllers = HashMap<MediaSession.Token, MediaController>()
    private val lastPlayed = HashMap<MediaSession.Token, Long>()
    private var current: MediaController? = null

    private val listener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        main.post { sync(list ?: emptyList()) }
    }

    fun start(ctx: Context, listenerComponent: ComponentName) {
        appCtx = ctx.applicationContext
        try {
            val m = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            msm = m
            m.addOnActiveSessionsChangedListener(listener, listenerComponent, main)
            sync(m.getActiveSessions(listenerComponent))
        } catch (_: Throwable) {
            // notification access not granted yet
        }
    }

    fun stop() {
        try { msm?.removeOnActiveSessionsChangedListener(listener) } catch (_: Throwable) {}
        for ((t, c) in callbacks) controllers[t]?.unregisterCallback(c)
        callbacks.clear(); controllers.clear(); current = null
        Island.remove("media")
    }

    private fun sync(list: List<MediaController>) {
        val live = list.map { it.sessionToken }.toSet()
        for (t in callbacks.keys.toList()) {
            if (t !in live) {
                controllers[t]?.unregisterCallback(callbacks[t]!!)
                callbacks.remove(t); controllers.remove(t); lastPlayed.remove(t)
            }
        }
        for (c in list) {
            val t = c.sessionToken
            if (t in callbacks) continue
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) { refresh() }
                override fun onMetadataChanged(metadata: MediaMetadata?) { refresh() }
                override fun onSessionDestroyed() { main.post { refresh() } }
            }
            c.registerCallback(cb, main)
            callbacks[t] = cb
            controllers[t] = c
        }
        refresh()
    }

    // ---- album art: some players only give a link to the picture, others only put it in their notification
    private val uriArt = HashMap<String, Bitmap>()
    private val loading = HashSet<String>()
    private var lastColorSrc: Bitmap? = null
    private var lastColor = 0

    private fun colorOf(b: Bitmap?): Int {
        if (b == null) return 0
        if (b !== lastColorSrc) { lastColorSrc = b; lastColor = AppInfo.dominantColor(b) }
        return lastColor
    }

    private fun artFor(ctx: Context, meta: MediaMetadata, pkg: String): Bitmap? {
        meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?.let { return it }
        meta.getBitmap(MediaMetadata.METADATA_KEY_ART)?.let { return it }
        meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)?.let { return it }
        val uri = meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
        if (!uri.isNullOrBlank()) {
            uriArt[uri]?.let { return it }
            if (uri.startsWith("content:") || uri.startsWith("file:") || uri.startsWith("android.resource:")) loadUri(ctx, uri)
        }
        // last resort: the large picture in the player's own media notification
        return try {
            app.dynaisland.service.IslandNotificationService.instance?.activeNotifications
                ?.firstOrNull { it.packageName == pkg && it.notification.extras.containsKey(android.app.Notification.EXTRA_MEDIA_SESSION) }
                ?.notification?.getLargeIcon()?.loadDrawable(ctx)
                ?.toBitmap(256, 256)
        } catch (_: Throwable) {
            null
        }
    }

    private fun loadUri(ctx: Context, uri: String) {
        if (!loading.add(uri)) return
        Thread {
            val bmp = try {
                ctx.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { input ->
                    val raw = android.graphics.BitmapFactory.decodeStream(input)
                    raw?.let { Bitmap.createScaledBitmap(it, 256, 256 * it.height / it.width.coerceAtLeast(1), true) }
                }
            } catch (_: Throwable) {
                null
            }
            main.post {
                loading.remove(uri)
                if (bmp != null) {
                    if (uriArt.size > 12) uriArt.clear()
                    uriArt[uri] = bmp
                    refresh()
                }
            }
        }.start()
    }

    private fun isPlaying(c: MediaController): Boolean {
        val s = c.playbackState?.state ?: return false
        return s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING
    }

    fun refresh() {
        val ctx = appCtx ?: return
        val prefs = DynaApp.prefs
        if (!prefs.mediaEnabled || !prefs.enabled) { Island.remove("media"); current = null; return }
        val now = System.currentTimeMillis()
        for ((t, c) in controllers) if (isPlaying(c)) lastPlayed[t] = now

        val best = controllers.values
            .filter { it.metadata != null && it.playbackState != null }
            .filter { prefs.rule(it.packageName).enabled }
            .maxWithOrNull(
                compareBy<MediaController> { if (isPlaying(it)) 1 else 0 }
                    .thenBy { lastPlayed[it.sessionToken] ?: 0L }
            )
        current = best
        if (best == null) { Island.remove("media"); return }

        val meta = best.metadata!!
        val st = best.playbackState!!
        val playing = isPlaying(best)
        val stopped = st.state == PlaybackState.STATE_STOPPED || st.state == PlaybackState.STATE_NONE
        val title = (meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: meta.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "").trim()
        if (stopped || title.isEmpty()) { Island.remove("media"); return }
        val artist = (meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: "").trim()
        val art: Bitmap? = artFor(ctx, meta, best.packageName)
        val data = MediaData(
            controller = best,
            packageName = best.packageName,
            title = title,
            artist = artist,
            art = art,
            playing = playing,
            position = st.position,
            duration = meta.getLong(MediaMetadata.METADATA_KEY_DURATION),
            speed = if (st.playbackSpeed == 0f) 1f else st.playbackSpeed,
            stamp = st.lastPositionUpdateTime.takeIf { it > 0 } ?: android.os.SystemClock.elapsedRealtime(),
        )
        val trusted = best.packageName in prefs.trustedApps()
        val act = IslandActivity(
            id = "media",
            kind = Kind.MEDIA,
            pkg = best.packageName,
            appName = AppInfo.label(ctx, best.packageName),
            title = title,
            text = artist,
            icon = AppInfo.icon(ctx, best.packageName),
            art = art,
            accent = prefs.rule(best.packageName).accent.takeIf { it != 0 } ?: colorOf(art),
            media = data,
            boost = if (trusted) 6 else 0,
            // paused music stays until the player closes its session (app swiped away / notification gone);
            // the slider at its maximum means exactly that
            expiresAt = if (playing || prefs.keepPausedSec >= 300) 0L else now + prefs.keepPausedSec * 1000L,
        )
        // Track changes just update the pill in place; no peek, no re-animation.
        Island.post(act, spotlight = false)
    }

    // ---- transport (used by the island UI and gestures)
    private fun tc() = current?.transportControls
    fun togglePlayPause() {
        val c = current ?: return
        if (isPlaying(c)) c.transportControls.pause() else c.transportControls.play()
    }
    fun next() { tc()?.skipToNext() }
    fun previous() { tc()?.skipToPrevious() }
}
