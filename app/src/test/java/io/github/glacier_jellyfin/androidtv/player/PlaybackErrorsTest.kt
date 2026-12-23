package io.github.glacier_jellyfin.androidtv.player

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackErrorsTest {

    /** A ladder of fMP4 segments with a player, where nothing has been tried yet. */
    private fun failed(errorCode: Int, outputFailure: Boolean = false) = FailedPlayback(
        errorCode = errorCode,
        outputFailure = outputFailure,
        hasPlayer = true,
        fmp4Segments = true,
        segmentsForced = false,
        hasTiers = true,
        outputRecoveries = 0,
        linkRetries = 0,
    )

    private val timeout = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
    private val unspecified = PlaybackException.ERROR_CODE_IO_UNSPECIFIED
    private val audioTrack = PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED

    @Test
    fun `fMP4 segments that cannot be read are asked for as MPEG-TS`() {
        listOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        ).forEach { assertEquals(PlaybackErrorReaction.AskForTsSegments, reactionTo(failed(it))) }
    }

    @Test
    fun `MPEG-TS is asked for once`() {
        val parsing = failed(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED).copy(segmentsForced = true)
        assertEquals(PlaybackErrorReaction.Fail, reactionTo(parsing))
    }

    @Test
    fun `only fMP4 segments are asked for as MPEG-TS`() {
        val parsing = failed(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED).copy(fmp4Segments = false)
        assertEquals(PlaybackErrorReaction.Fail, reactionTo(parsing))
    }

    @Test
    fun `asking for MPEG-TS comes before the other ways out`() {
        val error = failed(unspecified, outputFailure = true)
        assertEquals(PlaybackErrorReaction.AskForTsSegments, reactionTo(error))
    }

    @Test
    fun `an output failure opens the title again, up to three times`() {
        val error = failed(audioTrack, outputFailure = true)
        assertEquals(PlaybackErrorReaction.ReopenAfterOutputFailure, reactionTo(error.copy(outputRecoveries = 2)))
        assertEquals(PlaybackErrorReaction.Fail, reactionTo(error.copy(outputRecoveries = 3)))
    }

    @Test
    fun `an output failure without a player fails`() {
        val error = failed(audioTrack, outputFailure = true).copy(hasPlayer = false)
        assertEquals(PlaybackErrorReaction.Fail, reactionTo(error))
    }

    @Test
    fun `an output failure comes before the segment retry`() {
        val error = failed(timeout, outputFailure = true)
        assertEquals(PlaybackErrorReaction.ReopenAfterOutputFailure, reactionTo(error))
        assertEquals(PlaybackErrorReaction.RetrySegment, reactionTo(error.copy(outputRecoveries = 3)))
    }

    @Test
    fun `a ladder tries the segment again, up to three times`() {
        listOf(
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        ).forEach {
            assertEquals(PlaybackErrorReaction.RetrySegment, reactionTo(failed(it).copy(linkRetries = 2)))
            assertEquals(PlaybackErrorReaction.TrySmallerStream, reactionTo(failed(it).copy(linkRetries = 3)))
        }
    }

    @Test
    fun `without a ladder or a player a link error asks for a smaller stream`() {
        val error = failed(timeout)
        assertEquals(PlaybackErrorReaction.TrySmallerStream, reactionTo(error.copy(hasTiers = false)))
        assertEquals(PlaybackErrorReaction.TrySmallerStream, reactionTo(error.copy(hasPlayer = false)))
    }

    @Test
    fun `an unspecified IO error is a link error once MPEG-TS was asked for`() {
        val error = failed(unspecified).copy(segmentsForced = true)
        assertEquals(PlaybackErrorReaction.RetrySegment, reactionTo(error))
        assertEquals(PlaybackErrorReaction.TrySmallerStream, reactionTo(error.copy(hasTiers = false)))
    }

    @Test
    fun `any other error fails`() {
        listOf(
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_UNSPECIFIED,
        ).forEach { assertEquals(PlaybackErrorReaction.Fail, reactionTo(failed(it))) }
    }
}
