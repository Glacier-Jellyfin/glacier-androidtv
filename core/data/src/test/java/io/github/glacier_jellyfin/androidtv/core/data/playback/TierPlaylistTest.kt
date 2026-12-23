package io.github.glacier_jellyfin.androidtv.core.data.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TierPlaylistTest {
    private val master = "http://server/jellyfin/videos/abc/master.m3u8?api=1"
    private val hd = StreamBudget.Resolution(height = 1080, bitrate = 8_000_000, expected = 8_000_000, width = 1920)
    private val small = StreamBudget.Resolution(height = 720, bitrate = 4_000_000, expected = 4_000_000)

    private fun parse(
        vararg lines: String,
        main: Boolean = false,
        resolution: StreamBudget.Resolution? = null,
    ) = parseTier(master, lines.toList(), main, "1080p", resolution)

    private fun tier(
        name: String,
        bandwidth: Long,
        codec: String? = "hvc1",
        main: Boolean = false,
        session: String? = "s-$name",
        height: Int? = null,
        resolution: StreamBudget.Resolution? = null,
    ) = Tier(
        info = "#EXT-X-STREAM-INF:BANDWIDTH=$bandwidth,NAME=$name",
        url = "http://server/$name.m3u8",
        bandwidth = bandwidth,
        codec = codec,
        main = main,
        height = height,
        playSessionId = session,
        resolution = resolution,
    )

    @Test
    fun `everything the variant says is read and a relative address is made absolute`() {
        val info = "#EXT-X-STREAM-INF:BANDWIDTH=8000000,AVERAGE-BANDWIDTH=7000000," +
            """CODECS="hvc1.2.4.L150,mp4a.40.2",RESOLUTION=1920x800"""
        val tier = parse("#EXTM3U", info, "main.m3u8?a=1&PlaySessionId=abc&b=2", main = true, resolution = hd)!!
        assertEquals(info, tier.info)
        assertEquals("http://server/jellyfin/videos/abc/main.m3u8?a=1&PlaySessionId=abc&b=2", tier.url)
        assertEquals(8_000_000L, tier.bandwidth)
        assertEquals("hvc1", tier.codec)
        assertEquals(true, tier.main)
        assertEquals(800, tier.height)
        assertEquals("abc", tier.playSessionId)
        assertEquals(hd, tier.resolution)
    }

    @Test
    fun `an absolute variant address stays`() {
        val tier = parse("#EXT-X-STREAM-INF:BANDWIDTH=1", "https://other/x.m3u8?playsessionid=xyz")!!
        assertEquals("https://other/x.m3u8?playsessionid=xyz", tier.url)
        assertEquals("xyz", tier.playSessionId)
    }

    @Test
    fun `what the variant does not say is missing`() {
        val tier = parse("#EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=7000000", "main.m3u8")!!
        assertEquals(0L, tier.bandwidth)
        assertNull(tier.codec)
        assertNull(tier.height)
        assertNull(tier.playSessionId)
        assertNull(tier.resolution)
        assertEquals(false, tier.main)
    }

    @Test
    fun `the subtitle group is removed from the line`() {
        val tier = parse("""#EXT-X-STREAM-INF:BANDWIDTH=5,SUBTITLES="subs",RESOLUTION=1280x720""", "main.m3u8")!!
        assertEquals("#EXT-X-STREAM-INF:BANDWIDTH=5,RESOLUTION=1280x720", tier.info)
    }

    @Test
    fun `comments and empty lines before the address are skipped`() {
        val tier = parse("#EXT-X-STREAM-INF:BANDWIDTH=5", "#a comment", "", "#another", "main.m3u8")!!
        assertEquals("http://server/jellyfin/videos/abc/main.m3u8", tier.url)
    }

    @Test
    fun `a playlist without a variant gives no tier`() {
        assertNull(parse())
        assertNull(parse("#EXTM3U", "main.m3u8"))
        assertNull(parse("#EXTM3U", "#EXT-X-STREAM-INF:BANDWIDTH=5", "#a comment", ""))
    }

    @Test
    fun `the tiers are joined into one playlist with their maps`() {
        val ladder = joinTiers(
            listOf(
                tier("a", 8_000_000, main = true, height = 800, resolution = hd),
                tier("b", 4_000_000, session = null, height = null, resolution = small),
                tier("c", 2_000_000),
            ),
        )!!
        assertEquals(
            listOf(
                "#EXTM3U",
                "#EXT-X-INDEPENDENT-SEGMENTS",
                "#EXT-X-STREAM-INF:BANDWIDTH=8000000,NAME=a",
                "http://server/a.m3u8",
                "#EXT-X-STREAM-INF:BANDWIDTH=4000000,NAME=b",
                "http://server/b.m3u8",
                "#EXT-X-STREAM-INF:BANDWIDTH=2000000,NAME=c",
                "http://server/c.m3u8",
            ).joinToString("") { "$it\n" },
            ladder.playlist,
        )
        assertEquals(mapOf(8_000_000 to "s-a", 2_000_000 to "s-c"), ladder.sessions)
        assertEquals(mapOf(8_000_000 to hd, 4_000_000 to small), ladder.resolutions)
        assertEquals(mapOf(hd to 800, small to null), ladder.deliveredHeights)
    }

    @Test
    fun `only the tiers with the main tier's codec are joined`() {
        val ladder = joinTiers(
            listOf(tier("a", 3, codec = "avc1"), tier("b", 2, main = true), tier("c", 1)),
        )!!
        assertEquals(mapOf(2 to "s-b", 1 to "s-c"), ladder.sessions)
    }

    @Test
    fun `without the main tier the first one's codec counts`() {
        val ladder = joinTiers(
            listOf(tier("a", 3, codec = "avc1"), tier("b", 2), tier("c", 1, codec = "avc1")),
        )!!
        assertEquals(mapOf(3 to "s-a", 1 to "s-c"), ladder.sessions)
    }

    @Test
    fun `fewer than two fitting tiers are no ladder`() {
        assertNull(joinTiers(emptyList()))
        assertNull(joinTiers(listOf(tier("a", 1, main = true))))
        assertNull(joinTiers(listOf(tier("a", 2, main = true), tier("b", 1, codec = "avc1"))))
    }
}
