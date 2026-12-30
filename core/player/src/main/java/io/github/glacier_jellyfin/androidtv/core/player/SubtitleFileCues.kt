package io.github.glacier_jellyfin.androidtv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Consumer
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.SubtitleParser
import java.util.concurrent.ConcurrentHashMap

/**
 * All cues of the side-loaded subtitle files of one player, for the [OffsetTextRenderer].
 *
 * The stream of such a file only delivers cues from the position playback started or jumped to, so a subtitle shown later
 * would be missing for as long as it is delayed. Media3 parses the whole file in one call of the parser factory it is
 * given, though. This one wraps that factory and keeps what passes through, under the track's [TrackControl.externalId].
 *
 * ASS/SSA is left alone (libass draws it), and so are tracks inside the video file: they are never there as a whole.
 */
@OptIn(UnstableApi::class)
internal class SubtitleFileCues(private val parsers: SubtitleParser.Factory) : SubtitleParser.Factory {

    /** Written by the loading threads, read while rendering. Each list is complete and never changed. */
    private val files = ConcurrentHashMap<String, List<CuesWithTiming>>()

    /** The cues of the file with [externalId] in the order of their start, null while it has not been parsed. */
    fun of(externalId: String): List<CuesWithTiming>? = files[externalId]

    override fun supportsFormat(format: Format): Boolean = parsers.supportsFormat(format)

    override fun getCueReplacementBehavior(format: Format): Int = parsers.getCueReplacementBehavior(format)

    override fun create(format: Format): SubtitleParser {
        val parser = parsers.create(format)
        val id = TrackControl.externalIdIn(format.id)
        return if (id == null || format.sampleMimeType == MimeTypes.TEXT_SSA) parser else Recording(id, parser)
    }

    private inner class Recording(private val id: String, private val parser: SubtitleParser) : SubtitleParser {

        override fun parse(
            data: ByteArray,
            offset: Int,
            length: Int,
            outputOptions: SubtitleParser.OutputOptions,
            output: Consumer<CuesWithTiming>,
        ) {
            val cues = ArrayList<CuesWithTiming>()
            parser.parse(data, offset, length, outputOptions) { cues.add(it) }
            // Before anything is passed on: the renderer may read the first sample right away and then expects the list.
            // A part of a file (cues before a start time left out) is not the list. Bitmaps are too big to keep.
            val whole = outputOptions.startTimeUs == C.TIME_UNSET || outputOptions.outputAllCues
            if (whole && cues.none { timed -> timed.cues.any { it.bitmap != null } }) {
                files[id] = cues.sortedBy { it.startTimeUs }
            }
            cues.forEach(output::accept)
        }

        override fun getCueReplacementBehavior(): Int = parser.cueReplacementBehavior

        override fun reset() = parser.reset()
    }
}
