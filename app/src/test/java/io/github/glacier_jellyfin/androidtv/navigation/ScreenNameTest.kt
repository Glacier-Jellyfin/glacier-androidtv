package io.github.glacier_jellyfin.androidtv.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenNameTest {

    private val pkg = "io.github.glacier_jellyfin.androidtv.navigation"

    @Test
    fun `a screen without arguments is named after its route`() {
        assertEquals("Home", screenName("$pkg.HomeRoute"))
    }

    @Test
    fun `arguments are left out`() {
        assertEquals("Detail", screenName("$pkg.DetailRoute/{itemId}?title={title}"))
        assertEquals("Folder", screenName("$pkg.FolderRoute?folderId={folderId}&title=A.Title/2"))
    }

    @Test
    fun `a destination without a route is unknown`() {
        assertEquals("unknown", screenName(null))
    }
}
