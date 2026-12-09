package io.github.glacier_jellyfin.androidtv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.ParserException
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import io.github.glacier_jellyfin.androidtv.core.log.Log
import java.io.EOFException
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/**
 * The zlib content compression of Matroska tracks (ContentCompAlgo 0, as older mkvmerge versions wrote it for PGS and
 * VobSub subtitles). Media3 only knows header stripping and rejects the whole file for anything else, even when the
 * track is not played. The extractor reports what it reads of the track entries here; a zlib track whose samples Media3
 * passes on unchanged gets an [InflatingTrackOutput], any other zlib track is dropped and the rest of the file plays.
 */
@OptIn(UnstableApi::class)
internal class ZlibContent {

    private var zlib = false
    private val outputs = ArrayList<InflatingTrackOutput>()

    /** A track entry starts: nothing is known of its compression yet. */
    fun startTrack() {
        zlib = false
    }

    /**
     * A ContentCompression element starts. Without a ContentCompAlgo the spec says zlib, which Media3 would pass on
     * as it is.
     */
    fun startCompression() {
        zlib = true
    }

    /**
     * A ContentCompAlgo element with [value]. Returns whether Media3 has to see it: it does not take zlib (0) and
     * throws for it.
     */
    fun algorithm(value: Long): Boolean {
        zlib = value == ALGORITHM_ZLIB
        return !zlib
    }

    /** Whether the settings (the stripped bytes for header stripping, none for zlib) are to be skipped. */
    fun skipsSettings(): Boolean = zlib

    /** The encodings of a track end. Media3 cannot combine encryption with compression, and nor can this. */
    @Throws(ParserException::class)
    fun checkEncodings(hasEncryption: Boolean) {
        if (zlib && hasEncryption) {
            throw ParserException.createForMalformedContainer(
                "Combining encryption and compression is not supported",
                null,
            )
        }
    }

    /**
     * The track entry ends. Returns the codec id to hand on to Media3: [codecId], or one that Media3 does not expose
     * when the track is zlib compressed and its samples cannot be inflated on their way out.
     */
    fun codecFor(
        number: Int,
        codecId: String?,
        hasBlockAdditions: Boolean,
    ): String? {
        if (!zlib || codecId == null) return codecId
        if (!hasBlockAdditions && canInflate(codecId)) return codecId
        val why = if (hasBlockAdditions) "has block additions" else "is changed by Media3 on the way out"
        Log.i(TAG, "Dropped track $number ($codecId): zlib compressed and $why")
        return UNSUPPORTED_CODEC
    }

    /** Whether the track that just ended is zlib compressed, and its samples are to be inflated. */
    fun inflates(): Boolean = zlib

    /** The output for the zlib compressed track [number] that ended, in front of [output]. */
    fun wrap(
        output: TrackOutput,
        number: Int,
        codecId: String?,
    ): TrackOutput = InflatingTrackOutput(output, "track $number ($codecId)").also { outputs.add(it) }

    /** The extractor seeks: bytes of a block that was cut off must not end up in a later sample. */
    fun reset() {
        outputs.forEach { it.clear() }
    }

    companion object {
        private const val TAG = "ZlibContent"
        private const val ALGORITHM_ZLIB = 0L

        /** A codec id that Media3 does not know, so it does not expose the track. */
        private const val UNSUPPORTED_CODEC = "X_GLACIER/ZLIB_UNSUPPORTED"

        /**
         * The codecs whose samples Media3 writes to the output as they are in the file, without a prefix, a suffix,
         * a rewrite or a look at the bytes. Not among them: AVC and HEVC (NAL lengths become start codes), the text
         * codecs (a prefix and the end time), Vorbis (four bytes appended), TrueHD (rechunked), DTS (analysis of the
         * input), Opus (DiscardPadding as supplemental data) and VP9 (HDR10+ as supplemental data). A track with
         * block additions is not either, whatever its codec.
         */
        private val INFLATABLE = setOf(
            "S_HDMV/PGS",
            "S_VOBSUB",
            "S_DVBSUB",
            "A_AC3",
            "A_EAC3",
            "A_AAC",
            "A_FLAC",
            "A_ALAC",
            "A_MPEG/L2",
            "A_MPEG/L3",
            "A_PCM/INT/LIT",
            "A_PCM/INT/BIG",
            "A_PCM/FLOAT/IEEE",
            "A_DTS/EXPRESS",
            "A_DTS/LOSSLESS",
            "V_VP8",
            "V_MPEG2",
            "V_MPEG4/ISO/SP",
            "V_MPEG4/ISO/ASP",
            "V_MPEG4/ISO/AP",
            "V_AV1",
        )

        fun canInflate(codecId: String): Boolean = codecId in INFLATABLE
    }
}

