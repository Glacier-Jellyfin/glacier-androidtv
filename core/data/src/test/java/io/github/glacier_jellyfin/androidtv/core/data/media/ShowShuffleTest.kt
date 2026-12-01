package io.github.glacier_jellyfin.androidtv.core.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShowShuffleTest {
    private data class Episode(val name: String, val season: Int?)

    private val episodes = listOf(
        Episode("special", 0),
        Episode("s1e1", 1),
        Episode("s1e2", 1),
        Episode("s1e3", 1),
        Episode("s2e1", 2),
        Episode("s2e2", 2),
        Episode("s2e3", 2),
        Episode("unnumbered", null),
        Episode("s3e1", 3),
        Episode("s3e2", 3),
    )

    private fun shuffle(seed: Long) = showShuffle(episodes, seed) { it.season }

    @Test
    fun `specials are left out and an unnumbered season stays`() {
        val result = shuffle(1L)
        assertEquals(episodes.size - 1, result.size)
        assertEquals(false, result.any { it.season == 0 })
        assertEquals(true, result.any { it.season == null })
    }

    @Test
    fun `the same seed gives the same order`() {
        assertEquals(shuffle(42L), shuffle(42L))
    }

    @Test
    fun `every regular episode appears exactly once`() {
        val regular = episodes.filter { it.season != 0 }
        assertEquals(regular.toSet(), shuffle(7L).toSet())
        assertEquals(regular.size, shuffle(7L).size)
    }

    @Test
    fun `different seeds can give different orders`() {
        val orders = (1L..10L).map { shuffle(it) }.toSet()
        assertNotEquals(1, orders.size)
    }

    @Test
    fun `a queue goes on after its last entry only when cyclic`() {
        assertEquals(0, neighbourIndexAfter(index = 2, size = 3, cyclic = true))
        assertNull(neighbourIndexAfter(index = 2, size = 3, cyclic = false))
        assertEquals(2, neighbourIndexAfter(index = 1, size = 3, cyclic = true))
    }

    @Test
    fun `a queue of one has no next even when cyclic`() {
        assertNull(neighbourIndexAfter(index = 0, size = 1, cyclic = true))
    }
}
