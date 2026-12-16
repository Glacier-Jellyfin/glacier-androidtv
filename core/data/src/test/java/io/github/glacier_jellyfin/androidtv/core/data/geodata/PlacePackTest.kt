package io.github.glacier_jellyfin.androidtv.core.data.geodata

import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PlacePackTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val bavaria = TestAdmin("DE", "Bavaria", mapOf("de" to "Bayern"))
    private val berlinRegion = TestAdmin("DE", "Berlin")

    private val places = listOf(
        TestPlace("Munich", 48.13743, 11.57549, "DE", bavaria, mapOf("de" to "München")),
        TestPlace("Berlin", 52.52437, 13.41053, "DE", berlinRegion),
        TestPlace("Oslo", 59.91273, 10.74609, "NO"),
        TestPlace("Alert", 82.5018, -62.3481, null),
    )

    private fun pack(list: List<TestPlace> = places) = PlacePack.of(ByteBuffer.wrap(TestPack.build(list)))

    @Test
    fun `finds the nearest place and reads its parts`() {
        assertEquals(Place("Munich", "Bavaria", "DE"), pack().nearest(48.14, 11.58, "en"))
        assertEquals(Place("Berlin", "Berlin", "DE"), pack().nearest(52.5, 13.4, "en"))
    }

    @Test
    fun `uses localized names for place and region, else the GeoNames name`() {
        assertEquals(Place("München", "Bayern", "DE", "Munich", "Bavaria"), pack().nearest(48.14, 11.58, "de"))
        // No Spanish records, and a language the pack does not know: GeoNames names.
        assertEquals(Place("Munich", "Bavaria", "DE"), pack().nearest(48.14, 11.58, "es"))
        assertEquals(Place("Munich", "Bavaria", "DE"), pack().nearest(48.14, 11.58, "fr"))
        // Only the region is localized.
        val half = listOf(TestPlace("Town", 48.0, 11.0, "DE", bavaria))
        assertEquals(Place("Town", "Bayern", "DE", "Town", "Bavaria"), pack(half).nearest(48.0, 11.0, "de"))
    }

    @Test
    fun `reads the languages of v2 and falls back to the stored name`() {
        val turin = TestAdmin("IT", "Piedmont", mapOf("it" to "Piemonte", "fr" to "Piemont"))
        val list = listOf(
            TestPlace(
                "Turin",
                45.07049,
                7.68682,
                "IT",
                turin,
                mapOf("it" to "Torino", "pt" to "Turim", "nl" to "Turijn"),
            ),
        )
        assertEquals(Place("Torino", "Piemonte", "IT", "Turin", "Piedmont"), pack(list).nearest(45.07, 7.69, "it"))
        assertEquals("Turim", pack(list).nearest(45.07, 7.69, "pt")?.name)
        assertEquals("Turijn", pack(list).nearest(45.07, 7.69, "nl")?.name)
        // The language code is the plain language: a region suffix is ignored.
        assertEquals("Turim", pack(list).nearest(45.07, 7.69, "pt-BR")?.name)
        assertEquals("Turim", pack(list).nearest(45.07, 7.69, "pt_PT")?.name)
        // French has a region record but no place record: the stored place name, the localized region.
        assertEquals(Place("Turin", "Piemont", "IT", "Turin", "Piedmont"), pack(list).nearest(45.07, 7.69, "fr"))
        // No record at all in German, none for a language the pack does not know.
        assertEquals(Place("Turin", "Piedmont", "IT"), pack(list).nearest(45.07, 7.69, "de"))
        assertEquals(Place("Turin", "Piedmont", "IT"), pack(list).nearest(45.07, 7.69, "ja"))
    }

    @Test
    fun `reads the languages added in v3 with their 4-bit keys`() {
        val veszprem = TestAdmin("HU", "Veszprem", mapOf("hu" to "Veszprém", "zh" to "维斯普雷姆"))
        val list = listOf(
            TestPlace(
                "Warsaw",
                52.22977,
                21.01178,
                "PL",
                null,
                mapOf("pl" to "Warszawa", "hu" to "Varsó", "ro" to "Varșovia", "zh" to "华沙", "pt" to "Varsóvia"),
            ),
            TestPlace("Tihany", 46.91, 17.89, "HU", veszprem, mapOf("hu" to "Tihany-félsziget")),
        )
        val v3 = TestPack.build(list)
        assertEquals(3, v3[4].toInt())
        val pack = PlacePack.of(ByteBuffer.wrap(v3))
        assertEquals("Warszawa", pack.nearest(52.23, 21.01, "pl")?.name)
        assertEquals("Varsó", pack.nearest(52.23, 21.01, "hu")?.name)
        assertEquals("Varșovia", pack.nearest(52.23, 21.01, "ro")?.name)
        assertEquals("华沙", pack.nearest(52.23, 21.01, "zh")?.name)
        // The older languages still sit at their old index.
        assertEquals("Varsóvia", pack.nearest(52.23, 21.01, "pt")?.name)
        assertEquals("Warsaw", pack.nearest(52.23, 21.01, "en")?.name)
        val tihany = Place("Tihany-félsziget", "Veszprém", "HU", "Tihany", "Veszprem")
        assertEquals(tihany, pack.nearest(46.91, 17.89, "hu"))
        assertEquals("维斯普雷姆", pack.nearest(46.91, 17.89, "zh")?.admin1)
        // A language the pack does not know does not read the record of another one.
        assertEquals("Warsaw", pack.nearest(52.23, 21.01, "ja")?.name)
        val file = folder.newFile("v3.bin").also { it.writeBytes(v3) }
        PlacePack.check(file)
    }

    @Test
    fun `gives Chinese names to Simplified script only`() {
        val list = listOf(TestPlace("Warsaw", 52.22977, 21.01178, "PL", null, mapOf("zh" to "华沙")))
        val pack = pack(list)
        for (tag in listOf("zh", "zh-CN", "zh_CN", "zh-Hans", "zh-Hans-CN", "zh-Hans-SG", "zh-Hans-HK", "ZH-cn")) {
            assertEquals(tag, "华沙", pack.nearest(52.23, 21.01, tag)?.name)
        }
        // Traditional Chinese reads the GeoNames name, the same as a language without records.
        for (tag in listOf("zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-TW", "zh_TW", "zh-Latn")) {
            assertEquals(tag, "Warsaw", pack.nearest(52.23, 21.01, tag)?.name)
        }
    }

    @Test
    fun `reads a downloaded pack that holds a single language`() {
        val list = listOf(TestPlace("Munich", 48.13743, 11.57549, "DE", bavaria, mapOf("de" to "München")))
        val single = PlacePack.of(ByteBuffer.wrap(TestPack.build(list, only = listOf("de"))))
        assertEquals(Place("München", "Bayern", "DE", "Munich", "Bavaria"), single.nearest(48.14, 11.58, "de"))
        // Any other language, known to the app or not, gets the stored names.
        assertEquals(Place("Munich", "Bavaria", "DE"), single.nearest(48.14, 11.58, "en"))
        assertEquals(Place("Munich", "Bavaria", "DE"), single.nearest(48.14, 11.58, "ja"))
        val file = folder.newFile("de.bin").also { it.writeBytes(TestPack.build(list, only = listOf("de"))) }
        PlacePack.check(file)
    }

    @Test
    fun `still reads a v1 pack with its three languages`() {
        val v1 = TestPack.build(places, version = 1)
        assertEquals(1, v1[4].toInt())
        val old = PlacePack.of(ByteBuffer.wrap(v1))
        assertEquals(Place("München", "Bayern", "DE", "Munich", "Bavaria"), old.nearest(48.14, 11.58, "de"))
        assertEquals(Place("Munich", "Bavaria", "DE"), old.nearest(48.14, 11.58, "en"))
        // A language v1 does not hold.
        assertEquals(Place("Munich", "Bavaria", "DE"), old.nearest(48.14, 11.58, "it"))
        val file = folder.newFile("old.bin").also { it.writeBytes(v1) }
        PlacePack.check(file)
    }

    @Test
    fun `still reads a v2 pack with its seven languages`() {
        val v2 = TestPack.build(places, version = 2)
        assertEquals(2, v2[4].toInt())
        val old = PlacePack.of(ByteBuffer.wrap(v2))
        assertEquals(Place("München", "Bayern", "DE", "Munich", "Bavaria"), old.nearest(48.14, 11.58, "de"))
        // A language v2 does not hold.
        assertEquals(Place("Munich", "Bavaria", "DE"), old.nearest(48.14, 11.58, "pl"))
        val file = folder.newFile("v2.bin").also { it.writeBytes(v2) }
        PlacePack.check(file)
    }

    @Test
    fun `rejects a pack with more languages than its version allows`() {
        val v3 = TestPack.build(places)
        // languageCount (offset 28) of 17 is more than 16.
        assertThrows(BrokenPackException::class.java) {
            PlacePack.of(ByteBuffer.wrap(v3.copyOf().also { it[28] = 17 }))
        }
        // A v2 header with 9 languages is more than 8.
        assertThrows(BrokenPackException::class.java) {
            PlacePack.of(
                ByteBuffer.wrap(
                    v3.copyOf().also {
                        it[4] = 2
                        it[28] = 9
                    },
                ),
            )
        }
        // A v1 header with 11 languages is more than 4.
        assertThrows(BrokenPackException::class.java) {
            PlacePack.of(ByteBuffer.wrap(v3.copyOf().also { it[4] = 1 }))
        }
    }

    @Test
    fun `finds a place across a cell border`() {
        val east = listOf(TestPlace("Neighbour", 50.5, 12.004, "DE"))
        assertEquals("Neighbour", pack(east).nearest(50.5, 11.9995, "en")?.name)
        val north = listOf(TestPlace("North", 51.004, 12.5, "DE"))
        assertEquals("North", pack(north).nearest(50.9995, 12.5, "en")?.name)
    }

    @Test
    fun `finds a place across the antimeridian in both directions`() {
        val east = listOf(TestPlace("East", -16.85, -179.99, "FJ"))
        assertEquals("East", pack(east).nearest(-16.85, 179.99, "en")?.name)
        val west = listOf(TestPlace("West", -16.85, 179.99, "FJ"))
        assertEquals("West", pack(west).nearest(-16.85, -179.99, "en")?.name)
        // Longitudes beyond 180 wrap.
        assertEquals("East", pack(east).nearest(-16.85, 180.01, "en")?.name)
    }

    @Test
    fun `cuts off at 50 km`() {
        val list = listOf(TestPlace("Far", 50.0, 10.0, "DE"))
        // 0.4 degrees of latitude are about 44.5 km, 0.46 degrees about 51 km.
        assertNotNull(pack(list).nearest(50.4, 10.0, "en"))
        assertNull(pack(list).nearest(50.46, 10.0, "en"))
        assertNull(pack(list).nearest(0.0, 0.0, "en"))
    }

    @Test
    fun `finds places near the poles`() {
        val north = listOf(TestPlace("Pole", 89.95, 170.0, null))
        assertEquals("Pole", pack(north).nearest(89.95, -170.0, "en")?.name)
        assertEquals("Pole", pack(north).nearest(90.0, 0.0, "en")?.name)
        val south = listOf(TestPlace("South", -89.9, 5.0, null))
        assertEquals("South", pack(south).nearest(-90.0, 100.0, "en")?.name)
    }

    @Test
    fun `the nearer place wins and a missing country is null`() {
        val list = listOf(TestPlace("A", 10.0, 10.0, null), TestPlace("B", 10.1, 10.0, "DE"))
        assertEquals(Place("A", null, null), pack(list).nearest(10.01, 10.0, "en"))
        assertEquals("B", pack(list).nearest(10.09, 10.0, "en")?.name)
    }

    @Test
    fun `rejects broken files`() {
        val good = TestPack.build(places)
        val broken = listOf(
            good.copyOf(40),
            good.copyOf(good.size - 100),
            good.copyOf().also { it[0] = 'X'.code.toByte() },
            good.copyOf().also { it[4] = 4 },
            good.copyOf().also { it[4] = 0 },
            good.copyOf().also { it[40] = 0x03 },
        )
        broken.forEach { bytes ->
            assertThrows(BrokenPackException::class.java) { PlacePack.of(ByteBuffer.wrap(bytes)) }
        }
    }

    @Test
    fun `opens a mapped file and checks files on disk`() {
        val file = folder.newFile("places.bin").also { it.writeBytes(TestPack.build(places, level = 5_000)) }
        PlacePack.check(file)
        assertEquals(5_000, PlacePack.open(file).minPopulation)
        val broken = File(folder.root, "broken.bin").also { it.writeBytes(ByteArray(10)) }
        assertThrows(BrokenPackException::class.java) { PlacePack.check(broken) }
        assertThrows(BrokenPackException::class.java) { PlacePack.open(broken) }
    }

    @Test
    fun `drops a region that only repeats the place`() {
        val de = Locale.GERMAN
        // Berlin: GeoNames admin1 "State of Berlin", German "Land Berlin".
        assertEquals(
            "Berlin, Deutschland",
            PlaceFormatter.format(Place("Berlin", "Land Berlin", "DE", "Berlin", "State of Berlin"), de),
        )
        assertEquals("Berlin, Germany", PlaceFormatter.format(Place("Berlin", "State of Berlin", "DE"), Locale.ENGLISH))
        assertEquals(
            "Hamburg, Deutschland",
            PlaceFormatter.format(Place("Hamburg", "Freie und Hansestadt Hamburg", "DE", "Hamburg", "Hamburg"), de),
        )
        assertEquals(
            "Madrid, España",
            PlaceFormatter.format(Place("Madrid", "Comunidad de Madrid", "ES"), Locale.forLanguageTag("es")),
        )
        assertEquals("Wien, Österreich", PlaceFormatter.format(Place("Wien", "Wien", "AT"), de))
    }

    @Test
    fun `keeps a region that is something else`() {
        val de = Locale.GERMAN
        assertEquals("München, Bayern, Deutschland", PlaceFormatter.format(Place("München", "Bayern", "DE"), de))
        assertEquals(
            "Baden, Baden-Württemberg, Deutschland",
            PlaceFormatter.format(Place("Baden", "Baden-Württemberg", "DE"), de),
        )
        assertEquals(
            "Friedrichswerder, State of Berlin, Deutschland",
            PlaceFormatter.format(Place("Friedrichswerder", "State of Berlin", "DE"), de),
        )
        assertEquals(
            "Brandenburg an der Havel, Brandenburg, Deutschland",
            PlaceFormatter.format(Place("Brandenburg an der Havel", "Brandenburg", "DE"), de),
        )
    }

    @Test
    fun `reads a localized region from the pack and drops it for Berlin`() {
        val land = TestAdmin("DE", "State of Berlin", mapOf("de" to "Land Berlin"))
        val berlin = pack(listOf(TestPlace("Berlin", 52.52, 13.41, "DE", land))).nearest(52.52, 13.41, "de")!!
        assertEquals("Land Berlin", berlin.admin1)
        assertEquals("Berlin, Deutschland", PlaceFormatter.format(berlin, Locale.GERMAN))
        assertEquals("Berlin, Germany", PlaceFormatter.format(berlin, Locale.ENGLISH))
    }

    @Test
    fun `formats place, region and country`() {
        val de = Locale.GERMAN
        assertEquals("München, Bayern, Deutschland", PlaceFormatter.format(Place("München", "Bayern", "DE"), de))
        assertEquals("Berlin, Deutschland", PlaceFormatter.format(Place("Berlin", "Berlin", "DE"), de))
        assertEquals("Oslo, Norwegen", PlaceFormatter.format(Place("Oslo", null, "NO"), de))
        assertEquals("Alert", PlaceFormatter.format(Place("Alert", null, null), de))
        assertEquals("Oslo, Norway", PlaceFormatter.format(Place("Oslo", null, "NO"), Locale.ENGLISH))
    }
}
