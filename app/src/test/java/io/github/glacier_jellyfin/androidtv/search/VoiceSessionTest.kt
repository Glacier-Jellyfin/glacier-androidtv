package io.github.glacier_jellyfin.androidtv.search

import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceSessionTest {

    private val session = VoiceSession()

    private fun send(vararg events: VoiceEvent): VoiceState {
        events.forEach { session.handle(it) }
        return session.state
    }

    private val noMatch = VoiceEvent.Failure(SpeechRecognizer.ERROR_NO_MATCH)
    private val notUnderstood = VoiceState.Failed(notUnderstood = true)
    private val failed = VoiceState.Failed(notUnderstood = false)

    @Test
    fun `speech goes from listening over processing to the query`() {
        assertEquals(VoiceState.Listening(), session.state)
        assertEquals(
            VoiceState.Listening("Drac", ready = true),
            send(VoiceEvent.Ready, VoiceEvent.Partial(" Drac ")),
        )
        assertEquals(VoiceState.Processing("Drac"), send(VoiceEvent.EndOfSpeech))
        assertEquals(VoiceState.Recognized("Dracula"), send(VoiceEvent.Result(" Dracula ")))
    }

    @Test
    fun `a result may come before the end of speech`() {
        assertEquals(
            VoiceState.Recognized("Dracula"),
            send(VoiceEvent.Result("Dracula"), VoiceEvent.EndOfSpeech),
        )
    }

    @Test
    fun `a late end of speech leaves an error in place`() {
        assertEquals(notUnderstood, send(noMatch, VoiceEvent.EndOfSpeech))
    }

    @Test
    fun `final states ignore every event`() {
        send(VoiceEvent.Result("Dracula"))

        val events = listOf(
            VoiceEvent.Ready,
            VoiceEvent.Partial("Alien"),
            VoiceEvent.EndOfSpeech,
            VoiceEvent.Result("Alien"),
            noMatch,
            VoiceEvent.Done,
            VoiceEvent.Timeout,
        )
        events.forEach { assertNull(session.handle(it)) }
    }

    @Test
    fun `a closed session ignores late callbacks`() {
        session.close()

        assertNull(session.handle(VoiceEvent.Result("Dracula")))
        assertNull(session.handle(noMatch))
        assertEquals(VoiceState.Listening(), session.state)
    }

    @Test
    fun `a blank partial keeps the transcript`() {
        assertEquals(
            VoiceState.Listening("Alien", ready = true),
            send(VoiceEvent.Partial("Alien"), VoiceEvent.Partial("  "), VoiceEvent.Partial(null)),
        )
    }

    @Test
    fun `a blank result falls back to the partial`() {
        assertEquals(VoiceState.Recognized("Alien"), send(VoiceEvent.Partial("Alien"), VoiceEvent.Result(" ")))
    }

    @Test
    fun `a blank result without a partial is not understood`() {
        assertEquals(notUnderstood, send(VoiceEvent.Result(null)))
    }

    @Test
    fun `no match after Done takes the partial`() {
        assertEquals(
            VoiceState.Recognized("Alien"),
            send(VoiceEvent.Partial("Alien"), VoiceEvent.Done, VoiceEvent.EndOfSpeech, noMatch),
        )
    }

    @Test
    fun `no match without Done is not understood`() {
        assertEquals(notUnderstood, send(VoiceEvent.Partial("Alien"), VoiceEvent.EndOfSpeech, noMatch))
    }

    @Test
    fun `a speech timeout is not understood`() {
        assertEquals(notUnderstood, send(VoiceEvent.Failure(SpeechRecognizer.ERROR_SPEECH_TIMEOUT)))
    }

    @Test
    fun `other errors fail`() {
        assertEquals(failed, send(VoiceEvent.Failure(SpeechRecognizer.ERROR_NETWORK)))
    }

    @Test
    fun `missing permission has its own state`() {
        assertEquals(
            VoiceState.NoPermission,
            send(VoiceEvent.Failure(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)),
        )
    }

    @Test
    fun `listening waits 8 seconds for a first callback`() {
        assertEquals(8_000L, session.state.timeoutMillis)
    }

    @Test
    fun `a recogniser that never reports fails`() {
        assertEquals(failed, send(VoiceEvent.Timeout))
        assertNull(session.state.timeoutMillis)
    }

    @Test
    fun `a ready recogniser waits 10 seconds for text`() {
        assertEquals(10_000L, send(VoiceEvent.Ready).timeoutMillis)
    }

    @Test
    fun `listening without any text is not understood`() {
        assertEquals(notUnderstood, send(VoiceEvent.Ready, VoiceEvent.Timeout))
        assertNull(session.state.timeoutMillis)
    }

    @Test
    fun `listening waits 5 seconds for the text to change`() {
        assertEquals(5_000L, send(VoiceEvent.Partial("Alien")).timeoutMillis)
    }

    @Test
    fun `a pause after some text takes it while listening`() {
        assertEquals(
            VoiceState.Recognized("Alien"),
            send(VoiceEvent.Partial("Alien"), VoiceEvent.Timeout),
        )
        assertNull(session.state.timeoutMillis)
    }

    @Test
    fun `only a change of the state starts the wait again`() {
        send(VoiceEvent.Partial("Alien"))

        // No new state, so the watchdog keeps running.
        assertNull(session.handle(VoiceEvent.Ready))
        assertNull(session.handle(VoiceEvent.Partial(" Alien ")))
        assertNull(session.handle(VoiceEvent.Partial(null)))
        assertEquals(VoiceState.Listening("Aliens", ready = true), session.handle(VoiceEvent.Partial("Aliens")))

        send(VoiceEvent.EndOfSpeech)
        assertNull(session.handle(VoiceEvent.EndOfSpeech))
        assertNull(session.handle(VoiceEvent.Partial("Aliens")))
        assertEquals(VoiceState.Processing("Aliens 2"), session.handle(VoiceEvent.Partial("Aliens 2")))
    }

    @Test
    fun `processing with text waits for 1500 ms and takes it`() {
        assertEquals(1_500L, send(VoiceEvent.Partial("Alien"), VoiceEvent.Done).timeoutMillis)
        assertEquals(VoiceState.Recognized("Alien"), send(VoiceEvent.Timeout))
    }

    @Test
    fun `processing without text waits for 6 seconds and fails`() {
        assertEquals(6_000L, send(VoiceEvent.EndOfSpeech).timeoutMillis)
        assertEquals(failed, send(VoiceEvent.Timeout))
    }

    @Test
    fun `every final state has no timeout and ignores late events`() {
        val endings = mapOf(
            VoiceEvent.Result("Dracula") to VoiceState.Recognized("Dracula"),
            noMatch to notUnderstood,
            VoiceEvent.Timeout to failed,
            VoiceEvent.Failure(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) to VoiceState.NoPermission,
        )
        val late = listOf(
            VoiceEvent.Ready,
            VoiceEvent.Partial("Alien"),
            VoiceEvent.EndOfSpeech,
            VoiceEvent.Result("Alien"),
            noMatch,
            VoiceEvent.Done,
            VoiceEvent.Timeout,
        )
        endings.forEach { (ending, state) ->
            val ended = VoiceSession()
            assertEquals(state, ended.handle(ending))
            assertNull(state.timeoutMillis)
            late.forEach { assertNull(ended.handle(it)) }
            assertEquals(state, ended.state)
        }
    }
}
