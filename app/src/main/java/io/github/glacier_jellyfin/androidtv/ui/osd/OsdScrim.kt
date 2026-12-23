package io.github.glacier_jellyfin.androidtv.ui.osd

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The gradients keep the OSD legible on bright pictures. Taller and darker than
 * the design (420 high): its lighter version left the controls hard to see on snow or daylight.
 */
internal fun Modifier.osdScrim(top: Boolean): Modifier = fillMaxWidth()
    .height(if (top) 280.dp else 560.dp)
    .background(
        if (top) {
            Brush.verticalGradient(0f to Color(0xF0050910), 0.55f to Color(0x99050910), 1f to Color.Transparent)
        } else {
            Brush.verticalGradient(0f to Color.Transparent, 0.4f to Color(0xA6050910), 1f to Color(0xF5050910))
        },
    )
