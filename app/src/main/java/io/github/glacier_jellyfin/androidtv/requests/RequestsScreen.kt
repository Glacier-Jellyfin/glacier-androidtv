package io.github.glacier_jellyfin.androidtv.requests

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.activity.ActivityFocus
import io.github.glacier_jellyfin.androidtv.activity.ActivityMessage
import io.github.glacier_jellyfin.androidtv.activity.rememberActivityFocus
import io.github.glacier_jellyfin.androidtv.activity.remembered
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.SpinningDiamond
import io.github.glacier_jellyfin.androidtv.core.designsystem.blockKeysWhile
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.navigation.LocalLibraryKinds
import io.github.glacier_jellyfin.androidtv.navigation.NavTarget
import io.github.glacier_jellyfin.androidtv.navigation.TopNav
import io.github.glacier_jellyfin.androidtv.ui.CollectEvents
import io.github.glacier_jellyfin.androidtv.ui.MediaRow
import io.github.glacier_jellyfin.androidtv.ui.PAGE_EDGE
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import io.github.glacier_jellyfin.androidtv.ui.page.ErrorState
import io.github.glacier_jellyfin.androidtv.ui.requestFocusUntilHeld

/**
 * The user's own Seerr requests in rows by where they stand, under the navigation bar.
 * Back among the rows goes up to the bar first.
 */
@Composable
fun RequestsScreen(onNavigate: (UiEvent.Navigate) -> Unit, viewModel: RequestsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val prompt by viewModel.actions.prompt.collectAsStateWithLifecycle()
    CollectEvents(viewModel.events, onNavigate)
    val navFocus = remember { FocusRequester() }
    var inList by remember { mutableStateOf(false) }
    var inNav by remember { mutableStateOf(false) }
    BackHandler(enabled = inList) { ignoreErrors { navFocus.requestFocus() } }
    LifecycleResumeEffect(Unit) {
        viewModel.resumed()
        onPauseOrDispose { }
    }

    val listState = rememberLazyListState()
    val focus = rememberActivityFocus()
    // Leaving the page moves the focus around on its way out, which must not count as the card to come back to.
    LifecycleResumeEffect(focus) { onPauseOrDispose { focus.freeze() } }
    val groups = requestGroups(state.requests.orEmpty())
    val shown = groups.filter { it.second.isNotEmpty() }
    val names = shown.map { it.first.name }
    // From a panel or dialog opening until its card has the focus again: focus moves meanwhile are not the user's.
    var held by remember { mutableStateOf(false) }
    val move = rememberFocusMove(groups.map { group -> group.second.map { it.id } }) {
        focus.last?.substringAfter('/')?.toIntOrNull().takeUnless { inNav && !held }
    }
    // Set while composing, before the effects below read the place to go to.
    val change = remember(move) {
        move?.also {
            val row = shown.firstOrNull { group -> group.second.any { request -> request.id == it.target } }
            if (row != null) focus.last = "${row.first.name}/${it.target}"
            // The focus Compose picks when the card goes must not overwrite the place.
            focus.freeze()
        }
    }
    LaunchedEffect(change) {
        if (change == null) return@LaunchedEffect
        if (change.target == null) {
            withFrameNanos { }
            ignoreErrors { navFocus.requestFocus() }
            focus.follow()
        } else if (focus.focusLast()) {
            focus.follow()
        } else {
            focus.restore(listState, names)
        }
    }
    // Back from a title lands on its card; the first time on the first card.
    LaunchedEffect(state.loading, names.isNotEmpty()) {
        if (state.loading) return@LaunchedEffect
        if (names.isNotEmpty()) {
            focus.restore(listState, names)
        } else if (state.requests != null) {
            ignoreErrors { navFocus.requestFocus() }
        }
    }
    // A closed panel or dialog gives the focus back to its card.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(prompt == null) {
        if (prompt != null) {
            held = true
            focus.freeze()
        } else if (held) {
            focus.focusLast()
            held = false
            // The panel can open the title page: then the freeze of leaving this one stays.
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) focus.follow()
        }
    }

    Box(Modifier.fillMaxSize().blockKeysWhile(state.loading, takeFocus = true)) {
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                SpinningDiamond(110)
            }

            state.requests == null -> ErrorState(viewModel::retry, stringResource(R.string.library_error))

            shown.isEmpty() -> ActivityMessage(
                text = stringResource(R.string.requests_empty),
                body = stringResource(R.string.requests_empty_body),
            )

            else -> RequestRows(
                shown,
                listState,
                focus,
                viewModel.actions,
                Modifier.onFocusChanged { inList = it.hasFocus },
            )
        }

        TopNav(
            active = NavTarget.Requests,
            kinds = LocalLibraryKinds.current,
            userName = state.userName,
            onSelect = viewModel::onNav,
            // Loading, error and empty have no list to go down to.
            down = focus.list.takeIf { !state.loading && shown.isNotEmpty() },
            focusRequester = navFocus,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 34.dp)
                .onFocusChanged { inNav = it.hasFocus },
        )

        RequestPrompts(viewModel.actions)
    }
}

/**
 * Focuses the remembered card where it is. Unlike [ActivityFocus.restore] this scrolls nothing, so a row
 * on screen does not jump under the navigation bar. It asks until the card holds the focus, as a row that
 * had lost it sends the first request to its first card. False when the card is not there.
 */
private suspend fun ActivityFocus.focusLast(): Boolean = requestFocusUntilHeld(
    holds = { onLast },
    // Read on each try: a move may change the card meanwhile.
    request = { last?.let { ignoreErrors { requester(it).requestFocus() } } },
    frames = FOCUS_LAST_FRAMES,
)

@Composable
private fun RequestRows(
    groups: List<Pair<RequestGroup, List<SeerrRequest>>>,
    listState: LazyListState,
    focus: ActivityFocus,
    actions: RequestActions,
    modifier: Modifier,
) {
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focus.list)
            .focusRestorer(),
    ) {
        item(key = "title") {
            Text(
                stringResource(R.string.requests_title),
                style = GlacierText.display(50),
                color = GlacierColors.Ice,
                modifier = Modifier.padding(start = PAGE_EDGE.dp, top = 150.dp, bottom = 8.dp),
            )
        }
        groups.forEach { (group, requests) ->
            item(key = group.name) {
                MediaRow(title = stringResource(group.title)) {
                    items(requests, key = { it.id }) { request ->
                        RequestCard(
                            request,
                            tag = openRequestTag(request.state)?.let { stringResource(it) },
                            onClick = { actions.open(request) },
                            onLongClick = { actions.options(request) },
                            modifier = Modifier.remembered(focus, group.name, request.id.toString()),
                        )
                    }
                }
            }
        }
        // Room below the last row.
        item(key = "end") { Spacer(Modifier.height(64.dp)) }
    }
}

/** Frames to ask for the remembered card, enough for the second request its row needs. */
private const val FOCUS_LAST_FRAMES = 6
