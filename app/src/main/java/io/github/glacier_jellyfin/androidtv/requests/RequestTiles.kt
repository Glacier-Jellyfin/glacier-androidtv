package io.github.glacier_jellyfin.androidtv.requests

import androidx.compose.ui.state.ToggleableState
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrMediaRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestState
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrSeason
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrStatus
import io.github.glacier_jellyfin.androidtv.core.data.media.openRequests
import java.time.Instant

/** How a tile of the title page says where something stands. */
internal enum class TileStatus {
    /** A season that can be asked for, not picked and picked. */
    Unselected,
    Selected,

    /** Where the user's own request stands. */
    Waiting,
    Approved,
    Available,
    Failed,
    Declined,

    /** What Seerr says of a season someone else asked for. */
    Requested,
    Processing,
    PartlyAvailable,
    Blocked,
}

internal fun tileStatus(state: SeerrRequestState): TileStatus = when (state) {
    SeerrRequestState.Pending -> TileStatus.Waiting
    SeerrRequestState.Processing, SeerrRequestState.PartlyAvailable -> TileStatus.Approved
    SeerrRequestState.Available -> TileStatus.Available
    SeerrRequestState.Failed -> TileStatus.Failed
    SeerrRequestState.Declined -> TileStatus.Declined
}

/** What the tile of a season says. */
internal data class SeasonTile(
    val status: TileStatus,
    /** When the user asked for it; null without an own request. */
    val askedAt: Instant? = null,
    /** It can be asked for again after the user's last request for it was declined. */
    val declined: Boolean = false,
)

/** Closed requests come without season numbers; the title's [requests] still have them. */
internal fun List<SeerrRequest>.withSeasonsFrom(requests: List<SeerrMediaRequest>): List<SeerrRequest> = map { own ->
    if (own.seasons.isNotEmpty()) return@map own
    own.copy(seasons = requests.firstOrNull { it.id == own.id }?.seasons.orEmpty())
}

/** The tile of [season]; [asked] are the user's requests for the show, newest first. */
internal fun seasonTile(
    season: SeerrSeason,
    asked: List<SeerrRequest>,
    selected: Boolean,
): SeasonTile {
    val own = asked.filter { season.number in it.seasons }
    if (season.requestable) {
        return SeasonTile(
            if (selected) TileStatus.Selected else TileStatus.Unselected,
            declined = own.firstOrNull()?.state == SeerrRequestState.Declined,
        )
    }
    if (season.status == SeerrStatus.Available) {
        return SeasonTile(TileStatus.Available, own.firstOrNull { it.state != SeerrRequestState.Declined }?.createdAt)
    }
    val waiting = own.openRequests().firstOrNull()
    if (waiting != null) return SeasonTile(tileStatus(waiting.state), waiting.createdAt)
    return SeasonTile(
        when (season.status) {
            SeerrStatus.Unknown, SeerrStatus.Deleted, SeerrStatus.Pending -> TileStatus.Requested
            SeerrStatus.Processing -> TileStatus.Processing
            SeerrStatus.PartiallyAvailable -> TileStatus.PartlyAvailable
            SeerrStatus.Available -> TileStatus.Available
            SeerrStatus.Blocklisted -> TileStatus.Blocked
        },
    )
}

private fun openSeasons(seasons: List<SeerrSeason>): Set<Int> =
    seasons.filter { it.requestable }.mapTo(LinkedHashSet()) { it.number }

/** Whether a switch for all open seasons is worth its place: with one, its own tile does the same. */
internal fun offersAllSeasons(seasons: List<SeerrSeason>): Boolean = openSeasons(seasons).size > 1

/** How many of the seasons open for a request are picked: all, none or some. */
internal fun allSeasonsState(seasons: List<SeerrSeason>, selected: Set<Int>): ToggleableState {
    val open = openSeasons(seasons)
    return when (open.count { it in selected }) {
        0 -> ToggleableState.Off
        open.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
}

/** The pick after the switch for all seasons: all of the open ones, or none when all of them were picked. */
internal fun toggledSeasons(seasons: List<SeerrSeason>, selected: Set<Int>): Set<Int> =
    if (allSeasonsState(seasons, selected) == ToggleableState.On) emptySet() else openSeasons(seasons)

/** What the request button of a show names. */
internal enum class RequestLabel { AllSeasons, RemainingSeasons, Count }

internal fun requestLabel(seasons: List<SeerrSeason>, selected: Set<Int>): RequestLabel = when {
    !offersAllSeasons(seasons) || allSeasonsState(seasons, selected) != ToggleableState.On -> RequestLabel.Count
    seasons.all { it.requestable } -> RequestLabel.AllSeasons
    else -> RequestLabel.RemainingSeasons
}

/**
 * The first of the [shown] requests that none of the page's [seasons] stands for: a movie's, or one whose
 * seasons are not known or not listed. [asked] knows the seasons of closed requests.
 */
internal fun singleRequest(
    shown: List<SeerrRequest>,
    asked: List<SeerrRequest>,
    seasons: List<Int>,
): SeerrRequest? = shown.firstOrNull { request ->
    val numbers = asked.firstOrNull { it.id == request.id }?.seasons ?: request.seasons
    numbers.none { it in seasons }
}
