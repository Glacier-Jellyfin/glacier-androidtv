package io.github.glacier_jellyfin.androidtv.core.player

import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.test.utils.FakeExtractorInput
import androidx.media3.test.utils.FakeExtractorOutput
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SeekRetryExtractorTest {

    private val inner = RecordingExtractor()
    private val extractor = SeekRetryExtractor(inner)

    @Test
    fun `a stale position is left before anything is read`() {
        know(Points())

        extractor.seek(100, 30_000_000)

        assertEquals(listOf(3_000L to 30_000_000L), inner.seeks)
        assertEquals(3_000L, readAt(100))
        assertEquals(0, inner.reads)
        assertEquals(null, readAt(3_000))
        assertEquals(1, inner.reads)
    }

    @Test
    fun `the right position passes`() {
        know(Points())

        extractor.seek(3_000, 30_000_000)

        assertEquals(listOf(3_000L to 30_000_000L), inner.seeks)
        assertEquals(null, readAt(3_000))
    }

    @Test
    fun `without a seek map every position passes`() {
        extractor.init(FakeExtractorOutput())

        extractor.seek(100, 30_000_000)

        assertEquals(listOf(100L to 30_000_000L), inner.seeks)
        assertEquals(null, readAt(100))
    }

    @Test
    fun `an unseekable map lets every position pass`() {
        know(SeekMap.Unseekable(60_000_000))

        extractor.seek(100, 30_000_000)

        assertEquals(listOf(100L to 30_000_000L), inner.seeks)
        assertEquals(null, readAt(100))
    }

    @Test
    fun `starting the file over passes although its first seek point lies later`() {
        know(Points())

        extractor.seek(0, 0)

        assertEquals(listOf(0L to 0L), inner.seeks)
        assertEquals(null, readAt(0))
    }

    @Test
    fun `a position the extractor asked for is kept when opening there fails`() {
        know(Points())
        inner.seekTo = 9_000L

        assertEquals(9_000L, readAt(500))
        inner.seekTo = null

        // Media3 is back where the input stood before, and does not call seek.
        assertEquals(9_000L, readAt(500))
        assertEquals(1, inner.reads)
        assertEquals(null, readAt(9_000))
        assertEquals(2, inner.reads)
    }

    @Test
    fun `after an error while reading, reading goes on where the input stopped`() {
        know(Points())
        extractor.seek(100, 30_000_000)
        inner.error = IOException("The network is gone")
        assertThrows(IOException::class.java) { readAt(3_000) }
        inner.error = null

        assertEquals(null, readAt(3_500))
    }

    @Test
    fun `the extractor behind it stays visible`() {
        assertSame(inner, extractor.underlyingImplementation)
    }

    private fun know(seekMap: SeekMap) {
        val output = FakeExtractorOutput()
        extractor.init(output)
        inner.output.seekMap(seekMap)
        assertSame(seekMap, output.seekMap)
    }

    /** Reads with an input at [position]; returns the position asked for, or null if the read went on. */
    private fun readAt(position: Int): Long? {
        val input = FakeExtractorInput.Builder().setData(ByteArray(10_000)).build()
        input.setPosition(position)
        val holder = PositionHolder()
        return if (extractor.read(input, holder) == Extractor.RESULT_SEEK) holder.position else null
    }

    /** A seek point every 10 s at 1000 bytes each, the first one behind the start of the file. */
    private class Points : SeekMap {
        override fun isSeekable() = true
        override fun getDurationUs() = 60_000_000L
        override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
            val index = timeUs / 10_000_000
            return SeekMap.SeekPoints(SeekPoint(index * 10_000_000, maxOf(index * 1_000, 50)))
        }
    }

    private class RecordingExtractor : Extractor {
        lateinit var output: ExtractorOutput
        val seeks = mutableListOf<Pair<Long, Long>>()
        var reads = 0
        var seekTo: Long? = null
        var error: IOException? = null

        override fun sniff(input: ExtractorInput) = true

        override fun init(output: ExtractorOutput) {
            this.output = output
        }

        override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
            reads++
            error?.let { throw it }
            seekTo?.let {
                seekPosition.position = it
                return Extractor.RESULT_SEEK
            }
            return Extractor.RESULT_CONTINUE
        }

        override fun seek(position: Long, timeUs: Long) {
            seeks += position to timeUs
        }

        override fun release() = Unit
    }
}
