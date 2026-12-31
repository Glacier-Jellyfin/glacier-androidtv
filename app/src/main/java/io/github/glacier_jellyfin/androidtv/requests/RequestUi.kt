package io.github.glacier_jellyfin.androidtv.requests

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.ui.PosterCard
import io.github.glacier_jellyfin.androidtv.ui.relativeDay
import io.github.glacier_jellyfin.androidtv.ui.seasonLabel

/** "Movie", "Season 3", "2 seasons" or "Show". */
@Composable
internal fun requestKindText(request: SeerrRequest): String = when (val kind = requestKind(request)) {
    RequestKind.Movie -> stringResource(R.string.seerr_movie)
    RequestKind.Show -> stringResource(R.string.seerr_show)
    is RequestKind.Season -> seasonLabel(kind.number)
    is RequestKind.Seasons -> pluralStringResource(R.plurals.seerr_seasons, kind.count, kind.count)
}

/** "Season 1, Season 2". */
@Composable
internal fun seasonNames(seasons: List<Int>): String = seasons.map { seasonLabel(it) }.joinToString(", ")

/** A request as a poster: title, what was asked for and when. [tag] is its short state, if the place shows one. */
@Composable
fun RequestCard(
    request: SeerrRequest,
    tag: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val day = request.createdAt?.let { relativeDay(it.toEpochMilli(), weekday = false) }
    PosterCard(
        imageUrl = request.libraryItem?.posterUrl ?: request.posterUrl,
        caption = listOfNotNull(requestKindText(request), day).joinToString(" · "),
        onClick = onClick,
        modifier = modifier,
        title = request.title,
        tag = tag,
        onLongClick = onLongClick,
    )
}

/**
 * The move to make after [rows] of request ids changed, for the card [anchor] names. It is worked out while
 * composing, before the card is gone and the focus with it. The rows are saved, so a change while the page
 * sat in the back stack counts too.
 */
@Composable
internal fun rememberFocusMove(rows: List<List<Int>>, anchor: () -> Int?): FocusMove? {
    val seen = rememberSaveable(saver = SeenRows.Saver) { SeenRows(rows) }
    return remember(rows) {
        val before = seen.rows
        seen.rows = rows
        if (before == rows) null else anchor()?.let { focusMove(it, before, rows) }
    }
}

private class SeenRows(var rows: List<List<Int>>) {
    companion object {
        val Saver = Saver<SeenRows, String>(
            save = { seen -> seen.rows.joinToString(";") { it.joinToString(",") } },
            restore = { saved ->
                SeenRows(saved.split(";").map { row -> row.split(",").mapNotNull(String::toIntOrNull) })
            },
        )
    }
}
