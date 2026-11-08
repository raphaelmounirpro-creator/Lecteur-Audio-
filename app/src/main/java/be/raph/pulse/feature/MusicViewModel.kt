package be.raph.pulse.feature

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import be.raph.pulse.PulseApplication
import be.raph.pulse.playback.PlayerController
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PulseApplication
    private val repository = app.repository
    private val sharing = SharingStarted.WhileSubscribed(5_000)
    val tracks = repository.tracks.stateIn(viewModelScope, sharing, emptyList())
    val favorites = repository.favorites.stateIn(viewModelScope, sharing, emptyList())
    val playlists = repository.playlists.stateIn(viewModelScope, sharing, emptyList())
    val statistics = repository.statistics.stateIn(viewModelScope, sharing, emptyList())
    val restoreQueue = app.settings.restoreQueue.stateIn(viewModelScope, sharing, true)
    val query = MutableStateFlow("")
    val results = query.debounce(250).flatMapLatest(repository::search).stateIn(viewModelScope, sharing, emptyList())
    val selectedPlaylist = MutableStateFlow<String?>(null)
    val playlistTracks = selectedPlaylist.flatMapLatest { if (it == null) flowOf(emptyList()) else repository.playlistTracks(it) }.stateIn(viewModelScope, sharing, emptyList())
    val scanning = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    val player = PlayerController(application, viewModelScope, repository)
    fun refresh() {
        if (scanning.value) return
        viewModelScope.launch {
            scanning.value = true
            error.value = null
            try { repository.refresh() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: SecurityException) { error.value = "Autorisez l’accès à la musique pour actualiser la bibliothèque." }
            catch (_: Exception) { error.value = "La bibliothèque n’a pas pu être actualisée. Vos données sont conservées. Réessayez." }
            finally { scanning.value = false }
        }
    }
    private fun action(block: suspend () -> Unit) { viewModelScope.launch {
        try { block() } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { error.value = "L’enregistrement a échoué. Réessayez." }
    } }
    fun favorite(id: String) = action { repository.toggleFavorite(id) }
    fun savePlaylist(id: String?, name: String) = action { if (id == null) repository.savePlaylist(name = name) else repository.savePlaylist(id, name) }
    fun deletePlaylist(id: String) = action { repository.deletePlaylist(id); selectedPlaylist.value = null }
    fun add(playlist: String, track: String) = action { repository.addToPlaylist(playlist, track) }
    fun remove(playlist: String, track: String) = action { repository.removeFromPlaylist(playlist, track) }
    fun move(playlist: String, track: String, delta: Int) = action { repository.moveInPlaylist(playlist, track, delta) }
    fun setRestore(enabled: Boolean) = action { app.settings.setRestoreQueue(enabled) }
    override fun onCleared() { player.release() }
}
