package io.github.glacier_jellyfin.androidtv.seerr

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrDetails
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrMediaType
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestState
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrSeason
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrStatus
import io.github.glacier_jellyfin.androidtv.core.designsystem.ActionButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.Breadcrumb
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.SpinningDiamond
import io.github.glacier_jellyfin.androidtv.core.designsystem.blockKeysWhile
import io.github.glacier_jellyfin.androidtv.core.designsystem.rememberEdgeSpec
import io.github.glacier_jellyfin.androidtv.core.designsystem.rememberRowFocus
import io.github.glacier_jellyfin.androidtv.core.designsystem.rememberRowPivotSpec
import io.github.glacier_jellyfin.androidtv.core.designsystem.rememberingFocus
import io.github.glacier_jellyfin.androidtv.core.designsystem.rowFocus
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.requests.OwnRequests
import io.github.glacier_jellyfin.androidtv.requests.RequestLabel
import io.github.glacier_jellyfin.androidtv.requests.RequestPrompts
import io.github.glacier_jellyfin.androidtv.requests.allSeasonsState
import io.github.glacier_jellyfin.androidtv.requests.offersAllSeasons
import io.github.glacier_jellyfin.androidtv.requests.requestLabel
import io.github.glacier_jellyfin.androidtv.requests.seasonTile
import io.github.glacier_jellyfin.androidtv.requests.singleRequest
import io.github.glacier_jellyfin.androidtv.requests.tileStatus
import io.github.glacier_jellyfin.androidtv.requests.withSeasonsFrom
import io.github.glacier_jellyfin.androidtv.ui.CastCard
import io.github.glacier_jellyfin.androidtv.ui.CollectEvents
import io.github.glacier_jellyfin.androidtv.ui.DayLabel
import io.github.glacier_jellyfin.androidtv.ui.FactBadge
import io.github.glacier_jellyfin.androidtv.ui.FactsLine
import io.github.glacier_jellyfin.androidtv.ui.ImagePageGround
import io.github.glacier_jellyfin.androidtv.ui.LocalCardSizes
import io.github.glacier_jellyfin.androidtv.ui.MediaRow
import io.github.glacier_jellyfin.androidtv.ui.PAGE_EDGE
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import io.github.glacier_jellyfin.androidtv.ui.dayLabel
import io.github.glacier_jellyfin.androidtv.ui.page.ErrorState
import io.github.glacier_jellyfin.androidtv.ui.page.HEADER_REGION
import io.github.glacier_jellyfin.androidtv.ui.page.Overview
import io.github.glacier_jellyfin.androidtv.ui.page.ScrollingBackdrop
import io.github.glacier_jellyfin.androidtv.ui.page.Title
import io.github.glacier_jellyfin.androidtv.ui.page.crumbLevel
import io.github.glacier_jellyfin.androidtv.ui.ratingText
import io.github.glacier_jellyfin.androidtv.ui.relativeDay
import io.github.glacier_jellyfin.androidtv.ui.runtimeText
import io.github.glacier_jellyfin.androidtv.ui.seasonLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

private const val BACKDROP = 760

