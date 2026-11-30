package com.hexarhythm

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class ThirdPartyExtensionValidationTest {
    private fun validPackage() = ThirdPartyExtensionPackage(
        id = "community.catalog.demo",
        name = "Demo Catalog",
        version = "1.0.0",
        description = "A declarative catalogue provider.",
        publisher = "Demo Publisher",
        baseUrl = "https://api.example.org/v1",
        searchPath = "search",
        searchQueryParameter = "q",
        capabilities = setOf(ExtensionCapability.CATALOG_SEARCH),
        permissions = setOf(ExtensionPermission.NETWORK)
    )

    @Test
    fun acceptsHttpsDeclarativeProviderManifest() {
        assertNull(validPackage().validate())
        val mapped = validPackage().copy(fields = ProviderFieldMap(album = "release", isrc = "recording_code"))
        assertNull(mapped.validate())
        val restored = ThirdPartyExtensionPackage.parse(mapped.toJson().toString())
        assertEquals("release", restored.fields.album)
        assertEquals("recording_code", restored.fields.isrc)
    }

    @Test
    fun rejectsInsecureOrPrivateEndpoints() {
        assertNotNull(validPackage().copy(baseUrl = "http://api.example.org").validate())
        assertNotNull(validPackage().copy(baseUrl = "https://192.168.1.20/api").validate())
        assertNotNull(validPackage().copy(baseUrl = "https://localhost/api").validate())
    }

    @Test
    fun rejectsTraversalAndAbsoluteSearchPaths() {
        assertNotNull(validPackage().copy(searchPath = "../private").validate())
        assertNotNull(validPackage().copy(searchPath = "/search").validate())
        assertNotNull(validPackage().copy(searchPath = "https://elsewhere.example/search").validate())
    }

    @Test
    fun blocksAccountAndPlaybackControlPermissions() {
        assertNotNull(
            validPackage().copy(
                permissions = setOf(ExtensionPermission.NETWORK, ExtensionPermission.ACCOUNT_ACCESS)
            ).validate()
        )
        assertNotNull(
            validPackage().copy(
                permissions = setOf(ExtensionPermission.NETWORK, ExtensionPermission.PLAYBACK_CONTROL)
            ).validate()
        )
    }

    @Test
    fun rejectsUnsafeSearchPathsAndQueryParameters() {
        assertNotNull(validPackage().copy(searchPath = "search?admin=true").validate())
        assertNotNull(validPackage().copy(searchPath = "search#fragment").validate())
        assertNotNull(validPackage().copy(searchPath = "search//nested").validate())
        assertNotNull(validPackage().copy(searchPath = "search", searchQueryParameter = "q&admin").validate())
        assertNotNull(validPackage().copy(trendingPath = "v1/../private").validate())
        assertNotNull(validPackage().copy(lyricsPath = "v1/%2e%2e/private").validate())
    }

    @Test
    fun rejectsNonSimpleResponseFieldNames() {
        assertNotNull(validPackage().copy(fields = ProviderFieldMap(title = "title.name")).validate())
        assertNotNull(validPackage().copy(fields = ProviderFieldMap(stream = "stream?url")).validate())
        assertNull(validPackage().copy(fields = ProviderFieldMap(title = "track_title")).validate())
    }

    @Test
    fun acceptsStaticCommercialFreeAccountFreeRadioProvider() {
        val radio = validPackage().copy(
            searchPath = null,
            searchQueryParameter = null,
            capabilities = setOf(ExtensionCapability.AUDIO_STREAM, ExtensionCapability.CATALOG_SEARCH, ExtensionCapability.TRENDING),
            adFree = true,
            accountRequired = false,
            staticTracks = listOf(ProviderStaticTrack("main", "Radio Paradise Main Mix", "Radio Paradise", "Eclectic", "https://stream.radioparadise.com/aac-128"))
        )
        assertNull(radio.validate())
        assertEquals(radio.staticTracks, ThirdPartyExtensionPackage.parse(radio.toJson().toString()).staticTracks)
    }

    @Test
    fun rejectsInsecureStaticStreamUrls() {
        val radio = validPackage().copy(
            capabilities = setOf(ExtensionCapability.AUDIO_STREAM),
            searchPath = null,
            searchQueryParameter = null,
            staticTracks = listOf(ProviderStaticTrack("main", "Station", "Provider", "Radio", "http://stream.example.org/live"))
        )
        assertNotNull(radio.validate())
    }

    @Test
    fun curatedDirectoryPackagesPassManifestValidation() {
        assertTrue(ExtensionDirectory.featured.isNotEmpty())
        assertTrue(ExtensionDirectory.featured.all { it.manifest.validate() == null })
        assertTrue(ExtensionDirectory.featured.any { it.manifest.adFree && !it.manifest.accountRequired })
    }

    @Test
    fun requiresVersionAndNetworkPermission() {
        assertNotNull(validPackage().copy(version = "latest").validate())
        assertNotNull(validPackage().copy(permissions = emptySet()).validate())
        assertTrue(validPackage().copy(name = "").validate() != null)
    }
}
