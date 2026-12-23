package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import io.github.glacier_jellyfin.androidtv.core.designsystem.ActionButton

@Composable
internal fun SettingCard(row: SettingRow) {
    when (row) {
        is SettingRow.Toggle -> OptionCard(row.label, row.sub, row.enabled, trailing = {
            ToggleSwitch(
                row.checked,
                row.onToggle,
                row.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
                row.enabled,
            )
        })

        is SettingRow.Choice -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            below = {
                ChoicePills(
                    row.options,
                    { it == row.selected },
                    row.onSelect,
                    row.enabled,
                    dots = row.dots,
                    fonts = row.fonts,
                )
            },
        )

        is SettingRow.MultiChoice -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            below = { ChoicePills(row.options, { it in row.selected }, row.onToggle, row.enabled, check = true) },
        )

        is SettingRow.Swatches -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            below = { SwatchPicker(row.swatches, row.selected, row.onSelect) },
        )

        is SettingRow.Update -> UpdateCard(row)

        is SettingRow.Value -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            trailing = {
                ValueButton(
                    row.value,
                    onClick = row.onClick,
                    enabled = row.enabled,
                    modifier = row.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
                )
            },
            below = row.progress?.let { progress -> { UpdateProgress(progress, row.progressStart, row.progressEnd) } },
        )

        is SettingRow.Info -> InfoCard(row.label, row.sub, row.value)

        is SettingRow.Movable -> MovableCard(row.label, row.sub, row.checked, row.onToggle, row.moving, row.onMoving, row.onMove, row.dimmed, row.onConfigure, row.configureValue, row.configureFocus)

        is SettingRow.Action -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.secondButton?.let { label ->
                        ActionButton(
                            onClick = row.onSecondClick,
                            label = label,
                            enabled = row.enabled,
                            modifier = row.secondFocus?.let { Modifier.focusRequester(it) } ?: Modifier,
                        )
                    }
                    ActionButton(
                        onClick = row.onClick,
                        label = row.button,
                        primary = row.primary,
                        enabled = row.enabled,
                        modifier = row.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
                    )
                }
            },
        )
    }
}

@Composable
private fun UpdateCard(row: SettingRow.Update) {
    OptionCard(
        row.label,
        row.sub,
        row.enabled,
        trailing = {
            ActionButton(
                onClick = row.onClick,
                label = row.value,
                primary = row.primary,
                enabled = row.enabled,
                modifier = row.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
            )
        },
        below = row.progress?.let { progress -> { UpdateProgress(progress, row.progressStart, row.progressEnd) } },
    )
}
