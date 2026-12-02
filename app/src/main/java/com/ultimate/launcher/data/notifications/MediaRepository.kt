package com.ultimate.launcher.data.notifications

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaInfo(
    val packageName: String,
    val title: String,
    val artist: String,
    val album: String,
    val art: Bitmap?,
    val isPlaying: Boolean,
    val position: Long,
    val duration: Long,
    val updateTime: Long,
    val speed: Float,
)

/**
 * Observes active media sessions. Android only exposes other apps' sessions to an enabled
 * notification listener, so this stays empty until notification access is granted.
 */
class MediaRepository(private val context: Context, private val notifications: NotificationRepository) {
    private val msm = context.getSystemService(MediaSessionManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var controller: MediaController? = null
    private val _media = MutableStateFlow<MediaInfo?>(null)
    val media: StateFlow<MediaInfo?> = _media.asStateFlow()
    private var listening = false

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list.orEmpty()) }

    private val cb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() { controller = null; _media.value = null; refresh() }
    }

    fun refresh() {
        if (!notifications.isAccessGranted()) { _media.value = null; return }
        runCatching {
            if (!listening) {
                msm.addOnActiveSessionsChangedListener(sessionsListener, notifications.listenerComponent(), main)
                listening = true
            }
            pick(msm.getActiveSessions(notifications.listenerComponent()))
        }
    }

    private fun pick(list: List<MediaController>) {
        val best = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(cb)
            controller = best
            best?.registerCallback(cb, main)
        }
        publish()
    }

    private fun publish() {
        val c = controller ?: run { _media.value = null; return }
        val md = c.metadata
        val st = c.playbackState
        if (md == null && st == null) { _media.value = null; return }
        _media.value = MediaInfo(
            packageName = c.packageName,
            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            album = md?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: "",
            art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            isPlaying = st?.state == PlaybackState.STATE_PLAYING,
            position = st?.position ?: 0,
            duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0,
            updateTime = st?.lastPositionUpdateTime ?: 0,
            speed = st?.playbackSpeed ?: 1f,
        )
    }

    fun playPause() { val c = controller ?: return; if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play() }
    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }
    fun seekTo(ms: Long) { controller?.transportControls?.seekTo(ms) }
    fun openApp() { runCatching { controller?.sessionActivity?.send() } }
}
