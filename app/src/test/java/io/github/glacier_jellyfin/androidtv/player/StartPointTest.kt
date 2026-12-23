package io.github.glacier_jellyfin.androidtv.player

import org.junit.Assert.assertEquals
import org.junit.Test

class StartPointTest {

    @Test
    fun `the first start is used once`() {
        val start = StartPoint(60_000)
        assertEquals(LoadStart(60_000, snap = true), start.take())
        assertEquals(LoadStart(null, snap = true), start.take())
    }

    @Test
    fun `without a start the resume point counts`() {
        assertEquals(LoadStart(null, snap = true), StartPoint(null).take())
    }

    @Test
    fun `the next load goes on where playback failed, without snapping`() {
        val start = StartPoint(null)
        start.take()
        start.failedAt(2_400_000, live = false)
        assertEquals(LoadStart(2_400_000, snap = false), start.take())
    }

    @Test
    fun `a failed first open keeps its start`() {
        val start = StartPoint(60_000)
        val first = start.take()
        start.failedOpen(first.startMs, first.snap)
        assertEquals(LoadStart(60_000, snap = true), start.take())
    }

    @Test
    fun `the failure position outlasts failed retries`() {
        val start = StartPoint(null)
        start.take()
        start.failedAt(2_400_000, live = false)
        repeat(2) {
            val retry = start.take()
            start.failedOpen(retry.startMs, retry.snap)
        }
        assertEquals(LoadStart(2_400_000, snap = false), start.take())
    }

    @Test
    fun `a live source remembers nothing`() {
        val start = StartPoint(null)
        start.failedAt(2_400_000, live = true)
        assertEquals(LoadStart(null, snap = true), start.take())
    }

    @Test
    fun `another title forgets the place`() {
        val start = StartPoint(null)
        start.failedAt(2_400_000, live = false)
        start.forget()
        assertEquals(LoadStart(null, snap = true), start.take())
    }
}
