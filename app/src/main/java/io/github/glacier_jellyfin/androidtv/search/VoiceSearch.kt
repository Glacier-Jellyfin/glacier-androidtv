package io.github.glacier_jellyfin.androidtv.search

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.ui.TvPlatform
import kotlinx.coroutines.delay

private const val TAG = "VoiceSearch"

/** How long a press on the voice key counts as a late one. */
private const val LATE_OK_MS = 800L

/**
 * Voice search on the search screen, shown in the search field. [state] is null while it is off.
 * Glacier listens itself, because Google's speech dialog does not return on some Google TVs.
 */
@Stable
internal class VoiceSearch(
    private val context: Context,
    private val language: () -> String,
    private val onResult: (String) -> Unit,
) {
    var state by mutableStateOf<VoiceState?>(null)
        private set

    /** Counts the attempts, so that each one gets a watchdog of its own. */
    var attempt by mutableIntStateOf(0)
        private set

    /** Opens the system's permission dialog, whose answer goes to [onPermission]. */
    var askPermission: () -> Unit = {}

    private var session: VoiceSession? = null
    private var recognizer: VoiceRecognizer? = null
    private val keyPresses = VoiceKeyPresses(SystemClock::elapsedRealtime)
    private val audio = context.getSystemService(AudioManager::class.java)

    // Pauses background music while Glacier listens.
    private val audioFocus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE).build()

    /** OK on the voice key, which does what its label says. */
    fun onVoiceKey() {
        when (keyPresses.actionFor(state) ?: return) {
            VoiceKeyAction.Start, VoiceKeyAction.Retry -> start()
            VoiceKeyAction.Done -> done()
            VoiceKeyAction.Cancel -> close()
            VoiceKeyAction.Settings -> openSettings()
        }
    }

    private fun start() {
        val permission = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
        if (permission == PackageManager.PERMISSION_GRANTED) listen() else askPermission()
    }

    fun onPermission(granted: Boolean) {
        if (granted) listen() else state = VoiceState.NoPermission
    }

    private fun done() {
        send(VoiceEvent.Done)
        recognizer?.stop()
    }

    fun timeout() = send(VoiceEvent.Timeout)

    /** Cancels whatever runs and takes voice search off the screen. */
    fun close() {
        release()
        audio.abandonAudioFocusRequest(audioFocus)
        state = null
    }

    private fun openSettings() {
        val details = Uri.fromParts("package", context.packageName, null)
        try {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, details))
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "Opening the app settings failed", error)
        }
        close()
    }

    private fun listen() {
        release()
        audio.requestAudioFocus(audioFocus)
        val current = VoiceSession()
        session = current
        keyPresses.changed(state, current.state)
        state = current.state
        attempt++
        val created = VoiceRecognizer(context) { handle(current, it) }
        recognizer = created
        created.start(language())
    }

    private fun send(event: VoiceEvent) {
        session?.let { handle(it, event) }
    }

    private fun handle(from: VoiceSession, event: VoiceEvent) {
        // Late callbacks of an earlier attempt find their session closed.
        val next = from.handle(event) ?: return
        keyPresses.changed(state, next)
        when (next) {
            is VoiceState.Recognized -> {
                close()
                onResult(next.text)
            }

            // The message may stay for long, so other apps get their sound back.
            is VoiceState.Failed, VoiceState.NoPermission -> {
                state = next
                release()
                audio.abandonAudioFocusRequest(audioFocus)
            }

            is VoiceState.Listening, is VoiceState.Processing -> state = next
        }
    }

    private fun release() {
        session?.close()
        session = null
        recognizer?.release()
        recognizer = null
    }
}

/**
 * Voice search that hands the recognised text to [onResult].
 * Null if this TV cannot do it.
 */
@Composable
internal fun rememberVoiceSearch(onResult: (String) -> Unit): VoiceSearch? {
    val context = LocalContext.current
    val available = remember { canRecognizeSpeech(context) }
    if (!available) return null

    // The interface language, which can differ from the TV's.
    val language by rememberUpdatedState(LocalConfiguration.current.locales[0].toLanguageTag())
    val result by rememberUpdatedState(onResult)
    val voice = remember { VoiceSearch(context, language = { language }, onResult = { result(it) }) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        voice.onPermission(it)
    }
    SideEffect { voice.askPermission = { permission.launch(Manifest.permission.RECORD_AUDIO) } }

    // Every change of the state starts the wait again.
    val state = voice.state
    LaunchedEffect(voice.attempt, state) {
        val timeout = state?.timeoutMillis ?: return@LaunchedEffect
        delay(timeout)
        voice.timeout()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voice.close() }
    DisposableEffect(voice) { onDispose { voice.close() } }
    return voice
}

/** Blocks the voice key for a moment after [arm]. [clock] gives monotonic milliseconds. */
internal class LateOkGuard(private val clock: () -> Long) {
    private var armedAt: Long? = null

    fun arm() {
        armedAt = clock()
    }

    fun blocks(): Boolean = armedAt?.let { clock() - it < LATE_OK_MS } == true
}

/**
 * A partial transcript from its [stable] beginning and its [unstable] rest, or null if both are blank.
 * A missing space is added, except next to an ideograph, as Chinese puts none between words.
 */
internal fun voiceTranscript(stable: List<String>?, unstable: List<String>?): String? {
    val head = stable?.firstOrNull().orEmpty()
    val tail = unstable?.firstOrNull().orEmpty()
    val space = if (needsSpace(head, tail)) " " else ""
    return (head + space + tail).trim().ifEmpty { null }
}

private fun needsSpace(head: String, tail: String): Boolean {
    if (head.isEmpty() || tail.isEmpty()) return false
    if (head.last().isWhitespace() || tail.first().isWhitespace()) return false
    return !Character.isIdeographic(head.codePointBefore(head.length)) &&
        !Character.isIdeographic(tail.codePointAt(0))
}

/** The best match of the recogniser's [results] as a search query, or null if there is none. */
internal fun voiceQuery(results: List<String>?): String? = results?.firstOrNull { it.isNotBlank() }?.trim()

/** Amazon documents that Fire TV has no speech recogniser for apps. */
private fun canRecognizeSpeech(context: Context): Boolean =
    TvPlatform.of(context) != TvPlatform.FireTv && SpeechRecognizer.isRecognitionAvailable(context)
