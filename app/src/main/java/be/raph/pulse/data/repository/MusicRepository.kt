package be.raph.pulse.data.repository

import androidx.room.withTransaction
import be.raph.pulse.core.model.*
import be.raph.pulse.data.database.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class MusicRepository(private val db: MusicDatabase, private val source: MusicSource) {
    private val dao = db.musicDao()
    private val scanMutex = Mutex()
    val tracks = dao.observeTracks()
    val favorites = dao.favorites()
    val playlists = dao.playlists()
    val statistics = dao.statistics()
    val moods = dao.moods()
    suspend fun toggleMood(id: String, mood: String) = db.withTransaction {
        require(mood in listOf("Calme", "Énergie", "Concentration", "Entraînement"))
        if (dao.allMoods().any { it.trackId == id && it.mood == mood }) dao.removeMood(id, mood) else dao.addMood(MoodTag(id, mood))
    }

    suspend fun refresh(full: Boolean = false): ScanResult = scanMutex.withLock {
        val cached = if (full) emptyList() else dao.sourceTracks(source.sourceId).map { CachedTrack(it.externalId, it.contentUri, it.fingerprint, it.scanStamp) }
        val scan = source.scan(cached) // Never mark unavailable if permission/query fails.
        val discovered = scan.tracks
        db.withTransaction {
            val stored = dao.sourceTracks(source.sourceId)
            val storedById = stored.associateBy { it.trackId }
            val previous = stored.map { IdentityCandidate(it.trackId, it.externalId, it.fingerprint) }.groupBy { it.fingerprint }
            val claimed = mutableSetOf<String>()
            val updated = discovered.map {
                val id = TrackIdentity.match(it, previous[it.fingerprint].orEmpty(), claimed) ?: UUID.randomUUID().toString()
                claimed += id
                Track(id, source.sourceId, it.externalId, it.contentUri, it.title, it.artist, it.album, it.durationMs, it.artworkUri, it.fingerprint, scanStamp = it.scanStamp)
            }
            dao.upsertSource(MusicSourceEntity(source.sourceId, "Musique du téléphone"))
            dao.markUnavailable(source.sourceId)
            dao.upsertTracks(updated)
            val changed = updated.filter { storedById[it.trackId]?.let { old -> old.title != it.title || old.artist != it.artist || old.album != it.album } ?: true }
            changed.forEach { dao.deleteSearch(it.trackId) }
            dao.insertSearch(changed.map { TrackSearch(it.trackId, SearchText.document(it.title, it.artist, it.album)) })
        }
        scan
    }

    fun search(query: String) = SearchText.query(query).let { indexed ->
        if (indexed.isNotBlank()) dao.searchIndexed(indexed)
        else dao.search("%" + query.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%")
    }
    fun playlistTracks(id: String) = dao.playlistTracks(id)
    suspend fun resolvePlayback(trackId: String): PlaybackResource {
        val track = requireNotNull(dao.track(trackId)) { "Morceau introuvable" }
        return resolveTrack(track)
    }
    suspend fun resolveTrack(track: Track): PlaybackResource {
        require(track.available && track.sourceId == source.sourceId) { "Source indisponible" }
        return source.resolvePlayback(track.externalId)
    }
    suspend fun toggleFavorite(id: String) = db.withTransaction {
        if (dao.isFavorite(id)) dao.removeFavorite(id) else dao.addFavorite(Favorite(id))
    }
    suspend fun savePlaylist(id: String = UUID.randomUUID().toString(), name: String) {
        require(name.isNotBlank())
        dao.savePlaylist(Playlist(id, name.trim()))
    }
    suspend fun deletePlaylist(id: String) = dao.deletePlaylist(id)
    suspend fun addToPlaylist(playlist: String, track: String) = db.withTransaction {
        val entries = dao.playlistEntries(playlist)
        if (entries.none { it.trackId == track }) dao.saveEntries(listOf(PlaylistTrack(playlist, track, (entries.maxOfOrNull { it.position } ?: -1) + 1)))
    }
    suspend fun removeFromPlaylist(playlist: String, track: String) = dao.removeEntry(playlist, track)
    suspend fun moveInPlaylist(playlist: String, track: String, delta: Int) = db.withTransaction {
        val entries = dao.playlistEntries(playlist).toMutableList()
        val from = entries.indexOfFirst { it.trackId == track }
        val to = from + delta
        if (from >= 0 && to in entries.indices) {
            entries.add(to, entries.removeAt(from))
            dao.saveEntries(entries.mapIndexed { index, entry -> entry.copy(position = index) })
        }
    }
}
