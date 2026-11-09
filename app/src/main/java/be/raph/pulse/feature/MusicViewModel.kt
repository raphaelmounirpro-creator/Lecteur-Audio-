package be.raph.pulse.feature

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import be.raph.pulse.PulseApplication
import be.raph.pulse.playback.PlayerController
import be.raph.pulse.core.model.*
import android.net.Uri
import java.util.UUID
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
    val equalizer = app.settings.equalizer.stateIn(viewModelScope, sharing, EqualizerSettings())
    val eqCapability = app.audioEffects.capability
    val moods = repository.moods.stateIn(viewModelScope, sharing, emptyList())
    val query = MutableStateFlow("")
    val results = query.debounce(250).flatMapLatest(repository::search).stateIn(viewModelScope, sharing, emptyList())
    val selectedPlaylist = MutableStateFlow<String?>(null)
    val openAlbum = MutableStateFlow<String?>(null)
    val playlistTracks = selectedPlaylist.flatMapLatest { if (it == null) flowOf(emptyList()) else repository.playlistTracks(it) }.stateIn(viewModelScope, sharing, emptyList())
    val scanning = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    val notice = MutableStateFlow<String?>(null)
    val scanReport = MutableStateFlow<ScanResult?>(null)
    val backupBusy = MutableStateFlow(false)
    val player = PlayerController(application, viewModelScope, repository)
    fun refresh(full: Boolean = false) {
        if (scanning.value) return
        viewModelScope.launch {
            scanning.value = true
            error.value = null
            try { scanReport.value = repository.refresh(full) }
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
    fun mood(id: String, mood: String) = action { repository.toggleMood(id, mood) }
    fun setEq(value: EqualizerSettings) = action { app.settings.updateEqualizer { current -> value.copy(profiles = current.profiles) } }
    fun saveEqProfile(name: String, values: EqualizerSettings = equalizer.value) = action {
        app.settings.updateEqualizer { current ->
            require(name.isNotBlank() && name.length <= 80 && current.profiles.size < 50)
            values.copy(profiles = current.profiles + EqualizerProfile(UUID.randomUUID().toString(), name.trim(), values.bass, values.mid, values.treble))
        }
    }
    fun deleteEqProfile(id: String) = action { app.settings.updateEqualizer { current -> current.copy(profiles = current.profiles.filter { it.id != id }) } }
    fun exportBackup(uri: Uri, playlistsOnly: Boolean) = backupAction {
        withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri, "wt")?.use { app.backup.export(it, playlistsOnly) } ?: kotlin.error("Destination inaccessible") }
        "Sauvegarde exportée. Les fichiers audio ne sont pas inclus."
    }
    fun importBackup(uri: Uri) = backupAction {
        withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)?.use { app.backup.restore(it) } ?: kotlin.error("Fichier inaccessible") }
    }
    private fun backupAction(block: suspend () -> String) {
        if (backupBusy.value) return
        viewModelScope.launch {
            backupBusy.value = true
            try { notice.value = block() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { error.value = "Sauvegarde : ${failure.message ?: "opération impossible"}" }
            finally { backupBusy.value = false }
        }
    }
    override fun onCleared() { player.release() }
}
