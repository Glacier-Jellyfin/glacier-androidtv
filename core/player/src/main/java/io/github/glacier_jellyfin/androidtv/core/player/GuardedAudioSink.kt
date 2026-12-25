package io.github.glacier_jellyfin.androidtv.core.player

import android.media.AudioTrack
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import io.github.glacier_jellyfin.androidtv.core.log.Log
import java.nio.ByteBuffer

/** [DtsCore.rateFactor] for a DTS or DTS-HD bitstream of [format]; every other format counts once. */
internal fun dtsRateFactor(format: Format?, frame: ByteBuffer): Int = when (format?.sampleMimeType) {
    MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD -> DtsCore.rateFactor(format.sampleRate, frame)
    else -> 1
}

/**
 * The audio sink with a [BitstreamGuard] in front. Until a bitstream track
 * goes silent or dies, every call goes straight through.
 *
 * - A silent track: [onStall] asks the player for a new one (a seek to the
 *   current position flushes the sink), and the next track waits a moment.
 *   When new tracks stall as well and a decoder takes the format, the sink
 *   remembers it ([BitstreamFailures]), reports it as not supported from then
 *   on and calls [onDecode], so the player decodes it.
 * - A dead track: the sink lets the dead track go and refuses data until the
 *   output takes the format again, so the next write opens the same bitstream
 *   track. Capability changes wait meanwhile: on hearing that the receiver is
 *   gone, the player would decode the sound. If the link stays away, the
 *   dead track's error goes up as it would have at once.
 *
 * [onStall] and [onDecode] are called on the playback thread.
 */
