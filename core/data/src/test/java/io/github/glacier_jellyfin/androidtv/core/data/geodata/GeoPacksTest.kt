package io.github.glacier_jellyfin.androidtv.core.data.geodata

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoPacksTest {

    /** The languages of the pinned release (format v2). */
    private val pinnedLanguages = listOf("en", "de", "es", "fr", "it", "nl", "pt")

    /** The languages of the packs the geodata writer makes in format v3. */
    private val languages = pinnedLanguages + listOf("pl", "hu", "ro", "zh")

    @Test
    fun `the offered levels are fixed`() {
        assertEquals(listOf(15_000, 5_000, 1_000, 500, 0), GeoPacks.LEVELS)
    }

    private fun perLanguage(): List<GeoPack> = GeoPacks.ALL.filter { it.level == GeoPacks.BUNDLED_LEVEL } +
        (GeoPacks.LEVELS - GeoPacks.BUNDLED_LEVEL).flatMap { level ->
            val name = if (level == 0) "all" else level.toString()
            languages.map { GeoPack(level, it, "places-$name-$it.bin.gz", "x", 1, 1) }
        }

    @Test
    fun `the pinned table is well formed in either shape`() {
        val bundled = GeoPacks.ALL.filter { it.level == GeoPacks.BUNDLED_LEVEL }
        assertEquals(listOf(null), bundled.map { it.language })
        assertEquals("places-15000.bin.gz", bundled.single().file)
        for (level in GeoPacks.LEVELS) {
            val ofLevel = GeoPacks.ALL.filter { it.level == level }
            val shape = ofLevel.map { it.language }
            assertTrue(shape == listOf(null) || shape == pinnedLanguages)
        }
        assertEquals(GeoPacks.ALL.size, GeoPacks.ALL.map { it.file }.toSet().size)
    }

    @Test
    fun `a multilingual entry serves every language`() {
        val table = listOf(GeoPack(level = 500, file = "places-500.bin.gz", sha256 = "x", size = 1, rawSize = 1))
        for (language in listOf("en", "de", "pt-BR", "ja", "")) {
            assertEquals("places-500.bin.gz", GeoPacks.packFor(500, language, table)?.file)
        }
    }

    @Test
    fun `the bundled level has the same pack for every language`() {
        val pack = GeoPacks.packFor(GeoPacks.BUNDLED_LEVEL, "de", perLanguage())
        assertNull(pack?.language)
        assertEquals(pack, GeoPacks.packFor(GeoPacks.BUNDLED_LEVEL, "ja", perLanguage()))
        assertEquals(pack, GeoPacks.packFor(GeoPacks.BUNDLED_LEVEL, "pt-BR", perLanguage()))
    }

    @Test
    fun `a per-language level has the pack of the language`() {
        for (language in languages) {
            val pack = GeoPacks.packFor(1_000, language, perLanguage())
            assertEquals(language, pack?.language)
            assertEquals(1_000, pack?.level)
        }
        assertEquals("places-all-fr.bin.gz", GeoPacks.packFor(0, "fr", perLanguage())?.file)
    }

    @Test
    fun `both Portuguese variants and a region suffix give the pt pack`() {
        assertEquals("pt", GeoPacks.packFor(500, "pt-BR", perLanguage())?.language)
        assertEquals("pt", GeoPacks.packFor(500, "pt-PT", perLanguage())?.language)
        assertEquals("pt", GeoPacks.packFor(500, "pt_PT", perLanguage())?.language)
        assertEquals("de", GeoPacks.packFor(500, "DE", perLanguage())?.language)
    }

    @Test
    fun `a language without a pack gives English`() {
        assertEquals("en", GeoPacks.packFor(5_000, "ja", perLanguage())?.language)
        assertEquals("en", GeoPacks.packFor(5_000, "", perLanguage())?.language)
    }

    @Test
    fun `the pinned release has no pack for the new languages and gives English`() {
        for (language in listOf("pl", "hu", "ro", "zh", "zh-CN", "zh-Hans-CN")) {
            for (level in GeoPacks.LEVELS - GeoPacks.BUNDLED_LEVEL) {
                assertEquals("$language $level", "en", GeoPacks.packFor(level, language)?.language)
            }
            assertNull(GeoPacks.packFor(GeoPacks.BUNDLED_LEVEL, language)?.language)
        }
    }

    @Test
    fun `new languages have their own pack once the release has them`() {
        for (language in listOf("pl", "hu", "ro", "zh")) {
            assertEquals(language, GeoPacks.packFor(500, language, perLanguage())?.language)
        }
        assertEquals("zh", GeoPacks.packFor(500, "zh-CN", perLanguage())?.language)
        assertEquals("zh", GeoPacks.packFor(500, "zh_CN", perLanguage())?.language)
        assertEquals("zh", GeoPacks.packFor(500, "zh-Hans-CN", perLanguage())?.language)
        assertEquals("zh", GeoPacks.packFor(500, "zh-Hans-SG", perLanguage())?.language)
        assertEquals("zh", GeoPacks.packFor(500, "zh-Hans-HK", perLanguage())?.language)
    }

    @Test
    fun `Traditional Chinese does not get the Simplified pack`() {
        for (tag in listOf("zh-Hant", "zh-Hant-TW", "zh-TW", "zh-HK", "zh-MO", "zh_TW", "zh-Latn")) {
            assertEquals(tag, "en", GeoPacks.packFor(5_000, tag, perLanguage())?.language)
        }
    }

    @Test
    fun `the default locale of a Traditional Chinese device gives English`() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("zh-TW"))
            assertEquals("en", GeoPacks.packFor(1_000, packs = perLanguage())?.language)
            Locale.setDefault(Locale.forLanguageTag("zh-Hans-CN"))
            assertEquals("zh", GeoPacks.packFor(1_000, packs = perLanguage())?.language)
            // The language alone would say zh for both.
            assertEquals("zh", Locale.forLanguageTag("zh-TW").language)
        } finally {
            Locale.setDefault(saved)
        }
    }

    @Test
    fun `Simplified Chinese is told by script, else by region`() {
        fun simplified(tag: String) = PackLanguage.isSimplifiedChinese(Locale.forLanguageTag(tag))
        for (tag in listOf("zh", "zh-CN", "zh-SG", "zh-Hans", "zh-Hans-CN", "zh-Hans-HK", "zh-Hans-TW")) {
            assertTrue(tag, simplified(tag))
        }
        for (tag in listOf("zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-CN", "zh-Hant-TW", "zh-Latn", "ja", "en")) {
            assertTrue(tag, !simplified(tag))
        }
    }

    @Test
    fun `the default language is the default locale`() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("nl-BE"))
            assertEquals("nl", GeoPacks.packFor(1_000, packs = perLanguage())?.language)
        } finally {
            Locale.setDefault(saved)
        }
    }

    @Test
    fun `a level without a pack has none`() {
        assertNull(GeoPacks.packFor(300, "en", perLanguage()))
    }

    @Test
    fun `packs are searched in the given list`() {
        val list = listOf(
            GeoPack(level = 500, language = "en", file = "a", sha256 = "x", size = 1, rawSize = 1),
            GeoPack(level = 500, language = "de", file = "b", sha256 = "y", size = 1, rawSize = 1),
        )
        assertEquals("b", GeoPacks.packFor(500, "de", list)?.file)
        assertEquals("a", GeoPacks.packFor(500, "fr", list)?.file)
        assertTrue(GeoPacks.packFor(1_000, "de", list) == null)
    }

    @Test
    fun `off stays off`() {
        assertNull(GeoPacks.normalize(null))
    }

    @Test
    fun `a level with a pack stays`() {
        assertEquals(15_000, GeoPacks.normalize(15_000))
        assertEquals(500, GeoPacks.normalize(500))
        assertEquals(0, GeoPacks.normalize(0))
    }

    @Test
    fun `a removed level maps to the next coarser pack`() {
        assertEquals(500, GeoPacks.normalize(300))
    }

    @Test
    fun `a level above every pack maps to the bundled one`() {
        assertEquals(GeoPacks.BUNDLED_LEVEL, GeoPacks.normalize(20_000))
    }
}
