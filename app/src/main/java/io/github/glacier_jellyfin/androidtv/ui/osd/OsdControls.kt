package io.github.glacier_jellyfin.androidtv.ui.osd

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierClickable
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape
import java.util.Locale

/** Pill with icon and label, 62 high (design: Audio, Subtitles, Chapters; the trailer's "Play movie" is [primary]). */
@Composable
internal fun LabelButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val accent = LocalAccent.current
    GlacierClickable(
        onClick = onClick,
        shape = PillShape,
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) { focused ->
        Row(
            Modifier
                .height(62.dp)
                .clip(PillShape)
                .background(
                    if (focused) {
                        accent.main
                    } else if (primary) {
                        accent.deep
                    } else {
                        OsdGlass
                    },
                )
                .border(
                    2.dp,
                    if (focused) {
                        accent.main
                    } else if (primary) {
                        accent.deep
                    } else {
                        GlacierColors.GlassBorder2
                    },
                    PillShape,
                )
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val color = if (focused || primary) GlacierColors.Void else GlacierColors.Ice
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(23.dp))
            Text(label, style = GlacierText.body(19, FontWeight.SemiBold), color = color)
        }
    }
}

/** Round OSD button: 62 across, the play button 78 (design). */
@Composable
internal fun ControlButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    big: Boolean = false,
) {
    val accent = LocalAccent.current.main
    val size = if (big) 78.dp else 62.dp
    GlacierClickable(
        onClick = onClick,
        shape = CircleShape,
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) { focused ->
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(if (focused) accent else OsdGlass)
                .border(2.dp, if (focused) accent else GlacierColors.GlassBorder2, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = description,
                tint = if (focused) GlacierColors.Void else GlacierColors.Ice,
                modifier = Modifier.size(if (big) 30.dp else 24.dp),
            )
        }
    }
}

/**
 * Glass behind OSD controls: the design's light glass, a step stronger. The
 * contrast on bright pictures comes from the darker scrims ([osdScrim]).
 */
internal val OsdGlass = GlacierColors.GlassFill2

/** Secondary OSD text; lighter than Mist so it holds up over the picture. */
internal val OsdSecondary = Color(0xFFC4D4DC)

/** 1:02:03 or 12:34. */
internal fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    val h = total / 3600
    val m = total % 3600 / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(Locale.ROOT, h, m, s) else "%d:%02d".format(Locale.ROOT, m, s)
}
