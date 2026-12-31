package io.github.glacier_jellyfin.androidtv.requests

import androidx.compose.ui.state.ToggleableState
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrMediaRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrMediaType
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestState
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestStatus
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrSeason
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrStatus
import io.github.glacier_jellyfin.androidtv.navigation.SeerrRoute
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RequestLogicTest {

    private fun request(
        id: Int,
        state: SeerrRequestState = SeerrRequestState.Pending,
        type: SeerrMediaType = SeerrMediaType.Movie,
        seasons: List<Int> = emptyList(),
        canRemove: Boolean = true,
    ) = SeerrRequest(
        id = id,
        tmdbId = 7,
        type = type,
        title = "Title",
        year = 2020,
        posterUrl = null,
        createdAt = null,
        state = state,
        canRemove = canRemove,
        seasons = seasons,
    )

    @Test
    fun `failed and partly available requests are open ones`() {
        val all = SeerrRequestState.entries.mapIndexed { index, state -> request(index, state) }

        val groups = requestGroups(all)

        assertEquals(RequestGroup.entries, groups.map { it.first })
        assertEquals(
            listOf(
                listOf(
                    SeerrRequestState.Pending,
                    SeerrRequestState.Processing,
                    SeerrRequestState.PartlyAvailable,
                    SeerrRequestState.Failed,
                ),
                listOf(SeerrRequestState.Available),
                listOf(SeerrRequestState.Declined),
            ),
            groups.map { group -> group.second.map { it.state } },
        )
    }

    @Test
    fun `empty groups keep their place`() {
        assertEquals(3, requestGroups(emptyList()).size)
    }

    @Test
    fun `a card names one season, counts several and falls back to show`() {
        fun show(vararg seasons: Int) = requestKind(request(1, type = SeerrMediaType.Tv, seasons = seasons.toList()))

        assertEquals(RequestKind.Movie, requestKind(request(1)))
        assertEquals(RequestKind.Season(3), show(3))
        assertEquals(RequestKind.Seasons(2), show(1, 2))
        assertEquals(RequestKind.Show, show())
    }

    @Test
    fun `without a library item a request opens its Seerr page`() {
        val route = requestRoute(request(1, SeerrRequestState.Available))

        assertEquals(SeerrRoute(SeerrMediaType.Movie.name, 7), route)
    }

    @Test
    fun `only waiting requests of this title can be withdrawn`() {
        val all = listOf(
            request(1),
            request(2, SeerrRequestState.Available),
            request(3, canRemove = false),
            request(4, type = SeerrMediaType.Tv),
        )

        val own = ownRequests(all, SeerrMediaType.Movie, 7)

        assertEquals(listOf(1, 3), own.shown.map { it.id })
        assertEquals(listOf(1), own.removable.map { it.id })
    }

    @Test
    fun `a declined request shows only when it is the newest and nothing waits`() {
        val declined = request(2, SeerrRequestState.Declined)

        assertEquals(listOf(declined), ownRequests(listOf(declined), SeerrMediaType.Movie, 7).shown)
        assertEquals(emptyList<Int>(), ownRequests(listOf(declined), SeerrMediaType.Movie, 7).removable)
        val later = listOf(request(3, SeerrRequestState.Available), declined)
        assertEquals(emptyList<SeerrRequest>(), ownRequests(later, SeerrMediaType.Movie, 7).shown)
    }

    @Test
    fun `a running download is mentioned once the request was approved`() {
        assertEquals(
            listOf(SeerrRequestState.Processing, SeerrRequestState.PartlyAvailable),
            SeerrRequestState.entries.filter(::downloadMayRun),
        )
    }

    @Test
    fun `sentences join with a space except after a Chinese full stop`() {
        assertEquals("One. Two.", joinSentences("One.", "Two."))
        assertEquals("一。二。", joinSentences("一。", "二。"))
    }

    @Test
    fun `a card that stays in its row needs no focus move`() {
        assertNull(focusMove(2, listOf(listOf(1, 2)), listOf(listOf(2))))
        assertNull(focusMove(9, listOf(listOf(1)), listOf(listOf(1))))
    }

    @Test
    fun `a removed card hands over to its neighbour in the row`() {
        val before = listOf(listOf(1, 2, 3))

        assertEquals(3, focusMove(2, before, listOf(listOf(1, 3)))?.target)
        assertEquals(2, focusMove(3, before, listOf(listOf(1, 2)))?.target)
    }

    @Test
    fun `an emptied row hands over to the next row, else the one above`() {
        val before = listOf(listOf(1), listOf(2), listOf(3))

        assertEquals(3, focusMove(2, before, listOf(listOf(1), emptyList(), listOf(3)))?.target)
        assertEquals(2, focusMove(3, before, listOf(listOf(1), listOf(2), emptyList()))?.target)
        val none = focusMove(1, listOf(listOf(1)), listOf(emptyList()))
        assertNotNull(none)
        assertNull(none?.target)
    }

    @Test
    fun `two moves in a row to the same card are two moves`() {
        val first = focusMove(2, listOf(listOf(1, 2, 3)), listOf(listOf(1, 3)))
        val second = focusMove(1, listOf(listOf(1, 3)), listOf(listOf(3)))

        assertEquals(first?.target, second?.target)
        assertNotEquals(first, second)
    }

    @Test
    fun `a card that moved to another row is followed`() {
        assertEquals(1, focusMove(1, listOf(listOf(1), emptyList()), listOf(emptyList(), listOf(1)))?.target)
    }

    private val asked = Instant.parse("2026-12-26T10:00:00Z")

    private fun season(status: SeerrStatus = SeerrStatus.Pending, requested: Boolean = true) =
        SeerrSeason(number = 2, episodeCount = 8, status = status, requested = requested)

    private fun own(
        id: Int,
        state: SeerrRequestState,
        vararg seasons: Int,
    ) = request(id, state, SeerrMediaType.Tv, seasons.toList()).copy(createdAt = asked.plusSeconds(id.toLong()))

    @Test
    fun `a season shows where the own request for it stands`() {
        val expected = mapOf(
            SeerrRequestState.Pending to TileStatus.Waiting,
            SeerrRequestState.Processing to TileStatus.Approved,
            SeerrRequestState.PartlyAvailable to TileStatus.Approved,
            SeerrRequestState.Failed to TileStatus.Failed,
        )

        expected.forEach { (state, status) ->
            val tile = seasonTile(season(), listOf(own(1, state, 1, 2)), selected = false)

            assertEquals(SeasonTile(status, asked.plusSeconds(1)), tile)
        }
    }

    @Test
    fun `a season someone else asked for has no date`() {
        val others = listOf(own(1, SeerrRequestState.Pending, 1))

        assertEquals(SeasonTile(TileStatus.Requested), seasonTile(season(SeerrStatus.Unknown), others, false))
        assertEquals(SeasonTile(TileStatus.Processing), seasonTile(season(SeerrStatus.Processing), others, false))
        assertEquals(SeasonTile(TileStatus.Blocked), seasonTile(season(SeerrStatus.Blocklisted), others, false))
    }

    @Test
    fun `a declined season can be picked again and says so`() {
        val declined = listOf(own(1, SeerrRequestState.Declined, 2))
        val free = season(SeerrStatus.Unknown, requested = false)

        assertEquals(SeasonTile(TileStatus.Unselected, declined = true), seasonTile(free, declined, false))
        assertEquals(SeasonTile(TileStatus.Selected, declined = true), seasonTile(free, declined, true))
        assertEquals(SeasonTile(TileStatus.Unselected), seasonTile(free, emptyList(), false))
    }

    @Test
    fun `an available season is available whatever its request says`() {
        val tile = seasonTile(
            season(SeerrStatus.Available, requested = false),
            listOf(own(1, SeerrRequestState.PartlyAvailable, 2)),
            selected = false,
        )

        assertEquals(SeasonTile(TileStatus.Available, asked.plusSeconds(1)), tile)
    }

    @Test
    fun `of two requests for a season the newest counts`() {
        val both = listOf(own(2, SeerrRequestState.Pending, 2), own(1, SeerrRequestState.Failed, 2))

        assertEquals(SeasonTile(TileStatus.Waiting, asked.plusSeconds(2)), seasonTile(season(), both, false))
    }

    @Test
    fun `closed requests get their seasons from the title`() {
        val requests = listOf(SeerrMediaRequest(1, SeerrRequestStatus.Declined, null, listOf(2)))

        val filled = listOf(own(1, SeerrRequestState.Declined)).withSeasonsFrom(requests)

        assertEquals(listOf(2), filled.single().seasons)
    }

    @Test
    fun `a single tile stands for a request no season tile shows`() {
        val movie = request(1)
        val listed = own(2, SeerrRequestState.Pending, 2)
        val unknown = own(3, SeerrRequestState.Pending)

        assertEquals(movie, singleRequest(listOf(movie), listOf(movie), emptyList()))
        assertNull(singleRequest(listOf(listed), listOf(listed), listOf(1, 2)))
        assertEquals(unknown, singleRequest(listOf(listed, unknown), listOf(listed, unknown), listOf(1, 2)))
    }

    private fun seasons(vararg open: Boolean) = open.mapIndexed { index, requestable ->
        SeerrSeason(index + 1, episodeCount = 8, status = SeerrStatus.Unknown, requested = !requestable)
    }

    @Test
    fun `the switch for all seasons needs two open ones`() {
        assertEquals(true, offersAllSeasons(seasons(true, true)))
        assertEquals(false, offersAllSeasons(seasons(false, true)))
        assertEquals(false, offersAllSeasons(emptyList()))
    }

    @Test
    fun `the switch shows all, some or none of the open seasons picked`() {
        val seasons = seasons(false, true, true)

        assertEquals(ToggleableState.On, allSeasonsState(seasons, setOf(2, 3)))
        assertEquals(ToggleableState.Indeterminate, allSeasonsState(seasons, setOf(3)))
        assertEquals(ToggleableState.Off, allSeasonsState(seasons, emptySet()))
    }

    @Test
    fun `the switch picks all open seasons, and none when all were picked`() {
        val seasons = seasons(false, true, true)

        assertEquals(setOf(2, 3), toggledSeasons(seasons, emptySet()))
        assertEquals(setOf(2, 3), toggledSeasons(seasons, setOf(2)))
        assertEquals(emptySet<Int>(), toggledSeasons(seasons, setOf(2, 3)))
    }

    @Test
    fun `the button names all or the remaining seasons only when all open ones are picked`() {
        assertEquals(RequestLabel.AllSeasons, requestLabel(seasons(true, true), setOf(1, 2)))
        assertEquals(RequestLabel.RemainingSeasons, requestLabel(seasons(false, true, true), setOf(2, 3)))
        assertEquals(RequestLabel.Count, requestLabel(seasons(true, true), setOf(1)))
        assertEquals(RequestLabel.Count, requestLabel(seasons(true, true), emptySet()))
        assertEquals(RequestLabel.Count, requestLabel(seasons(false, true), setOf(2)))
    }
}
