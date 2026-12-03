package io.github.glacier_jellyfin.androidtv.favorites

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.activity.watchedBy
import io.github.glacier_jellyfin.androidtv.core.data.media.Favorites
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import io.github.glacier_jellyfin.androidtv.core.data.settings.FavoriteRow
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.SpinningDiamond
import io.github.glacier_jellyfin.androidtv.core.designsystem.blockKeysWhile
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.navigation.LocalLibraryKinds
import io.github.glacier_jellyfin.androidtv.navigation.NavTarget
import io.github.glacier_jellyfin.androidtv.navigation.TopNav
import io.github.glacier_jellyfin.androidtv.parental.PinDialog
import io.github.glacier_jellyfin.androidtv.parental.showsLock
import io.github.glacier_jellyfin.androidtv.ui.CollectEvents
import io.github.glacier_jellyfin.androidtv.ui.ContinueCard
import io.github.glacier_jellyfin.androidtv.ui.MediaRow
import io.github.glacier_jellyfin.androidtv.ui.PAGE_EDGE
import io.github.glacier_jellyfin.androidtv.ui.PosterCard
import io.github.glacier_jellyfin.androidtv.ui.RecordingCard
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import io.github.glacier_jellyfin.androidtv.ui.requestFocusUntilHeld
import io.github.glacier_jellyfin.androidtv.ui.yearText

/** Everything marked with the heart: a row per kind, empty kinds left out. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun FavoritesScreen(onNavigate: (UiEvent.Navigate) -> Unit, viewModel: FavoritesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val pinPrompt by viewModel.pin.prompt.collectAsStateWithLifecycle()
    CollectEvents(viewModel.events, onNavigate)
    val listFocus = remember { FocusRequester() }
    // Back among the rows first goes up to the navigation bar. The page keeps its place below.
    val navFocus = remember { FocusRequester() }
    var inList by remember { mutableStateOf(false) }
    BackHandler(enabled = inList) { ignoreErrors { navFocus.requestFocus() } }
    // Back from a title lands on its card again; the first time on the first card.
    var lastFocus by rememberSaveable { mutableStateOf<String?>(null) }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    // The card that holds the focus right now, and whether the way back has landed. Until it has, a card the
    // focus system picks on its own (the first one composed) is not where the user left from.
    var focusedNow by remember { mutableStateOf<String?>(null) }
    var landed by remember { mutableStateOf(false) }
    fun Modifier.remembered(key: String): Modifier = this
        .focusRequester(requesters.getOrPut(key) { FocusRequester() })
        .onFocusChanged {
            if (it.isFocused) {
                focusedNow = key
                if (landed) lastFocus = key
            }
        }
    val favorites = state.favorites
    LaunchedEffect(favorites != null) {
        if (favorites == null) return@LaunchedEffect
        try {
            if (rows.none { favorites.has(it) }) return@LaunchedEffect
            // The cards exist a few frames late, so ask until the card holds the focus.
            val target = lastFocus
            val restored = if (target == null) {
                withFrameNanos { }
                false
            } else {
                requestFocusUntilHeld(
                    holds = { focusedNow == target },
                    request = { requesters[target]?.let { ignoreErrors { it.requestFocus() } } },
                )
            }
            if (!restored) ignoreErrors { listFocus.requestFocus() }
        } finally {
            landed = true
        }
    }

    // A loader covers the page: the remote must not reach the navigation or anything else behind it.
    Box(Modifier.fillMaxSize().blockKeysWhile(state.loading && favorites == null, takeFocus = true)) {
        when {
            state.loading && favorites == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                SpinningDiamond(110)
            }

            state.failed && favorites == null -> Message(
                text = stringResource(R.string.favorites_error),
                button = stringResource(R.string.action_retry),
                onClick = viewModel::load,
            )

            favorites == null -> Unit

            rows.none {
                favorites.has(it)
            } -> Message(
                text = stringResource(R.string.favorites_empty),
                body = stringResource(R.string.favorites_empty_body),
            )

            else -> {
                val songsTitle = stringResource(R.string.favorites_songs)
                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .onFocusChanged { inList = it.hasFocus }
                        .focusRequester(listFocus)
                        .focusRestorer(),
                ) {
                    item(key = "title") {
                        Text(
                            stringResource(R.string.nav_favorites),
                            style = GlacierText.display(50),
                            color = GlacierColors.Ice,
                            modifier = Modifier.padding(start = PAGE_EDGE.dp, top = 150.dp, bottom = 8.dp),
                        )
                    }
                    rows.filter { favorites.has(it) }.forEach { row ->
                        item(key = row.name) {
                            if (row == FavoriteRow.Songs) {
                                MediaRow(title = songsTitle) {
                                    items(favorites.songs, key = { it.id }) { track ->
                                        PosterCard(
                                            imageUrl = track.coverUrl,
                                            caption = track.artist.orEmpty(),
                                            title = track.title,
                                            square = true,
                                            onClick = { viewModel.play(track, songsTitle) },
                                            modifier = Modifier.remembered(track.id.toString()),
                                        )
                                    }
                                }
                            } else if (row == FavoriteRow.Recordings) {
                                MediaRow(title = stringResource(row.title)) {
                                    items(favorites.recordings, key = { it.id }) { recording ->
                                        RecordingCard(
                                            recording,
                                            // As under Live TV: a recording plays.
                                            onClick = { viewModel.play(recording) },
                                            modifier = Modifier.remembered(recording.id.toString()),
                                        )
                                    }
                                }
                            } else {
                                MediaRow(title = stringResource(row.title)) {
                                    items(favorites.titles(row), key = { it.id }) { item ->
                                        FavoriteCard(
                                            item,
                                            onClick = { viewModel.open(item) },
                                            modifier = Modifier.remembered(item.id.toString()),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // Room below the last row.
                    item(key = "end") { Spacer(Modifier.height(64.dp)) }
                }
            }
        }

        TopNav(
            active = NavTarget.Favorites,
            kinds = LocalLibraryKinds.current,
            userName = state.userName,
            onSelect = viewModel::onNav,
            down = listFocus,
            focusRequester = navFocus,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 34.dp),
        )

        pinPrompt?.let { PinDialog(it, onKey = viewModel.pin::key, onDismiss = viewModel.pin::dismiss) }
    }
}

/** Heading of a row on the favorites page, also its name in Settings. */
@get:StringRes
val FavoriteRow.title: Int
    get() = when (this) {
        FavoriteRow.Movies -> R.string.library_movies
        FavoriteRow.Shows -> R.string.library_shows
        FavoriteRow.Episodes -> R.string.favorites_episodes
        FavoriteRow.Albums -> R.string.scope_albums
        FavoriteRow.Artists -> R.string.scope_artists
        FavoriteRow.Songs -> R.string.favorites_songs
        FavoriteRow.Recordings -> R.string.livetv_recordings
    }

