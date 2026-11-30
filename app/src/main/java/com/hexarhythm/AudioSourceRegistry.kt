package com.hexarhythm

import android.net.Uri
import java.io.File

interface AudioSourceProvider {
    val id: String
    fun supports(track: Track): Boolean
    fun resolve(track: Track): Uri?
}
private class LocalFileAudioProvider : AudioSourceProvider {
    override val id = "local_files"
    override fun supports(track: Track) = track.source == "On device" || track.streamUrl.startsWith("file:")
    override fun resolve(track: Track): Uri? {
        val uri = Uri.parse(track.streamUrl)
        if (uri.scheme != "file") return null
        val path = uri.path ?: return null
        return uri.takeIf { File(path).isFile }
    }
}
private class ProviderAudioProvider : AudioSourceProvider {
    override val id = "provider_extensions"
    override fun supports(track: Track) = ProviderRuntime.ownerOf(track) != null
    override fun resolve(track: Track): Uri? = ProviderRuntime.resolveAudioUrl(track)?.let(Uri::parse)
}
private class InternetArchiveAudioProvider : AudioSourceProvider {
    override val id = "internet_archive"
    override fun supports(track: Track) = track.source.equals("Internet Archive", ignoreCase = true)
    override fun resolve(track: Track): Uri? = secureHttpsUri(track.streamUrl)
}
private class JamendoAudioProvider : AudioSourceProvider {\n    override val id = "jamendo"\n    override fun supports(track: Track) = track.source.equals("Jamendo", ignoreCase = true)\n    override fun resolve(track: Track): Uri? = secureHttpsUri(track.streamUrl)\n}\nprivate class AudiusAudioProvider : AudioSourceProvider {
    override val id = "audius"
    override fun supports(track: Track) = track.source.equals("Audius", ignoreCase = true)
    override fun resolve(track: Track): Uri? = secureHttpsUri(track.streamUrl)
}
private class CommunityUploadAudioProvider : AudioSourceProvider {
    override val id = "community_uploads"
    override fun supports(track: Track) = track.streamUrl.contains("/storage/v1/object/public/community-audio/")
    override fun resolve(track: Track): Uri? = secureHttpsUri(track.streamUrl)
}

object AudioSourceRegistry {
    private val providers: List<AudioSourceProvider> = listOf(
        ProviderAudioProvider(), LocalFileAudioProvider(), CommunityUploadAudioProvider(),
        InternetArchiveAudioProvider(), AudiusAudioProvider(), JamendoAudioProvider()
    )
    private fun activeProviders() = providers.filter { it is ProviderAudioProvider || ExtensionManager.isEnabled(it.id) }

    fun providerFor(track: Track): String? = activeProviders().firstNotNullOfOrNull { provider ->
        if (provider.supports(track) && provider.resolve(track) != null) provider.id else null
    }

    /** Tries every eligible provider rather than stopping at the first provider that claims support. */
    fun resolve(track: Track): Uri? {
        // Previews, metadata-only listings and sources that are not ad-free full tracks never reach the player.
        if (track.isPreview || !PlaybackPolicy.isEligible(track)) return null
        return activeProviders().firstNotNullOfOrNull { provider ->
            if (provider.supports(track)) provider.resolve(track) else null
        }
    }

    fun canPlay(track: Track): Boolean = resolve(track) != null
}
private fun secureHttpsUri(value: String): Uri? {
    if (!isPublicHttpsUrl(value)) return null
    return Uri.parse(value)
}
