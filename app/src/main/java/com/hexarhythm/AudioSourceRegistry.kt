package com.hexarhythm

import android.net.Uri
import java.io.File

/**
 * Resolves a catalogue Track into a playable URI without coupling the player
 * to a specific catalogue or storage implementation.
 */
interface AudioSourceProvider {
    val id: String
    fun supports(track: Track): Boolean
    fun resolve(track: Track): Uri?
}

private class LocalFileAudioProvider : AudioSourceProvider {
    override val id = "local_files"

    override fun supports(track: Track): Boolean =
        track.source == "On device" || track.streamUrl.startsWith("file:")

    override fun resolve(track: Track): Uri? {
        val uri = Uri.parse(track.streamUrl)
        if (uri.scheme != "file") return null
        val path = uri.path ?: return null
        return uri.takeIf { File(path).isFile }
    }
}

private class ProviderAudioProvider : AudioSourceProvider {
    override val id = "provider_extensions"

    override fun supports(track: Track): Boolean = ProviderRuntime.ownerOf(track) != null

    override fun resolve(track: Track): Uri? = ProviderRuntime.resolveAudioUrl(track)?.let { Uri.parse(it) }
}

private class AudiusAudioProvider : AudioSourceProvider {
    override val id = "audius"

    override fun supports(track: Track): Boolean =
        track.source.equals("Audius", ignoreCase = true)

    override fun resolve(track: Track): Uri? =
        secureHttpsUri(track.streamUrl)
}

private class CommunityUploadAudioProvider : AudioSourceProvider {
    override val id = "community_uploads"

    override fun supports(track: Track): Boolean =
        track.streamUrl.contains("/storage/v1/object/public/community-audio/")

    override fun resolve(track: Track): Uri? =
        secureHttpsUri(track.streamUrl)
}

object AudioSourceRegistry {
    private val providers: List<AudioSourceProvider> = listOf(
        ProviderAudioProvider(),
        LocalFileAudioProvider(),
        CommunityUploadAudioProvider(),
        AudiusAudioProvider()
    )

    private fun activeProviders(): List<AudioSourceProvider> =
        providers.filter { it is ProviderAudioProvider || ExtensionManager.isEnabled(it.id) }

    fun providerFor(track: Track): String? =
        activeProviders().firstOrNull { it.supports(track) && it.resolve(track) != null }?.id

    fun resolve(track: Track): Uri? {
        val provider = activeProviders().firstOrNull { it.supports(track) } ?: return null
        return provider.resolve(track)
    }

    fun canPlay(track: Track): Boolean = resolve(track) != null

}

private fun secureHttpsUri(value: String): Uri? {
    val uri = Uri.parse(value)
    return uri.takeIf { it.scheme == "https" && !it.host.isNullOrBlank() }
}
