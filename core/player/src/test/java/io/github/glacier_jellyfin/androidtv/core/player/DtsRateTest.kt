package io.github.glacier_jellyfin.androidtv.core.player

import android.content.Context
import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioOutput
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioOutputProvider.FormatConfig
import androidx.media3.exoplayer.audio.AudioOutputProvider.FormatSupport
import androidx.media3.exoplayer.audio.AudioOutputProvider.OutputConfig
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.test.core.app.ApplicationProvider
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DtsRateTest {

    @Test
    fun `counts a frame by the container's rate over the core's`() {
        assertEquals(1, factor(48_000, coreFrame(48_000)))
        assertEquals(2, factor(96_000, coreFrame(48_000)))
        assertEquals(4, factor(192_000, coreFrame(48_000)))
        assertEquals(2, factor(88_200, coreFrame(44_100)))
        assertEquals(2, factor(96_000, coreFrame(48_000), MimeTypes.AUDIO_DTS))
        // The sink's buffers are little-endian.
        assertEquals(2, factor(96_000, coreFrame(48_000).order(ByteOrder.LITTLE_ENDIAN)))
    }

    @Test
    fun `counts a frame once where the rates do not tell`() {
        // No core: an extension substream alone.
        val extension = ByteBuffer.wrap(byteArrayOf(0x64, 0x58, 0x20, 0x25, 0, 0, 0, 0, 0x34))
        assertEquals(1, factor(96_000, extension))
        // A cut header and an unused rate index.
        assertEquals(1, factor(96_000, ByteBuffer.wrap(dtsFrames()[0].copyOf(8))))
        assertEquals(1, factor(96_000, coreFrame(0)))
        assertEquals(1, factor(Format.NO_VALUE, coreFrame(48_000)))
        assertEquals(1, factor(0, coreFrame(48_000)))
        assertEquals(1, factor(44_100, coreFrame(48_000)))
        assertEquals(1, factor(24_000, coreFrame(48_000)))
        assertEquals(1, factor(96_000, coreFrame(48_000), MimeTypes.AUDIO_AC3))
        assertEquals(1, factor(96_000, coreFrame(48_000), MimeTypes.AUDIO_RAW))
    }

    @Test
    fun `plays DTS-HD at 96 kHz through Media3's sink without a discontinuity`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val inner = DefaultAudioSink.Builder(context).setAudioOutputProvider(FakeOutputProvider()).build()
        val sink = GuardedAudioSink(inner, onStall = {})
        val problems = mutableListOf<String>()
        sink.setListener(
            proxy<AudioSink.Listener> { name, args ->
                if (name == "onAudioSinkError" || name == "onPositionDiscontinuity") {
                    problems += "$name ${args?.firstOrNull() ?: ""}"
                }
                null
            },
        )
        sink.configure(AudioSink.AudioSinkConfig.Builder(format(MimeTypes.AUDIO_DTS_HD, 96_000)).build())
        sink.play()

        // 512 samples at 48 kHz per frame, 2 s in all.
        val frame = dtsFrames()[0]
        var timeUs = 0L
        repeat(188) {
            timeUs = it * 32_000L / 3
            val buffer = ByteBuffer.wrap(frame.copyOf()).order(ByteOrder.LITTLE_ENDIAN)
            assertTrue(sink.handleBuffer(buffer, timeUs, 1))
        }

        assertEquals(emptyList<String>(), problems)
        // The written duration caps the position, which is halved as well without the factor.
        assertTrue(sink.getCurrentPositionUs(false) > timeUs)
        sink.reset()
    }

    private fun factor(
        sampleRate: Int,
        frame: ByteBuffer,
        mime: String = MimeTypes.AUDIO_DTS_HD,
    ): Int {
        val position = frame.position()
        return dtsRateFactor(format(mime, sampleRate), frame).also { assertEquals(position, frame.position()) }
    }

    private fun format(mime: String, sampleRate: Int) = Format.Builder()
        .setSampleMimeType(mime)
        .setChannelCount(6)
        .setSampleRate(sampleRate)
        .build()

    /** A real core frame with its rate set to [rate]; 0 is one of the unused indices. */
    private fun coreFrame(rate: Int): ByteBuffer {
        val frame = dtsFrames()[0]
        val index = mapOf(0 to 0, 44_100 to 8, 48_000 to 13).getValue(rate)
        frame[8] = ((frame[8].toInt() and 0x3c.inv()) or (index shl 2)).toByte()
        return ByteBuffer.wrap(frame)
    }

    /** A bitstream output that takes everything and has always played further than what was written. */
    private class FakeOutputProvider : AudioOutputProvider {
        override fun getFormatSupport(formatConfig: FormatConfig): FormatSupport =
            FormatSupport.Builder().setFormatSupportLevel(AudioOutputProvider.FORMAT_SUPPORTED_DIRECTLY).build()

        override fun getOutputConfig(formatConfig: FormatConfig): OutputConfig = OutputConfig.Builder()
            .setEncoding(AudioFormat.ENCODING_DTS_HD)
            .setSampleRate(formatConfig.format.sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_5POINT1)
            .setBufferSize(BUFFER_SIZE)
            .build()

        override fun getAudioOutput(config: OutputConfig): AudioOutput = proxy<AudioOutput> { name, args ->
            when (name) {
                "write" -> {
                    val buffer = args?.first() as ByteBuffer
                    buffer.position(buffer.limit())
                    true
                }

                "getSampleRate" -> config.sampleRate

                "getPositionUs" -> 60_000_000L

                "getBufferSizeInFrames" -> BUFFER_SIZE.toLong()

                "getPlaybackParameters" -> PlaybackParameters.DEFAULT

                else -> null
            }
        }

        override fun addListener(listener: AudioOutputProvider.Listener) = Unit

        override fun removeListener(listener: AudioOutputProvider.Listener) = Unit

        override fun release() = Unit
    }

    private companion object {
        const val BUFFER_SIZE = 1 shl 18

        /** A [T] answering by method name; null stands for the return type's zero. */
        inline fun <reified T> proxy(crossinline answer: (String, Array<Any?>?) -> Any?): T = Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java),
        ) { _, method, args ->
            answer(method.name, args) ?: when (method.returnType) {
                java.lang.Boolean.TYPE -> false
                Integer.TYPE -> 0
                java.lang.Long.TYPE -> 0L
                else -> null
            }
        } as T
    }
}
