package io.github.glacier_jellyfin.androidtv.core.player

import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CueTimelineTest {

    private fun seconds(s: Long) = s * C.MICROS_PER_SECOND

    private fun replacing() = CueTimeline<String>(replace = true)

    private fun merging() = CueTimeline<String>(replace = false)

    @Test
    fun replaceShowsTheLatestEntryUntilItsEnd() {
        val timeline = replacing()
        timeline.add(seconds(1), seconds(2), "a")
        timeline.add(seconds(5), seconds(1), "b")
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(0)))
        assertEquals(listOf("a"), timeline.cuesAt(seconds(1)))
        assertEquals(listOf("a"), timeline.cuesAt(seconds(3) - 1))
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(3)))
        assertEquals(listOf("b"), timeline.cuesAt(seconds(5)))
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(6)))
    }

    @Test
    fun replaceEntryWithoutEndLastsUntilTheNextStart() {
        val timeline = replacing()
        timeline.add(seconds(1), C.TIME_UNSET, "a")
        assertEquals(listOf("a"), timeline.cuesAt(seconds(1000)))
        timeline.add(seconds(4), C.TIME_UNSET, "b")
        assertEquals(listOf("a"), timeline.cuesAt(seconds(3)))
        assertEquals(listOf("b"), timeline.cuesAt(seconds(4)))
    }

    @Test
    fun replaceEntryCutShortByTheNextStart() {
        val timeline = replacing()
        timeline.add(seconds(1), seconds(10), "a")
        timeline.add(seconds(3), seconds(1), "b")
        assertEquals(listOf("a"), timeline.cuesAt(seconds(2)))
        assertEquals(listOf("b"), timeline.cuesAt(seconds(3)))
        // Whatever came before is not shown again after the later one ends.
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(5)))
    }

    @Test
    fun replaceEntryWithoutCuesEndsWhatCameBefore() {
        val timeline = CueTimeline<List<String>>(replace = true)
        timeline.add(seconds(1), C.TIME_UNSET, listOf("a"))
        timeline.add(seconds(2), C.TIME_UNSET, emptyList())
        assertEquals(listOf(listOf("a")), timeline.cuesAt(seconds(1)))
        assertEquals(listOf(emptyList<String>()), timeline.cuesAt(seconds(2)))
    }

    @Test
    fun mergeShowsOverlappingEntriesTogether() {
        val timeline = merging()
        timeline.add(seconds(1), seconds(5), "a")
        timeline.add(seconds(3), seconds(1), "b")
        assertEquals(listOf("a"), timeline.cuesAt(seconds(2)))
        assertEquals(listOf("a", "b"), timeline.cuesAt(seconds(3)))
        assertEquals(listOf("a"), timeline.cuesAt(seconds(4)))
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(6)))
    }

    @Test
    fun mergeOrdersSameStartWithTheLongerFirst() {
        val timeline = merging()
        timeline.add(seconds(1), seconds(1), "short")
        timeline.add(seconds(1), seconds(5), "long")
        assertEquals(listOf("long", "short"), timeline.cuesAt(seconds(1)))
    }

    @Test
    fun mergeEntryWithoutEndLastsUntilTheNextStart() {
        val timeline = merging()
        timeline.add(seconds(1), C.TIME_UNSET, "a")
        timeline.add(seconds(4), seconds(1), "b")
        assertEquals(listOf("a"), timeline.cuesAt(seconds(3)))
        assertEquals(listOf("b"), timeline.cuesAt(seconds(4)))
    }

    @Test
    fun entriesAddedOutOfOrderAreSorted() {
        val timeline = replacing()
        timeline.add(seconds(5), seconds(1), "b")
        timeline.add(seconds(1), seconds(1), "a")
        assertEquals(listOf("a"), timeline.cuesAt(seconds(1)))
        assertEquals(listOf("b"), timeline.cuesAt(seconds(5)))
    }

    @Test
    fun activeIdsOnlyChangeWhenTheSetChanges() {
        val timeline = replacing()
        timeline.add(seconds(1), seconds(2), "a")
        val first = timeline.activeIdsAt(seconds(1))
        assertEquals(first, timeline.activeIdsAt(seconds(2)))
        assertTrue(first != timeline.activeIdsAt(seconds(3)))
    }

    @Test
    fun positiveOffsetShowsLaterAndNegativeEarlier() {
        val timeline = replacing()
        timeline.add(seconds(10), seconds(2), "a")
        val later = seconds(3)
        // Render time is position - offset: 3 s later means the cue is on screen from 13 s.
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(12) - later))
        assertEquals(listOf("a"), timeline.cuesAt(seconds(13) - later))
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(15) - later))
        val earlier = -seconds(3)
        assertEquals(listOf("a"), timeline.cuesAt(seconds(7) - earlier))
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(6) - earlier))
    }

    @Test
    fun historyKeepsWhatAnOffsetMayNeedAgain() {
        val timeline = replacing()
        timeline.add(seconds(80), seconds(2), "twenty seconds old")
        timeline.add(seconds(60), seconds(2), "forty seconds old")
        val position = seconds(100)
        timeline.discardBefore(position - seconds(31))
        // An offset of 20 s later shows the old cue at the position again: render time 81 s is 100 s minus 19 s.
        assertEquals(listOf("twenty seconds old"), timeline.cuesAt(position - seconds(19)))
        assertEquals(1, timeline.size)
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(61)))
    }

    @Test
    fun discardKeepsAnEntryThatIsStillOnScreen() {
        val timeline = replacing()
        timeline.add(seconds(1), C.TIME_UNSET, "open")
        timeline.discardBefore(seconds(500))
        assertEquals(listOf("open"), timeline.cuesAt(seconds(500)))
    }

    @Test
    fun dropFromRemovesWhatEndsAfterTheTime() {
        val timeline = replacing()
        timeline.add(seconds(1), seconds(2), "ended")
        timeline.add(seconds(8), seconds(4), "on screen")
        timeline.add(seconds(20), seconds(1), "future")
        timeline.dropFrom(seconds(10))
        assertEquals(1, timeline.size)
        assertEquals(listOf("ended"), timeline.cuesAt(seconds(2)))
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(9)))
    }

    @Test
    fun dropFromEndsAnEntryWithoutEndWhereItsSuccessorStarted() {
        val timeline = replacing()
        timeline.add(seconds(1), C.TIME_UNSET, "a")
        timeline.add(seconds(5), C.TIME_UNSET, "b")
        timeline.dropFrom(seconds(10))
        assertEquals(listOf("a"), timeline.cuesAt(seconds(4)))
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(6)))
    }

    @Test
    fun nextChangeTellsWhenTheOutputChangesAgain() {
        val timeline = replacing()
        timeline.add(seconds(1), seconds(2), "a")
        timeline.add(seconds(5), seconds(1), "b")
        assertEquals(seconds(1), timeline.nextChangeUs(0))
        assertEquals(seconds(3), timeline.nextChangeUs(seconds(1)))
        assertEquals(seconds(5), timeline.nextChangeUs(seconds(3)))
        assertEquals(seconds(6), timeline.nextChangeUs(seconds(5)))
        assertEquals(C.TIME_END_OF_SOURCE, timeline.nextChangeUs(seconds(6)))
    }

    @Test
    fun clearEmptiesTheTimeline() {
        val timeline = replacing()
        timeline.add(seconds(1), seconds(2), "a")
        timeline.clear()
        assertEquals(0, timeline.size)
        assertEquals(emptyList<String>(), timeline.cuesAt(seconds(1)))
    }
}
