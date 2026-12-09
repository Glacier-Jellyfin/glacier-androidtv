package io.github.glacier_jellyfin.androidtv.core.data.geodata

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GeoDataManagerTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val level = MutableStateFlow<Int?>(15_000)

    private class Blob(val raw: ByteArray, val gz: ByteArray = TestPack.gzip(raw))

    // The bundled pack knows Munich, the downloaded ones Oslo, named after the language of the pack. A test can swap
    // the bytes (a new data release).
    private var bundledRaw = TestPack.build(listOf(TestPlace("Munich", 48.13743, 11.57549, "DE")), level = 15_000)
    private var bundledGz = TestPack.gzip(bundledRaw)
    private val finer = (LANGUAGES.associateWith { oslo(it, "Oslo ($it)") } + (MULTI to oslo("en", "Oslo (multi)")))
        .toMutableMap()
    private val networkOpened = ArrayList<String>()
    private val bundledOpened = ArrayList<String>()
    private var free = Long.MAX_VALUE
    private var failNetwork = false
    private var badChecksum = false
    private var uiLanguage = "en"

    // The table shape: one multilingual entry per level (language null, the pinned geodata-2026-11), or per language.
    private var multilingual = false

    // Downloads of these names wait until the latch is released.
    private val gates = HashMap<String, CountDownLatch>()

    private lateinit var dir: File
    private lateinit var manager: GeoDataManager

    private val settings = object : GeoDataSettings {
        override val level = this@GeoDataManagerTest.level

        override suspend fun currentLevel(): Int? = level.value

        override suspend fun setLevel(level: Int?) {
            this@GeoDataManagerTest.level.value = level
        }
    }

    @Before
    fun setUp() {
        dir = File(folder.root, "geodata")
        manager = newManager()
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun oslo(language: String, name: String) =
        Blob(TestPack.build(listOf(TestPlace(name, 59.91273, 10.74609, "NO")), level = 1_000, only = listOf(language)))

    private fun finerPack(level: Int, language: String): GeoPack {
        val blob = finer.getValue(language)
        val sha = if (badChecksum) "0".repeat(64) else sha(blob.gz)
        val multi = language == MULTI
        return GeoPack(
            level = level,
            language = language.takeUnless { multi },
            file = if (multi) "places-$level.bin.gz" else "places-$level-$language.bin.gz",
            sha256 = sha,
            size = blob.gz.size.toLong(),
            rawSize = blob.raw.size.toLong(),
        )
    }

    private fun newManager() = GeoDataManager(
        dir = dir,
        settings = settings,
        source = PackSource { name ->
            networkOpened += name
            if (failNetwork) throw IOException("offline")
            gates[name]?.await(10, TimeUnit.SECONDS)
            val language = name.removeSuffix(".bin.gz").split('-').getOrNull(2) ?: MULTI
            ByteArrayInputStream(finer.getValue(language).gz)
        },
        bundled = PackSource { name ->
            bundledOpened += name
            ByteArrayInputStream(bundledGz)
        },
        packs = listOf(
            GeoPack(
                level = 15_000,
                file = "places-15000.bin.gz",
                sha256 = sha(bundledGz),
                size = bundledGz.size.toLong(),
                rawSize = bundledRaw.size.toLong(),
            ),
        ) + listOf(1_000, 500).flatMap { level ->
            if (multilingual) listOf(finerPack(level, MULTI)) else LANGUAGES.map { finerPack(level, it) }
        },
        language = { uiLanguage },
        checksumFromSource = { false },
        scope = scope,
        freeSpace = { free },
    )

    private fun sha(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun files() = dir.list().orEmpty().sorted()

    private fun bundledFile() = "places-15000-${sha(bundledGz).take(8)}.bin"

    private fun finerFile(level: Int = 1_000, language: String = "en") = if (language == MULTI) {
        "places-$level-${sha(finer.getValue(MULTI).gz).take(8)}.bin"
    } else {
        "places-$level-$language-${sha(finer.getValue(language).gz).take(8)}.bin"
    }

    private fun finerSize(language: String = "en") = finer.getValue(language).raw.size.toLong()

    private fun set(level: Int?) = runBlocking {
        manager.setLevel(level)
        manager.awaitIdle()
    }

    private fun ensure() = runBlocking {
        manager.ensure()
        manager.awaitIdle()
    }

    private fun lookup() = runBlocking { manager.lookup(48.14, 11.58, "en") }

    private fun lookupOslo() = runBlocking { manager.lookup(59.9, 10.7, "en") }?.name

    @Test
    fun `the bundled pack serves level 15000 without any network`() {
        set(15_000)
        assertEquals(GeoDataState.Ready(15_000, bundledRaw.size.toLong()), manager.state.value)
        assertEquals(listOf(bundledFile()), files())
        assertEquals("Munich", lookup()?.name)
        assertTrue(networkOpened.isEmpty())
    }

    @Test
    fun `lookup is null while off`() {
        set(null)
        assertNull(lookup())
        assertEquals(GeoDataState.Off, manager.state.value)
    }

    @Test
    fun `a finer pack is downloaded and replaces the bundled one`() {
        set(1_000)
        assertEquals(GeoDataState.Ready(1_000, finerSize()), manager.state.value)
        assertEquals(listOf(finerFile()), files())
        assertEquals("Oslo (en)", lookupOslo())
    }

    @Test
    fun `a failed finer download falls back to the bundled pack and ensure retries`() {
        failNetwork = true
        set(1_000)
        assertEquals(GeoDataState.Failed(1_000, GeoFailure.Network, usingFallback = true), manager.state.value)
        assertEquals(listOf(bundledFile()), files())
        assertEquals("Munich", lookup()?.name)
        failNetwork = false
        ensure()
        assertEquals(GeoDataState.Ready(1_000, finerSize()), manager.state.value)
    }

    @Test
    fun `a checksum mismatch fails, leaves no download and keeps the fallback`() {
        badChecksum = true
        manager = newManager()
        set(1_000)
        assertEquals(GeoDataState.Failed(1_000, GeoFailure.Checksum, usingFallback = true), manager.state.value)
        assertEquals(listOf(bundledFile()), files())
    }

    @Test
    fun `too little storage fails before downloading`() {
        free = 1
        set(1_000)
        assertEquals(GeoDataState.Failed(1_000, GeoFailure.Storage, usingFallback = false), manager.state.value)
        assertTrue(networkOpened.isEmpty())
        assertEquals(emptyList<String>(), files())
    }

    @Test
    fun `switching from one finer level to another deletes the old pack`() {
        set(1_000)
        File(dir, "stray.part").writeText("x")
        set(500)
        assertEquals(GeoDataState.Ready(500, finerSize()), manager.state.value)
        assertEquals(listOf(finerFile(500)), files())
    }

    @Test
    fun `going back to 15000 deletes the downloaded pack`() {
        set(1_000)
        set(15_000)
        assertEquals(listOf(bundledFile()), files())
    }

    @Test
    fun `off deletes everything`() {
        set(1_000)
        File(dir, "places-1000-en.bin.gz.part").writeText("x")
        set(null)
        assertEquals(GeoDataState.Off, manager.state.value)
        assertEquals(emptyList<String>(), files())
        assertNull(lookup())
    }

    @Test
    fun `a pack that is there is not fetched again`() {
        set(1_000)
        networkOpened.clear()
        bundledOpened.clear()
        ensure()
        assertTrue(networkOpened.isEmpty() && bundledOpened.isEmpty())
        assertFalse(manager.state.value is GeoDataState.Downloading)
    }

    @Test
    fun `a broken pack on disk is replaced`() {
        set(15_000)
        File(dir, bundledFile()).writeBytes(ByteArray(10))
        ensure()
        assertEquals(GeoDataState.Ready(15_000, bundledRaw.size.toLong()), manager.state.value)
    }

    @Test
    fun `a downloaded pack with a new pinned checksum is fetched again`() {
        set(1_000)
        assertEquals(GeoDataState.Ready(1_000, finerSize()), manager.state.value)
        val oldFile = finerFile()

        // App update with a new data release: the pinned checksum changes.
        finer["en"] = Blob(
            TestPack.build(listOf(TestPlace("Bergen", 60.39299, 5.32415, "NO")), level = 1_000, only = listOf("en")),
        )
        manager = newManager()
        networkOpened.clear()
        ensure()

        assertFalse(networkOpened.isEmpty())
        assertEquals(GeoDataState.Ready(1_000, finerSize()), manager.state.value)
        assertEquals(listOf(finerFile()), files())
        assertFalse(oldFile == finerFile())
        assertEquals("Bergen", runBlocking { manager.lookup(60.39, 5.32, "en") }?.name)
    }

    @Test
    fun `the download is the pack of the UI language`() {
        uiLanguage = "de"
        set(1_000)
        assertEquals(listOf("places-1000-de.bin.gz"), networkOpened)
        assertEquals(GeoDataState.Ready(1_000, finerSize("de")), manager.state.value)
        assertEquals(listOf(finerFile(language = "de")), files())
        assertEquals("Oslo (de)", lookupOslo())
    }

    @Test
    fun `a language without a pack downloads the English pack`() {
        uiLanguage = "ja"
        set(1_000)
        assertEquals(listOf("places-1000-en.bin.gz"), networkOpened)
        assertEquals(listOf(finerFile(language = "en")), files())
        assertEquals("Oslo (en)", lookupOslo())
    }

    @Test
    fun `a region suffix of the UI language is ignored`() {
        uiLanguage = "de-AT"
        set(1_000)
        assertEquals(listOf("places-1000-de.bin.gz"), networkOpened)
    }

    @Test
    fun `a changed UI language keeps the old pack in use until the new one is ready, then deletes it`() {
        set(1_000)
        assertEquals("Oslo (en)", lookupOslo())
        networkOpened.clear()

        uiLanguage = "de"
        gates["places-1000-de.bin.gz"] = CountDownLatch(1)
        runBlocking { manager.ensure() }
        // The German pack is on its way, the English one still answers and is still on disk.
        val state = manager.state.value as GeoDataState.Downloading
        assertEquals(1_000, state.level)
        assertTrue(state.fallbackActive)
        assertEquals(listOf(finerFile(language = "en")), files())
        assertEquals("Oslo (en)", lookupOslo())

        gates.getValue("places-1000-de.bin.gz").countDown()
        runBlocking { manager.awaitIdle() }
        assertEquals(listOf("places-1000-de.bin.gz"), networkOpened)
        assertEquals(GeoDataState.Ready(1_000, finerSize("de")), manager.state.value)
        assertEquals(listOf(finerFile(language = "de")), files())
        assertEquals("Oslo (de)", lookupOslo())
    }

    @Test
    fun `a failed download after a language change keeps using and keeping the old pack`() {
        set(1_000)
        uiLanguage = "de"
        failNetwork = true
        ensure()
        assertEquals(GeoDataState.Failed(1_000, GeoFailure.Network, usingFallback = true), manager.state.value)
        assertEquals(listOf(finerFile(language = "en")), files())
        assertEquals("Oslo (en)", lookupOslo())
        failNetwork = false
        ensure()
        assertEquals(GeoDataState.Ready(1_000, finerSize("de")), manager.state.value)
        assertEquals(listOf(finerFile(language = "de")), files())
    }

    @Test
    fun `changing the language back finds the old pack gone and downloads it again`() {
        set(1_000)
        uiLanguage = "de"
        ensure()
        uiLanguage = "en"
        networkOpened.clear()
        ensure()
        assertEquals(listOf("places-1000-en.bin.gz"), networkOpened)
        assertEquals(listOf(finerFile(language = "en")), files())
    }

    @Test
    fun `a multilingual table downloads one pack and a language change does nothing`() {
        multilingual = true
        manager = newManager()
        uiLanguage = "de"
        set(1_000)
        assertEquals(listOf("places-1000.bin.gz"), networkOpened)
        assertEquals(listOf(finerFile(language = MULTI)), files())
        assertEquals("Oslo (multi)", lookupOslo())

        networkOpened.clear()
        uiLanguage = "fr"
        ensure()
        assertTrue(networkOpened.isEmpty())
        assertEquals(GeoDataState.Ready(1_000, finerSize(MULTI)), manager.state.value)
        assertEquals(listOf(finerFile(language = MULTI)), files())
        assertEquals("Oslo (multi)", lookupOslo())
    }

    @Test
    fun `a pack of today's release under the old file name keeps working`() {
        multilingual = true
        manager = newManager()
        // What an installed app has: places-<level>-<sha prefix>.bin, no language in the name.
        dir.mkdirs()
        File(dir, finerFile(language = MULTI)).writeBytes(finer.getValue(MULTI).raw)
        uiLanguage = "de"
        // The setting is on level 1000 (the test default is the bundled level); no download may happen.
        level.value = 1_000
        ensure()
        assertTrue(networkOpened.isEmpty())
        assertEquals(GeoDataState.Ready(1_000, finerSize(MULTI)), manager.state.value)
        assertEquals("Oslo (multi)", lookupOslo())
    }

    @Test
    fun `an old file name is cleanly replaced when the table becomes per language`() {
        multilingual = true
        manager = newManager()
        set(1_000)
        val old = finerFile(language = MULTI)
        assertEquals(listOf(old), files())

        // App update that pins per-language packs: the old file is no pinned pack any more.
        multilingual = false
        manager = newManager()
        uiLanguage = "de"
        ensure()
        assertEquals(GeoDataState.Ready(1_000, finerSize("de")), manager.state.value)
        assertEquals(listOf(finerFile(language = "de")), files())
        assertEquals("Oslo (de)", lookupOslo())
    }

    @Test
    fun `the bundled pack does not depend on the UI language`() {
        set(15_000)
        uiLanguage = "de"
        ensure()
        assertEquals(listOf(bundledFile()), files())
        assertTrue(networkOpened.isEmpty())
        assertEquals(1, bundledOpened.size)
        assertEquals("Munich", lookup()?.name)
    }

    @Test
    fun `a first download in another language falls back to the bundled pack`() {
        // Level 1000 never downloaded yet, so the bundled pack is the fallback whatever the language is.
        failNetwork = true
        uiLanguage = "de"
        set(1_000)
        assertEquals(GeoDataState.Failed(1_000, GeoFailure.Network, usingFallback = true), manager.state.value)
        assertEquals(listOf(bundledFile()), files())
        assertEquals("Munich", lookup()?.name)
    }

    @Test
    fun `the bundled pack is unpacked again when its pinned checksum changes`() {
        set(15_000)
        val oldFile = bundledFile()
        assertEquals(listOf(oldFile), files())

        // App update with a new bundled asset: the pinned checksum changes.
        bundledRaw = TestPack.build(listOf(TestPlace("Berlin", 52.52, 13.405, "DE")), level = 15_000)
        bundledGz = TestPack.gzip(bundledRaw)
        manager = newManager()
        bundledOpened.clear()
        ensure()

        assertFalse(bundledOpened.isEmpty())
        assertTrue(networkOpened.isEmpty())
        assertEquals(GeoDataState.Ready(15_000, bundledRaw.size.toLong()), manager.state.value)
        assertEquals(listOf(bundledFile()), files())
        assertFalse(oldFile == bundledFile())
        assertEquals("Berlin", runBlocking { manager.lookup(52.52, 13.4, "en") }?.name)
    }

    private companion object {
        val LANGUAGES = listOf("en", "de")
        const val MULTI = "multi"
    }
}
