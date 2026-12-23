package io.github.glacier_jellyfin.androidtv.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.activity.PersonActivity
import io.github.glacier_jellyfin.androidtv.core.data.media.CastMember
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemDetails
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.playback.TranscodeStatus
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.detail.CastPortrait
import io.github.glacier_jellyfin.androidtv.ui.Artwork
import io.github.glacier_jellyfin.androidtv.ui.FactsRow
import io.github.glacier_jellyfin.androidtv.ui.episodeText
import io.github.glacier_jellyfin.androidtv.ui.info.DecoderInfo
import io.github.glacier_jellyfin.androidtv.ui.info.FactRow
import io.github.glacier_jellyfin.androidtv.ui.info.InfoPanelFrame
import io.github.glacier_jellyfin.androidtv.ui.info.ServerCards
import io.github.glacier_jellyfin.androidtv.ui.info.StreamStats
import io.github.glacier_jellyfin.androidtv.ui.info.TechnicalCards
import io.github.glacier_jellyfin.androidtv.ui.info.streamStats
import io.github.glacier_jellyfin.androidtv.ui.osd.OsdSecondary
import io.github.glacier_jellyfin.androidtv.ui.runtimeText
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val TAB_TITLE = 0

private const val TAB_TECHNICAL = 1

/** The fourth tab, after the server one; it exists only when others have activity on the title. */
private const val TAB_ACTIVITY = 3

/**
 * The OSD's info button: the title, what this device plays and what the server
 * sends. Left/Right switch tabs, OK or Back closes.
 */
@Composable
fun InfoPanel(
    state: PlayerUiState,
    progress: PlayerProgress,
    activity: List<PersonActivity>,
    transcodeStatus: suspend () -> TranscodeStatus?,
    onDismiss: () -> Unit,
) {
    val details = state.details ?: run {
        BackHandler(onBack = onDismiss)
        return
    }
    val context = LocalContext.current
    val player = state.player
    val maxBufferMs = state.playback?.maxBufferMs
    val playback = state.playback
    val stats by produceState<StreamStats?>(null, player, maxBufferMs, playback) {
        if (player == null) return@produceState
        while (isActive) {
            value = player.streamStats(context, maxBufferMs, playback)
            delay(1_000)
        }
    }
    InfoPanelFrame(
        tabs = listOf(
            stringResource(
                if (details.item.kind == ItemKind.Episode) R.string.player_info_episode else R.string.player_info_movie,
            ),
            stringResource(R.string.player_info_technical),
            stringResource(R.string.player_info_server),
        ) + listOfNotNull(stringResource(R.string.activity_title).takeIf { activity.isNotEmpty() }),
        onDismiss = onDismiss,
        growsWithContent = { it == TAB_TECHNICAL || it == TAB_ACTIVITY },
    ) { tab ->
        when (tab) {
            TAB_TITLE -> TitleTab(details, progress, details.cast.ifEmpty { state.seriesCast })
            TAB_TECHNICAL -> TechnicalTab(state, stats)
            TAB_ACTIVITY -> ActivityTab(activity)
            else -> ServerTab(state, stats, transcodeStatus)
        }
    }
}

// Title

