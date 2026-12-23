package io.github.glacier_jellyfin.androidtv.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.activity.watchedBy
import io.github.glacier_jellyfin.androidtv.core.data.media.CastMember
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import io.github.glacier_jellyfin.androidtv.core.designsystem.AvatarStack
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierCard
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.MarqueeText
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape
import io.github.glacier_jellyfin.androidtv.core.designsystem.focusFrame
import io.github.glacier_jellyfin.androidtv.ui.Artwork
import io.github.glacier_jellyfin.androidtv.ui.LocalCardSizes
import io.github.glacier_jellyfin.androidtv.ui.ProgressBar

/** Thin vertical divider between action buttons and track chips. */
@Composable
fun ActionDivider() {
    Box(Modifier.padding(start = 8.dp, end = 4.dp).width(1.dp).height(28.dp).background(GlacierColors.GlassBorder))
}

/** Episode card (340×192): still, episode number, runtime, watched state, title and synopsis. */
@Composable
fun EpisodeCard(
    episode: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    current: Boolean = false,
    special: Boolean = false,
) {
    val accent = LocalAccent.current
    val shape = RoundedCornerShape(GlacierShapes.RadiusMd)
    val sizes = LocalCardSizes.current
    val watchers = episode.watchedBy()
    GlacierCard(onClick = onClick, modifier = modifier.width(sizes.episodeWidth.dp)) { focused ->
        Box(
            Modifier
                .size(sizes.episodeWidth.dp, sizes.episodeHeight.dp)
                .focusFrame(focused, shape, unfocusedBorder = if (current) accent.deep else Color.Transparent)
                .clip(shape),
        ) {
            Artwork(episode.thumbUrl, Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color(0xCC05090F)),
                ),
            )
            if (episode.played) Box(Modifier.fillMaxSize().background(Color(0x8505090F)))
            val badge = when {
                special -> stringResource(R.string.episode_special_badge)
                else -> episode.episodeNumber?.let { stringResource(R.string.episode_badge, it) }
            }
            badge?.let {
                Pill(
                    it,
                    Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 14.dp),
                    // The dark glass keeps the text readable on bright stills.
                    background = if (current) accent.main else GlacierColors.GlassOnImage,
                    color = when {
                        current -> GlacierColors.Void
                        special -> accent.main
                        else -> GlacierColors.Ice
                    },
                    bold = true,
                )
            }
            episode.runtimeMinutes?.takeIf { it > 0 }?.let {
                Pill(
                    stringResource(R.string.runtime_minutes, it),
                    Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 14.dp),
                )
            }
            val progress = episode.progress.takeUnless { episode.played }
            // The people who watched it share the bottom end corner: the check sits beside them, the bar below.
            if (episode.played || watchers.isNotEmpty()) {
                Row(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = if (progress != null) 29.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (episode.played) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(PillShape)
                                .background(accent.main),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                GlacierIcons.Check,
                                contentDescription = null,
                                tint = GlacierColors.Void,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    AvatarStack(watchers)
                }
            }
            if (progress != null) {
                ProgressBar(
                    progress,
                    track = Color(0x42E8F4F7),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                        .height(5.dp),
                )
            }
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MarqueeText(
                episode.title,
                style = GlacierText.body(19, FontWeight.SemiBold),
                color = if (focused) accent.main else GlacierColors.Ice,
                active = focused,
            )
            Text(
                episode.overview.orEmpty(),
                style = GlacierText.body(16).copy(lineHeight = 24.sp),
                color = GlacierColors.Mist,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(48.dp),
            )
        }
    }
}

@Composable
private fun Pill(
    text: String,
    modifier: Modifier,
    background: Color = GlacierColors.GlassOnImage,
    color: Color = GlacierColors.Ice,
    bold: Boolean = false,
) {
    Box(
        modifier
            .height(32.dp)
            .clip(PillShape)
            .background(background)
            .border(1.dp, if (bold) GlacierColors.GlassBorder2 else GlacierColors.GlassOnImageBorder, PillShape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = GlacierText.body(15, if (bold) FontWeight.Bold else FontWeight.Normal), color = color)
    }
}

/** Cast member: round portrait (or initial), name and character. */
@Composable
fun CastCard(person: CastMember, onClick: () -> Unit) = CastCard(person.name, person.role, person.imageUrl, onClick)

/** Round portrait of a person: the [imageUrl] over a gradient with the name's initial. [decoration] sits between size and clip. */
@Composable
fun CastPortrait(
    name: String,
    imageUrl: String?,
    size: Int,
    modifier: Modifier = Modifier,
    decoration: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    Box(
        modifier
            .size(size.dp)
            .then(decoration)
            .clip(PillShape)
            .background(Brush.linearGradient(listOf(accent.deep, GlacierColors.Void))),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), style = GlacierText.display(38), color = GlacierColors.Ice)
        if (imageUrl != null) Artwork(imageUrl, Modifier.fillMaxSize())
    }
}

@Composable
fun CastCard(
    name: String,
    role: String?,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    val size = LocalCardSizes.current.castSize
    GlacierCard(onClick = onClick, modifier = modifier.width((size + 18).dp)) { focused ->
        CastPortrait(
            name,
            imageUrl,
            size,
            Modifier.align(Alignment.CenterHorizontally),
            decoration = Modifier.focusFrame(focused, PillShape),
        )
        Text(
            name,
            style = GlacierText.body(17, FontWeight.SemiBold),
            color = if (focused) accent.main else GlacierColors.Ice,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        role?.let {
            Text(
                it,
                style = GlacierText.body(15),
                color = GlacierColors.Mist,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
