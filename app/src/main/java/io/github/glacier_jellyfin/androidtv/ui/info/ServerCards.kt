package io.github.glacier_jellyfin.androidtv.ui.info

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.Languages
import io.github.glacier_jellyfin.androidtv.core.data.media.Track
import io.github.glacier_jellyfin.androidtv.core.data.media.subtitleFormat
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackMethod
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSubtitle
import io.github.glacier_jellyfin.androidtv.core.data.playback.SourceFile
import io.github.glacier_jellyfin.androidtv.core.data.playback.SubtitleDelivery
import io.github.glacier_jellyfin.androidtv.core.data.playback.TranscodeStatus
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** How the server delivers: the way, the file against the stream, and the transcoder's work when it converts. */
@Composable
internal fun ServerCards(
    method: PlaybackMethod,
    file: SourceFile?,
    audioIndex: Int?,
    audioTracks: List<Track>,
    subtitle: PlaybackSubtitle?,
    stats: StreamStats?,
    transcodeStatus: suspend () -> TranscodeStatus?,
) {
    val direct = method == PlaybackMethod.DirectPlay
    val status by produceState<TranscodeStatus?>(null, method) {
        if (direct) return@produceState
        while (isActive) {
            value = transcodeStatus()
            delay(2_000)
        }
    }
    val reasons = file?.transcodeReasons?.ifEmpty { null } ?: status?.reasons.orEmpty()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        DeliveryHeader(method, reasons)
        if (file != null) {
            StreamTable(
                file = file,
                audioIndex = audioIndex,
                audioTracks = audioTracks,
                subtitle = subtitle,
                stats = stats,
                status = status,
                direct = direct,
            )
        }
        status?.let { TranscodeCard(it, file?.video?.frameRate) }
    }
}

/** How the server delivers, and why it converts when it does. */
@Composable
internal fun DeliveryHeader(method: PlaybackMethod, reasons: List<String>) {
    val direct = method == PlaybackMethod.DirectPlay
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StatusPill(
            stringResource(
                when (method) {
                    PlaybackMethod.DirectPlay -> R.string.player_direct_play
                    PlaybackMethod.DirectStream -> R.string.player_direct_stream
                    PlaybackMethod.Transcode -> R.string.player_transcode
                },
            ),
            if (direct) Tone.Ok else Tone.Warn,
            large = true,
            modifier = Modifier.padding(end = 14.dp).align(Alignment.CenterVertically),
        )
        if (!direct && reasons.isNotEmpty()) {
            SectionLabel(
                stringResource(R.string.player_info_why),
                Modifier.align(Alignment.CenterVertically).padding(end = 4.dp),
            )
            reasons.forEach { StatusPill(reasonText(it), Tone.Plain, Modifier.align(Alignment.CenterVertically)) }
        }
    }
}

