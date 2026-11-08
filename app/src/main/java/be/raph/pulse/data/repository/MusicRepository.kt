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

    suspend fun refresh() = scanMutex.withLock {
        val discovered = source.scan() // Never mark unavailable if permission/query fails.
        db.withTransaction {
            val previous = dao.sourceTracks(source.sourceId).map { IdentityCandidate(it.trackId, it.externalId, it.fingerprint) }
            val claimed = mutableSetOf<String>()
            val updated = discovered.map {
                val id = TrackIdentity.match(it, previous, claimed) ?: UUID.randomUUID().toString()
                claimed += id
                Track(id, source.sourceId, it.externalId, it.contentUri, it.title, it.artist, it.album, it.durationMs, it.artworkUri, it.fingerprint)
            }
            dao.upsertSource(MusicSourceEntity(source.sourceId, "Musique du téléphone"))
            dao.markUnavailable(source.sourceId)
            dao.upsertTracks(updated)
        }
    }

    fun search(query: String) = dao.search("%" + query.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%")
    fun playlistTracks(id: String) = dao.playlistTracks(id)
    suspend fun resolvePlayback(trackId: String): PlaybackResource {
        val track = requireNotNull(dao.track(trackId)) { "Morceau introuvable" }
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
