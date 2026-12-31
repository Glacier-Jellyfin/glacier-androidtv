package io.github.glacier_jellyfin.androidtv.requests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.glacier_jellyfin.androidtv.core.data.SessionManager
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestsRepository
import io.github.glacier_jellyfin.androidtv.navigation.NavTarget
import io.github.glacier_jellyfin.androidtv.navigation.navEvent
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RequestsState(
    val loading: Boolean = true,
    /** Null until the list was read once. */
    val requests: List<SeerrRequest>? = null,
    val userName: String = "",
)

@HiltViewModel
class RequestsViewModel @Inject constructor(
    private val gate: RequestsGate,
    repository: SeerrRequestsRepository,
    private val sessions: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(RequestsState(userName = sessions.session.value?.user?.name.orEmpty()))
    val state: StateFlow<RequestsState> = _state.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val actions = RequestActions(viewModelScope, repository) { _events.send(it) }

    private var loadJob: Job? = null
    private var resumes = 0

    init {
        // Hands over its current value first, which is the first load.
        viewModelScope.launch { gate.changes.collect { load() } }
    }

    /** The page is shown again: read anew, but not on the first time, when it loads anyway. */
    fun resumed() {
        if (resumes++ > 0) load(force = true)
    }

    fun retry() {
        _state.update { it.copy(loading = true) }
        load(force = true)
    }

    private fun load(force: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val requests = gate.list(force)
            // A failed reload leaves what is on screen.
            _state.update { it.copy(loading = false, requests = requests ?: it.requests) }
        }
    }

    fun onNav(target: NavTarget) {
        val event = sessions.navEvent(target, current = NavTarget.Requests) ?: return
        viewModelScope.launch { _events.send(event) }
    }
}
