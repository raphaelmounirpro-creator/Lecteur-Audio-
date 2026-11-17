package be.raph.pulse.feature

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import be.raph.pulse.PulseApplication
import be.raph.pulse.core.model.Mood
import be.raph.pulse.core.model.ScanProgress
import be.raph.pulse.core.model.ScanResult
import be.raph.pulse.core.model.TrackSort
import be.raph.pulse.data.database.Track
import be.raph.pulse.feature.library.LibraryIndex
import be.raph.pulse.playback.PlayerController
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Library, playlists and playback. Settings, backups and diagnostics live in [be.raph.pulse.feature.settings.SettingsViewModel]. */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PulseApplication
    private val repository = app.repository
    private val sharing = SharingStarted.WhileSubscribed(5_000)

    val tracks = repository.tracks.stateIn(viewModelScope, sharing, emptyList())
    val library = repository.tracks.map(LibraryIndex::build).flowOn(Dispatchers.Default).stateIn(viewModelScope, sharing, LibraryIndex())
    val trackSort = app.settings.trackSort.stateIn(viewModelScope, sharing, TrackSort.Title)

    /** Present tracks in the chosen order, sorted off the main thread. */
    val sortedTracks = combine(library, trackSort) { index, sort -> if (sort == TrackSort.Title) index.available else LibraryIndex.sort(index.available, sort) }
        .flowOn(Dispatchers.Default).stateIn(viewModelScope, sharing, emptyList())
    val favorites = repository.favorites.map { it.toSet() }.stateIn(viewModelScope, sharing, emptySet())
    val playlists = repository.playlists.stateIn(viewModelScope, sharing, emptyList())
    val statistics = repository.statistics.stateIn(viewModelScope, sharing, emptyList())
    val moods = repository.moods.stateIn(viewModelScope, sharing, emptyList())

    val recent = combine(repository.statistics, repository.tracks) { stats, all ->
        val byId = all.associateBy { it.trackId }
        stats.sortedByDescending { it.lastPlayed }.mapNotNull { byId[it.trackId]?.takeIf(Track::available) }.take(12)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, sharing, emptyList())

    val homeMood = MutableStateFlow<Mood?>(null)
    val moodTracks = combine(repository.moods, library, homeMood) { tags, index, mood ->
        if (mood == null) emptyList() else {
            val ids = tags.filter { it.mood == mood.label }.mapTo(HashSet()) { it.trackId }
            index.available.filter { it.trackId in ids }
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, sharing, emptyList())

    val query = MutableStateFlow("")
    val results = query.debounce(250).flatMapLatest(repository::search)
        .combine(library) { rows, index -> if (index.duplicates.isEmpty()) rows else rows.filter { it.trackId !in index.duplicates } }
        .stateIn(viewModelScope, sharing, emptyList())
    val selectedPlaylist = MutableStateFlow<String?>(null)
    val openAlbum = MutableStateFlow<String?>(null)
    val playlistTracks = selectedPlaylist.flatMapLatest { if (it == null) flowOf(emptyList()) else repository.playlistTracks(it) }.stateIn(viewModelScope, sharing, emptyList())

    val scanning = MutableStateFlow(false)
    val scanProgress = MutableStateFlow<ScanProgress?>(null)
    val scanReport = MutableStateFlow<ScanResult?>(null)
    val error = MutableStateFlow<String?>(null)
    val notice = MutableStateFlow<String?>(null)
    val player = PlayerController(application, viewModelScope, repository, app.diagnostics)
    val sleepTimer = app.sleepTimer

    fun refresh(full: Boolean = false) {
        if (scanning.value) return
        viewModelScope.launch {
            scanning.value = true
            error.value = null
            try {
                scanReport.value = repository.refresh(full) { scanProgress.value = it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (denied: SecurityException) {
                app.diagnostics.record("Analyse", denied)
                error.value = "Autorisez l’accès à la musique pour actualiser la bibliothèque."
            } catch (failure: Exception) {
                app.diagnostics.record("Analyse", failure)
                error.value = "La bibliothèque n’a pas pu être actualisée. Vos données sont conservées. Réessayez."
            } finally {
                scanning.value = false
                scanProgress.value = null
            }
        }
    }

    /** Called when the app returns to the foreground: skips the scan when Android reports no media change. */
    fun refreshIfChanged() {
        if (scanning.value) return
        viewModelScope.launch {
            val needed = try { repository.needsRefresh() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { true }
            if (needed) refresh()
        }
    }

    private fun action(area: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                app.diagnostics.record(area, failure)
                error.value = "L’enregistrement a échoué. Réessayez."
            }
        }
    }

    fun favorite(id: String) = action("Favoris") { repository.toggleFavorite(id) }
    fun savePlaylist(id: String?, name: String) = action("Playlists") { if (id == null) repository.savePlaylist(name = name) else repository.savePlaylist(id, name) }
    fun deletePlaylist(id: String) = action("Playlists") { repository.deletePlaylist(id); selectedPlaylist.value = null }
    fun add(playlist: String, track: String) = action("Playlists") { repository.addToPlaylist(playlist, track) }
    fun remove(playlist: String, track: String) = action("Playlists") { repository.removeFromPlaylist(playlist, track) }
    fun move(playlist: String, track: String, delta: Int) = action("Playlists") { repository.moveInPlaylist(playlist, track, delta) }
    fun mood(id: String, mood: Mood) = action("Humeurs") { repository.toggleMood(id, mood) }
    fun sortTracks(sort: TrackSort) = action("Tri") { app.settings.setTrackSort(sort) }

    /** Hidden identical copies are never offered: the visible copy carries the user data. */
    fun relinkCandidates(ghost: Track): List<Track> = repository.relinkCandidates(ghost, library.value.available)

    fun relink(ghost: Track, target: Track) = action("Liaison") {
        repository.relink(ghost.trackId, target.trackId)
        notice.value = "« ${ghost.title} » est relié au fichier présent. Favoris, playlists, humeurs et écoutes sont conservés."
    }

    fun removeUnavailable(track: Track) = action("Retrait") {
        repository.removeUnavailable(listOf(track.trackId))
        notice.value = "« ${track.title} » a été retiré de la bibliothèque."
    }

    fun removeAllUnavailable() = action("Retrait") {
        val removed = repository.removeAllUnavailable()
        notice.value = "$removed ${if (removed <= 1) "titre indisponible retiré" else "titres indisponibles retirés"}."
    }

    override fun onCleared() { player.release() }
}