@Composable
private fun TitleTab(
    details: ItemDetails,
    progress: PlayerProgress,
    cast: List<CastMember>,
) {
    val item = details.item
    val episode = item.kind == ItemKind.Episode
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(52.dp)) {
            // Episodes have a 16:9 still of their own; films and the rest a 2:3 poster.
            val art = if (episode) Modifier.width(320.dp).height(180.dp) else Modifier.width(230.dp).height(345.dp)
            Artwork(
                if (episode) item.thumbUrl else item.posterUrl,
                art.clip(
                    RoundedCornerShape(GlacierShapes.RadiusMd),
                ).border(1.dp, GlacierColors.GlassBorder, RoundedCornerShape(GlacierShapes.RadiusMd)),
            )
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val crumb = if (episode) {
                    listOfNotNull(item.parentTitle, episodeText(item))
                } else {
                    item.genres.take(3)
                }.joinToString(" · ")
                if (crumb.isNotEmpty()) {
                    Text(
                        crumb,
                        style = GlacierText.body(18),
                        color = OsdSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    item.title,
                    style = GlacierText.display(44),
                    color = GlacierColors.Ice,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                details.tagline?.let {
                    Text(
                        it,
                        style = GlacierText.body(20).copy(fontStyle = FontStyle.Italic),
                        color = GlacierColors.Mist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val runtime = (progress.durationMs / 60_000).toInt().takeIf { it > 0 } ?: item.runtimeMinutes
                FactsRow(
                    item,
                    listOfNotNull(item.year?.toString(), runtime?.let { runtimeText(it) }),
                    size = 18,
                )
                item.overview?.takeIf { it.isNotBlank() }?.let {
                    // Gives way to the facts below when the panel runs out of room.
                    Text(
                        it,
                        style = GlacierText.body(20),
                        color = GlacierColors.Ice,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp).weight(1f, fill = false),
                    )
                }
                val facts = listOfNotNull(
                    details.directors.takeIf { it.isNotEmpty() }?.let {
                        stringResource(R.string.player_info_directors) to it.take(2).joinToString(", ")
                    },
                    details.studios.takeIf { it.isNotEmpty() }?.let {
                        stringResource(R.string.player_info_studios) to it.take(3).joinToString(", ")
                    },
                    details.premiereDate?.takeIf { episode }?.let {
                        stringResource(
                            R.string.player_info_premiere,
                        ) to it.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
                    },
                )
                if (facts.isNotEmpty()) {
                    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        facts.forEach { (label, value) -> FactRow(label, value, labelWidth = 190) }
                    }
                }
            }
        }
        if (cast.isNotEmpty()) CastRow(cast)
    }
}

private val CastItemWidth = 150.dp

private val CastItemGap = 16.dp

private const val CAST_PORTRAIT = 100

/** The cast of a film or an episode as far as it fits the width: portraits with name and role, display only. */
@Composable
private fun CastRow(cast: List<CastMember>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val count = ((maxWidth + CastItemGap) / (CastItemWidth + CastItemGap)).toInt().coerceAtLeast(1)
        Row(horizontalArrangement = Arrangement.spacedBy(CastItemGap)) {
            cast.take(count).forEach { person ->
                Column(Modifier.width(CastItemWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                    CastPortrait(person.name, person.imageUrl, CAST_PORTRAIT)
                    Text(
                        person.name,
                        style = GlacierText.body(17, FontWeight.SemiBold),
                        color = GlacierColors.Ice,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                    person.role?.let {
                        Text(
                            it,
                            style = GlacierText.body(15),
                            color = GlacierColors.Mist,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

// Technical

@Composable
private fun TechnicalTab(state: PlayerUiState, stats: StreamStats?) {
    TechnicalCards(
        decoders = DecoderInfo(state.videoDecoder, state.audioDecoder, state.audioOutput),
        audioLanguage = state.audioTracks.firstOrNull { it.index == state.audioIndex }?.language,
        subtitle = state.subtitles.firstOrNull { it.track.index == state.subtitleIndex },
        showSubtitles = true,
        file = state.file,
        staticFallback = false,
        switch = state.switch,
        stats = stats,
        linkCheck = state.linkCheck,
    )
}

// Server

@Composable
private fun ServerTab(
    state: PlayerUiState,
    stats: StreamStats?,
    transcodeStatus: suspend () -> TranscodeStatus?,
) {
    ServerCards(
        method = state.method ?: return,
        file = state.file,
        audioIndex = state.audioIndex,
        audioTracks = state.audioTracks,
        subtitle = state.subtitles.firstOrNull { it.track.index == state.subtitleIndex },
        stats = stats,
        transcodeStatus = transcodeStatus,
    )
}
