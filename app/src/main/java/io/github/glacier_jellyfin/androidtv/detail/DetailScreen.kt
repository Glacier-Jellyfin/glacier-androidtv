package io.github.glacier_jellyfin.androidtv.detail

import android.text.format.Formatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.activity.WatchedByLine
import io.github.glacier_jellyfin.androidtv.activity.watchedBy
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemDetails
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import io.github.glacier_jellyfin.androidtv.core.data.media.Season
import io.github.glacier_jellyfin.androidtv.core.data.media.versionLabels
import io.github.glacier_jellyfin.androidtv.core.designsystem.ActionButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.Breadcrumb
import io.github.glacier_jellyfin.androidtv.core.designsystem.BreadcrumbLevel
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.OptionRow
import io.github.glacier_jellyfin.androidtv.core.designsystem.OptionsPanel
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape
import io.github.glacier_jellyfin.androidtv.core.designsystem.SpinningDiamond
import io.github.glacier_jellyfin.androidtv.core.designsystem.blockKeysWhile
import io.github.glacier_jellyfin.androidtv.core.designsystem.hasFocusable
import io.github.glacier_jellyfin.androidtv.core.designsystem.rememberEdgeSpec
import io.github.glacier_jellyfin.androidtv.core.designsystem.rememberRowFocus
import io.github.glacier_jellyfin.androidtv.core.designsystem.rememberRowPivotSpec
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.music.LocalNowPlaying
import io.github.glacier_jellyfin.androidtv.music.MINI_PLAYER_TOP
import io.github.glacier_jellyfin.androidtv.music.MiniPlayer
import io.github.glacier_jellyfin.androidtv.music.MusicActionsSheet
import io.github.glacier_jellyfin.androidtv.navigation.MINI_PLAYER_END
import io.github.glacier_jellyfin.androidtv.parental.PinDialog
import io.github.glacier_jellyfin.androidtv.parental.showsLock
import io.github.glacier_jellyfin.androidtv.ui.Artwork
import io.github.glacier_jellyfin.androidtv.ui.CollectEvents
import io.github.glacier_jellyfin.androidtv.ui.DetailBackdrop
import io.github.glacier_jellyfin.androidtv.ui.FactsRow
import io.github.glacier_jellyfin.androidtv.ui.FilterChip
import io.github.glacier_jellyfin.androidtv.ui.GridCard
import io.github.glacier_jellyfin.androidtv.ui.ImagePageGround
import io.github.glacier_jellyfin.androidtv.ui.LocalCardSizes
import io.github.glacier_jellyfin.androidtv.ui.MediaRow
import io.github.glacier_jellyfin.androidtv.ui.PAGE_EDGE
import io.github.glacier_jellyfin.androidtv.ui.ProgressBar
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import io.github.glacier_jellyfin.androidtv.ui.info.serverCodecText
import io.github.glacier_jellyfin.androidtv.ui.isInsertedSpecial
import io.github.glacier_jellyfin.androidtv.ui.qualityText
import io.github.glacier_jellyfin.androidtv.ui.requestFocusUntilHeld
import io.github.glacier_jellyfin.androidtv.ui.runtimeText
import io.github.glacier_jellyfin.androidtv.ui.seasonLabel
import io.github.glacier_jellyfin.androidtv.ui.tracks.TrackChip
import io.github.glacier_jellyfin.androidtv.ui.tracks.TrackChipContent
import io.github.glacier_jellyfin.androidtv.ui.tracks.TrackKind
import io.github.glacier_jellyfin.androidtv.ui.tracks.TrackPanel
import io.github.glacier_jellyfin.androidtv.ui.tracks.TrackRow
import io.github.glacier_jellyfin.androidtv.ui.tracks.trackChipContent
import io.github.glacier_jellyfin.androidtv.ui.tracks.trackOptions
import io.github.glacier_jellyfin.androidtv.ui.yearText
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID
import kotlinx.coroutines.delay

/** Header, season chips, episode row: where the episodes sit in a show's page. */
private const val EPISODES_INDEX = 2

private const val MEDIA_BACKDROP = 760
private const val EPISODE_BACKDROP = 720

/** Height of the part above the first row; focus there scrolls the page to the top. */
internal const val HEADER_REGION = 700

/** The same on every detail page: room between the buttons and the first row of cards, */
internal const val FIRST_ROW_TOP = 48

/** and below the last row, so it scrolls clear of the screen's bottom edge. */
internal const val LAST_ROW_BOTTOM = 120

private val MusicKinds = setOf(ItemKind.Album, ItemKind.Artist, ItemKind.Playlist)

/** Titles with the film page: one video to play (or a show with its seasons). */
private val VideoKinds = setOf(ItemKind.Movie, ItemKind.Series, ItemKind.MusicVideo)

