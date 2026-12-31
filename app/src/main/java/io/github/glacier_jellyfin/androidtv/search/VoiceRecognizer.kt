package io.github.glacier_jellyfin.androidtv.search

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors

private const val TAG = "VoiceSearch"

/** Google's extra for the words of a partial result that it is not sure of yet. */
private const val UNSTABLE_TEXT = "android.speech.extra.UNSTABLE_TEXT"

/**
 * The system's [SpeechRecognizer] for one attempt, reporting to [onEvent].
 * Every call must come from the main thread. The spoken text is never logged.
 */
internal class VoiceRecognizer(private val context: Context, private val onEvent: (VoiceEvent) -> Unit) :
    RecognitionListener {
    private var recognizer: SpeechRecognizer? = null

    fun start(language: String) {
        runCatching {
            val created = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = created
            created.setRecognitionListener(this)
            created.startListening(speechIntent(language))
        }.onFailure { error ->
            Log.w(TAG, "Starting speech recognition failed", error)
            onEvent(VoiceEvent.Failure(SpeechRecognizer.ERROR_CLIENT))
        }
    }

    /** Ends the speech; the answer still comes. */
    fun stop() {
        runCatching { recognizer?.stopListening() }
            .onFailure { Log.w(TAG, "Stopping speech recognition failed", it) }
    }

    /** Frees the microphone. Safe to call twice. */
    fun release() {
        val old = recognizer ?: return
        recognizer = null
        // A recogniser whose service is gone throws here, and there is nothing left to free.
        ignoreErrors { old.cancel() }
        ignoreErrors { old.destroy() }
    }

    override fun onReadyForSpeech(params: Bundle?) = onEvent(VoiceEvent.Ready)

    override fun onBeginningOfSpeech() = onEvent(VoiceEvent.Ready)

    override fun onPartialResults(partialResults: Bundle?) {
        val text = voiceTranscript(stable = partialResults.stableText(), unstable = partialResults.unstableText())
        onEvent(VoiceEvent.Partial(text))
    }

    override fun onEndOfSpeech() = onEvent(VoiceEvent.EndOfSpeech)

    override fun onResults(results: Bundle?) = onEvent(VoiceEvent.Result(voiceQuery(results.stableText())))

    override fun onError(error: Int) {
        Log.w(TAG, "Speech recognition failed with error $error")
        onEvent(VoiceEvent.Failure(error))
    }

    override fun onRmsChanged(rmsdB: Float) = Unit

    override fun onBufferReceived(buffer: ByteArray?) = Unit

    override fun onEvent(eventType: Int, params: Bundle?) = Unit

    private fun Bundle?.stableText(): List<String>? = this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)

    // Other recognisers may send a plain String, which the typed getters only answer with a warning.
    @Suppress("DEPRECATION")
    private fun Bundle?.unstableText(): List<String>? = when (val extra = this?.get(UNSTABLE_TEXT)) {
        is String -> listOf(extra)
        is List<*> -> extra.filterIsInstance<String>()
        else -> null
    }
}

private fun speechIntent(language: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
