package io.github.glacier_jellyfin.androidtv.core.data.media

import io.github.glacier_jellyfin.androidtv.core.data.Session
import io.github.glacier_jellyfin.androidtv.core.data.SessionManager
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeSettings
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightSource
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightType
import io.github.glacier_jellyfin.androidtv.core.jellyfin.runSuspendCatching
import io.github.glacier_jellyfin.androidtv.core.log.Log
import java.time.ZoneOffset
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.api.client.extensions.userDataApi
import org.jellyfin.sdk.api.client.extensions.userViewApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.SortOrder

@Singleton
class HomeRepository @Inject constructor(
    private val sessions: SessionManager,
    private val ageFilter: AgeFilter,
    private val liveTvRepository: LiveTvRepository,
    private val recordingFolders: RecordingFolders,
) {

    private val _kinds = MutableStateFlow(DefaultKinds)

    /**
     * The library kinds the server has, in navigation order; known once the home
     * screen loaded. Until then the usual three, without music videos.
     */
    val kinds: StateFlow<List<LibraryKind>> = _kinds.asStateFlow()

    private val _liveTv = MutableStateFlow(false)

    /** The server offers Live TV to this profile; known once the home screen loaded. */
    val liveTv: StateFlow<Boolean> = _liveTv.asStateFlow()

    private val _libraries = MutableStateFlow<List<Library>>(emptyList())

    /** The libraries of the server, as on the home screen; known once it loaded. */
    val libraries: StateFlow<List<Library>> = _libraries.asStateFlow()

    private val _latestLibraries = MutableStateFlow<List<Library>>(emptyList())

    /** The libraries with a "New in" row, for Settings › Home; known once the home screen loaded. */
    val latestLibraries: StateFlow<List<Library>> = _latestLibraries.asStateFlow()

    /** Loads all home rows in parallel for the signed-in profile. */
    suspend fun load(): HomeContent = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        val userId = session.userId

        val librariesAsync = async { libraries(session, mapper, recordingFolders.of(session.api, userId)) }
        val resumeAsync = async { resume(session) }
        val nextUpAsync = async { nextUp(session) }
        val favoritesAsync = async {
            runSuspendCatching { favorites(session, mapper, librariesAsync.await().movieAndShow()) }
                .getOrDefault(emptyList())
        }
        val excludesAsync = async {
            session.api.userApi.getCurrentUser().content.configuration?.latestItemsExcludes.orEmpty().toSet()
        }

        val libraries = librariesAsync.await()
        _kinds.value = libraries.map { it.kind }.distinct().sorted()
        val excludes = excludesAsync.await()
        // Home videos have no detail pages to open from a row; they are browsed by folder.
        val latestLibraries = libraries.filterNot { it.id in excludes || it.kind == LibraryKind.HomeVideos }
        _libraries.value = libraries
        _latestLibraries.value = latestLibraries
        val latest = latestLibraries
            .map { library ->
                async {
                    library to ageFilter.screen(
                        latest(session, userId, library).map(mapper::item),
                    )
                }
            }
            .awaitAll()
            .filter { (_, items) -> items.isNotEmpty() }

        val hasMusic = libraries.any { it.kind == LibraryKind.Music }
        val recentAlbums = if (hasMusic) {
            runSuspendCatching {
                recentAlbums(session, mapper)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val favoriteSongs = if (hasMusic) {
            runSuspendCatching {
                favoriteSongs(session, mapper)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        // Set by libraries(), so known here.
        val liveChannels = if (_liveTv.value) {
            runSuspendCatching { liveChannels() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val recordings = if (_liveTv.value) {
            runSuspendCatching {
                ageFilter.screen(liveTvRepository.recordingDtos().newestRecordings(ROW_LIMIT).map(mapper::item))
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        HomeContent(
            libraries = libraries,
            continueWatching = ageFilter.screen(
                mergeContinueWatching(resumeAsync.await(), nextUpAsync.await()).map(mapper::item),
            ),
            latest = latest,
            favorites = favoritesAsync.await(),
            latestLibraries = latestLibraries,
            recentAlbums = recentAlbums,
            favoriteSongs = favoriteSongs,
            liveChannels = liveChannels,
            recordings = recordings,
        ).also {
            val millis = System.currentTimeMillis() - startedAt
            Log.i(TAG, "Home loaded in $millis ms: ${it.summary(resumeAsync.await().size, nextUpAsync.await().size)}")
        }
    }

    /** The TV channels for the Live TV rows, favorites first, otherwise in the server's order. */
    suspend fun liveChannels(): List<LiveChannel> =
        liveTvRepository.channels().filterNot { it.radio }.sortedByDescending { it.favorite }

    /** Albums of the songs played last: the server keeps the play date on songs, not on albums. */
    private suspend fun recentAlbums(session: Session, mapper: MediaMapper): List<MediaItem> {
        val albumIds = session.api.libraryApi.getItems(
            userId = session.userId,
            includeItemTypes = listOf(BaseItemKind.AUDIO),
            recursive = true,
            filters = listOf(ItemFilter.IS_PLAYED),
            sortBy = listOf(ItemSortBy.DATE_PLAYED),
            sortOrder = listOf(SortOrder.DESCENDING),
            limit = RECENT_SONGS,
            enableImages = false,
        ).content.items.mapNotNull { it.albumId }.distinct().take(ROW_LIMIT)
        if (albumIds.isEmpty()) return emptyList()
        val albums = session.api.libraryApi.getItems(userId = session.userId, ids = albumIds, enableUserData = true)
            .content.items.associateBy { it.id }
        return albumIds.mapNotNull { albums[it] }.map(mapper::item)
    }

    /** Favorite movies and shows for their home row, newest first; the row follows a favorite set or removed elsewhere. */
    suspend fun favorites(): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        favorites(session, mapper, kindLibraries(session, setOf(LibraryKind.Movies, LibraryKind.Shows)))
    }

    /** Asked library by library, so the recordings stay out. */
    private suspend fun favorites(
        session: Session,
        mapper: MediaMapper,
        libraries: List<KindLibrary>,
    ): List<MediaItem> {
        val results = perLibrary(libraries) { library ->
            session.api.libraryApi.getItems(
                userId = session.userId,
                parentId = library.id,
                includeItemTypes = listOf(library.itemType),
                recursive = true,
                isFavorite = true,
                sortBy = listOf(ItemSortBy.DATE_CREATED),
                sortOrder = listOf(SortOrder.DESCENDING),
                fields = FIELDS,
                enableUserData = true,
                limit = FAVORITES,
            ).content.items
        }
        return mergeLimited(results, FAVORITES, byDateCreatedDesc).map(mapper::item).let { ageFilter.screen(it) }
    }

    private suspend fun favoriteSongs(session: Session, mapper: MediaMapper): List<MusicTrack> =
        session.api.libraryApi.getItems(
            userId = session.userId,
            includeItemTypes = listOf(BaseItemKind.AUDIO),
            recursive = true,
            isFavorite = true,
            sortBy = listOf(ItemSortBy.SORT_NAME),
            fields = listOf(ItemFields.MEDIA_STREAMS),
            enableUserData = true,
            limit = FAVORITE_SONGS,
        ).content.items.uniqueBy("favorite songs").map(mapper::track)

    /**
     * The spotlight as Settings › Home asks for it, see [spotlightPool]. "Continue
     * watching" comes from [continueWatching]; the other sources ask the server.
     * Only titles with a backdrop qualify. No source chosen means no spotlight;
     * nothing matching falls back to the newest titles of the type, as the
     * design falls back to something rather than nothing.
     */
    suspend fun spotlight(settings: HomeSettings, continueWatching: List<MediaItem>): List<MediaItem> = withContext(
        Dispatchers.IO,
    ) {
        val sources = settings.spotlightSources
        if (sources.isEmpty()) return@withContext emptyList()
        val count = settings.spotlightCount.count
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        // One list of views for all sources and the fallback, without the recording folders.
        val libraries = kindLibraries(session, settings.spotlightType.libraryKinds)
        suspend fun fromServer(
            sort: ItemSortBy,
            favorites: Boolean,
            unwatched: Boolean,
        ): List<MediaItem> = spotlightTitles(session, libraries, sort, favorites, unwatched, count)
            .map(mapper::item)
            .let { ageFilter.screen(it) }
        val unwatched = settings.spotlightUnwatched

        // These are the recordings the other sources leave out.
        suspend fun recordingsSpotlight(): List<MediaItem> = runSuspendCatching {
            liveTvRepository.recordingDtos()
                .spotlightRecordings(settings.spotlightType, unwatched)
                .map(mapper::item)
                .filter { it.backdropUrl != null }
                .let { ageFilter.screen(it) }
                .take(count)
        }.getOrDefault(emptyList())
        val started = if (SpotlightSource.ContinueWatching in sources) {
            continueWatching.filter { it.backdropUrl != null && settings.spotlightType.matches(it.kind) }
        } else {
            emptyList()
        }
        val others = sources.mapNotNull { source ->
            when (source) {
                SpotlightSource.ContinueWatching -> null
                SpotlightSource.RecentlyAdded -> async { fromServer(ItemSortBy.DATE_CREATED, false, unwatched) }
                SpotlightSource.Favorites -> async { fromServer(ItemSortBy.DATE_CREATED, true, unwatched) }
                SpotlightSource.Random -> async { fromServer(ItemSortBy.RANDOM, false, unwatched) }
                SpotlightSource.Recordings -> async { recordingsSpotlight() }
            }
        }.awaitAll()
        spotlightPool(started, others, count, Random.Default) { it.id }
            .ifEmpty { fromServer(ItemSortBy.DATE_CREATED, false, false).take(count) }
    }

    /** The titles of a spotlight source, asked of each library and merged. */
    private suspend fun spotlightTitles(
        session: Session,
        libraries: List<KindLibrary>,
        sort: ItemSortBy,
        favorites: Boolean,
        unwatched: Boolean,
        count: Int,
    ): List<BaseItemDto> {
        val results = perLibrary(libraries) { library ->
            session.api.libraryApi.getItems(
                userId = session.userId,
                parentId = library.id,
                recursive = true,
                includeItemTypes = listOf(library.itemType),
                isFavorite = true.takeIf { favorites },
                filters = listOfNotNull(ItemFilter.IS_UNPLAYED.takeIf { unwatched }),
                imageTypes = listOf(ImageType.BACKDROP),
                sortBy = listOf(sort),
                sortOrder = listOf(SortOrder.DESCENDING),
                fields = FIELDS,
                enableUserData = true,
                limit = count,
            ).content.items
        }
        return if (sort == ItemSortBy.RANDOM) {
            mergeShuffled(results, count, Random.Default)
        } else {
            mergeLimited(results, count, byDateCreatedDesc)
        }
    }

    suspend fun setFavorite(itemId: UUID, favorite: Boolean) {
        val api = requireSession().api.userDataApi
        withContext(Dispatchers.IO) {
            if (favorite) api.markFavoriteItem(itemId) else api.unmarkFavoriteItem(itemId)
        }
    }

    private suspend fun libraries(
        session: Session,
        mapper: MediaMapper,
        recordingFolders: Set<UUID>,
    ): List<Library> = coroutineScope {
        val views = session.api.userViewApi.getUserViews(userId = session.userId).content.items
            .filterNot { it.id in recordingFolders }
            .uniqueBy("libraries")
        _liveTv.value = views.any { it.collectionType == CollectionType.LIVETV }
        views
            .mapNotNull { view -> view.collectionType.toLibraryKind()?.let { view to it } }
            .map { (view, kind) -> async { mapper.library(view, kind, count(session, view.id, kind)) } }
            .awaitAll()
    }

    private suspend fun count(
        session: Session,
        libraryId: UUID,
        kind: LibraryKind,
    ): Int? = runSuspendCatching {
        session.api.libraryApi.getItems(
            userId = session.userId,
            parentId = libraryId,
            recursive = true,
            includeItemTypes = listOf(kind.countedType),
            limit = 0,
            enableTotalRecordCount = true,
        ).content.totalRecordCount
    }.getOrNull()

    private suspend fun resume(session: Session): List<BaseItemDto> = session.api.libraryApi.getResumeItems(
        userId = session.userId,
        limit = ROW_LIMIT,
        mediaTypes = listOf(MediaType.VIDEO),
        // Music videos play in the music player, from the start.
        excludeItemTypes = listOf(BaseItemKind.MUSIC_VIDEO),
        fields = FIELDS,
        enableUserData = true,
    ).content.items.uniqueBy("resume")

    private suspend fun nextUp(session: Session): List<BaseItemDto> = session.api.showApi.getNextUp(
        userId = session.userId,
        limit = ROW_LIMIT,
        fields = FIELDS,
        enableUserData = true,
        // Episodes already started are in the resume list.
        enableResumable = false,
    ).content.items.uniqueBy("next up")

    private suspend fun latest(
        session: Session,
        userId: UUID,
        library: Library,
    ): List<BaseItemDto> {
        val items = session.api.libraryApi.getLatestMedia(
            userId = userId,
            parentId = library.id,
            fields = FIELDS,
            enableUserData = true,
            limit = ROW_LIMIT,
        ).content.uniqueBy("latest ${library.kind} ${library.id}")
        return if (library.kind == LibraryKind.Shows) asShows(session, userId, items) else items
    }

    /**
     * "New in shows" lists shows: the server hands out a season or an episode
     * when only that part is new, which would put a season poster in the row
     * and open the season. Those become their show, once each, in the same order.
     */
    private suspend fun asShows(
        session: Session,
        userId: UUID,
        items: List<BaseItemDto>,
    ): List<BaseItemDto> {
        val showIds = items.map { if (it.type == BaseItemKind.SERIES) it.id else it.seriesId }
        val missing = showIds.filterNotNull().filter { id -> items.none { it.id == id } }.distinct()
        val shows = if (missing.isEmpty()) {
            emptyMap()
        } else {
            session.api.libraryApi.getItems(
                userId = userId,
                ids = missing,
                fields = FIELDS,
                enableUserData = true,
            ).content.items.associateBy { it.id }
        }
        return items.mapIndexedNotNull { index, item ->
            val id = showIds[index] ?: return@mapIndexedNotNull item
            if (item.id == id) item else shows[id]
        }.distinctBy { it.id }
    }

    /** The movie and show libraries of [kinds], without the recording folders. */
    private suspend fun kindLibraries(session: Session, kinds: Set<LibraryKind>): List<KindLibrary> {
        val recordings = recordingFolders.of(session.api, session.userId)
        val views = session.api.userViewApi.getUserViews(userId = session.userId).content.items
        return libraryKindsOf(views, kinds, recordings)
    }

    private fun List<Library>.movieAndShow(): List<KindLibrary> = mapNotNull {
        if (it.kind == LibraryKind.Movies || it.kind == LibraryKind.Shows) KindLibrary(it.id, it.kind) else null
    }

    /** Counts only: no titles or names belong in the log. */
    private fun HomeContent.summary(resume: Int, nextUp: Int): String {
        val latestCounts = latest.joinToString("") { (library, items) -> ", latest ${library.kind} ${items.size}" }
        return "libraries ${libraries.size}, resume $resume, next up $nextUp$latestCounts, " +
            "favorites ${favorites.size}, recent albums ${recentAlbums.size}, favorite songs ${favoriteSongs.size}, " +
            "channels ${liveChannels.size}, recordings ${recordings.size}"
    }

    private fun requireSession(): Session = checkNotNull(sessions.session.value) { "No profile is signed in" }

    private val Session.userId: UUID get() = UUID.fromString(user.userId)

    private fun SpotlightType.matches(kind: ItemKind): Boolean = when (this) {
        SpotlightType.All -> kind == ItemKind.Movie || kind == ItemKind.Series || kind == ItemKind.Episode
        SpotlightType.Movies -> kind == ItemKind.Movie
        SpotlightType.Shows -> kind == ItemKind.Series || kind == ItemKind.Episode
    }

    private val LibraryKind.countedType: BaseItemKind
        get() = when (this) {
            LibraryKind.Movies -> BaseItemKind.MOVIE
            LibraryKind.Shows -> BaseItemKind.SERIES
            LibraryKind.Music -> BaseItemKind.MUSIC_ALBUM
            LibraryKind.MusicVideos -> BaseItemKind.MUSIC_VIDEO
            LibraryKind.HomeVideos -> BaseItemKind.VIDEO
        }

    private companion object {
        const val TAG = "Home"
        val DefaultKinds = listOf(LibraryKind.Movies, LibraryKind.Shows, LibraryKind.Music)
        const val ROW_LIMIT = 16
        const val RECENT_SONGS = 200
        const val FAVORITE_SONGS = 100
        const val FAVORITES = 40
        val FIELDS = listOf(ItemFields.OVERVIEW, ItemFields.GENRES, ItemFields.MEDIA_STREAMS)
    }
}

/**
 * One spotlight from several sources: "continue watching" ([started]) first in
 * its own order, then the titles of the [other] sources shuffled together,
 * each title once, cut to [count].
 */
internal fun <T> spotlightPool(
    started: List<T>,
    other: List<List<T>>,
    count: Int,
    random: Random,
    id: (T) -> Any,
): List<T> {
    val seen = started.mapTo(HashSet(), id)
    val mixed = other.flatten().filter { seen.add(id(it)) }.shuffled(random)
    return (started.distinctBy(id) + mixed).take(count)
}

/** The [limit] newest of the recordings [items], by the time they were made. */
internal fun List<BaseItemDto>.newestRecordings(limit: Int): List<BaseItemDto> =
    sortedByDescending { (it.startDate ?: it.dateCreated)?.toEpochSecond(ZoneOffset.UTC) ?: 0L }.take(limit)

/**
 * The recordings a spotlight of [type] may show, newest first: movies for
 * "Movies", episodes (and shows) for "Shows", both for "All". With [unwatched],
 * not the watched ones.
 */
internal fun List<BaseItemDto>.spotlightRecordings(type: SpotlightType, unwatched: Boolean): List<BaseItemDto> =
    filter { dto ->
        when (type) {
            SpotlightType.All -> dto.type in RecordedMovies || dto.type in RecordedShows
            SpotlightType.Movies -> dto.type in RecordedMovies
            SpotlightType.Shows -> dto.type in RecordedShows
        }
    }
        .filterNot { unwatched && it.userData?.played == true }
        .newestRecordings(Int.MAX_VALUE)

private val RecordedMovies = setOf(BaseItemKind.MOVIE)
private val RecordedShows = setOf(BaseItemKind.EPISODE, BaseItemKind.SERIES)

/**
 * Started titles first (most recent first, as the server orders them, one
 * per show), then next episodes of shows that are not already in the list.
 */
internal fun mergeContinueWatching(resume: List<BaseItemDto>, nextUp: List<BaseItemDto>): List<BaseItemDto> {
    // One entry per show: the most recently watched of its started episodes.
    val started = resume.distinctBy { it.seriesId ?: it.id }
    val seriesInResume = started.mapNotNullTo(HashSet()) { it.seriesId }
    val ids = started.mapTo(HashSet()) { it.id }
    // The server may answer the same episode twice, and the row keys its cards by id.
    val next = nextUp.distinctBy { it.id }
    return started + next.filter { it.id !in ids && (it.seriesId == null || it.seriesId !in seriesInResume) }
}
