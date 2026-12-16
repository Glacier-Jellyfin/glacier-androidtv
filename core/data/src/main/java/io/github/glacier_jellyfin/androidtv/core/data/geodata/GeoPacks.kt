package io.github.glacier_jellyfin.androidtv.core.data.geodata

import java.util.Locale

/**
 * One place pack: the file of [level] (minimum inhabitants) as an asset of the geodata release.
 * [level] 0 is the finest pack, "All places", without a population filter.
 * [language] is the one language a downloadable pack holds (ISO 639-1, for example `de`). It is null for the bundled
 * pack of [GeoPacks.BUNDLED_LEVEL], which holds all languages.
 * [sha256] is the lower-case hex digest of the `.gz` file, [size] its length in bytes, [rawSize] the length of the
 * unpacked `.bin` (needed to check the free storage before the download).
 */
data class GeoPack(
    val level: Int,
    val language: String? = null,
    val file: String,
    val sha256: String,
    val size: Long,
    val rawSize: Long,
)

/**
 * The pinned table of place packs. Replace [ALL] and [BASE_URL] when a new geodata release is published (the script
 * `scripts/geodata/pin-release.py` does it); nothing else has to change. The packs are built and released by the repository Glacier-Jellyfin/glacier-geodata.
 *
 * A level has either one multilingual entry ([GeoPack.language] null, serves every UI language, downloaded once) or
 * one entry per language (the app downloads only the pack of the UI language). The bundled pack is multilingual. The
 * release pinned by `pin-release.py` has per-language entries for every level except the bundled one.
 */
object GeoPacks {

    /**
     * Directory of the geodata release; every [GeoPack.file] is an asset in it. The packs come from the releases
     * of Glacier-Jellyfin/glacier-geodata; the older release geodata-2026-11 of this repository stays for older
     * app versions.
     */
    const val BASE_URL = "https://github.com/Glacier-Jellyfin/glacier-geodata/releases/download/geodata-2026-12.1/"

