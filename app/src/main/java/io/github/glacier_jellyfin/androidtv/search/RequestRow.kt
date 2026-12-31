package io.github.glacier_jellyfin.androidtv.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.requests.RequestActions
import io.github.glacier_jellyfin.androidtv.requests.RequestCard
import io.github.glacier_jellyfin.androidtv.requests.openRequestTag
import io.github.glacier_jellyfin.androidtv.requests.rememberFocusMove
import io.github.glacier_jellyfin.androidtv.ui.requestFocusUntilHeld

/** The row "My open requests" above the suggestions, with its own memory of where the focus was. */
internal class RequestRow(
    val requests: List<SeerrRequest>,
    val actions: RequestActions,
    /** The card to come back to from its title page gets this one. */
    val restoreFocus: FocusRequester,
    val lastOpened: String?,
    val onOpened: (String) -> Unit,
    /** For the first result, which takes over when the row empties. */
    val below: FocusRequester,
    val requesters: MutableMap<Int, FocusRequester>,
    val focused: (Int) -> Unit,
    /** The focus went somewhere else on the page. */
    val left: () -> Unit,
)

private const val REQUEST_KEY = "request-"

@Composable
internal fun rememberRequestRow(
    requests: List<SeerrRequest>,
    actions: RequestActions,
    keypad: FocusRequester,
    restoreFocus: FocusRequester,
    lastOpened: String?,
    onOpened: (String) -> Unit,
): RequestRow {
    val requesters = remember { mutableMapOf<Int, FocusRequester>() }
    val below = remember { FocusRequester() }
    // The card the focus was last on, until it goes elsewhere on the page; a dialog does not count.
    var anchor by rememberSaveable { mutableStateOf<Int?>(null) }
    var focusedNow by remember { mutableStateOf<Int?>(null) }

    // From a panel or dialog opening until its card has the focus again: focus moves meanwhile are not the user's.
    var held by remember { mutableStateOf(false) }

    // Follows the anchor, which a move may change while this still retries.
    suspend fun focusAnchor() = requestFocusUntilHeld(
        holds = { anchor == null || focusedNow == anchor },
        request = { anchor?.let(requesters::get)?.let { ignoreErrors { it.requestFocus() } } },
    )
    val move = rememberFocusMove(listOf(requests.map { it.id })) { anchor }
    LaunchedEffect(move) {
        val change = move ?: return@LaunchedEffect
        val target = change.target
        if (target != null) {
            // The focus Compose picks when the card goes does not count either.
            held = true
            anchor = target
            focusAnchor()
            held = false
            return@LaunchedEffect
        }
        anchor = null
        withFrameNanos { }
        if (!runCatching { below.requestFocus() }.getOrDefault(false)) ignoreErrors { keypad.requestFocus() }
    }
    val prompt by actions.prompt.collectAsStateWithLifecycle()
    LaunchedEffect(prompt == null) {
        if (prompt != null) {
            held = true
        } else if (held) {
            focusAnchor()
            held = false
        }
    }
    return RequestRow(
        requests,
        actions,
        restoreFocus,
        lastOpened,
        onOpened,
        below,
        requesters,
        focused = {
            if (!held) anchor = it
            focusedNow = it
        },
        left = {
            if (!held) anchor = null
            focusedNow = null
        },
    )
}

/** Nothing when no request is waiting for approval. */
@Composable
internal fun RequestRowContent(row: RequestRow) {
    if (row.requests.isEmpty()) return
    // Back from the title page of a card.
    LaunchedEffect(Unit) {
        if (row.lastOpened?.startsWith(REQUEST_KEY) != true) return@LaunchedEffect
        withFrameNanos { }
        ignoreErrors { row.restoreFocus.requestFocus() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.requests_mine), style = GlacierText.display(28), color = GlacierColors.Ice)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(26.dp),
            // Room for the focus ring and scale on the edges, as in the grid below.
            contentPadding = PaddingValues(12.dp),
        ) {
            items(row.requests, key = { it.id }) { request ->
                val key = "$REQUEST_KEY${request.id}"
                val focus = remember { row.requesters.getOrPut(request.id) { FocusRequester() } }
                RequestCard(
                    request,
                    tag = openRequestTag(request.state)?.let { stringResource(it) },
                    onClick = {
                        row.onOpened(key)
                        row.actions.open(request)
                    },
                    onLongClick = {
                        row.onOpened(key)
                        row.actions.options(request)
                    },
                    modifier = Modifier
                        .focusRequester(focus)
                        .then(
                            if (key == row.lastOpened) Modifier.focusRequester(row.restoreFocus) else Modifier,
                        )
                        .onFocusChanged { if (it.isFocused) row.focused(request.id) },
                )
            }
        }
    }
}
