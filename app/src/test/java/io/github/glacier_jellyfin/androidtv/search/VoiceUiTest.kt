package io.github.glacier_jellyfin.androidtv.search

import io.github.glacier_jellyfin.androidtv.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceUiTest {
    private var now = 5_000L
    private val presses = VoiceKeyPresses { now }

    @Test
    fun `the field shows the query while voice search is off`() {
        assertNull(null.field)
        assertNull(VoiceState.Recognized("Dune").field)
    }

    @Test
    fun `while listening the field pulses and shows the transcript`() {
        assertEquals(
            VoiceField("Du", R.string.search_voice_hint, active = true, pulsing = true),
            VoiceState.Listening("Du").field,
        )
    }

    @Test
    fun `while processing the field stays active without pulsing`() {
        assertEquals(
            VoiceField("", R.string.search_voice_processing, active = true),
            VoiceState.Processing().field,
        )
    }

    @Test
    fun `a failed attempt leaves only its message in the field`() {
        assertEquals(
            VoiceField("", R.string.search_voice_not_understood),
            VoiceState.Failed(notUnderstood = true).field,
        )
        assertEquals(
            VoiceField("", R.string.search_voice_failed),
            VoiceState.Failed(notUnderstood = false).field,
        )
        assertEquals(VoiceField("", R.string.search_voice_no_permission), VoiceState.NoPermission.field)
    }

    @Test
    fun `the voice key follows the state`() {
        assertEquals(VoiceKeyAction.Start, null.keyAction)
        assertEquals(VoiceKeyAction.Done, VoiceState.Listening().keyAction)
        assertEquals(VoiceKeyAction.Cancel, VoiceState.Processing().keyAction)
        assertEquals(VoiceKeyAction.Retry, VoiceState.Failed(notUnderstood = true).keyAction)
        assertEquals(VoiceKeyAction.Settings, VoiceState.NoPermission.keyAction)
    }

    @Test
    fun `a second OK does not end the listening for 800 ms`() {
        // A first start, "Retry" and a start after the permission dialog.
        val before = listOf(null, VoiceState.Failed(notUnderstood = true), VoiceState.NoPermission)
        before.forEach { from ->
            val listening = VoiceState.Listening()
            presses.changed(from, listening)

            assertNull(presses.actionFor(listening))
            now += 799
            assertNull(presses.actionFor(listening))
            now += 1
            assertEquals(VoiceKeyAction.Done, presses.actionFor(listening))
        }
    }

    @Test
    fun `news from the recogniser does not block Done again`() {
        val listening = VoiceState.Listening()
        val ready = listening.copy(ready = true)
        presses.changed(null, listening)
        now += 800

        presses.changed(listening, ready)
        assertEquals(VoiceKeyAction.Done, presses.actionFor(ready))

        val partial = ready.copy(partial = "Dune")
        presses.changed(ready, partial)
        assertEquals(VoiceKeyAction.Done, presses.actionFor(partial))
    }

    @Test
    fun `a second OK on Done does not cancel for 800 ms`() {
        val processing = VoiceState.Processing(stoppedByUser = true)
        presses.changed(VoiceState.Listening(), processing)

        assertNull(presses.actionFor(processing))
        now += 799
        // A late partial result does not start the wait again.
        presses.changed(processing, processing.copy(partial = "Dune"))
        assertNull(presses.actionFor(processing))
        now += 1
        assertEquals(VoiceKeyAction.Cancel, presses.actionFor(processing))
    }

    @Test
    fun `a second OK on Done does not record again after a quick result`() {
        presses.changed(VoiceState.Processing(), VoiceState.Recognized("Dune"))

        assertNull(presses.actionFor(null))
        now += 800
        assertEquals(VoiceKeyAction.Start, presses.actionFor(null))
    }
}
