package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.geodata.GeoFailure
import io.github.glacier_jellyfin.androidtv.core.data.geodata.GeoPacks
import io.github.glacier_jellyfin.androidtv.core.data.media.LibraryKind
import io.github.glacier_jellyfin.androidtv.core.data.playback.SegmentAction
import io.github.glacier_jellyfin.androidtv.core.data.playback.SegmentKind
import io.github.glacier_jellyfin.androidtv.core.data.playback.UpNextMode
import io.github.glacier_jellyfin.androidtv.core.data.settings.DolbyVisionProfile7Choice
import io.github.glacier_jellyfin.androidtv.core.data.settings.FolderSettings
import io.github.glacier_jellyfin.androidtv.core.data.settings.MaxBitrate
import io.github.glacier_jellyfin.androidtv.core.data.settings.SeekStep
import io.github.glacier_jellyfin.androidtv.core.data.settings.SkipButtonHide
import io.github.glacier_jellyfin.androidtv.core.data.settings.StillWatchingLimit
import io.github.glacier_jellyfin.androidtv.core.data.settings.UpNextChoice
import io.github.glacier_jellyfin.androidtv.core.data.settings.UpNextCollapse
import io.github.glacier_jellyfin.androidtv.navigation.LocalLibraryKinds
import io.github.glacier_jellyfin.androidtv.ui.TvPlatform
import java.text.NumberFormat

