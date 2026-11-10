package be.raph.pulse.feature.library

import be.raph.pulse.data.database.Track
import java.text.Collator
import java.util.Locale

data class AlbumGroup(val key: String, val title: String, val artist: String, val year: Int, val tracks: List<Track>) {
    val cover: Track get() = tracks.first()
}

data class ArtistGroup(val name: String, val tracks: List<Track>)

/** Library views derived once per database change, off the main thread, instead of on every recomposition. */
data class LibraryIndex(
    val available: List<Track> = emptyList(),
    val unavailable: List<Track> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val recentlyAdded: List<Track> = emptyList(),
) {
    fun album(key: String?) = albums.firstOrNull { it.key == key }
    fun artist(name: String?) = artists.firstOrNull { it.name == name }

    companion object {
        const val VARIOUS_ARTISTS = "Artistes variés"

        /** Disc, then numbered tracks in order, then unnumbered tracks by title. */
        val albumOrder: Comparator<Track> = compareBy<Track>({ it.discNumber }, { it.trackNumber == 0 }, { it.trackNumber }, { it.title.lowercase(Locale.ROOT) })

        /** An album artist keeps a compilation together; otherwise the MediaStore album (via its artwork URI) is used. */
        fun albumKey(track: Track) = "${track.sourceId}:${track.albumArtist.ifBlank { track.artworkUri ?: track.artist }}:${track.album}"

        fun build(tracks: List<Track>): LibraryIndex {
            val collator = Collator.getInstance(Locale.FRENCH).apply { strength = Collator.PRIMARY }
            val available = tracks.filter { it.available }.sortedWith { a, b -> collator.compare(a.title, b.title) }
            val albums = available.groupBy(::albumKey).map { (key, values) ->
                val sorted = values.sortedWith(albumOrder)
                val artists = sorted.map { it.artist }.distinct()
                AlbumGroup(
                    key = key,
                    title = sorted.first().album,
                    artist = sorted.first().albumArtist.ifBlank { artists.singleOrNull() ?: VARIOUS_ARTISTS },
                    year = sorted.maxOf { it.year },
                    tracks = sorted,
                )
            }.sortedWith { a, b -> collator.compare(a.title, b.title).takeIf { it != 0 } ?: collator.compare(a.artist, b.artist) }
            val artists = available.groupBy { it.artist }.map { (name, values) ->
                ArtistGroup(name, values.sortedWith { a, b -> collator.compare(a.album, b.album).takeIf { it != 0 } ?: albumOrder.compare(a, b) })
            }.sortedWith { a, b -> collator.compare(a.name, b.name) }
            val recentlyAdded = available.filter { it.dateAdded > 0 }.sortedByDescending { it.dateAdded }.take(20)
            return LibraryIndex(available, tracks.filter { !it.available }, albums, artists, recentlyAdded)
        }
    }
}
