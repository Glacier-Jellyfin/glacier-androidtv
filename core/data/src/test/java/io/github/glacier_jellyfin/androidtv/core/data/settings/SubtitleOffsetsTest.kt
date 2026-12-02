package io.github.glacier_jellyfin.androidtv.core.data.settings

import androidx.datastore.core.CorruptionException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleOffsetsTest {

    private fun SubtitleOffsetState.keys() = entries.map { it.key }

    @Test
    fun `a set offset is read back and an unknown key gives 0`() {
        val state = SubtitleOffsetState().withOffset("a/3", 400)
        assertEquals(400L, state.offsetOf("a/3"))
        assertEquals(0L, state.offsetOf("a/4"))
    }

    @Test
    fun `setting 0 removes the entry`() {
        val state = SubtitleOffsetState().withOffset("a/3", 400).withOffset("a/3", 0)
        assertEquals(emptyList<SubtitleOffsetEntry>(), state.entries)
        assertEquals(0L, state.offsetOf("a/3"))
    }

    @Test
    fun `setting a key again replaces it and makes it the most recent`() {
        val state = SubtitleOffsetState().withOffset("a", 1).withOffset("b", 2).withOffset("a", 3)
        assertEquals(listOf("b", "a"), state.keys())
        assertEquals(3L, state.offsetOf("a"))
    }

    @Test
    fun `the 501st entry drops the least recently set one`() {
        var state = SubtitleOffsetState()
        repeat(MAX_SUBTITLE_OFFSET_ENTRIES) { state = state.withOffset("k$it", 100) }
        assertEquals(MAX_SUBTITLE_OFFSET_ENTRIES, state.entries.size)
        state = state.withOffset("new", 100)
        assertEquals(MAX_SUBTITLE_OFFSET_ENTRIES, state.entries.size)
        assertEquals(0L, state.offsetOf("k0"))
        assertEquals(100L, state.offsetOf("k1"))
        assertEquals("new", state.keys().last())
    }

    @Test
    fun `setting an old key again protects it from being dropped`() {
        var state = SubtitleOffsetState()
        repeat(MAX_SUBTITLE_OFFSET_ENTRIES) { state = state.withOffset("k$it", 100) }
        state = state.withOffset("k0", 200).withOffset("new", 100)
        assertEquals(200L, state.offsetOf("k0"))
        assertEquals(0L, state.offsetOf("k1"))
    }

    @Test
    fun `offsets are clamped to 30 seconds either way`() {
        val state = SubtitleOffsetState().withOffset("a", 99_000).withOffset("b", -99_000)
        assertEquals(30_000L, state.offsetOf("a"))
        assertEquals(-30_000L, state.offsetOf("b"))
    }

    @Test
    fun `the key is the media source id and the stream index`() {
        assertEquals("src/5", SubtitleOffsetKey("src", 5).stored)
    }

    @Test
    fun `offsets survive a round trip`() = runTest {
        val state = SubtitleOffsetState().withOffset("a/1", 400).withOffset("b/2", -1_500)
        val out = ByteArrayOutputStream()
        SubtitleOffsetSerializer.writeTo(state, out)
        assertEquals(state, SubtitleOffsetSerializer.readFrom(ByteArrayInputStream(out.toByteArray())))
    }

    @Test
    fun `an empty file gives the default`() = runTest {
        assertEquals(SubtitleOffsetState(), SubtitleOffsetSerializer.readFrom(ByteArrayInputStream("  ".toByteArray())))
    }

    @Test
    fun `unknown fields are ignored`() = runTest {
        val json = """{"entries":[{"key":"a/1","offsetMs":400,"future":1}],"other":2}"""
        val state = SubtitleOffsetSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
        assertEquals(400L, state.offsetOf("a/1"))
    }

    @Test
    fun `a corrupt file is reported as corruption`() = runTest {
        val failure = runCatching {
            SubtitleOffsetSerializer.readFrom(ByteArrayInputStream("{not json".toByteArray()))
        }.exceptionOrNull()
        assertTrue(failure is CorruptionException)
    }
}
