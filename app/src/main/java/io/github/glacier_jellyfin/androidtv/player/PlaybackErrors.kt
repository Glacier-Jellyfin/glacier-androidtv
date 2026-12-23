package io.github.glacier_jellyfin.androidtv.player

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlaybackException

/** How Media3 reports a segment it cannot parse; the negative start time arrives as an unexpected loader failure. */
private val FMP4_ERRORS = setOf(
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
)

/** Errors of a connection that cannot keep up. */
private val LINK_ERRORS = setOf(
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
)

private const val MAX_OUTPUT_RECOVERIES = 3

/** Media3 tries a segment several times itself before an error reaches here, each with the long timeout. */
private const val MAX_LINK_RETRIES = 3

/** What a playback error leads to, once the hand over's own handling is done; see [reactionTo]. */
internal enum class PlaybackErrorReaction {
    /** Some fMP4 segments from the server start at a negative time, which Media3 cannot read. */
    AskForTsSegments,

    /**
     * While the TV changes picture mode it drops the audio link for a moment, which kills the AudioTrack,
     * and Fire TV's decoder can refuse the new video surface. A fresh player plays on once the switch is over.
     * Preparing the old one again can leave it stuck.
     */
    ReopenAfterOutputFailure,

    /**
     * The tiers of a ladder: a segment that did not come in time is tried again, and the link is measured, before it
     * is an error. A move to another tier waits for that measurement.
     */
    RetrySegment,

    /**
     * A link too slow for the stream ends in a timeout or a closed connection: a smaller stream first. It is a
     * failure after all when there is no smaller one.
     */
    TrySmallerStream,
    Fail,
}

/** The error and what has been tried for the title so far. */
internal data class FailedPlayback(
    val errorCode: Int,
    val outputFailure: Boolean,
    val hasPlayer: Boolean,
    val fmp4Segments: Boolean,
    /** A kind of HLS segments was already asked for after a failure. */
    val segmentsForced: Boolean,
    val hasTiers: Boolean,
    val outputRecoveries: Int,
    val linkRetries: Int,
)

/** The first way out of [failed] that applies, in this order; each has its own limit. */
internal fun reactionTo(failed: FailedPlayback): PlaybackErrorReaction = when {
    failed.fmp4Segments && !failed.segmentsForced && failed.errorCode in FMP4_ERRORS ->
        PlaybackErrorReaction.AskForTsSegments

    failed.hasPlayer && failed.outputFailure && failed.outputRecoveries < MAX_OUTPUT_RECOVERIES ->
        PlaybackErrorReaction.ReopenAfterOutputFailure

    failed.errorCode !in LINK_ERRORS -> PlaybackErrorReaction.Fail

    failed.hasTiers && failed.hasPlayer && failed.linkRetries < MAX_LINK_RETRIES -> PlaybackErrorReaction.RetrySegment

    else -> PlaybackErrorReaction.TrySmallerStream
}

/** A dead AudioTrack, or a runtime error such as a decoder refusing its new surface or a player stuck after either. */
@OptIn(UnstableApi::class)
internal fun PlaybackException.isOutputFailure() = errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
    errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
    (this is ExoPlaybackException && type == ExoPlaybackException.TYPE_UNEXPECTED)

/** E.g. "DECODER_INIT_FAILED (4001)". */
internal fun PlaybackException.failureCode() = "${errorCodeName.removePrefix("ERROR_CODE_")} ($errorCode)"

/** A decoder or the audio output failed (Media3's 4xxx and 5xxx codes), not the network or the server. */
internal fun PlaybackException.isDeviceFailure() = errorCode in
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED until PlaybackException.ERROR_CODE_DRM_UNSPECIFIED
