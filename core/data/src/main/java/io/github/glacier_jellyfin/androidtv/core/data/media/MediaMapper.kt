package io.github.glacier_jellyfin.androidtv.core.data.media

import java.util.UUID
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.videoApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.VideoRangeType

private const val TICKS_PER_MS = 10_000L
private const val TICKS_PER_MINUTE = 600_000_000L
private const val UHD_MIN_WIDTH = 3200

/** Kinds whose cards count the unwatched titles inside. */
private val UnwatchedCounted = setOf(ItemKind.Series, ItemKind.Season, ItemKind.Collection)

/** Widths requested from the server; images are scaled down there, not on the TV. */
private object ImageWidth {
    const val POSTER = 480
    const val THUMB = 720
    const val BACKDROP = 1920
    const val LIBRARY = 720
    const val COVER_SMALL = 160
    const val COVER_LARGE = 960
}

/** "4K", "HDR" and the like of the first video stream; null for plain HD. */
internal fun videoQuality(streams: List<MediaStream>?): VideoQuality? {
    val video = streams?.firstOrNull { it.type == MediaStreamType.VIDEO } ?: return null
    val hdr = when (video.videoRangeType) {
        VideoRangeType.HDR10 -> HdrFormat.Hdr10

        VideoRangeType.HDR10_PLUS -> HdrFormat.Hdr10Plus

        VideoRangeType.HLG -> HdrFormat.Hlg

        VideoRangeType.DOVI,
        VideoRangeType.DOVI_WITH_HDR10,
        VideoRangeType.DOVI_WITH_HLG,
        VideoRangeType.DOVI_WITH_SDR,
        VideoRangeType.DOVI_WITH_EL,
        VideoRangeType.DOVI_WITH_HDR10_PLUS,
        VideoRangeType.DOVI_WITH_ELHDR10_PLUS,
        -> HdrFormat.DolbyVision

        else -> null
    }
    val uhd = (video.width ?: 0) >= UHD_MIN_WIDTH
    return VideoQuality(uhd, hdr).takeIf { uhd || hdr != null }
}

internal fun CollectionType?.toLibraryKind(): LibraryKind? = when (this) {
    CollectionType.MOVIES -> LibraryKind.Movies
    CollectionType.TVSHOWS -> LibraryKind.Shows
    CollectionType.MUSIC -> LibraryKind.Music
    CollectionType.MUSICVIDEOS -> LibraryKind.MusicVideos
    CollectionType.HOMEVIDEOS -> LibraryKind.HomeVideos
    else -> null
}

internal class MediaMapper(private val api: ApiClient) {

    fun item(dto: BaseItemDto): MediaItem {
        val kind = when (dto.type) {
            BaseItemKind.MOVIE -> ItemKind.Movie
            BaseItemKind.SERIES -> ItemKind.Series
            BaseItemKind.SEASON -> ItemKind.Season
            BaseItemKind.EPISODE -> ItemKind.Episode
            BaseItemKind.MUSIC_ALBUM -> ItemKind.Album
            BaseItemKind.BOX_SET -> ItemKind.Collection
            BaseItemKind.GENRE -> ItemKind.Genre
            BaseItemKind.MUSIC_ARTIST -> ItemKind.Artist
            BaseItemKind.PLAYLIST -> ItemKind.Playlist
            BaseItemKind.MUSIC_VIDEO -> ItemKind.MusicVideo
            BaseItemKind.AUDIO -> ItemKind.Song
            BaseItemKind.PERSON -> ItemKind.Person
            else -> ItemKind.Other
        }
        val runtimeTicks = dto.runTimeTicks
        val position = dto.userData?.playbackPositionTicks ?: 0
        val remaining = if (runtimeTicks != null &&
            position > 0
        ) {
            ((runtimeTicks - position) / TICKS_PER_MINUTE).toInt()
        } else {
            null
        }
        return MediaItem(
            id = dto.id,
            kind = kind,
            title = dto.name.orEmpty().let { if (kind == ItemKind.Episode) episodeTitle(it, dto.seriesName) else it },
            sortName = dto.sortName,
            year = dto.productionYear,
            endYear = dto.endDate?.year?.takeIf { kind == ItemKind.Series },
            ongoing = kind == ItemKind.Series && dto.status.equals("Continuing", ignoreCase = true),
            communityRating = dto.communityRating,
            officialRating = dto.officialRating,
            runtimeMinutes = runtimeTicks?.let { (it / TICKS_PER_MINUTE).toInt() },
            runtimeMs = runtimeTicks?.let { it / TICKS_PER_MS },
            genres = dto.genres.orEmpty(),
            overview = plainText(dto.overview),
            parentTitle = when (kind) {
                ItemKind.Album -> dto.albumArtist
                ItemKind.Song, ItemKind.MusicVideo -> artists(dto)
                else -> dto.seriesName
            },
            album = dto.album.takeIf { kind == ItemKind.Song },
            seriesId = dto.seriesId,
            artistId = dto.albumArtists?.firstOrNull()?.id?.takeIf { kind == ItemKind.Album },
            seasonNumber = dto.parentIndexNumber,
            episodeNumber = dto.indexNumber,
            progress = dto.userData?.playedPercentage?.let { (it / 100).toFloat() }?.takeIf { it > 0f },
            remainingMinutes = remaining,
            resumePositionMs = position / TICKS_PER_MS,
            // Collections count their unwatched titles like a show its episodes; all seen, they are played.
            unwatchedCount = dto.userData?.unplayedItemCount?.takeIf { kind in UnwatchedCounted && it > 0 },
            isFavorite = dto.userData?.isFavorite ?: false,
            played =
                dto.userData?.played == true || (kind == ItemKind.Collection && dto.userData?.unplayedItemCount == 0),
            childCount = when (kind) {
                ItemKind.Genre -> listOfNotNull(dto.movieCount, dto.seriesCount).sum().takeIf { it > 0 }
                ItemKind.Artist -> dto.albumCount
                else -> dto.childCount
            },
            quality = quality(dto),
            posterUrl = poster(dto),
            thumbUrl = thumb(dto),
            showThumbUrl = showThumb(dto) ?: thumb(dto),
            backdropUrl = backdrop(dto),
        )
    }

