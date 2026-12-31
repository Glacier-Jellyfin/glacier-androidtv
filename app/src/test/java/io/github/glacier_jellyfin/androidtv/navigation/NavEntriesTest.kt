package io.github.glacier_jellyfin.androidtv.navigation

import io.github.glacier_jellyfin.androidtv.core.data.media.LibraryKind
import io.github.glacier_jellyfin.androidtv.core.data.settings.NavigationSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavEntriesTest {
    private val kinds = listOf(LibraryKind.Movies)

    @Test
    fun `activity is offered only when the feed is available`() {
        assertFalse(NAV_ACTIVITY in navEntryIds(kinds, liveTv = false, activity = false, requests = false))
        assertEquals(NAV_ACTIVITY, navEntryIds(kinds, liveTv = false, activity = true, requests = false).last())
    }

    @Test
    fun `activity is shown for settings saved without it`() {
        val targets = navTargets(NavigationSettings(), kinds, liveTv = false, activity = true, requests = false)
        assertTrue(NavTarget.Activity in targets)
        val without = navTargets(NavigationSettings(), kinds, liveTv = false, activity = false, requests = false)
        assertFalse(NavTarget.Activity in without)
    }

    @Test
    fun `requests are offered only while the gate is open`() {
        assertFalse(NAV_REQUESTS in navEntryIds(kinds, liveTv = false, activity = true, requests = false))
        assertEquals(NAV_REQUESTS, navEntryIds(kinds, liveTv = false, activity = false, requests = true).last())
    }

    @Test
    fun `requests are shown directly after activity`() {
        val targets = navTargets(NavigationSettings(), kinds, liveTv = false, activity = true, requests = true)
        assertEquals(listOf(NavTarget.Activity, NavTarget.Requests), targets.takeLast(2))
    }
}
