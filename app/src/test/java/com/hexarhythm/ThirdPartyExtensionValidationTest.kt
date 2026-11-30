package com.hexarhythm

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun requiresVersionAndNetworkPermission() {
        assertNotNull(validPackage().copy(version = "latest").validate())
        assertNotNull(validPackage().copy(permissions = emptySet()).validate())
        assertTrue(validPackage().copy(name = "").validate() != null)
    }
}
