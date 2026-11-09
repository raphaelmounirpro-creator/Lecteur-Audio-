package be.raph.pulse.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.SystemClock
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import be.raph.pulse.MainActivity
import be.raph.pulse.PulseApplication
import be.raph.pulse.core.model.ListeningCounter
import be.raph.pulse.data.database.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import org.json.JSONArray
import java.util.UUID

@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as PulseApplication
    private var event: ListeningEvent? = null
    private var counter: ListeningCounter? = null
    private var lastTick = 0L
    private var wasPlaying = false

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this, DefaultRenderersFactory(this)).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_LOCAL)
        }
        val activity = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, player).setSessionActivity(activity).build()
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) { app.audioEffects.bind(audioSessionId) }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                tick()
                wasPlaying = isPlaying
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                tick()
                persistEvent()
                event = mediaItem?.let { ListeningEvent(UUID.randomUUID().toString(), it.mediaId, System.currentTimeMillis(), 0, false) }
                counter = mediaItem?.let { ListeningCounter(it.mediaMetadata.extras?.getLong("duration") ?: 0) }
                lastTick = SystemClock.elapsedRealtime()
            }
        })
        app.audioEffects.bind(player.audioSessionId)
        scope.launch { app.settings.equalizer.collect { app.audioEffects.apply(it) } }
        scope.launch {
            try { if (app.settings.restoreQueue.first()) {
                val saved = app.database.musicDao().playback()
                if (saved != null && player.mediaItemCount == 0) {
                    val ids = JSONArray(saved.queueJson)
                    val tracks = (0 until ids.length()).mapNotNull { app.database.musicDao().track(ids.getString(it)) }.filter { it.available }
                    if (tracks.isNotEmpty() && player.mediaItemCount == 0) {
                        // Preserve the selected identity even if preceding files disappeared.
                        val selectedId = ids.optString(saved.index)
                        val index = tracks.indexOfFirst { it.trackId == selectedId }.coerceAtLeast(0)
                        val items = tracks.map { track -> mediaItem(track.copy(contentUri = app.repository.resolveTrack(track).uri)) }
                        if (player.mediaItemCount == 0) {
                            player.setMediaItems(items, index, if (tracks[index].trackId == selectedId) saved.positionMs else 0)
                            player.repeatMode = saved.repeatMode.takeIf { it in 0..2 } ?: Player.REPEAT_MODE_OFF
                            player.shuffleModeEnabled = saved.shuffle
                            player.prepare() // Restore paused; opening the app never starts audio.
                        }
                    }
                }
            } } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* A broken snapshot must not disable playback or future persistence. */ }
            while (isActive) {
                delay(1_000)
                tick()
                persistEvent()
                persistPlayback()
            }
        }
    }

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        if (wasPlaying && lastTick != 0L) counter?.add((now - lastTick).coerceAtMost(5_000))
        lastTick = now
    }

    private fun persistEvent() {
        val original = event ?: return
        val current = counter ?: return
        if (current.listenedMs == 0L) return
        val updated = original.copy(listenedMs = current.listenedMs, counted = current.counted)
        scope.launch { app.database.musicDao().saveEvent(updated) }
    }

    private fun snapshot(): PlaybackSnapshot {
        val ids = JSONArray()
        repeat(player.mediaItemCount) { ids.put(player.getMediaItemAt(it).mediaId) }
        return PlaybackSnapshot(queueJson = ids.toString(), index = player.currentMediaItemIndex.coerceAtLeast(0), positionMs = player.currentPosition.coerceAtLeast(0), repeatMode = player.repeatMode, shuffle = player.shuffleModeEnabled)
    }

    private suspend fun persistPlayback() { app.database.musicDao().savePlayback(snapshot()) }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        session.takeIf { controllerInfo.packageName == packageName || controllerInfo.isTrusted }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) stopSelf()
    }

    override fun onDestroy() {
        tick()
        val lastEvent = event?.let { original -> counter?.let { original.copy(listenedMs = it.listenedMs, counted = it.counted) } }
        val saved = snapshot()
        // A small final durable flush: player is already stopped; no file scanning here.
        runBlocking(Dispatchers.IO) {
            lastEvent?.takeIf { it.listenedMs > 0 }?.let { app.database.musicDao().saveEvent(it) }
            app.database.musicDao().savePlayback(saved)
        }
        scope.cancel()
        session?.release()
        app.audioEffects.release()
        player.release()
        super.onDestroy()
    }
}

fun mediaItem(track: Track): MediaItem = MediaItem.Builder().setMediaId(track.trackId).setUri(track.contentUri)
    .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album)
        .setArtworkUri(track.artworkUri?.let(android.net.Uri::parse))
        .setExtras(android.os.Bundle().apply { putLong("duration", track.durationMs) }).build()).build()
