package io.github.glacier_jellyfin.androidtv.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.activity.watchedBy
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrItem
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrMediaType
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.KeyCap
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.SpinningDiamond
import io.github.glacier_jellyfin.androidtv.core.designsystem.SystemTextInput
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.navigation.LocalLibraryKinds
import io.github.glacier_jellyfin.androidtv.navigation.NavTarget
import io.github.glacier_jellyfin.androidtv.navigation.TopNav
import io.github.glacier_jellyfin.androidtv.requests.RequestPrompts
import io.github.glacier_jellyfin.androidtv.seerr.seerrStatusLabel
import io.github.glacier_jellyfin.androidtv.ui.CollectEvents
import io.github.glacier_jellyfin.androidtv.ui.InputField
import io.github.glacier_jellyfin.androidtv.ui.LocalCardSizes
import io.github.glacier_jellyfin.androidtv.ui.PosterCard
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import io.github.glacier_jellyfin.androidtv.ui.showsLock
import io.github.glacier_jellyfin.androidtv.ui.yearText

/** Design keypad: six columns of letters and digits, then keyboard, space and delete. */
private val KeypadRows = listOf("ABCDEF", "GHIJKL", "MNOPQR", "STUVWX", "YZ0123", "456789")
private const val KEYS_PER_ROW = 6
private const val KEY_WIDTH = 94
private const val KEY_HEIGHT = 76
private const val KEY_GAP = 12
private const val COLUMNS = 4

@Composable
fun SearchScreen(onNavigate: (UiEvent.Navigate) -> Unit, viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEvents(viewModel.events, onNavigate)
    val keyFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    val voiceFocus = remember { FocusRequester() }
    val voiceSearch = rememberVoiceSearch(onResult = viewModel::setQuery)
    var systemKeyboard by rememberSaveable { mutableStateOf(false) }
    // Focus returns to whichever control opened the system keyboard.
    var openedFromField by rememberSaveable { mutableStateOf(false) }
    var initialFocusDone by rememberSaveable { mutableStateOf(false) }
    // Back from a title lands on its card again, not on the first control.
    var lastOpened by rememberSaveable { mutableStateOf<String?>(null) }
    val restoreFocus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()

    LaunchedEffect(Unit) {
        withFrameNanos { }
        if (!initialFocusDone) {
            initialFocusDone = runCatching { keyFocus.requestFocus() }.isSuccess
            return@LaunchedEffect
        }
        val index = resultKeys(state).indexOf(lastOpened)
        if (index < 0) return@LaunchedEffect
        if (gridState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            gridState.scrollToItem(index)
            withFrameNanos { }
        }
        ignoreErrors { restoreFocus.requestFocus() }
    }

    // Back among the results first goes to the keypad, from there to the navigation bar.
    val navFocus = remember { FocusRequester() }
    var inResults by remember { mutableStateOf(false) }
    var inInput by remember { mutableStateOf(false) }
    BackHandler(enabled = inResults) { ignoreErrors { keyFocus.requestFocus() } }
    BackHandler(enabled = inInput) { ignoreErrors { navFocus.requestFocus() } }

    // The row of pending requests shows only while nothing is typed.
    val requests = state.requests.takeIf { state.query.isBlank() && state.resultsFor == null }.orEmpty()
    val requestRow = rememberRequestRow(requests, viewModel.requestActions, keyFocus, restoreFocus, lastOpened) {
        lastOpened = it
    }

    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(start = 80.dp, end = 80.dp, top = 150.dp),
            horizontalArrangement = Arrangement.spacedBy(56.dp),
        ) {
            Column(
                Modifier.width(620.dp).onFocusChanged {
                    inInput = it.hasFocus
                    if (it.hasFocus) requestRow.left()
                },
                verticalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                // Same field as sign-in: OK opens the system keyboard, Up reaches the top navigation.
                // While voice search is on, the field shows it instead of the query.
                val voice = voiceSearch?.state.field
                InputField(
                    label = null,
                    icon = if (voice != null) GlacierIcons.Mic else GlacierIcons.Search,
                    value = voice?.transcript ?: state.query,
                    placeholder = stringResource(voice?.placeholder ?: R.string.search_placeholder),
                    editing = voice?.active ?: systemKeyboard,
                    onClick = {
                        openedFromField = true
                        systemKeyboard = true
                    },
                    focusRequester = fieldFocus,
                    down = if (voiceSearch != null) voiceFocus else keyFocus,
                    showTag = voice == null,
                    pulsingIcon = voice?.pulsing == true,
                )
                if (voiceSearch != null) {
                    VoiceKey(
                        voiceSearch,
                        modifier = Modifier.focusRequester(voiceFocus).focusProperties { down = keyFocus },
                    )
                }
                Keypad(
                    query = state.query,
                    onQueryChange = viewModel::setQuery,
                    onSystemKeyboard = {
                        openedFromField = false
                        systemKeyboard = true
                    },
                    firstKeyFocus = keyFocus,
                )
            }
            Results(
                state = state,
                requestRow = requestRow,
                gridState = gridState,
                lastOpened = lastOpened,
                restoreFocus = restoreFocus,
                onOpen = { item ->
                    lastOpened = item.resultKey
                    viewModel.open(item)
                },
                onOpenSeerr = { item ->
                    lastOpened = item.resultKey
                    viewModel.open(item)
                },
                onRetry = viewModel::retry,
                modifier = Modifier.weight(1f).onFocusChanged { inResults = it.hasFocus },
            )
        }

        TopNav(
            active = NavTarget.Search,
            kinds = LocalLibraryKinds.current,
            userName = state.userName,
            onSelect = viewModel::onNav,
            focusRequester = navFocus,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 34.dp)
                .onFocusChanged { if (it.hasFocus) requestRow.left() },
        )

        RequestPrompts(viewModel.requestActions)
    }

    // Declared last, so that it wins over the handlers above.
    BackHandler(enabled = voiceSearch?.state != null) { voiceSearch?.close() }

    SystemTextInput(
        text = state.query,
        onTextChange = viewModel::setQuery,
        open = systemKeyboard,
        onClose = {
            systemKeyboard = false
            (if (openedFromField) fieldFocus else keyFocus).requestFocus()
        },
    )
}

