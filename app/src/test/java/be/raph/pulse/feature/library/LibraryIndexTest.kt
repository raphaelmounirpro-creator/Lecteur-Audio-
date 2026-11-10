package be.raph.pulse.feature.library

import be.raph.pulse.data.database.Track
import org.junit.Assert.*
import org.junit.Test

class LibraryIndexTest {
    private fun track(
        id: String, title: String = id, album: String = "Album", artist: String = "Artiste", albumArtist: String = "",
        disc: Int = 0, number: Int = 0, available: Boolean = true, added: Long = 0, artwork: String? = "art:$album", year: Int = 0,
    ) = Track(id, "local", id, "content://$id", title, artist, album, 180_000, artwork, "hash-$id", available, "", number, disc, albumArtist, year, added)

    @Test fun compilationWithAlbumArtistStaysOneAlbum() {
        val index = LibraryIndex.build(listOf(
            track("a", artist = "Un", album = "Été", albumArtist = "Artistes variés", artwork = "art:1"),
            track("b", artist = "Deux", album = "Été", albumArtist = "Artistes variés", artwork = "art:2"),
        ))
        val album = index.albums.single()
        assertEquals("Artistes variés", album.artist)
        assertEquals(2, album.tracks.size)
    }

    @Test fun albumWithoutAlbumArtistAndSeveralArtistsIsLabelledVarious() {
        val album = LibraryIndex.build(listOf(track("a", artist = "Un"), track("b", artist = "Deux"))).albums.single()
        assertEquals(LibraryIndex.VARIOUS_ARTISTS, album.artist)
    }

    @Test fun doubleAlbumPlaysInDiscAndTrackOrder() {
        val index = LibraryIndex.build(listOf(
            track("d2t1", title = "A", disc = 2, number = 1),
            track("d1t2", title = "B", disc = 1, number = 2),
            track("bonus", title = "C", disc = 1, number = 0),
            track("d1t1", title = "Z", disc = 1, number = 1),
        ))
        assertEquals(listOf("d1t1", "d1t2", "bonus", "d2t1"), index.albums.single().tracks.map { it.trackId })
    }

    @Test fun unavailableTracksAreSeparatedFromCollections() {
        val index = LibraryIndex.build(listOf(track("present"), track("ghost", album = "Perdu", available = false)))
        assertEquals(listOf("present"), index.available.map { it.trackId })
        assertEquals(listOf("ghost"), index.unavailable.map { it.trackId })
        assertEquals(listOf("Album"), index.albums.map { it.title })
        assertTrue(index.artists.single().tracks.all { it.available })
    }

    @Test fun titlesSortWithFrenchAccents() {
        val index = LibraryIndex.build(listOf(track("z", title = "Zèbre"), track("e", title = "École"), track("a", title = "avion")))
        assertEquals(listOf("avion", "École", "Zèbre"), index.available.map { it.title })
    }

    @Test fun recentlyAddedUsesRealDatesOnly() {
        val index = LibraryIndex.build(listOf(track("old", added = 10), track("new", added = 20), track("unknown", added = 0)))
        assertEquals(listOf("new", "old"), index.recentlyAdded.map { it.trackId })
        assertTrue(LibraryIndex.build(listOf(track("unknown"))).recentlyAdded.isEmpty())
    }

    @Test fun albumYearAndLookups() {
        val index = LibraryIndex.build(listOf(track("a", year = 1999), track("b", year = 0)))
        val album = index.albums.single()
        assertEquals(1999, album.year)
        assertSame(album, index.album(album.key))
        assertNull(index.album("missing"))
        assertEquals("Artiste", index.artist("Artiste")?.name)
    }
}
