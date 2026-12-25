package io.github.glacier_jellyfin.androidtv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BitstreamFailuresTest {

    private val failures = BitstreamFailures()
    private var now = 0L
    private var reopened = 0
    private var decoded = 0

    @Test
    fun `holds a failure for its format, packing and outputs only`() {
        failures.add(MimeTypes.AUDIO_DTS_HD, iec61937 = false, outputs = listOf(7, 2))
        assertTrue(failures.contains(MimeTypes.AUDIO_DTS_HD, false, listOf(2, 7)))
        assertFalse(failures.contains(MimeTypes.AUDIO_AC3, false, listOf(2, 7)))
        assertFalse(failures.contains(MimeTypes.AUDIO_DTS_HD, true, listOf(2, 7)))
        assertFalse(failures.contains(MimeTypes.AUDIO_DTS_HD, false, listOf(2, 9)))
    }

    /** A sink under the guard over a track that takes every format and never moves. */
    private fun sink(outputs: List<Int> = listOf(1), decoders: (String) -> Boolean = { true }): GuardedAudioSink {
        val inner = Proxy.newProxyInstance(
            AudioSink::class.java.classLoader,
            arrayOf(AudioSink::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "supportsFormat", "hasPendingData" -> true

                "getCurrentPositionUs" -> 1_000_000L

                "getFormatSupport" -> AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY

                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    Integer.TYPE -> 0
                    java.lang.Long.TYPE -> 0L
                    else -> null
                }
            }
        } as AudioSink
        return GuardedAudioSink(
            inner,
            onStall = { reopened++ },
            clock = { now },
            decoders = decoders,
            onDecode = { decoded++ },
            failures = failures,
            outputs = { outputs },
        )
    }

    private fun format(mime: String) = Format.Builder()
        .setSampleMimeType(mime)
        .setChannelCount(6)
        .setSampleRate(48_000)
        .build()

    /** Plays a DTS-HD bitstream for [ms], seeking as the player does when the sink asks for a new track. */
    private fun stall(sink: GuardedAudioSink, ms: Long = 30_000) {
        sink.configure(AudioSink.AudioSinkConfig.Builder(format(MimeTypes.AUDIO_DTS_HD)).build())
        sink.play()
        repeat((ms / 10).toInt()) {
            now += 10
            val before = reopened
            sink.getCurrentPositionUs(false)
            if (reopened != before) sink.flush()
        }
    }

    @Test
    fun `decodes only the format that failed, also in the next player`() {
        val sink = sink()
        stall(sink)
        assertEquals(2, reopened)
        assertEquals(1, decoded)
        for (next in listOf(sink, sink())) {
            assertFalse(next.supportsFormat(format(MimeTypes.AUDIO_DTS_HD)))
            assertEquals(
                AudioSink.SINK_FORMAT_UNSUPPORTED,
                next.getFormatSupport(format(MimeTypes.AUDIO_DTS_HD)),
            )
            assertTrue(next.supportsFormat(format(MimeTypes.AUDIO_AC3)))
            assertTrue(next.supportsFormat(format(MimeTypes.AUDIO_DTS)))
            // The DTS core of the failed format is not left to a platform decoder either.
            assertTrue(next.leftToFfmpeg(MimeTypes.AUDIO_DTS))
            assertFalse(next.leftToFfmpeg(MimeTypes.AUDIO_AC3))
        }
        // Another receiver gets its own try.
        assertTrue(sink(outputs = listOf(2)).supportsFormat(format(MimeTypes.AUDIO_DTS_HD)))
    }

    @Test
    fun `leaves a failed format as it is without a decoder`() {
        val sink = sink(decoders = { false })
        stall(sink)
        assertEquals(0, decoded)
        assertTrue(failures.isEmpty)
        assertTrue(sink.supportsFormat(format(MimeTypes.AUDIO_DTS_HD)))
    }
}
