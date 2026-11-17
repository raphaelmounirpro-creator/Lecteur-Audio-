package be.raph.pulse.data.repository

import androidx.room.withTransaction
import be.raph.pulse.core.model.*
import be.raph.pulse.data.database.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/** Rows a scan must write. Unchanged rows are not rewritten, so observers are not invalidated for nothing. */
internal data class LibraryWrite(val upserts: List<Track>, val searchChanges: List<Track>, val lost: List<String>) {
    val isEmpty get() = upserts.isEmpty() && lost.isEmpty()
}

internal fun planLibraryWrite(stored: List<Track>, discovered: List<Track>): LibraryWrite {
    val storedById = stored.associateBy { it.trackId }
    val discoveredIds = discovered.mapTo(HashSet()) { it.trackId }
    val upserts = discovered.filter { storedById[it.trackId] != it }
    val searchChanges = upserts.filter { track ->
        storedById[track.trackId]?.let { old -> old.title != track.title || old.artist != track.artist || old.album != track.album } ?: true
    }
    val lost = stored.filter { it.available && it.trackId !in discoveredIds }.map { it.trackId }
    return LibraryWrite(upserts, searchChanges, lost)
}

class MusicRepository(private val db: MusicDatabase, private val source: MusicSource) {
    private val dao = db.musicDao()
    private val scanMutex = Mutex()
    private var lastChangeToken: String? = null
    val tracks = dao.observeTracks()
    val favorites = dao.favorites()
    val playlists = dao.playlists()
    val statistics = dao.statistics()
    val moods = dao.moods()

    suspend fun toggleMood(id: String, mood: Mood) = db.withTransaction {
        if (dao.hasMood(id, mood.label)) dao.removeMood(id, mood.label) else dao.addMood(MoodTag(id, mood.label))
    }

    /** False only when the source proves nothing changed since the last scan of this process. */
    suspend fun needsRefresh(): Boolean {
        val token = source.changeToken() ?: return true
        return token != scanMutex.withLock { lastChangeToken }
    }

    suspend fun refresh(full: Boolean = false, progress: (ScanProgress) -> Unit = {}): ScanResult = scanMutex.withLock {
        val token = source.changeToken()
        val cached = if (full) emptyList() else dao.sourceTracks(source.sourceId).map { CachedTrack(it.externalId, it.contentUri, it.fingerprint, it.scanStamp) }
        val scan = source.scan(cached, progress) // Never mark unavailable if permission/query fails.
        db.withTransaction {
            val stored = dao.sourceTracks(source.sourceId)
            val previous = stored.map { IdentityCandidate(it.trackId, it.externalId, it.fingerprint) }.groupBy { it.fingerprint }
            val claimed = mutableSetOf<String>()
            val discovered = scan.tracks.map {
                val id = TrackIdentity.match(it, previous[it.fingerprint].orEmpty(), claimed) ?: UUID.randomUUID().toString()
                claimed += id
                Track(
                    trackId = id, sourceId = source.sourceId, externalId = it.externalId, contentUri = it.contentUri,
                    title = it.title, artist = it.artist, album = it.album, durationMs = it.durationMs, artworkUri = it.artworkUri,
                    fingerprint = it.fingerprint, scanStamp = it.scanStamp, trackNumber = it.trackNumber, discNumber = it.discNumber,
                    albumArtist = it.albumArtist, year = it.year, dateAdded = it.dateAddedSeconds,
                )
            }
            val write = planLibraryWrite(stored, discovered)
            if (!write.isEmpty) {
                dao.upsertSource(MusicSourceEntity(source.sourceId, "Musique du téléphone"))
                write.lost.chunked(SQL_CHUNK).forEach { dao.markUnavailable(it) }
                dao.upsertTracks(write.upserts)
                write.searchChanges.map { it.trackId }.chunked(SQL_CHUNK).forEach { dao.deleteSearch(it) }
                dao.insertSearch(write.searchChanges.map { TrackSearch(it.trackId, SearchText.document(it.title, it.artist, it.album)) })
            }
            // Runs even when the scan wrote nothing: duplicates found earlier may still carry user data.
            val discoveredIds = discovered.mapTo(HashSet()) { it.trackId }
            mergeDuplicates(discovered + stored.filter { it.trackId !in discoveredIds }.map { it.copy(available = false) })
        }
        lastChangeToken = token
        scan
    }

