package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.settings.AudioChannels
import io.github.glacier_jellyfin.androidtv.core.data.settings.HdAudioOutput

@Composable
internal fun audioRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    languageFocus: FocusRequester,
): List<SettingGroup> {
    val playback = state.profile.playback
    val server = state.server
    val unavailable = stringResource(R.string.settings_server_unavailable).takeIf { state.serverFailed }
    return listOf(
        SettingGroup(
            stringResource(R.string.settings_group_output),
            listOf(
                SettingRow.Choice(
                    stringResource(R.string.settings_audio_channels),
                    stringResource(R.string.settings_audio_channels_sub),
                    listOf(
                        stringResource(R.string.settings_auto),
                        stringResource(R.string.settings_audio_stereo),
                        "5.1",
                        "7.1",
                    ),
                    playback.audioChannels.ordinal,
                    onSelect = { i -> viewModel.updatePlayback { it.copy(audioChannels = AudioChannels.entries[i]) } },
                ),
                hdAudioRow(playback.hdAudio, viewModel),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_language),
            listOf(
                SettingRow.Value(
                    stringResource(R.string.settings_audio_lang),
                    unavailable ?: stringResource(R.string.settings_audio_lang_sub),
                    value = server?.audioLanguage?.let {
                        languageName(state, it)
                    } ?: stringResource(R.string.settings_audio_original),
                    onClick = { viewModel.openLanguages(LanguageTarget.Audio) },
                    enabled = server != null,
                    focus = languageFocus,
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_default_track),
                    unavailable ?: stringResource(R.string.settings_default_track_sub),
                    server?.playDefaultAudioTrack == true,
                    onToggle = {
                        viewModel.updateServer {
                            it.copy(
                                playDefaultAudioTrack = !it.playDefaultAudioTrack,
                            )
                        }
                    },
                    enabled = server != null,
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_remember_audio),
                    unavailable ?: stringResource(R.string.settings_remember_audio_sub),
                    server?.rememberAudio == true,
                    onToggle = { viewModel.updateServer { it.copy(rememberAudio = !it.rememberAudio) } },
                    enabled = server != null,
                ),
            ),
        ),
    )
}

/** Glacier packing the bursts is a choice only where HDMI takes IEC 61937; there it stands for Android. */
@Composable
private fun hdAudioRow(current: HdAudioOutput, viewModel: SettingsViewModel): SettingRow {
    val choices = HdAudioOutput.entries.filter { it != HdAudioOutput.Glacier || viewModel.iec61937Available }
    val shown = if (current in choices) current else HdAudioOutput.Android
    return SettingRow.Choice(
        stringResource(R.string.settings_hd_audio),
        stringResource(
            if (viewModel.iec61937Available) R.string.settings_hd_audio_sub else R.string.settings_hd_audio_sub_no_iec,
        ),
        choices.map {
            stringResource(
                when (it) {
                    HdAudioOutput.Glacier -> R.string.settings_hd_audio_glacier
                    HdAudioOutput.Android -> R.string.settings_hd_audio_android
                    HdAudioOutput.ServerEac3 -> R.string.settings_hd_audio_server
                },
            )
        },
        choices.indexOf(shown),
        onSelect = { i -> viewModel.updatePlayback { it.copy(hdAudio = choices[i]) } },
    )
}
