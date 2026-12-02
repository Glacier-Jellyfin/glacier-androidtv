package io.github.glacier_jellyfin.androidtv.core.designsystem

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Invisible text field that brings up Android's own keyboard (voice input,
 * paste, other layouts). Set [open] to true to show it. [onClose] fires with
 * `done = true` when the user confirms, and with `done = false` when a remote
 * key arrives after the keyboard was dismissed with Back, so the caller can
 * move focus back to its own controls.
 */
@Composable
fun SystemTextInput(
    text: String,
    onTextChange: (String) -> Unit,
    open: Boolean,
    onClose: (done: Boolean) -> Unit,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val state = rememberTextFieldState(text)
    val currentText by rememberUpdatedState(text)
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    // Last value this field reported outward; its echo coming back as `text` must never overwrite newer typing.
    val lastReported = remember { arrayOf(text) }
    // Outside -> inside: the caller changed the text (other field, reset, own keypad).
    LaunchedEffect(text) {
        if (text != lastReported[0] && text != state.text.toString()) {
            lastReported[0] = text
            state.setTextAndPlaceCursorAtEnd(text)
        }
    }
    // Inside -> outside: every edit made through the system keyboard.
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { edited ->
            if (edited != currentText) {
                lastReported[0] = edited
                currentOnTextChange(edited)
            }
        }
    }
    val options = KeyboardOptions(
        keyboardType = if (password) KeyboardType.Password else keyboardType,
        imeAction = ImeAction.Done,
        autoCorrectEnabled = false,
    )
    val onDone = KeyboardActionHandler {
        keyboard?.hide()
        onClose(true)
    }
    val fieldModifier = Modifier
        .size(1.dp)
        .alpha(0f)
        // Only reachable while open: D-pad focus landing on it would bring up the keyboard.
        .focusProperties { canFocus = open }
        .focusRequester(focus)
        // While Android's keyboard is up it consumes remote keys itself. A
        // D-pad, OK or Back key arriving here means it was dismissed (on
        // TV its window reports no IME insets), so hand focus back.
        .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key in ReturnKeys) {
                onClose(false)
                true
            } else {
                false
            }
        }
    if (password) {
        BasicSecureTextField(
            state = state,
            textObfuscationMode = TextObfuscationMode.Hidden,
            keyboardOptions = options,
            onKeyboardAction = onDone,
            modifier = fieldModifier,
        )
    } else {
        BasicTextField(
            state = state,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = options,
            onKeyboardAction = onDone,
            modifier = fieldModifier,
        )
    }
    // Leaving the screen with the keyboard up must not leave it attached to a window that is gone.
    val isOpen by rememberUpdatedState(open)
    DisposableEffect(Unit) {
        onDispose { if (isOpen) keyboard?.hide() }
    }
    LaunchedEffect(open) {
        if (open) {
            focus.requestFocus()
            // The keyboard only attaches to a focused field; wait until focus has landed.
            withFrameNanos { }
            keyboard?.show()
        }
    }
}

private val ReturnKeys = setOf(
    Key.DirectionUp,
    Key.DirectionDown,
    Key.DirectionLeft,
    Key.DirectionRight,
    Key.DirectionCenter,
    Key.Enter,
    Key.Back,
)
