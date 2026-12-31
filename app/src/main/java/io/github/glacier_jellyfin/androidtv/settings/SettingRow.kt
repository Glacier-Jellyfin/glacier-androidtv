package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import io.github.glacier_jellyfin.androidtv.core.data.settings.Choice

/** One card of the settings list; built per category by [rows]. */
internal sealed interface SettingRow {
    val label: String
    val sub: String
    val enabled: Boolean

    /** Identifies the card in the list; stays the same while its texts change. */
    val key: String get() = label

    data class Toggle(
        override val label: String,
        override val sub: String,
        val checked: Boolean,
        val onToggle: () -> Unit,
        override val enabled: Boolean = true,
        val focus: FocusRequester? = null,
    ) : SettingRow

    data class Choice(
        override val label: String,
        override val sub: String,
        val options: List<String>,
        val selected: Int,
        val onSelect: (Int) -> Unit,
        override val enabled: Boolean = true,
        val dots: List<Color>? = null,
        val fonts: List<FontFamily>? = null,
    ) : SettingRow

    /** Options switched on and off each, any number of them. */
    data class MultiChoice(
        override val label: String,
        override val sub: String,
        val options: List<String>,
        val selected: Set<Int>,
        val onToggle: (Int) -> Unit,
        override val enabled: Boolean = true,
    ) : SettingRow

    data class Swatches(
        override val label: String,
        override val sub: String,
        val swatches: List<Swatch>,
        val selected: Int,
        val onSelect: (Int) -> Unit,
        override val enabled: Boolean = true,
    ) : SettingRow

    /** The current value at the end of the card, opening a list to pick another, e.g. a language. */
    data class Value(
        override val label: String,
        override val sub: String,
        val value: String,
        val onClick: () -> Unit,
        override val enabled: Boolean = true,
        val focus: FocusRequester? = null,
        /** 0..1 while a download runs: a bar below the card, like the update's. */
        val progress: Float? = null,
        val progressStart: String = "",
        val progressEnd: String = "",
    ) : SettingRow

    /** A home row: switched on and off, and moved up and down after OK on its move button. */
    data class Movable(
        override val label: String,
        override val sub: String,
        val checked: Boolean,
        val onToggle: () -> Unit,
        val moving: Boolean,
        val onMoving: (Boolean) -> Unit,
        val onMove: (Int) -> Unit,
        /** Another row is lifted: this one steps back. */
        val dimmed: Boolean,
        override val key: String,
        /** A gear before the switch, e.g. for the cards of "My media". */
        val onConfigure: (() -> Unit)? = null,
        val configureValue: String = "",
        val configureFocus: FocusRequester? = null,
    ) : SettingRow {
        override val enabled: Boolean get() = true
    }

    /** A read-only fact, its value as plain text. */
    data class Info(
        override val label: String,
        override val sub: String,
        val value: String,
    ) : SettingRow {
        override val enabled: Boolean get() = true
    }

    /** Something to do, e.g. sign out: a button like the ones on the rest of the app. */
    data class Action(
        override val label: String,
        override val sub: String,
        val button: String,
        val onClick: () -> Unit,
        override val enabled: Boolean = true,
        val focus: FocusRequester? = null,
        val primary: Boolean = false,
        /** A second button before [button], like Remove next to Change. */
        val secondButton: String? = null,
        val onSecondClick: () -> Unit = {},
        val secondFocus: FocusRequester? = null,
    ) : SettingRow

    /** The app update: its state, an action, a progress bar while downloading and the notes of a new version. */
    data class Update(
        override val label: String,
        override val sub: String,
        val value: String,
        val primary: Boolean,
        val onClick: () -> Unit,
        /** 0..1 while downloading. */
        val progress: Float? = null,
        val progressStart: String = "",
        val progressEnd: String = "",
        override val enabled: Boolean = true,
        val focus: FocusRequester? = null,
    ) : SettingRow {
        override val key: String get() = "update"
    }
}

internal data class SettingGroup(
    val title: String,
    val rows: List<SettingRow>,
    /** A line of plain text below the cards. */
    val hint: String? = null,
)