@Composable
fun DetailScreen(
    onNavigate: (UiEvent.Navigate) -> Unit,
    onBack: () -> Unit,
    /** The season and episode a breadcrumb went back to this show page for, once. */
    takeEpisodeFocus: () -> Pair<String, String>? = { null },
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEvents(viewModel.events, onNavigate)
    LaunchedEffect(Unit) {
        takeEpisodeFocus()?.let { (season, episode) ->
            viewModel.showEpisodeOf(UUID.fromString(season), UUID.fromString(episode))
        }
    }
    val details = state.details
    val pinPrompt by viewModel.pin.prompt.collectAsStateWithLifecycle()
    LaunchedEffect(state.leave) { if (state.leave) onBack() }

    val nowPlaying = LocalNowPlaying.current
    val pageFocus = remember { FocusRequester() }
    // The breadcrumb takes no focus until the page has held it elsewhere, so a default focus lands on Play.
    // Not saved: a page back from the back stack restores its focus before the breadcrumb may take any.
    var crumbReady by remember { mutableStateOf(false) }
    val miniFocus = remember { FocusRequester() }

    // A locked title asks for its PIN with no details yet: the dialog must stay operable.
    // A loader covers the page: the remote must not reach the navigation or anything else behind it.
    Box(
        Modifier.fillMaxSize().blockKeysWhile(
            (details == null || state.awaitingEpisode) && !state.failed && pinPrompt == null,
            takeFocus = true,
        ),
    ) {
        // Down from the mini player lands where Up left.
        Box(
            Modifier
                .fillMaxSize()
                .onFocusChanged { if (it.hasFocus) crumbReady = true }
                .focusRequester(pageFocus)
                .focusRestorer(),
        ) {
            CompositionLocalProvider(
                LocalMiniPlayerFocus provides miniFocus.takeIf { nowPlaying != null },
                LocalCrumbFocusable provides crumbReady,
            ) {
                when {
                    details == null && state.failed -> ErrorState(onRetry = viewModel::load)

                    // A show opened for one of its episodes waits for the episode row, which takes the focus.
                    details == null || state.awaitingEpisode -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        SpinningDiamond(110)
                    }

                    details.item.kind in VideoKinds -> MediaDetail(state, details, viewModel)

                    details.item.kind == ItemKind.Episode -> EpisodeDetail(state, details, viewModel)

                    details.item.kind == ItemKind.Collection -> CollectionDetail(state, details, viewModel)

                    details.item.kind in MusicKinds -> MusicDetail(state, details, viewModel)

                    else -> ComingSoonScreen(details.item.title, onBack = onBack)
                }
            }
        }
        // Detail pages have no top navigation: the mini player sits where it would be.
        if (nowPlaying != null) {
            MiniPlayer(
                nowPlaying = nowPlaying,
                onClick = viewModel::openNowPlaying,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = MINI_PLAYER_TOP.dp, end = MINI_PLAYER_END.dp)
                    .focusRequester(miniFocus)
                    .focusProperties { down = pageFocus },
            )
        }
        val panel = state.trackPanel
        if (panel != null && details != null) TrackSheet(panel, state, details, viewModel)
        // Music pages host their own ([MusicDetail]): there must never be two.
        val kind = details?.item?.kind
        if (kind == ItemKind.Movie || kind == ItemKind.Episode) MusicActionsSheet(viewModel.musicActions)
        val seasonSheet = state.seasonSheet
        if (seasonSheet != null && details != null) {
            SeasonSheet(
                season = state.seasons.firstOrNull { it.id == seasonSheet.id } ?: seasonSheet,
                showTitle = details.item.title,
                onToggle = { viewModel.toggleSeasonPlayed(seasonSheet) },
                onDismiss = viewModel::closeSeasonOptions,
            )
        }
        // A show and its episode pages share one theme song, so moving between them keeps it going.
        val themeArea =
            details?.let { d -> ((if (d.item.kind == ItemKind.Episode) d.seriesId else null) ?: d.item.id).toString() }
                ?: viewModel.routeThemeArea
        if (themeArea != null) ThemeSong(themeArea, source = state.themeSong)
        pinPrompt?.let { PinDialog(it, onKey = viewModel.pin::key, onDismiss = viewModel::dismissPin) }
    }
}

/** The mini player of a detail page while music is loaded, for Up from the page's buttons. */
internal val LocalMiniPlayerFocus = compositionLocalOf<FocusRequester?> { null }

/** Whether the breadcrumb may take focus: not before the page has held focus, so Play is the default. */
internal val LocalCrumbFocusable = compositionLocalOf { true }

/**
 * Focuses [region] until [regionHeld] says it has the focus, else [fallback] until [fallbackHeld] does.
 * The page may be still being built, so the requests go on for a few frames.
 */
private suspend fun restoreFocus(
    region: FocusRequester?,
    regionHeld: () -> Boolean,
    fallback: FocusRequester,
    fallbackHeld: () -> Boolean,
) {
    if (region != null && requestFocusUntilHeld(regionHeld, { ignoreErrors { region.requestFocus() } })) return
    requestFocusUntilHeld(fallbackHeld, { ignoreErrors { fallback.requestFocus() } })
}

/**
 * Records [name] through [onRegion] when the focus enters this region while the page is the one shown.
 * A page being left loses its focused card, and the focus moving on from there is not the user's.
 * [focused] always tells the region that holds the focus now.
 */
private fun Modifier.focusRegion(
    name: String,
    lifecycle: Lifecycle,
    focused: MutableState<String?>,
    onRegion: (String) -> Unit,
): Modifier = onFocusChanged {
    if (it.hasFocus) {
        focused.value = name
    } else if (focused.value == name) {
        focused.value = null
    }
    if (it.hasFocus && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) onRegion(name)
}

/** Up from the buttons in this row goes to the [mini] player; focus search does not get there out of the page's list. */
internal fun Modifier.upTo(mini: FocusRequester?): Modifier = if (mini == null) this else focusProperties { up = mini }

/** Up from the buttons goes to the breadcrumb's lowest level [crumb] (null: it has none), else to the [mini] player. */
internal fun Modifier.upTo(crumb: FocusRequester?, mini: FocusRequester?): Modifier =
    if (crumb != null) focusProperties { up = crumb } else upTo(mini)

/** Up from the breadcrumb goes to the [mini] player when there is one; Down to the page's [play] button. */
internal fun Modifier.aroundCrumb(mini: FocusRequester?, play: FocusRequester): Modifier = focusProperties {
    down = play
    if (mini != null) up = mini
}