    val ALL: List<GeoPack> = listOf(
        GeoPack(
            level = 15_000,
            file = "places-15000.bin.gz",
            sha256 = "a8f0ce2b28c67865083a22bd25bc795c66ceaa35c30c83206cf4ab8edcfe9081",
            size = 1_050_055L,
            rawSize = 2_241_720L,
        ),
        GeoPack(
            level = 5_000,
            language = "en",
            file = "places-5000-en.bin.gz",
            sha256 = "8853799a85173efb79627f28d48c82298f17b42f85556c2c7c9f401c110df061",
            size = 1_195_524L,
            rawSize = 2_466_192L,
        ),
        GeoPack(
            level = 5_000,
            language = "de",
            file = "places-5000-de.bin.gz",
            sha256 = "2cb04d830a4a0e762cd95d25a5383b1e730023acac0e4bb85c90358c2c733027",
            size = 1_196_049L,
            rawSize = 2_467_845L,
        ),
        GeoPack(
            level = 5_000,
            language = "es",
            file = "places-5000-es.bin.gz",
            sha256 = "66a16c8c65ab5d708081031002f00fa84066d0c0e3aa7ee316b3d58aee369d27",
            size = 1_188_359L,
            rawSize = 2_452_437L,
        ),
        GeoPack(
            level = 5_000,
            language = "fr",
            file = "places-5000-fr.bin.gz",
            sha256 = "369c47940b8ed1cc399639aefd2784d4380c43338540d723b37ee572dc3a0387",
            size = 1_188_674L,
            rawSize = 2_452_552L,
        ),
        GeoPack(
            level = 5_000,
            language = "it",
            file = "places-5000-it.bin.gz",
            sha256 = "62560f980ff3f89f2f724e4f6f301fe9cb2a9aee228d656e26d0483bf876d966",
            size = 1_172_328L,
            rawSize = 2_421_076L,
        ),
        GeoPack(
            level = 5_000,
            language = "nl",
            file = "places-5000-nl.bin.gz",
            sha256 = "bf6e0eec0c88f0928fff033797ae8c8cac33d5dd83ab73c9d1666ee89f8d6271",
            size = 1_172_268L,
            rawSize = 2_419_990L,
        ),
        GeoPack(
            level = 5_000,
            language = "pt",
            file = "places-5000-pt.bin.gz",
            sha256 = "60e70f9577ce20c5f4e6a39f1844812fa68188a814f2f7966af015520c6432d7",
            size = 1_177_918L,
            rawSize = 2_430_627L,
        ),
        GeoPack(
            level = 5_000,
            language = "pl",
            file = "places-5000-pl.bin.gz",
            sha256 = "e28fa3103dc25f69863a33f4aa50b3dc1974d603955e3da4737d72c3bb9c027a",
            size = 1_181_415L,
            rawSize = 2_438_418L,
        ),
        GeoPack(
            level = 5_000,
            language = "hu",
            file = "places-5000-hu.bin.gz",
            sha256 = "27626b8e73357d4dda17fe8869e2eac2552e3cdee0d3f7d6032da89a0731c6b1",
            size = 1_171_209L,
            rawSize = 2_419_685L,
        ),
        GeoPack(
            level = 5_000,
            language = "ro",
            file = "places-5000-ro.bin.gz",
            sha256 = "d5ad4daf6e94e49a2f60429d30866999ed693e1dd147e507672b6e69bf2f7e53",
            size = 1_166_301L,
            rawSize = 2_411_039L,
        ),
        GeoPack(
            level = 5_000,
            language = "zh",
            file = "places-5000-zh.bin.gz",
            sha256 = "6c1f4936937133ceb78593db0a9465f6a2b8a43c3bfbd474d0535c5fa571aee2",
            size = 1_341_486L,
            rawSize = 2_786_298L,
        ),
        GeoPack(
            level = 1_000,
            language = "en",
            file = "places-1000-en.bin.gz",
            sha256 = "b205c3276cdeb87ebd4e1adf8764463a25c308b601d70390b030a394896e53b0",
            size = 2_673_883L,
            rawSize = 5_342_577L,
        ),
        GeoPack(
            level = 1_000,
            language = "de",
            file = "places-1000-de.bin.gz",
            sha256 = "31090beca9832c35e08f637f5a6a396356bfa50d40730eeca42312f3dce4c481",
            size = 2_672_056L,
            rawSize = 5_340_192L,
        ),
        GeoPack(
            level = 1_000,
            language = "es",
            file = "places-1000-es.bin.gz",
            sha256 = "b16b17c7a6727c2751fa2831729950d60cb11860239a2713118bfbe3debc3199",
            size = 2_660_077L,
            rawSize = 5_316_805L,
        ),
        GeoPack(
            level = 1_000,
            language = "fr",
            file = "places-1000-fr.bin.gz",
            sha256 = "9ba82bc7108d31b2eb9fd4a854378894250d7495a504397451e19d822bd9e6ec",
            size = 2_660_310L,
            rawSize = 5_316_037L,
        ),
        GeoPack(
            level = 1_000,
            language = "it",
            file = "places-1000-it.bin.gz",
            sha256 = "39cdd48092039c017c91c7537e2bc2c785e95fb5ee7b43fa769c0d89da58b92d",
            size = 2_636_344L,
            rawSize = 5_273_585L,
        ),
        GeoPack(
            level = 1_000,
            language = "nl",
            file = "places-1000-nl.bin.gz",
            sha256 = "eababadc8d61e047fa7e907984fdf595d64185de3727ae1c79b13e930c35fcf8",
            size = 2_637_897L,
            rawSize = 5_275_581L,
        ),
        GeoPack(
            level = 1_000,
            language = "pt",
            file = "places-1000-pt.bin.gz",
            sha256 = "284425f3834452520780c4e5b9d4656a62ec7fc7b8913453b2621e5db02934c8",
            size = 2_642_375L,
            rawSize = 5_284_173L,
        ),
        GeoPack(
            level = 1_000,
            language = "pl",
            file = "places-1000-pl.bin.gz",
            sha256 = "3fbcc383e96d3a15052a92e0c44596034b9ce8b70598c1fb3ef5623a8df96620",
            size = 2_650_918L,
            rawSize = 5_298_806L,
        ),
        GeoPack(
            level = 1_000,
            language = "hu",
            file = "places-1000-hu.bin.gz",
            sha256 = "912cc69183aa077d374bba67c86a9a89a8a1254e77528aa2f78320cf77b0ac3b",
            size = 2_634_032L,
            rawSize = 5_271_530L,
        ),
        GeoPack(
            level = 1_000,
            language = "ro",
            file = "places-1000-ro.bin.gz",
            sha256 = "984191f5ca57cde2be6db8c097e2d1172dbf71d043dbef24a7473e22bc629bcb",
            size = 2_630_812L,
            rawSize = 5_264_356L,
        ),
        GeoPack(
            level = 1_000,
            language = "zh",
            file = "places-1000-zh.bin.gz",
            sha256 = "434ebf8899c41b583cfa51aa44e7710a746e19ad9bf5c33b13ccf88976d6e9fc",
            size = 2_986_174L,
            rawSize = 6_027_648L,
        ),
        GeoPack(
            level = 500,
            language = "en",
            file = "places-500-en.bin.gz",
            sha256 = "c9d41b4bd9828b26bb63ecfe9367757ce37eeb9942ef0da1835764c1861e0e04",
            size = 3_253_075L,
            rawSize = 6_489_844L,
        ),
        GeoPack(
            level = 500,
            language = "de",
            file = "places-500-de.bin.gz",
            sha256 = "5508d447ce99b76fa5a9770267b45d81b6e0fade93654880f721cef995be6a1c",
            size = 3_247_271L,
            rawSize = 6_478_668L,
        ),
        GeoPack(
            level = 500,
            language = "es",
            file = "places-500-es.bin.gz",
            sha256 = "dccf9f0b32210543cade8ca1a7719c9441a2a5c0ad86edf0c850d8605488e514",
            size = 3_236_812L,
            rawSize = 6_458_201L,
        ),
        GeoPack(
            level = 500,
            language = "fr",
            file = "places-500-fr.bin.gz",
            sha256 = "218c382235170ee0e957a6a0856444a8c3ea23b926ef14150ddb0e32855bc735",
            size = 3_235_177L,
            rawSize = 6_454_113L,
        ),
        GeoPack(
            level = 500,
            language = "it",
            file = "places-500-it.bin.gz",
            sha256 = "8052c85b3422b5743423fa44cbaef32393101200b11160f5f4a01fc6eef6cd1b",
            size = 3_208_395L,
            rawSize = 6_406_254L,
        ),
        GeoPack(
            level = 500,
            language = "nl",
            file = "places-500-nl.bin.gz",
            sha256 = "bd1094f4c8347551a0451bf93c7c3617489a1c2a3284f4941e6f05f6cf571834",
            size = 3_210_847L,
            rawSize = 6_410_045L,
        ),
        GeoPack(
            level = 500,
            language = "pt",
            file = "places-500-pt.bin.gz",
            sha256 = "336548792df6c1797183f64434d02c4d42ed62c0ed6b0c2518cd8f89b45bbcf7",
            size = 3_214_078L,
            rawSize = 6_416_592L,
        ),
        GeoPack(
            level = 500,
            language = "pl",
            file = "places-500-pl.bin.gz",
            sha256 = "5085b98313b29036a5f265e79021488366d86e4073eb08e011f4a0d6f14d55a2",
            size = 3_224_097L,
            rawSize = 6_433_395L,
        ),
        GeoPack(
            level = 500,
            language = "hu",
            file = "places-500-hu.bin.gz",
            sha256 = "209fc738d050298f7f9c958c82a03d58dacc538ebb95778474dcc08485101c86",
            size = 3_206_722L,
            rawSize = 6_405_529L,
        ),
        GeoPack(
            level = 500,
            language = "ro",
            file = "places-500-ro.bin.gz",
            sha256 = "53d77214bf9b73608be8777dcdce1ac6eb7ddc0ce37d469bbf71c4948586a6fe",
            size = 3_203_346L,
            rawSize = 6_398_059L,
        ),
        GeoPack(
            level = 500,
            language = "zh",
            file = "places-500-zh.bin.gz",
            sha256 = "0fa922f322fe83e6b8b6c949d7832976c877a62f5b9db6a3bb5675d23f126a7c",
            size = 3_591_972L,
            rawSize = 7_229_971L,
        ),
        GeoPack(
            level = 0,
            language = "en",
            file = "places-all-en.bin.gz",
            sha256 = "aae679f0fcf377b66d69915d5af886fef013fd022e9e585f4f0040b89fee4e34",
            size = 56_689_454L,
            rawSize = 119_398_905L,
        ),
        GeoPack(
            level = 0,
            language = "de",
            file = "places-all-de.bin.gz",
            sha256 = "7ed9cc7945d9cb30d934d8acd1406cba48d5296d4d3f24f392afed844ca47481",
            size = 56_504_125L,
            rawSize = 119_056_032L,
        ),
        GeoPack(
            level = 0,
            language = "es",
            file = "places-all-es.bin.gz",
            sha256 = "db110d22440f335677959ca4bcf2c39cb2c15d0939c13119f1ec5a100abd0015",
            size = 56_581_543L,
            rawSize = 119_198_776L,
        ),
        GeoPack(
            level = 0,
            language = "fr",
            file = "places-all-fr.bin.gz",
            sha256 = "f442e0288e6c248cc1501664d36610171ce372819d8eb84f985468a2d429f551",
            size = 56_491_173L,
            rawSize = 119_031_456L,
        ),
        GeoPack(
            level = 0,
            language = "it",
            file = "places-all-it.bin.gz",
            sha256 = "a16aa3f1b6e400b5ef9cee2f3bd4f2dbebef931edca4a7844313bfcc4599bd44",
            size = 56_445_234L,
            rawSize = 118_954_137L,
        ),
        GeoPack(
            level = 0,
            language = "nl",
            file = "places-all-nl.bin.gz",
            sha256 = "1343b9acd2f27161bc46fa0c190b33f5906cee29b240e836f7a075b48f4f5fe3",
            size = 56_467_098L,
            rawSize = 118_988_827L,
        ),
        GeoPack(
            level = 0,
            language = "pt",
            file = "places-all-pt.bin.gz",
            sha256 = "665ce678df885cc02b39be390b96d809cc1432ff0a649dcdac0be774dace6f0b",
            size = 56_447_364L,
            rawSize = 118_953_596L,
        ),
        GeoPack(
            level = 0,
            language = "pl",
            file = "places-all-pl.bin.gz",
            sha256 = "64b12e7965d7c2bb50a976f0eb30018719453b9dbb5530bc285e911cfbdbbf63",
            size = 56_459_356L,
            rawSize = 118_975_662L,
        ),
        GeoPack(
            level = 0,
            language = "hu",
            file = "places-all-hu.bin.gz",
            sha256 = "0dfa50ff122e16381a8e121337e4225d2b0180cd37cdec09c273f15242e4d362",
            size = 56_437_060L,
            rawSize = 118_944_821L,
        ),
        GeoPack(
            level = 0,
            language = "ro",
            file = "places-all-ro.bin.gz",
            sha256 = "6802026e596da1e472545c207f8dc85730b0ce14ccffcfa5dc9aa28eb2690d01",
            size = 56_434_639L,
            rawSize = 118_938_637L,
        ),
        GeoPack(
            level = 0,
            language = "zh",
            file = "places-all-zh.bin.gz",
            sha256 = "649064297eb3d001a18325867c98f6ea6a4046bebe0a4a1d65d89009590edd7f",
            size = 62_521_081L,
            rawSize = 131_238_985L,
        ),
    )

