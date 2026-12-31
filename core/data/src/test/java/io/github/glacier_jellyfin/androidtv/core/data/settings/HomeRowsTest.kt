package io.github.glacier_jellyfin.androidtv.core.data.settings

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRowsTest {

    private val libraries = listOf("movies", "shows")

    private fun HomeSettings.order(libraries: List<String> = this@HomeRowsTest.libraries) = homeRows(libraries)
        .map { it.id }

    @Test
    fun `new in is one row per library, at the place of the general entry`() {
        assertEquals(
            listOf(
                "ContinueWatching",
                "Favorites",
                "Activity",
                "Requests",
                "Latest:movies",
                "Latest:shows",
                "RecentAlbums",
                "FavoriteSongs",
                "Libraries",
                "LiveTvOnNow",
                "LiveTvChannels",
                "Recordings",
            ),
            HomeSettings().order(),
        )
    }

    @Test
    fun `rows the saved list does not know come last`() {
        val settings = HomeSettings(
            rows = listOf(HomeRowChoice(HomeRow.Libraries), HomeRowChoice(HomeRow.Favorites, shown = false)),
        )
        assertEquals(
            listOf(
                "Libraries",
                "Favorites",
                "ContinueWatching",
                "Activity",
                "Requests",
                "Latest:movies",
                "Latest:shows",
                "RecentAlbums",
                "FavoriteSongs",
                "LiveTvOnNow",
                "LiveTvChannels",
                "Recordings",
            ),
            settings.order(),
        )
        assertFalse(settings.homeRows(libraries).first { it.row == HomeRow.Favorites }.shown)
    }

    @Test
    fun `moving swaps with the neighbour and stops at the ends`() {
        val settings = HomeSettings()
        assertEquals(
            listOf(
                "ContinueWatching",
                "Favorites",
                "Activity",
                "Requests",
                "Latest:shows",
                "Latest:movies",
                "RecentAlbums",
                "FavoriteSongs",
                "Libraries",
                "LiveTvOnNow",
                "LiveTvChannels",
                "Recordings",
            ),
            settings.withRowMoved("Latest:shows", -1, libraries).order(),
        )
        assertEquals(settings.order(), settings.withRowMoved("ContinueWatching", -1, libraries).order())
        assertEquals(settings.order(), settings.withRowMoved("Recordings", 1, libraries).order())
    }

    @Test
    fun `moving skips rows hidden in the settings`() {
        val noMusic = { choice: HomeRowChoice ->
            choice.row != HomeRow.RecentAlbums &&
                choice.row != HomeRow.FavoriteSongs
        }
        assertEquals(
            listOf(
                "ContinueWatching",
                "Favorites",
                "Activity",
                "Requests",
                "Latest:movies",
                "Libraries",
                "RecentAlbums",
                "FavoriteSongs",
                "Latest:shows",
                "LiveTvOnNow",
                "LiveTvChannels",
                "Recordings",
            ),
            HomeSettings().withRowMoved("Libraries", -1, libraries, noMusic).order(),
        )
    }

    @Test
    fun `a library added later joins the other new in rows`() {
        val moved = HomeSettings().withRowMoved("Latest:shows", -1, libraries)
            .withRowShown("Latest:movies", false, libraries)
        val withMusic = moved.homeRows(libraries + "music")
        assertEquals(
            listOf(
                "ContinueWatching",
                "Favorites",
                "Activity",
                "Requests",
                "Latest:shows",
                "Latest:movies",
                "Latest:music",
                "RecentAlbums",
                "FavoriteSongs",
                "Libraries",
                "LiveTvOnNow",
                "LiveTvChannels",
                "Recordings",
            ),
            withMusic.map { it.id },
        )
        assertFalse(withMusic.first { it.id == "Latest:movies" }.shown)
    }

    @Test
    fun `a row of a later version is dropped`() = runTest {
        // Settings written by a newer version with a row this one does not know.
        val newer = """{"profiles":{"s|u":{"home":{"rows":[{"row":"Future"},{"row":"Libraries","shown":false}]}}}}"""
        val home = SettingsSerializer.readFrom(ByteArrayInputStream(newer.toByteArray())).profiles.values.single().home
        val rows = home.homeRows(libraries)
        assertEquals("Libraries", rows.first().id)
        assertFalse(rows.first().shown)
        assertEquals(HomeRow.entries.size - 1 + libraries.size, rows.size)
    }

    @Test
    fun `library cards keep the order picked and add new libraries last`() {
        val cards = emptyList<Choice>()
            .withMoved("shows", -1, libraries)
            .withShown("movies", false, libraries)
        val arranged = cards.arranged(libraries + "music")
        assertEquals(listOf("shows", "movies", "music"), arranged.map { it.id })
        assertFalse(arranged[1].shown)
        // A library gone from the server is left out.
        assertEquals(listOf("shows"), cards.arranged(listOf("shows")).map { it.id })
    }

    @Test
    fun `rows saved before the recordings row existed get it last, shown`() = runTest {
        val old = """{"profiles":{"s|u":{"home":{"rows":[
            {"row":"Libraries"},{"row":"ContinueWatching"},{"row":"LiveTvOnNow"},{"row":"LiveTvChannels"}
        ]}}}}"""
        val home = SettingsSerializer.readFrom(ByteArrayInputStream(old.toByteArray())).profiles.values.single().home
        val rows = home.homeRows(libraries)
        assertEquals("Recordings", rows.last().id)
        assertEquals(true, rows.last().shown)
        assertEquals(
            listOf("Libraries", "ContinueWatching", "LiveTvOnNow", "LiveTvChannels"),
            rows.map { it.id }.take(4),
        )
    }

    @Test
    fun `rows saved before the activity row existed get it after the favorites, shown`() = runTest {
        val old = """{"profiles":{"s|u":{"home":{"rows":[
            {"row":"Libraries"},{"row":"ContinueWatching"},{"row":"Favorites"}
        ]}}}}"""
        val home = SettingsSerializer.readFrom(ByteArrayInputStream(old.toByteArray())).profiles.values.single().home
        val rows = home.homeRows(libraries)
        assertEquals(listOf("Libraries", "ContinueWatching", "Favorites", "Activity"), rows.map { it.id }.take(4))
        assertEquals(true, rows[3].shown)
    }

    @Test
    fun `the requests row is off until picked`() {
        assertEquals(
            listOf(HomeRow.Requests),
            HomeSettings().homeRows(libraries).filterNot { it.shown }.map { it.row },
        )
    }

    @Test
    fun `rows saved before the requests row existed get it switched off`() = runTest {
        val old = """{"profiles":{"s|u":{"home":{"rows":[
            {"row":"Libraries"},{"row":"ContinueWatching"},{"row":"Favorites"},{"row":"Activity","shown":false}
        ]}}}}"""
        val home = SettingsSerializer.readFrom(ByteArrayInputStream(old.toByteArray())).profiles.values.single().home
        val rows = home.homeRows(libraries)
        assertFalse(rows.first { it.row == HomeRow.Requests }.shown)
        assertEquals(listOf("Libraries", "ContinueWatching", "Favorites", "Activity"), rows.map { it.id }.take(4))
    }

    @Test
    fun `a requests row switched on stays on`() = runTest {
        val settings = HomeSettings().withRowShown("Requests", true, libraries)
        val out = ByteArrayOutputStream()
        SettingsSerializer.writeTo(SettingsState(mapOf("s/u" to ProfileSettings(home = settings))), out)
        val home = SettingsSerializer.readFrom(ByteArrayInputStream(out.toByteArray())).profiles.getValue("s/u").home
        assertTrue(home.homeRows(libraries).first { it.row == HomeRow.Requests }.shown)
    }
}