/** The file on the server against the stream to this device; also Live TV's. */
@OptIn(UnstableApi::class)
@Composable
internal fun StreamTable(
    file: SourceFile,
    audioIndex: Int?,
    audioTracks: List<Track>,
    subtitle: PlaybackSubtitle?,
    stats: StreamStats?,
    status: TranscodeStatus?,
    direct: Boolean,
) {
    val locale = LocalConfiguration.current.locales[0]
    val video = file.video
    val audio = file.audio.firstOrNull { it.index == audioIndex }
    val copied = stringResource(R.string.player_info_copied)
    val converted = stringResource(R.string.player_info_converted)
    val directLabel = stringResource(R.string.player_info_direct)
    val unchanged = stringResource(R.string.player_info_unchanged)

    val rows = buildList {
        add(
            StreamRow(
                stringResource(R.string.player_info_container),
                listOfNotNull(file.container?.uppercase(), file.sizeBytes?.let(::sizeText)).joinToString(" · "),
                if (direct) directLabel else stringResource(R.string.player_info_remuxed),
                if (direct) Tone.Ok else Tone.Plain,
                if (direct) stringResource(R.string.player_info_as_is) else file.streamContainer,
            ),
        )
        if (video != null) {
            val videoCopied = status?.videoDirect
                ?: (serverCodecFamily(video.codec) == mimeCodecFamily(stats?.video?.sampleMimeType))
            add(
                StreamRow(
                    stringResource(R.string.player_info_video),
                    listOfNotNull(sourceVideoHeadline(video), rangeText(video)).joinToString(" · "),
                    if (direct) {
                        directLabel
                    } else if (videoCopied) {
                        copied
                    } else {
                        converted
                    },
                    if (direct || videoCopied) Tone.Ok else Tone.Warn,
                    when {
                        direct -> null

                        videoCopied -> unchanged

                        else -> stats?.video?.let {
                            listOfNotNull(videoHeadline(it), bitrateText(it.bitrate)).joinToString(" · ")
                        }
                    },
                ),
            )
        }
        if (audio != null) {
            val audioCopied = status?.audioDirect
                ?: (serverCodecFamily(audio.codec) == mimeCodecFamily(stats?.audio?.sampleMimeType))
            val language = audioTracks.firstOrNull { it.index == audio.index }?.language
            add(
                StreamRow(
                    stringResource(R.string.player_audio),
                    listOfNotNull(sourceAudioText(audio), Languages.name(language, locale)).joinToString(" · "),
                    if (direct) {
                        directLabel
                    } else if (audioCopied) {
                        copied
                    } else {
                        converted
                    },
                    if (direct || audioCopied) Tone.Ok else Tone.Warn,
                    when {
                        direct -> null

                        audioCopied -> unchanged

                        else -> stats?.audio?.let {
                            listOfNotNull(audioHeadline(it), bitrateText(it.bitrate)).joinToString(" · ")
                        }
                    },
                ),
            )
        }
        if (subtitle != null) add(subtitleRow(subtitle, direct))
        file.bitrate?.let(::bitrateText)?.let { source ->
            val streamBitrate = stats?.video?.bitrate?.takeIf { !direct && it > 0 }
            add(
                StreamRow(
                    stringResource(R.string.player_info_bitrate),
                    source,
                    null,
                    Tone.Plain,
                    streamBitrate?.let(::bitrateText),
                ),
            )
        }
    }

    StreamRowsTable(rows, direct)
}

