package io.github.glacier_jellyfin.androidtv.ui

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DayLabelTest {

    @Test
    fun daysAreLabelled() {
        val today = LocalDate.of(2026, 11, 27)
        assertEquals(DayLabel.Today, dayLabel(today, today))
        assertEquals(DayLabel.Yesterday, dayLabel(today.minusDays(1), today))
        assertEquals(DayLabel.Weekday, dayLabel(today.minusDays(2), today))
        assertEquals(DayLabel.Weekday, dayLabel(today.minusDays(6), today))
        assertEquals(DayLabel.Date, dayLabel(today.minusDays(7), today))
        assertEquals(DayLabel.Date, dayLabel(today.plusDays(1), today))
    }

    @Test
    fun withoutWeekdaysTheLastWeekShowsTheDate() {
        val today = LocalDate.of(2026, 11, 27)
        assertEquals(DayLabel.Today, dayLabel(today, today, weekday = false))
        assertEquals(DayLabel.Yesterday, dayLabel(today.minusDays(1), today, weekday = false))
        assertEquals(DayLabel.Date, dayLabel(today.minusDays(2), today, weekday = false))
        assertEquals(DayLabel.Date, dayLabel(today.minusDays(6), today, weekday = false))
    }
}
