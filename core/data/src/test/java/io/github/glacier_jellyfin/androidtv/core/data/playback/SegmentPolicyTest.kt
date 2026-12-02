package io.github.glacier_jellyfin.androidtv.core.data.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SegmentPolicyTest {

    private val recap = MediaSegment(SegmentKind.Recap, 2_000, 46_000)
    private val intro = MediaSegment(SegmentKind.Intro, 50_000, 138_000)
    private val ad = MediaSegment(SegmentKind.Commercial, 1_320_000, 1_380_000)
    private val outro = MediaSegment(SegmentKind.Outro, 2_680_000, 2_832_000)
    private val segments = listOf(recap, intro, ad, outro)
    private val policy = SegmentPolicy()

    @Test
    fun `finds the segment at the position`() {
        assertEquals(intro, policy.active(segments, 50_000))
        assertEquals(intro, policy.active(segments, 137_999))
        assertNull(policy.active(segments, 138_000))
        assertNull(policy.active(segments, 48_000))
    }

    @Test
    fun `ignores segments set to no action`() {
        assertNull(policy.active(segments, 1_350_000))
    }

    @Test
    fun `up next with credits starts at the outro`() {
        assertEquals(2_680_000L, policy.upNextAtMs(segments, 2_832_000))
    }

    @Test
    fun `up next waits for the last of several credits`() {
        val segments = listOf(
            intro,
            MediaSegment(SegmentKind.Outro, 1_290_000, 1_350_000),
            MediaSegment(SegmentKind.Outro, 1_380_000, 1_420_000),
        )
        assertEquals(1_380_000L, policy.upNextAtMs(segments, 1_425_000))
    }

    @Test
    fun `up next shows in the last seconds when a scene follows the credits`() {
        val segments = listOf(intro, MediaSegment(SegmentKind.Outro, 1_290_000, 1_350_000))
        assertEquals(1_415_000L, policy.upNextAtMs(segments, 1_425_000))
    }

    @Test
    fun `two outros from two plugins end at the chapter before the scene after the credits`() {
        val duration = 1_430_806L
        val chapters = listOf(0L, 190_982L, 705_997L, 1_290_998L, 1_381_005L)
        val merged = mergeOverlapping(
            listOf(
                MediaSegment(SegmentKind.Outro, 1_263_597, 1_326_400),
                MediaSegment(SegmentKind.Outro, 1_290_998, 1_430_806),
            ),
        )
        val ended = endOutrosAtChapters(merged, chapters, duration)
        assertEquals(listOf(MediaSegment(SegmentKind.Outro, 1_263_597, 1_381_005)), ended)
        assertEquals(1_420_806L, policy.upNextAtMs(ended, duration))
    }

    @Test
    fun `an outro that does not reach the end of the file stays as it is`() {
        val outro = MediaSegment(SegmentKind.Outro, 1_263_597, 1_350_000)
        val chapters = listOf(0L, 1_300_000L)
        assertEquals(listOf(outro), endOutrosAtChapters(listOf(outro), chapters, 1_430_806))
    }

    @Test
    fun `an outro to the end stays as it is without a chapter in the allowed window`() {
        val outro = MediaSegment(SegmentKind.Outro, 1_263_597, 1_430_806)
        // Too close to the start of the credits and too close to the end of the file.
        val chapters = listOf(0L, 1_280_000L, 1_425_000L)
        assertEquals(listOf(outro), endOutrosAtChapters(listOf(outro), chapters, 1_430_806))
        assertEquals(listOf(outro), endOutrosAtChapters(listOf(outro), emptyList(), 1_430_806))
        assertEquals(listOf(outro), endOutrosAtChapters(listOf(outro), listOf(1_381_005L), 0))
    }

    @Test
    fun `up next without an outro falls back to 30 seconds before the end`() {
        assertEquals(2_802_000L, policy.upNextAtMs(listOf(intro), 2_832_000))
    }

    @Test
    fun `duplicate segments from two providers become one`() {
        val merged = mergeOverlapping(
            listOf(
                MediaSegment(SegmentKind.Outro, 1_371_000, 1_472_000),
                MediaSegment(SegmentKind.Intro, 23_000, 113_000),
                MediaSegment(SegmentKind.Intro, 21_000, 112_000),
                MediaSegment(SegmentKind.Outro, 1_370_000, 1_449_000),
                MediaSegment(SegmentKind.Preview, 1_459_000, 1_470_000),
            ),
        )
        assertEquals(
            listOf(
                MediaSegment(SegmentKind.Intro, 21_000, 113_000),
                MediaSegment(SegmentKind.Outro, 1_370_000, 1_472_000),
                MediaSegment(SegmentKind.Preview, 1_459_000, 1_470_000),
            ),
            merged,
        )
    }

    @Test
    fun `up next honours a fixed lead time and off`() {
        assertEquals(2_822_000L, policy.copy(upNext = UpNextMode.Before(10_000)).upNextAtMs(segments, 2_832_000))
        assertNull(policy.copy(upNext = UpNextMode.Off).upNextAtMs(segments, 2_832_000))
        assertNull(policy.upNextAtMs(segments, 0))
    }
}
