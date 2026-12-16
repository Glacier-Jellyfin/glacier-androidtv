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
    const val BASE_URL = "https://github.com/Glacier-Jellyfin/glacier-geodata/releases/download/geodata-2026-12/"

    val ALL: List<GeoPack> = listOf(
        GeoPack(
            level = 15_000,
            file = "places-15000.bin.gz",
            sha256 = "521df013d5c2eec8654610329cc200c99909bd49fe5948a919f65416287cfee1",
            size = 883_334L,
            rawSize = 1_911_194L,
        ),
        GeoPack(
            level = 5_000,
            language = "en",
            file = "places-5000-en.bin.gz",
            sha256 = "ccf62294bd5d610410b65544ac818913d79a827c44c1432da26507ed4222853e",
            size = 1_194_179L,
            rawSize = 2_465_495L,
        ),
        GeoPack(
            level = 5_000,
            language = "de",
            file = "places-5000-de.bin.gz",
            sha256 = "909f61f19f3da34f5598015e2cf244c381b6b91b6333bf47ef6074e28ca5c8d7",
            size = 1_194_660L,
            rawSize = 2_467_174L,
        ),
        GeoPack(
            level = 5_000,
            language = "es",
            file = "places-5000-es.bin.gz",
            sha256 = "e2e5cef06b776c1227211d5ecb931b8580c12493ac3eed1a663961dd3d029d6e",
            size = 1_187_178L,
            rawSize = 2_451_766L,
        ),
        GeoPack(
            level = 5_000,
            language = "fr",
            file = "places-5000-fr.bin.gz",
            sha256 = "59880e875fb0e939e9806e0f37aadfaf1eb3acba0a2ab6f3857a443dd7d5ea8f",
            size = 1_187_450L,
            rawSize = 2_451_881L,
        ),
        GeoPack(
            level = 5_000,
            language = "it",
            file = "places-5000-it.bin.gz",
            sha256 = "eb44b773eb120ddb654360803b1cfebbf5931c47575e70362b5322903f4d4eed",
            size = 1_171_674L,
            rawSize = 2_420_405L,
        ),
        GeoPack(
            level = 5_000,
            language = "nl",
            file = "places-5000-nl.bin.gz",
            sha256 = "afc4c998e0161329833165a53b75c8b244ba1986b9334a763220a4eba0f34e95",
            size = 1_171_580L,
            rawSize = 2_419_319L,
        ),
        GeoPack(
            level = 5_000,
            language = "pt",
            file = "places-5000-pt.bin.gz",
            sha256 = "19f7ceaf0246e1b0301a6926d0d8883813bf6ea2cbea5b4e703b632851359359",
            size = 1_177_062L,
            rawSize = 2_429_956L,
        ),
        GeoPack(
            level = 1_000,
            language = "en",
            file = "places-1000-en.bin.gz",
            sha256 = "aa425245d03b69ad671886693f2bc9d203cc5c27860df426e7b3bc1b45f021a7",
            size = 2_671_877L,
            rawSize = 5_341_378L,
        ),
        GeoPack(
            level = 1_000,
            language = "de",
            file = "places-1000-de.bin.gz",
            sha256 = "6bc7604923562edd3d5abe2e17e7a237efda02858ac483180c65f0610c268001",
            size = 2_670_056L,
            rawSize = 5_339_041L,
        ),
        GeoPack(
            level = 1_000,
            language = "es",
            file = "places-1000-es.bin.gz",
            sha256 = "f1ed800a26dfb3a477be60ad965467abec6c025e7b9b49bcc96164bebad2770b",
            size = 2_658_280L,
            rawSize = 5_315_654L,
        ),
        GeoPack(
            level = 1_000,
            language = "fr",
            file = "places-1000-fr.bin.gz",
            sha256 = "d5dfb55ff2d4b39eda0549b2436963a72d35a9553332bd812810497093d063e3",
            size = 2_658_598L,
            rawSize = 5_314_886L,
        ),
        GeoPack(
            level = 1_000,
            language = "it",
            file = "places-1000-it.bin.gz",
            sha256 = "6039e2adcf808799a964097c71a2e7dbda49ba27cc8642f78e553ee084e5f1eb",
            size = 2_635_374L,
            rawSize = 5_272_434L,
        ),
        GeoPack(
            level = 1_000,
            language = "nl",
            file = "places-1000-nl.bin.gz",
            sha256 = "40643765e24a8c23bd078604cbf69c7d3536dd7d3a235cad7676a4b2876a65e1",
            size = 2_636_945L,
            rawSize = 5_274_430L,
        ),
        GeoPack(
            level = 1_000,
            language = "pt",
            file = "places-1000-pt.bin.gz",
            sha256 = "13463f5e58e420841b93327e2d478f1d3fc1b1ae45c98fdfebf5d2b984ff306e",
            size = 2_641_068L,
            rawSize = 5_283_022L,
        ),
        GeoPack(
            level = 500,
            language = "en",
            file = "places-500-en.bin.gz",
            sha256 = "d4a8ecbbd0b32bbdde2f96c940ffe39ba0713b748084d4583bb79b30c491242b",
            size = 3_250_775L,
            rawSize = 6_488_253L,
        ),
        GeoPack(
            level = 500,
            language = "de",
            file = "places-500-de.bin.gz",
            sha256 = "cfea3b173cf13adbda95062739866b5105685ae4c5d6fee99d4f47604c34ec62",
            size = 3_245_016L,
            rawSize = 6_477_125L,
        ),
        GeoPack(
            level = 500,
            language = "es",
            file = "places-500-es.bin.gz",
            sha256 = "ca9295cd27272ae488fd5ebfddb865272edaf31ff24328f4dde2d7069dc757b7",
            size = 3_234_477L,
            rawSize = 6_456_658L,
        ),
        GeoPack(
            level = 500,
            language = "fr",
            file = "places-500-fr.bin.gz",
            sha256 = "1ec76af6a9286af383442308855d4627f7a837b675909c1f9b3e80dd631305ae",
            size = 3_233_131L,
            rawSize = 6_452_570L,
        ),
        GeoPack(
            level = 500,
            language = "it",
            file = "places-500-it.bin.gz",
            sha256 = "5145b335323ee19f301ff677a0fcf969ac62c84302169de1515214a79ba11f2b",
            size = 3_207_254L,
            rawSize = 6_404_711L,
        ),
        GeoPack(
            level = 500,
            language = "nl",
            file = "places-500-nl.bin.gz",
            sha256 = "79c20c54ed5658b04e191d8f77d5584edda81286aa1b5d7e7e1cba998a82f00d",
            size = 3_209_675L,
            rawSize = 6_408_502L,
        ),
        GeoPack(
            level = 500,
            language = "pt",
            file = "places-500-pt.bin.gz",
            sha256 = "049ed3fd6f66d3ea25738ce3628bf3d1c08bd31576eb15587b1736f9fd0574e2",
            size = 3_212_422L,
            rawSize = 6_415_049L,
        ),
        GeoPack(
            level = 0,
            language = "en",
            file = "places-all-en.bin.gz",
            sha256 = "7f322d3fa130f1e0653c2d15e1dc364fde218821966adfa28a9ef1bf37fadd4e",
            size = 56_679_526L,
            rawSize = 119_396_638L,
        ),
        GeoPack(
            level = 0,
            language = "de",
            file = "places-all-de.bin.gz",
            sha256 = "48aebd42dd333b5ea2b1300d8e167e1cfac0899e7b00acbd457fc8737ae3003d",
            size = 56_501_517L,
            rawSize = 119_053_792L,
        ),
        GeoPack(
            level = 0,
            language = "es",
            file = "places-all-es.bin.gz",
            sha256 = "5d95716046c89e8089790343dbd894a3eaebad51e5b7be4b73f6cde402cdcbdd",
            size = 56_576_838L,
            rawSize = 119_196_536L,
        ),
        GeoPack(
            level = 0,
            language = "fr",
            file = "places-all-fr.bin.gz",
            sha256 = "e20a4230747415fb8b7570b95efb9a0abacdf7b360cf3082053f9d7d0999840c",
            size = 56_488_174L,
            rawSize = 119_029_197L,
        ),
        GeoPack(
            level = 0,
            language = "it",
            file = "places-all-it.bin.gz",
            sha256 = "edb027a0805b7318066e0e558d7512ed57cdce9ea7aa8b69df1ba35bf2685392",
            size = 56_443_000L,
            rawSize = 118_951_897L,
        ),
        GeoPack(
            level = 0,
            language = "nl",
            file = "places-all-nl.bin.gz",
            sha256 = "11ee0001146fe431abf0ccf751043769a7d7652b9e7758814ab7d416f4aeca57",
            size = 56_464_830L,
            rawSize = 118_986_587L,
        ),
        GeoPack(
            level = 0,
            language = "pt",
            file = "places-all-pt.bin.gz",
            sha256 = "1e6766fff3e4b6e30e4a32b7554cd821bdb82b1b98ef999aa17d8c8d7667eb0b",
            size = 56_446_110L,
            rawSize = 118_951_356L,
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