/** A movie or show that is not in the library yet, with what it takes to request it through Seerr. */
@Composable
fun SeerrScreen(onNavigate: (UiEvent.Navigate) -> Unit, viewModel: SeerrViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEvents(viewModel.events, onNavigate)
    val details = state.details
    when {
        details == null && state.failed -> ErrorState(onRetry = viewModel::load)

        // Nothing to focus yet: the loader takes focus so the remote cannot reach the navigation behind it.
        details == null -> Box(
            Modifier.fillMaxSize().blockKeysWhile(true, takeFocus = true),
            contentAlignment = Alignment.Center,
        ) { SpinningDiamond(110) }

        else -> Page(state, details, viewModel)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Page(
    state: SeerrState,
    details: SeerrDetails,
    viewModel: SeerrViewModel,
) {
    val item = details.item
    val prompt by viewModel.actions.prompt.collectAsStateWithLifecycle()
    val requestFocus = remember { FocusRequester() }
    // Set once per state of the page, so coming back from a cast member keeps the focus there.
    var focusedFor by rememberSaveable { mutableStateOf<String?>(null) }
    val focusKey = "${item.tmdbId}/${details.requestable}/${state.removed}"
    // Back from a cast member lands on their card again, not on the first control.
    var lastPerson by rememberSaveable { mutableStateOf<Int?>(null) }
    val personFocus = remember { FocusRequester() }
    // For the first season chip or cast card when there is no button the focus should start on.
    val chipFocus = remember { FocusRequester() }
    val castFocus = remember { FocusRequester() }
    val trailerFocus = remember { FocusRequester() }
    val withdrawFocus = remember { FocusRequester() }
    // Back from the trailer lands on its button again.
    var fromTrailer by rememberSaveable { mutableStateOf(false) }
    val playTrailer = {
        fromTrailer = true
        lastPerson = null
        viewModel.playTrailer()
    }
    LaunchedEffect(Unit) {
        if (focusedFor != focusKey || (lastPerson == null && !fromTrailer)) return@LaunchedEffect
        withFrameNanos { }
        ignoreErrors { (if (lastPerson != null) personFocus else trailerFocus).requestFocus() }
    }
    // A closed panel or dialog gives the focus back to the button that opened it.
    var promptWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(prompt == null) {
        if (prompt == null && promptWasOpen) {
            withFrameNanos { }
            ignoreErrors { withdrawFocus.requestFocus() }
        }
        promptWasOpen = prompt != null
    }
    val removable = state.own.removable.takeIf { state.requestsOpen }.orEmpty()
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize().background(ImagePageGround)) {
        ScrollingBackdrop(item.backdropUrl, BACKDROP, listState)
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberRowPivotSpec(listState, HEADER_REGION)) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                item(key = "header") {
                    Column(
                        Modifier.padding(start = PAGE_EDGE.dp, end = PAGE_EDGE.dp, top = 130.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        // "Seerr" leads to the user's requests where those show.
                        Breadcrumb(
                            listOf(
                                crumbLevel(
                                    stringResource(R.string.seerr_name),
                                    viewModel::openRequests.takeIf { state.requestsOpen },
                                ),
                                crumbLevel(
                                    stringResource(
                                        if (item.type == SeerrMediaType.Movie) {
                                            R.string.seerr_movie
                                        } else {
                                            R.string.seerr_show
                                        },
                                    ),
                                ),
                            ),
                        )
                        Title(item.title, size = 84, maxWidth = 1180)
                        Facts(details)
                        item.overview?.let { Overview(it, maxWidth = 900) }
                        val own = state.own.takeIf { state.requestsOpen } ?: OwnRequests()
                        val asked = own.all.withSeasonsFrom(details.requests)
                        if (item.type == SeerrMediaType.Tv && details.seasons.isNotEmpty()) {
                            Seasons(
                                details.seasons,
                                asked,
                                state.selected,
                                chipFocus,
                                onToggle = viewModel::toggleSeason,
                                onToggleAll = viewModel::toggleAllSeasons,
                            )
                        }
                        if (details.requestable || own.shown.isNotEmpty()) RequestInfo(state, details, own, asked)
                        if (details.requestable) {
                            val label = if (item.type == SeerrMediaType.Movie) {
                                stringResource(R.string.seerr_request)
                            } else {
                                when (requestLabel(details.seasons, state.selected)) {
                                    RequestLabel.AllSeasons -> stringResource(R.string.seerr_request_all_seasons)

                                    RequestLabel.RemainingSeasons ->
                                        stringResource(R.string.seerr_request_remaining_seasons)

                                    RequestLabel.Count -> pluralStringResource(
                                        R.plurals.seerr_request_seasons,
                                        state.selected.size,
                                        state.selected.size,
                                    )
                                }
                            }
                            Row(
                                Modifier.padding(top = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                PillButton(
                                    text = label,
                                    onClick = viewModel::request,
                                    primary = true,
                                    icon = GlacierIcons.Plus,
                                    // Not disabled while sending: that would drop the focus. The view model ignores repeats.
                                    enabled = item.type == SeerrMediaType.Movie || state.selected.isNotEmpty(),
                                    modifier = Modifier.focusRequester(requestFocus),
                                )
                                if (details.trailers.isNotEmpty()) {
                                    TrailerButton(playTrailer, Modifier.focusRequester(trailerFocus))
                                }
                                if (removable.isNotEmpty()) {
                                    WithdrawButton(withdrawFocus) { viewModel.actions.withdraw(removable) }
                                }
                            }
                            LaunchedEffect(focusKey) {
                                if (focusedFor == focusKey) return@LaunchedEffect
                                withFrameNanos { }
                                if (runCatching { requestFocus.requestFocus() }.isSuccess) focusedFor = focusKey
                            }
                        } else {
                            // Nothing left to ask for: the button stays where it was, showing where the request stands.
                            Row(
                                Modifier.padding(top = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                PillButton(
                                    text = stringResource(seerrStatusLabel(settledStatus(details))),
                                    onClick = {},
                                    primary = true,
                                    icon = if (details.item.status == SeerrStatus.Available) {
                                        GlacierIcons.Check
                                    } else {
                                        null
                                    },
                                    enabled = false,
                                )
                                if (details.trailers.isNotEmpty()) {
                                    TrailerButton(playTrailer, Modifier.focusRequester(trailerFocus))
                                }
                                if (removable.isNotEmpty()) {
                                    WithdrawButton(withdrawFocus) { viewModel.actions.withdraw(removable) }
                                }
                                // Also once a request went out and its button turned into the status. Without a
                                // trailer the first chip or card takes the focus, "Withdraw" only when alone.
                                LaunchedEffect(focusKey, removable.isNotEmpty()) {
                                    if (focusedFor == focusKey) return@LaunchedEffect
                                    withFrameNanos { }
                                    val hasChips = item.type == SeerrMediaType.Tv && details.seasons.isNotEmpty()
                                    val targets = listOfNotNull(
                                        trailerFocus.takeIf { details.trailers.isNotEmpty() },
                                        chipFocus.takeIf { hasChips },
                                        castFocus.takeIf { details.cast.isNotEmpty() },
                                        withdrawFocus.takeIf { removable.isNotEmpty() },
                                    )
                                    if (targets.any { runCatching { it.requestFocus() }.getOrDefault(false) }) {
                                        focusedFor = focusKey
                                    }
                                }
                            }
                        }
                    }
                }
                if (details.cast.isNotEmpty()) {
                    item(key = "cast") {
                        MediaRow(
                            title = stringResource(R.string.detail_cast),
                            gap = LocalCardSizes.current.castGap,
                            bottomPadding = 120,
                            modifier = Modifier.padding(top = 28.dp),
                        ) {
                            itemsIndexed(details.cast) { index, person ->
                                CastCard(
                                    person.name,
                                    person.role,
                                    person.imageUrl,
                                    onClick = {
                                        lastPerson = person.tmdbId
                                        fromTrailer = false
                                        viewModel.openPerson(person)
                                    },
                                    modifier = (if (index == 0) Modifier.focusRequester(castFocus) else Modifier)
                                        .then(
                                            if (person.tmdbId == lastPerson) {
                                                Modifier.focusRequester(personFocus)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
        RequestPrompts(viewModel.actions)
    }
}

@Composable
private fun Facts(details: SeerrDetails) {
    val accent = LocalAccent.current.main
    val facts = listOfNotNull(
        details.item.year?.toString(),
        details.runtimeMinutes?.takeIf { details.item.type == SeerrMediaType.Movie }?.let { runtimeText(it) },
        details.seasons.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.seerr_seasons, it, it) },
    ) + details.genres.take(2)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        details.rating?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(GlacierIcons.Star, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(ratingText(it), style = GlacierText.body(20, FontWeight.Bold), color = accent)
            }
        }
        FactsLine(facts)
        // Once nothing is left to request, the button shows the state instead.
        if (details.requestable && details.item.status != SeerrStatus.Unknown) {
            FactBadge(
                stringResource(seerrStatusLabel(details.item.status)),
                GlacierColors.GlassBorder2,
                15,
                GlacierColors.Ice,
            )
        }
    }
}

/** Seasons to tick for the request; those already there or asked for show their state instead. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Seasons(
    seasons: List<SeerrSeason>,
    asked: List<SeerrRequest>,
    selected: Set<Int>,
    firstFocus: FocusRequester,
    onToggle: (Int) -> Unit,
    onToggleAll: () -> Unit,
) {
    val offersAll = offersAllSeasons(seasons)
    var allFocused by remember { mutableStateOf(false) }
    // Read while composing, before the switch is gone and the focus with it.
    val allLost = remember(offersAll) { !offersAll && allFocused }
    val row = rememberLazyListState()
    LaunchedEffect(offersAll) {
        if (!allLost) return@LaunchedEffect
        row.scrollToItem(0)
        withFrameNanos { }
        ignoreErrors { firstFocus.requestFocus() }
    }
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(R.string.seerr_seasons_title).uppercase(),
            style = GlacierText.body(16).copy(letterSpacing = 0.08.em),
            color = GlacierColors.Mist,
        )
        val focus = rememberRowFocus()
        // Not the page's rule, which is for its vertical list: the focused tile would leave to the left.
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberEdgeSpec(PAGE_EDGE)) {
            LazyRow(
                state = row,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                // Room for the focus scale; at the sides the page's edge, as the row runs across it.
                contentPadding = PaddingValues(horizontal = PAGE_EDGE.dp, vertical = 12.dp),
                modifier = Modifier.acrossPageEdges().rowFocus(focus),
            ) {
                val items = rememberingFocus(focus)
                if (offersAll) {
                    items.item(key = "all") {
                        RequestTile(
                            allSeasonsTileModel(allSeasonsState(seasons, selected)),
                            modifier = Modifier.focusRequester(firstFocus).onFocusChanged { allFocused = it.isFocused },
                            onClick = onToggleAll,
                        )
                    }
                }
                items.items(seasons, key = { it.number }) { season ->
                    val tile = seasonTile(season, asked, selected = season.number in selected)
                    val note = when {
                        tile.declined -> stringResource(R.string.requests_state_declined)
                        season.requestable -> stringResource(R.string.requests_season_not_asked)
                        else -> tile.askedAt?.let { askedText(it) }.orEmpty()
                    }
                    RequestTile(
                        requestTileModel(seasonLabel(season.number), tile.status, note),
                        modifier = if (!offersAll && season.number == seasons.first().number) {
                            Modifier.focusRequester(firstFocus)
                        } else {
                            Modifier
                        },
                        onClick = { if (season.requestable) onToggle(season.number) },
                    )
                }
            }
        }
    }
}

/** Widens a child of the padded header to both edges of the screen; the same on both sides, so RTL too. */
private fun Modifier.acrossPageEdges(): Modifier = layout { measurable, constraints ->
    val edge = PAGE_EDGE.dp.roundToPx()
    val width = constraints.maxWidth + 2 * edge
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-edge, 0) }
}

/** "Requested today", "Requested yesterday" or "Requested on 26 Dec". */
@Composable
private fun askedText(at: Instant): String {
    val date = at.atZone(ZoneId.systemDefault()).toLocalDate()
    return when (dayLabel(date, LocalDate.now(), weekday = false)) {
        DayLabel.Today -> stringResource(R.string.requests_asked_today)
        DayLabel.Yesterday -> stringResource(R.string.requests_asked_yesterday)
        else -> stringResource(R.string.requests_asked_on, relativeDay(at.toEpochMilli(), weekday = false))
    }
}

/** "Today, 07:12", "Yesterday, 07:12" or the date. */
@Composable
private fun askedMoment(at: Instant): String {
    val context = LocalContext.current
    val date = at.atZone(ZoneId.systemDefault()).toLocalDate()
    val time = DateFormat.getTimeFormat(context).format(Date.from(at))
    return when (dayLabel(date, LocalDate.now(), weekday = false)) {
        DayLabel.Today -> stringResource(R.string.activity_today_at, time)
        DayLabel.Yesterday -> stringResource(R.string.time_yesterday_at, time)
        else -> relativeDay(at.toEpochMilli(), weekday = false)
    }
}

@Composable
private fun TrailerButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    ActionButton(
        onClick = onClick,
        modifier = modifier,
        label = stringResource(R.string.detail_trailer),
        icon = GlacierIcons.Play,
    )
}

@Composable
private fun WithdrawButton(focus: FocusRequester, onClick: () -> Unit) {
    ActionButton(
        onClick = onClick,
        modifier = Modifier.focusRequester(focus),
        label = stringResource(R.string.requests_withdraw),
        icon = GlacierIcons.Trash,
    )
}

/** An own request no season tile stands for, how many requests are left and what happens after one is sent. */
@Composable
private fun RequestInfo(
    state: SeerrState,
    details: SeerrDetails,
    own: OwnRequests,
    asked: List<SeerrRequest>,
) {
    val single = singleRequest(own.shown, asked, details.seasons.map { it.number })
    // An empty column would still take its place in the header and double the gap above the buttons.
    if (single == null && !details.requestable) return
    Column(Modifier.padding(top = 10.dp).widthIn(max = 900.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        single?.let { request ->
            RequestTile(
                requestTileModel(
                    stringResource(R.string.requests_by_you),
                    tileStatus(request.state),
                    request.createdAt?.let { askedMoment(it) }.orEmpty(),
                ),
            )
        }
        if (!details.requestable) return@Column
        state.quota?.let { quota ->
            InfoLine(
                stringResource(R.string.seerr_quota_label),
                pluralStringResource(R.plurals.seerr_quota, quota.days, quota.remaining, quota.limit, quota.days),
            )
        }
        // Someone with a request waiting knows how it goes.
        if (own.active.isEmpty()) {
            Text(
                stringResource(R.string.seerr_request_hint),
                style = GlacierText.body(18).copy(lineHeight = 27.sp),
                color = GlacierColors.Mist,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(label, style = GlacierText.body(19), color = GlacierColors.Mist, modifier = Modifier.width(220.dp))
        Text(
            value,
            style = GlacierText.body(19, FontWeight.SemiBold),
            color = GlacierColors.Ice,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Where a title stands once nothing is left to request; all seasons asked for counts as requested. */
private fun settledStatus(details: SeerrDetails): SeerrStatus =
    details.item.status.takeUnless { it == SeerrStatus.Unknown || it == SeerrStatus.Deleted } ?: SeerrStatus.Pending

/** The short state of a Seerr title, for cards and badges. */
@StringRes
fun seerrStatusLabel(status: SeerrStatus): Int = when (status) {
    SeerrStatus.Unknown, SeerrStatus.Deleted -> R.string.seerr_status_request
    SeerrStatus.Pending -> R.string.seerr_status_pending
    SeerrStatus.Processing -> R.string.seerr_status_processing
    SeerrStatus.PartiallyAvailable -> R.string.seerr_status_partial
    SeerrStatus.Available -> R.string.seerr_status_available
    SeerrStatus.Blocklisted -> R.string.seerr_status_blocked
}
