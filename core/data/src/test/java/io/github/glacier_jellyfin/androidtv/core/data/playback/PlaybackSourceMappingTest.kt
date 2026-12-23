package io.github.glacier_jellyfin.androidtv.core.data.playback

import org.jellyfin.sdk.model.api.MediaProtocol
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaSourceType
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackSourceMappingTest {
    private val base = "http://server/jellyfin"

    private fun stream(
        index: Int,
        type: MediaStreamType = MediaStreamType.SUBTITLE,
        delivery: SubtitleDeliveryMethod? = null,
        url: String? = null,
        external: Boolean = false,
    ) = MediaStream(
        type = type,
        index = index,
        codec = "codec$index",
        deliveryMethod = delivery,
        deliveryUrl = url,
        isInterlaced = false,
        isDefault = false,
        isForced = false,
        isHearingImpaired = false,
        isExternal = external,
        isOriginal = false,
        isTextSubtitleStream = false,
        supportsExternalStream = false,
    )

    private fun source(
        streams: List<MediaStream>? = emptyList(),
        transcodingContainer: String? = null,
        protocol: MediaStreamProtocol = MediaStreamProtocol.HTTP,
    ) = MediaSourceInfo(
        protocol = MediaProtocol.FILE,
        id = "1",
        type = MediaSourceType.DEFAULT,
        container = "mkv",
        size = 1_000,
        bitrate = 2_000,
        isRemote = false,
        readAtNativeFramerate = false,
        ignoreDts = false,
        ignoreIndex = false,
        genPtsInput = false,
        supportsTranscoding = false,
        supportsDirectStream = true,
        supportsDirectPlay = true,
        isInfiniteStream = false,
        requiresOpening = false,
        requiresClosing = false,
        requiresLooping = false,
        supportsProbing = false,
        mediaStreams = streams,
        mediaAttachments = emptyList(),
        formats = emptyList(),
        requiredHttpHeaders = emptyMap(),
        transcodingContainer = transcodingContainer,
        transcodingSubProtocol = protocol,
        hasSegments = false,
    )

    @Test
    fun `every delivery method becomes its own delivery, what cannot be shown is dropped`() {
        val subtitles = subtitlesOf(
            listOf(
                stream(0, MediaStreamType.AUDIO, SubtitleDeliveryMethod.EMBED),
                stream(1, delivery = SubtitleDeliveryMethod.EMBED),
                stream(2, delivery = SubtitleDeliveryMethod.EXTERNAL, url = "/a.srt"),
                stream(3, delivery = SubtitleDeliveryMethod.HLS, url = "/b.vtt"),
                stream(4, delivery = SubtitleDeliveryMethod.ENCODE),
                stream(5, delivery = SubtitleDeliveryMethod.DROP, url = "/c.srt"),
                stream(6),
            ),
            base,
        )
        assertEquals(listOf(1, 2, 3, 4), subtitles.map { it.track.index })
        assertEquals(
            listOf(
                SubtitleDelivery.Embedded,
                SubtitleDelivery.External,
                SubtitleDelivery.External,
                SubtitleDelivery.BurnIn,
            ),
            subtitles.map { it.delivery },
        )
        assertEquals(listOf(null, "$base/a.srt", "$base/b.vtt", null), subtitles.map { it.url })
    }

    @Test
    fun `an external subtitle without an address is dropped, a full address is kept`() {
        val subtitles = subtitlesOf(
            listOf(
                stream(1, delivery = SubtitleDeliveryMethod.EXTERNAL),
                stream(2, delivery = SubtitleDeliveryMethod.HLS),
                stream(3, delivery = SubtitleDeliveryMethod.EXTERNAL, url = "https://other/a.srt"),
                stream(4, delivery = SubtitleDeliveryMethod.ENCODE, url = "/burned"),
            ),
            base,
        )
        assertEquals(listOf(3, 4), subtitles.map { it.track.index })
        assertEquals(listOf("https://other/a.srt", "$base/burned"), subtitles.map { it.url })
    }

    @Test
    fun `the file is described with its video and the audio inside it`() {
        val file = sourceFile(
            source(
                listOf(
                    stream(0, MediaStreamType.VIDEO),
                    stream(1, MediaStreamType.AUDIO),
                    stream(2, MediaStreamType.AUDIO, external = true),
                    stream(3),
                ),
            ),
            PlaybackMethod.DirectPlay,
            null,
        )
        assertEquals("mkv", file.container)
        assertEquals(1_000L, file.sizeBytes)
        assertEquals(2_000, file.bitrate)
        assertEquals("codec0", file.video?.codec)
        assertEquals(listOf(1), file.audio.map { it.index })
        assertEquals(emptyList<String>(), file.transcodeReasons)
    }

    @Test
    fun `a file without streams has no video and no audio`() {
        val file = sourceFile(source(streams = null), PlaybackMethod.DirectPlay, null)
        assertNull(file.video)
        assertEquals(emptyList<SourceAudio>(), file.audio)
    }

    @Test
    fun `the stream container names HLS and is missing for direct play`() {
        val hls = source(transcodingContainer = "mp4", protocol = MediaStreamProtocol.HLS)
        assertEquals("HLS · MP4", sourceFile(hls, PlaybackMethod.Transcode, null).streamContainer)
        assertEquals("HLS · MP4", sourceFile(hls, PlaybackMethod.DirectStream, null).streamContainer)
        assertNull(sourceFile(hls, PlaybackMethod.DirectPlay, null).streamContainer)
        val http = source(transcodingContainer = "ts")
        assertEquals("TS", sourceFile(http, PlaybackMethod.Transcode, null).streamContainer)
        assertNull(sourceFile(source(), PlaybackMethod.Transcode, null).streamContainer)
    }

    @Test
    fun `the transcode reasons are split`() {
        val file = sourceFile(source(), PlaybackMethod.Transcode, "VideoCodecNotSupported,,AudioCodecNotSupported")
        assertEquals(listOf("VideoCodecNotSupported", "AudioCodecNotSupported"), file.transcodeReasons)
    }

    @Test
    fun `the picture height of a stream`() {
        val tier = StreamBudget.Resolution(height = 560, bitrate = 1, expected = 1, width = 1008)

        fun height(
            method: PlaybackMethod = PlaybackMethod.Transcode,
            copied: Boolean = false,
            ladderStart: StreamBudget.Resolution? = null,
            delivered: Int? = null,
            sourceHeight: Int? = 2160,
        ) = pictureHeight(method, copied, ladderStart, mapOf(tier to delivered), sourceHeight, displayHeight = 1080)

        // A copied picture keeps the source's height, whatever the method.
        assertEquals(2160, height(PlaybackMethod.DirectStream, copied = true))
        assertNull(height(copied = true, sourceHeight = null))
        // A ladder: what the server delivers, else what was asked for.
        assertEquals(540, height(ladderStart = tier, delivered = 540))
        assertEquals(560, height(ladderStart = tier))
        // A transcode: the source's height, capped to the display.
        assertEquals(1080, height())
        assertEquals(720, height(sourceHeight = 720))
        assertNull(height(sourceHeight = null))
        // The file as it is.
        assertNull(height(PlaybackMethod.DirectPlay))
        assertNull(height(PlaybackMethod.DirectStream))
    }

    @Test
    fun `the bitrate a stream asks of the link`() {
        fun bitrate(
            method: PlaybackMethod = PlaybackMethod.Transcode,
            copyDemand: Int? = null,
            ladder: Int? = null,
            sourceBitrate: Int? = 50,
            limit: Int? = 20,
        ) = streamBitrate(method, copyDemand, ladder, sourceBitrate, limit)

        assertEquals(30, bitrate(copyDemand = 30, ladder = 8))
        assertEquals(8, bitrate(ladder = 8))
        // Limited: the smaller of the file's bitrate and the limit.
        assertEquals(20, bitrate())
        assertEquals(10, bitrate(sourceBitrate = 10))
        assertEquals(20, bitrate(PlaybackMethod.DirectStream, sourceBitrate = null))
        // Direct play takes the file, whatever a limit says.
        assertEquals(50, bitrate(PlaybackMethod.DirectPlay))
        assertEquals(50, bitrate(limit = null))
        assertNull(bitrate(sourceBitrate = null, limit = null))
        assertNull(bitrate(PlaybackMethod.DirectPlay, sourceBitrate = null))
    }
}
