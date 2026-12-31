package io.github.glacier_jellyfin.androidtv.requests

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestsRepository
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrWithdrawResult
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.OptionRow
import io.github.glacier_jellyfin.androidtv.core.designsystem.OptionsPanel
import io.github.glacier_jellyfin.androidtv.ui.ConfirmDeleteDialog
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What is open over a page for a request. */
sealed interface RequestPrompt {
    /** The panel of a card. */
    data class Options(val request: SeerrRequest) : RequestPrompt

    /** Which of several requests for one title to withdraw. */
    data class Pick(val requests: List<SeerrRequest>) : RequestPrompt
    data class Confirm(val request: SeerrRequest) : RequestPrompt
}

/** What a view model lets the user do with their requests; [send] delivers its events. */
class RequestActions(
    private val scope: CoroutineScope,
    private val repository: SeerrRequestsRepository,
    private val send: suspend (UiEvent) -> Unit,
) {
    private val _prompt = MutableStateFlow<RequestPrompt?>(null)
    val prompt: StateFlow<RequestPrompt?> = _prompt.asStateFlow()

    private var sending = false

    fun open(request: SeerrRequest) {
        dismiss()
        scope.launch { send(UiEvent.Navigate(requestRoute(request))) }
    }

    fun options(request: SeerrRequest) {
        _prompt.value = RequestPrompt.Options(request)
    }

    /** Asks before withdrawing, after asking which one when there are several. */
    fun withdraw(requests: List<SeerrRequest>) {
        val only = requests.singleOrNull()
        _prompt.value = when {
            only != null -> RequestPrompt.Confirm(only)
            requests.isNotEmpty() -> RequestPrompt.Pick(requests)
            else -> null
        }
    }

    fun confirm() {
        val request = (_prompt.value as? RequestPrompt.Confirm)?.request ?: return
        dismiss()
        if (sending) return
        sending = true
        scope.launch {
            val result = repository.withdraw(request.id)
            sending = false
            // A success needs no words: the change is on screen.
            when (result) {
                SeerrWithdrawResult.Success -> Unit
                SeerrWithdrawResult.NotAllowed -> send(UiEvent.Toast(R.string.requests_withdraw_not_allowed))
                SeerrWithdrawResult.Failed -> send(UiEvent.Toast(R.string.requests_withdraw_failed))
            }
        }
    }

    fun dismiss() {
        _prompt.value = null
    }
}

/** The panel and the confirmation of [actions], over the whole page. */
@Composable
fun RequestPrompts(actions: RequestActions) {
    val prompt by actions.prompt.collectAsStateWithLifecycle()
    when (val current = prompt) {
        is RequestPrompt.Options -> OptionsPrompt(current.request, actions)
        is RequestPrompt.Pick -> PickPrompt(current.requests, actions)
        is RequestPrompt.Confirm -> ConfirmPrompt(current.request, actions)
        null -> Unit
    }
}

@Composable
private fun OptionsPrompt(request: SeerrRequest, actions: RequestActions) {
    val first = remember { FocusRequester() }
    OptionsPanel(
        title = request.title,
        subtitle = requestKindText(request) + " · " + stringResource(requestStateText(request.state)),
        onDismiss = actions::dismiss,
        first = first,
    ) {
        OptionRow(
            stringResource(R.string.requests_open_page),
            stringResource(R.string.requests_open_page_sub),
            { actions.open(request) },
            Modifier.focusRequester(first),
            GlacierIcons.Info,
        )
        if (request.canRemove) {
            OptionRow(
                stringResource(R.string.requests_withdraw),
                stringResource(R.string.requests_withdraw_sub),
                { actions.withdraw(listOf(request)) },
                icon = GlacierIcons.Trash,
            )
        }
    }
}

@Composable
private fun PickPrompt(requests: List<SeerrRequest>, actions: RequestActions) {
    val first = remember { FocusRequester() }
    OptionsPanel(
        title = requests.first().title,
        subtitle = stringResource(R.string.requests_withdraw),
        onDismiss = actions::dismiss,
        first = first,
    ) {
        requests.forEachIndexed { index, request ->
            OptionRow(
                if (request.seasons.isEmpty()) requestKindText(request) else seasonNames(request.seasons),
                stringResource(R.string.requests_withdraw_sub),
                { actions.withdraw(listOf(request)) },
                if (index == 0) Modifier.focusRequester(first) else Modifier,
                GlacierIcons.Trash,
            )
        }
    }
}

@Composable
private fun ConfirmPrompt(request: SeerrRequest, actions: RequestActions) {
    val body = if (request.seasons.isEmpty()) {
        stringResource(R.string.requests_withdraw_body, request.title)
    } else {
        stringResource(R.string.requests_withdraw_body_seasons, request.title, seasonNames(request.seasons))
    }
    val running = stringResource(R.string.requests_withdraw_running)
    ConfirmDeleteDialog(
        title = stringResource(R.string.requests_withdraw_title),
        body = if (downloadMayRun(request.state)) joinSentences(body, running) else body,
        confirmLabel = stringResource(R.string.requests_withdraw_confirm),
        onConfirm = actions::confirm,
        onDismiss = actions::dismiss,
    )
}
