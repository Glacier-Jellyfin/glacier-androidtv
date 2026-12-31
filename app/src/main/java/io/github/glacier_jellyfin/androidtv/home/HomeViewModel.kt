package io.github.glacier_jellyfin.androidtv.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.glacier_jellyfin.androidtv.activity.withoutHidden
import io.github.glacier_jellyfin.androidtv.channels.HomeLaunches
import io.github.glacier_jellyfin.androidtv.core.data.ParentalControl
import io.github.glacier_jellyfin.androidtv.core.data.SessionManager
import io.github.glacier_jellyfin.androidtv.core.data.media.ActivityEntry
import io.github.glacier_jellyfin.androidtv.core.data.media.ActivityRepository
import io.github.glacier_jellyfin.androidtv.core.data.media.ActivityTitle
import io.github.glacier_jellyfin.androidtv.core.data.media.AgeFilter
import io.github.glacier_jellyfin.androidtv.core.data.media.DetailRepository
import io.github.glacier_jellyfin.androidtv.core.data.media.HomeContent
import io.github.glacier_jellyfin.androidtv.core.data.media.HomeRepository
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.media.Library
import io.github.glacier_jellyfin.androidtv.core.data.media.LibraryKind
import io.github.glacier_jellyfin.androidtv.core.data.media.LiveChannel
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import io.github.glacier_jellyfin.androidtv.core.data.media.MusicTrack
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestsRepository
import io.github.glacier_jellyfin.androidtv.core.data.media.pendingRequests
import io.github.glacier_jellyfin.androidtv.core.data.media.watchedByOthers
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackRepository
import io.github.glacier_jellyfin.androidtv.core.data.settings.ActivitySettings
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeRow
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeSettings
import io.github.glacier_jellyfin.androidtv.core.data.settings.SettingsRepository
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightSource
import io.github.glacier_jellyfin.androidtv.core.jellyfin.runSuspendCatching
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.music.MusicController
import io.github.glacier_jellyfin.androidtv.navigation.DetailRoute
import io.github.glacier_jellyfin.androidtv.navigation.FolderRoute
import io.github.glacier_jellyfin.androidtv.navigation.LibraryRoute
import io.github.glacier_jellyfin.androidtv.navigation.LiveTvPlayerRoute
import io.github.glacier_jellyfin.androidtv.navigation.MusicRoute
import io.github.glacier_jellyfin.androidtv.navigation.NavTarget
import io.github.glacier_jellyfin.androidtv.navigation.PlayerRoute
import io.github.glacier_jellyfin.androidtv.navigation.navEvent
import io.github.glacier_jellyfin.androidtv.navigation.routeFor
import io.github.glacier_jellyfin.androidtv.parental.PinGate
import io.github.glacier_jellyfin.androidtv.requests.RequestActions
import io.github.glacier_jellyfin.androidtv.requests.RequestsGate
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.serializer.toUUIDOrNull

