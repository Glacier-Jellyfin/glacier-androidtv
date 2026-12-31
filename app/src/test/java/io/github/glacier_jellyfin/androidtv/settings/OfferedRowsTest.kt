package io.github.glacier_jellyfin.androidtv.settings

import io.github.glacier_jellyfin.androidtv.core.data.settings.Choice
import io.github.glacier_jellyfin.androidtv.core.data.settings.FavoriteRow
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeRow
import org.junit.Assert.assertEquals
import org.junit.Test

class OfferedRowsTest {

    private val music = setOf(HomeRow.RecentAlbums, HomeRow.FavoriteSongs)
    private val liveTv = setOf(HomeRow.LiveTvOnNow, HomeRow.LiveTvChannels, HomeRow.Recordings)
    private val activity = setOf(HomeRow.Activity)
    private val always = setOf(HomeRow.ContinueWatching, HomeRow.Favorites, HomeRow.Latest, HomeRow.Libraries)

    private fun offered(
        hasMusic: Boolean = false,
        hasLiveTv: Boolean = false,
        activityAvailable: Boolean = false,
        requestsAvailable: Boolean = false,
    ) = HomeRow.entries.filter { it.offered(hasMusic, hasLiveTv, activityAvailable, requestsAvailable) }.toSet()

    @Test
    fun `a server with video only offers the rows that need nothing`() {
        assertEquals(always, offered())
    }

    @Test
    fun `the music rows need a music library`() {
        assertEquals(always + music, offered(hasMusic = true))
    }

    @Test
    fun `the live rows and the recordings need Live TV`() {
        assertEquals(always + liveTv, offered(hasLiveTv = true))
    }

    @Test
    fun `the activity row needs the activity feed`() {
        assertEquals(always + activity, offered(activityAvailable = true))
    }

    @Test
    fun `the requests row needs the requests gate`() {
        assertEquals(always + HomeRow.Requests, offered(requestsAvailable = true))
    }

    @Test
    fun `every home row is offered where the server has everything`() {
        val all = offered(hasMusic = true, hasLiveTv = true, activityAvailable = true, requestsAvailable = true)
        assertEquals(HomeRow.entries.toSet(), all)
    }

    @Test
    fun `the favourite recordings need Live TV`() {
        val rows = FavoriteRow.entries.map { Choice(it.name) }

        assertEquals(rows, rows.filter { it.offered(hasLiveTv = true) })
        assertEquals(
            rows.filter { it.id != FavoriteRow.Recordings.name },
            rows.filter { it.offered(hasLiveTv = false) },
        )
    }
}
