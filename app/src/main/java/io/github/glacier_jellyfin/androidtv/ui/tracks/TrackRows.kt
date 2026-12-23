package io.github.glacier_jellyfin.androidtv.ui.tracks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.Languages
import io.github.glacier_jellyfin.androidtv.core.data.media.Track
import io.github.glacier_jellyfin.androidtv.core.data.media.TrackMark
import io.github.glacier_jellyfin.androidtv.core.data.media.describeTrack
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape
import io.github.glacier_jellyfin.androidtv.core.designsystem.focusScale

enum class TrackKind { Audio, Subtitles, Version }

/**
 * One line of [TrackPanel]: [label] with its [flag], the quieter [facts]
 * below it and the [marks] as pills; [full] is the name with its marks in one line.
 */
data class TrackRow(
    val label: String,
    val flag: String?,
    val facts: String? = null,
    val marks: List<String> = emptyList(),
    val full: String = label,
)

/** Rows for [TrackPanel] and the stream index behind each; subtitles start with "Off" (index null). */
data class TrackOptions(val rows: List<TrackRow>, val indices: List<Int?>)

@Composable
fun trackOptions(tracks: List<Track>, subtitle: Boolean): TrackOptions {
    val rows = (if (subtitle) listOf(TrackRow(stringResource(R.string.track_off), null)) else emptyList()) +
        tracks.map { trackRow(it, subtitle) }
    val indices = (if (subtitle) listOf<Int?>(null) else emptyList()) + tracks.map { it.index }
    return TrackOptions(rows, indices)
}

/** A track as the web plugin shows it: "Deutsch", below it "DTS-HD MA 5.1 · Standard", pills "Kommentar". */
@Composable
fun trackRow(track: Track, subtitle: Boolean): TrackRow {
    val description = describeTrack(track, subtitle, listOf(LocalConfiguration.current.locales[0]))
    val marks = description.marks.map { stringResource(it.label) }
    val facts = description.facts +
        listOfNotNull(
            stringResource(R.string.track_external).takeIf { track.external },
            stringResource(R.string.track_default).takeIf { track.default },
        )
    return TrackRow(
        label = description.name,
        flag = Languages.flag(track.language, track.region),
        facts = facts.joinToString(" · ").ifEmpty { null },
        marks = marks,
        full = (listOf(description.name) + marks).joinToString(" · "),
    )
}

private val TrackMark.label: Int
    get() = when (this) {
        TrackMark.Forced -> R.string.track_forced
        TrackMark.HearingImpaired -> R.string.track_sdh
        TrackMark.ClosedCaptions -> R.string.track_cc
        TrackMark.SingAlong -> R.string.track_sing_along
        TrackMark.Commentary -> R.string.track_commentary
        TrackMark.AudioDescription -> R.string.track_audio_description
    }

/** The name and its marks: "Deutsch · Erzwungen". */
@Composable
fun trackLabel(track: Track, subtitle: Boolean): String = trackRow(track, subtitle).full

/** What a track chip shows: the language (or the track's name) with its flag, the marks as icons. */
data class TrackChipContent(
    val label: String,
    val flag: String?,
    val marks: List<TrackMark> = emptyList(),
)

@Composable
fun trackChipContent(track: Track?, subtitle: Boolean): TrackChipContent {
    if (track == null) return TrackChipContent(stringResource(R.string.track_off), null)
    val description = describeTrack(track, subtitle, listOf(LocalConfiguration.current.locales[0]))
    return TrackChipContent(description.name, Languages.flag(track.language, track.region), description.marks)
}

private val TrackMark.icon: ImageVector
    get() = when (this) {
        TrackMark.Forced -> GlacierIcons.Signpost
        TrackMark.HearingImpaired -> GlacierIcons.EarOff
        TrackMark.ClosedCaptions -> GlacierIcons.ClosedCaption
        TrackMark.SingAlong -> GlacierIcons.MicVocal
        TrackMark.Commentary -> GlacierIcons.Comment
        TrackMark.AudioDescription -> GlacierIcons.AudioDescription
    }

/**
 * A language's flag in the design's style (27×18 in a rounded mist outline),
 * from the flag-icons set in the app's assets (MIT, assets/flags/LICENSE).
 * The flag itself stays square: inside the outline's radius and the gap, a
 * matching inner radius would be under 1.
 */
@Composable
fun LanguageFlag(
    flag: String,
    modifier: Modifier = Modifier,
    width: Int = 24,
    height: Int = 16,
) {
    Box(
        modifier
            .padding(2.dp)
            .border(1.5.dp, GlacierColors.Mist, RoundedCornerShape(4.dp))
            .padding(2.dp)
            .size(width.dp, height.dp)
            .clipToBounds(),
    ) {
        AsyncImage(
            model = "file:///android_asset/flags/$flag.svg",
            contentDescription = null,
            // 4:3 artwork in a 3:2 frame: trim top and bottom, as flags usually are.
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Audio or subtitle chip after the action buttons: quiet until focused, but on
 * light glass with a clear edge so it stays readable over a bright backdrop.
 */
@Composable
fun TrackChip(
    content: TrackChipContent,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current.main
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val foreground = if (focused) GlacierColors.Void else GlacierColors.Ice
    Row(
        modifier
            .focusScale(focused)
            .height(46.dp)
            .clip(PillShape)
            .background(if (focused) accent else GlacierColors.GlassFill2)
            .border(1.5.dp, if (focused) accent else GlacierColors.GlassBorder2, PillShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = foreground, modifier = Modifier.size(19.dp)) }
        content.flag?.let { LanguageFlag(it) }
        // Episode pages leave the chips little room: one line, cut short, the mark icons keep their place.
        Text(
            content.label,
            style = GlacierText.body(17),
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        content.marks.forEach { mark ->
            Icon(
                mark.icon,
                contentDescription = stringResource(mark.label),
                tint = foreground,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}
