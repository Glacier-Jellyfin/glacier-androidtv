package io.github.glacier_jellyfin.androidtv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent

/** The outlined diamond with the accent core and [icon]: a down arrow for an update, a sparkle for "What's new". */
@Composable
internal fun DialogMark(icon: ImageVector = GlacierIcons.ArrowDown) {
    val accent = LocalAccent.current.main
    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val unit = size.width / 26f
            val outline = Path().apply {
                moveTo(13 * unit, 1 * unit)
                lineTo(25 * unit, 13 * unit)
                lineTo(13 * unit, 25 * unit)
                lineTo(1 * unit, 13 * unit)
                close()
            }
            drawPath(outline, accent, style = Stroke(width = unit, join = StrokeJoin.Round))
        }
        Box(
            Modifier.size(40.dp).rotate(45f).clip(RoundedCornerShape(4.dp)).background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = GlacierColors.Void,
                modifier = Modifier.size(24.dp).rotate(-45f),
            )
        }
    }
}

@Composable
internal fun FactLine(
    label: String,
    value: String,
    mono: Boolean,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(label, style = GlacierText.body(19), color = GlacierColors.Mist, modifier = Modifier.weight(1f))
        Text(value, style = if (mono) GlacierText.mono(19) else GlacierText.body(19), color = GlacierColors.Ice)
    }
}
