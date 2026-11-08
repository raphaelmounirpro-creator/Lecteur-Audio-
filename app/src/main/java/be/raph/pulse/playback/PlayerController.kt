package be.raph.pulse.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.*
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import be.raph.pulse.data.database.Track
import be.raph.pulse.data.repository.MusicRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerState(
    val connected: Boolean = false, val trackId: String? = null, val title: String = "", val artist: String = "",
    val playing: Boolean = false, val positionMs: Long = 0, val durationMs: Long = 0,
    val shuffle: Boolean = false, val repeat: Int = Player.REPEAT_MODE_OFF,
    val queue: List<Pair<String, String>> = emptyList(), val index: Int = 0, val error: String? = null,
)

class PlayerController(context: Context, private val scope: CoroutineScope, private val repository: MusicRepository) {
    private var controller: MediaController? = null
    private val mutableState = MutableStateFlow(PlayerState())
    val state = mutableState.asStateFlow()
    private val future = MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java))).buildAsync()
    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) { publish() }
        override fun onPlayerError(error: PlaybackException) {
            mutableState.value = mutableState.value.copy(error = "Lecture impossible. Vérifiez le fichier et l’autorisation audio, puis choisissez un autre titre.")
        }
    }
    init {
        future.addListener({
            try {
                controller = future.get().also { it.addListener(listener) }
                publish()
            } catch (_: Exception) { mutableState.value = mutableState.value.copy(error = "Le lecteur est indisponible. Fermez et rouvrez l’application.") }
        }, ContextCompat.getMainExecutor(context))
        scope.launch { while (isActive) { delay(500); publish() } }
    }
    private fun publish() {
        val player = controller ?: return
        mutableState.value = PlayerState(true, player.currentMediaItem?.mediaId,
            player.mediaMetadata.title?.toString().orEmpty(), player.mediaMetadata.artist?.toString().orEmpty(), player.isPlaying,
            player.currentPosition.coerceAtLeast(0), player.duration.coerceAtLeast(0), player.shuffleModeEnabled, player.repeatMode,
            (0 until player.mediaItemCount).map { player.getMediaItemAt(it).let { item -> item.mediaId to item.mediaMetadata.title.toString() } },
            player.currentMediaItemIndex, mutableState.value.error)
    }
    fun play(tracks: List<Track>, selected: String) {
        val available = tracks.filter { it.available }
        val index = available.indexOfFirst { it.trackId == selected }
        if (index < 0) return
        scope.launch {
            try {
                val items = available.map { track -> mediaItem(track.copy(contentUri = repository.resolvePlayback(track.trackId).uri)) }
                mutableState.value = mutableState.value.copy(error = null)
                controller?.apply { setMediaItems(items, index, 0); prepare(); play() }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { mutableState.value = mutableState.value.copy(error = "Un fichier de cette sélection n’est plus disponible. Actualisez la bibliothèque.") }
        }
    }
    fun toggle() { controller?.apply { if (isPlaying) pause() else { if (playbackState == Player.STATE_ENDED) seekTo(0); prepare(); play() } } }
    fun previous() { controller?.seekToPreviousMediaItem() }
    fun next() { controller?.seekToNextMediaItem() }
    fun seek(position: Long) { controller?.seekTo(position) }
    fun shuffle() { controller?.apply { shuffleModeEnabled = !shuffleModeEnabled } }
    fun repeat() { controller?.apply { repeatMode = (repeatMode + 1) % 3 } }
    fun add(track: Track) {
        if (!track.available) return
        scope.launch {
            try { controller?.addMediaItem(mediaItem(track.copy(contentUri = repository.resolvePlayback(track.trackId).uri))) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { mutableState.value = mutableState.value.copy(error = "Ce morceau n’est plus disponible. Actualisez la bibliothèque.") }
        }
    }
    fun move(index: Int, delta: Int) { controller?.apply { if (index + delta in 0 until mediaItemCount) moveMediaItem(index, index + delta) } }
    fun remove(index: Int) { controller?.apply { if (index in 0 until mediaItemCount) removeMediaItem(index) } }
    fun release() { controller?.removeListener(listener); MediaController.releaseFuture(future) }
    fun clearError() { mutableState.value = mutableState.value.copy(error = null) }
}
