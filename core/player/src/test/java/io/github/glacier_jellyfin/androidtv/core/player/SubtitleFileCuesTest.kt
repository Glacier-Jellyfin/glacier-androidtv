package io.github.glacier_jellyfin.androidtv.core.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.CueGroup
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.test.utils.FakeRenderer
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** An SRT file with a cue of two seconds at each of the given seconds. */
private fun srt(vararg cues: Pair<Int, String>): String {
    fun time(seconds: Int) = "00:%02d:%02d,000".format(seconds / 60, seconds % 60)
    return cues.mapIndexed { i, (at, text) -> listOf("${i + 1}", "${time(at)} --> ${time(at + 2)}", text, "") }
        .flatten()
        .joinToString(separator = System.lineSeparator())
}

private fun subripFormat(id: String) =
    Format.Builder().setId(id).setSampleMimeType(MimeTypes.APPLICATION_SUBRIP).build()

/** Parses an SRT file as the track with [id], which records it. */
internal fun SubtitleFileCues.parseSrt(id: String, vararg cues: Pair<Int, String>) {
    val data = srt(*cues).toByteArray()
    create(subripFormat(id)).parse(data, 0, data.size, SubtitleParser.OutputOptions.allCues()) {}
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SubtitleFileCuesTest {

    private val fileCues = SubtitleFileCues(DefaultSubtitleParserFactory())
    private val id = TrackControl.externalId(2)

    @Test
    fun `the whole list is there before the first cue is passed on, also with a seek time`() {
        val data = srt(10 to "a", 60 to "b", 110 to "c").toByteArray()
        val options = SubtitleParser.OutputOptions.cuesAfterThenRemainingCuesBefore(50 * C.MICROS_PER_SECOND)
        val forwarded = mutableListOf<CuesWithTiming>()
        val listed = mutableListOf<List<String>?>()

        fileCues.create(subripFormat("1:$id")).parse(data, 0, data.size, options) {
            forwarded += it
            listed += fileCues.of(id)?.map { cue -> cue.cues.single().text.toString() }
        }

        assertEquals(listOf(60L, 110L, 10L), forwarded.map { it.startTimeUs / C.MICROS_PER_SECOND })
        assertEquals(List(3) { listOf("a", "b", "c") }, listed)
    }

    @Test
    fun `tracks in the video file and SSA get the parser as it is`() {
        val plain = DefaultSubtitleParserFactory()
        val embedded = subripFormat("3")
        val ssa = Format.Builder().setId(id).setSampleMimeType(MimeTypes.TEXT_SSA).build()

        assertEquals(plain.create(embedded).javaClass, fileCues.create(embedded).javaClass)
        assertEquals(plain.create(ssa).javaClass, fileCues.create(ssa).javaClass)
        assertNull(fileCues.of(id))
    }

    /** The whole way: Media3 loads the side-loaded file for a playback that starts far behind the cue to be shown. */
    @Test
    fun `a playback that starts late shows a delayed cue of a side-loaded file`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val video = File.createTempFile("file-cues", ".mkv").apply { deleteOnExit() }
        video.writeBytes(javaClass.classLoader!!.getResourceAsStream("handover-sample.mkv")!!.use { it.readBytes() })
        val subtitle = File.createTempFile("file-cues", ".srt").apply { deleteOnExit() }
        subtitle.writeText(srt(10 to "early", 80 to "late"))

        val shown = AtomicReference(emptyList<String>())
        val renderer = OffsetTextRenderer(
            object : TextOutput {
                override fun onCues(cueGroup: CueGroup) {
                    shown.set(cueGroup.cues.map { it.text.toString() })
                }
            },
            outputLooper = null,
            fileCues = fileCues,
        )
        val player = TestExoPlayerBuilder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context).setSubtitleParserFactory(fileCues))
            .setRenderers(FakeRenderer(C.TRACK_TYPE_VIDEO), FakeRenderer(C.TRACK_TYPE_AUDIO), renderer)
            .build()
        try {
            val configuration = MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(subtitle))
                .setId(id)
                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val item = MediaItem.Builder()
                .setUri(Uri.fromFile(video))
                .setSubtitleConfigurations(listOf(configuration))
                .build()
            player.createMessage(renderer)
                .setType(OffsetTextRenderer.MSG_SET_OFFSET)
                .setPayload(60 * C.MICROS_PER_SECOND)
                .send()
            player.setMediaItem(item, 71_000)
            player.prepare()

            TestPlayerRunHelper.advance(player)
                .withTimeoutMs(120_000)
                .untilBackgroundThreadCondition { shown.get().isNotEmpty() }

            assertEquals(listOf("early"), shown.get())
        } finally {
            player.release()
        }
    }
}
