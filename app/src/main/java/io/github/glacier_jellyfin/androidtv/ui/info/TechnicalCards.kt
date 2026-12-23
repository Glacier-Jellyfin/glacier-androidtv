package io.github.glacier_jellyfin.androidtv.ui.info

import android.os.SystemClock
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.Languages
import io.github.glacier_jellyfin.androidtv.core.data.media.channelLayout
import io.github.glacier_jellyfin.androidtv.core.data.media.subtitleFormat
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSubtitle
import io.github.glacier_jellyfin.androidtv.core.data.playback.SourceAudio
import io.github.glacier_jellyfin.androidtv.core.data.playback.SourceFile
import io.github.glacier_jellyfin.androidtv.core.data.playback.SourceVideo
import io.github.glacier_jellyfin.androidtv.core.data.playback.SubtitleDelivery
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.ui.FactBadge
import io.github.glacier_jellyfin.androidtv.ui.osd.OsdSecondary
import io.github.glacier_jellyfin.androidtv.ui.osd.formatTime
import io.github.glacier_jellyfin.androidtv.ui.tracks.trackLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * The cards of the technical tab: picture and sound as this device plays them, the subtitle ([showSubtitles]), the TV
 * and the buffer. With [staticFallback] the video and audio cards tell what the server says of [file] while nothing plays.
 */
@Composable
internal fun TechnicalCards(
    decoders: DecoderInfo,
    audioLanguage: String?,
    subtitle: PlaybackSubtitle?,
    showSubtitles: Boolean,
    file: SourceFile?,
    staticFallback: Boolean,
    switch: StreamSwitch?,
    stats: StreamStats?,
    linkCheck: LinkCheck? = null,
) {
    val context = LocalContext.current
    val display = remember(context) { displayInfo(context) }
    // Wraps its content (see InfoPanelFrame): the cards are as tall as their rows need, the two of a row alike.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            VideoCard(
                decoders.video,
                stats,
                Modifier.weight(1f).fillMaxHeight(),
                source = file?.video.takeIf { staticFallback },
            )
            AudioCard(
                language = audioLanguage,
                decoder = decoders.audio,
                output = decoders.output,
                stats = stats,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                source = file?.audio?.firstOrNull().takeIf { staticFallback },
            )
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            if (showSubtitles) SubtitleCard(subtitle, Modifier.weight(1f).fillMaxHeight())
            DisplayCard(file?.video?.frameRate, stats, display, Modifier.weight(1f).fillMaxHeight())
        }
        BufferRow(stats, switch, linkCheck)
    }
}

/** What this device decodes of the picture, and with what; also Live TV's. */
@Composable
internal fun VideoCard(
    decoder: String?,
    stats: StreamStats?,
    modifier: Modifier,
    source: SourceVideo? = null,
) {
    val format = stats?.video
    InfoCard(
        label = stringResource(R.string.player_info_video),
        status = decoder?.let {
            if (isSoftwareDecoder(it)) {
                stringResource(R.string.player_info_software) to Tone.Plain
            } else {
                stringResource(R.string.player_info_hardware) to Tone.Ok
            }
        },
        headline = format?.let(::videoHeadline) ?: source?.let(::sourceVideoHeadline)?.ifEmpty { null },
        details = format?.let(::videoDetails)
            ?: source?.let { listOfNotNull(it.frameRate?.takeIf { fps -> fps > 0 }?.let(::fpsText), rangeText(it)) }
                ?.joinToString(" · ")?.ifEmpty { null },
        modifier = modifier,
    ) {
        decoder?.let { FactRow(stringResource(R.string.player_info_decoder), it, mono = true) }
        stats?.droppedFrames?.let { FactRow(stringResource(R.string.player_info_dropped), it.toString()) }
    }
}