    fun track(dto: BaseItemDto): MusicTrack {
        val audio = dto.mediaStreams?.firstOrNull { it.type == MediaStreamType.AUDIO }
        val video = dto.type == BaseItemKind.MUSIC_VIDEO
        return MusicTrack(
            id = dto.id,
            title = dto.name.orEmpty(),
            artist = artists(dto),
            album = dto.album,
            albumId = dto.albumId,
            year = dto.productionYear,
            number = dto.indexNumber,
            disc = dto.parentIndexNumber,
            durationMs = (dto.runTimeTicks ?: 0) / TICKS_PER_MS,
            // A video's own 16:9 picture, not the cover of the album it may name.
            coverUrl = if (video) thumb(dto) ?: poster(dto) else cover(dto, ImageWidth.COVER_SMALL),
            largeCoverUrl = if (video) thumb(dto) ?: poster(dto) else cover(dto, ImageWidth.COVER_LARGE),
            format = audio?.let {
                AudioFormat(
                    it.codec,
                    it.sampleRate,
                    it.bitDepth,
                    it.channels,
                    it.bitRate,
                    dto.container,
                )
            },
            isFavorite = dto.userData?.isFavorite ?: false,
            playlistItemId = dto.playlistItemId,
            isVideo = video,
        )
    }

    /** A song's artists, else its album artist. */
    private fun artists(dto: BaseItemDto): String? =
        dto.artists?.filter { it.isNotBlank() }?.joinToString(", ")?.ifEmpty { null } ?: dto.albumArtist

    private fun cover(dto: BaseItemDto, width: Int): String? {
        val albumId = dto.albumId
        val albumTag = dto.albumPrimaryImageTag
        if (albumId != null && albumTag != null) return image(albumId, ImageType.PRIMARY, albumTag, width)
        return dto.imageTags?.get(ImageType.PRIMARY)?.let { image(dto.id, ImageType.PRIMARY, it, width) }
    }

    fun library(
        dto: BaseItemDto,
        kind: LibraryKind,
        itemCount: Int?,
    ) = Library(
        id = dto.id,
        name = dto.name.orEmpty(),
        kind = kind,
        itemCount = itemCount,
        imageUrl = dto.imageTags?.get(ImageType.PRIMARY)
            ?.let { image(dto.id, ImageType.PRIMARY, it, ImageWidth.LIBRARY) },
    )

    private fun quality(dto: BaseItemDto): VideoQuality? = videoQuality(dto.mediaStreams)

    private fun poster(dto: BaseItemDto): String? {
        // Songs show their album's cover first, like the music player.
        if (dto.type == BaseItemKind.AUDIO) return cover(dto, ImageWidth.POSTER)
        dto.imageTags?.get(ImageType.PRIMARY)?.let { return image(dto.id, ImageType.PRIMARY, it, ImageWidth.POSTER) }
        // Episodes without their own poster fall back to the series poster.
        val seriesId = dto.seriesId
        val seriesTag = dto.seriesPrimaryImageTag
        return if (seriesId != null && seriesTag != null) {
            image(
                seriesId,
                ImageType.PRIMARY,
                seriesTag,
                ImageWidth.POSTER,
            )
        } else {
            null
        }
    }

