package io.github.glacier_jellyfin.androidtv.core.player

import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.ParserException
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.extractor.TrackOutput
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric: ParsableByteArray reads Android's Build.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InflatingTrackOutputTest {

    private val fake = RecordingTrackOutput()
    private val output = InflatingTrackOutput(fake, "track 3 (S_HDMV/PGS)")

    @Test
    fun `inflates a single sample`() {
        val plain = bytes(1000)
        val compressed = deflate(plain)
        write(compressed)
        output.sampleMetadata(1000, C.BUFFER_FLAG_KEY_FRAME, compressed.size, 0, null)

        assertEquals(1, fake.samples.size)
        assertArrayEquals(plain, fake.data(0))
        assertEquals(1000, fake.time(0))
        assertEquals(C.BUFFER_FLAG_KEY_FRAME, fake.flag(0))
    }

    @Test
    fun `inflates the samples of a laced block`() {
        val plain = listOf(bytes(300, 1), bytes(5000, 2), bytes(10, 3))
        val compressed = plain.map { deflate(it) }
        compressed.forEach { write(it) }
        var offset = compressed.sumOf { it.size }
        compressed.forEachIndexed { index, sample ->
            offset -= sample.size
            output.sampleMetadata(index * 10L, 0, sample.size, offset, null)
        }

        assertEquals(3, fake.samples.size)
        plain.forEachIndexed { index, bytes ->
            assertArrayEquals(bytes, fake.data(index))
            assertEquals(index * 10L, fake.time(index))
        }
    }

    @Test
    fun `takes a sample written in several parts`() {
        val plain = bytes(3000)
        val compressed = deflate(plain)
        val half = compressed.size / 2
        write(compressed.copyOfRange(0, half))
        write(compressed.copyOfRange(half, compressed.size))
        output.sampleMetadata(0, 0, compressed.size, 0, null)

        assertArrayEquals(plain, fake.data(0))
    }

    @Test
    fun `reads from a data reader`() {
        val plain = bytes(200)
        val compressed = deflate(plain)
        val reader = DataReader { buffer, offset, length ->
            System.arraycopy(compressed, 0, buffer, offset, compressed.size)
            compressed.size.also { assertTrue(length >= it) }
        }
        assertEquals(compressed.size, output.sampleData(reader, compressed.size, false))
        output.sampleMetadata(0, 0, compressed.size, 0, null)

        assertArrayEquals(plain, fake.data(0))
    }

    @Test
    fun `skips a corrupt sample and still inflates the next one`() {
        val plain = bytes(500)
        val compressed = deflate(plain)
        val corrupt = byteArrayOf(0x12, 0x34, 0x56, 0x78, 0x9A.toByte(), 0xBC.toByte())
        val truncated = compressed.copyOfRange(0, compressed.size / 2)
        write(corrupt)
        output.sampleMetadata(0, 0, corrupt.size, 0, null)
        write(truncated)
        output.sampleMetadata(1, 0, truncated.size, 0, null)
        write(compressed)
        output.sampleMetadata(2, 0, compressed.size, 0, null)

        assertEquals(1, fake.samples.size)
        assertArrayEquals(plain, fake.data(0))
        assertEquals(2, fake.time(0))
    }

    @Test
    fun `skips only the corrupt sample of a laced block`() {
        val first = deflate(bytes(100, 1))
        val second = deflate(bytes(100, 2))
        val corrupt = byteArrayOf(1, 2, 3, 4)
        listOf(first, corrupt, second).forEach { write(it) }
        output.sampleMetadata(0, 0, first.size, corrupt.size + second.size, null)
        output.sampleMetadata(1, 0, corrupt.size, second.size, null)
        output.sampleMetadata(2, 0, second.size, 0, null)

        assertEquals(2, fake.samples.size)
        assertArrayEquals(bytes(100, 1), fake.data(0))
        assertArrayEquals(bytes(100, 2), fake.data(1))
    }

    @Test
    fun `does not carry bytes over a clear`() {
        val plain = bytes(100)
        val compressed = deflate(plain)
        write(compressed.copyOfRange(0, 5))
        output.clear()
        write(compressed)
        output.sampleMetadata(0, 0, compressed.size, 0, null)

        assertArrayEquals(plain, fake.data(0))
    }

    @Test
    fun `inflates a sample far larger than its input`() {
        val plain = ByteArray(1_000_000) { (it % 7).toByte() }
        val compressed = deflate(plain)
        write(compressed)
        output.sampleMetadata(0, 0, compressed.size, 0, null)

        assertArrayEquals(plain, fake.data(0))
    }

    @Test
    fun `passes an empty sample on`() {
        output.sampleMetadata(0, 0, 0, 0, null)

        assertEquals(1, fake.samples.size)
        assertEquals(0, fake.data(0).size)
    }

    @Test
    fun `skips a sample that is not in the written bytes`() {
        write(byteArrayOf(1, 2))
        output.sampleMetadata(0, 0, 10, 0, null)

        assertEquals(0, fake.samples.size)
    }

    @Test
    fun `only the zlib tracks that Media3 passes on are inflated`() {
        assertTrue(ZlibContent.canInflate("S_HDMV/PGS"))
        assertTrue(ZlibContent.canInflate("S_VOBSUB"))
        assertFalse(ZlibContent.canInflate("V_MPEG4/ISO/AVC"))
        assertFalse(ZlibContent.canInflate("S_TEXT/ASS"))
        assertFalse(ZlibContent.canInflate("A_TRUEHD"))
        assertFalse(ZlibContent.canInflate("A_DTS"))
    }

    @Test
    fun `follows the compression elements of a track entry`() {
        val zlib = ZlibContent()
        zlib.startTrack()
        assertEquals("V_MPEG4/ISO/AVC", zlib.codecFor(1, "V_MPEG4/ISO/AVC", false))
        assertFalse(zlib.inflates())

        zlib.startTrack()
        zlib.startCompression()
        assertFalse(zlib.algorithm(0))
        assertTrue(zlib.skipsSettings())
        assertEquals("S_HDMV/PGS", zlib.codecFor(2, "S_HDMV/PGS", false))
        assertTrue(zlib.inflates())
        assertTrue(ZlibContent.canInflate("S_HDMV/PGS"))
        assertFalse(zlib.codecFor(3, "V_MPEG4/ISO/AVC", false) == "V_MPEG4/ISO/AVC")
        assertFalse(zlib.codecFor(4, "V_AV1", true) == "V_AV1")

        zlib.startTrack()
        zlib.startCompression()
        assertTrue(zlib.algorithm(3))
        assertFalse(zlib.skipsSettings())
        assertNull(zlib.codecFor(5, null, false))
    }

    @Test(expected = ParserException::class)
    fun `fails for encryption combined with zlib`() {
        val zlib = ZlibContent()
        zlib.startTrack()
        zlib.startCompression()
        zlib.checkEncodings(true)
    }

    private class RecordingTrackOutput : TrackOutput {
        class Sample(
            val timeUs: Long,
            val flags: Int,
            val data: ByteArray,
        )

        val samples = ArrayList<Sample>()
        private var pending = ByteArray(0)

        fun data(index: Int) = samples[index].data
        fun time(index: Int) = samples[index].timeUs
        fun flag(index: Int) = samples[index].flags

        override fun format(format: Format) = Unit

        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int,
        ): Int {
            val buffer = ByteArray(length)
            val read = input.read(buffer, 0, length)
            if (read > 0) pending += buffer.copyOf(read)
            return read
        }

        override fun sampleData(
            data: ParsableByteArray,
            length: Int,
            sampleDataPart: Int,
        ) {
            pending += ByteArray(length).also { data.readBytes(it, 0, length) }
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) {
            assertEquals(0, offset)
            assertEquals(size, pending.size)
            samples += Sample(timeUs, flags, pending)
            pending = ByteArray(0)
        }
    }

    private fun write(data: ByteArray) = output.sampleData(ParsableByteArray(data), data.size)

    private fun bytes(size: Int, seed: Int = 0) = ByteArray(size) { ((it * 31 + seed * 7) xor (it shr 3)).toByte() }

    private fun deflate(data: ByteArray): ByteArray {
        val deflater = Deflater()
        deflater.setInput(data)
        deflater.finish()
        val result = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (!deflater.finished()) result.write(buffer, 0, deflater.deflate(buffer))
        deflater.end()
        return result.toByteArray()
    }
}