/** The sound as this device plays it: decoded, or passed on to the TV or receiver; also Live TV's. */
@Composable
internal fun AudioCard(
    language: String?,
    decoder: String?,
    output: AudioOutput?,
    stats: StreamStats?,
    modifier: Modifier,
    source: SourceAudio? = null,
) {
    val locale = LocalConfiguration.current.locales[0]
    val format = stats?.audio
    InfoCard(
        label = stringResource(R.string.player_audio),
        status = output?.passthrough?.let { stringResource(R.string.player_info_passthrough) to Tone.Ok },
        headline = listOfNotNull(
            Languages.name(language, locale),
            format?.let(::audioHeadline) ?: source?.let(::sourceAudioText),
        ).joinToString(" · ").ifEmpty { null },
        details = format?.let(::audioDetails)?.ifEmpty { null }
            ?: source?.let(::sourceAudioDetails)?.ifEmpty { null },
        modifier = modifier,
    ) {
        output?.let {
            val text = it.passthrough?.let { codec -> stringResource(R.string.player_info_passthrough_to, codec) }
                ?: stringResource(R.string.player_info_decoded_to, channelLayout(it.channels).orEmpty())
            FactRow(stringResource(R.string.player_info_output), text)
        }
        decoder?.takeIf { output?.passthrough == null }?.let {
            FactRow(
                stringResource(R.string.player_info_decoder),
                it,
                mono = true,
            )
        }
    }
}

@Composable
private fun SubtitleCard(subtitle: PlaybackSubtitle?, modifier: Modifier) {
    InfoCard(
        label = stringResource(R.string.player_subtitles),
        status = subtitle?.let {
            if (it.delivery == SubtitleDelivery.BurnIn) {
                stringResource(R.string.player_info_sub_burned) to Tone.Warn
            } else {
                stringResource(R.string.player_info_sub_drawn) to Tone.Plain
            }
        },
        headline = subtitle?.let { trackLabel(it.track, subtitle = true) } ?: stringResource(R.string.track_off),
        details = subtitle?.let {
            listOfNotNull(
                subtitleFormat(it.track.codec),
                when (it.delivery) {
                    SubtitleDelivery.Embedded -> stringResource(R.string.player_info_sub_embedded)
                    SubtitleDelivery.External -> stringResource(R.string.player_info_sub_external)
                    SubtitleDelivery.BurnIn -> null
                },
            ).joinToString(" · ")
        },
        modifier = modifier,
    )
}

