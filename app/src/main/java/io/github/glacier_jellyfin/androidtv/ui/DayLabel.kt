package io.github.glacier_jellyfin.androidtv.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/** How a day reads next to a time: a word, the weekday within the last week, else the date. */
enum class DayLabel { Today, Yesterday, Weekday, Date }

fun dayLabel(
    date: LocalDate,
    today: LocalDate,
    weekday: Boolean = true,
): DayLabel = when {
    date == today -> DayLabel.Today
    date == today.minusDays(1) -> DayLabel.Yesterday
    weekday && date.isBefore(today) && !date.isBefore(today.minusDays(WEEKDAY_DAYS)) -> DayLabel.Weekday
    else -> DayLabel.Date
}

/** Days back from today that still show as a weekday. */
private const val WEEKDAY_DAYS = 6L

/**
 * A moment as a day: today, yesterday, the short weekday within the last week, else the short date. Without
 * [weekday], for places where a weekday alone does not read as a day, the last week shows the date too.
 */
@Composable
fun relativeDay(timestampMs: Long, weekday: Boolean = true): String {
    val locale = LocalLocale.current.platformLocale
    val today = LocalDate.now()
    val date = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (dayLabel(date, today, weekday)) {
        DayLabel.Today -> stringResource(R.string.activity_day_today)
        DayLabel.Yesterday -> stringResource(R.string.activity_day_yesterday)
        DayLabel.Weekday -> date.format(dayFormatter("EEE", locale))
        DayLabel.Date -> date.format(dayFormatter(if (date.year == today.year) "dMMM" else "dMMMy", locale))
    }
}

private fun dayFormatter(skeleton: String, locale: Locale): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

/** "Today, 20:14", "Yesterday" or "Mon, 23 Nov", for when something happened. */
@Composable
fun timeLabel(timestampMs: Long): String {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val date = remember(timestampMs) { Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate() }
    val time = remember(timestampMs, context) { DateFormat.getTimeFormat(context).format(Date(timestampMs)) }
    return when (dayLabel(date, LocalDate.now())) {
        DayLabel.Today -> stringResource(R.string.activity_today_at, time)

        DayLabel.Yesterday -> stringResource(R.string.activity_yesterday)

        DayLabel.Weekday, DayLabel.Date -> remember(date, locale) {
            date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale))
        }
    }
}
