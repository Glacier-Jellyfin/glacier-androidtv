package io.github.glacier_jellyfin.androidtv.player

import androidx.datastore.core.DataStore
import io.github.glacier_jellyfin.androidtv.core.data.media.Track
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackMethod
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSource
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSubtitle
import io.github.glacier_jellyfin.androidtv.core.data.playback.SubtitleDelivery
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleOffsetKey
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleOffsetState
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleOffsets
import io.github.glacier_jellyfin.androidtv.core.player.MAX_SUBTITLE_OFFSET_MS
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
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

    private class MemoryStore : DataStore<SubtitleOffsetState> {
        override val data = MutableStateFlow(SubtitleOffsetState())

        override suspend fun updateData(transform: suspend (t: SubtitleOffsetState) -> SubtitleOffsetState) =
            transform(data.value).also { data.value = it }
    }

    @Test
    fun `a remembered timing beyond the range is clamped when a stream opens and when the track changes`() =
        runBlocking {
            val offsets = SubtitleOffsets(MemoryStore())
            offsets.set(SubtitleOffsetKey("file", 2), MAX_SUBTITLE_OFFSET_MS + 100)
            offsets.set(SubtitleOffsetKey("file", 3), -MAX_SUBTITLE_OFFSET_MS - 100)
            var shown = 0L
            val timing = SubtitleTiming(offsets, CoroutineScope(Dispatchers.Unconfined), { shown }, { shown = it })

            assertEquals(MAX_SUBTITLE_OFFSET_MS, timing.offsetFor(source.copy(subtitleIndex = 2)))
            timing.switchTo(source, 3)
            assertEquals(-MAX_SUBTITLE_OFFSET_MS, shown)
        }
}
