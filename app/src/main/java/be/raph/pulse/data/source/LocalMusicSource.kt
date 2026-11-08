package be.raph.pulse.data.source

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import be.raph.pulse.core.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest

class LocalMusicSource(private val context: Context) : MusicSource {
    override val sourceId = "local:mediastore"
    override suspend fun scan(): List<SourceTrack> = withContext(Dispatchers.IO) {
        val result = mutableListOf<SourceTrack>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf("_id", "title", "artist", "album", "duration", "album_id")
        val cursor = context.contentResolver.query(collection, projection, "is_music != 0", null, "_id ASC")
            ?: throw IOException("La bibliothèque Android est inaccessible. Réessayez.")
        cursor.use {
            while (it.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val id = it.getLong(0)
                val uri = ContentUris.withAppendedId(collection, id)
                // A full content hash prevents reused MediaStore IDs from inheriting favorites.
                val fingerprint = try { fingerprint(uri) } catch (_: FileNotFoundException) { continue }
                catch (_: IOException) { continue }
                result += SourceTrack(
                    externalId = id.toString(), contentUri = uri.toString(),
                    title = it.getString(1)?.takeIf(String::isNotBlank) ?: "Titre inconnu",
                    artist = it.getString(2)?.takeUnless { value -> value.isBlank() || value == "<unknown>" } ?: "Artiste inconnu",
                    album = it.getString(3)?.takeIf(String::isNotBlank) ?: "Album inconnu",
                    durationMs = it.getLong(4).coerceAtLeast(0),
                    artworkUri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), it.getLong(5)).toString(),
                    fingerprint = fingerprint,
                )
            }
        }
        result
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
        } ?: throw FileNotFoundException()
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    override suspend fun resolvePlayback(externalId: String) = PlaybackResource(
        ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, externalId.toLong()).toString()
    )
}
