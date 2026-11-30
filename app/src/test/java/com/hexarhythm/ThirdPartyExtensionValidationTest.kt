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
    fun requiresVersionAndNetworkPermission() {
        assertNotNull(validPackage().copy(version = "latest").validate())
        assertNotNull(validPackage().copy(permissions = emptySet()).validate())
        assertTrue(validPackage().copy(name = "").validate() != null)
    }
}
