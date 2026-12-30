package io.github.glacier_jellyfin.androidtv.core.player

import android.os.Handler
import android.os.Looper
import android.os.Message
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.BaseRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.extractor.text.CueDecoder
import androidx.media3.extractor.text.CuesWithTiming
import com.google.common.collect.ImmutableList
import java.io.IOException

/**
 * How far subtitles can be moved in time, either way. This is the only place to change: the app's stepper and remembered
 * values, the player's clamp and the history [OffsetTextRenderer] keeps all follow it.
 *
 * Side-loaded subtitle files are known as a whole and follow any offset ([SubtitleFileCues]). Subtitles inside the video
 * file can only be shown earlier as far as the player has loaded ahead (up to 2 minutes, less at high bitrates), and later
 * after a jump only from cues already read.
 */
const val MAX_SUBTITLE_OFFSET_MS = 600_000L

/**
 * Draws the subtitles that were parsed during extraction (samples of [MimeTypes.APPLICATION_MEDIA3_CUES]) and can move
 * them in time. Media3's own text renderer shows a cue as soon as the playback position reaches it, which leaves no room
 * for a delay. This one keeps the cues it has read ([CueTimeline]) and shows what is active at `position - offset`.
 *
 * A positive offset shows subtitles later, a negative one earlier. It reads ahead as far as the shifted time asks, so
 * a negative offset reads further ahead than Media3's one second. Closed captions (CEA-608/708) are not handled here,
 * they stay with Media3's text renderer, see [GlacierPlayer].
 *
 * For a side-loaded file whose cues are all known ([SubtitleFileCues]) the timeline holds the whole file, and the samples
 * of the stream only tell where it ends. Otherwise it holds what the stream has delivered, which a jump keeps up to the
 * new position.
 */
