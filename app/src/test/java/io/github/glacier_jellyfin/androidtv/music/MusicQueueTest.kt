package io.github.glacier_jellyfin.androidtv.music

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicQueueTest {

    private val songs = (1..8).toList()

    @Test
    fun `without shuffle the queue keeps the source order`() {
        assertEquals(QueueOrder(songs, 3), MusicQueue.start(songs, start = 3, shuffle = false))
        assertEquals(QueueOrder(songs, 0), MusicQueue.start(songs, start = null, shuffle = false))
    }

    @Test
    fun `with shuffle the chosen song plays first and the rest is mixed`() {
        val order = MusicQueue.start(songs, start = 5, shuffle = true, random = Random(1))
        assertEquals(0, order.index)
        assertEquals(6, order.items.first())
        assertEquals(songs.toSet(), order.items.toSet())
        assertEquals(songs.size, order.items.size)
    }

    @Test
    fun `shuffle without a chosen song starts anywhere`() {
        val firsts = (0 until 40).map { seed ->
            MusicQueue.start(
                songs,
                start = null,
                shuffle = true,
                random = Random(seed),
            ).items.first()
        }
        assertTrue(firsts.toSet().size > 1)
    }

    @Test
    fun `switching shuffle on keeps what already played`() {
        val queue = MusicQueue.shuffleRest(songs, index = 2, random = Random(7))
        assertEquals(listOf(1, 2, 3), queue.take(3))
        assertEquals(songs.toSet(), queue.toSet())
    }

    @Test
    fun `switching shuffle off returns to the current song's place`() {
        assertEquals(QueueOrder(songs, 5), MusicQueue.restore(songs, current = 6))
    }

    private val added = listOf(10, 11)

    private fun insert(
        queue: List<Int>,
        index: Int,
        next: Boolean,
        sourceOrder: List<Int> = queue,
    ) = MusicQueue.insert(queue, sourceOrder, index, added, next)

    @Test
    fun `songs to play next go right after the current one`() {
        val expected = listOf(1, 2, 10, 11, 3, 4)
        assertEquals(QueueInsert(2, expected, expected), insert(listOf(1, 2, 3, 4), index = 1, next = true))
        val afterLast = listOf(1, 2, 3, 4, 10, 11)
        assertEquals(QueueInsert(4, afterLast, afterLast), insert(listOf(1, 2, 3, 4), index = 3, next = true))
        assertEquals(QueueInsert(1, listOf(1, 10, 11), listOf(1, 10, 11)), insert(listOf(1), index = 0, next = true))
    }

    @Test
    fun `songs added to the queue go to its end`() {
        val expected = listOf(1, 2, 3, 4, 10, 11)
        assertEquals(QueueInsert(4, expected, expected), insert(listOf(1, 2, 3, 4), index = 1, next = false))
    }

    @Test
    fun `a shuffled queue keeps the new songs after the current one in the source order too`() {
        val queue = listOf(3, 1, 4, 2)
        val source = listOf(1, 2, 3, 4)
        assertEquals(
            QueueInsert(1, listOf(3, 10, 11, 1, 4, 2), listOf(1, 2, 3, 10, 11, 4)),
            insert(queue, index = 0, next = true, sourceOrder = source),
        )
        assertEquals(
            QueueInsert(4, listOf(3, 1, 4, 2, 10, 11), listOf(1, 2, 3, 4, 10, 11)),
            insert(queue, index = 0, next = false, sourceOrder = source),
        )
    }

    @Test
    fun `a current song the source order lacks puts the new ones at its end`() {
        assertEquals(
            QueueInsert(1, listOf(9, 10, 11, 1), listOf(1, 2, 10, 11)),
            insert(listOf(9, 1), index = 0, next = true, sourceOrder = listOf(1, 2)),
        )
    }

    @Test
    fun `a later song moves to right after the current one`() {
        val queue = listOf(1, 2, 3, 4, 5)
        assertEquals(QueueMove(2, listOf(1, 2, 5, 3, 4)), MusicQueue.moveNext(queue, index = 4, current = 1))
    }

    @Test
    fun `an earlier song moves to right after the current one`() {
        val queue = listOf(1, 2, 3, 4, 5)
        assertEquals(QueueMove(2, listOf(2, 3, 1, 4, 5)), MusicQueue.moveNext(queue, index = 0, current = 2))
        assertEquals(QueueMove(2, listOf(1, 3, 2, 4, 5)), MusicQueue.moveNext(queue, index = 1, current = 2))
        assertEquals(QueueMove(4, listOf(2, 3, 4, 5, 1)), MusicQueue.moveNext(queue, index = 0, current = 4))
    }

    @Test
    fun `nothing moves for the current song, the next one or one outside the queue`() {
        val queue = listOf(1, 2, 3)
        assertNull(MusicQueue.moveNext(queue, index = 1, current = 1))
        assertNull(MusicQueue.moveNext(queue, index = 2, current = 1))
        assertNull(MusicQueue.moveNext(queue, index = 3, current = 1))
        assertNull(MusicQueue.moveNext(queue, index = -1, current = 1))
        assertNull(MusicQueue.moveNext(listOf(1), index = 0, current = 0))
    }

    @Test
    fun `looking ahead stops at the end of the queue`() {
        assertEquals(listOf(1, 2, 3), MusicQueue.ahead(index = 1, size = 8, repeatAll = false, count = 2))
        assertEquals(listOf(6, 7), MusicQueue.ahead(index = 6, size = 8, repeatAll = false, count = 2))
        assertEquals(listOf(0), MusicQueue.ahead(index = 0, size = 1, repeatAll = false, count = 2))
    }

    @Test
    fun `with repeat all looking ahead wraps and names each song once`() {
        assertEquals(listOf(6, 7, 0), MusicQueue.ahead(index = 6, size = 8, repeatAll = true, count = 2))
        assertEquals(listOf(1, 0), MusicQueue.ahead(index = 1, size = 2, repeatAll = true, count = 2))
        assertEquals(listOf(0), MusicQueue.ahead(index = 0, size = 1, repeatAll = true, count = 2))
    }
}
