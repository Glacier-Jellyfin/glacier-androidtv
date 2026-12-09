package io.github.glacier_jellyfin.androidtv.core.player

import androidx.media3.common.ParserException
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.test.utils.FakeExtractorInput
import androidx.media3.test.utils.FakeExtractorOutput
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.type.AssRenderType
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The fixtures in `src/test/resources/zlib` (README.md there): Media3 rejects them, [DolbyVisionMatroskaExtractor]
 * outputs the samples of the compressed track inflated.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZlibMatroskaTest {

    @Test
    fun `outputs the inflated samples of a zlib PGS track`() {
        assertInflated(
            "pgs-zlib.mkv",
            track = 3,
            frames = 4,
            sha256 = "e8f84e3f73ba3dbe8bb9c263e21b294b414ca6bdae8ac1458fe2b06d87901134",
        )
    }

    @Test
    fun `outputs the inflated samples of a zlib audio track`() {
        assertInflated(
            "audio-zlib.mkv",
            track = 2,
            frames = 63,
            sha256 = "c9fc31068eb0f1e99b4d6bcd2ed44ae79a0cb02b05096cd72a1db01da749b987",
        )
    }

    @Test
    fun `Media3 rejects the same files`() {
        for (name in listOf("pgs-zlib.mkv", "audio-zlib.mkv")) {
            val error = assertThrows(ParserException::class.java) {
                extract(name, MatroskaExtractor(SubtitleParser.Factory.UNSUPPORTED))
            }
            assertEquals(true, error.message.contains("ContentCompAlgo 0"))
        }
    }

    @Test
    fun `leaves the other tracks of the file as they are`() {
        val output = extract("pgs-zlib.mkv", extractor())
        assertEquals(3, output.numberOfTracks)
        assertEquals(24, output.trackOutputs.get(1).sampleCount)
        assertEquals(63, output.trackOutputs.get(2).sampleCount)
    }

    private fun assertInflated(
        name: String,
        track: Int,
        frames: Int,
        sha256: String,
    ) {
        val output = extract(name, extractor())
        val trackOutput = checkNotNull(output.trackOutputs.get(track)) { "Track $track is not exposed" }
        assertEquals(frames, trackOutput.sampleCount)
        val digest = MessageDigest.getInstance("SHA-256")
        for (i in 0 until trackOutput.sampleCount) digest.update(trackOutput.getSampleData(i))
        assertEquals(sha256, digest.digest().joinToString("") { "%02x".format(it) })
    }

    private fun extractor() =
        DolbyVisionMatroskaExtractor(SubtitleParser.Factory.UNSUPPORTED, AssHandler(AssRenderType.OVERLAY_OPEN_GL))

    private fun extract(name: String, extractor: Extractor): FakeExtractorOutput {
        val data = checkNotNull(javaClass.classLoader?.getResourceAsStream("zlib/$name")).use { it.readBytes() }
        val input = FakeExtractorInput.Builder().setData(data).build()
        val output = FakeExtractorOutput()
        extractor.init(output)
        val position = PositionHolder()
        while (true) {
            when (extractor.read(input, position)) {
                Extractor.RESULT_END_OF_INPUT -> return output
                Extractor.RESULT_SEEK -> input.setPosition(position.position.toInt())
            }
        }
    }
}
