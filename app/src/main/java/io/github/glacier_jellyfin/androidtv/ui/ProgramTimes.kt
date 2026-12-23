package io.github.glacier_jellyfin.androidtv.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.LiveProgram
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ClockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** "14:30" in the device's time zone. */
fun clockText(timeMs: Long): String = Instant.ofEpochMilli(timeMs).atZone(ZoneId.systemDefault()).format(ClockFormat)

/** "14:30 – 15:15". */
fun timeRange(program: LiveProgram): String = clockText(program.startMs) + " – " + clockText(program.endMs)

/** "Today", "Tomorrow", "Yesterday", else the short weekday and date ("Mon 12 Oct"). */
@Composable
fun dayText(timeMs: Long): String {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(timeMs).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (day) {
        today -> stringResource(R.string.livetv_today)

        today.plusDays(1) -> stringResource(R.string.livetv_tomorrow)

        today.minusDays(1) -> stringResource(R.string.livetv_yesterday)

        else -> day.format(
            DateTimeFormatter.ofPattern(
                DateFormat.getBestDateTimePattern(LocalLocale.current.platformLocale, "EEEdMMM"),
            ),
        )
    }
}

/** "Today · 20:15 – 21:00". */
@Composable
fun dayAndTime(startMs: Long, endMs: Long): String = dayText(
    startMs,
) + " · " + clockText(startMs) + " – " + clockText(endMs)

/** "20 min left", rounded up so a programme in its last minute still has one. */
@Composable
fun minutesLeft(program: LiveProgram, nowMs: Long): String {
    val minutes = ((program.endMs - nowMs + 59_999) / 60_000).coerceAtLeast(1).toInt()
    return stringResource(R.string.livetv_minutes_left, minutes)
}