    /** The pack that is an asset of the APK (see [AssetPackSource]): only unpacked on the device, never downloaded. */
    const val BUNDLED_LEVEL = 15_000

    /** The language of the pack to download when the UI language has none. */
    const val FALLBACK_LANGUAGE = "en"

    /** The levels the setting offers, coarsest first. */
    val LEVELS: List<Int> get() = ALL.map { it.level }.distinct()

    /**
     * The pack of [level] for [language] (default: the UI language, which `UiLocale` sets as the default locale),
     * searched in [packs]. The bundled level has a single pack for every language. For any other level the pack of
     * the language is taken, `pt-BR` and `pt-PT` both give `pt`. A language without a pack gives
     * [FALLBACK_LANGUAGE]. [language] is a language tag, not just a code, because Chinese needs its script: `zh`,
     * `zh-CN` and `zh-Hans-SG` give `zh`, Traditional Chinese (`zh-Hant`, `zh-TW`) gives [FALLBACK_LANGUAGE] as well.
     * Null if the level has no pack.
     */
    fun packFor(
        level: Int,
        language: String = Locale.getDefault().toLanguageTag(),
        packs: List<GeoPack> = ALL,
    ): GeoPack? {
        val ofLevel = packs.filter { it.level == level }
        ofLevel.firstOrNull { it.language == null }?.let { return it }
        val code = baseLanguage(language)
        return ofLevel.firstOrNull { it.language == code } ?: ofLevel.firstOrNull { it.language == FALLBACK_LANGUAGE }
    }

    /** `pt-BR` and `pt_BR` give `pt`, `zh-Hans-CN` gives `zh`; the result is lower case (except for Traditional Chinese). */
    private fun baseLanguage(language: String): String = PackLanguage.of(language)

    /**
     * Maps a stored level to one that has a pack. `null` (off) stays `null` and a level with a pack stays as it is.
     * A level without a pack, for example 300 from an older version, becomes the finest pack that is coarser than it:
     * the smallest non-zero level that is at least the stored one. If there is none, it is [BUNDLED_LEVEL].
     */
    fun normalize(level: Int?): Int? = when {
        level == null -> null
        level in LEVELS -> level
        else -> LEVELS.filter { it != 0 && it >= level }.minOrNull() ?: BUNDLED_LEVEL
    }
}