@OptIn(UnstableApi::class)
internal class GuardedAudioSink(
    sink: AudioSink,
    private val onStall: () -> Unit,
    private val guard: BitstreamGuard = BitstreamGuard(),
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    /** Whether a decoder for a compressed MIME type exists; see [decodeCompressed]. */
    private val decoders: (String) -> Boolean = ::decoderExists,
    private val onDecode: () -> Unit = {},
    private val failures: BitstreamFailures = BitstreamFailures(),
    /** Whether Glacier packs IEC 61937 itself, and the ids of the outputs: a failure holds for these only. */
    private val iec61937: Boolean = false,
    private val outputs: () -> List<Int> = { emptyList() },
) : ForwardingAudioSink(sink) {

    private var format: Format? = null

    /** [dtsRateFactor] of the configured format, read from its first buffer; 0 before that. */
    private var rateFactor = 0

    /** The encoding of the last audio track, for the log. */
    private var encoding = C.ENCODING_INVALID
    private var listener: AudioSink.Listener? = null

    /** The dead track's error, thrown if the link does not come back. */
    private var deadTrack: AudioSink.WriteException? = null

    /** A capability change held back during a link hold. */
    private var capabilitiesChanged = false

    /**
     * Set while the title's file is decoded on this device (see [AudioPath]): the sink then claims no direct support for
     * compressed formats, so the renderer decodes them to PCM instead of passing them through. Media3 asks again for every
     * track selection, so a stream handed over to takes the current value.
     */
    @Volatile
    var decodeCompressed = false

    /** Without a decoder the format must stay as it is, or it would not play at all. */
    private fun mustDecode(format: Format): Boolean {
        val mime = format.sampleMimeType
        return mime != null && mime in AudioPath.COMPRESSED && (decodeCompressed || failed(mime)) && decoders(mime)
    }

    /** The bitstream of [mime] stood still on the present output before. */
    private fun failed(mime: String): Boolean = !failures.isEmpty && failures.contains(mime, iec61937, outputs())

    /**
     * Whether [mime] is to be decoded by FFmpeg rather than a platform decoder. Media3 also asks for the decoders of the
     * format it falls back to (DTS for DTS-HD, E-AC-3 for Atmos), which must not take a failed one over.
     */
    fun leftToFfmpeg(mime: String): Boolean = decodeCompressed || failed(mime) ||
        (mime == MimeTypes.AUDIO_DTS && failed(MimeTypes.AUDIO_DTS_HD)) ||
        (mime == MimeTypes.AUDIO_E_AC3 && failed(MimeTypes.AUDIO_E_AC3_JOC))

    override fun supportsFormat(format: Format): Boolean = !mustDecode(format) && super.supportsFormat(format)

    override fun getFormatSupport(format: Format): Int =
        if (mustDecode(format)) AudioSink.SINK_FORMAT_UNSUPPORTED else super.getFormatSupport(format)

    override fun setListener(listener: AudioSink.Listener) {
        this.listener = listener
        super.setListener(GuardedListener(listener))
    }

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        format = audioSinkConfig.format
        rateFactor = 0
        val mime = audioSinkConfig.format.sampleMimeType
        guard.onConfigure(bitstream = mime != MimeTypes.AUDIO_RAW, clock(), mime)
        super.configure(audioSinkConfig)
    }

    override fun handleBuffer(
        buffer: ByteBuffer,
        presentationTimeUs: Long,
        encodedAccessUnitCount: Int,
    ): Boolean {
        // Only now is the position sure to be at the frame's start: a buffer offered again may be partly consumed.
        if (rateFactor == 0 && buffer.hasRemaining()) rateFactor = dtsRateFactor(format, buffer)
        val now = clock()
        // Refusing data is ordinary back pressure: the renderer offers the buffer again.
        if (guard.holdWrites(now)) return false
        val holding = guard.holdingRoute
        when (guard.routeDecision(routeBack = holding && format?.let { super.supportsFormat(it) } == true, now)) {
            BitstreamGuard.RouteDecision.Wait -> return false
            BitstreamGuard.RouteDecision.GiveUp -> giveUp()
            BitstreamGuard.RouteDecision.Write -> Unit
        }
        return try {
            // Media3 uses the count only for the frames submitted and written, so more units make a frame longer.
            val units = encodedAccessUnitCount * maxOf(rateFactor, 1)
            super.handleBuffer(buffer, presentationTimeUs, units).also {
                if (holding) {
                    Log.i(TAG, "The HDMI link is back, the bitstream plays on")
                    guard.onWritten()
                    deadTrack = null
                    // The output is as it was before the drop; the change in between does not count.
                    capabilitiesChanged = false
                }
            }
        } catch (e: AudioSink.InitializationException) {
            if (!holding) throw e
            // The output takes the format again but the link still settles: the next write tries again.
            super.flush()
            false
        } catch (e: AudioSink.WriteException) {
            if (!e.isDeadTrack() || !guard.onDeadTrack(clock())) throw e
            if (deadTrack == null) Log.w(TAG, "The bitstream output dropped, waiting for the HDMI link")
            deadTrack = e
            // Lets the dead track go; the configuration stays, so the next write opens the same output.
            super.flush()
            false
        }
    }

    private fun giveUp() {
        Log.w(TAG, "The HDMI link did not come back")
        if (capabilitiesChanged) {
            capabilitiesChanged = false
            listener?.onAudioCapabilitiesChanged()
        }
        deadTrack?.let {
            deadTrack = null
            throw it
        }
    }

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val position = super.getCurrentPositionUs(sourceEnded)
        if (sourceEnded) return position
        when (guard.onPosition(position, hasPendingData(), clock())) {
            BitstreamGuard.Action.Reopen -> {
                Log.w(TAG, "The bitstream output stopped playing, opening it again (${guard.reopenings})")
                onStall()
            }

            BitstreamGuard.Action.Decode -> decodeFailed()

            BitstreamGuard.Action.None -> Unit
        }
        return position
    }

    /** New tracks did not help: the format is decoded from now on, if something can. */
    private fun decodeFailed() {
        val mime = format?.sampleMimeType ?: return
        val stalled =
            "The bitstream output ($mime, ${GlacierPlayback.encodingName(encoding)}) " +
                "stopped playing again after ${guard.reopenings} new tracks"
        if (mime !in AudioPath.COMPRESSED || !decoders(mime)) {
            Log.w(TAG, "$stalled, and there is no decoder for it")
            return
        }
        Log.w(TAG, "$stalled, Glacier decodes the sound now")
        failures.add(mime, iec61937, outputs())
        onDecode()
    }

    override fun play() {
        guard.onPlay(clock())
        super.play()
    }

    override fun pause() {
        guard.onPause()
        super.pause()
    }

    override fun flush() {
        guard.onFlush(clock())
        super.flush()
    }

    override fun reset() {
        guard.onReset(clock())
        deadTrack = null
        capabilitiesChanged = false
        super.reset()
    }

    private fun AudioSink.WriteException.isDeadTrack() =
        errorCode == AudioTrack.ERROR_DEAD_OBJECT || errorCode == ERROR_NATIVE_DEAD_OBJECT

    /** Passes everything on to the renderer, except capability changes during a link hold. */
    private inner class GuardedListener(private val inner: AudioSink.Listener) : AudioSink.Listener {
        override fun onAudioCapabilitiesChanged() {
            if (guard.holdingRoute) capabilitiesChanged = true else inner.onAudioCapabilitiesChanged()
        }

        override fun onPositionDiscontinuity() = inner.onPositionDiscontinuity()
        override fun onPositionAdvancing(playoutStartSystemTimeMs: Long) = inner.onPositionAdvancing(
            playoutStartSystemTimeMs,
        )
        override fun onUnderrun(
            bufferSize: Int,
            bufferSizeMs: Long,
            elapsedSinceLastFeedMs: Long,
        ) = inner.onUnderrun(bufferSize, bufferSizeMs, elapsedSinceLastFeedMs)
        override fun onSkipSilenceEnabledChanged(skipSilenceEnabled: Boolean) = inner.onSkipSilenceEnabledChanged(
            skipSilenceEnabled,
        )
        override fun onOffloadBufferEmptying() = inner.onOffloadBufferEmptying()
        override fun onOffloadBufferFull() = inner.onOffloadBufferFull()
        override fun onAudioSinkError(audioSinkError: Exception) = inner.onAudioSinkError(audioSinkError)
        override fun onAudioTrackInitialized(audioTrackConfig: AudioSink.AudioTrackConfig) {
            encoding = audioTrackConfig.encoding
            inner.onAudioTrackInitialized(audioTrackConfig)
        }
        override fun onAudioTrackReleased(audioTrackConfig: AudioSink.AudioTrackConfig) = inner.onAudioTrackReleased(
            audioTrackConfig,
        )
        override fun onSilenceSkipped() = inner.onSilenceSkipped()
        override fun onAudioSessionIdChanged(audioSessionId: Int) = inner.onAudioSessionIdChanged(audioSessionId)
    }

    private companion object {
        const val TAG = "AudioGuard"

        /** FFmpeg (core/ffmpeg) or a platform decoder takes [mime]. */
        fun decoderExists(mime: String): Boolean =
            (FfmpegLibrary.isAvailable() && FfmpegLibrary.supportsFormat(mime)) ||
                runCatching { MediaCodecUtil.getDecoderInfos(mime, false, false).isNotEmpty() }.getOrDefault(false)

        /** The native code for AudioTrack.ERROR_DEAD_OBJECT, which some devices return (see Media3's AudioTrackAudioOutput). */
        const val ERROR_NATIVE_DEAD_OBJECT = -32
    }
}