/** "File on the server" against "Stream to this device", one row per stream. */
@Composable
internal fun StreamRowsTable(rows: List<StreamRow>, direct: Boolean) {
    val shape = RoundedCornerShape(GlacierShapes.RadiusMd)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, GlacierColors.GlassBorder, shape)) {
        Row(Modifier.fillMaxWidth().background(GlacierColors.GlassFill2).padding(vertical = 12.dp)) {
            TableCell(Modifier.width(STREAM_LABEL_WIDTH.dp)) {}
            TableCell(Modifier.weight(1f)) { SectionLabel(stringResource(R.string.player_info_on_server)) }
            TableCell(Modifier.width(STREAM_MID_WIDTH.dp)) {}
            TableCell(Modifier.weight(1f)) { SectionLabel(stringResource(R.string.player_info_to_device)) }
        }
        rows.forEach { row ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(GlacierColors.GlassBorder))
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                TableCell(Modifier.width(STREAM_LABEL_WIDTH.dp)) {
                    Text(row.label, style = GlacierText.body(18), color = GlacierColors.Mist, maxLines = 1)
                }
                TableCell(Modifier.weight(1f)) {
                    Text(
                        row.source,
                        style = GlacierText.body(18),
                        color = GlacierColors.Ice,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TableCell(Modifier.width(STREAM_MID_WIDTH.dp)) {
                    row.change?.let { StatusPill(it, row.tone) }
                }
                TableCell(Modifier.weight(1f)) {
                    Text(
                        row.stream ?: if (direct) "" else "–",
                        style = GlacierText.body(18),
                        color = if (row.stream != null) GlacierColors.Ice else GlacierColors.Mist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private const val STREAM_LABEL_WIDTH = 170

private const val STREAM_MID_WIDTH = 190

internal data class StreamRow(
    val label: String,
    val source: String,
    val change: String?,
    val tone: Tone,
    val stream: String?,
)

@Composable
private fun subtitleRow(subtitle: PlaybackSubtitle, direct: Boolean): StreamRow {
    val locale = LocalConfiguration.current.locales[0]
    val source = listOfNotNull(
        subtitleFormat(subtitle.track.codec),
        Languages.name(subtitle.track.language, locale),
    ).joinToString(" · ")
    val (change, tone, stream) = when (subtitle.delivery) {
        SubtitleDelivery.BurnIn -> Triple(R.string.player_info_burned, Tone.Warn, R.string.player_info_sub_burned)

        SubtitleDelivery.External -> Triple(R.string.player_info_sent, Tone.Ok, R.string.player_info_sub_external)

        SubtitleDelivery.Embedded -> Triple(
            if (direct) R.string.player_info_direct else R.string.player_info_copied,
            Tone.Ok,
            R.string.player_info_sub_drawn,
        )
    }
    return StreamRow(
        stringResource(R.string.player_subtitles),
        source,
        stringResource(change),
        tone,
        stringResource(stream).takeIf { !direct },
    )
}

@Composable
internal fun TranscodeCard(status: TranscodeStatus, sourceFrameRate: Float?) {
    val sourceFps = sourceFrameRate?.takeIf { it > 0 }
    InfoSurface(Modifier.fillMaxWidth(), padding = 22) {
        Row(horizontalArrangement = Arrangement.spacedBy(56.dp), verticalAlignment = Alignment.CenterVertically) {
            status.framerate?.let { fps ->
                val speed = sourceFps?.let { String.format(java.util.Locale.ROOT, "%.1f×", fps / it) } ?: fpsText(fps)
                Stat(speed, stringResource(R.string.player_info_speed))
            }
            Stat(
                status.hardware ?: stringResource(R.string.player_info_software),
                stringResource(R.string.player_info_acceleration),
            )
            status.completion?.let { completion ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(stringResource(R.string.player_info_progress, completion.roundToInt()))
                    InfoBar((completion / 100).toFloat(), InfoWarn, thickness = 8)
                }
            }
        }
    }
}

@Composable
internal fun Stat(value: String, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            value,
            style = GlacierText.body(30, FontWeight.Bold),
            color = GlacierColors.Ice,
            maxLines = 1,
            softWrap = false,
        )
        Text(label, style = GlacierText.body(15), color = GlacierColors.Mist, maxLines = 1, softWrap = false)
    }
}

/** The server's transcode reasons in words; unknown ones keep the server's name. */
@Composable
internal fun reasonText(reason: String): String = when (reason) {
    "ContainerNotSupported" -> R.string.reason_container
    "VideoCodecNotSupported" -> R.string.reason_video_codec
    "AudioCodecNotSupported" -> R.string.reason_audio_codec
    "SubtitleCodecNotSupported" -> R.string.reason_subtitle_codec
    "AudioIsExternal" -> R.string.reason_audio_external
    "SecondaryAudioNotSupported" -> R.string.reason_secondary_audio
    "VideoProfileNotSupported" -> R.string.reason_video_profile
    "VideoLevelNotSupported" -> R.string.reason_video_level
    "VideoResolutionNotSupported" -> R.string.reason_resolution
    "VideoBitDepthNotSupported" -> R.string.reason_bit_depth
    "VideoFramerateNotSupported" -> R.string.reason_framerate
    "RefFramesNotSupported" -> R.string.reason_ref_frames
    "AnamorphicVideoNotSupported" -> R.string.reason_anamorphic
    "InterlacedVideoNotSupported" -> R.string.reason_interlaced
    "AudioChannelsNotSupported" -> R.string.reason_audio_channels
    "AudioProfileNotSupported" -> R.string.reason_audio_profile
    "AudioSampleRateNotSupported" -> R.string.reason_sample_rate
    "AudioBitDepthNotSupported" -> R.string.reason_audio_bit_depth
    "ContainerBitrateExceedsLimit" -> R.string.reason_bitrate_limit
    "VideoBitrateNotSupported" -> R.string.reason_video_bitrate
    "AudioBitrateNotSupported" -> R.string.reason_audio_bitrate
    "UnknownVideoStreamInfo" -> R.string.reason_unknown_video
    "UnknownAudioStreamInfo" -> R.string.reason_unknown_audio
    "DirectPlayError" -> R.string.reason_direct_play_error
    "VideoRangeTypeNotSupported" -> R.string.reason_range_type
    "VideoCodecTagNotSupported" -> R.string.reason_codec_tag
    "StreamCountExceedsLimit" -> R.string.reason_stream_count
    "VideoRotationNotSupported" -> R.string.reason_rotation
    else -> null
}?.let { stringResource(it) } ?: reason

@Composable
private fun RowScope.TableCell(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.padding(horizontal = 22.dp)) { content() }
}
