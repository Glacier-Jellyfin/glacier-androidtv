package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleBackground
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleColor
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleEdge
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleFont
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleMode
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitlePosition
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleSize
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleStyleMode
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleWeight
import io.github.glacier_jellyfin.androidtv.core.jellyfin.playback.SubtitleBurnIn
import io.github.glacier_jellyfin.androidtv.player.subtitleTypeface

@Composable
internal fun subtitleRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    languageFocus: FocusRequester,
): List<SettingGroup> {
    val style = state.profile.subtitleStyle
    val context = LocalContext.current
    val fonts = remember {
        SubtitleFont.entries.map {
            FontFamily(
                subtitleTypeface(context, it, SubtitleWeight.Regular),
            )
        }
    }
    val server = state.server
    val unavailable = stringResource(R.string.settings_server_unavailable).takeIf { state.serverFailed }
    val modes = listOf(
        Triple(SubtitleMode.Default, R.string.settings_sub_mode_default, R.string.settings_sub_mode_default_sub),
        Triple(SubtitleMode.Smart, R.string.settings_sub_mode_smart, R.string.settings_sub_mode_smart_sub),
        Triple(SubtitleMode.OnlyForced, R.string.settings_sub_mode_forced, R.string.settings_sub_mode_forced_sub),
        Triple(SubtitleMode.Always, R.string.settings_sub_mode_always, R.string.settings_sub_mode_always_sub),
        Triple(SubtitleMode.None, R.string.settings_sub_mode_none, R.string.settings_sub_mode_none_sub),
    )
    val mode = modes.firstOrNull { it.first == (server?.subtitleMode ?: SubtitleMode.Smart) } ?: modes[1]
    val burnIn = state.profile.playback.subtitleBurnIn
    return listOf(
        SettingGroup(
            stringResource(R.string.settings_group_selection),
            listOf(
                SettingRow.Value(
                    stringResource(R.string.settings_sub_lang),
                    unavailable ?: stringResource(R.string.settings_sub_lang_sub),
                    value = server?.subtitleLanguage?.let {
                        languageName(state, it)
                    } ?: stringResource(R.string.settings_lang_none),
                    onClick = { viewModel.openLanguages(LanguageTarget.Subtitles) },
                    enabled = server != null,
                    focus = languageFocus,
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_mode),
                    unavailable ?: stringResource(mode.third),
                    modes.map { stringResource(it.second) },
                    modes.indexOf(mode),
                    onSelect = { i -> viewModel.updateServer { it.copy(subtitleMode = modes[i].first) } },
                    enabled = server != null,
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_burn),
                    stringResource(R.string.settings_burn_sub),
                    listOf(
                        stringResource(R.string.settings_auto),
                        stringResource(R.string.settings_burn_picture),
                        stringResource(R.string.settings_burn_complex),
                        stringResource(R.string.settings_burn_always),
                    ),
                    burnIn.ordinal,
                    onSelect = { i ->
                        viewModel.updatePlayback {
                            it.copy(
                                subtitleBurnIn = SubtitleBurnIn.entries[i],
                            )
                        }
                    },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_remember_subs),
                    unavailable ?: stringResource(R.string.settings_remember_subs_sub),
                    server?.rememberSubtitles == true,
                    onToggle = { viewModel.updateServer { it.copy(rememberSubtitles = !it.rememberSubtitles) } },
                    enabled = server != null,
                ),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_style),
            listOf(
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_style),
                    stringResource(
                        when (style.mode) {
                            SubtitleStyleMode.Auto -> R.string.settings_sub_style_auto_sub
                            SubtitleStyleMode.Custom -> R.string.settings_sub_style_custom_sub
                            SubtitleStyleMode.Native -> R.string.settings_sub_style_native_sub
                        },
                    ),
                    listOf(
                        stringResource(R.string.settings_auto),
                        stringResource(R.string.settings_sub_style_custom),
                        stringResource(R.string.settings_sub_style_native),
                    ),
                    style.mode.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(mode = SubtitleStyleMode.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_size),
                    stringResource(R.string.settings_sub_size_sub),
                    listOf(
                        R.string.settings_sub_size_xs,
                        R.string.settings_sub_size_s,
                        R.string.settings_sub_size_m,
                        R.string.settings_sub_size_l,
                        R.string.settings_sub_size_xl,
                    ).map { stringResource(it) },
                    style.size.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(size = SubtitleSize.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_weight),
                    stringResource(R.string.settings_sub_weight_sub),
                    listOf(
                        R.string.settings_sub_weight_regular,
                        R.string.settings_sub_weight_medium,
                        R.string.settings_sub_weight_semibold,
                        R.string.settings_sub_weight_bold,
                    ).map { stringResource(it) },
                    style.weight.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(weight = SubtitleWeight.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_font),
                    stringResource(R.string.settings_sub_font_sub),
                    listOf(
                        R.string.settings_sub_font_default,
                        R.string.settings_sub_font_sans,
                        R.string.settings_sub_font_condensed,
                        R.string.settings_sub_font_serif,
                        R.string.settings_sub_font_mono,
                        R.string.settings_sub_font_serif_mono,
                        R.string.settings_sub_font_casual,
                        R.string.settings_sub_font_cursive,
                        R.string.settings_sub_font_smallcaps,
                    ).map { stringResource(it) },
                    style.font.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(font = SubtitleFont.entries[i]) } },
                    fonts = fonts,
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_color),
                    "#%06X".format(style.color.argb and 0xFFFFFF),
                    listOf(
                        R.string.settings_sub_color_white,
                        R.string.settings_sub_color_grey,
                        R.string.settings_sub_color_yellow,
                        R.string.settings_sub_color_amber,
                        R.string.settings_sub_color_green,
                        R.string.settings_sub_color_cyan,
                        R.string.settings_sub_color_ice,
                        R.string.settings_sub_color_pink,
                    ).map { stringResource(it) },
                    style.color.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(color = SubtitleColor.entries[i]) } },
                    dots = SubtitleColor.entries.map { Color(it.argb) },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_background),
                    stringResource(R.string.settings_sub_background_sub),
                    listOf(
                        R.string.settings_sub_background_none,
                        R.string.settings_sub_background_translucent,
                        R.string.settings_sub_background_solid,
                    ).map { stringResource(it) },
                    style.background.ordinal,
                    onSelect = { i ->
                        viewModel.updateSubtitleStyle {
                            it.copy(
                                background = SubtitleBackground.entries[i],
                            )
                        }
                    },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_edge),
                    stringResource(R.string.settings_sub_edge_sub),
                    listOf(
                        R.string.settings_sub_edge_none,
                        R.string.settings_sub_edge_raised,
                        R.string.settings_sub_edge_depressed,
                        R.string.settings_sub_edge_outline,
                        R.string.settings_sub_edge_shadow,
                    ).map { stringResource(it) },
                    style.edge.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(edge = SubtitleEdge.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_position),
                    stringResource(R.string.settings_sub_position_sub),
                    SubtitlePosition.entries.map {
                        stringResource(
                            R.string.settings_sub_line,
                            if (it.line < 0) "−${-it.line}" else it.line.toString(),
                        )
                    },
                    style.position.ordinal,
                    onSelect = { i ->
                        viewModel.updateSubtitleStyle {
                            it.copy(position = SubtitlePosition.entries[i])
                        }
                    },
                ),
            ),
        ),
    )
}