/**
 * A track output that inflates the zlib compressed samples the extractor writes, and passes the plain ones on to
 * [output]. Media3 writes the bytes of all samples of a block, then commits each sample with the offset to the end of
 * what was written; so a sample is the [size] bytes that end [offset] bytes before the end of what is buffered here.
 * A sample that does not inflate is skipped, with one warning per track.
 */
@OptIn(UnstableApi::class)
internal class InflatingTrackOutput(private val output: TrackOutput, private val label: String) : TrackOutput {

    private var pending = ByteArray(INITIAL_SIZE)
    private var pendingSize = 0
    private var inflated = ByteArray(INITIAL_SIZE)
    private val discard = ByteArray(DISCARD_SIZE)
    private val inflater = Inflater()
    private var warned = false
    private val scratch = ParsableByteArray()

    /** Forgets the bytes written so far. */
    fun clear() {
        pendingSize = 0
    }

    override fun format(format: Format) = output.format(format)

    override fun sampleData(
        input: DataReader,
        length: Int,
        allowEndOfInput: Boolean,
    ): Int = sampleData(input, length, allowEndOfInput, TrackOutput.SAMPLE_DATA_PART_MAIN)

    override fun sampleData(
        input: DataReader,
        length: Int,
        allowEndOfInput: Boolean,
        sampleDataPart: Int,
    ): Int {
        // Encryption and supplemental parts do not occur for the codecs that are inflated; they are not part of the
        // compressed stream, so they are read and left out.
        val read = if (sampleDataPart != TrackOutput.SAMPLE_DATA_PART_MAIN) {
            input.read(discard, 0, minOf(length, discard.size))
        } else {
            ensureCapacity(length)
            input.read(pending, pendingSize, length)
        }
        if (read == C.RESULT_END_OF_INPUT) {
            if (allowEndOfInput) return read
            throw EOFException()
        }
        if (sampleDataPart == TrackOutput.SAMPLE_DATA_PART_MAIN) pendingSize += read
        return read
    }

    override fun sampleData(data: ParsableByteArray, length: Int) =
        sampleData(data, length, TrackOutput.SAMPLE_DATA_PART_MAIN)

    override fun sampleData(
        data: ParsableByteArray,
        length: Int,
        sampleDataPart: Int,
    ) {
        if (sampleDataPart != TrackOutput.SAMPLE_DATA_PART_MAIN) {
            data.skipBytes(length)
            return
        }
        ensureCapacity(length)
        data.readBytes(pending, pendingSize, length)
        pendingSize += length
    }

    override fun sampleMetadata(
        timeUs: Long,
        flags: Int,
        size: Int,
        offset: Int,
        cryptoData: TrackOutput.CryptoData?,
    ) {
        val start = pendingSize - offset - size
        if (size < 0 || offset < 0 || start < 0) {
            warn("A sample of $size bytes with offset $offset is not in the $pendingSize bytes written")
            pendingSize = 0
            return
        }
        val length = if (size == 0) 0 else inflate(start, size)
        if (length >= 0) {
            scratch.reset(inflated, length)
            output.sampleData(scratch, length)
            output.sampleMetadata(timeUs, flags, length, 0, cryptoData)
        }
        // What follows the sample belongs to the next ones of the block; what is before it is left over.
        System.arraycopy(pending, start + size, pending, 0, offset)
        pendingSize = offset
    }

    /** Inflates [size] bytes from [start] of the pending bytes into [inflated]. Returns the length, or -1. */
    private fun inflate(start: Int, size: Int): Int {
        inflater.reset()
        inflater.setInput(pending, start, size)
        var length = 0
        try {
            while (true) {
                if (length == inflated.size) {
                    if (length >= MAX_SIZE) return fail("The sample is larger than $MAX_SIZE bytes inflated")
                    inflated = inflated.copyOf(minOf(length * 2, MAX_SIZE))
                }
                val read = inflater.inflate(inflated, length, inflated.size - length)
                length += read
                if (inflater.finished()) return length
                if (read == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    return fail("The sample ends before its zlib stream does")
                }
            }
        } catch (e: DataFormatException) {
            return fail("The sample is not a zlib stream: ${e.message}")
        }
    }

    private fun fail(reason: String): Int {
        warn(reason)
        return -1
    }

    private fun warn(reason: String) {
        if (warned) return
        warned = true
        Log.w(TAG, "Skipping samples of $label that do not inflate (further ones are not logged): $reason")
    }

    private fun ensureCapacity(extra: Int) {
        if (pendingSize + extra > pending.size) pending = pending.copyOf(maxOf(pending.size * 2, pendingSize + extra))
    }

    private companion object {
        private const val TAG = "ZlibContent"
        private const val INITIAL_SIZE = 4096
        private const val DISCARD_SIZE = 256
        private const val MAX_SIZE = 64 * 1024 * 1024
    }
}
