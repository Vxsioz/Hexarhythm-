package com.hexarhythm

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InternetArchiveRepositoryTest {
    @Test
    fun acceptsOnlyPublicDomainAndPermissiveCreativeCommonsDeclarations() {
        assertTrue(InternetArchiveRepository.isPermittedLicense("https://creativecommons.org/publicdomain/zero/1.0/"))
        assertTrue(InternetArchiveRepository.isPermittedLicense("https://creativecommons.org/licenses/by/4.0/"))
        assertTrue(InternetArchiveRepository.isPermittedLicense("https://creativecommons.org/licenses/by-sa/4.0/"))
        assertFalse(InternetArchiveRepository.isPermittedLicense("https://evil.example/publicdomain/zero/1.0/"))
        assertFalse(InternetArchiveRepository.isPermittedLicense("https://creativecommons.org/licenses/by-nc/4.0/"))
        assertFalse(InternetArchiveRepository.isPermittedLicense("https://creativecommons.org/licenses/by-nd/4.0/"))
        assertFalse(InternetArchiveRepository.isPermittedLicense(""))
    }

    @Test
    fun parsesLicensedAudioIntoPlayableStableTrack() {
        val item = JSONObject().put("metadata", JSONObject()
            .put("title", "Open Song")
            .put("creator", JSONArray().put("Artist One").put("Artist Two"))
            .put("licenseurl", "https://creativecommons.org/licenses/by/4.0/")
            .put("album", "Open Album"))
            .put("files", JSONArray().put(JSONObject()
                .put("name", "Open Song.mp3")
                .put("format", "VBR MP3")
                .put("length", "185.5")))
        val track = InternetArchiveRepository.parseTrack("open-song-123", item)
        assertNotNull(track)
        assertEquals("Internet Archive", track!!.source)
        assertEquals("Open Song", track.title)
        assertEquals("Artist One, Artist Two", track.artist)
        assertEquals(185, track.durationSeconds)
        assertTrue(track.streamUrl.startsWith("https://archive.org/download/open-song-123/"))
        assertEquals("https://archive.org/details/open-song-123", track.externalUrl)
        assertEquals("https://creativecommons.org/licenses/by/4.0/", track.licenseUrl)
    }

    @Test
    fun rejectsUnlicensedItemsAndItemsWithoutPlayableAudio() {
        val unlicensed = JSONObject().put("metadata", JSONObject().put("title", "Unknown rights"))
            .put("files", JSONArray().put(JSONObject().put("name", "track.mp3").put("format", "MP3")))
        assertNull(InternetArchiveRepository.parseTrack("unknown-rights", unlicensed))
        val noAudio = JSONObject().put("metadata", JSONObject()
            .put("title", "Licensed text")
            .put("licenseurl", "https://creativecommons.org/licenses/by/4.0/"))
            .put("files", JSONArray().put(JSONObject().put("name", "book.pdf").put("format", "PDF")))
        assertNull(InternetArchiveRepository.parseTrack("licensed-text", noAudio))
    }

    @Test
    fun rejectsMissingOrShortDurationEvenWhenLicenseIsPermissive() {
        val metadata = JSONObject().put("title", "Short").put("licenseurl", "https://creativecommons.org/licenses/by/4.0/")
        val missing = JSONObject().put("metadata", metadata).put("files", JSONArray().put(JSONObject().put("name", "track.mp3")))
        val short = JSONObject().put("metadata", metadata).put("files", JSONArray().put(JSONObject().put("name", "track.mp3").put("length", "32")))
        assertNull(InternetArchiveRepository.parseTrack("missing-length", missing))
        assertNull(InternetArchiveRepository.parseTrack("short-length", short))
    }

    @Test
    fun skipsPreviewOrUndurationedMp3WhenAFullAlternateFileExists() {
        val item = JSONObject().put("metadata", JSONObject()
            .put("title", "Archive Audio")
            .put("licenseurl", "https://creativecommons.org/licenses/by/4.0/"))
            .put("files", JSONArray()
                .put(JSONObject().put("name", "preview.mp3").put("length", "30"))
                .put(JSONObject().put("name", "unknown-length.mp3"))
                .put(JSONObject().put("name", "full-song.ogg").put("length", "183.7")))
        val track = InternetArchiveRepository.parseTrack("archive-audio", item)
        assertNotNull(track)
        assertEquals(183, track!!.durationSeconds)
        assertTrue(track.streamUrl.endsWith("full-song.ogg"))
    }

    @Test
    fun skipsPrivateFilesAndChoosesAnAudioFile() {
        val item = JSONObject().put("metadata", JSONObject()
            .put("title", "Archive Audio")
            .put("licenseurl", "https://creativecommons.org/publicdomain/mark/1.0/"))
            .put("files", JSONArray()
                .put(JSONObject().put("name", "private.mp3").put("format", "MP3").put("private", "true"))
                .put(JSONObject().put("name", "cover.jpg").put("format", "JPEG"))
                .put(JSONObject().put("name", "public.ogg").put("format", "Ogg Vorbis").put("length", "180")))
        val track = InternetArchiveRepository.parseTrack("archive-audio", item)
        assertNotNull(track)
        assertTrue(track!!.streamUrl.endsWith("public.ogg"))
    }
}