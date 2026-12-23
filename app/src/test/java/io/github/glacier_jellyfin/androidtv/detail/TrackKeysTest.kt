package io.github.glacier_jellyfin.androidtv.detail

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackKeysTest {
    private val a = UUID.randomUUID()
    private val b = UUID.randomUUID()
    private val c = UUID.randomUUID()

    @Test
    fun staysUniqueWithASongTwice() {
        assertEquals(3, trackKeys(listOf(a, b, a)).toSet().size)
    }

    @Test
    fun keepsTheOtherKeysWhenAnEntryIsRemoved() {
        val before = trackKeys(listOf(a, b, c))
        assertEquals(listOf(before[0], before[2]), trackKeys(listOf(a, c)))
    }
}
