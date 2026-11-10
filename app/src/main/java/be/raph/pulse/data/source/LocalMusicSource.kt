package be.raph.pulse.data.source

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.media.MediaExtractor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.net.toUri
import be.raph.pulse.core.model.*
import kotlinx.coroutines.*
import java.io.IOException
import java.security.MessageDigest

class LocalMusicSource(private val context: Context) : MusicSource {
    override val sourceId = "local:mediastore"
    private val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    override suspend fun scan(): List<SourceTrack> = scan(emptyList()).tracks

    override suspend fun changeToken(): String? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 30) return@withContext null
        try {
            val generations = MediaStore.getExternalVolumeNames(context).sorted()
                .joinToString(",") { volume -> "$volume:${MediaStore.getGeneration(context, volume)}" }
            "${MediaStore.getVersion(context)}|$generations"
        } catch (_: RuntimeException) {
            null // Unknown state: the caller performs a normal scan.
        }
    }

    override suspend fun scan(cached: List<CachedTrack>, progress: (ScanProgress) -> Unit): ScanResult = withContext(Dispatchers.IO) {
        val cache = cached.associateBy { it.externalId }
        val result = mutableListOf<SourceTrack>()
        val issues = mutableListOf<ScanIssue>()
        var reused = 0
        val modern = Build.VERSION.SDK_INT >= 30
        val projection = mutableListOf("_id", "title", "artist", "album", "duration", "album_id", "_size", "date_modified", "_display_name", "track", "year", "date_added")
        if (modern) projection += listOf("generation_modified", "album_artist", "disc_number")
        val cursor = context.contentResolver.query(collection, projection.toTypedArray(), "is_music != 0", null, "_id ASC")
            ?: throw IOException("La bibliothèque Android est inaccessible. Réessayez.")
        cursor.use {
            val columns = Columns(it, modern)
            val total = it.count
            var done = 0
            progress(ScanProgress(0, total))
            while (it.moveToNext()) {
                currentCoroutineContext().ensureActive()
                done++
                val id = it.getLong(columns.id).toString()
                val uri = ContentUris.withAppendedId(collection, id.toLong())
                val size = it.getLong(columns.size)
                val modified = it.getLong(columns.modified)
                val generation = if (modern) it.getLong(columns.generation) else 0
                val stamp = "$size:$modified:$generation"
                val old = cache[id]?.takeIf { previous ->
                    previous.contentUri == uri.toString() && previous.scanStamp == stamp && previous.fingerprint.isNotEmpty() && size > 0 && modified > 0
                }
                val hash = try {
                    if (old != null) {
                        reused++
                        old.fingerprint
                    } else {
                        validateAudio(uri)
                        fingerprint(uri)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (denied: SecurityException) {
                    throw denied
                } catch (_: Exception) {
                    issues += ScanIssue(it.getString(columns.displayName) ?: "Fichier audio", "Fichier illisible ou format non reconnu")
                    continue
                } finally {
                    if (old == null || done % 50 == 0 || done == total) progress(ScanProgress(done, total))
                }
                val position = TrackNumbering.decode(it.getInt(columns.track), columns.disc?.let(it::getString))
                result += SourceTrack(
                    externalId = id,
                    contentUri = uri.toString(),
                    title = it.getString(columns.title)?.takeIf(String::isNotBlank) ?: UNKNOWN_TITLE,
                    artist = it.getString(columns.artist).knownOr(UNKNOWN_ARTIST),
                    album = it.getString(columns.album)?.takeIf(String::isNotBlank) ?: UNKNOWN_ALBUM,
                    durationMs = it.getLong(columns.duration).coerceAtLeast(0),
                    artworkUri = ContentUris.withAppendedId(ALBUM_ART, it.getLong(columns.albumId)).toString(),
                    fingerprint = hash,
                    scanStamp = stamp,
                    trackNumber = position.track,
                    discNumber = position.disc,
                    albumArtist = columns.albumArtist?.let(it::getString).knownOr(""),
                    year = it.getInt(columns.year).coerceIn(0, 9999),
                    dateAddedSeconds = it.getLong(columns.dateAdded).coerceAtLeast(0),
                )
            }
        }
        ScanResult(result, issues, reused)
    }

    private class Columns(cursor: Cursor, modern: Boolean) {
        val id = cursor.getColumnIndexOrThrow("_id")
        val title = cursor.getColumnIndexOrThrow("title")
        val artist = cursor.getColumnIndexOrThrow("artist")
        val album = cursor.getColumnIndexOrThrow("album")
        val duration = cursor.getColumnIndexOrThrow("duration")
        val albumId = cursor.getColumnIndexOrThrow("album_id")
        val size = cursor.getColumnIndexOrThrow("_size")
        val modified = cursor.getColumnIndexOrThrow("date_modified")
        val displayName = cursor.getColumnIndexOrThrow("_display_name")
        val track = cursor.getColumnIndexOrThrow("track")
        val year = cursor.getColumnIndexOrThrow("year")
        val dateAdded = cursor.getColumnIndexOrThrow("date_added")
        val generation = if (modern) cursor.getColumnIndexOrThrow("generation_modified") else -1
        val albumArtist = if (modern) cursor.getColumnIndexOrThrow("album_artist") else null
        val disc = if (modern) cursor.getColumnIndexOrThrow("disc_number") else null
    }

    private fun String?.knownOr(fallback: String) = this?.takeUnless { it.isBlank() || it == "<unknown>" } ?: fallback

    private fun validateAudio(uri: Uri) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            require((0 until extractor.trackCount).any { extractor.getTrackFormat(it).getString("mime")?.startsWith("audio/") == true })
        } finally {
            extractor.release()
        }
    }

    private suspend fun fingerprint(uri: Uri): String {
        val digest = MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val size = stream.read(buffer)
                if (size < 0) break
                digest.update(buffer, 0, size)
            }
        } ?: throw IOException("Fichier inaccessible")
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    override suspend fun resolvePlayback(externalId: String) =
        PlaybackResource(ContentUris.withAppendedId(collection, externalId.toLong()).toString())

    private companion object {
        val ALBUM_ART: Uri = "content://media/external/audio/albumart".toUri()
    }
}
