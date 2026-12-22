package io.github.glacier_jellyfin.androidtv.core.data.media

import org.junit.Assert.assertEquals
import org.junit.Test

class UniqueItemsTest {

    @Test
    fun `duplicates are counted in order of appearance`() {
        assertEquals(listOf("b" to 3, "a" to 2), duplicateIds(listOf("b", "a", "c", "b", "a", "b")))
    }

    @Test
    fun `a list without duplicates has none`() {
        assertEquals(emptyList<Pair<String, Int>>(), duplicateIds(listOf("a", "b")))
        assertEquals(emptyList<Pair<String, Int>>(), duplicateIds(emptyList<String>()))
    }
}
