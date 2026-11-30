package com.hexarhythm

import android.content.Context
import org.json.JSONArray

enum class ExtensionKind {
    MUSIC_SERVICE,
    AUDIO_SOURCE,
    CATALOG_PROVIDER,
    LYRICS_PROVIDER,
    UTILITY
}

enum class ExtensionCapability {
    CATALOG_SEARCH,
    TRENDING,
    AUDIO_STREAM,
    OFFICIAL_PLAYBACK,
    ACCOUNT_LINK,
    PLAYLIST_SYNC,
    LYRICS,
    DOWNLOADS,
    PRIVACY_FILTERING
}

enum class ExtensionPermission {
    NETWORK,
    ACCOUNT_ACCESS,
    PLAYBACK_CONTROL,
    LOCAL_MEDIA
}

enum class ExtensionIntegrationState {
    READY,
    PARTIAL,
    REQUIRES_OFFICIAL_API,
    PROVIDER_INSTALLATION_REQUIRED
}

data class ExtensionManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val kind: ExtensionKind,
    val capabilities: Set<ExtensionCapability>,
    val permissions: Set<ExtensionPermission>,
    val integrationState: ExtensionIntegrationState,
    val isOfficialService: Boolean = false,
    val riskNotice: String? = null,
    val limitation: String? = null
)

interface HexarhythmExtension {
    val manifest: ExtensionManifest
}

/**
 * Central directory and preference store for built-in integrations and
 * third-party provider extensions. Downloaded extensions are metadata-only
 * until their code has passed the app's explicit trust and permission checks.
 */
object ExtensionManager {
    private const val PREFERENCES = "hexarhythm_extensions"
    private const val ENABLED_KEY = "enabled_extension_ids"
    private const val ORDER_KEY = "extension_order"
    private val defaultEnabledIds = setOf("local_files", "audius", "internet_archive", "apple_music", "community_uploads", "jamendo")
    @Volatile private var activeIds: Set<String> = defaultEnabledIds

