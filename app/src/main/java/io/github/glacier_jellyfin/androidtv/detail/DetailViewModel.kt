package io.github.glacier_jellyfin.androidtv.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.activity.ActivityWatchers
import io.github.glacier_jellyfin.androidtv.core.data.ParentalControl
import io.github.glacier_jellyfin.androidtv.core.data.media.AgeFilter
import io.github.glacier_jellyfin.androidtv.core.data.media.CastMember
import io.github.glacier_jellyfin.androidtv.core.data.media.DetailRepository
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemDetails
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.media.LibraryKind
import io.github.glacier_jellyfin.androidtv.core.data.media.LibraryRef
import io.github.glacier_jellyfin.androidtv.core.data.media.LibraryScope
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import io.github.glacier_jellyfin.androidtv.core.data.media.MusicRepository
import io.github.glacier_jellyfin.androidtv.core.data.media.MusicTrack
import io.github.glacier_jellyfin.androidtv.core.data.media.Season
import io.github.glacier_jellyfin.androidtv.core.data.media.TrackSelection
import io.github.glacier_jellyfin.androidtv.core.data.media.TrackSelections
import io.github.glacier_jellyfin.androidtv.core.data.media.Watchers
import io.github.glacier_jellyfin.androidtv.core.data.media.buildWatchers
import io.github.glacier_jellyfin.androidtv.core.data.media.forVersion
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackRepository
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSource
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackStop
import io.github.glacier_jellyfin.androidtv.core.data.settings.RememberedTracks
import io.github.glacier_jellyfin.androidtv.core.data.settings.ServerPreferencesRepository
import io.github.glacier_jellyfin.androidtv.core.data.settings.SettingsRepository
import io.github.glacier_jellyfin.androidtv.core.data.settings.closestTrack
import io.github.glacier_jellyfin.androidtv.core.data.settings.lastTracksOf
import io.github.glacier_jellyfin.androidtv.core.data.settings.rememberedTracks
import io.github.glacier_jellyfin.androidtv.core.data.settings.showKey
import io.github.glacier_jellyfin.androidtv.core.data.settings.toKey
import io.github.glacier_jellyfin.androidtv.core.jellyfin.runSuspendCatching
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.music.MusicActions
import io.github.glacier_jellyfin.androidtv.music.MusicController
import io.github.glacier_jellyfin.androidtv.music.MusicTarget
import io.github.glacier_jellyfin.androidtv.navigation.DetailRoute
import io.github.glacier_jellyfin.androidtv.navigation.LibraryRoute
import io.github.glacier_jellyfin.androidtv.navigation.MusicRoute
import io.github.glacier_jellyfin.androidtv.navigation.PersonRoute
import io.github.glacier_jellyfin.androidtv.navigation.PlayerRoute
import io.github.glacier_jellyfin.androidtv.navigation.TrailerRoute
import io.github.glacier_jellyfin.androidtv.navigation.routeFor
import io.github.glacier_jellyfin.androidtv.parental.PinGate
import io.github.glacier_jellyfin.androidtv.player.VersionChooser
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import io.github.glacier_jellyfin.androidtv.ui.tracks.TrackKind
import java.util.UUID
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val details: ItemDetails? = null,
    /** Shows: all seasons and the one whose episodes are listed. */
    val seasons: List<Season> = emptyList(),
    val season: Season? = null,
    /** Episodes of [season] for shows; of the same season for an episode page. */
    val episodes: List<MediaItem> = emptyList(),
    /** Episode to focus in the episode row: the first unwatched one. */
    val focusEpisode: Int = 0,
    /** The season whose options sheet is open (holding OK on its chip). */
    val seasonSheet: Season? = null,
    val similar: List<MediaItem> = emptyList(),
    /** Movies of a collection, in release order. */
    val collectionItems: List<MediaItem> = emptyList(),
    /** Next episode to play for a show. */
    val nextEpisode: MediaItem? = null,
    val selection: TrackSelection? = null,
    val trackPanel: TrackKind? = null,
    /** Songs of an album or playlist. */
    val musicTracks: List<MusicTrack> = emptyList(),
    /** Theme song to play behind a movie or show; cleared once it has played, so coming back stays quiet. */
    val themeSong: PlaybackSource? = null,
    /** Albums of an artist, newest first. */
    val artistAlbums: List<MediaItem> = emptyList(),
    /** Music videos of an artist. */
    val artistVideos: List<MediaItem> = emptyList(),
    /** Videos of a playlist (its songs are in [musicTracks]). */
    val playlistVideos: List<MediaItem> = emptyList(),
    /** The library the title is in, for the breadcrumb; null until found, or when it has none. */
    val library: LibraryRef? = null,
    /** A show page opened for an episode: it takes the focus once the episode row is there. */
    val episodeFocus: UUID? = null,
    /** The page waits for the episode row, so its focus can start there: the loader stays until then. */
    val awaitingEpisode: Boolean = false,
    /** The title stays locked (PIN dialog dismissed, or hidden for this profile): leave the page. */
    val leave: Boolean = false,
) {
    val item: MediaItem? get() = details?.item
}

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: DetailRepository,
    private val trackSelections: TrackSelections,
    private val music: MusicRepository,
    private val playback: PlaybackRepository,
    private val settings: SettingsRepository,
    private val serverPreferences: ServerPreferencesRepository,
    private val parental: ParentalControl,
    private val ageFilter: AgeFilter,
    private val musicPlayback: MusicController,
    private val versions: VersionChooser,
    private val activityWatchers: ActivityWatchers,
) : ViewModel() {

    private var itemId: UUID = UUID.fromString(savedStateHandle.toRoute<DetailRoute>().itemId)

    /** Theme song area known from the route, before the page has loaded. */
    val routeThemeArea: String? = savedStateHandle.toRoute<DetailRoute>().themeArea

    /** The season a show opens on, when its page was opened for one (a season in a collection). */
    private val routeSeasonId: UUID? = savedStateHandle.toRoute<DetailRoute>().seasonId?.let(UUID::fromString)

    private val routeFocusEpisode: UUID? = savedStateHandle.toRoute<DetailRoute>().focusEpisodeId?.let(UUID::fromString)

    /** Settings › Appearance: a collection's movies and shows in one row. */
    val collectionMoviesWithShows: Boolean get() = settings.settings.value.appearance.collectionMoviesWithShows
    private var themeSongLoaded = false

    private val _state = MutableStateFlow(
        DetailState(episodeFocus = routeFocusEpisode, awaitingEpisode = routeFocusEpisode != null),
    )
    val state: StateFlow<DetailState> = _state.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val pin = PinGate(viewModelScope, parental) { _events.send(it) }

    val musicActions = MusicActions(
        scope = viewModelScope,
        controller = musicPlayback,
        music = music,
        toast = { _events.send(it) },
        onPlaylistChanged = { id ->
            if (id == itemId &&
                _state.value.item?.kind == ItemKind.Playlist
            ) {
                reloadPlaylist()
            }
        },
    )

    /** Who of the other people watched what, for the line under the facts; empty when Settings › Activity switches it off. */
    val watchedBy: StateFlow<Watchers> = combine(
        activityWatchers.entries,
        settings.settings.map { it.activity.detail }.distinctUntilChanged(),
    ) { entries, enabled -> if (enabled) buildWatchers(entries, self = null) else Watchers.None }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), Watchers.None)

    init {
        load()
        if (settings.settings.value.activity.detail) viewModelScope.launch { activityWatchers.refresh() }
        viewModelScope.launch { playback.stopped.collect(::refresh) }
        // Something else marked watched or not (a movie of this collection, an episode of this show):
        // the page follows. This page's own item it already shows as changed.
        viewModelScope.launch {
            repository.playedChanged.collect { id ->
                if (id != itemId) refresh(PlaybackStop(id, positionMs = 0, watched = false))
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            try {
                val loaded = repository.details(itemId)
                if (ageFilter.isLocked(itemId, listOfNotNull(loaded.seriesId))) {
                    askPin(loaded)
                    return@launch
                }
                val similarAsync = async { runSuspendCatching { repository.similar(itemId) }.getOrDefault(emptyList()) }
                val (details, selection) = withVersion(loaded)
                if (details.item.kind == ItemKind.MusicVideo) {
                    _events.send(UiEvent.Navigate(MusicRoute(itemId.toString()), replace = true))
                    return@launch
                }
                _state.update { it.copy(details = details, selection = selection) }
                resolveLibrary(details.item)
                when (details.item.kind) {
                    ItemKind.Series -> loadSeries(details)

                    ItemKind.Episode -> loadSeasonOf(details)

                    ItemKind.Collection -> loadCollection(details)

                    ItemKind.Album -> _state.update { it.copy(musicTracks = music.albumTracks(itemId)) }

                    ItemKind.Playlist -> {
                        val videos = runSuspendCatching { repository.playlistVideos(itemId) }.getOrDefault(emptyList())
                        _state.update {
                            it.copy(
                                musicTracks = music.playlistQueue(itemId),
                                playlistVideos = videos.filterNot { v -> v.kind == ItemKind.MusicVideo },
                            )
                        }
                    }

                    ItemKind.Artist -> {
                        val videos = runSuspendCatching { repository.artistVideos(itemId) }.getOrDefault(emptyList())
                        _state.update { it.copy(artistAlbums = music.artistAlbums(itemId), artistVideos = videos) }
                    }

                    else -> Unit
                }
                if (details.item.kind == ItemKind.Movie || details.item.kind == ItemKind.Series) loadThemeSong()
                val withSimilar = details.item.kind in setOf(
                    ItemKind.Movie,
                    ItemKind.Series,
                    ItemKind.Album,
                    ItemKind.MusicVideo,
                )
                _state.update {
                    it.copy(
                        loading = false,
                        awaitingEpisode = false,
                        similar = if (withSimilar) similarAsync.await() else emptyList(),
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Loading details failed", e)
                _state.update { it.copy(loading = false, failed = true, awaitingEpisode = false) }
            }
        }
    }

    /** Finds the library of [item] beside the rest of the page: its breadcrumb level stays plain until then. */
    private fun resolveLibrary(item: MediaItem) {
        if (_state.value.library != null) return
        val kind = when (item.kind) {
            ItemKind.Movie -> LibraryKind.Movies
            ItemKind.Series, ItemKind.Episode -> LibraryKind.Shows
            ItemKind.Album, ItemKind.Artist, ItemKind.Playlist -> LibraryKind.Music
            else -> return
        }
        // Artists and playlists belong to no one library: the music of every library.
        if (item.kind == ItemKind.Artist || item.kind == ItemKind.Playlist) {
            _state.update { it.copy(library = LibraryRef(null, kind, null)) }
            return
        }
        viewModelScope.launch {
            val library = runSuspendCatching { repository.library(item.id, kind) }
                .onFailure { Log.w(TAG, "Finding the library failed", it) }
                .getOrNull()
            if (library != null) _state.update { it.copy(library = library) }
        }
    }

    /**
     * The details as the file that plays shows them (tracks, picture format), and what plays of it.
     * A title with one file stays as it is.
     */
    private suspend fun withVersion(details: ItemDetails): Pair<ItemDetails, TrackSelection?> {
        val versionId = trackSelections.get(details.item.id)?.versionId ?: versions.choose(details)?.id
        val shown = details.forVersion(versionId)
        return shown to selectionOf(shown, versionId)
    }

    /**
     * What plays: a choice made for this title, else the last title's tracks
     * where they apply (as the player takes them over), else the server's defaults.
     */
    private suspend fun selectionOf(details: ItemDetails, versionId: String?): TrackSelection? {
        trackSelections.get(details.item.id)?.let { return it }
        val tracks = details.tracks ?: return versionId?.let { TrackSelection(null, null, it) }
        val preferences = serverPreferences.preferences.value ?: serverPreferences.refresh()
        val remembered = preferences?.let {
            rememberedTracks(
                settings.current().showTracks[details.showKey()],
                it,
                tracks,
            )
        }
        val audio = remembered?.audio ?: tracks.defaultAudio
        val subtitle = when (val index = remembered?.subtitle) {
            // Under the last title's audio, not the server's default: a forced pick stays forced under its own language.
            null -> tracks.subtitleFor(audio)

            RememberedTracks.SUBTITLES_OFF -> null

            else -> index
        }
        return TrackSelection(audio, subtitle, versionId)
    }

    private var refreshJob: Job? = null

    /**
     * After playback stopped at [stop]: watched state, resume point, episodes and next episode follow,
     * quietly, without the loading state. A show's pages move to the episode that was playing
     * (or the next one, once it was watched to the end), even when autoplay went on past the opened one.
     */
    private fun refresh(stop: PlaybackStop) {
        if (_state.value.details == null) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            try {
                var loaded = repository.details(itemId)
                val target = when (loaded.item.kind) {
                    ItemKind.Series -> episodeAfter(stop, loaded.item.id)
                    ItemKind.Episode -> episodeAfter(stop, loaded.seriesId)
                    else -> null
                }
                if (loaded.item.kind == ItemKind.Episode && target != null && target.item.id != itemId) {
                    itemId = target.item.id
                    loaded = target
                }
                val (details, selection) = withVersion(loaded)
                _state.update { it.copy(details = details, selection = selection) }
                when (details.item.kind) {
                    ItemKind.Series -> {
                        val seasons = repository.seasons(details.item.id)
                        val next = runSuspendCatching { repository.nextEpisode(details.item.id) }.getOrNull()
                        _state.update { it.copy(seasons = seasons, nextEpisode = next) }
                        val season = seasons.firstOrNull { it.id == target?.seasonId }
                            ?: seasons.firstOrNull { it.id == _state.value.season?.id }
                        season?.let { selectSeason(it, details.item.id, focusId = target?.item?.id) }
                    }

                    ItemKind.Episode -> loadSeasonOf(details)

                    ItemKind.Collection -> loadCollection(details)

                    else -> Unit
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Refreshing details failed", e)
            }
        }
    }

    /** The PIN reloads the page; without it the page is left. */
    private fun askPin(details: ItemDetails) {
        _state.update { it.copy(loading = false) }
        pin.openTitle(
            ageFilter,
            id = itemId,
            name = details.item.title,
            rating = details.item.officialRating,
            parents = listOfNotNull(details.seriesId),
            onRefused = ::leave,
            onOpen = ::load,
        )
    }

    fun dismissPin() {
        pin.dismiss()
        leave()
    }

    private fun leave() = _state.update { it.copy(leave = true) }

    private fun loadThemeSong() {
        if (themeSongLoaded || !settings.settings.value.playback.themeSongs) return
        // Music the user chose wins over the theme song.
        if (musicPlayback.isPlaying) return
        themeSongLoaded = true
        viewModelScope.launch {
            runSuspendCatching { music.themeSong(itemId)?.let(playback::audioSource) }
                .onSuccess { source -> _state.update { it.copy(themeSong = source) } }
                .onFailure { Log.w(TAG, "Loading the theme song failed", it) }
        }
    }

    /** Design: open a show on the first season with something unwatched. Specials (season 0) only when there is nothing else. */
    private suspend fun loadSeries(details: ItemDetails) {
        val seasons = repository.seasons(details.item.id)
        val regular = seasons.filter { it.number != 0 }.ifEmpty { seasons }
        val season = seasons.firstOrNull { it.id == routeSeasonId }
            ?: regular.firstOrNull { (it.unwatchedCount ?: 0) > 0 } ?: regular.lastOrNull()
        val next = runSuspendCatching { repository.nextEpisode(details.item.id) }.getOrNull()
        _state.update { it.copy(seasons = seasons, nextEpisode = next) }
        season?.let { selectSeason(it, details.item.id, focusId = routeFocusEpisode) }
        _state.update { it.copy(awaitingEpisode = false) }
    }

    private suspend fun loadSeasonOf(details: ItemDetails) {
        val seriesId = details.seriesId ?: return
        val seasonId = details.seasonId ?: return
        val episodes = repository.episodes(seriesId, seasonId)
        _state.update { state ->
            state.copy(
                episodes = episodes,
                season = Season(seasonId, details.item.seasonNumber, "", null),
                focusEpisode = episodes.indexOfFirst { it.id == details.item.id }.coerceAtLeast(0),
            )
        }
    }

    private suspend fun loadCollection(details: ItemDetails) {
        val items = repository.collectionItems(details.item.id)
        // The PIN given for the collection counts for its movies too.
        if (details.item.id.toString() in parental.unlockedItems.value) {
            items.forEach {
                parental.unlock(it.id.toString())
            }
        }
        _state.update { it.copy(collectionItems = items) }
    }

    /** Design: a collection plays the title in progress, else the first one not yet watched. People or seasons in it do not play. */
    fun collectionNext(): MediaItem? {
        val items = _state.value.collectionItems.filter { it.kind in PLAYABLE_IN_COLLECTION }
        return items.firstOrNull { it.progress != null } ?: items.firstOrNull { !it.played } ?: items.firstOrNull()
    }

    /** A collection with nothing to watch plays its music: songs, albums and playlists in their order. */
    fun collectionHasMusic(): Boolean = _state.value.collectionItems.any { it.kind in MusicInCollection }

    private fun playCollectionMusic(from: MediaItem? = null) {
        val collection = _state.value.item ?: return
        val items = _state.value.collectionItems.filter { it.kind in MusicInCollection }
        if (items.isEmpty()) return
        viewModelScope.launch {
            runSuspendCatching {
                val songs = music.tracks(items.filter { it.kind == ItemKind.Song }.map { it.id }).associateBy { it.id }
                items.flatMap { item ->
                    when (item.kind) {
                        ItemKind.Song -> listOfNotNull(songs[item.id])
                        ItemKind.Album -> music.albumTracks(item.id)
                        else -> music.playlistTracks(item.id)
                    }
                }
            }
                .onSuccess { tracks ->
                    if (tracks.isEmpty()) return@onSuccess
                    musicPlayback.playTracks(null, collection.title, tracks, startTrackId = from?.id?.toString())
                    navigate(MusicRoute())
                }
                .onFailure { Log.w(TAG, "Loading the collection's music failed", it) }
        }
    }

    /** A song of a collection plays with the collection's music around it. */
    fun playCollectionSong(song: MediaItem) = playCollectionMusic(from = song)

    /** A season of a collection opens its show on that season. */
    fun openSeason(season: MediaItem) {
        val seriesId = season.seriesId ?: return openItem(season)
        navigate(DetailRoute(seriesId.toString(), themeArea = seriesId.toString(), seasonId = season.id.toString()))
    }

    /** The library level of the breadcrumb: its page replaces this one, or is gone back to. */
    fun openLibrary() {
        val library = _state.value.library ?: return
        val details = _state.value.details ?: return
        // The library lists the show, not its episode.
        val title = details.seriesId.takeIf { details.item.kind == ItemKind.Episode } ?: details.item.id
        upward(
            LibraryRoute(
                library.kind.name,
                library.id?.toString(),
                title = library.name,
                focusId = title.toString(),
            ),
        )
    }

    /** The "Artists" or "Playlists" level of a music page: the music library on that tab, with this page's artist or playlist focused. */
    fun openMusicList() {
        val library = _state.value.library ?: return
        val item = _state.value.item ?: return
        val (scope, focus) = when (item.kind) {
            ItemKind.Playlist -> LibraryScope.Playlists to item.id
            ItemKind.Artist -> LibraryScope.Artists to item.id
            else -> LibraryScope.Artists to (item.artistId ?: return)
        }
        upward(
            LibraryRoute(
                library.kind.name,
                library.id?.toString(),
                title = library.name,
                focusId = focus.toString(),
                scope = scope.name,
            ),
        )
    }

    /** The show level of an episode's breadcrumb. */
    fun openShow() {
        val seriesId = _state.value.details?.seriesId ?: return
        upward(DetailRoute(seriesId.toString(), themeArea = seriesId.toString()))
    }

    /** The season level of an episode's breadcrumb: the show's page on that season, with this episode in focus. */
    fun openSeasonOfEpisode() {
        val details = _state.value.details ?: return
        val seriesId = details.seriesId ?: return
        val seasonId = details.seasonId ?: return
        upward(
            DetailRoute(
                seriesId.toString(),
                themeArea = seriesId.toString(),
                seasonId = seasonId.toString(),
                focusEpisodeId = details.item.id.toString(),
            ),
        )
    }

    /** The show page is shown again after going back to it from [episodeId]: it switches to [seasonId] with that episode in focus. */
    fun showEpisodeOf(seasonId: UUID, episodeId: UUID) {
        val current = _state.value
        val season = current.seasons.firstOrNull { it.id == seasonId } ?: return
        val inList = current.episodes.indexOfFirst { it.id == episodeId }
        if (current.season?.id == seasonId && inList >= 0) {
            _state.update { it.copy(focusEpisode = inList, episodeFocus = episodeId) }
            return
        }
        _state.update { it.copy(episodeFocus = episodeId, awaitingEpisode = true) }
        viewModelScope.launch {
            selectSeason(season, itemId, focusId = episodeId)
            _state.update { it.copy(awaitingEpisode = false) }
        }
    }

    /** The episode row took the focus (or could not): there is nothing left to focus. */
    fun episodeFocusTaken() = _state.update { it.copy(episodeFocus = null) }

    fun openPerson(person: MediaItem) = navigate(
        PersonRoute(person.id.toString(), fromTitle = _state.value.item?.title),
    )

    fun selectSeason(season: Season) {
        val seriesId = _state.value.item?.id ?: return
        viewModelScope.launch { selectSeason(season, seriesId) }
    }

    /** The episode row lands on [focusId] if given, else on the first unwatched episode. */
    private suspend fun selectSeason(
        season: Season,
        seriesId: UUID,
        focusId: UUID? = null,
    ) {
        _state.update { it.copy(season = season) }
        val episodes = runSuspendCatching { repository.episodes(seriesId, season.id) }
            .onFailure { Log.w(TAG, "Loading episodes failed", it) }
            .getOrDefault(emptyList())
        val focus = episodes.indexOfFirst { it.id == focusId }.takeIf { it >= 0 }
            ?: episodes.indexOfFirst { !it.played }.takeIf { it >= 0 } ?: 0
        _state.update { if (it.season?.id == season.id) it.copy(episodes = episodes, focusEpisode = focus) else it }
    }

    /**
     * The episode of show [seriesId] to show after playback stopped at [stop]: the episode, or the one right after it
     * once this playback watched it to the end.
     */
    private suspend fun episodeAfter(stop: PlaybackStop, seriesId: UUID?): ItemDetails? {
        if (seriesId == null) return null
        val stopped = repository.details(stop.itemId)
        if (stopped.item.kind != ItemKind.Episode || stopped.seriesId != seriesId) return null
        if (!watchedToEnd(stopped.item, stop)) return stopped
        val next = runSuspendCatching { repository.neighbours(seriesId, stop.itemId) }.getOrNull()?.next
            ?: return stopped
        return runSuspendCatching { repository.details(next.id) }.getOrDefault(stopped)
    }

    /** Episode pages switch in place when another episode of the season is picked (design). */
    fun showEpisode(episode: MediaItem) {
        if (episode.id == itemId) return
        itemId = episode.id
        load()
    }

    fun play(fromStart: Boolean = false) {
        val current = _state.value
        val item = current.item ?: return
        val target = when (item.kind) {
            ItemKind.Series -> current.nextEpisode ?: current.episodes.firstOrNull() ?: return

            ItemKind.Collection -> collectionNext()?.also {
                if (it.kind == ItemKind.Series) {
                    return playShow(it)
                }
            } ?: return playCollectionMusic()

            else -> item
        }
        // The tracks the chips show are the ones that play: the player takes them instead of working them out again.
        if (target.id == item.id && trackSelections.get(item.id) == null) {
            current.selection?.let { trackSelections.set(item.id, it) }
        }
        navigate(PlayerRoute(target.id.toString(), fromStart))
    }

    /** A show's episodes, all seasons but not the specials, in a random order and from the start, over and over. */
    fun playShuffled() {
        val item = _state.value.item ?: return
        if (item.kind != ItemKind.Series) return
        val seed = Random.nextLong()
        viewModelScope.launch {
            val first = runSuspendCatching { repository.shuffledEpisodes(item.id, seed) }
                .onFailure { Log.w(TAG, "Loading the shuffled episodes failed", it) }
                .getOrNull()
                ?.firstOrNull()
                ?: return@launch
            navigate(
                PlayerRoute(
                    first.id.toString(),
                    fromStart = true,
                    queueOf = item.id.toString(),
                    shuffleSeed = seed,
                ),
            )
        }
    }

    /** A show of a collection plays where it stands; with nothing left to watch its page opens. */
    private fun playShow(show: MediaItem) {
        viewModelScope.launch {
            val episode = runSuspendCatching { repository.nextEpisode(show.id) }
                .onFailure { Log.w(TAG, "Loading the next episode failed", it) }
                .getOrNull()
            if (episode != null) navigate(PlayerRoute(episode.id.toString())) else openItem(show)
        }
    }

    /** A video of the page (an artist's music video, a playlist's video), the rest of them following it. */
    fun playVideo(video: MediaItem) {
        val item = _state.value.item ?: return
        // Music videos play in the music player: an artist's with the artist's other videos, a playlist's with its songs.
        if (video.kind == ItemKind.MusicVideo) {
            if (item.kind == ItemKind.Artist) return playArtistVideos(from = video)
            if (item.kind == ItemKind.Playlist) return navigate(MusicRoute(item.id.toString(), video.id.toString()))
        }
        pin.openTitle(ageFilter, video.id, video.title, video.officialRating) {
            navigate(PlayerRoute(video.id.toString(), queueOf = item.id.toString()))
        }
    }

    /** Options for a video of the page (holding OK, or the menu key). */
    fun videoOptions(video: MediaItem) {
        val item = _state.value.item ?: return
        if (item.kind != ItemKind.Playlist) return musicActions.open(videoTarget(video))
        // On a playlist's page it can leave the playlist: its entries there are asked for first.
        viewModelScope.launch {
            val entries = runSuspendCatching { music.playlistEntryIds(item.id, video.id) }
                .onFailure { Log.w(TAG, "Loading the playlist's entries failed", it) }
                .getOrDefault(emptyList())
            musicActions.open(videoTarget(video, item.id, entries))
        }
    }

    /** A music video has the options of a song, any other video only those of the playlists. */
    private fun videoTarget(
        video: MediaItem,
        playlistId: UUID? = null,
        entryIds: List<String> = emptyList(),
    ) = MusicTarget(
        title = video.title,
        subtitle = video.parentTitle,
        tracks = { music.tracks(listOf(video.id)) },
        video = video.kind != ItemKind.MusicVideo,
        itemIds = { listOf(video.id) },
        playlistId = playlistId.takeIf { entryIds.isNotEmpty() },
        playlistEntryIds = entryIds,
    )

    /** The add button of a movie or episode page: the title goes into a playlist, picked right away. */
    fun addToPlaylist() {
        val item = _state.value.item ?: return
        if (item.kind != ItemKind.Movie && item.kind != ItemKind.Episode) return
        musicActions.openPlaylists(
            MusicTarget(
                title = item.title,
                subtitle = item.parentTitle,
                video = true,
                itemIds = { listOf(item.id) },
            ),
        )
    }

    /** An artist's music videos in the music player, from [from] or from the first. */
    fun playArtistVideos(from: MediaItem? = null) {
        val item = _state.value.item ?: return
        val videos = _state.value.artistVideos.takeIf { it.isNotEmpty() } ?: return
        musicPlayback.playSongs(item.title, videos.map { it.id }, startTrackId = from?.id?.toString())
        navigate(MusicRoute())
    }

    /** Album, artist or playlist in the music player, from [track] or from the start. */
    fun playMusic(track: MusicTrack? = null) {
        val item = _state.value.item ?: return
        navigate(MusicRoute(item.id.toString(), track?.id?.toString()))
    }

    /** Options for one song of the page (hold OK, or the menu key). */
    fun trackOptions(track: MusicTrack) {
        val item = _state.value.item ?: return
        val entry = track.playlistItemId.takeIf { item.kind == ItemKind.Playlist }
        musicActions.open(
            MusicTarget(
                title = track.title,
                subtitle = listOfNotNull(track.artist, track.album).joinToString(" · ").ifEmpty { null },
                tracks = { listOf(track) },
                mixFrom = track.id.takeUnless { track.isVideo },
                playlistId = item.id.takeIf { entry != null },
                playlistEntryIds = listOfNotNull(entry),
            ),
        )
    }

    /** Options for every song of the album, artist or playlist. */
    fun sourceOptions() {
        val item = _state.value.item ?: return
        musicActions.open(
            MusicTarget(
                title = item.title,
                subtitle = item.parentTitle,
                // Albums, artists and playlists have their instant mix beside Shuffle, not in their options.
                tracks = {
                    val state = _state.value
                    when (item.kind) {
                        ItemKind.Artist -> music.artistTracks(item.id, state.artistAlbums.ifEmpty { null })
                        ItemKind.Playlist -> music.playlistQueue(item.id)
                        else -> state.musicTracks.ifEmpty { music.albumTracks(item.id) }
                    }
                },
                // An artist's music videos are offered apart from the songs.
                videos = if (item.kind == ItemKind.Artist && _state.value.artistVideos.isNotEmpty()) {
                    { music.tracks(_state.value.artistVideos.map { it.id }) }
                } else {
                    null
                },
            ),
        )
    }

    /** After songs went in or out: the songs and the item's counts. */
    private fun reloadPlaylist() {
        viewModelScope.launch {
            runSuspendCatching {
                Triple(repository.details(itemId), music.playlistQueue(itemId), repository.playlistVideos(itemId))
            }
                .onSuccess { (details, tracks, videos) ->
                    _state.update {
                        it.copy(
                            details = details,
                            musicTracks = tracks,
                            playlistVideos = videos.filterNot { v -> v.kind == ItemKind.MusicVideo },
                        )
                    }
                }
        }
    }

    /** Album, artist or playlist in the music player in a random order, as Shuffle in Jellyfin's web client. */
    fun shuffleMusic() {
        val item = _state.value.item ?: return
        navigate(MusicRoute(item.id.toString(), shuffle = true))
    }

    /** Songs like the album, artist or playlist, picked by the server, in the music player. */
    fun playInstantMix() {
        val item = _state.value.item ?: return
        viewModelScope.launch {
            val tracks = runSuspendCatching { music.instantMix(item.id) }
                .onFailure { Log.w(TAG, "Loading the instant mix failed", it) }
                .getOrDefault(emptyList())
            if (tracks.isEmpty()) return@launch toast(R.string.music_mix_failed)
            musicPlayback.playTracks(ItemKind.Other, item.title, tracks)
            navigate(MusicRoute())
        }
    }

    fun playTrailer() {
        val item = _state.value.item ?: return
        navigate(TrailerRoute(item.id.toString()))
    }

    fun toggleFavorite() {
        val item = _state.value.item ?: return
        val favorite = !item.isFavorite
        updateItem { it.copy(isFavorite = favorite) }
        viewModelScope.launch {
            runSuspendCatching { repository.setFavorite(item.id, favorite) }
                .onFailure { updateItem { current -> current.copy(isFavorite = !favorite) } }
        }
    }

    fun togglePlayed() {
        val item = _state.value.item ?: return
        if (item.kind == ItemKind.Collection) return toggleCollectionPlayed(item)
        val played = !item.played
        val before = _state.value
        updateItem(playedMark(played))
        if (item.kind == ItemKind.Series) {
            // The button marks the whole show: its episode row and season counts follow at once.
            markSeasonsAndEpisodes(played)
        } else {
            val marked = playedMark(played)
            _state.update { state ->
                state.copy(
                    episodes = state.episodes.map { if (it.id == item.id) marked(it) else it },
                )
            }
        }
        viewModelScope.launch {
            runSuspendCatching { repository.setPlayed(item.id, played) }
                .onSuccess {
                    // A whole show or collection changes its episodes or movies too.
                    if (item.kind == ItemKind.Series) reloadShowState(item.id)
                    if (item.kind == ItemKind.Collection) loadCollection(_state.value.details ?: return@onSuccess)
                }
                .onFailure {
                    updateItem { item }
                    if (item.kind == ItemKind.Series) {
                        restoreSeasonsAndEpisodes(before)
                    } else {
                        _state.update { state ->
                            state.copy(
                                episodes = state.episodes.map { if (it.id == item.id) item else it },
                            )
                        }
                    }
                }
        }
    }

    /** The server drops the resume point both ways; the resume button and the episode row follow at once. */
    private fun playedMark(played: Boolean): (MediaItem) -> MediaItem =
        { it.copy(played = played, progress = null, remainingMinutes = null, resumePositionMs = 0) }

    /**
     * Marks a whole show ([seasonId] null) or one season at once, before the server answers: the listed
     * episodes and the seasons' unwatched counts. Unwatched, only the listed season's count is known.
     */
    private fun markSeasonsAndEpisodes(played: Boolean, seasonId: UUID? = null) {
        val marked = playedMark(played)
        _state.update { state ->
            val listed = state.season?.id
            state.copy(
                episodes = if (seasonId == null || seasonId == listed) state.episodes.map(marked) else state.episodes,
                seasons = state.seasons.map { season ->
                    if (seasonId != null && season.id != seasonId) {
                        season
                    } else {
                        season.copy(
                            unwatchedCount = when {
                                played -> 0
                                season.id == listed -> state.episodes.size
                                else -> season.unwatchedCount?.takeIf { it > 0 }
                            },
                        )
                    }
                },
            )
        }
    }

    /** After a failed marking: the episodes (while their season is still listed) and seasons as they were. */
    private fun restoreSeasonsAndEpisodes(before: DetailState) {
        _state.update { state ->
            state.copy(
                episodes = if (state.season?.id == before.season?.id) before.episodes else state.episodes,
                seasons = before.seasons,
            )
        }
    }

    /** After a show or one of its seasons was marked: seasons, the listed season's episodes and the next episode as the server has them. */
    private suspend fun reloadShowState(seriesId: UUID) {
        val seasons = runSuspendCatching { repository.seasons(seriesId) }
            .onFailure { Log.w(TAG, "Reloading the seasons failed", it) }
            .getOrNull()
        val next = runSuspendCatching { repository.nextEpisode(seriesId) }.getOrNull()
        _state.update { it.copy(seasons = seasons ?: it.seasons, nextEpisode = next) }
        val listed = _state.value.season ?: return
        selectSeason(seasons?.firstOrNull { it.id == listed.id } ?: listed, seriesId)
    }

    fun openSeasonOptions(season: Season) = _state.update { it.copy(seasonSheet = season) }

    fun closeSeasonOptions() = _state.update { it.copy(seasonSheet = null) }

    /** Marks one season of the show watched or unwatched (the server marks its episodes). */
    fun toggleSeasonPlayed(season: Season) {
        val show = _state.value.item ?: return
        if (show.kind != ItemKind.Series) return
        val before = _state.value
        // The sheet's copy of the season may be older than the page's.
        val played = !(before.seasons.firstOrNull { it.id == season.id } ?: season).played
        _state.update { it.copy(seasonSheet = null) }
        markSeasonsAndEpisodes(played, season.id)
        // A show with a season left to watch is not seen.
        if (!played) updateItem { it.copy(played = false) }
        viewModelScope.launch {
            runSuspendCatching { repository.setPlayed(season.id, played) }
                .onSuccess {
                    // The show's own seen state follows from its seasons.
                    runSuspendCatching { repository.details(show.id).item.played }
                        .onSuccess { shown -> updateItem { it.copy(played = shown) } }
                    reloadShowState(show.id)
                }
                .onFailure {
                    Log.w(TAG, "Marking the season failed", it)
                    updateItem { show }
                    restoreSeasonsAndEpisodes(before)
                }
        }
    }

    /**
     * A collection is seen when everything in it to watch is. Music, people and the like in it stay as they are,
     * so a mixed collection marks its titles one by one; the server would mark its songs too.
     */
    private fun toggleCollectionPlayed(collection: MediaItem) {
        val items = _state.value.collectionItems
        val watchable = items.filter { it.kind in WatchableInCollection }
        if (watchable.isEmpty()) return
        val played = !watchable.all { it.played }
        val mixed = watchable.size < items.size
        _state.update { state ->
            state.copy(
                collectionItems = state.collectionItems.map {
                    if (it.kind in WatchableInCollection) {
                        it.copy(played = played)
                    } else {
                        it
                    }
                },
            )
        }
        viewModelScope.launch {
            runSuspendCatching {
                if (mixed) {
                    watchable.forEach {
                        repository.setPlayed(it.id, played)
                    }
                } else {
                    repository.setPlayed(collection.id, played)
                }
            }
                .onFailure { Log.w(TAG, "Marking the collection failed", it) }
            val details = _state.value.details ?: return@launch
            runSuspendCatching {
                loadCollection(details)
            }.onFailure { Log.w(TAG, "Reloading the collection failed", it) }
        }
    }

    fun openTracks(kind: TrackKind) = _state.update { it.copy(trackPanel = kind) }

    fun closeTracks() = _state.update { it.copy(trackPanel = null) }

    fun pickTrack(kind: TrackKind, index: Int?) {
        val current = _state.value.selection ?: TrackSelection(null, null)
        val selection = if (kind == TrackKind.Audio) current.copy(audio = index) else current.copy(subtitle = index)
        trackSelections.set(itemId, selection)
        _state.update { it.copy(selection = selection, trackPanel = null) }
        recordTracks(selection)
    }

    /** A pick here, "subtitles off" included, is what the show's next episode starts with, as in the player. */
    private fun recordTracks(selection: TrackSelection) {
        val details = _state.value.details ?: return
        val tracks = details.tracks ?: return
        val last = lastTracksOf(tracks, selection.audio, selection.subtitle)
        val key = details.showKey()
        viewModelScope.launch { settings.update { it.copy(showTracks = it.showTracks + (key to last)) } }
    }

    /**
     * Another file of the title. Its tracks are other streams: the ones picked
     * carry over by language, else the file's defaults apply. Subtitles off stay off.
     * The pick holds for the movie, or for every episode of the show.
     */
    fun pickVersion(id: String) {
        val current = _state.value
        val details = current.details ?: return
        val version = details.versions.firstOrNull { it.id == id } ?: return
        val shown = details.forVersion(id)
        val old = current.selection
        val audio = old?.audio
            ?.let { index -> details.tracks?.audio?.firstOrNull { it.index == index } }
            ?.let { closestTrack(it.toKey(), shown.tracks?.audio.orEmpty()) }?.index
            ?: shown.tracks?.defaultAudio
        val subtitle = when {
            old != null && old.subtitle == null -> null

            else ->
                old?.subtitle
                    ?.let { index -> details.tracks?.subtitles?.firstOrNull { it.index == index } }
                    ?.let { closestTrack(it.toKey(), shown.tracks?.subtitles.orEmpty()) }?.index
                    ?: shown.tracks?.subtitleFor(audio)
        }
        val selection = TrackSelection(audio, subtitle, id)
        trackSelections.set(itemId, selection)
        _state.update { it.copy(details = shown, selection = selection, trackPanel = null) }
        viewModelScope.launch { versions.remember(details, version) }
    }

    fun openEpisode(episode: MediaItem) = navigate(
        DetailRoute(episode.id.toString(), themeArea = episode.seriesId?.toString()),
    )

    fun openItem(item: MediaItem) = navigate(routeFor(item))

    /**
     * A title of "More like this" leaves the titles and cast pages opened so far:
     * Back returns to where the first of them was opened from (a library, search).
     */
    fun openSimilar(item: MediaItem) = navigate(routeFor(item), leaveTitles = true)

    /** The artist level of an album's breadcrumb: the artist's page replaces this one, or is gone back to. */
    fun openArtistLevel() {
        val artistId = _state.value.item?.artistId ?: return
        upward(DetailRoute(artistId.toString()))
    }

    /** An album's artist page. */
    fun openArtist() {
        val artistId = _state.value.item?.artistId ?: return
        navigate(DetailRoute(artistId.toString()))
    }

    /** The full music player, from the mini player. */
    fun openNowPlaying() = navigate(MusicRoute())

    fun openPerson(person: CastMember) =
        navigate(PersonRoute(person.id.toString(), fromTitle = _state.value.item?.title, role = person.role))

    private fun updateItem(change: (MediaItem) -> MediaItem) = _state.update { state ->
        state.copy(details = state.details?.let { it.copy(item = change(it.item)) })
    }

    private fun toast(message: Int) {
        viewModelScope.launch { _events.send(UiEvent.Toast(message)) }
    }

    /** A breadcrumb level: [route] replaces this page, unless Back leads there anyway. */
    private fun upward(route: Any) {
        viewModelScope.launch { _events.send(UiEvent.Navigate(route, replace = true, upward = true)) }
    }

    private fun navigate(route: Any, leaveTitles: Boolean = false) {
        viewModelScope.launch { _events.send(UiEvent.Navigate(route, leaveTitles = leaveTitles)) }
    }

    private companion object {
        const val TAG = "Detail"
        const val STOP_TIMEOUT_MS = 5_000L
        val PLAYABLE_IN_COLLECTION = setOf(ItemKind.Movie, ItemKind.Series, ItemKind.Episode, ItemKind.MusicVideo)
    }
}

/**
 * Whether the playback that ended with [stop] watched [item] to the end: it moved on to the next one, or the server
 * counts the title watched with no resume point and the playback stopped in its second half. A replay stopped
 * in its first minutes leaves a watched title without a resume point too.
 */
internal fun watchedToEnd(item: MediaItem, stop: PlaybackStop): Boolean {
    if (stop.watched) return true
    if (!item.played || item.resumePositionMs != 0L) return false
    val runtimeMs = item.runtimeMs ?: item.runtimeMinutes?.let { it * 60_000L }
    if (runtimeMs == null || runtimeMs <= 0) return false
    return stop.positionMs * 2 >= runtimeMs
}
