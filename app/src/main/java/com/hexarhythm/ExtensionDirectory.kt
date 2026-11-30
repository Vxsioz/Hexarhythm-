package com.hexarhythm

data class CuratedExtensionListing(
    val manifest: ThirdPartyExtensionPackage,
    val category: String,
    val infoUrl: String,
    val termsNote: String
)

/**
 * Small curated directory. Every entry is a declarative package: no downloaded code is executed.
 * Add new listings only after checking the provider's published ad, account and third-party-use
 * policies. These claims describe the provider itself, not Hexarhythm or an ad-blocking feature.
 */
object ExtensionDirectory {
    val featured = listOf(
        CuratedExtensionListing(
            manifest = ThirdPartyExtensionPackage(
                id = "radio_paradise",
                name = "Radio Paradise",
                version = "1.0.0",
                description = "Listen to Radio Paradise's curated Main Mix stream directly in Hexarhythm. Free, commercial-free listening with no listener account required. This is continuous radio, not on-demand song selection.",
                publisher = "Radio Paradise",
                baseUrl = "https://radioparadise.com",
                searchPath = null,
                searchQueryParameter = null,
                capabilities = setOf(
                    ExtensionCapability.CATALOG_SEARCH,
                    ExtensionCapability.TRENDING,
                    ExtensionCapability.AUDIO_STREAM
                ),
                permissions = setOf(ExtensionPermission.NETWORK),
                adFree = true,
                accountRequired = false,
                staticTracks = listOf(
                    ProviderStaticTrack(
                        id = "main_mix",
                        title = "Radio Paradise · Main Mix",
                        artist = "Radio Paradise",
                        genre = "Eclectic · Rock · Electronic · World",
                        streamUrl = "https://stream.radioparadise.com/aac-128"
                    )
                )
            ),
            category = "Live radio · Eclectic",
            infoUrl = "https://radioparadise.com",
            termsNote = "Commercial-free and listener-supported. Basic listening does not require registration. Stream availability and programming are controlled by Radio Paradise."
        )
    )
}
