package be.raph.pulse.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(indices = [Index(value = ["sourceId", "externalId"]), Index("fingerprint"), Index("title"), Index("artist"), Index("album")])
data class Track(
    @PrimaryKey val trackId: String,
    val sourceId: String, val externalId: String, val contentUri: String,
    val title: String, val artist: String, val album: String, val durationMs: Long,
    val artworkUri: String?, val fingerprint: String, val available: Boolean = true,
    @ColumnInfo(defaultValue = "''") val scanStamp: String = "",
)

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity data class TrackSearch(val trackId: String, val text: String)

@Entity data class MusicSourceEntity(@PrimaryKey val sourceId: String, val name: String)
@Entity(primaryKeys = ["trackId", "mood"], foreignKeys = [ForeignKey(entity = Track::class, parentColumns = ["trackId"], childColumns = ["trackId"])])
data class MoodTag(val trackId: String, val mood: String)
@Entity data class Playlist(@PrimaryKey val playlistId: String, val name: String)
@Entity(primaryKeys = ["playlistId", "trackId"], indices = [Index("trackId")], foreignKeys = [
    ForeignKey(entity = Playlist::class, parentColumns = ["playlistId"], childColumns = ["playlistId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = Track::class, parentColumns = ["trackId"], childColumns = ["trackId"], onDelete = ForeignKey.NO_ACTION),
])
data class PlaylistTrack(val playlistId: String, val trackId: String, val position: Int)
@Entity(foreignKeys = [ForeignKey(entity = Track::class, parentColumns = ["trackId"], childColumns = ["trackId"])])
data class Favorite(@PrimaryKey val trackId: String)
@Entity(indices = [Index("trackId")])
data class ListeningEvent(@PrimaryKey val eventId: String, val trackId: String, val startedAt: Long, val listenedMs: Long, val counted: Boolean)
@Entity data class PlaybackSnapshot(@PrimaryKey val id: Int = 1, val queueJson: String, val index: Int, val positionMs: Long, val repeatMode: Int, val shuffle: Boolean)

data class TrackStats(val trackId: String, val plays: Long, val listenedMs: Long, val lastPlayed: Long)

@Dao
interface MusicDao {
    @Query("SELECT * FROM Track ORDER BY title COLLATE NOCASE") fun observeTracks(): Flow<List<Track>>
    @Query("SELECT * FROM Track WHERE sourceId = :sourceId") suspend fun sourceTracks(sourceId: String): List<Track>
    @Query("SELECT * FROM Track WHERE trackId = :id") suspend fun track(id: String): Track?
    @Upsert suspend fun upsertTracks(tracks: List<Track>)
    @Upsert suspend fun upsertSource(source: MusicSourceEntity)
    @Query("UPDATE Track SET available = 0 WHERE sourceId = :sourceId") suspend fun markUnavailable(sourceId: String)
    @Query("SELECT * FROM Track WHERE title LIKE :pattern ESCAPE '!' OR artist LIKE :pattern ESCAPE '!' OR album LIKE :pattern ESCAPE '!' ORDER BY title COLLATE NOCASE")
    fun search(pattern: String): Flow<List<Track>>
    @Query("SELECT Track.* FROM Track JOIN TrackSearch ON Track.trackId = TrackSearch.trackId WHERE TrackSearch.text MATCH :query ORDER BY title COLLATE NOCASE LIMIT 500")
    fun searchIndexed(query: String): Flow<List<Track>>
    @Query("DELETE FROM TrackSearch WHERE trackId = :id") suspend fun deleteSearch(id: String)
    @Insert suspend fun insertSearch(entries: List<TrackSearch>)
    @Query("SELECT * FROM Track") suspend fun allTracks(): List<Track>
    @Query("SELECT * FROM Favorite") suspend fun allFavorites(): List<Favorite>
    @Query("SELECT * FROM Playlist") suspend fun allPlaylists(): List<Playlist>
    @Query("SELECT * FROM PlaylistTrack ORDER BY playlistId, position") suspend fun allEntries(): List<PlaylistTrack>
    @Query("SELECT * FROM ListeningEvent") suspend fun allEvents(): List<ListeningEvent>
    @Query("SELECT * FROM MoodTag") fun moods(): Flow<List<MoodTag>>
    @Query("SELECT * FROM MoodTag") suspend fun allMoods(): List<MoodTag>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addMood(tag: MoodTag)
    @Query("DELETE FROM MoodTag WHERE trackId = :id AND mood = :mood") suspend fun removeMood(id: String, mood: String)
    @Query("SELECT trackId FROM Favorite") fun favorites(): Flow<List<String>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addFavorite(favorite: Favorite)
    @Query("DELETE FROM Favorite WHERE trackId = :id") suspend fun removeFavorite(id: String)
    @Query("SELECT EXISTS(SELECT 1 FROM Favorite WHERE trackId = :id)") suspend fun isFavorite(id: String): Boolean
    @Query("SELECT * FROM Playlist ORDER BY name COLLATE NOCASE") fun playlists(): Flow<List<Playlist>>
    @Upsert suspend fun savePlaylist(playlist: Playlist)
    @Query("DELETE FROM Playlist WHERE playlistId = :id") suspend fun deletePlaylist(id: String)
    @Query("SELECT Track.* FROM Track INNER JOIN PlaylistTrack ON Track.trackId = PlaylistTrack.trackId WHERE playlistId = :id ORDER BY position")
    fun playlistTracks(id: String): Flow<List<Track>>
    @Query("SELECT * FROM PlaylistTrack WHERE playlistId = :id ORDER BY position") suspend fun playlistEntries(id: String): List<PlaylistTrack>
    @Upsert suspend fun saveEntries(entries: List<PlaylistTrack>)
    @Query("DELETE FROM PlaylistTrack WHERE playlistId = :playlist AND trackId = :track") suspend fun removeEntry(playlist: String, track: String)
    @Upsert suspend fun saveEvent(event: ListeningEvent)
    @Query("SELECT trackId, SUM(CASE WHEN counted THEN 1 ELSE 0 END) AS plays, SUM(listenedMs) AS listenedMs, MAX(startedAt) AS lastPlayed FROM ListeningEvent GROUP BY trackId ORDER BY plays DESC, lastPlayed DESC")
    fun statistics(): Flow<List<TrackStats>>
    @Upsert suspend fun savePlayback(state: PlaybackSnapshot)
    @Query("SELECT * FROM PlaybackSnapshot WHERE id = 1") suspend fun playback(): PlaybackSnapshot?
}

@Database(entities = [Track::class, TrackSearch::class, MusicSourceEntity::class, MoodTag::class, Playlist::class, PlaylistTrack::class, Favorite::class, ListeningEvent::class, PlaybackSnapshot::class], version = 2, exportSchema = true)
abstract class MusicDatabase : RoomDatabase() { abstract fun musicDao(): MusicDao }
