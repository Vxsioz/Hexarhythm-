package com.hexarhythm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionSystemTest {
    @Test
    fun registersMajorMusicServicesAndProviderExtensions() {
        val ids = ExtensionManager.all().map { it.id }.toSet()
        assertTrue("youtube_music" in ids)
        assertTrue("spotify" in ids)
        assertTrue("apple_music" in ids)
        assertTrue("deezer" in ids)
        assertTrue("audius" in ids)
        assertTrue("provider_extensions" in ids)
    }

    @Test
    fun spotifyExtensionExplainsAccountRiskAndOfficialApiLimits() {
        val spotify = ExtensionManager.find("spotify")
        assertNotNull(spotify)
        assertTrue(spotify!!.riskNotice.orEmpty().contains("account restrictions"))
        assertTrue(spotify.limitation.orEmpty().contains("API access"))
    }

    @Test
    fun serviceCapabilitiesAreExplicit() {
        val youtube = ExtensionManager.find("youtube_music")!!
        val apple = ExtensionManager.find("apple_music")!!
        assertTrue(ExtensionCapability.CATALOG_SEARCH in youtube.capabilities)
        assertTrue(ExtensionCapability.OFFICIAL_PLAYBACK in apple.capabilities)
        assertEquals(ExtensionIntegrationState.PARTIAL, apple.integrationState)
    }
}
