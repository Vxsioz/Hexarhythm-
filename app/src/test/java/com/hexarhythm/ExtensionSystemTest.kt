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
        assertTrue("internet_archive" in ids)
        assertTrue("community_uploads" in ids)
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
    fun internetArchiveIsAnAccountFreePlayableProviderWithRightsLimits() {
        val archive = ExtensionManager.find("internet_archive")!!
        assertEquals(ExtensionIntegrationState.PARTIAL, archive.integrationState)
        assertTrue(ExtensionCapability.CATALOG_SEARCH in archive.capabilities)
        assertTrue(ExtensionCapability.AUDIO_STREAM in archive.capabilities)
        assertTrue(archive.description.contains("sign-up is not required"))
        assertTrue(archive.limitation.orEmpty().contains("CC BY-SA"))
        assertTrue(archive.limitation.orEmpty().contains("live stream and playback validation"))
    }

    @Test
    fun soundcloudRemainsDisabledUntilAggregationUseIsExplicitlyLicensed() {
        val soundcloud = ExtensionManager.find("soundcloud")!!
        assertEquals(ExtensionIntegrationState.REQUIRES_OFFICIAL_API, soundcloud.integrationState)
        assertTrue(ExtensionCapability.CATALOG_SEARCH !in soundcloud.capabilities)
        assertTrue(ExtensionCapability.AUDIO_STREAM !in soundcloud.capabilities)
        assertTrue(soundcloud.limitation.orEmpty().contains("Artist Pro"))
        assertTrue(soundcloud.limitation.orEmpty().contains("server-side client secret"))
        assertTrue(soundcloud.limitation.orEmpty().contains("multiple uploaders"))
        assertTrue(soundcloud.limitation.orEmpty().contains("explicitly licensed"))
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
