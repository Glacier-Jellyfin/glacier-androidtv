package io.github.glacier_jellyfin.androidtv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.github.glacier_jellyfin.androidtv.core.data.media.LiveChannel
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierClickable
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape

/**
 * The channel's logo on a glass tile; without one, its number (or the
 * first letters of its name) stands in.
 */
@Composable
fun ChannelLogo(
    channel: LiveChannel,
    modifier: Modifier = Modifier,
    textSize: Int = 24,
) {
    var failed by remember(channel.logoUrl) { mutableStateOf(false) }
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GlacierColors.GlassFill2),
        contentAlignment = Alignment.Center,
    ) {
        if (channel.logoUrl == null || failed) {
            Text(
                channel.number ?: channel.name.take(3).uppercase(),
                style = GlacierText.display(textSize),
                color = GlacierColors.Mist,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        } else {
            AsyncImage(
                model = channel.logoUrl,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                onError = { failed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
            )
        }
    }
}

/** A thin bar for how much of a programme ran. */
@Composable
fun ProgramProgress(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Int = 4,
) {
    Box(
        modifier
            .height(height.dp)
            .clip(PillShape)
            .background(Color.White.copy(alpha = 0.14f)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .clip(PillShape)
                .background(LocalAccent.current.main),
        )
    }
}

/**
 * A round button at the end of a channel row (the heart, the options). The
 * accent when focused, a tinted icon when [on].
 */
@Composable
fun RowIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    on: Boolean = false,
    size: Int = 56,
) {
    val accent = LocalAccent.current.main
    GlacierClickable(
        onClick = onClick,
        shape = CircleShape,
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) { focused ->
        Box(
            Modifier
                .size(size.dp)
                .clip(CircleShape)
                .background(if (focused) accent else GlacierColors.GlassFill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = description,
                tint = when {
                    focused -> GlacierColors.Void
                    on -> accent
                    else -> GlacierColors.Ice
                },
                modifier = Modifier.size((size * 0.42f).dp),
            )
        }
    }
}
