package io.github.glacier_jellyfin.androidtv.music

import kotlin.random.Random

/** A queue order and the position playing in it. */
data class QueueOrder<T>(val items: List<T>, val index: Int)

/** New entries in a queue: [at] is where they went in [queue], and [sourceOrder] holds them too. */
data class QueueInsert<T>(
    val at: Int,
    val queue: List<T>,
    val sourceOrder: List<T>,
)

/** A queued entry that moves to [target], and the [queue] after the move. */
data class QueueMove<T>(val target: Int, val queue: List<T>)

/** The design's queue rules (`startMusic`, `mShuffle`), apart from the player so they can be tested. */
object MusicQueue {

    /**
     * The queue to start with: in source order from [start], or with shuffle
     * the start first and the rest mixed. Without a chosen song ([start] null)
     * a shuffled queue starts on a random one.
     */
    fun <T> start(
        source: List<T>,
        start: Int?,
        shuffle: Boolean,
        random: Random = Random.Default,
    ): QueueOrder<T> {
        if (source.isEmpty()) return QueueOrder(source, 0)
        if (!shuffle) return QueueOrder(source, (start ?: 0).coerceIn(0, source.lastIndex))
        val first = start?.coerceIn(0, source.lastIndex) ?: random.nextInt(source.size)
        val rest = source.filterIndexed { i, _ -> i != first }.shuffled(random)
        return QueueOrder(listOf(source[first]) + rest, 0)
    }

    /** Shuffle switched on: what already played stays, everything after the current song is mixed. */
    fun <T> shuffleRest(
        queue: List<T>,
        index: Int,
        random: Random = Random.Default,
    ): List<T> = queue.take(index + 1) + queue.drop(index + 1).shuffled(random)

    /** Shuffle switched off: back to the source order, at the current song's place in it. */
    fun <T> restore(source: List<T>, current: T): QueueOrder<T> =
        QueueOrder(source, source.indexOf(current).coerceAtLeast(0))

    /**
     * [entries] right after the song playing at [index] ([next]), or at the end. The source order (for
     * shuffle off) takes them at the same place relative to that song, at its end when it lacks it.
     */
    fun <T : Any> insert(
        queue: List<T>,
        sourceOrder: List<T>,
        index: Int,
        entries: List<T>,
        next: Boolean,
    ): QueueInsert<T> {
        val at = if (next) (index + 1).coerceAtMost(queue.size) else queue.size
        val orderAt = if (next) {
            val playing = queue.getOrNull(index)?.let(sourceOrder::indexOf) ?: -1
            if (playing < 0) sourceOrder.size else playing + 1
        } else {
            sourceOrder.size
        }
        return QueueInsert(
            at,
            queue.take(at) + entries + queue.drop(at),
            sourceOrder.take(orderAt) + entries + sourceOrder.drop(orderAt),
        )
    }

    /**
     * The entry at [index] moves to right after the one playing at [current]; null when there is nothing
     * to move: it is the one playing, it is not in the queue, or it is there already.
     */
    fun <T> moveNext(
        queue: List<T>,
        index: Int,
        current: Int,
    ): QueueMove<T>? {
        if (index == current || index !in queue.indices) return null
        // Taking out a song before the current one shifts the current one up.
        val target = if (index < current) current else current + 1
        if (target == index) return null
        return QueueMove(target, queue.toMutableList().apply { add(target, removeAt(index)) })
    }

    /**
     * The positions of the current entry and the [count] after it, in a queue of [size]: with
     * [repeatAll] they go on from the start, each only once.
     */
    fun ahead(
        index: Int,
        size: Int,
        repeatAll: Boolean,
        count: Int,
    ): List<Int> = (0..count)
        .mapNotNull { step ->
            val i = index + step
            when {
                i < size -> i
                repeatAll -> i % size
                else -> null
            }
        }
        .distinct()
}
