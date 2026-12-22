package io.github.glacier_jellyfin.androidtv.core.data.media

import io.github.glacier_jellyfin.androidtv.core.data.Session
import io.github.glacier_jellyfin.androidtv.core.data.SessionManager
import io.github.glacier_jellyfin.androidtv.core.data.settings.ServerPreferencesRepository
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleMode
import io.github.glacier_jellyfin.androidtv.core.jellyfin.runSuspendCatching
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.personApi
import org.jellyfin.sdk.api.client.extensions.playlistApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.trickPlayApi
import org.jellyfin.sdk.api.client.extensions.userDataApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.BaseItemPerson
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.PersonKind
import org.jellyfin.sdk.model.api.SortOrder

@Singleton
class DetailRepository @Inject constructor(
    private val sessions: SessionManager,
    private val ageFilter: AgeFilter,
    private val serverPreferences: ServerPreferencesRepository,
    private val folders: FolderRepository,
) {

    private val _playedChanged = MutableSharedFlow<UUID>(extraBufferCapacity = 8)

    /** A title the user marked watched or unwatched: lists showing its state or progress are stale. */
    val playedChanged: SharedFlow<UUID> = _playedChanged.asSharedFlow()

    private val _favoriteChanged = MutableSharedFlow<UUID>(extraBufferCapacity = 8)

    /** A title the user added to or removed from the favorites: lists of favorites are stale. */
    val favoriteChanged: SharedFlow<UUID> = _favoriteChanged.asSharedFlow()

    suspend fun details(id: UUID): ItemDetails = withContext(Dispatchers.IO) {
        val session = requireSession()
        val dto = session.api.libraryApi.getItem(itemId = id, userId = session.userId).content
        val mapper = MediaMapper(session.api)
        ItemDetails(
            item = mapper.item(dto),
            cast = cast(session, dto),
            tracks = tracks(dto),
            trailers = Trailers(
                localCount = dto.localTrailerCount ?: 0,
                youTube = dto.remoteTrailers.orEmpty()
                    .mapNotNull { link ->
                        link.url?.let(::youTubeId)?.let { YouTubeTrailer(it, link.name?.takeIf(String::isNotBlank)) }
                    }
                    // Metadata providers often list the same video twice.
                    .distinctBy { it.videoId },
            ),
            seriesId = dto.seriesId,
            seasonId = dto.seasonId,
            premiereDate = dto.premiereDate?.toLocalDate(),
            seasonCount = dto.childCount.takeIf { dto.type == BaseItemKind.SERIES },
            episodeCount = dto.recursiveItemCount.takeIf { dto.type == BaseItemKind.SERIES },
            chapters = chapters(session, dto),
            trickplay = trickplay(session, dto),
            tagline = dto.taglines?.firstOrNull { it.isNotBlank() }?.trim(),
            directors = dto.people.orEmpty()
                .filter { it.type == PersonKind.DIRECTOR }
                .mapNotNull { it.name?.takeIf(String::isNotBlank) }
                .distinct(),
            studios = dto.studios.orEmpty().mapNotNull { it.name?.takeIf(String::isNotBlank) },
            versions = versions(session, dto),
            backdropUrls = mapper.backdrops(dto),
        )
    }

    /** Each file of a title with several, with its own tracks and seek previews. */
    private fun versions(session: Session, dto: BaseItemDto): List<MediaVersion> {
        val sources = dto.mediaSources.orEmpty()
        if (sources.size < 2) return emptyList()
        return sources.mapNotNull { source ->
            val id = source.id ?: return@mapNotNull null
            val streams = source.mediaStreams.orEmpty()
            val video = streams.firstOrNull { it.type == MediaStreamType.VIDEO }
            MediaVersion(
                id = id,
                name = source.name?.takeIf(String::isNotBlank),
                edition = editionOf(source.name, dto.name),
                width = video?.width,
                height = video?.height,
                quality = videoQuality(streams),
                videoCodec = video?.codec,
                sizeBytes = source.size,
                runtimeMs = source.runTimeTicks?.let { it / TICKS_PER_MS },
                tracks = tracks(source, null),
                trickplay = trickplay(session, dto, id),
            )
        }
    }

    private fun chapters(session: Session, dto: BaseItemDto): List<Chapter> =
        dto.chapters.orEmpty().mapIndexed { index, chapter ->
            Chapter(
                name = chapter.name.orEmpty(),
                startMs = chapter.startPositionTicks / TICKS_PER_MS,
                imageUrl = chapter.imageTag?.let { tag ->
                    session.api.imageApi.getItemImageUrl(
                        itemId = dto.id,
                        imageType = ImageType.CHAPTER,
                        imageIndex = index,
                        tag = tag,
                        maxWidth = 600,
                    )
                },
            )
        }

    /** The resolution closest to the design's 340-wide preview; of the first file unless [sourceId] names one. */
    private fun trickplay(
        session: Session,
        dto: BaseItemDto,
        sourceId: String? = null,
    ): Trickplay? {
        val source = sourceId ?: dto.mediaSources?.firstOrNull()?.id ?: dto.id.toString().replace("-", "")
        val sizes = dto.trickplay?.get(
            source,
        ) ?: dto.trickplay?.values?.firstOrNull().takeIf { sourceId == null } ?: return null
        val info = sizes.values.minByOrNull { kotlin.math.abs(it.width - TRICKPLAY_WIDTH) } ?: return null
        val perTile = (info.tileWidth * info.tileHeight).coerceAtLeast(1)
        val tiles = (info.thumbnailCount + perTile - 1) / perTile
        val sourceId = runCatching { UUID.fromString(source.replaceFirst(UUID_PARTS, "$1-$2-$3-$4-$5")) }.getOrNull()
        return Trickplay(
            width = info.width,
            height = info.height,
            columns = info.tileWidth,
            rows = info.tileHeight,
            count = info.thumbnailCount,
            intervalMs = info.interval.toLong(),
            tileUrls = (0 until tiles).map { index ->
                session.api.trickPlayApi.getTrickplayTileImageUrl(
                    itemId = dto.id,
                    width = info.width,
                    index = index,
                    mediaSourceId = sourceId,
                )
            },
        )
    }

    /** Trailer files of [id], in the server's order. */
    suspend fun localTrailers(id: UUID): List<LocalTrailer> = withContext(Dispatchers.IO) {
        val session = requireSession()
        session.api.libraryApi.getLocalTrailers(itemId = id, userId = session.userId).content.map { dto ->
            LocalTrailer(
                id = dto.id,
                name = dto.name?.takeIf { it.isNotBlank() },
                durationMs = dto.runTimeTicks?.let { it / TICKS_PER_MS },
                imageUrl = dto.imageTags?.get(ImageType.PRIMARY)?.let { tag ->
                    session.api.imageApi.getItemImageUrl(
                        itemId = dto.id,
                        imageType = ImageType.PRIMARY,
                        tag = tag,
                        maxWidth = 600,
                    )
                },
            )
        }
    }

    /**
     * The library [id] is in, found through its ancestors: null when none is among them or the server fails.
     * [fallback] is the kind to assume when the library does not name its own.
     */
    suspend fun library(id: UUID, fallback: LibraryKind): LibraryRef? = withContext(Dispatchers.IO) {
        val session = requireSession()
        runSuspendCatching { session.api.libraryApi.getAncestors(itemId = id, userId = session.userId).content }
            .getOrNull()
            ?.firstOrNull { it.type == BaseItemKind.COLLECTION_FOLDER }
            ?.let { LibraryRef(it.id, it.collectionType.toLibraryKind() ?: fallback, it.name) }
    }

    suspend fun seasons(seriesId: UUID): List<Season> = withContext(Dispatchers.IO) {
        val session = requireSession()
        session.api.showApi.getSeasons(seriesId = seriesId, userId = session.userId, enableUserData = true)
            .content.items.uniqueBy("seasons").map {
                Season(
                    id = it.id,
                    number = it.indexNumber,
                    name = it.name.orEmpty(),
                    unwatchedCount = it.userData?.unplayedItemCount,
                )
            }
    }

    suspend fun episodes(seriesId: UUID, seasonId: UUID): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        session.api.showApi.getEpisodes(
            seriesId = seriesId,
            userId = session.userId,
            seasonId = seasonId,
            fields = listOf(ItemFields.OVERVIEW, ItemFields.MEDIA_STREAMS),
            enableUserData = true,
        ).content.items.uniqueBy("episodes").let(::specialsOrder).map(mapper::item).let { ageFilter.screen(it) }
    }

    /** The episode to play for a show: in progress, else the next unwatched one. */
    suspend fun nextEpisode(seriesId: UUID): MediaItem? = withContext(Dispatchers.IO) {
        val session = requireSession()
        session.api.showApi.getNextUp(userId = session.userId, seriesId = seriesId, limit = 1, enableUserData = true)
            .content.items.firstOrNull()?.let(MediaMapper(session.api)::item)
    }

    /** The episodes before and after [episodeId] in the whole show, across seasons. */
    suspend fun neighbours(seriesId: UUID, episodeId: UUID): EpisodeNeighbours = withContext(Dispatchers.IO) {
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        val items = session.api.showApi.getEpisodes(
            seriesId = seriesId,
            userId = session.userId,
            adjacentTo = episodeId,
            enableUserData = true,
        ).content.items
        val index = items.indexOfFirst { it.id == episodeId }
        if (index < 0) return@withContext EpisodeNeighbours(null, null)
        EpisodeNeighbours(
            previous = items.getOrNull(index - 1)?.let(mapper::item),
            next = items.getOrNull(index + 1)?.let(mapper::item),
        )
    }

    /** Every episode of the show except its specials, in an order only [seed] decides. */
    suspend fun shuffledEpisodes(seriesId: UUID, seed: Long): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        val episodes = session.api.showApi
            .getEpisodes(seriesId = seriesId, userId = session.userId, enableUserData = true)
            .content.items
        showShuffle(episodes, seed) { it.parentIndexNumber }.map(mapper::item).let { ageFilter.screen(it) }
    }

    /** An artist's music videos, newest first. */
    suspend fun artistVideos(artistId: UUID): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        session.api.libraryApi.getItems(
            userId = session.userId,
            artistIds = listOf(artistId),
            includeItemTypes = listOf(BaseItemKind.MUSIC_VIDEO),
            recursive = true,
            enableUserData = true,
            sortBy = listOf(ItemSortBy.PRODUCTION_YEAR, ItemSortBy.PREMIERE_DATE, ItemSortBy.SORT_NAME),
            sortOrder = listOf(SortOrder.DESCENDING, SortOrder.DESCENDING, SortOrder.ASCENDING),
        ).content.items.uniqueBy("artist videos").map(mapper::item)
    }

    /** A playlist's videos in its order; songs are left out. */
    suspend fun playlistVideos(playlistId: UUID): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        session.api.playlistApi.getPlaylistItems(
            playlistId = playlistId,
            userId = session.userId,
            enableUserData = true,
        )
            .content.items
            .filter { it.mediaType == MediaType.VIDEO }
            .map(mapper::item)
            .let { ageFilter.screen(it) }
    }

    /** What the video player plays one after another: a playlist's videos, an artist's music videos, or a home video folder's. */
    suspend fun videoQueue(sourceId: UUID, shuffleSeed: Long? = null): VideoQueue {
        val kind = details(sourceId).item.kind
        return when {
            kind == ItemKind.Series && shuffleSeed != null ->
                VideoQueue(shuffledEpisodes(sourceId, shuffleSeed), cyclic = true)

            kind == ItemKind.Artist -> VideoQueue(artistVideos(sourceId))

            kind == ItemKind.Playlist -> VideoQueue(playlistVideos(sourceId))

            else -> VideoQueue(folders.videos(sourceId), upNextPrompt = false)
        }
    }

    /** [id]'s neighbours in [queue] (see [videoQueue]). */
    fun neighboursIn(
        queue: List<MediaItem>,
        id: UUID,
        cyclic: Boolean = false,
    ): EpisodeNeighbours {
        val index = queue.indexOfFirst { it.id == id }
        if (index < 0) return EpisodeNeighbours(null, null)
        val next = neighbourIndexAfter(index, queue.size, cyclic)
        return EpisodeNeighbours(queue.getOrNull(index - 1), next?.let(queue::get))
    }

    suspend fun similar(id: UUID): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        session.api.libraryApi.getSimilarItems(itemId = id, userId = session.userId, limit = SIMILAR_LIMIT)
            .content.items.uniqueBy("similar").map(mapper::item).let { ageFilter.screen(it) }
    }

    /** Movies of a Jellyfin collection in release order (design: "chronological"). */
    suspend fun collectionItems(id: UUID): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        session.api.libraryApi.getItems(
            userId = session.userId,
            parentId = id,
            fields = listOf(ItemFields.GENRES, ItemFields.OVERVIEW),
            enableUserData = true,
            sortBy = listOf(ItemSortBy.PRODUCTION_YEAR, ItemSortBy.PREMIERE_DATE, ItemSortBy.SORT_NAME),
            sortOrder = listOf(SortOrder.ASCENDING),
        ).content.items.uniqueBy("collection").map(mapper::item).let { ageFilter.screen(it) }
    }

    suspend fun person(id: UUID): PersonDetails = withContext(Dispatchers.IO) {
        val session = requireSession()
        val mapper = MediaMapper(session.api)
        val dto = session.api.libraryApi.getItem(itemId = id, userId = session.userId).content
        val credits = session.api.libraryApi.getItems(
            userId = session.userId,
            personIds = listOf(id),
            recursive = true,
            includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
            fields = listOf(ItemFields.PEOPLE, ItemFields.GENRES),
            enableUserData = true,
            sortBy = listOf(ItemSortBy.PRODUCTION_YEAR, ItemSortBy.PREMIERE_DATE, ItemSortBy.SORT_NAME),
            sortOrder = listOf(SortOrder.DESCENDING, SortOrder.DESCENDING, SortOrder.ASCENDING),
        ).content.items.uniqueBy("person credits").map { item ->
            Credit(mapper.item(item), item.people?.firstOrNull { it.id == id }?.role?.takeIf { it.isNotBlank() })
        }.let { credits ->
            val kept = ageFilter.screen(credits.map { it.item }).associateBy { it.id }
            credits.mapNotNull { credit -> kept[credit.item.id]?.let { credit.copy(item = it) } }
        }
        PersonDetails(
            id = dto.id,
            name = dto.name.orEmpty(),
            biography = plainText(dto.overview),
            born = dto.premiereDate?.toLocalDate(),
            birthplace = dto.productionLocations?.firstOrNull(),
            imageUrl = dto.imageTags?.get(ImageType.PRIMARY)?.let { tag ->
                session.api.imageApi.getItemImageUrl(
                    itemId = dto.id,
                    imageType = ImageType.PRIMARY,
                    tag = tag,
                    maxWidth = 600,
                )
            },
            isFavorite = dto.userData?.isFavorite ?: false,
            credits = credits,
            tmdbId = dto.providerIds?.get("Tmdb")?.toIntOrNull(),
        )
    }

    /**
     * The library's person for a TMDB cast member: the one carrying that TMDB id,
     * else the only one with exactly that name. Null when the library has no match.
     */
    suspend fun findPerson(tmdbId: Int, name: String): UUID? = withContext(Dispatchers.IO) {
        if (name.isBlank()) return@withContext null
        val session = requireSession()
        val people = session.api.personApi.getPersons(
            searchTerm = name,
            userId = session.userId,
            fields = listOf(ItemFields.PROVIDER_IDS),
            limit = PERSON_MATCH_LIMIT,
        ).content.items
        people.firstOrNull { it.providerIds?.get("Tmdb")?.toIntOrNull() == tmdbId }?.id
            ?: people.filter { it.name.equals(name, ignoreCase = true) }.singleOrNull()?.id
    }

    suspend fun setPlayed(id: UUID, played: Boolean) {
        val api = requireSession().api.userDataApi
        withContext(Dispatchers.IO) {
            if (played) api.markPlayedItem(itemId = id) else api.markUnplayedItem(itemId = id)
        }
        _playedChanged.tryEmit(id)
    }

    suspend fun setFavorite(id: UUID, favorite: Boolean) {
        val api = requireSession().api.userDataApi
        withContext(Dispatchers.IO) {
            if (favorite) api.markFavoriteItem(itemId = id) else api.unmarkFavoriteItem(itemId = id)
        }
        _favoriteChanged.tryEmit(id)
    }

    private fun cast(session: Session, dto: BaseItemDto): List<CastMember> = actingPeople(dto.people.orEmpty())
        .take(CAST_LIMIT)
        .map { person ->
            CastMember(
                id = person.id,
                name = person.name.orEmpty(),
                role = person.role?.takeIf { it.isNotBlank() },
                imageUrl = person.primaryImageTag?.let { tag ->
                    session.api.imageApi.getItemImageUrl(
                        itemId = person.id,
                        imageType = ImageType.PRIMARY,
                        tag = tag,
                        maxWidth = 280,
                    )
                },
            )
        }

    private fun tracks(dto: BaseItemDto): TrackChoices? = tracks(
        dto.mediaSources?.firstOrNull() ?: return null,
        dto.mediaStreams,
    )

    /** Tracks of one file; [fallback] when the source lists no streams of its own. */
    private fun tracks(source: MediaSourceInfo, fallback: List<MediaStream>?): TrackChoices? {
        val streams = source.mediaStreams ?: fallback ?: return null
        val audio = streams.filter { it.type == MediaStreamType.AUDIO }.map { it.toTrack() }
        val subtitles = streams.filter { it.type == MediaStreamType.SUBTITLE }.map { it.toTrack() }
        if (audio.isEmpty() && subtitles.isEmpty()) return null
        val defaultAudio = mainInsteadOfExtra(source.defaultAudioStreamIndex ?: audio.firstOrNull()?.index, audio)
        val onlyForced = serverPreferences.preferences.value?.subtitleMode == SubtitleMode.OnlyForced
        // The server uses -1 for "no subtitles".
        val serverSubtitle = source.defaultSubtitleStreamIndex?.takeIf { it >= 0 }
        return TrackChoices(
            audio = audio,
            subtitles = subtitles,
            defaultAudio = defaultAudio,
            defaultSubtitle = fullInsteadOfForced(
                serverSubtitle,
                subtitles,
                audio.firstOrNull { it.index == defaultAudio },
                onlyForced,
            ),
            serverSubtitle = serverSubtitle,
            onlyForced = onlyForced,
        )
    }

    private fun requireSession(): Session = checkNotNull(sessions.session.value) { "No profile is signed in" }

    private val Session.userId: UUID get() = UUID.fromString(user.userId)

    private companion object {
        const val TICKS_PER_MS = 10_000L
        const val TRICKPLAY_WIDTH = 320
        val UUID_PARTS = Regex("^(.{8})(.{4})(.{4})(.{4})(.{12})$")
        const val SIMILAR_LIMIT = 12
        const val CAST_LIMIT = 20
        const val PERSON_MATCH_LIMIT = 20
    }
}

