package io.github.glacier_jellyfin.androidtv.livetv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.LiveProgram
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText

/**
 * The red mark of a programme the server records: a dot and what it means
 * ("Recording", "Will be recorded", "Series is recorded"); nothing when it is not.
 */
@Composable
fun RecordMark(
    program: LiveProgram,
    nowMs: Long,
    modifier: Modifier = Modifier,
    size: Int = 17,
) {
    if (!program.recorded) return
    val text = when {
        program.airsAt(nowMs) -> R.string.livetv_recording_mark
        program.seriesTimerId != null -> R.string.livetv_series_mark
        else -> R.string.livetv_scheduled_mark
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RecordDot(program, Modifier.size((size - 1).dp))
        Text(stringResource(text), style = GlacierText.body(size, FontWeight.SemiBold), color = RecordRed, maxLines = 1)
    }
}

/** One dot for a recording, two for a series. */
@Composable
fun RecordDot(program: LiveProgram, modifier: Modifier = Modifier) {
    Icon(
        if (program.seriesTimerId != null) GlacierIcons.RecordSeries else GlacierIcons.Record,
        contentDescription = null,
        tint = RecordRed,
        modifier = modifier,
    )
}

/** The red "REC" mark of a recording still running. */
@Composable
fun RecBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(LiveRed)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(stringResource(R.string.livetv_rec), style = GlacierText.label(15), color = Color.White)
    }
}

/** The red "Live" mark of the player and the panel. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(LiveRed)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(stringResource(R.string.livetv_live), style = GlacierText.label(15), color = Color.White)
    }
}

private val LiveRed = Color(0xFFE5484D)

/** Brighter than [LiveRed], for dots and text on glass. */
val RecordRed = Color(0xFFFF5A5F)
