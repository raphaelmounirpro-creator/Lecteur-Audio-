package be.raph.pulse.data.source

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import be.raph.pulse.core.model.*
import kotlinx.coroutines.*
import java.io.IOException
import java.security.MessageDigest

class LocalMusicSource(private val context: Context) : MusicSource {
    override val sourceId = "local:mediastore"
    override suspend fun scan(): List<SourceTrack> = scan(emptyList()).tracks
    override suspend fun scan(cached: List<CachedTrack>): ScanResult = withContext(Dispatchers.IO) {
        val cache = cached.associateBy { it.externalId }
        val result = mutableListOf<SourceTrack>()
        val issues = mutableListOf<ScanIssue>()
        var reused = 0
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = mutableListOf("_id", "title", "artist", "album", "duration", "album_id", "_size", "date_modified", "_display_name")
        if (Build.VERSION.SDK_INT >= 30) projection += "generation_modified"
        val cursor = context.contentResolver.query(collection, projection.toTypedArray(), "is_music != 0", null, "_id ASC")
            ?: throw IOException("La bibliothèque Android est inaccessible. Réessayez.")
        cursor.use {
            while (it.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val id = it.getLong(0).toString()
                val uri = ContentUris.withAppendedId(collection, id.toLong())
                val stamp = "${it.getLong(6)}:${it.getLong(7)}:${if (Build.VERSION.SDK_INT >= 30) it.getLong(9) else 0}"
                val old = cache[id]?.takeIf { previous -> previous.contentUri == uri.toString() && previous.scanStamp == stamp && previous.fingerprint.isNotEmpty() && it.getLong(6) > 0 && it.getLong(7) > 0 }
                val hash = try {
                    if (old != null) { reused++; old.fingerprint }
                    else { validateAudio(uri); fingerprint(uri) }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (denied: SecurityException) { throw denied }
                catch (_: Exception) {
                    issues += ScanIssue(it.getString(8) ?: "Fichier audio", "Fichier illisible ou format non reconnu")
                    continue
                }
                result += SourceTrack(id, uri.toString(),
                    it.getString(1)?.takeIf(String::isNotBlank) ?: "Titre inconnu",
                    it.getString(2)?.takeUnless { value -> value.isBlank() || value == "<unknown>" } ?: "Artiste inconnu",
                    it.getString(3)?.takeIf(String::isNotBlank) ?: "Album inconnu",
                    it.getLong(4).coerceAtLeast(0),
                    ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), it.getLong(5)).toString(), hash, stamp)
            }
        }
        ScanResult(result, issues, reused)
    }
    private fun validateAudio(uri: Uri) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            require((0 until extractor.trackCount).any { extractor.getTrackFormat(it).getString("mime")?.startsWith("audio/") == true })
        } finally { extractor.release() }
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
    override suspend fun resolvePlayback(externalId: String) = PlaybackResource(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, externalId.toLong()).toString())
}