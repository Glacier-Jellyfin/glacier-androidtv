package io.github.glacier_jellyfin.androidtv.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LostFocusTest {
    private val songs = listOf("s1", "s2", "s3")
    private val videos = listOf("v1", "v2", "v3")

    private fun afterRemoving(
        held: String,
        songsAfter: List<String> = songs - held,
        videosAfter: List<String> = videos - held,
    ) = lostFocus(held, songs, songsAfter, videos, videosAfter)

    @Test
    fun takesTheSongAtTheSamePlace() {
        assertEquals(LostFocus("s3"), afterRemoving("s2"))
    }

    @Test
    fun staysAmongTheSongsPastTheEnd() {
        assertEquals(LostFocus("s2"), afterRemoving("s3"))
    }

    @Test
    fun goesToTheFirstVideoWithoutSongs() {
        assertEquals(LostFocus("v1"), afterRemoving("s3", songsAfter = emptyList()))
    }

    @Test
    fun takesTheVideoAtTheSamePlace() {
        assertEquals(LostFocus("v2"), afterRemoving("v1"))
    }

    @Test
    fun staysAmongTheVideosPastTheEnd() {
        assertEquals(LostFocus("v2"), afterRemoving("v3"))
    }

    @Test
    fun goesToTheLastSongWithoutVideos() {
        assertEquals(LostFocus("s3"), afterRemoving("v1", videosAfter = emptyList()))
    }

    @Test
    fun goesToPlayInAnEmptyPlaylist() {
        assertEquals(LostFocus(null), afterRemoving("s1", songsAfter = emptyList(), videosAfter = emptyList()))
        assertEquals(LostFocus(null), afterRemoving("v1", songsAfter = emptyList(), videosAfter = emptyList()))
    }

    @Test
    fun leavesTheFocusWhileTheEntryIsThere() {
        assertNull(lostFocus("s2", songs, songs - "s1", videos, videos))
        assertNull(lostFocus("v2", songs, songs, videos, videos - "v1"))
    }

    @Test
    fun leavesTheFocusOnWhatWasNeverAnEntry() {
        assertNull(afterRemoving("more"))
    }
}