/**
 * The server sorts the specials season by name, so "10" comes before "2".
 * Puts it in episode order. Other seasons are returned as they are, since their
 * inserted specials are already placed where they aired.
 */
internal fun specialsOrder(items: List<BaseItemDto>): List<BaseItemDto> {
    if (items.isEmpty() || items.any { it.parentIndexNumber != 0 }) return items
    return items.sortedWith(
        compareBy<BaseItemDto> { it.indexNumber == null }
            .thenBy { it.indexNumber }
            .thenBy(nullsLast()) { it.premiereDate }
            .thenBy { it.name.orEmpty().lowercase() },
    )
}

/**
 * Actors and guest stars, one entry per person: someone with several roles is listed
 * once, roles joined. The cast row keys its cards by person.
 */
internal fun actingPeople(people: List<BaseItemPerson>): List<BaseItemPerson> = people
    .filter { it.type == PersonKind.ACTOR || it.type == PersonKind.GUEST_STAR }
    .groupBy { it.id }
    .map { (_, entries) ->
        val roles = entries.mapNotNull { it.role?.takeIf(String::isNotBlank) }.distinct()
        entries.first().copy(role = roles.joinToString(" / ").takeIf { it.isNotEmpty() })
    }

/** A show's [episodes] without its specials (season 0; an unnumbered season stays), shuffled by [seed]. */
internal fun <T> showShuffle(
    episodes: List<T>,
    seed: Long,
    season: (T) -> Int?,
): List<T> = episodes.filter { season(it) != 0 }.shuffled(Random(seed))

/** The index that follows [index] in a queue of [size]; after the last one a [cyclic] queue starts over. */
internal fun neighbourIndexAfter(
    index: Int,
    size: Int,
    cyclic: Boolean,
): Int? = when {
    index + 1 < size -> index + 1
    cyclic && size > 1 -> 0
    else -> null
}
