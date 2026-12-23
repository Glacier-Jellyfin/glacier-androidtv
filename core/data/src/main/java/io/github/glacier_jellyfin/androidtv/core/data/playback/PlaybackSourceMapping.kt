package io.github.glacier_jellyfin.androidtv.core.data.playback

import io.github.glacier_jellyfin.androidtv.core.data.media.toTrack
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod

/** The video stream as the server describes it. */
fun MediaStream.toSourceVideo() = SourceVideo(
    codec = codec,
    profile = profile,
    width = width,
    height = height,
    bitDepth = bitDepth,
    frameRate = realFrameRate ?: averageFrameRate,
    rangeType = videoRangeType.serialName,
    dolbyVisionProfile = dvProfile,
    rotation = rotation,
)

/** The audio stream as the server describes it. */
fun MediaStream.toSourceAudio() = SourceAudio(index, codec, profile, channels, sampleRate, bitRate)

/** The subtitles among [streams] that can be shown, with the address of a file made absolute with [baseUrl]. */
internal fun subtitlesOf(streams: List<MediaStream>, baseUrl: String): List<PlaybackSubtitle> =
    streams.filter { it.type == MediaStreamType.SUBTITLE }.mapNotNull { stream ->
        val delivery = when (stream.deliveryMethod) {
            SubtitleDeliveryMethod.EMBED -> SubtitleDelivery.Embedded

            SubtitleDeliveryMethod.EXTERNAL, SubtitleDeliveryMethod.HLS -> SubtitleDelivery.External

            SubtitleDeliveryMethod.ENCODE -> SubtitleDelivery.BurnIn

            // Drop and unknown methods cannot be shown.
            else -> return@mapNotNull null
        }
        val url = stream.deliveryUrl?.let { if (it.startsWith("http")) it else baseUrl + it }
        if (delivery == SubtitleDelivery.External && url == null) {
            null
        } else {
            PlaybackSubtitle(stream.toTrack(), delivery, url)
        }
    }

/** The file behind [source]; [reasons] as they stand in the transcode URL, comma separated. */
internal fun sourceFile(
    source: MediaSourceInfo,
    method: PlaybackMethod,
    reasons: String?,
): SourceFile {
    val streams = source.mediaStreams.orEmpty()
    return SourceFile(
        container = source.container,
        sizeBytes = source.size,
        bitrate = source.bitrate,
        streamContainer = source.transcodingContainer?.uppercase()?.takeIf {
            method != PlaybackMethod.DirectPlay
        }?.let {
            if (source.transcodingSubProtocol == MediaStreamProtocol.HLS) "HLS · $it" else it
        },
        video = streams.firstOrNull { it.type == MediaStreamType.VIDEO }?.toSourceVideo(),
        audio = streams.filter { it.type == MediaStreamType.AUDIO && !it.isExternal }
            .map { it.toSourceAudio() },
        transcodeReasons = reasons?.split(',')?.filter { it.isNotBlank() }.orEmpty(),
    )
}

/**
 * See [PlaybackSource.streamBitrate]. [copyDemand] for a copied picture and [ladderBitrate] for a ladder go first;
 * [limit] is what a transcode was held to.
 */
internal fun streamBitrate(
    method: PlaybackMethod,
    copyDemand: Int?,
    ladderBitrate: Int?,
    sourceBitrate: Int?,
    limit: Int?,
): Int? = when {
    // The picture as it is, plus the converted audio.
    copyDemand != null -> copyDemand

    ladderBitrate != null -> ladderBitrate

    else -> listOfNotNull(
        sourceBitrate,
        limit.takeIf { method != PlaybackMethod.DirectPlay },
    ).minOrNull()
}

/** See [PlaybackSource.pictureHeight]. [ladderStart] is the tier a ladder starts with, null without a ladder. */
internal fun pictureHeight(
    method: PlaybackMethod,
    copied: Boolean,
    ladderStart: StreamBudget.Resolution?,
    deliveredHeights: Map<StreamBudget.Resolution, Int?>,
    sourceHeight: Int?,
    displayHeight: Int,
): Int? = when {
    // A copied picture keeps the source's height, even where the server calls the stream a direct stream.
    copied -> sourceHeight

    // The height the server delivers, not the one asked for (960x540 for a 1008x560 box).
    ladderStart != null -> deliveredHeights[ladderStart] ?: ladderStart.height

    method == PlaybackMethod.Transcode -> sourceHeight?.let { minOf(it, displayHeight) }

    else -> null
}
