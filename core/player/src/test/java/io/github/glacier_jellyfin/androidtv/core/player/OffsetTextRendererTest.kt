package io.github.glacier_jellyfin.androidtv.core.player

import android.graphics.Bitmap
import android.graphics.Color
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.Clock
import androidx.media3.exoplayer.RendererConfiguration
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.drm.DrmSessionEventListener
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.extractor.text.CueEncoder
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.test.utils.FakeSampleStream
import androidx.media3.test.utils.FakeSampleStream.FakeSampleStreamItem
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** [OffsetTextRenderer] on a stream that has all its samples, with offsets as far as [MAX_SUBTITLE_OFFSET_MS]. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class OffsetTextRendererTest {

    private companion object {
        /** A side-loaded track's id as the renderer gets it, with the prefix of the merged sources. */
        const val FILE_ID = "1:jellyfin-subtitle:2"
    }

    private var shown: List<Cue> = emptyList()

    private val fileCues = SubtitleFileCues(DefaultSubtitleParserFactory())

    private lateinit var stream: FakeSampleStream

    private val renderer = OffsetTextRenderer(
        object : TextOutput {
            override fun onCues(cueGroup: CueGroup) {
                shown = cueGroup.cues
            }
        },
        outputLooper = null,
        fileCues = fileCues,
    )

    private var positionMs = 0L

    private val period = MediaSource.MediaPeriodId(Any())

    @Test
    fun `a large offset either way shows the cue of the shifted time`() {
        enable(text(10, "early"), text(200, "late"))

        setOffset(90_000)
        playTo(99_000)
        assertEquals(emptyList<String>(), texts())
        playTo(101_000)
        assertEquals(listOf("early"), texts())

        // Back at the start, 120 s earlier.
        renderer.resetPosition(0, false)
        positionMs = 0
        setOffset(-120_000)
        playTo(79_000)
        assertEquals(emptyList<String>(), texts())
        playTo(81_000)
        assertEquals(listOf("late"), texts())
    }

    @Test
    fun `an offset changed after ten minutes finds the old cues`() {
        enable(text(10, "early"), text(200, "late"))
        playTo(MAX_SUBTITLE_OFFSET_MS)
        assertEquals(emptyList<String>(), texts())

        setOffset(MAX_SUBTITLE_OFFSET_MS - 10_000)
        assertEquals(listOf("early"), texts())
        setOffset(399_000)
        assertEquals(listOf("late"), texts())
    }

    @Test
    fun `history is kept for the largest offset and a second and then dropped`() {
        enable(text(10, "early"))
        // The cue ends at 12 s, so it stays while the position is at most the largest offset and a second further. The
        // renderer itself does not clamp, so the offsets here may go a little beyond that offset.
        playTo(MAX_SUBTITLE_OFFSET_MS + 12_000)
        setOffset(MAX_SUBTITLE_OFFSET_MS + 1_000)
        assertEquals(listOf("early"), texts())

        setOffset(0)
        playTo(MAX_SUBTITLE_OFFSET_MS + 14_000)
        setOffset(MAX_SUBTITLE_OFFSET_MS + 3_000)
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun `a bitmap cue is decoded again each time it is put on screen`() {
        val bitmap = Bitmap.createBitmap(4, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        enable(sample(10, Cue.Builder().setBitmap(bitmap).build()))

        playTo(11_000)
        val first = shown.single().bitmap!!
        playTo(20_000)
        assertTrue(shown.isEmpty())
        setOffset(9_000)
        val again = shown.single().bitmap!!

        assertNotSame(first, again)
        assertTrue(bitmap.sameAs(first))
        assertTrue(bitmap.sameAs(again))
    }

    @Test
    fun `a side-loaded file shows its cues from before the position jumped to`() {
        fileCues.parseSrt(FILE_ID, 110 to "before", 210 to "after")
        enable(text(210, "after"), format = format(FILE_ID))

        setOffset(90_000)
        jumpTo(200_000)
        playTo(201_000)

        assertEquals(listOf("before"), texts())
    }

    @Test
    fun `a list that is there later than the stream takes the place of what the stream delivered`() {
        enable(text(10, "stream"), format = format(FILE_ID))
        playTo(11_000)
        assertEquals(listOf("stream"), texts())

        fileCues.parseSrt(FILE_ID, 10 to "file")
        playTo(11_500)
        assertEquals(listOf("file"), texts())
        jumpTo(5_000)
        playTo(11_000)
        assertEquals(listOf("file"), texts())
    }

    @Test
    fun `the times of a file count from where the stream starts`() {
        fileCues.parseSrt(FILE_ID, 10 to "file")
        positionMs = 1_000_000
        enable(format = format(FILE_ID), streamOffsetUs = 1_000 * C.MICROS_PER_SECOND)

        playTo(1_009_000)
        assertEquals(emptyList<String>(), texts())
        playTo(1_011_000)
        assertEquals(listOf("file"), texts())
    }

    @Test
    fun `jumps keep what was read of a track in the video file, without doubling it`() {
        val merge = format("3").buildUpon().setCueReplacementBehavior(Format.CUE_REPLACEMENT_BEHAVIOR_MERGE).build()
        enable(text(10, "a"), text(20, "b"), text(300, "c"), format = merge)
        playTo(30_000)

        // Back to between the two: the stream delivers "a" again.
        jumpTo(15_000)
        playTo(21_000)
        setOffset(10_000)
        assertEquals(listOf("a"), texts())

        // Far ahead: what was read stays for a delayed subtitle.
        setOffset(0)
        jumpTo(200_000)
        setOffset(189_000)
        assertEquals(listOf("a"), texts())
    }

    @Test
    fun `another track starts empty`() {
        enable(text(10, "a"), format = format("3"))
        playTo(11_000)

        val other = format("4")
        renderer.replaceStream(arrayOf(other), stream(other), 100 * C.MICROS_PER_SECOND, 0, period)
        setOffset(1)

        assertEquals(emptyList<String>(), texts())
    }

    private fun format(id: String) = Format.Builder()
        .setId(id)
        .setSampleMimeType(MimeTypes.APPLICATION_MEDIA3_CUES)
        .build()

    /** As the player jumps: the stream is moved, then the renderer is told. */
    private fun jumpTo(targetMs: Long) {
        stream.seekToUs(targetMs * 1_000, true)
        renderer.resetPosition(targetMs * 1_000, false)
        positionMs = targetMs
        renderer.render(targetMs * 1_000, 0)
    }

    private fun texts() = shown.map { it.text.toString() }

    private fun text(atSeconds: Long, text: String) = sample(atSeconds, Cue.Builder().setText(text).build())

    /** A cue that is on screen for two seconds. */
    private fun sample(atSeconds: Long, cue: Cue) = FakeSampleStreamItem.sample(
        atSeconds * C.MICROS_PER_SECOND,
        C.BUFFER_FLAG_KEY_FRAME,
        CueEncoder().encode(listOf(cue), 2 * C.MICROS_PER_SECOND),
    )

    private fun stream(format: Format, vararg samples: FakeSampleStreamItem) = FakeSampleStream(
        DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
        null,
        DrmSessionManager.DRM_UNSUPPORTED,
        DrmSessionEventListener.EventDispatcher(),
        format,
        samples.toList(),
    ).apply { writeData(0) }

    private fun enable(
        vararg samples: FakeSampleStreamItem,
        format: Format = Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_MEDIA3_CUES).build(),
        streamOffsetUs: Long = 0,
    ) {
        stream = stream(format, *samples)
        renderer.init(0, PlayerId.UNSET, Clock.DEFAULT)
        renderer.enable(
            RendererConfiguration.DEFAULT,
            arrayOf(format),
            stream,
            positionMs * 1_000,
            false,
            true,
            positionMs * 1_000,
            streamOffsetUs,
            period,
        )
    }

    /** Renders every second up to [targetMs], as the player does while it plays. */
    private fun playTo(targetMs: Long) {
        while (positionMs < targetMs) {
            positionMs = minOf(positionMs + 1_000, targetMs)
            renderer.render(positionMs * 1_000, 0)
        }
    }

    private fun setOffset(offsetMs: Long) {
        renderer.handleMessage(OffsetTextRenderer.MSG_SET_OFFSET, offsetMs * 1_000)
    }
}
