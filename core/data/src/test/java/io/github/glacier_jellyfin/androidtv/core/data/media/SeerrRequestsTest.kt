package io.github.glacier_jellyfin.androidtv.core.data.media

import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SeerrRequestsTest {

    private fun request(id: Int, state: SeerrRequestState) = SeerrRequest(
        id = id,
        tmdbId = id,
        type = SeerrMediaType.Movie,
        title = "Title $id",
        year = null,
        posterUrl = null,
        createdAt = null,
        state = state,
        canRemove = false,
    )

    @Test
    fun `reads a full row`() {
        val row = parseRequests(
            """{"requests":[{"id":7,"type":"tv","title":"Show","year":2024,"posterUrl":"https://image/p.jpg",
            "tmdbId":42,"mediaStatus":"Partially Available","requestStatus":2,"is4k":false,
            "createdAt":"2026-05-01T10:00:00.0000000Z","jellyfinMediaId":"0123abcd456789ef0123456789abcdef",
            "canRemove":true,"requestedBy":"me"}],"totalPages":1,"totalResults":1}""",
        ).single()
        assertEquals(
            SeerrRequest(
                id = 7,
                tmdbId = 42,
                type = SeerrMediaType.Tv,
                title = "Show",
                year = 2024,
                posterUrl = "https://image/p.jpg",
                createdAt = Instant.parse("2026-05-01T10:00:00Z"),
                state = SeerrRequestState.PartlyAvailable,
                canRemove = true,
                jellyfinId = UUID.fromString("0123abcd-4567-89ef-0123-456789abcdef"),
            ),
            row,
        )
    }

    @Test
    fun `missing and null fields have safe values`() {
        val row = parseRequests(
            """{"requests":[{"id":1,"type":"movie","title":"Movie","tmdbId":2,"posterUrl":null}]}""",
        ).single()
        assertFalse(row.canRemove)
        assertNull(row.posterUrl)
        assertNull(row.createdAt)
        assertNull(row.jellyfinId)
        assertEquals(SeerrRequestState.Pending, row.state)
    }

    @Test
    fun `rows without a title to name are left out`() {
        val rows = parseRequests(
            """{"requests":[{"id":1,"type":"movie","title":"A"},{"id":2,"type":"music","title":"B","tmdbId":3}]}""",
        )
        assertEquals(emptyList<SeerrRequest>(), rows)
    }

    @Test
    fun `newest requests come first and unknown dates last`() {
        fun row(id: Int, createdAt: String?) =
            """{"id":$id,"type":"movie","title":"T","tmdbId":$id,"createdAt":${createdAt?.let { "\"$it\"" }}}"""
        val rows = parseRequests(
            """{"requests":[${row(1, "2026-01-01T00:00:00Z")},${row(2, null)},
            ${row(3, "2026-03-01T00:00:00+00:00")},${row(4, "2026-02-01T00:00:00")}]}""",
        )
        assertEquals(listOf(3, 4, 1, 2), rows.map { it.id })
    }

    @Test
    fun `states follow the request and the media status`() {
        val cases = listOf(
            Triple(3, "Available", SeerrRequestState.Declined),
            Triple(2, "Available", SeerrRequestState.Available),
            Triple(5, "Completed", SeerrRequestState.Available),
            Triple(5, "Partially Available", SeerrRequestState.Available),
            Triple(4, "Partially Available", SeerrRequestState.Failed),
            Triple(2, "Partially Available", SeerrRequestState.PartlyAvailable),
            Triple(1, "Partially Available", SeerrRequestState.PartlyAvailable),
            Triple(2, "Approved", SeerrRequestState.Processing),
            Triple(1, "Processing", SeerrRequestState.Processing),
            Triple(1, "Pending", SeerrRequestState.Pending),
            Triple(1, "Unknown", SeerrRequestState.Pending),
            Triple(2, "Deleted", SeerrRequestState.Declined),
            Triple(5, "Deleted", SeerrRequestState.Declined),
            Triple(2, "Blocklisted", SeerrRequestState.Declined),
            Triple(1, "Deleted", SeerrRequestState.Pending),
        )
        cases.forEach { (status, media, state) ->
            assertEquals("$status $media", state, requestState(status, media))
        }
    }

    @Test
    fun `failed and partly available requests are still open`() {
        val requests = SeerrRequestState.entries.mapIndexed { index, state -> request(index, state) }
        val open = listOf(
            SeerrRequestState.Pending,
            SeerrRequestState.Processing,
            SeerrRequestState.PartlyAvailable,
            SeerrRequestState.Failed,
        )
        assertEquals(open, requests.openRequests().map { it.state })
    }

    @Test
    fun `only requests waiting for approval are pending, in their order`() {
        val all = SeerrRequestState.entries.mapIndexed { index, state -> request(index, state) }
        val requests = listOf(request(10, SeerrRequestState.Pending)) + all
        assertEquals(listOf(10, 0), requests.pendingRequests().map { it.id })
    }
}