/** A level of a page's breadcrumb; with an [onClick] it opens that place and reads as "Open <label>". */
@Composable
internal fun crumbLevel(label: String, onClick: (() -> Unit)? = null) = BreadcrumbLevel(
    label,
    onClick,
    contentDescription = onClick?.let { stringResource(R.string.breadcrumb_open, label) },
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaDetail(
    state: DetailState,
    details: ItemDetails,
    viewModel: DetailViewModel,
) {
    val item = details.item
    val watchers by viewModel.watchedBy.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val playFocus = remember { FocusRequester() }
    val crumbFocus = remember { FocusRequester() }
    var initialFocusDone by rememberSaveable(item.id) { mutableStateOf(false) }
    // A page that is already focused once and is built again comes back from the back stack.
    val returning = remember(item.id) { initialFocusDone }
    var lastRegion by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
    val focusedRegion = remember { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val seasonsFocus = remember { FocusRequester() }
    val episodesFocus = remember { FocusRequester() }
    val castFocus = remember { FocusRequester() }
    val similarFocus = remember { FocusRequester() }
    val crumb = listOfNotNull(
        crumbLevel(
            stringResource(if (item.kind == ItemKind.Series) R.string.library_shows else R.string.library_movies),
            viewModel::openLibrary.takeIf { state.library != null },
        ),
        state.season?.number?.let { crumbLevel(seasonLabel(it)) }.takeIf { item.kind == ItemKind.Series },
    )
    // A show opened for an episode: the episode row is out of sight until the page has scrolled to it.
    LaunchedEffect(state.episodeFocus) {
        if (state.episodeFocus != null && listState.layoutInfo.visibleItemsInfo.none { it.key == "episodes" }) {
            listState.scrollToItem(EPISODES_INDEX)
        }
    }

    // Back on the page: focus goes to the region it was left from.
    // Not in the header item, which may be scrolled out of the list.
    LaunchedEffect(item.id) {
        if (returning) {
            val name = lastRegion
            val region = when (name) {
                "seasons" -> seasonsFocus
                "episodes" -> episodesFocus
                "cast" -> castFocus
                "similar" -> similarFocus
                else -> null
            }
            restoreFocus(
                region,
                { focusedRegion.value == name },
                playFocus,
                { focusedRegion.value == "header" },
            )
        }
    }
    Box(Modifier.fillMaxSize().background(ImagePageGround)) {
        ScrollingBackdrop(item.backdropUrl, MEDIA_BACKDROP, listState, details.backdropUrls)
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberRowPivotSpec(listState, HEADER_REGION)) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                item(key = "header") {
                    Column(
                        Modifier.padding(start = PAGE_EDGE.dp, end = PAGE_EDGE.dp, top = 130.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        Breadcrumb(
                            crumb,
                            modifier = Modifier.aroundCrumb(LocalMiniPlayerFocus.current, playFocus),
                            lowestFocus = crumbFocus,
                            focusable = LocalCrumbFocusable.current,
                        )
                        Title(item.title, size = 84, maxWidth = 1180)
                        FactsRow(item, mediaFacts(details), tech = techLine(details))
                        WatchedByLine(watchers.of(item), series = item.kind == ItemKind.Series)
                        item.overview?.let { Overview(it, maxWidth = 900) }
                        Row(
                            Modifier.padding(top = 10.dp)
                                .upTo(crumbFocus.takeIf { crumb.hasFocusable }, LocalMiniPlayerFocus.current)
                                .focusRegion("header", lifecycle, focusedRegion) { lastRegion = it },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            PlayButtons(state, item, viewModel, playFocus)
                            ActionButton(
                                onClick = viewModel::toggleFavorite,
                                icon = if (item.isFavorite) GlacierIcons.HeartFilled else GlacierIcons.Heart,
                                on = item.isFavorite,
                                contentDescription = stringResource(
                                    if (item.isFavorite) R.string.action_unfavorite else R.string.action_favorite,
                                ),
                            )
                            SeenButton(item.played, onClick = viewModel::togglePlayed)
                            if (item.kind == ItemKind.Movie) PlaylistButton(viewModel)
                            if (item.kind == ItemKind.Series && state.seasons.any { it.number != 0 }) {
                                ActionButton(
                                    onClick = viewModel::playShuffled,
                                    icon = GlacierIcons.Shuffle,
                                    contentDescription = stringResource(R.string.detail_shuffle_show),
                                )
                            }
                            if (details.trailers.any) {
                                ActionButton(
                                    onClick = viewModel::playTrailer,
                                    label = stringResource(R.string.detail_trailer),
                                )
                            }
                            if (item.kind == ItemKind.Movie || item.kind == ItemKind.MusicVideo) {
                                TrackChips(state, details, viewModel)
                            }
                        }
                    }
                    // Not while an episode is to take the focus: the first frame must not show Play focused.
                    LaunchedEffect(item.id, state.episodeFocus == null) {
                        if (!initialFocusDone && !returning && state.episodeFocus == null) {
                            initialFocusDone = requestFocusUntilHeld(
                                holds = { focusedRegion.value == "header" },
                                request = { ignoreErrors { playFocus.requestFocus() } },
                            )
                        }
                    }
                }
                if (item.kind == ItemKind.Series && state.seasons.isNotEmpty()) {
                    item(key = "seasons") {
                        SeasonChips(
                            state,
                            viewModel,
                            groupFocus = seasonsFocus,
                            modifier = Modifier.focusRegion("seasons", lifecycle, focusedRegion) { lastRegion = it },
                        )
                    }
                    item(key = "episodes") {
                        EpisodeRow(
                            episodes = state.episodes,
                            focusIndex = state.focusEpisode,
                            currentId = null,
                            seasonNumber = state.season?.number,
                            onClick = viewModel::openEpisode,
                            autoFocus = state.episodeFocus,
                            onAutoFocused = { focused ->
                                if (focused) initialFocusDone = true
                                viewModel.episodeFocusTaken()
                            },
                            groupFocus = episodesFocus,
                            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
                                .focusRegion("episodes", lifecycle, focusedRegion) { lastRegion = it },
                        )
                    }
                }
                if (details.cast.isNotEmpty()) {
                    item(key = "cast") {
                        MediaRow(
                            title = stringResource(R.string.detail_cast),
                            gap = LocalCardSizes.current.castGap,
                            groupFocus = castFocus,
                            modifier = Modifier.padding(top = FIRST_ROW_TOP.dp)
                                .focusRegion("cast", lifecycle, focusedRegion) { lastRegion = it },
                        ) {
                            items(
                                details.cast,
                                key = { it.id },
                            ) { person -> CastCard(person, onClick = { viewModel.openPerson(person) }) }
                        }
                    }
                }
                if (state.similar.isNotEmpty()) {
                    item(key = "similar") {
                        // Without a cast row this row sits right under the buttons, so it takes the cast row's gap.
                        MediaRow(
                            title = stringResource(R.string.detail_similar),
                            bottomPadding = LAST_ROW_BOTTOM,
                            groupFocus = similarFocus,
                            modifier = Modifier.padding(top = if (details.cast.isEmpty()) FIRST_ROW_TOP.dp else 0.dp)
                                .focusRegion("similar", lifecycle, focusedRegion) { lastRegion = it },
                        ) {
                            items(state.similar, key = { it.id }) { similar ->
                                GridCard(
                                    imageUrl = similar.posterUrl,
                                    title = similar.title,
                                    caption = yearText(similar),
                                    onClick = { viewModel.openSimilar(similar) },
                                    watched = similar.played,
                                    locked = similar.showsLock(),
                                    watchers = similar.watchedBy(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeDetail(
    state: DetailState,
    details: ItemDetails,
    viewModel: DetailViewModel,
) {
    val episode = details.item
    val watchers by viewModel.watchedBy.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val playFocus = remember { FocusRequester() }
    val crumbFocus = remember { FocusRequester() }
    var initialFocusDone by rememberSaveable(details.item.id) { mutableStateOf(false) }
    // A page that is already focused once and is built again comes back from the back stack.
    val returning = remember(episode.id) { initialFocusDone }
    var lastRegion by rememberSaveable(episode.id) { mutableStateOf<String?>(null) }
    val focusedRegion = remember { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val moreFocus = remember { FocusRequester() }
    val showOpens = viewModel::openShow.takeIf { details.seriesId != null }
    val seasonOpens = viewModel::openSeasonOfEpisode.takeIf { details.seriesId != null && details.seasonId != null }
    val crumb = listOfNotNull(
        crumbLevel(stringResource(R.string.library_shows), viewModel::openLibrary.takeIf { state.library != null }),
        episode.parentTitle?.takeIf { it.isNotBlank() }?.let { crumbLevel(it, showOpens) },
        episode.seasonNumber?.let { crumbLevel(seasonLabel(it), seasonOpens) },
        episode.episodeNumber?.let { crumbLevel(stringResource(R.string.episode_number, it)) },
    )
    val locale = LocalConfiguration.current.locales[0]

    // Back on the page: focus goes to the region it was left from.
    LaunchedEffect(episode.id) {
        if (returning) {
            restoreFocus(
                moreFocus.takeIf { lastRegion == "more" },
                { focusedRegion.value == "more" },
                playFocus,
                { focusedRegion.value == "header" },
            )
        }
    }

    Box(Modifier.fillMaxSize().background(ImagePageGround)) {
        ScrollingBackdrop(episode.backdropUrl, EPISODE_BACKDROP, listState)
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberRowPivotSpec(listState, HEADER_REGION)) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                item(key = "header") {
                    Row(
                        Modifier.padding(start = PAGE_EDGE.dp, end = PAGE_EDGE.dp, top = 126.dp),
                        horizontalArrangement = Arrangement.spacedBy(56.dp),
                    ) {
                        EpisodeStill(episode)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            Breadcrumb(
                                crumb,
                                modifier = Modifier.aroundCrumb(LocalMiniPlayerFocus.current, playFocus),
                                lowestFocus = crumbFocus,
                                focusable = LocalCrumbFocusable.current,
                            )
                            Title(episode.title, size = 64, maxWidth = 1000)
                            val aired = details.premiereDate?.format(
                                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale),
                            )
                            FactsRow(
                                episode,
                                listOfNotNull(
                                    aired,
                                    episode.runtimeMinutes?.takeIf { it > 0 }?.let { runtimeText(it) },
                                    endsAtText(episode),
                                ),
                                tech = techLine(details),
                                size = 19,
                            )
                            WatchedByLine(watchers.of(episode), series = false)
                            episode.overview?.let { Overview(it, maxWidth = 760) }
                            val progress = episode.progress
                            val left = episode.remainingMinutes
                            if (progress != null && left != null) {
                                Text(
                                    stringResource(R.string.episode_progress, (progress * 100).toInt(), left),
                                    style = GlacierText.body(18, FontWeight.SemiBold),
                                    color = LocalAccent.current.main,
                                )
                            }
                            Row(
                                Modifier.padding(top = 6.dp)
                                    .upTo(crumbFocus.takeIf { crumb.hasFocusable }, LocalMiniPlayerFocus.current)
                                    .focusRegion("header", lifecycle, focusedRegion) { lastRegion = it },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                PlayButtons(state, episode, viewModel, playFocus, episodeLabel = true)
                                SeenButton(episode.played, onClick = viewModel::togglePlayed)
                                ActionButton(
                                    onClick = viewModel::toggleFavorite,
                                    icon = if (episode.isFavorite) GlacierIcons.HeartFilled else GlacierIcons.Heart,
                                    on = episode.isFavorite,
                                    contentDescription = stringResource(
                                        if (episode.isFavorite) R.string.action_unfavorite else R.string.action_favorite,
                                    ),
                                )
                                PlaylistButton(viewModel)
                                TrackChips(state, details, viewModel)
                            }
                        }
                    }
                    LaunchedEffect(episode.id) {
                        if (!initialFocusDone && !returning) {
                            initialFocusDone = requestFocusUntilHeld(
                                holds = { focusedRegion.value == "header" },
                                request = { ignoreErrors { playFocus.requestFocus() } },
                            )
                        }
                    }
                }
                if (state.episodes.size > 1) {
                    item(key = "more") {
                        val listedSeason = state.season?.number ?: episode.seasonNumber ?: 1
                        Text(
                            stringResource(R.string.episode_more, seasonLabel(listedSeason)),
                            style = GlacierText.display(28),
                            color = GlacierColors.Ice,
                            modifier = Modifier.padding(start = PAGE_EDGE.dp, top = 44.dp),
                        )
                        EpisodeRow(
                            episodes = state.episodes,
                            focusIndex = state.focusEpisode,
                            currentId = episode.id,
                            seasonNumber = state.season?.number,
                            onClick = viewModel::showEpisode,
                            groupFocus = moreFocus,
                            modifier = Modifier.padding(bottom = 70.dp)
                                .focusRegion("more", lifecycle, focusedRegion) { lastRegion = it },
                        )
                    }
                }
            }
        }
    }
}

/** The backdrop scrolls away with the page, as it sits at the top of the design's scroll container. */
@Composable
internal fun ScrollingBackdrop(
    url: String?,
    height: Int,
    listState: LazyListState,
    urls: List<String> = emptyList(),
) {
    val heightPx = with(LocalDensity.current) { height.dp.roundToPx() }
    // Derived, so the page recomposes only when the backdrop leaves or enters the view, not per scrolled pixel.
    val scrolledAway by remember(listState, heightPx) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset >= heightPx
        }
    }
    DetailBackdrop(
        url = url,
        height = height,
        urls = urls,
        paused = scrolledAway,
        modifier = Modifier.graphicsLayer {
            translationY =
                if (listState.firstVisibleItemIndex == 0) {
                    -listState.firstVisibleItemScrollOffset.toFloat()
                } else {
                    -size.height
                }
        },
    )
}

@Composable
internal fun Title(
    text: String,
    size: Int,
    maxWidth: Int,
) {
    Text(
        text,
        style = GlacierText.display(size)
            .copy(lineHeight = (size * 1.03).sp, shadow = Shadow(Color(0x99000000), blurRadius = 30f)),
        color = GlacierColors.Ice,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = maxWidth.dp),
    )
}

@Composable
internal fun Overview(text: String, maxWidth: Int) {
    Text(
        text,
        style = GlacierText.body(21).copy(lineHeight = 34.sp),
        color = GlacierColors.Ice,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = maxWidth.dp),
    )
}

/** Play or resume, plus "From start" when there is progress (design `detBtnData`). */
@Composable
private fun PlayButtons(
    state: DetailState,
    item: MediaItem,
    viewModel: DetailViewModel,
    focus: FocusRequester,
    episodeLabel: Boolean = false,
) {
    // A show resumes its next episode.
    val target = if (item.kind == ItemKind.Series) state.nextEpisode else item
    val left = target?.remainingMinutes?.takeIf { target.progress != null }
    ActionButton(
        onClick = { viewModel.play() },
        label = when {
            // The episode page already shows "x % watched · y min left" above the buttons.
            left != null && episodeLabel -> stringResource(R.string.hero_resume)

            left != null -> stringResource(R.string.detail_resume_left, left)

            episodeLabel -> stringResource(R.string.episode_play)

            else -> stringResource(R.string.hero_play)
        },
        icon = GlacierIcons.Play,
        primary = true,
        modifier = Modifier.focusRequester(focus),
    )
    if (left != null && item.kind != ItemKind.Series) {
        ActionButton(onClick = { viewModel.play(fromStart = true) }, label = stringResource(R.string.detail_from_start))
    }
}

@Composable
internal fun SeenButton(played: Boolean, onClick: () -> Unit) {
    ActionButton(
        onClick = onClick,
        icon = if (played) GlacierIcons.SeenFilled else GlacierIcons.Seen,
        iconMark = if (played) GlacierIcons.SeenMark else null,
        on = played,
        contentDescription = stringResource(
            if (played) R.string.action_mark_unwatched else R.string.action_mark_watched,
        ),
    )
}

/** Adds a movie or episode to a playlist. */
@Composable
private fun PlaylistButton(viewModel: DetailViewModel) {
    val focus = remember { FocusRequester() }
    val sheet by viewModel.musicActions.sheet.collectAsStateWithLifecycle()
    // Closing the sheet hands focus back here, as with the track chips.
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(sheet == null) {
        if (sheet != null) {
            opened = true
            return@LaunchedEffect
        }
        if (!opened) return@LaunchedEffect
        opened = false
        withFrameNanos { }
        ignoreErrors { focus.requestFocus() }
    }
    ActionButton(
        onClick = viewModel::addToPlaylist,
        icon = GlacierIcons.PlaylistAdd,
        contentDescription = stringResource(R.string.music_options_add_playlist),
        modifier = Modifier.focusRequester(focus),
    )
}

@Composable
private fun RowScope.TrackChips(
    state: DetailState,
    details: ItemDetails,
    viewModel: DetailViewModel,
) {
    val tracks = details.tracks
    val versions = details.versions
    if (tracks == null && versions.isEmpty()) return
    val versionFocus = remember { FocusRequester() }
    val audioFocus = remember { FocusRequester() }
    val subtitleFocus = remember { FocusRequester() }
    // Closing the sheet hands focus back to the chip that opened it; left alone,
    // it lands on the first button and the next OK would start playback.
    var opened by remember { mutableStateOf<TrackKind?>(null) }
    LaunchedEffect(state.trackPanel) {
        val panel = state.trackPanel
        if (panel != null) {
            opened = panel
            return@LaunchedEffect
        }
        val kind = opened ?: return@LaunchedEffect
        opened = null
        withFrameNanos { }
        val focus = when (kind) {
            TrackKind.Version -> versionFocus
            TrackKind.Audio -> audioFocus
            TrackKind.Subtitles -> subtitleFocus
        }
        ignoreErrors { focus.requestFocus() }
    }
    ActionDivider()
    val theatrical = stringResource(R.string.version_theatrical)
    val labels = remember(versions, theatrical) { versionLabels(versions, theatrical) }
    val version = state.selection?.versionId?.let { labels[it] }
    // A size ("2160p") always fits; the name of a cut may be long.
    val cutNames = versions.any { it.edition != null }
    val audio = tracks?.audio?.takeIf { it.isNotEmpty() }?.let { list ->
        trackChipContent(list.firstOrNull { it.index == state.selection?.audio }, subtitle = false)
    }
    val subtitles = tracks?.let {
        trackChipContent(
            it.subtitles.firstOrNull { track -> track.index == state.selection?.subtitle },
            subtitle = true,
        )
    }
    // The row may be short (episodes): the chips keep their width while they fit, else they share the rest in halves.
    // The version chip ("2160p") is short and keeps its width: the track chips give way. A cut's name stops at a width.
    Layout(
        content = {
            if (version != null) {
                TrackChip(
                    TrackChipContent(version, null),
                    icon = null,
                    onClick = { viewModel.openTracks(TrackKind.Version) },
                    modifier = Modifier.focusRequester(versionFocus),
                )
            }
            if (audio != null) {
                TrackChip(
                    audio,
                    icon = GlacierIcons.Speaker,
                    onClick = { viewModel.openTracks(TrackKind.Audio) },
                    modifier = Modifier.focusRequester(audioFocus),
                )
            }
            if (subtitles != null) {
                TrackChip(
                    subtitles,
                    icon = GlacierIcons.Subtitles,
                    onClick = { viewModel.openTracks(TrackKind.Subtitles) },
                    modifier = Modifier.focusRequester(subtitleFocus),
                )
            }
        },
        modifier = Modifier.weight(1f, fill = false),
    ) { chips, constraints ->
        val gap = CHIP_GAP.roundToPx() * (chips.size - 1)
        val natural = chips.map { it.maxIntrinsicWidth(constraints.maxHeight) }
        val versionMax = if (cutNames) VERSION_CHIP_MAX.roundToPx() else Int.MAX_VALUE
        val fixed = if (version != null) natural.first().coerceAtMost(versionMax) else 0
        val shared = if (version != null) natural.drop(1) else natural
        val room = (constraints.maxWidth - gap - fixed).coerceAtLeast(0)
        // Too wide together: a chip under an equal share keeps its width, the wider one gets what is left.
        val share = room / shared.size.coerceAtLeast(1)
        val small = shared.filter { it <= share }
        val rest = (room - small.sum()) / (shared.size - small.size).coerceAtLeast(1)
        val sharedWidths = if (shared.sum() <= room) shared else shared.map { if (it <= share) it else rest }
        val widths = if (version != null) listOf(fixed) + sharedWidths else sharedWidths
        val placeables = chips.mapIndexed { i, chip -> chip.measure(Constraints.fixedWidth(widths[i])) }
        val height = placeables.maxOf { it.height }
        layout(placeables.sumOf { it.width } + gap, height) {
            var x = 0
            placeables.forEach { chip ->
                chip.placeRelative(x, (height - chip.height) / 2)
                x += chip.width + CHIP_GAP.roundToPx()
            }
        }
    }
}

/** The widest a version chip with a cut's name gets ("Director's Cut" fits). */
private val VERSION_CHIP_MAX = 240.dp

/** The action row's spacing, kept between the track chips. */
private val CHIP_GAP = 14.dp

@Composable
private fun TrackSheet(
    kind: TrackKind,
    state: DetailState,
    details: ItemDetails,
    viewModel: DetailViewModel,
) {
    if (kind == TrackKind.Version) return VersionSheet(state, details, viewModel)
    val tracks = details.tracks ?: return
    val audio = kind == TrackKind.Audio
    val list = if (audio) tracks.audio else tracks.subtitles
    val (options, indices) = trackOptions(list, subtitle = !audio)
    val current = if (audio) state.selection?.audio else state.selection?.subtitle
    val prefix = sheetPrefix(details.item)
    TrackPanel(
        title = stringResource(if (audio) R.string.track_audio else R.string.track_subtitles),
        subtitle = prefix + " · " + stringResource(R.string.track_next_playback),
        options = options,
        selected = indices.indexOf(current).coerceAtLeast(0),
        onPick = { i -> viewModel.pickTrack(kind, indices[i]) },
        onDismiss = viewModel::closeTracks,
    )
}

/** The sheets name the title, an episode with its number. */
@Composable
private fun sheetPrefix(item: MediaItem): String = if (item.kind == ItemKind.Episode && item.episodeNumber != null) {
    stringResource(R.string.episode_badge, item.episodeNumber!!) + " · " + item.title
} else {
    item.title
}

/**
 * The title's files: "2160p", below it "HEVC · HDR · 58 GB". Cuts show their
 * name with the size as a pill: "Director's Cut" [1080p], "H.264 · 2 h 15 min · 20 GB".
 */
@Composable
private fun VersionSheet(
    state: DetailState,
    details: ItemDetails,
    viewModel: DetailViewModel,
) {
    val versions = details.versions
    val theatrical = stringResource(R.string.version_theatrical)
    val labels = remember(versions, theatrical) { versionLabels(versions, theatrical) }
    val context = LocalContext.current
    // Cuts differ in length; files of the same cut do not, so their length says nothing.
    val lengths = versions.map { it.runtimeMs?.let { ms -> ms / 60_000 } }
    val showLength = lengths.distinct().size > 1
    val cuts = versions.any { it.edition != null }
    val rows = versions.map { version ->
        val label = labels.getValue(version.id)
        val minutes = version.runtimeMs?.let { (it / 60_000).toInt() }
        val facts = listOfNotNull(
            version.sizeLabel.takeUnless { cuts || label.contains(it) },
            serverCodecText(version.videoCodec),
            qualityText(version.quality?.copy(uhd = false)),
            minutes?.takeIf { showLength }?.let { runtimeText(it) },
            version.sizeBytes?.let { Formatter.formatShortFileSize(context, it) },
        )
        TrackRow(
            label = if (cuts) label.replace(" ${version.sizeLabel}", "") else label,
            flag = null,
            facts = facts.joinToString(" · ").ifEmpty { null },
            marks = listOfNotNull(version.sizeLabel.takeIf { cuts }),
            full = label,
        )
    }
    val show = details.item.kind == ItemKind.Episode
    TrackPanel(
        title = stringResource(R.string.version),
        subtitle = sheetPrefix(
            details.item,
        ) + " · " + stringResource(if (show) R.string.version_for_show else R.string.version_for_movie),
        options = rows,
        selected = versions.indexOfFirst { it.id == state.selection?.versionId }.coerceAtLeast(0),
        onPick = { i -> viewModel.pickVersion(versions[i].id) },
        onDismiss = viewModel::closeTracks,
    )
}

/** Long-running shows have more seasons than fit the width, so the chips scroll. */
@OptIn(ExperimentalFoundationApi::class) // LocalBringIntoViewSpec
@Composable
private fun SeasonChips(
    state: DetailState,
    viewModel: DetailViewModel,
    groupFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    // One requester per chip: Right/Left entering the row lands on the selected one, and closing the options sheet on the one it was for.
    val chips = remember { mutableMapOf<UUID, FocusRequester>() }
    val scroll = rememberScrollState()
    var activeBounds by remember { mutableStateOf<IntRange?>(null) }
    val edge = with(LocalDensity.current) { PAGE_EDGE.dp.roundToPx() }
    // Show the selected season on arrival, even when it sits far to the right.
    LaunchedEffect(activeBounds, scroll.viewportSize) {
        val bounds = activeBounds ?: return@LaunchedEffect
        val viewport = scroll.viewportSize.takeIf { it > 0 } ?: return@LaunchedEffect
        if (bounds.first < scroll.value || bounds.last > scroll.value + viewport) {
            scroll.scrollTo((bounds.first + bounds.last) / 2 - viewport / 2)
        }
    }
    val sheetId = state.seasonSheet?.id
    var sheetWas by remember { mutableStateOf<UUID?>(null) }
    var restoreTarget by remember { mutableStateOf<UUID?>(null) }
    LaunchedEffect(sheetId) {
        if (sheetId != null) {
            sheetWas = sheetId
        } else {
            // Back from the sheet: the chip it was opened on takes the focus again.
            val chip = sheetWas?.let { chips[it] } ?: return@LaunchedEffect
            // Entering the row redirects to the selected chip (onEnter) unless a restore target is pending.
            restoreTarget = sheetWas
            sheetWas = null
            withFrameNanos { }
            ignoreErrors { chip.requestFocus() }
            restoreTarget = null
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberEdgeSpec(PAGE_EDGE)) {
        Row(
            modifier
                .padding(top = 54.dp, bottom = 20.dp)
                .focusRequester(groupFocus)
                .focusProperties {
                    onEnter =
                        { (restoreTarget ?: state.season?.id)?.let { id -> chips[id]?.requestFocus() } }
                }
                .focusGroup()
                .horizontalScroll(scroll)
                .padding(horizontal = PAGE_EDGE.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            state.seasons.forEach { season ->
                key(season.id) {
                    val selected = season.id == state.season?.id
                    val requester = remember { FocusRequester() }
                    DisposableEffect(season.id, requester) {
                        chips[season.id] = requester
                        onDispose { chips.remove(season.id) }
                    }
                    FilterChip(
                        label = season.number?.let { seasonLabel(it) } ?: season.name,
                        active = selected,
                        onClick = { viewModel.selectSeason(season) },
                        height = 50,
                        fontSize = 18,
                        onLongClick = { viewModel.openSeasonOptions(season) },
                        checked = season.played,
                        modifier = Modifier
                            .focusRequester(requester)
                            .then(
                                if (selected) {
                                    // Relative to the row's padded content; add the padding for scroll offsets.
                                    Modifier.onPlaced {
                                        activeBounds =
                                            (it.positionInParent().x.toInt() + edge).let { x -> x..x + it.size.width }
                                    }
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

/** A season's options (holding OK on its chip): for now marking it watched or unwatched. */
@Composable
private fun SeasonSheet(
    season: Season,
    showTitle: String,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
) {
    val first = remember(season.id) { FocusRequester() }
    OptionsPanel(
        title = season.number?.let { seasonLabel(it) } ?: season.name,
        subtitle = showTitle,
        onDismiss = onDismiss,
        first = first,
    ) {
        OptionRow(
            label = stringResource(if (season.played) R.string.season_mark_unwatched else R.string.season_mark_watched),
            description = stringResource(
                if (season.played) R.string.season_mark_unwatched_desc else R.string.season_mark_watched_desc,
            ),
            onClick = onToggle,
            icon = GlacierIcons.Seen,
            modifier = Modifier.focusRequester(first),
        )
    }
}

/**
 * Episodes of a season; the first entry lands on [focusIndex] (the first unwatched one), then
 * on the episode last focused. Another season starts over; coming back to the page does not.
 */
@Composable
private fun EpisodeRow(
    episodes: List<MediaItem>,
    focusIndex: Int,
    currentId: UUID?,
    seasonNumber: Int?,
    onClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    /** An episode to take the focus once, as soon as its card is there; [onAutoFocused] tells whether it did. */
    autoFocus: UUID? = null,
    onAutoFocused: (Boolean) -> Unit = {},
    groupFocus: FocusRequester? = null,
) {
    val rowState = rememberLazyListState()
    val target = remember { FocusRequester() }
    val focus = rememberRowFocus()
    // The season shown last (its first episode); saved, so a return from the back stack keeps the memory.
    var shownSeason by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(episodes, focusIndex, autoFocus) {
        val first = episodes.firstOrNull()?.id?.toString() ?: return@LaunchedEffect
        val wanted = autoFocus?.let { id -> episodes.indexOfFirst { it.id == id } }?.takeIf { it >= 0 }
        val remembered = if (wanted != null) {
            focus.reset()
            -1
        } else if (first == shownSeason) {
            episodes.indexOfFirst { it.id == focus.lastKey }
        } else {
            focus.reset()
            -1
        }
        shownSeason = first
        // The card must be composed for the redirect to find it.
        rowState.scrollToItem((if (remembered >= 0) remembered else focusIndex).coerceIn(0, episodes.lastIndex))
        if (autoFocus != null) {
            withFrameNanos { }
            onAutoFocused(
                wanted != null && wanted == focusIndex && runCatching { target.requestFocus() }.getOrDefault(false),
            )
        }
    }
    MediaRow(
        title = null,
        gap = 26,
        state = rowState,
        bottomPadding = 0,
        focus = focus,
        entry = target,
        groupFocus = groupFocus,
        modifier = modifier,
    ) {
        itemsIndexed(episodes, key = { _, episode -> episode.id }) { index, episode ->
            EpisodeCard(
                episode = episode,
                onClick = { onClick(episode) },
                current = episode.id == currentId,
                special = isInsertedSpecial(episode, seasonNumber),
                modifier = if (index == focusIndex) Modifier.focusRequester(target) else Modifier,
            )
        }
    }
}

@Composable
private fun EpisodeStill(episode: MediaItem) {
    val accent = LocalAccent.current.main
    val shape = RoundedCornerShape(GlacierShapes.RadiusMd)
    Box(
        Modifier
            .size(620.dp, 349.dp)
            .clip(shape)
            .border(1.dp, GlacierColors.GlassBorder2, shape),
    ) {
        Artwork(episode.thumbUrl, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.42f to Color.Transparent, 1f to Color(0xB805090F)),
            ),
        )
        episode.episodeNumber?.let {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 20.dp, top = 18.dp)
                    .height(36.dp)
                    .clip(PillShape)
                    .background(GlacierColors.GlassOnImage)
                    .border(1.dp, GlacierColors.GlassBorder2, PillShape)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.episode_badge, it),
                    style = GlacierText.body(16, FontWeight.Bold),
                    color = GlacierColors.Ice,
                )
            }
        }
        if (episode.played) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 20.dp, top = 18.dp)
                    .size(36.dp)
                    .clip(PillShape)
                    .background(accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    GlacierIcons.Check,
                    contentDescription = null,
                    tint = GlacierColors.Void,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        episode.progress?.let {
            ProgressBar(
                it,
                track = Color(0x42E8F4F7),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
                    .height(6.dp),
            )
        }
    }
}

/** Year · runtime (movies) or seasons and episodes (shows) · genre. */
@Composable
private fun mediaFacts(details: ItemDetails): List<String> {
    val item = details.item
    val middle = if (item.kind == ItemKind.Series) {
        listOfNotNull(
            details.seasonCount?.let { pluralStringResource(R.plurals.count_seasons, it, it) },
            details.episodeCount?.let { pluralStringResource(R.plurals.count_episodes, it, it) },
        ).joinToString(" · ").ifEmpty { null }
    } else {
        listOfNotNull(item.runtimeMinutes?.takeIf { it > 0 }?.let { runtimeText(it) }, endsAtText(item))
            .joinToString("  ·  ").ifEmpty { null }
    }
    return listOfNotNull(yearText(item), middle, item.genres.firstOrNull())
}

/** When the item would end if played now, from the resume point if there is one. Ticks with the clock. */
@Composable
private fun endsAtText(item: MediaItem): String? {
    val minutes =
        (if (item.progress != null) item.remainingMinutes else item.runtimeMinutes)?.takeIf { it > 0 } ?: return null
    val now by produceState(LocalTime.now()) {
        while (true) {
            delay(CLOCK_TICK_MS)
            value = LocalTime.now()
        }
    }
    return stringResource(R.string.detail_ends_at, now.plusMinutes(minutes.toLong()).format(ClockFormat))
}

private val ClockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private const val CLOCK_TICK_MS = 15_000L

/** The video format only, e.g. "4K HDR". Audio languages could grow the line without bound. */
private fun techLine(details: ItemDetails): String? = qualityText(details.item.quality)

@Composable
internal fun ErrorState(onRetry: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { ignoreErrors { focus.requestFocus() } }
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
    ) {
        Text(stringResource(R.string.detail_error), style = GlacierText.display(30), color = GlacierColors.Ice)
        PillButton(
            stringResource(R.string.action_retry),
            onClick = onRetry,
            primary = true,
            modifier = Modifier.focusRequester(focus),
        )
    }
}