    fun initialize(context: Context) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val stored = preferences.getStringSet(ENABLED_KEY, null)
        activeIds = stored?.toSet() ?: activeIds
        if (stored != null && "internet_archive" !in stored) {
            activeIds = stored.toSet() + "internet_archive"
            preferences.edit().putStringSet(ENABLED_KEY, activeIds).apply()
        }
    }

    fun isEnabled(id: String): Boolean = id in activeIds

    private val builtIns = listOf(
        ExtensionManifest(
            id = "youtube_music",
            name = "YouTube Music",
            version = "1.0.0",
            description = "YouTube Music catalogue and official playback handoff.",
            kind = ExtensionKind.MUSIC_SERVICE,
            capabilities = setOf(ExtensionCapability.CATALOG_SEARCH),
            permissions = setOf(ExtensionPermission.NETWORK),
            integrationState = ExtensionIntegrationState.REQUIRES_OFFICIAL_API,
            isOfficialService = true,
            limitation = "Background audio and stream extraction are not provided. Playback must use an authorized YouTube experience."
        ),
        ExtensionManifest(
            id = "spotify",
            name = "Spotify",
            version = "1.0.0",
            description = "Spotify catalogue, account connection and supported playback controls.",
            kind = ExtensionKind.MUSIC_SERVICE,
            capabilities = setOf(
                ExtensionCapability.CATALOG_SEARCH,
                ExtensionCapability.ACCOUNT_LINK,
                ExtensionCapability.PLAYLIST_SYNC,
                ExtensionCapability.OFFICIAL_PLAYBACK
            ),
            permissions = setOf(
                ExtensionPermission.NETWORK,
                ExtensionPermission.ACCOUNT_ACCESS,
                ExtensionPermission.PLAYBACK_CONTROL
            ),
            integrationState = ExtensionIntegrationState.REQUIRES_OFFICIAL_API,
            isOfficialService = true,
            riskNotice = "Unofficial clients or modifications may violate Spotify's terms and could result in account restrictions. Hexarhythm will use authorized integration methods only.",
            limitation = "Available playback features depend on Spotify's current API access and account eligibility."
        ),
        ExtensionManifest(
            id = "soundcloud",
            name = "SoundCloud",
            version = "1.0.0",
            description = "Potential SoundCloud integration pending API credentials and explicit licensing for Hexarhythm’s multi-provider streaming use.",
            kind = ExtensionKind.MUSIC_SERVICE,
            capabilities = emptySet(),
            permissions = setOf(ExtensionPermission.NETWORK),
            integrationState = ExtensionIntegrationState.REQUIRES_OFFICIAL_API,
            isOfficialService = true,
            limitation = "Blocked pending explicit written authorization. SoundCloud requires an Artist Pro subscription to register API credentials, and Client Credentials still require a server-side client secret. More importantly, SoundCloud’s API Terms prohibit an alternative on-demand service that aggregates and streams tracks from multiple uploaders or combines SoundCloud streams with other services unless that use is explicitly licensed. Hexarhythm must not enable this provider without that authorization. No catalogue-search or playback capability is currently enabled."
        ),
        ExtensionManifest(
            id = "apple_music",
            name = "Apple Music",
            version = "1.0.0",
            description = "Apple catalogue discovery with a future MusicKit account and playback connection.",
            kind = ExtensionKind.MUSIC_SERVICE,
            capabilities = setOf(
                ExtensionCapability.CATALOG_SEARCH,
                ExtensionCapability.ACCOUNT_LINK,
                ExtensionCapability.OFFICIAL_PLAYBACK
            ),
            permissions = setOf(ExtensionPermission.NETWORK, ExtensionPermission.ACCOUNT_ACCESS),
            integrationState = ExtensionIntegrationState.PARTIAL,
            isOfficialService = true,
            limitation = "Current catalogue discovery uses public iTunes metadata. Full Apple Music playback requires MusicKit authorization."
        ),
        ExtensionManifest(
            id = "deezer",
            name = "Deezer",
            version = "1.0.0",
            description = "Deezer catalogue and playback integration where developer access permits.",
            kind = ExtensionKind.MUSIC_SERVICE,
            capabilities = setOf(
                ExtensionCapability.CATALOG_SEARCH,
                ExtensionCapability.ACCOUNT_LINK,
                ExtensionCapability.OFFICIAL_PLAYBACK
            ),
            permissions = setOf(ExtensionPermission.NETWORK, ExtensionPermission.ACCOUNT_ACCESS),
            integrationState = ExtensionIntegrationState.REQUIRES_OFFICIAL_API,
            isOfficialService = true,
            limitation = "Playback availability depends on Deezer developer and partner permissions."
        ),
        ExtensionManifest(
            id = "local_files",
            name = "Local music",
            version = "1.0.0",
            description = "Play audio files imported into this device.",
            kind = ExtensionKind.AUDIO_SOURCE,
            capabilities = setOf(ExtensionCapability.AUDIO_STREAM),
            permissions = setOf(ExtensionPermission.LOCAL_MEDIA),
            integrationState = ExtensionIntegrationState.READY
        ),
        ExtensionManifest(
            id = "audius",
            name = "Audius",
            version = "1.0.0",
            description = "Search and stream supported Audius tracks.",
            kind = ExtensionKind.MUSIC_SERVICE,
            capabilities = setOf(
                ExtensionCapability.CATALOG_SEARCH,
                ExtensionCapability.TRENDING,
                ExtensionCapability.AUDIO_STREAM
            ),
            permissions = setOf(ExtensionPermission.NETWORK),
            integrationState = ExtensionIntegrationState.PARTIAL,
            isOfficialService = true,
            limitation = "Search and stream endpoints are integrated, but live provider availability, stream expiry and full-track playback still require device validation."
        ),
        ExtensionManifest(
            id = "jamendo",
            name = "Jamendo",
            version = "1.0.0",
            description = "Search and stream independent music with explicit permissive licensing.",
            kind = ExtensionKind.MUSIC_SERVICE,
            capabilities = setOf(ExtensionCapability.CATALOG_SEARCH, ExtensionCapability.AUDIO_STREAM),
            permissions = setOf(ExtensionPermission.NETWORK),
            integrationState = ExtensionIntegrationState.PARTIAL,
            isOfficialService = true,
            limitation = "Requires a Jamendo developer client ID. Only Public Domain, CC0, CC BY and CC BY-SA tracks are eligible; production use must follow Jamendo API and license terms."
        ),
        ExtensionManifest(
            id = "internet_archive",
            name = "Internet Archive",
            version = "1.0.0",
            description = "Search and stream public-domain and selected Creative Commons audio from the Internet Archive. Listener sign-up is not required.",
            kind = ExtensionKind.MUSIC_SERVICE,
            capabilities = setOf(ExtensionCapability.CATALOG_SEARCH, ExtensionCapability.AUDIO_STREAM),
            permissions = setOf(ExtensionPermission.NETWORK),
            integrationState = ExtensionIntegrationState.PARTIAL,
            limitation = "Only items with an explicit Public Domain, CC0, CC BY or CC BY-SA declaration are listed. Rights metadata is supplied by uploaders and should be checked on the item page; live stream and playback validation remains outstanding."
        ),
        ExtensionManifest(
            id = "community_uploads",
            name = "Hexarhythm Community",
            version = "1.0.0",
            description = "Stream music uploaded by users who confirm they have the necessary rights.",
            kind = ExtensionKind.AUDIO_SOURCE,
            capabilities = setOf(ExtensionCapability.AUDIO_STREAM),
            permissions = setOf(ExtensionPermission.NETWORK),
            integrationState = ExtensionIntegrationState.PARTIAL,
            limitation = "Requires valid Supabase configuration and the community upload rights-attestation migration. Upload, playback and moderation need deployment testing."
        ),
        ExtensionManifest(
            id = "provider_extensions",
            name = "Third-party provider extensions",
            version = "1.0.0",
            description = "Additional catalogue, audio-source, lyrics and utility providers.",
            kind = ExtensionKind.CATALOG_PROVIDER,
            capabilities = setOf(
                ExtensionCapability.CATALOG_SEARCH,
                ExtensionCapability.AUDIO_STREAM,
                ExtensionCapability.LYRICS
            ),
            permissions = setOf(ExtensionPermission.NETWORK),
            integrationState = ExtensionIntegrationState.PROVIDER_INSTALLATION_REQUIRED
        )
    )

    fun all(): List<ExtensionManifest> = builtIns

    fun find(id: String): ExtensionManifest? = builtIns.firstOrNull { it.id == id }

    fun enabledIds(context: Context): Set<String> {
        val stored = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getStringSet(ENABLED_KEY, null)
        return stored?.toSet() ?: defaultEnabledIds
    }

    fun isEnabled(context: Context, id: String): Boolean = id in enabledIds(context)

    fun setEnabled(context: Context, id: String, enabled: Boolean) {
        require(find(id) != null) { "Unknown extension: $id" }
        val updated = enabledIds(context).toMutableSet()
        if (enabled) updated += id else updated -= id
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(ENABLED_KEY, updated)
            .apply()
        activeIds = updated.toSet()
    }

    fun ordered(context: Context): List<ExtensionManifest> {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val savedOrder = preferences.getString(ORDER_KEY, null)
            ?.let { raw -> runCatching { JSONArray(raw) }.getOrNull() }
            ?.let { array -> (0 until array.length()).map { array.optString(it) } }
            .orEmpty()
        val byId = builtIns.associateBy { it.id }
        val ordered = savedOrder.mapNotNull(byId::get).distinct()
        return ordered + builtIns.filterNot { it.id in ordered.map(ExtensionManifest::id) }
    }

    fun setOrder(context: Context, ids: List<String>) {
        val knownIds = builtIns.map { it.id }.toSet()
        require(ids.all { it in knownIds }) { "Extension order contains an unknown extension." }
        val completeOrder = (ids + builtIns.map { it.id }).distinct()
        val json = JSONArray().apply { completeOrder.forEach { put(it) } }
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(ORDER_KEY, json.toString())
            .apply()
    }
}
