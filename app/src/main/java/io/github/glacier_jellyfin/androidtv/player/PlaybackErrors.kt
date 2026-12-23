package io.github.glacier_jellyfin.androidtv.player

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlaybackException

/** How Media3 reports a segment it cannot parse; the negative start time arrives as an unexpected loader failure. */
internal val FMP4_ERRORS = setOf(
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
)

/** Errors of a connection that cannot keep up. */
internal val LINK_ERRORS = setOf(
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
)

internal const val MAX_OUTPUT_RECOVERIES = 3

/** Media3 tries a segment several times itself before an error reaches here, each with the long timeout. */
internal const val MAX_LINK_RETRIES = 3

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