@Composable
internal fun playbackRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    placeNamesFocus: FocusRequester,
    onPlaceNames: () -> Unit,
): List<SettingGroup> {
    val playback = state.profile.playback
    val context = LocalContext.current
    val platform = remember(context) { TvPlatform.of(context) }
    val upNextLabels = UpNextChoice.entries.map { choice ->
        when (val mode = choice.mode) {
            UpNextMode.Off -> stringResource(R.string.settings_off)
            UpNextMode.WithCredits -> stringResource(R.string.settings_up_next_credits)
            is UpNextMode.Before -> seconds(mode.ms)
        }
    }
    val segmentOptions = listOf(
        stringResource(R.string.settings_segment_none),
        stringResource(R.string.settings_segment_ask),
        stringResource(R.string.settings_segment_skip),
    )
    val segmentActions = listOf(SegmentAction.None, SegmentAction.Ask, SegmentAction.Skip)
    val policy = playback.segmentPolicy
    val segments = listOf(
        Triple(SegmentKind.Intro, R.string.settings_segment_intro, R.string.settings_segment_intro_sub),
        Triple(SegmentKind.Recap, R.string.settings_segment_recap, R.string.settings_segment_recap_sub),
        Triple(SegmentKind.Preview, R.string.settings_segment_preview, R.string.settings_segment_preview_sub),
        Triple(SegmentKind.Commercial, R.string.settings_segment_commercial, R.string.settings_segment_commercial_sub),
        Triple(SegmentKind.Outro, R.string.settings_segment_outro, R.string.settings_segment_outro_sub),
    ).map { (kind, label, sub) ->
        SettingRow.Choice(
            stringResource(label),
            stringResource(sub),
            segmentOptions,
            segmentActions.indexOf(policy.action(kind)),
            onSelect = { i ->
                viewModel.updatePlayback {
                    it.copy(
                        segments = policy.actions + (kind to segmentActions[i]),
                    )
                }
            },
        )
    } + SettingRow.Choice(
        stringResource(R.string.settings_skip_hide),
        stringResource(R.string.settings_skip_hide_sub),
        SkipButtonHide.entries.map {
            if (it == SkipButtonHide.Off) {
                stringResource(R.string.settings_off)
            } else {
                seconds(it.ms)
            }
        },
        playback.skipButtonHide.ordinal,
        onSelect = { i -> viewModel.updatePlayback { it.copy(skipButtonHide = SkipButtonHide.entries[i]) } },
    )

    return listOf(
        SettingGroup(
            stringResource(R.string.settings_group_general),
            listOf(
                SettingRow.Toggle(
                    stringResource(R.string.settings_theme_songs),
                    stringResource(R.string.settings_theme_songs_sub),
                    playback.themeSongs,
                    onToggle = { viewModel.updatePlayback { it.copy(themeSongs = !it.themeSongs) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_up_next),
                    stringResource(R.string.settings_up_next_sub),
                    upNextLabels,
                    playback.upNext.ordinal,
                    onSelect = { i -> viewModel.updatePlayback { it.copy(upNext = UpNextChoice.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_up_next_collapse),
                    stringResource(R.string.settings_up_next_collapse_sub),
                    UpNextCollapse.entries.map {
                        if (it == UpNextCollapse.Off) {
                            stringResource(R.string.settings_off)
                        } else {
                            seconds(it.ms)
                        }
                    },
                    playback.upNextCollapse.ordinal,
                    onSelect = { i ->
                        viewModel.updatePlayback {
                            it.copy(
                                upNextCollapse = UpNextCollapse.entries[i],
                            )
                        }
                    },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_still_watching),
                    stringResource(R.string.settings_still_watching_sub),
                    StillWatchingLimit.entries.map {
                        if (it == StillWatchingLimit.Off) {
                            stringResource(R.string.settings_off)
                        } else {
                            pluralStringResource(
                                R.plurals.settings_still_watching_limit,
                                it.episodes,
                                it.episodes,
                                it.minutes,
                            )
                        }
                    },
                    playback.stillWatching.ordinal,
                    onSelect = { i ->
                        viewModel.updatePlayback { it.copy(stillWatching = StillWatchingLimit.entries[i]) }
                    },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_trailer_auto),
                    stringResource(R.string.settings_trailer_auto_sub),
                    playback.trailerAutoNext,
                    onToggle = { viewModel.updatePlayback { it.copy(trailerAutoNext = !it.trailerAutoNext) } },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_match_frame_rate),
                    stringResource(
                        if (platform == TvPlatform.FireTv) {
                            R.string.settings_match_frame_rate_sub_fire_tv
                        } else {
                            R.string.settings_match_frame_rate_sub
                        },
                    ),
                    playback.matchFrameRate,
                    onToggle = { viewModel.updatePlayback { it.copy(matchFrameRate = !it.matchFrameRate) } },
                ),
            ) + listOfNotNull(
                // Only where the decoder takes profile 8 but not 7; otherwise there is nothing to choose.
                SettingRow.Choice(
                    stringResource(R.string.settings_dv_profile7),
                    stringResource(R.string.settings_dv_profile7_sub),
                    listOf("Dolby Vision", "HDR10"),
                    playback.dolbyVisionProfile7.ordinal,
                    onSelect = { i ->
                        viewModel.updatePlayback {
                            it.copy(
                                dolbyVisionProfile7 = DolbyVisionProfile7Choice.entries[i],
                            )
                        }
                    },
                ).takeIf { viewModel.choosesDolbyVisionProfile7 },
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_seeking),
            listOf(
                SettingRow.Choice(
                    stringResource(R.string.settings_seek_back),
                    stringResource(R.string.settings_seek_sub),
                    SeekStep.Back.map { seconds(it.ms) },
                    SeekStep.Back.indexOf(playback.seekBack),
                    onSelect = { i -> viewModel.updatePlayback { it.copy(seekBack = SeekStep.Back[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_seek_forward),
                    stringResource(R.string.settings_seek_sub),
                    SeekStep.Forward.map { seconds(it.ms) },
                    SeekStep.Forward.indexOf(playback.seekForward),
                    onSelect = { i -> viewModel.updatePlayback { it.copy(seekForward = SeekStep.Forward[i]) } },
                ),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_streaming),
            listOfNotNull(
                SettingRow.Choice(
                    stringResource(R.string.settings_bitrate),
                    stringResource(R.string.settings_bitrate_sub),
                    MaxBitrate.entries.map { bitrate ->
                        when (bitrate) {
                            MaxBitrate.Auto -> stringResource(R.string.settings_auto)
                            MaxBitrate.M1_5 -> stringResource(R.string.settings_bitrate_low)
                            else -> (bitrate.bitsPerSecond!! / 1_000_000).toString()
                        }
                    },
                    playback.maxBitrate.ordinal,
                    onSelect = { i -> viewModel.updatePlayback { it.copy(maxBitrate = MaxBitrate.entries[i]) } },
                ),
            ),
        ),
        SettingGroup(stringResource(R.string.settings_group_segments), segments),
    ) + listOfNotNull(
        // Only with a home video library, whose photos have slideshows.
        SettingGroup(
            stringResource(R.string.settings_group_slideshow),
            listOf(
                SettingRow.Choice(
                    stringResource(R.string.settings_slide_time),
                    stringResource(R.string.settings_slide_time_sub),
                    FolderSettings.SlideSeconds.map { stringResource(R.string.settings_slide_seconds, it) },
                    FolderSettings.SlideSeconds.indexOf(state.profile.folders.slideSeconds).coerceAtLeast(0),
                    onSelect = { i ->
                        viewModel.updateFolders {
                            it.copy(
                                slideSeconds = FolderSettings.SlideSeconds[i],
                            )
                        }
                    },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_blurred_background),
                    stringResource(R.string.settings_blurred_background_sub),
                    state.profile.folders.blurredBackground,
                    onToggle = { viewModel.updateFolders { it.copy(blurredBackground = !it.blurredBackground) } },
                ),
                placeNamesRow(state, placeNamesFocus, onPlaceNames),
            ),
        ).takeIf { LibraryKind.HomeVideos in LocalLibraryKinds.current },
    )
}

@Composable
private fun seconds(ms: Long): String = if (ms >= 60_000) {
    stringResource(R.string.settings_minute)
} else {
    stringResource(R.string.settings_seconds, (ms / 1000).toInt())
}

/** The "Place names" row: the chosen level at the end, the state under the label; OK opens the list of levels. */
@Composable
private fun placeNamesRow(
    state: SettingsUiState,
    focus: FocusRequester,
    onClick: () -> Unit,
): SettingRow {
    val locale = LocalConfiguration.current.locales[0]
    val level = state.placeLevel
    val value = when (level) {
        null -> stringResource(R.string.place_names_off)
        0 -> stringResource(R.string.place_names_all)
        else -> stringResource(R.string.place_names_value_from, NumberFormat.getIntegerInstance(locale).format(level))
    }
    val status = placeNamesStatus(level, state.placeState)
    val sub = when (status) {
        PlaceNamesStatus.Off -> stringResource(R.string.place_names_sub_off)

        PlaceNamesStatus.Builtin -> stringResource(R.string.place_names_sub_builtin)

        PlaceNamesStatus.Preparing -> stringResource(R.string.place_names_sub_preparing)

        is PlaceNamesStatus.Downloading -> stringResource(R.string.place_names_sub_downloading)

        is PlaceNamesStatus.Ready -> stringResource(
            R.string.place_names_sub_ready,
            stringResource(R.string.place_names_size, megabytesNumber(status.bytesOnDisk, locale)),
        )

        is PlaceNamesStatus.Failed -> stringResource(
            if (status.usingFallback) R.string.place_names_sub_failed_fallback else R.string.place_names_sub_failed,
            stringResource(
                when (status.reason) {
                    GeoFailure.Network -> R.string.place_names_fail_network
                    GeoFailure.Checksum -> R.string.place_names_fail_checksum
                    GeoFailure.Storage -> R.string.place_names_fail_storage
                    GeoFailure.Other -> R.string.place_names_fail_other
                },
            ),
        )
    }
    val downloading = status as? PlaceNamesStatus.Downloading
    val fraction = downloading?.fraction
    return SettingRow.Value(
        stringResource(R.string.place_names_title),
        sub,
        value,
        onClick = onClick,
        focus = focus,
        progress = fraction,
        progressStart = downloading?.takeIf { fraction != null }
            ?.let { stringResource(R.string.update_percent, it.percent) }.orEmpty(),
        progressEnd = downloading?.takeIf { fraction != null }?.let {
            stringResource(
                R.string.place_names_size,
                stringResource(
                    R.string.update_bar_size,
                    progressMegabytes(it.bytes, locale),
                    progressMegabytes(it.total, locale),
                ),
            )
        }.orEmpty(),
    )
}

/** The levels of the place names list with their sizes: "built in" for the bundled pack, else the download size. */
@Composable
internal fun placeNamesOptions(): List<PlaceNamesOption> {
    val locale = LocalConfiguration.current.locales[0]
    val integers = NumberFormat.getIntegerInstance(locale)
    return placeNamesChoices().map { level ->
        // The size of the pack of the UI language: the manager downloads only that one.
        val pack = level?.let { GeoPacks.packFor(it, locale.toLanguageTag()) }
        val raw = pack?.let { stringResource(R.string.place_names_size, megabytesNumber(it.rawSize, locale)) }.orEmpty()
        PlaceNamesOption(
            level = level,
            name = when (level) {
                null -> stringResource(R.string.place_names_off)
                0 -> stringResource(R.string.place_names_all)
                else -> stringResource(R.string.place_names_level, integers.format(level))
            },
            hint = when {
                pack == null -> ""
                level == GeoPacks.BUNDLED_LEVEL -> stringResource(R.string.place_names_builtin)
                else -> stringResource(R.string.place_names_size, megabytesNumber(pack.size, locale))
            },
            explanation = when (level) {
                null -> stringResource(R.string.place_names_expl_off)
                GeoPacks.BUNDLED_LEVEL -> stringResource(R.string.place_names_expl_bundled)
                0 -> stringResource(R.string.place_names_expl_all, raw)
                else -> stringResource(R.string.place_names_expl_finer, raw)
            },
        )
    }
}