/** The titles of a row; songs are [Favorites.songs]. */
private fun Favorites.titles(row: FavoriteRow): List<MediaItem> = when (row) {
    FavoriteRow.Movies -> movies
    FavoriteRow.Shows -> shows
    FavoriteRow.Episodes -> episodes
    FavoriteRow.Albums -> albums
    FavoriteRow.Artists -> artists
    FavoriteRow.Songs -> emptyList()
    FavoriteRow.Recordings -> recordings
}

private fun Favorites.has(row: FavoriteRow): Boolean = if (row == FavoriteRow.Songs) {
    songs.isNotEmpty()
} else {
    titles(row).isNotEmpty()
}

@Composable
private fun FavoriteCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    when (item.kind) {
        // An episode shows its still, under the show's name, like "Continue watching".
        ItemKind.Episode -> ContinueCard(
            title = item.parentTitle ?: item.title,
            subtitle = episodeLine(item),
            imageUrl = item.thumbUrl ?: item.showThumbUrl ?: item.posterUrl,
            progress = item.progress,
            onClick = onClick,
            modifier = modifier,
            locked = item.showsLock(),
            watchers = item.watchedBy(),
        )

        ItemKind.Album, ItemKind.Artist -> PosterCard(
            imageUrl = item.posterUrl,
            caption = item.parentTitle.orEmpty(),
            title = item.title,
            square = true,
            onClick = onClick,
            modifier = modifier,
        )

        else -> PosterCard(
            imageUrl = item.posterUrl,
            caption = listOfNotNull(yearText(item), item.genres.firstOrNull()).joinToString(" · "),
            title = item.title,
            badge = item.unwatchedCount,
            locked = item.showsLock(),
            watchers = item.watchedBy(),
            onClick = onClick,
            modifier = modifier,
        )
    }
}

@Composable
private fun episodeLine(item: MediaItem): String {
    val season = item.seasonNumber
    val episode = item.episodeNumber
    val number = if (season != null && episode != null) {
        stringResource(R.string.episode_short, season, episode)
    } else {
        null
    }
    return listOfNotNull(number, item.title).joinToString(" · ")
}

/** Nothing to show: a line, an explanation and maybe a button, in the middle of the page. */
@Composable
private fun Message(
    text: String,
    body: String? = null,
    button: String? = null,
    onClick: () -> Unit = {},
) {
    val focus = remember { FocusRequester() }
    if (button != null) LaunchedEffect(Unit) { ignoreErrors { focus.requestFocus() } }
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Text(text, style = GlacierText.display(30), color = GlacierColors.Ice)
        if (body != null) Text(body, style = GlacierText.body(20), color = GlacierColors.Mist)
        if (button != null) {
            PillButton(
                button,
                onClick = onClick,
                primary = true,
                modifier = Modifier.focusRequester(focus),
            )
        }
    }
}