@Composable
private fun VoiceKey(voice: VoiceSearch, modifier: Modifier) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    KeyCap(
        onClick = voice::onVoiceKey,
        width = span(KEYS_PER_ROW),
        height = KEY_HEIGHT,
        modifier = modifier.onFocusChanged {
            // Moving on ends voice search. A paused activity, as under the permission dialog, is no move.
            val moved = !it.hasFocus && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (moved && voice.state != null) voice.close()
        },
        active = voice.state.field?.active == true,
    ) { color ->
        Row(
            Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // The label names the key.
            Icon(GlacierIcons.Mic, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
            Text(
                stringResource(voice.state.keyAction.label),
                style = GlacierText.body(23, FontWeight.SemiBold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Keypad(
    query: String,
    onQueryChange: (String) -> Unit,
    onSystemKeyboard: () -> Unit,
    firstKeyFocus: FocusRequester,
) {
    Column(verticalArrangement = Arrangement.spacedBy(KEY_GAP.dp)) {
        KeypadRows.forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP.dp)) {
                row.forEachIndexed { index, char ->
                    KeyCap(
                        onClick = { onQueryChange(typeChar(query, char)) },
                        width = KEY_WIDTH,
                        height = KEY_HEIGHT,
                        modifier = if (rowIndex == 0 && index == 0) {
                            Modifier.focusRequester(firstKeyFocus)
                        } else {
                            Modifier
                        },
                    ) { color -> Text(char.toString(), style = GlacierText.display(24), color = color) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP.dp)) {
            KeyCap(onClick = onSystemKeyboard, width = span(2), height = KEY_HEIGHT) { color ->
                Icon(
                    GlacierIcons.Keyboard,
                    contentDescription = stringResource(R.string.keyboard_system),
                    tint = color,
                    modifier = Modifier.size(30.dp),
                )
            }
            KeyCap(
                onClick = { if (query.isNotEmpty() && !query.endsWith(' ')) onQueryChange("$query ") },
                width = span(3),
                height = KEY_HEIGHT,
            ) { color ->
                Text(
                    stringResource(R.string.keyboard_space),
                    style = GlacierText.body(23, FontWeight.SemiBold),
                    color = color,
                )
            }
            KeyCap(onClick = { onQueryChange(query.dropLast(1)) }, width = KEY_WIDTH, height = KEY_HEIGHT) { color ->
                Icon(
                    GlacierIcons.Backspace,
                    contentDescription = stringResource(R.string.keyboard_delete),
                    tint = color,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

private fun span(keys: Int) = KEY_WIDTH * keys + KEY_GAP * (keys - 1)

/** Keys show capitals; typed text is capitalised per word so it reads like a title. */
internal fun typeChar(query: String, char: Char): String {
    val wordStart = query.isEmpty() || query.last() == ' '
    return query + if (wordStart) char.uppercaseChar() else char.lowercaseChar()
}

@Composable
private fun Results(
    state: SearchState,
    requestRow: RequestRow,
    gridState: LazyGridState,
    lastOpened: String?,
    restoreFocus: FocusRequester,
    onOpen: (MediaItem) -> Unit,
    onOpenSeerr: (SeerrItem) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(22.dp)) {
        RequestRowContent(requestRow)
        val count = state.results.size + state.seerr.size
        val title = when {
            state.resultsFor == null -> stringResource(R.string.search_suggestions)
            else -> pluralStringResource(R.plurals.search_results, count, count, state.resultsFor)
        }
        Text(
            title,
            style = GlacierText.display(28),
            color = GlacierColors.Ice,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        when {
            state.failed -> Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Text(stringResource(R.string.search_error), style = GlacierText.body(21), color = GlacierColors.Mist)
                PillButton(stringResource(R.string.action_retry), onClick = onRetry)
            }

            (state.loading || state.seerrLoading) && count == 0 -> Box(
                Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) { SpinningDiamond(60) }

            state.resultsFor != null && count == 0 -> Text(
                stringResource(R.string.search_none, state.resultsFor),
                style = GlacierText.body(21),
                color = GlacierColors.Mist,
                modifier = Modifier.padding(vertical = 60.dp),
            )

            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(COLUMNS),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp),
                // Room for the focus ring and scale on the edges.
                contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 60.dp),
                modifier = Modifier.width((LocalCardSizes.current.posterWidth * COLUMNS + 26 * (COLUMNS - 1) + 24).dp),
            ) {
                val firstKey = resultKeys(state).firstOrNull()
                fun Modifier.restoring(key: String) = this
                    .then(if (key == lastOpened) Modifier.focusRequester(restoreFocus) else Modifier)
                    .then(
                        if (key == firstKey) {
                            Modifier.focusRequester(requestRow.below)
                        } else {
                            Modifier
                        },
                    )
                    .onFocusChanged { if (it.isFocused) requestRow.left() }
                items(state.results, key = { it.resultKey }) { item ->
                    ResultCard(item, onClick = { onOpen(item) }, modifier = Modifier.restoring(item.resultKey))
                }
                items(state.seerr, key = { it.resultKey }) { item ->
                    SeerrCard(item, onClick = { onOpenSeerr(item) }, modifier = Modifier.restoring(item.resultKey))
                }
            }
        }
    }
}

@Composable
private fun ResultCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    if (item.kind == ItemKind.Album) {
        // Design: albums show title and artist under a square cover.
        PosterCard(
            imageUrl = item.posterUrl,
            caption = item.parentTitle.orEmpty(),
            onClick = onClick,
            modifier = modifier,
            square = true,
            title = item.title,
        )
    } else {
        // Title above the year, laid out like the album cards.
        PosterCard(
            imageUrl = item.posterUrl,
            caption = yearText(item).orEmpty(),
            onClick = onClick,
            modifier = modifier,
            title = item.title,
            locked = item.showsLock(),
            watchers = item.watchedBy(),
        )
    }
}

/** A title from Seerr: what it is and where its request stands. */
@Composable
private fun SeerrCard(
    item: SeerrItem,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val kind = stringResource(if (item.type == SeerrMediaType.Movie) R.string.seerr_movie else R.string.seerr_show)
    PosterCard(
        imageUrl = item.posterUrl,
        caption = listOfNotNull(item.year?.toString(), kind).joinToString(" · "),
        onClick = onClick,
        modifier = modifier,
        title = item.title,
        tag = stringResource(seerrStatusLabel(item.status)),
    )
}

private val MediaItem.resultKey: String get() = id.toString()
private val SeerrItem.resultKey: String get() = "seerr-$type-$tmdbId"

/** Grid keys in display order: library hits, then Seerr's. */
private fun resultKeys(state: SearchState) = state.results.map { it.resultKey } + state.seerr.map { it.resultKey }
