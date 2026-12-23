package io.github.glacier_jellyfin.androidtv.core.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SniffFailure

/** These extractors, each in a [SeekRetryExtractor]. */
@OptIn(UnstableApi::class)
internal fun ExtractorsFactory.withSeekRetryFix(): ExtractorsFactory {
    val inner = this
    return object : ExtractorsFactory by inner {
        override fun createExtractors(): Array<Extractor> = wrap(inner.createExtractors())

        override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
            wrap(inner.createExtractors(uri, responseHeaders))

        private fun wrap(extractors: Array<Extractor>): Array<Extractor> =
            extractors.map { SeekRetryExtractor(it) }.toTypedArray()
    }
}

/**
 * Keeps a load that failed to open from reading at the wrong place. After a failed open, Media3's
 * `ProgressiveMediaPeriod` takes the position of the previous load's input for the next try. A seek that met a network
 * drop then resets the parser and reads from the middle of an element, and playback ends with "Invalid integer size".
 *
 * The position a load is meant to start at is known here: a seek loads from the seek point of its time, and an extractor
 * that asks for another position names it. If the input is elsewhere, this asks for that position before [inner] reads a
 * byte. It can go once Media3 has the fix (the `inputInitialized` flag of `ProgressiveMediaPeriod` on its main branch).
 */
@OptIn(UnstableApi::class)
internal class SeekRetryExtractor(private val inner: Extractor) : Extractor by inner {
    private var seekMap: SeekMap? = null

    /** Where the next read has to be, or [C.INDEX_UNSET] if the input is where it should be. */
    private var target = C.INDEX_UNSET.toLong()

    override fun init(output: ExtractorOutput) {
        inner.init(
            object : ExtractorOutput by output {
                override fun seekMap(seekMap: SeekMap) {
                    this@SeekRetryExtractor.seekMap = seekMap
                    output.seekMap(seekMap)
                }
            },
        )
    }

    override fun seek(position: Long, timeUs: Long) {
        val map = seekMap?.takeIf { it.isSeekable }
        // Position and time 0 is also how Media3 starts a file over, from its header and not from its first seek point.
        val startsOver = position == 0L && timeUs == 0L
        val start = if (map == null || startsOver) position else map.getSeekPoints(timeUs).first.position
        target = if (start == position) C.INDEX_UNSET.toLong() else start
        inner.seek(start, timeUs)
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        if (target != C.INDEX_UNSET.toLong() && input.position != target) {
            seekPosition.position = target
            return Extractor.RESULT_SEEK
        }
        // Cleared before the read: after an error in the middle of it, Media3 rightly goes on where the input stopped.
        target = C.INDEX_UNSET.toLong()
        val result = inner.read(input, seekPosition)
        // If opening there fails, the position is lost the same way, and Media3 does not call seek again.
        if (result == Extractor.RESULT_SEEK) target = seekPosition.position
        return result
    }

    // Media3 and the app look behind wrappers with this.
    override fun getUnderlyingImplementation(): Extractor = inner.underlyingImplementation

    override fun getSniffFailureDetails(): List<SniffFailure> = inner.sniffFailureDetails
}