data class HomeState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val content: HomeContent? = null,
    val spotlight: List<MediaItem> = emptyList(),
    val userName: String = "",
    val settings: HomeSettings = HomeSettings(),
    /** Cards of "What others are watching", already without the people Settings › Activity hides. */
    val activity: List<ActivityTitle> = emptyList(),
    val activityAvatars: Boolean = true,
    /** Cards of "My open requests"; empty while the row is off or the requests gate is closed. */
    val requests: List<SeerrRequest> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: HomeRepository,
    private val sessions: SessionManager,
    private val settings: SettingsRepository,
    private val parental: ParentalControl,
    private val ageFilter: AgeFilter,
    playback: PlaybackRepository,
    private val details: DetailRepository,
    private val music: MusicController,
    private val activityFeed: ActivityRepository,
    private val requestsGate: RequestsGate,
    requestsRepository: SeerrRequestsRepository,
    launches: HomeLaunches,
) : ViewModel() {

    private val _state = MutableStateFlow(
        HomeState(
            userName = sessions.session.value?.user?.name.orEmpty(),
            settings = settings.settings.value.home,
            activityAvatars = settings.settings.value.activity.avatars,
        ),
    )
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private var activityEntries: List<ActivityEntry>? = null

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val pin = PinGate(viewModelScope, parental) { _events.send(it) }

    val requestActions = RequestActions(viewModelScope, requestsRepository) { _events.send(it) }

    init {
        // A title picked on the Android TV home screen opens on top of Home.
        sessions.session.value?.let { launches.take(it.server.id, it.user.userId) }?.let { launch ->
            viewModelScope.launch { _events.send(UiEvent.Navigate(DetailRoute(launch.itemId))) }
        }
        load()
        loadActivity()
        // The first load comes from here, even with the row off: it settles whether requests can be shown at all.
        viewModelScope.launch {
            var first = true
            requestsGate.changes.collect {
                if (first || requestsRowShown()) loadRequests()
                first = false
            }
        }
        // An age limit set or lifted, or Seerr found later.
        viewModelScope.launch {
            requestsGate.open.collect { open ->
                if (!open) _state.update { it.copy(requests = emptyList()) } else refreshRequests()
            }
        }
        // Back from the player: "continue watching" and progress bars follow what was just watched.
        viewModelScope.launch {
            playback.stopped.collect {
                refresh()
                loadActivity(fresh = true)
            }
        }
        // Marked watched or unwatched on a detail page.
        viewModelScope.launch {
            details.playedChanged.collect {
                refresh()
                loadActivity(fresh = true)
            }
        }
        // Added to or removed from the favorites on a detail page.
        viewModelScope.launch { details.favoriteChanged.collect { refreshFavorites() } }
        // Settings › Home changed: only the spotlight follows.
        viewModelScope.launch {
            settings.settings.map { it.home }.distinctUntilChanged().collect { home ->
                if (home == _state.value.settings) return@collect
                _state.update { it.copy(settings = home) }
                refreshRequests()
                _state.value.content?.let { content -> updateSpotlight(content) }
            }
        }
        // Settings › Activity changed: the row filters the feed it has anew.
        viewModelScope.launch {
            settings.settings.map { it.activity }.distinctUntilChanged().collect { applyActivity(it) }
        }
        // "On now" follows the guide: once a programme on the rows is over, the channels load anew.
        viewModelScope.launch {
            while (true) {
                delay(LIVE_CHECK_MS)
                val channels = _state.value.content?.liveChannels.orEmpty()
                val now = System.currentTimeMillis()
                if (channels.any { channel -> channel.now?.let { it.endMs <= now } == true }) refreshLive()
            }
        }
    }

    private fun requestsRowShown(): Boolean = settings.settings.value.home.homeRows(emptyList())
        .any { it.row == HomeRow.Requests && it.shown }

    /** The requests are only read while their row shows; the repository keeps them for a moment. */
    fun refreshRequests() {
        if (requestsRowShown()) loadRequests()
    }

    private fun loadRequests() {
        // Not cancelling an earlier read: the repository lines them up and keeps the result.
        viewModelScope.launch {
            // A failed read leaves the row as it is.
            val requests = requestsGate.list() ?: return@launch
            _state.update { it.copy(requests = requests.pendingRequests()) }
        }
    }

    /**
     * The activity row, apart from the rest of home: it never delays or breaks it, and a feed that
     * cannot be read just leaves the row out. [fresh] drops the cached feed, for after something was played.
     */
    private fun loadActivity(fresh: Boolean = false) {
        viewModelScope.launch {
            if (fresh) activityFeed.invalidate()
            runSuspendCatching { activityFeed.feed() }
                .onSuccess { entries ->
                    activityEntries = entries
                    applyActivity(settings.settings.value.activity)
                }
                .onFailure { Log.w(TAG, "Loading the activity failed", it) }
        }
    }

    private fun applyActivity(activity: ActivitySettings) {
        val self = sessions.session.value?.user?.userId?.toUUIDOrNull()
        val titles = if (self == null) {
            emptyList()
        } else {
            watchedByOthers(activityEntries.orEmpty().withoutHidden(activity.hiddenUsers, self), self)
        }
        _state.update { it.copy(activity = titles, activityAvatars = activity.avatars) }
    }

    /** An episode or movie opens its page, a home video plays, a show card opens the show. */
    fun openActivity(title: ActivityTitle) {
        val item = title.item
        when {
            title.seriesId != null -> navigate(DetailRoute(title.seriesId.toString()))
            item.kind == ItemKind.Other -> play(item)
            else -> openDetails(item)
        }
    }

    /** Only the Live TV rows; the rest of the page stays as it is. */
    private fun refreshLive() {
        viewModelScope.launch {
            runSuspendCatching { repository.liveChannels() }
                .onSuccess { channels ->
                    _state.update {
                        it.copy(
                            content = it.content?.copy(liveChannels = channels),
                        )
                    }
                }
                .onFailure { Log.w(TAG, "Refreshing Live TV failed", it) }
        }
    }

    /** Reloads in the background: no spinner, and what is on screen stays if it fails. */
    private fun refresh() {
        viewModelScope.launch {
            runSuspendCatching { repository.load() }
                .onSuccess { content ->
                    _state.update { it.copy(content = content) }
                    // Only "continue watching" follows what was just watched; the other sources stay put.
                    if (SpotlightSource.ContinueWatching in _state.value.settings.spotlightSources) {
                        updateSpotlight(content)
                    }
                }
                .onFailure { Log.w(TAG, "Refreshing home failed", it) }
        }
    }

    /** Only the favorites row; the rest of the page stays as it is. */
    private fun refreshFavorites() {
        viewModelScope.launch {
            runSuspendCatching { repository.favorites() }
                .onSuccess { favorites -> _state.update { it.copy(content = it.content?.copy(favorites = favorites)) } }
                .onFailure { Log.w(TAG, "Refreshing favorites failed", it) }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            runSuspendCatching { repository.load() }
                .onSuccess { content ->
                    val spotlight = spotlightOf(content, _state.value.settings)
                    _state.update { it.copy(loading = false, content = content, spotlight = spotlight) }
                }
                .onFailure { error ->
                    Log.w(TAG, "Loading home failed", error)
                    _state.update { it.copy(loading = false, failed = true) }
                }
        }
    }

    private suspend fun updateSpotlight(content: HomeContent) {
        val spotlight = spotlightOf(content, _state.value.settings)
        _state.update { it.copy(spotlight = spotlight) }
    }

    /** What Settings › Home asks for; if the server cannot be asked, "continue watching" stands in. */
    private suspend fun spotlightOf(content: HomeContent, settings: HomeSettings): List<MediaItem> = try {
        repository.spotlight(settings, content.continueWatching)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Loading the spotlight failed", e)
        if (settings.spotlightSources.isEmpty()) {
            emptyList()
        } else {
            content.continueWatching.filter { it.backdropUrl != null }.take(settings.spotlightCount.count)
        }
    }

    fun toggleFavorite(item: MediaItem) {
        val favorite = !item.isFavorite
        updateItem(item.id) { it.copy(isFavorite = favorite) }
        viewModelScope.launch {
            runSuspendCatching { repository.setFavorite(item.id, favorite) }
                .onSuccess { refreshFavorites() }
                .onFailure {
                    Log.w(TAG, "Changing favorite failed", it)
                    updateItem(item.id) { current -> current.copy(isFavorite = !favorite) }
                }
        }
    }

    private fun updateItem(id: UUID, change: (MediaItem) -> MediaItem) = _state.update { state ->
        val map = { item: MediaItem -> if (item.id == id) change(item) else item }
        state.copy(
            spotlight = state.spotlight.map(map),
            content = state.content?.let { content ->
                content.copy(
                    continueWatching = content.continueWatching.map(map),
                    latest = content.latest.map { (library, items) -> library to items.map(map) },
                    favorites = content.favorites.map(map),
                )
            },
        )
    }

    /** Starts at once, so the age limit is checked here rather than on a detail page. */
    fun play(item: MediaItem) = pin.openTitle(
        ageFilter,
        id = item.id,
        name = item.title,
        rating = item.officialRating,
        parents = listOfNotNull(item.seriesId),
    ) {
        if (item.kind != ItemKind.Series) {
            navigate(PlayerRoute(item.id.toString()))
            return@openTitle
        }
        // A show has no file of its own: its next episode plays, as on its page. With none
        // (all watched, say), the page opens to pick one.
        viewModelScope.launch {
            val next = runSuspendCatching { details.nextEpisode(item.id) }.getOrNull()
            navigate(if (next != null) PlayerRoute(next.id.toString()) else DetailRoute(item.id.toString()))
        }
    }

    fun openDetails(item: MediaItem) = navigate(routeFor(item))

    /** A favorite song: all of them play, from this one, and the player opens; [title] names the queue. */
    fun playFavorite(track: MusicTrack, title: String) {
        val favorites = _state.value.content?.favoriteSongs ?: return
        music.playTracks(kind = null, title = title, tracks = favorites, startTrackId = track.id.toString())
        navigate(MusicRoute())
    }

    /** Design: episodes open their episode page, movies start playing. */
    fun openContinueWatching(item: MediaItem) = if (item.kind == ItemKind.Episode) openDetails(item) else play(item)

    /** Tunes in full screen; Back comes back here. */
    fun playChannel(channel: LiveChannel) = navigate(LiveTvPlayerRoute(channel.id.toString(), handBack = false))

    fun openLibrary(library: Library) = navigate(
        if (library.kind == LibraryKind.HomeVideos) {
            FolderRoute(library.id.toString(), library.name)
        } else {
            LibraryRoute(library.kind.name, library.id.toString(), title = library.name)
        },
    )

    fun onNav(target: NavTarget) {
        val event = sessions.navEvent(target, current = NavTarget.Home) ?: return
        viewModelScope.launch { _events.send(event) }
    }

    private fun navigate(route: Any) {
        viewModelScope.launch { _events.send(UiEvent.Navigate(route)) }
    }

    private companion object {
        const val TAG = "Home"
        const val LIVE_CHECK_MS = 30_000L
    }
}