    fun search(query: String) = SearchText.query(query).let { indexed ->
        if (indexed.isNotBlank()) dao.searchIndexed(indexed)
        else dao.search("%" + query.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%")
    }

    fun playlistTracks(id: String) = dao.playlistTracks(id)

    suspend fun tracks(ids: List<String>): List<Track> = ids.distinct().chunked(SQL_CHUNK).flatMap { dao.tracks(it) }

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

    /** Candidates the user may confirm for an unavailable track; never applied automatically. */
    fun relinkCandidates(ghost: Track, library: List<Track>): List<Track> {
        if (ghost.available) return emptyList()
        return library.filter {
            it.available && it.trackId != ghost.trackId &&
                RelinkRule.matches(ghost.title, ghost.artist, ghost.durationMs, it.title, it.artist, it.durationMs)
        }.sortedWith(compareBy<Track>({ it.album != ghost.album }, { kotlin.math.abs(it.durationMs - ghost.durationMs) }))
    }

    /** Moves favorites, playlist entries, moods and listening history to the target, then removes the unavailable entry. */
    suspend fun relink(ghostId: String, targetId: String) = db.withTransaction {
        val ghost = requireNotNull(dao.track(ghostId)) { "Morceau introuvable" }
        val target = requireNotNull(dao.track(targetId)) { "Fichier cible introuvable" }
        require(!ghost.available && target.available && ghost.trackId != target.trackId) { "Liaison impossible" }
        require(RelinkRule.matches(ghost.title, ghost.artist, ghost.durationMs, target.title, target.artist, target.durationMs)) { "Les fichiers ne correspondent pas" }
        if (dao.isFavorite(ghostId)) dao.addFavorite(Favorite(targetId))
        dao.movePlaylistEntries(ghostId, targetId)
        dao.moveMoods(ghostId, targetId)
        dao.moveEvents(ghostId, targetId)
        removeUnavailableRows(listOf(ghostId))
    }

    suspend fun removeUnavailable(ids: List<String>): Int = db.withTransaction { removeUnavailableRows(ids) }

    suspend fun removeAllUnavailable(): Int = db.withTransaction { removeUnavailableRows(dao.unavailableIds()) }

    /**
     * Moves favorites, playlist entries, moods and listening history of identical copies to the kept copy
     * ([DuplicateTracks]). Present copies stay in the database, hidden; identical unavailable rows are removed.
     * Writes nothing when no redundant row carries user data. Never touches an audio file.
     */
    private suspend fun mergeDuplicates(current: List<Track>) {
        val redundant = DuplicateTracks.plan(current)
        if (redundant.isEmpty()) return
        redundant.keys.toList().chunked(USER_DATA_CHUNK).flatMap { dao.idsWithUserData(it) }.forEach { from ->
            val to = redundant.getValue(from)
            if (dao.isFavorite(from)) dao.addFavorite(Favorite(to))
            dao.movePlaylistEntries(from, to)
            dao.moveMoods(from, to)
            dao.moveEvents(from, to)
            // Entries the kept copy already had were ignored by the moves: the duplicate's leftovers go.
            listOf(from).let { dao.deleteFavorites(it); dao.deletePlaylistEntries(it); dao.deleteMoods(it) }
        }
        val unavailable = current.filter { !it.available && it.trackId in redundant }.map { it.trackId }
        if (unavailable.isNotEmpty()) removeUnavailableRows(unavailable)
    }

    private suspend fun removeUnavailableRows(ids: List<String>): Int {
        val unavailable = tracks(ids).filter { !it.available }.map { it.trackId }
        return unavailable.chunked(SQL_CHUNK).sumOf { chunk ->
            dao.deletePlaylistEntries(chunk)
            dao.deleteMoods(chunk)
            dao.deleteFavorites(chunk)
            dao.deleteEvents(chunk) // Keeps backups importable: no event may reference a missing track.
            dao.deleteSearch(chunk)
            dao.deleteUnavailableTracks(chunk)
        }
    }

    private companion object {
        /** Below SQLite's 999 bound-variable limit on older Android versions. */
        const val SQL_CHUNK = 900

        /** [MusicDao.idsWithUserData] binds its list four times. */
        const val USER_DATA_CHUNK = 200
    }
}
