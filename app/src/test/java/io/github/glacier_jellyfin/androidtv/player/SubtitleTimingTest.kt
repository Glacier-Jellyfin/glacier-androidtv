package io.github.glacier_jellyfin.androidtv.player

import io.github.glacier_jellyfin.androidtv.core.data.media.Track
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackMethod
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSource
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSubtitle
import io.github.glacier_jellyfin.androidtv.core.data.playback.SubtitleDelivery
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleOffsetKey
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubtitleTimingTest {

    private fun subtitle(index: Int, delivery: SubtitleDelivery) =
        PlaybackSubtitle(Track(index, language = "eng", codec = "srt", channels = null), delivery, url = null)

    private val source = PlaybackSource(
        itemId = UUID(0, 1),
        mediaSourceId = "file",
        playSessionId = null,
        url = "",
        isHls = false,
        method = PlaybackMethod.DirectPlay,
        headers = emptyMap(),
        audioIndex = null,
        subtitleIndex = null,
        audioTracks = emptyList(),
        subtitles = listOf(
            subtitle(2, SubtitleDelivery.Embedded),
            subtitle(3, SubtitleDelivery.External),
            subtitle(4, SubtitleDelivery.BurnIn),
        ),
    )

    @Test
    fun `embedded and external subtitles are timed per file and track`() {
        assertEquals(SubtitleOffsetKey("file", 2), offsetKeyOf(source, 2))
        assertEquals(SubtitleOffsetKey("file", 3), offsetKeyOf(source, 3))
    }

    @Test
    fun `there is nothing to move when subtitles are off`() {
        assertNull(offsetKeyOf(source, null))
    }

    @Test
    fun `a burned in subtitle cannot be moved`() {
        assertNull(offsetKeyOf(source, 4))
    }

    @Test
    fun `a track the stream does not have has no timing`() {
        assertNull(offsetKeyOf(source, 9))
    }

    @Test
    fun `a file without a source id has no timing`() {
        assertNull(offsetKeyOf(source.copy(mediaSourceId = null), 2))
    }
}
