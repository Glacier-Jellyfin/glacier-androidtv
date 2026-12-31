package io.github.glacier_jellyfin.androidtv.core.data.settings

import io.github.glacier_jellyfin.androidtv.core.data.playback.SegmentAction
import io.github.glacier_jellyfin.androidtv.core.data.playback.SegmentKind
import io.github.glacier_jellyfin.androidtv.core.data.playback.UpNextMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsSerializerTest {

    @Test
    fun `settings survive a round trip`() = runTest {
        val state = SettingsState(
            profiles = mapOf(
                profileKey("server", "user") to ProfileSettings(
                    playback = PlaybackSettings(
                        upNext = UpNextChoice.S20,
                        maxBitrate = MaxBitrate.M1_5,
                        stillWatching = StillWatchingLimit.E8,
                        segments = mapOf(SegmentKind.Intro to SegmentAction.Skip),
                    ),
                    subtitleStyle = SubtitleStyle(
                        size = SubtitleSize.XLarge,
                        weight = SubtitleWeight.SemiBold,
                        font = SubtitleFont.Condensed,
                        color = SubtitleColor.Cyan,
                        background = SubtitleBackground.Translucent,
                        edge = SubtitleEdge.Outline,
                    ),
                    appearance = AppearanceSettings(
                        accent = AccentColor.Aurora,
                        compact = true,
                        groupCollections = false,
                    ),
                    home = HomeSettings(
                        spotlightSources = setOf(SpotlightSource.Random, SpotlightSource.Favorites),
                        spotlightCount = SpotlightCount.N10,
                    ),
                ),
            ),
        )
        val out = ByteArrayOutputStream()
        SettingsSerializer.writeTo(state, out)
        assertEquals(state, SettingsSerializer.readFrom(ByteArrayInputStream(out.toByteArray())))
    }

    @Test
    fun `requests in search is off unless stored and survives a round trip`() = runTest {
        val old = """{"profiles":{"s/u":{}}}"""
        val profile = SettingsSerializer.readFrom(ByteArrayInputStream(old.toByteArray())).profiles.getValue("s/u")
        assertFalse(profile.requestsInSearch)
        val state = SettingsState(mapOf("s/u" to profile.copy(requestsInSearch = true)))
        val out = ByteArrayOutputStream()
        SettingsSerializer.writeTo(state, out)
        assertEquals(state, SettingsSerializer.readFrom(ByteArrayInputStream(out.toByteArray())))
    }

    @Test
    fun `unknown options fall back to their defaults`() = runTest {
        val json = """{"profiles":{"s/u":{"playback":{"upNext":"S90","seekBack":"S5"},"future":1}}}"""
        val playback = SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
            .profiles.getValue("s/u").playback
        assertEquals(UpNextChoice.WithCredits, playback.upNext)
        assertEquals(SeekStep.S5, playback.seekBack)
        assertEquals(StillWatchingLimit.E3, playback.stillWatching)
    }

    @Test
    fun `settings written before appearance and home existed get their defaults`() = runTest {
        val json = """{"profiles":{"s/u":{"playback":{"seekBack":"S5"}}}}"""
        val profile = SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray())).profiles.getValue("s/u")
        assertEquals(AppearanceSettings(), profile.appearance)
        assertEquals(HomeSettings(), profile.home)
    }

    @Test
    fun `the blurred background is off for folders stored without it`() = runTest {
        val json = """{"profiles":{"s/u":{"folders":{"slideSeconds":10}}}}"""
        val folders = SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
            .profiles.getValue("s/u").folders
        assertEquals(10, folders.slideSeconds)
        assertFalse(folders.blurredBackground)
    }

    @Test
    fun `the single spotlight source of earlier versions becomes the only one chosen`() = runTest {
        val json = """{"profiles":{"s/u":{"home":{"spotlightSource":"Favorites"}}}}"""
        val home = SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray())).profiles.getValue("s/u").home
        assertEquals(setOf(SpotlightSource.Favorites), home.spotlightSources)
    }

    @Test
    fun `the off of the article language becomes the switch`() = runTest {
        val json = """{"profiles":{"s/u":{"appearance":{"titleArticles":"off"}}}}"""
        val appearance = SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
            .profiles.getValue("s/u").appearance
        assertEquals(false, appearance.ignoreArticles)
        assertNull(appearance.legacyTitleArticles)
        assertEquals(AppearanceSettings(), AppearanceSettings(legacyTitleArticles = "de").migrated())
    }

    @Test
    fun `a stored article language is ignored`() = runTest {
        val json = """{"profiles":{"s/u":{"appearance":{"titleArticles":"fr"}}}}"""
        val appearance = SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
            .profiles.getValue("s/u").appearance
        assertEquals(true, appearance.ignoreArticles)
        assertNull(appearance.legacyTitleArticles)
    }

    @Test
    fun `the bold switch of earlier versions becomes the bold weight`() = runTest {
        val json = """{"profiles":{"s/u":{"subtitleStyle":{"bold":true}}}}"""
        val style = SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
            .profiles.getValue("s/u").subtitleStyle
        assertEquals(SubtitleWeight.Bold, style.weight)
    }

    @Test
    fun `a weight chosen after the bold switch survives a round trip`() = runTest {
        val state = SettingsState(
            mapOf(
                "s/u" to ProfileSettings(
                    subtitleStyle = SubtitleStyle(legacyBold = true, weight = SubtitleWeight.Regular),
                ),
            ),
        )
        val out = ByteArrayOutputStream()
        SettingsSerializer.writeTo(state, out)
        assertEquals(
            SubtitleWeight.Regular,
            SettingsSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
                .profiles.getValue("s/u").subtitleStyle.weight,
        )
    }

    @Test
    fun `no spotlight source chosen survives a round trip`() = runTest {
        val state = SettingsState(
            mapOf(
                "s/u" to ProfileSettings(
                    home = HomeSettings(legacySpotlightSource = SpotlightSource.Random, spotlightSources = emptySet()),
                ),
            ),
        )
        val out = ByteArrayOutputStream()
        SettingsSerializer.writeTo(state, out)
        assertEquals(
            emptySet<SpotlightSource>(),
            SettingsSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
                .profiles.getValue("s/u").home.spotlightSources,
        )
    }

    @Test
    fun `segment settings keep defaults for kinds not stored`() {
        val policy = PlaybackSettings(
            segments = mapOf(SegmentKind.Intro to SegmentAction.Skip),
            upNext = UpNextChoice.Off,
        ).segmentPolicy
        assertEquals(SegmentAction.Skip, policy.action(SegmentKind.Intro))
        assertEquals(SegmentAction.Skip, policy.action(SegmentKind.Recap))
        assertEquals(UpNextMode.Off, policy.upNext)
    }

    @Test
    fun `a spotlight source of a later version is dropped, the others stay`() = runTest {
        val json = """{"profiles":{"s/u":{"home":{"spotlightSources":["Favorites","Future","Recordings"]}}}}"""
        val home = SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray())).profiles.getValue("s/u").home
        assertEquals(setOf(SpotlightSource.Favorites, SpotlightSource.Recordings), home.spotlightSources)
    }

    @Test
    fun `the recordings source is off by default and survives a round trip`() = runTest {
        assertEquals(false, SpotlightSource.Recordings in HomeSettings().spotlightSources)
        val state = SettingsState(
            mapOf("s/u" to ProfileSettings(home = HomeSettings(spotlightSources = setOf(SpotlightSource.Recordings)))),
        )
        val out = ByteArrayOutputStream()
        SettingsSerializer.writeTo(state, out)
        assertEquals(state, SettingsSerializer.readFrom(ByteArrayInputStream(out.toByteArray())))
    }

    @Test
    fun `activity settings written before hidden names existed get an empty map`() = runTest {
        val json = """{"profiles":{"s/u":{"activity":{"avatars":false,"hiddenUsers":["a"]}}}}"""
        val activity = SettingsSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
            .profiles.getValue("s/u").activity
        assertEquals(setOf("a"), activity.hiddenUsers)
        assertEquals(emptyMap<String, String>(), activity.hiddenUserNames)
        assertEquals(false, activity.avatars)
    }

    @Test
    fun `hiding remembers the name and showing forgets it`() = runTest {
        val hidden = ActivitySettings().hide("a", "Ann")
        assertEquals(setOf("a"), hidden.hiddenUsers)
        assertEquals(mapOf("a" to "Ann"), hidden.hiddenUserNames)
        val out = ByteArrayOutputStream()
        SettingsSerializer.writeTo(SettingsState(profiles = mapOf("s/u" to ProfileSettings(activity = hidden))), out)
        val read = SettingsSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
        assertEquals(hidden, read.profiles.getValue("s/u").activity)
        assertEquals(ActivitySettings(), hidden.show("a"))
    }
}
