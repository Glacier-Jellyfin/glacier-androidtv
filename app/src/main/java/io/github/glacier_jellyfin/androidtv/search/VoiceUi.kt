package io.github.glacier_jellyfin.androidtv.search

import androidx.annotation.StringRes
import io.github.glacier_jellyfin.androidtv.R

/** What OK on the voice key does, and the [label] that says so. */
internal enum class VoiceKeyAction(@StringRes val label: Int) {
    Start(R.string.search_voice),
    Done(R.string.search_voice_done),
    Cancel(R.string.action_cancel),
    Retry(R.string.action_retry),
    Settings(R.string.search_voice_settings),
}

/** What the search field shows instead of the query while voice search is on. */
internal data class VoiceField(
    /** Shown instead of the [placeholder] unless it is empty. */
    val transcript: String,
    @StringRes val placeholder: Int,
    /** Still busy: the field has its editing look and the voice key is lit. */
    val active: Boolean = false,
    val pulsing: Boolean = false,
)

internal val VoiceState?.keyAction: VoiceKeyAction
    get() = when (this) {
        null, is VoiceState.Recognized -> VoiceKeyAction.Start
        is VoiceState.Listening -> VoiceKeyAction.Done
        is VoiceState.Processing -> VoiceKeyAction.Cancel
        is VoiceState.Failed -> VoiceKeyAction.Retry
        VoiceState.NoPermission -> VoiceKeyAction.Settings
    }

/** Null if the field shows the query. */
internal val VoiceState?.field: VoiceField?
    get() = when (this) {
        // A recognised text is the query already.
        null, is VoiceState.Recognized -> null

        is VoiceState.Listening ->
            VoiceField(partial, R.string.search_voice_hint, active = true, pulsing = true)

        is VoiceState.Processing -> VoiceField(partial, R.string.search_voice_processing, active = true)

        is VoiceState.Failed -> VoiceField(
            transcript = "",
            placeholder = if (notUnderstood) {
                R.string.search_voice_not_understood
            } else {
                R.string.search_voice_failed
            },
        )

        VoiceState.NoPermission -> VoiceField("", R.string.search_voice_no_permission)
    }

/**
 * Drops presses on the voice key that were meant for what it did a moment ago.
 * [clock] gives monotonic milliseconds.
 */
internal class VoiceKeyPresses(clock: () -> Long) {
    private val afterStart = LateOkGuard(clock)
    private val afterResult = LateOkGuard(clock)
    private val afterSpeech = LateOkGuard(clock)

    /** To be told of every change of the state. */
    fun changed(from: VoiceState?, to: VoiceState) {
        // A second OK on the voice key must not end the listening at once.
        if (to is VoiceState.Listening && from !is VoiceState.Listening) afterStart.arm()
        // A "Done" pressed just too late must not record again.
        if (to is VoiceState.Recognized) afterResult.arm()
        // A second OK on "Done" must not cancel.
        if (to is VoiceState.Processing && from !is VoiceState.Processing) afterSpeech.arm()
    }

    /** What OK does in [state], or null if it came too soon. */
    fun actionFor(state: VoiceState?): VoiceKeyAction? {
        val action = state.keyAction
        val tooSoon = when (action) {
            VoiceKeyAction.Start -> afterResult.blocks()
            VoiceKeyAction.Cancel -> afterSpeech.blocks()
            VoiceKeyAction.Done -> afterStart.blocks()
            VoiceKeyAction.Retry, VoiceKeyAction.Settings -> false
        }
        return action.takeUnless { tooSoon }
    }
}