@Composable
private fun DisplayCard(
    fileFrameRate: Float?,
    stats: StreamStats?,
    display: DisplayInfo,
    modifier: Modifier,
) {
    val fps = stats?.video?.frameRate?.takeIf { it > 0 } ?: fileFrameRate
    val matches = fps?.let { frameRateMatches(display.refreshRate, it) }
    val accent = LocalAccent.current
    InfoCard(
        label = stringResource(R.string.player_info_tv),
        status = matches?.let {
            if (it) {
                stringResource(R.string.player_info_refresh_ok) to Tone.Ok
            } else {
                stringResource(R.string.player_info_refresh_off) to Tone.Warn
            }
        },
        headline = "${display.width}×${display.height} @ ${refreshText(display.refreshRate)}",
        details = fps?.let {
            stringResource(
                if (matches == false) R.string.player_info_refresh_hint else R.string.player_info_refresh_fine,
                fpsText(it),
                refreshText(display.refreshRate),
            )
        },
        modifier = modifier,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.player_info_hdr),
                style = GlacierText.body(17),
                color = GlacierColors.Mist,
                modifier = Modifier.width(150.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HdrFormat.entries.forEach { format ->
                    val on = format in display.hdr
                    FactBadge(
                        format.label,
                        border = if (on) accent.deep else GlacierColors.GlassBorder,
                        size = 15,
                        color = if (on) GlacierColors.Ice else GlacierColors.Mist.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

/** The width of the labels of the buffer row once it has a line of a stream change under it. */
private val BufferLabelWidth = 120.dp

/**
 * How much of the stream waits on this device, and how fast it comes in. While a hand over to another stream is pending
 * ([switch]) the bar shows both streams' share and lines tell of the change; without one the row stays compact, plus a line
 * for the next test of the link ([linkCheck]) while a lowered stream waits to go back.
 */
@Composable
internal fun BufferRow(
    stats: StreamStats?,
    switch: StreamSwitch? = null,
    linkCheck: LinkCheck? = null,
) {
    val handOver = stats?.handOver.takeIf { switch != null }
    val slots = switch != null
    val labelModifier = if (slots) Modifier.width(BufferLabelWidth) else Modifier
    val maxSeconds = stats?.maxBufferSeconds ?: DEFAULT_MAX_BUFFER_SECONDS
    val accent = LocalAccent.current
    InfoSurface(Modifier.fillMaxWidth(), padding = 20) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(stringResource(R.string.player_info_buffer), labelModifier)
                val seconds = if (handOver != null) {
                    (minOf(handOver.bufferedMs, handOver.pointInMs) + handOver.nextLoadedMs) / 1000
                } else {
                    stats?.bufferSeconds ?: 0
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (handOver != null && switch != null) {
                        SplitInfoBar(
                            bufferSplit(
                                handOver.bufferedMs,
                                handOver.pointInMs,
                                handOver.nextLoadedMs,
                                maxSeconds * 1000L,
                            ),
                            accent.main,
                            accent.main.copy(alpha = 0.4f),
                            thickness = 8,
                        )
                    } else {
                        InfoBar(seconds.toFloat() / maxSeconds, accent.main, thickness = 8)
                    }
                }
                Text(
                    stringResource(R.string.player_info_seconds, seconds.toInt()),
                    style = GlacierText.body(18, FontWeight.SemiBold),
                    color = GlacierColors.Ice,
                    softWrap = false,
                )
                stats?.bandwidth?.let(::bitrateText)?.let {
                    Text(
                        stringResource(R.string.player_info_bandwidth, it),
                        style = GlacierText.body(18),
                        color = OsdSecondary,
                        softWrap = false,
                    )
                }
            }
            if (switch != null) {
                if (handOver != null) {
                    val until = stringResource(
                        R.string.player_info_buffer_until,
                        switch.from.labelText(),
                        formatTime(switch.atMs + handOver.postponedMs),
                    )
                    val loaded = stringResource(
                        R.string.player_info_buffer_loaded,
                        switch.to.labelText(),
                        handOver.nextLoadedMs / 1000,
                    )
                    // Under the bar, in the column of the bar.
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        Spacer(labelModifier)
                        Text(
                            "$until │ $loaded",
                            style = GlacierText.body(16),
                            color = OsdSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                val from = switch.from.labelText()
                val to = switch.to.labelText()
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    // The label sits on the baseline of the headline.
                    SectionLabel(stringResource(R.string.player_info_switch), labelModifier.alignByBaseline())
                    Column(Modifier.alignByBaseline(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val headline = if (handOver != null && handOver.postponedMs > 0) {
                            stringResource(R.string.player_info_switch_waiting, from, to)
                        } else {
                            stringResource(
                                R.string.player_info_switch_in,
                                from,
                                to,
                                ((handOver?.pointInMs ?: 0L) / 1000).toInt(),
                            )
                        }
                        Text(
                            headline,
                            style = GlacierText.body(18, FontWeight.SemiBold),
                            color = GlacierColors.Ice,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            switch.reason.text(),
                            style = GlacierText.body(16),
                            color = OsdSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (switch == null && linkCheck != null) {
                // Counts down on its own clock: the stats tick once a second, but equal stats do not recompose.
                val now by produceState(SystemClock.elapsedRealtime()) {
                    while (isActive) {
                        value = SystemClock.elapsedRealtime()
                        delay(1_000)
                    }
                }
                val seconds = ((linkCheck.atMs - now + 999) / 1000).coerceAtLeast(0).toInt()
                Text(
                    if (linkCheck.running || seconds == 0) {
                        stringResource(R.string.player_info_link_checking)
                    } else {
                        stringResource(R.string.player_info_link_check_in, seconds)
                    },
                    style = GlacierText.body(16),
                    color = OsdSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StreamLabel.labelText(): String = when (this) {
    StreamLabel.File -> stringResource(R.string.player_info_label_file)
    StreamLabel.Converted -> stringResource(R.string.player_info_label_converted)
    is StreamLabel.Picture -> pictureText(height)
}

/** Why the stream changed, with the numbers behind it where the cause has them. */
@Composable
private fun SwitchReason.text(): String {
    val locale = LocalConfiguration.current.locales[0]
    val numbers = mbit(locale)
    return when (cause) {
        SwitchCause.LinkSlow ->
            if (numbers != null) {
                stringResource(R.string.player_info_reason_link_numbers, numbers.first, numbers.second)
            } else {
                stringResource(R.string.player_info_reason_link)
            }

        SwitchCause.Draining -> stringResource(R.string.player_info_reason_draining)

        SwitchCause.Stalls -> stringResource(R.string.player_info_reason_stalls)

        SwitchCause.Throughput ->
            if (numbers != null) {
                stringResource(
                    R.string.player_info_reason_throughput_numbers,
                    numbers.first,
                    numbers.second,
                )
            } else {
                stringResource(R.string.player_info_reason_throughput)
            }

        SwitchCause.LinkRecovered -> stringResource(R.string.player_info_reason_recovered)
    }
}