@OptIn(UnstableApi::class)
class OffsetTextRenderer internal constructor(
    private val output: TextOutput,
    outputLooper: Looper?,
    private val fileCues: SubtitleFileCues?,
) : BaseRenderer(C.TRACK_TYPE_TEXT),
    Handler.Callback {

    private val outputHandler: Handler? = outputLooper?.let { Handler(it, this) }
    private val cueDecoder = CueDecoder()
    private val inputBuffer = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_NORMAL)
    private val timeline = CueTimeline<Payload>(replace = true)

    /** How much later the subtitles are shown, in microseconds. Written by a player message, read while rendering. */
    @Volatile
    private var offsetUs = 0L

    private var streamFormat: Format? = null

    /** The track of the stream: its external id when side-loaded, else its format id. */
    private var streamTrack: String? = null

    /** The list the timeline was filled from, null while it holds what the stream delivered. */
    private var filledFrom: List<CuesWithTiming>? = null

    /** No sample has been added since the last jump or stream change. */
    private var awaitingFirstSample = true
    private var lastPositionUs = C.TIME_UNSET
    private var inputStreamEnded = false
    private var outputStreamEnded = false

    /** The ids of the entries last sent to the output, null when the output is not known to match. */
    private var shownIds: List<Long>? = null

    override fun getName(): String = NAME

    override fun supportsFormat(format: Format): Int = when {
        format.sampleMimeType != MimeTypes.APPLICATION_MEDIA3_CUES -> RendererCapabilities.create(
            C.FORMAT_UNSUPPORTED_TYPE,
        )

        format.cryptoType != C.CRYPTO_TYPE_NONE -> RendererCapabilities.create(C.FORMAT_UNSUPPORTED_DRM)

        else -> RendererCapabilities.create(C.FORMAT_HANDLED)
    }

    override fun onStreamChanged(
        formats: Array<Format>,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId,
    ) {
        val format = formats[0]
        streamFormat = format
        timeline.replace = format.cueReplacementBehavior != Format.CUE_REPLACEMENT_BEHAVIOR_MERGE
        // Another track has nothing in common with what is there.
        val track = TrackControl.externalIdIn(format.id) ?: format.id
        if (track != streamTrack) timeline.clear()
        streamTrack = track
        // A file's list is put in again: the new stream may count its times from elsewhere.
        filledFrom = null
        awaitingFirstSample = true
        // A hand over to the next stream of a title happens while playing, with its cues on screen. What the new stream
        // covers is delivered again from its start, what is before it stays. startPositionUs is renderer time, the time
        // of the samples, which is what the timeline holds.
        timeline.dropFrom(startPositionUs)
        inputStreamEnded = false
        outputStreamEnded = false
        shownIds = null
    }

    override fun onPositionReset(
        positionUs: Long,
        joining: Boolean,
        sampleStreamIsResetToKeyFrame: Boolean,
    ) {
        lastPositionUs = positionUs
        // What was read before the new position stays for a delayed subtitle, the rest is delivered again.
        if (filledFrom == null) timeline.dropFrom(positionUs)
        awaitingFirstSample = true
        clearOutput()
        inputStreamEnded = false
        outputStreamEnded = false
    }

    override fun onDisabled() {
        streamFormat = null
        streamTrack = null
        filledFrom = null
        timeline.clear()
        clearOutput()
        lastPositionUs = C.TIME_UNSET
        inputStreamEnded = false
        outputStreamEnded = false
    }

    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        lastPositionUs = positionUs
        if (outputStreamEnded || streamFormat == null) return
        update(positionUs)
    }

    /**
     * Reads what the shifted time asks for, brings the output up to date and decides whether this is the end. Shared by
     * [render] and an offset change, which has to take effect while the player is paused and renders hardly at all.
     */
    private fun update(positionUs: Long) {
        val renderTimeUs = positionUs - offsetUs
        fillFromFile()
        readAhead(positionUs, renderTimeUs)
        // A file's list stays whole. Of a stream, the history is counted from the playback position, not from the shifted time:
        // an offset change of up to [MAX_SUBTITLE_OFFSET_MS] must still find the cues it moves back into view. It also
        // bounds the memory: nothing that ended longer ago than that and a second stays, whatever the offset is. Ahead of
        // the position there is at most what a negative offset made the renderer read.
        if (filledFrom == null) timeline.discardBefore(positionUs - HISTORY_US)
        val ids = timeline.activeIdsAt(renderTimeUs)
        if (ids != shownIds) {
            shownIds = ids
            val cues = timeline.cuesAt(renderTimeUs).flatMap { it.cues(cueDecoder) }
            updateOutput(CueGroup(cues, positionUs - streamOffsetUs))
        }
        outputStreamEnded = inputStreamEnded &&
            (timeline.nextChangeUs(renderTimeUs) == C.TIME_END_OF_SOURCE || pastStreamEnd(positionUs))
    }

    /**
     * Puts the whole file into the timeline once its list is there, which may be after the stream was enabled, in place of
     * what the stream has delivered so far.
     */
    private fun fillFromFile() {
        val cues = streamTrack?.let { fileCues?.of(it) } ?: return
        if (cues === filledFrom) return
        filledFrom = cues
        timeline.clear()
        for (cue in cues) timeline.add(cue.startTimeUs + streamOffsetUs, cue.durationUs, Decoded(cue.cues))
        shownIds = null
    }

    /**
     * A cue that a positive offset moves behind the end of the media would never become due, since the position stops at
     * the end. Without this the player would wait for it for good.
     */
    private fun pastStreamEnd(positionUs: Long): Boolean {
        val endUs = streamEndPositionUs
        return isCurrentStreamFinal && endUs != C.TIME_UNSET && positionUs - streamOffsetUs >= endUs
    }

    /** Takes samples while they are due, see the read ahead of Media3's text renderer. */
    private fun readAhead(positionUs: Long, renderTimeUs: Long) {
        while (!inputStreamEnded && consumeNext(positionUs, renderTimeUs)) {
            // Samples come in the order of their start, so one after the other until one is not due yet.
        }
    }

    /** Reads one sample if it is due and adds it. False when there is nothing to read now. */
    private fun consumeNext(positionUs: Long, renderTimeUs: Long): Boolean {
        val peek = readSource(
            getFormatHolder(),
            inputBuffer,
            SampleStream.FLAG_PEEK or SampleStream.FLAG_OMIT_SAMPLE_DATA,
        )
        if (!isDue(peek, positionUs, renderTimeUs)) return false
        val result = readSource(getFormatHolder(), inputBuffer, 0)
        if (result != C.RESULT_BUFFER_READ) return result == C.RESULT_FORMAT_READ
        if (inputBuffer.isEndOfStream) {
            inputStreamEnded = true
            return false
        }
        // The file's list has it already.
        if (filledFrom != null) {
            inputBuffer.clear()
            return true
        }
        return addSample()
    }

    /** Adds the cues of the sample just read to the timeline. */
    private fun addSample(): Boolean {
        inputBuffer.flip()
        val data = inputBuffer.data ?: return false
        val cues = cueDecoder.decode(inputBuffer.timeUs, data.array(), data.arrayOffset(), data.limit())
        val payload = if (cues.cues.any { it.bitmap != null }) {
            val sample = data.array().copyOfRange(data.arrayOffset(), data.arrayOffset() + data.limit())
            Encoded(cues.startTimeUs, sample)
        } else {
            Decoded(cues.cues)
        }
        inputBuffer.clear()
        // A stream may start before the position it was reset to and bring cues again that are still there.
        if (awaitingFirstSample) timeline.dropStartingFrom(cues.startTimeUs)
        awaitingFirstSample = false
        timeline.add(cues.startTimeUs, cues.durationUs, payload)
        return true
    }

    /** Whether the sample that [peek] looked at is close enough to be taken now. */
    private fun isDue(
        peek: Int,
        positionUs: Long,
        renderTimeUs: Long,
    ): Boolean {
        val endOfStream = inputBuffer.isEndOfStream
        return when {
            peek == C.RESULT_NOTHING_READ && !endOfStream -> false

            // Only consume when close enough to what is shown now: later changes of the player (a new duration) still
            // reach the samples that were not taken yet.
            peek == C.RESULT_BUFFER_READ && !endOfStream -> renderTimeUs >= inputBuffer.timeUs - MAX_READ_AHEAD_US

            // The end of the stream is taken when the media is nearly at its end. The real position counts here, not the
            // shifted one: a delay must not hold the end of the playback back.
            peek == C.RESULT_BUFFER_READ || peek == C.RESULT_NOTHING_READ -> {
                val streamEndUs = streamEndPositionUs
                streamEndUs != C.TIME_UNSET && positionUs - streamOffsetUs >= streamEndUs - MAX_READ_AHEAD_US
            }

            else -> true
        }
    }

    override fun isReady(): Boolean {
        if (streamFormat == null) return true
        // Subtitles do not hold the playback back while they load. Only a loading error does, when nothing is ahead.
        val renderTimeUs = (lastPositionUs.takeIf { it != C.TIME_UNSET } ?: return true) - offsetUs
        if (timeline.nextChangeUs(renderTimeUs) != C.TIME_END_OF_SOURCE) return true
        return !hasStreamError()
    }

    private fun hasStreamError(): Boolean = try {
        maybeThrowStreamError()
        false
    } catch (_: IOException) {
        true
    }

    override fun isEnded(): Boolean = outputStreamEnded

    override fun handleMessage(messageType: Int, message: Any?) {
        if (messageType != MSG_SET_OFFSET) {
            super.handleMessage(messageType, message)
            return
        }
        offsetUs = message as Long
        // The player renders rarely while paused, so the change is applied here and not at the next render. A format
        // means the renderer is enabled with a stream.
        val position = lastPositionUs
        if (streamFormat != null && position != C.TIME_UNSET) {
            outputStreamEnded = false
            update(position)
        }
    }

    private fun updateOutput(cueGroup: CueGroup) {
        val handler = outputHandler
        if (handler != null) {
            handler.obtainMessage(MSG_UPDATE_OUTPUT, cueGroup).sendToTarget()
        } else {
            deliver(cueGroup)
        }
    }

    private fun clearOutput() {
        shownIds = emptyList()
        // The stream offset may only be asked of an enabled renderer, which this one is while it has a format.
        val presentationUs = if (streamFormat != null && lastPositionUs != C.TIME_UNSET) {
            lastPositionUs - streamOffsetUs
        } else {
            0L
        }
        updateOutput(CueGroup(ImmutableList.of(), presentationUs))
    }

    override fun handleMessage(msg: Message): Boolean {
        if (msg.what != MSG_UPDATE_OUTPUT) return false
        deliver(msg.obj as CueGroup)
        return true
    }

    @Suppress("DEPRECATION")
    private fun deliver(cueGroup: CueGroup) {
        // Both callbacks, as Media3's text renderer does, for outputs that only know the older one.
        output.onCues(cueGroup.cues)
        output.onCues(cueGroup)
    }

    /** What an entry of the timeline holds of its cues. */
    private sealed interface Payload {
        fun cues(decoder: CueDecoder): ImmutableList<Cue>
    }

    /** Text cues are tiny and stay as they are. */
    private class Decoded(private val cues: ImmutableList<Cue>) : Payload {
        override fun cues(decoder: CueDecoder) = cues
    }

    /**
     * Bitmap cues (PGS, VobSub) take up to 8 MB each when decoded, far too much for minutes of history on a TV box.
     * Only the encoded sample stays (the bitmap is a PNG in it), decoded again whenever it is put on screen.
     */
    private class Encoded(private val startTimeUs: Long, private val sample: ByteArray) : Payload {
        override fun cues(decoder: CueDecoder): ImmutableList<Cue> =
            decoder.decode(startTimeUs, sample, 0, sample.size).cues
    }

    companion object {
        private const val NAME = "OffsetTextRenderer"

        /** Player message: the payload is the new offset in microseconds (a Long), positive shows subtitles later. */
        const val MSG_SET_OFFSET = Renderer.MSG_CUSTOM_BASE + 1

        private const val MSG_UPDATE_OUTPUT = 1

        /** The same read ahead as Media3's text renderer, counted from the shifted time. */
        private const val MAX_READ_AHEAD_US = C.MICROS_PER_SECOND

        /** What stays in the timeline behind the playback position: the largest offset and a second more. */
        private const val HISTORY_US = (MAX_SUBTITLE_OFFSET_MS / 1_000 + 1) * C.MICROS_PER_SECOND
    }
}
