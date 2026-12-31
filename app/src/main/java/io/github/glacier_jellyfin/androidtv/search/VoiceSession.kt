package io.github.glacier_jellyfin.androidtv.search

import android.speech.SpeechRecognizer

/** How long the recogniser may take to report that it listens. */
private const val READY_TIMEOUT_MS = 8_000L

/** How long a ready recogniser may listen without showing any text. */
private const val SPEECH_TIMEOUT_MS = 10_000L

/** How long the text may stay unchanged while listening before it is the query. */
private const val PAUSE_TIMEOUT_MS = 5_000L

/** How long the text may stay unchanged once the speech has ended before it is the query. */
private const val SETTLE_TIMEOUT_MS = 1_500L

/** How long the recogniser may take to answer once the speech has ended without any text. */
private const val ANSWER_TIMEOUT_MS = 6_000L

/** Where one attempt at voice search stands. */
internal sealed interface VoiceState {
    /** [ready] once the recogniser has reported anything at all. */
    data class Listening(val partial: String = "", val ready: Boolean = false) : VoiceState

    /** The speech has ended. [stoppedByUser] if "Done" ended it. */
    data class Processing(val partial: String = "", val stoppedByUser: Boolean = false) : VoiceState

    /** Final: [text] is the search query. */
    data class Recognized(val text: String) : VoiceState

    /** Final: the attempt brought no query. */
    data class Failed(val notUnderstood: Boolean) : VoiceState

    /** Final: Glacier may not use the microphone. */
    data object NoPermission : VoiceState
}

/** What the recogniser, the user or the watchdog report. */
internal sealed interface VoiceEvent {
    data object Ready : VoiceEvent

    data class Partial(val text: String?) : VoiceEvent

    data object EndOfSpeech : VoiceEvent

    data class Result(val text: String?) : VoiceEvent

    /** [error] is one of [SpeechRecognizer]'s error codes. */
    data class Failure(val error: Int) : VoiceEvent

    data object Done : VoiceEvent

    data object Timeout : VoiceEvent
}

/**
 * One attempt at voice search. The order of the recogniser's callbacks is not guaranteed,
 * so a final state never changes again. A closed session ignores everything.
 */
internal class VoiceSession {
    var state: VoiceState = VoiceState.Listening()
        private set
    private var closed = false

    /** The new state, or null if [event] changes nothing. */
    fun handle(event: VoiceEvent): VoiceState? {
        if (closed) return null
        val next = state.on(event)
        if (next == state) return null
        state = next
        return next
    }

    fun close() {
        closed = true
    }
}

/**
 * How long this state may stay unchanged before [VoiceEvent.Timeout], or null to wait for good.
 * Some recognisers send no result although they showed the text.
 */
internal val VoiceState.timeoutMillis: Long?
    get() = when (this) {
        is VoiceState.Listening -> when {
            !ready -> READY_TIMEOUT_MS
            partial.isEmpty() -> SPEECH_TIMEOUT_MS
            else -> PAUSE_TIMEOUT_MS
        }

        is VoiceState.Processing -> if (partial.isEmpty()) ANSWER_TIMEOUT_MS else SETTLE_TIMEOUT_MS

        is VoiceState.Recognized, is VoiceState.Failed, VoiceState.NoPermission -> null
    }

private fun VoiceState.on(event: VoiceEvent): VoiceState = when (this) {
    is VoiceState.Listening -> whileListening(event)
    is VoiceState.Processing -> whileProcessing(event)
    is VoiceState.Recognized, is VoiceState.Failed, VoiceState.NoPermission -> this
}

private fun VoiceState.Listening.whileListening(event: VoiceEvent): VoiceState = when (event) {
    VoiceEvent.Ready -> copy(ready = true)

    is VoiceEvent.Partial -> copy(partial = event.text.orPrevious(partial), ready = true)

    VoiceEvent.EndOfSpeech -> VoiceState.Processing(partial)

    VoiceEvent.Done -> VoiceState.Processing(partial, stoppedByUser = true)

    is VoiceEvent.Result -> answer(event.text, partial)

    is VoiceEvent.Failure -> failure(event.error, fallback = "")

    VoiceEvent.Timeout -> if (partial.isNotEmpty()) {
        VoiceState.Recognized(partial)
    } else {
        // A recogniser that is ready heard nothing it understood.
        VoiceState.Failed(notUnderstood = ready)
    }
}

private fun VoiceState.Processing.whileProcessing(event: VoiceEvent): VoiceState = when (event) {
    is VoiceEvent.Partial -> copy(partial = event.text.orPrevious(partial))

    is VoiceEvent.Result -> answer(event.text, partial)

    // After "Done" the recogniser may find no match although it showed one.
    is VoiceEvent.Failure -> failure(event.error, fallback = if (stoppedByUser) partial else "")

    VoiceEvent.Timeout -> if (partial.isNotEmpty()) {
        VoiceState.Recognized(partial)
    } else {
        VoiceState.Failed(notUnderstood = false)
    }

    VoiceEvent.Ready, VoiceEvent.EndOfSpeech, VoiceEvent.Done -> this
}

private fun String?.orPrevious(previous: String): String = this?.trim()?.ifEmpty { null } ?: previous

private fun answer(text: String?, partial: String): VoiceState {
    val query = text.orPrevious(partial)
    return if (query.isEmpty()) VoiceState.Failed(notUnderstood = true) else VoiceState.Recognized(query)
}

private fun failure(error: Int, fallback: String): VoiceState = when (error) {
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceState.NoPermission

    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
        if (fallback.isEmpty()) VoiceState.Failed(notUnderstood = true) else VoiceState.Recognized(fallback)

    else -> VoiceState.Failed(notUnderstood = false)
}