    private fun thumb(dto: BaseItemDto): String? {
        // A home video without a picture of its own shows a frame of itself, grabbed on the device.
        if (VideoFrames.needsFrame(dto.type, dto.imageTags?.get(ImageType.PRIMARY))) {
            val stream = api.videoApi.getVideoStreamUrl(itemId = dto.id, static = true)
            return VideoFrames.encode(stream, VideoFrames.positionMs(dto.runTimeTicks?.let { it / TICKS_PER_MS }))
        }
        // An episode's primary image is its own 16:9 still: more specific than any series art.
        // A home video's is a frame of the video itself.
        if (dto.type == BaseItemKind.EPISODE || dto.type == BaseItemKind.VIDEO) {
            dto.imageTags?.get(ImageType.PRIMARY)?.let { return image(dto.id, ImageType.PRIMARY, it, ImageWidth.THUMB) }
        }
        dto.imageTags?.get(ImageType.THUMB)?.let { return image(dto.id, ImageType.THUMB, it, ImageWidth.THUMB) }
        dto.backdropImageTags?.firstOrNull()?.let { return image(dto.id, ImageType.BACKDROP, it, ImageWidth.THUMB) }
        val parentThumb = dto.parentThumbItemId
        val parentThumbTag = dto.parentThumbImageTag
        if (parentThumb != null && parentThumbTag != null) {
            return image(
                parentThumb,
                ImageType.THUMB,
                parentThumbTag,
                ImageWidth.THUMB,
            )
        }
        return parentBackdrop(dto, ImageWidth.THUMB)
    }

    /** Every backdrop of the item in server order, else those of its parent; the first is [backdrop]'s. */
    fun backdrops(dto: BaseItemDto): List<String> =
        backdropRefs(dto.id, dto.backdropImageTags, dto.parentBackdropItemId, dto.parentBackdropImageTags)
            .map { image(it.itemId, ImageType.BACKDROP, it.tag, ImageWidth.BACKDROP, it.index.takeIf { i -> i > 0 }) }

    /** For episodes, the show's own 16:9 art; null for everything else. */
    private fun showThumb(dto: BaseItemDto): String? {
        if (dto.type != BaseItemKind.EPISODE) return null
        val seriesId = dto.seriesId
        val seriesThumb = dto.seriesThumbImageTag
        if (seriesId != null && seriesThumb != null) {
            return image(
                seriesId,
                ImageType.THUMB,
                seriesThumb,
                ImageWidth.THUMB,
            )
        }
        val parentThumb = dto.parentThumbItemId
        val parentThumbTag = dto.parentThumbImageTag
        if (parentThumb != null && parentThumbTag != null) {
            return image(
                parentThumb,
                ImageType.THUMB,
                parentThumbTag,
                ImageWidth.THUMB,
            )
        }
        return parentBackdrop(dto, ImageWidth.THUMB)
    }

    private fun backdrop(dto: BaseItemDto): String? {
        dto.backdropImageTags?.firstOrNull()?.let { return image(dto.id, ImageType.BACKDROP, it, ImageWidth.BACKDROP) }
        return parentBackdrop(dto, ImageWidth.BACKDROP)
    }

    private fun parentBackdrop(dto: BaseItemDto, width: Int): String? {
        val parent = dto.parentBackdropItemId ?: return null
        val tag = dto.parentBackdropImageTags?.firstOrNull() ?: return null
        return image(parent, ImageType.BACKDROP, tag, width)
    }

    /** A photo of a home video library; null without an image to show. */
    fun photo(dto: BaseItemDto): MediaPhoto? {
        val tag = dto.imageTags?.get(ImageType.PRIMARY) ?: return null
        return MediaPhoto(
            id = dto.id,
            name = dto.name.orEmpty(),
            thumbUrl = image(dto.id, ImageType.PRIMARY, tag, ImageWidth.THUMB),
            fullUrl = image(dto.id, ImageType.PRIMARY, tag, ImageWidth.BACKDROP),
            blurHash = dto.imageBlurHashes?.get(ImageType.PRIMARY)?.get(tag),
            aspectRatio = photoAspectRatio(dto),
            latitude = dto.latitude,
            longitude = dto.longitude,
        )
    }

    private fun photoAspectRatio(dto: BaseItemDto): Float? {
        val width = dto.width ?: 0
        val height = dto.height ?: 0
        if (width > 0 && height > 0) return width.toFloat() / height
        return dto.primaryImageAspectRatio?.toFloat()?.takeIf { it > 0f }
    }

    private fun image(
        id: UUID,
        type: ImageType,
        tag: String,
        maxWidth: Int,
        index: Int? = null,
    ) = api.imageApi.getItemImageUrl(
        itemId = id,
        imageType = type,
        imageIndex = index,
        tag = tag,
        maxWidth = maxWidth,
    )
}

/** One backdrop picture: the item holding it, its tag and its position among that item's backdrops. */
internal data class BackdropRef(
    val itemId: UUID,
    val tag: String,
    val index: Int,
)

/**
 * The backdrops to show, in server order. [index] is the position in the original tag list, so skipped
 * blank tags do not shift the others. An item without backdrops of its own uses its parent's.
 */
internal fun backdropRefs(
    id: UUID,
    tags: List<String?>?,
    parentId: UUID?,
    parentTags: List<String?>?,
): List<BackdropRef> {
    fun refs(owner: UUID, list: List<String?>?) = list.orEmpty()
        .mapIndexedNotNull { index, tag -> tag?.takeIf { it.isNotBlank() }?.let { BackdropRef(owner, it, index) } }
    val own = refs(id, tags)
    if (own.isNotEmpty() || parentId == null) return own
    return refs(parentId, parentTags)
}
