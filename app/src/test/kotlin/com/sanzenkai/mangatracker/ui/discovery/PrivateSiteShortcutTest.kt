package com.sanzenkai.mangatracker.ui.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrivateSiteShortcutTest {
    @Test
    fun recognizesTheTwoPrivateSiteDomainsAndTheirWwwHosts() {
        assertEquals(
            PrivateSiteShortcut.BAKAI,
            privateSiteShortcutForUrl("https://bakai.org/"),
        )
        assertEquals(
            PrivateSiteShortcut.BAKAI,
            privateSiteShortcutForUrl("https://www.bakai.org/releases/"),
        )
        assertEquals(
            PrivateSiteShortcut.MUNDO_HENTAI,
            privateSiteShortcutForUrl("https://mundohentaioficial.com/"),
        )
        assertEquals(
            PrivateSiteShortcut.MUNDO_HENTAI,
            privateSiteShortcutForUrl("https://www.mundohentaioficial.com/series"),
        )
    }

    @Test
    fun rejectsLookalikeDomainsAndInvalidSchemes() {
        assertNull(privateSiteShortcutForUrl("https://bakai.org.example.com/"))
        assertNull(privateSiteShortcutForUrl("https://notbakai.org/"))
        assertNull(privateSiteShortcutForUrl("ftp://bakai.org/"))
    }
}
