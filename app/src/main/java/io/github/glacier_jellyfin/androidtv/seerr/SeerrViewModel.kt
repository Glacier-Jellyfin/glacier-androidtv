package io.github.glacier_jellyfin.androidtv.seerr

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrDetails
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrMediaType
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrPerson
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrQuota
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRepository
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestResult
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestsRepository
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.navigation.PersonRoute
import io.github.glacier_jellyfin.androidtv.navigation.RequestsRoute
import io.github.glacier_jellyfin.androidtv.navigation.SeerrRoute
import io.github.glacier_jellyfin.androidtv.navigation.TrailerRoute
import io.github.glacier_jellyfin.androidtv.requests.OwnRequests
import io.github.glacier_jellyfin.androidtv.requests.RequestActions
import io.github.glacier_jellyfin.androidtv.requests.RequestsGate
import io.github.glacier_jellyfin.androidtv.requests.ownRequests
import io.github.glacier_jellyfin.androidtv.requests.toggledSeasons
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SeerrState(
    val details: SeerrDetails? = null,
    val failed: Boolean = false,
    /** Seasons ticked for the request; all requestable ones to begin with. */
    val selected: Set<Int> = emptySet(),
    val sending: Boolean = false,
    /** The request limit for this kind of title; null when Seerr sets none. */
    val quota: SeerrQuota? = null,
    /** The requests gate is open: the user's own requests show and "Seerr" leads to their page. */
    val requestsOpen: Boolean = false,
    /** The user's own requests for this title. */
    val own: OwnRequests = OwnRequests(),
    /** Counts the own requests that went away, so the page places the focus anew. */
    val removed: Int = 0,
)

@HiltViewModel
class SeerrViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: SeerrRepository,
    private val gate: RequestsGate,
    requests: SeerrRequestsRepository,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<SeerrRoute>()
    private val type = SeerrMediaType.valueOf(route.type)

    private val _state = MutableStateFlow(SeerrState())
    val state: StateFlow<SeerrState> = _state.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val actions = RequestActions(viewModelScope, requests) { _events.send(it) }

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch { gate.open.collect { open -> _state.update { it.copy(requestsOpen = open) } } }
        viewModelScope.launch { gate.changes.drop(1).collect { load() } }
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(failed = false) }
            try {
                val (details, own) = coroutineScope {
                    val own = async { gate.list() }
                    repository.details(type, route.tmdbId) to own.await()
                }
                val selected = details.seasons.filter { it.requestable }.mapTo(HashSet()) { it.number }
                _state.update { state ->
                    // A soft failure keeps what was known.
                    val now = own?.let { ownRequests(it, type, route.tmdbId) }
                        ?: state.own.takeIf { gate.isOpen }
                        ?: OwnRequests()
                    val kept = now.active.mapTo(HashSet()) { it.id }
                    val lost = state.own.active.any { it.id !in kept }
                    state.copy(
                        details = details,
                        selected = selected,
                        own = now,
                        removed = if (lost) state.removed + 1 else state.removed,
                    )
                }
                if (details.requestable) {
                    val quota = repository.quota(type)
                    _state.update { it.copy(quota = quota) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Loading $type ${route.tmdbId} failed", e)
                _state.update { it.copy(failed = true) }
            }
        }
    }

    fun toggleSeason(number: Int) = _state.update {
        it.copy(selected = if (number in it.selected) it.selected - number else it.selected + number)
    }

    fun toggleAllSeasons() = _state.update {
        it.copy(selected = toggledSeasons(it.details?.seasons.orEmpty(), it.selected))
    }

    fun playTrailer() {
        viewModelScope.launch {
            _events.send(
                UiEvent.Navigate(TrailerRoute(seerrType = type.name, tmdbId = route.tmdbId)),
            )
        }
    }

    fun openRequests() {
        viewModelScope.launch { _events.send(UiEvent.Navigate(RequestsRoute, upward = true)) }
    }

    fun openPerson(person: SeerrPerson) {
        val route = PersonRoute(
            fromTitle = _state.value.details?.item?.title,
            role = person.role,
            tmdbId = person.tmdbId,
            name = person.name,
        )
        viewModelScope.launch { _events.send(UiEvent.Navigate(route)) }
    }

    fun request() {
        val current = _state.value
        val details = current.details ?: return
        if (current.sending || !details.requestable) return
        if (type == SeerrMediaType.Tv && current.selected.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(sending = true) }
            val result = try {
                repository.request(type, route.tmdbId, current.selected.sorted())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Request for $type ${route.tmdbId} failed", e)
                SeerrRequestResult.Failed
            }
            _state.update { it.copy(sending = false) }
            when (result) {
                SeerrRequestResult.Sent -> {
                    _events.send(UiEvent.Toast(R.string.seerr_requested, listOf(details.item.title)))
                    load()
                }

                SeerrRequestResult.NotAllowed -> _events.send(UiEvent.Toast(R.string.seerr_not_allowed))

                SeerrRequestResult.QuotaUsedUp -> _events.send(UiEvent.Toast(R.string.seerr_quota_used_up))

                SeerrRequestResult.AlreadyRequested -> {
                    _events.send(UiEvent.Toast(R.string.seerr_already_requested))
                    load()
                }

                SeerrRequestResult.Failed -> _events.send(UiEvent.Toast(R.string.seerr_request_failed))
            }
        }
    }

    private companion object {
        const val TAG = "SeerrPage"
    }
}
