package io.github.glacier_jellyfin.androidtv.requests

import androidx.annotation.StringRes
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrMediaType
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestState
import io.github.glacier_jellyfin.androidtv.core.data.media.openRequests
import io.github.glacier_jellyfin.androidtv.navigation.SeerrRoute
import io.github.glacier_jellyfin.androidtv.navigation.routeFor

/** The rows of the requests page, in their order on it. */
enum class RequestGroup(@StringRes val title: Int) {
    Open(R.string.requests_open),
    Available(R.string.requests_available),
    Declined(R.string.requests_declined),
}

/** Every group, the empty ones too, so that a row keeps its index while the list changes. */
internal fun requestGroups(requests: List<SeerrRequest>): List<Pair<RequestGroup, List<SeerrRequest>>> {
    val open = requests.openRequests()
    return listOf(
        RequestGroup.Open to open,
        RequestGroup.Available to requests.filter { it.state == SeerrRequestState.Available },
        RequestGroup.Declined to requests.filter { it.state == SeerrRequestState.Declined },
    )
}

/** What a request asked for, as the line under its card names it. */
internal sealed interface RequestKind {
    data object Movie : RequestKind

    /** A show whose seasons are not known. */
    data object Show : RequestKind
    data class Season(val number: Int) : RequestKind
    data class Seasons(val count: Int) : RequestKind
}

internal fun requestKind(request: SeerrRequest): RequestKind = when {
    request.type == SeerrMediaType.Movie -> RequestKind.Movie
    request.seasons.size == 1 -> RequestKind.Season(request.seasons.single())
    request.seasons.isEmpty() -> RequestKind.Show
    else -> RequestKind.Seasons(request.seasons.size)
}

/** Where a request stands, in full. */
@StringRes
internal fun requestStateText(state: SeerrRequestState): Int = when (state) {
    SeerrRequestState.Pending -> R.string.requests_state_pending
    SeerrRequestState.Processing -> R.string.requests_state_processing
    SeerrRequestState.PartlyAvailable -> R.string.seerr_status_partial
    SeerrRequestState.Failed -> R.string.requests_failed
    SeerrRequestState.Declined -> R.string.requests_state_declined
    SeerrRequestState.Available -> R.string.seerr_status_available
}

/** The short state on a card of an open request; a closed one has none on the page. */
@StringRes
internal fun openRequestTag(state: SeerrRequestState): Int? = when (state) {
    SeerrRequestState.Pending -> R.string.seerr_status_pending
    SeerrRequestState.Processing -> R.string.seerr_status_processing
    SeerrRequestState.PartlyAvailable -> R.string.seerr_status_partial
    SeerrRequestState.Failed -> R.string.requests_failed
    SeerrRequestState.Declined, SeerrRequestState.Available -> null
}

/** The library page once something of the title is there, else its Seerr page. */
internal fun requestRoute(request: SeerrRequest): Any {
    val item = request.libraryItem
    val there = request.state == SeerrRequestState.Available || request.state == SeerrRequestState.PartlyAvailable
    return if (item != null && there) routeFor(item) else SeerrRoute(request.type.name, request.tmdbId)
}

/** What a title page says about the user's own requests for it. */
data class OwnRequests(
    /** Still waiting for something, newest first. */
    val active: List<SeerrRequest> = emptyList(),
    /** The newest request when it was declined and nothing else waits. */
    val declined: SeerrRequest? = null,
    /** Every one of them, the closed ones too, newest first. */
    val all: List<SeerrRequest> = emptyList(),
) {
    /** What the info lines are about. */
    val shown: List<SeerrRequest> get() = active.ifEmpty { listOfNotNull(declined) }

    val removable: List<SeerrRequest> get() = active.filter { it.canRemove }
}

internal fun ownRequests(
    all: List<SeerrRequest>,
    type: SeerrMediaType,
    tmdbId: Int,
): OwnRequests {
    val own = all.filter { it.type == type && it.tmdbId == tmdbId }
    val active = own.openRequests()
    val declined = own.firstOrNull()?.takeIf { active.isEmpty() && it.state == SeerrRequestState.Declined }
    return OwnRequests(active, declined, own)
}

/** Whether withdrawing [state] may leave a download running. */
internal fun downloadMayRun(state: SeerrRequestState): Boolean =
    state == SeerrRequestState.Processing || state == SeerrRequestState.PartlyAvailable

/** Two sentences in a row; Chinese needs no space after its full stop. */
internal fun joinSentences(first: String, second: String): String =
    if (first.endsWith('。')) first + second else "$first $second"

/**
 * Where the focus goes after a card left its place; [target] null means no card is left. Not a data class:
 * two moves in a row to the same card are two moves, and each has to start the effects keyed on it.
 */
internal class FocusMove(val target: Int?)

/**
 * The move for the card [wanted] when the rows of request ids changed from [before] to [after], both with the
 * same rows at the same index. Null when it is where it was. A card that moved to another row is followed; a
 * removed one hands over to its neighbour in the row, else to the next row, else to one above.
 */
internal fun focusMove(
    wanted: Int,
    before: List<List<Int>>,
    after: List<List<Int>>,
): FocusMove? {
    val row = before.indexOfFirst { wanted in it }
    if (row < 0 || wanted in after.getOrNull(row).orEmpty()) return null
    if (after.any { wanted in it }) return FocusMove(wanted)
    val same = after.getOrNull(row).orEmpty()
    val neighbour = same.getOrNull(before[row].indexOf(wanted)) ?: same.lastOrNull()
    val others = after.drop(row + 1) + after.take(row).asReversed()
    return FocusMove(neighbour ?: others.firstNotNullOfOrNull { it.firstOrNull() })
}
