package com.hexarhythm

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class JamendoRepositoryTest {
    @Test fun onlyPermissivePublicLicensesAreAccepted() {
        assertTrue(JamendoRepository.isPermittedLicense("https://creativecommons.org/licenses/by/4.0/"))
        assertTrue(JamendoRepository.isPermittedLicense("https://creativecommons.org/licenses/by-sa/4.0/"))
        assertTrue(JamendoRepository.isPermittedLicense("https://creativecommons.org/publicdomain/zero/1.0/"))
        assertFalse(JamendoRepository.isPermittedLicense("https://creativecommons.org/licenses/by-nc/4.0/"))
        assertFalse(JamendoRepository.isPermittedLicense("https://creativecommons.org/licenses/by-nd/4.0/"))
        assertFalse(JamendoRepository.isPermittedLicense(""))
        assertFalse(JamendoRepository.isPermittedLicense("https://evil.example/publicdomain/zero/1.0"))
        assertFalse(JamendoRepository.isPermittedLicense("https://evil.example/publicdomain/mark/1.0"))
    }

    @Test fun parsesLicensedFullTrackAndPreservesProviderIdentity() {
        val track = JamendoRepository.parseTrack(JSONObject()
            .put("id", 12345).put("name", "Open Song").put("artist_name", "Artist One")
            .put("duration", 210).put("audio", "https://cdn.example.org/open-song.mp3")
            .put("license_ccurl", "https://creativecommons.org/licenses/by/4.0/")
            .put("album_name", "Open Album").put("album_image", "https://cdn.example.org/cover.jpg"))
        assertNotNull(track)
        assertEquals("Jamendo", track!!.source)
        assertEquals("jamendo:12345", track.id)
        assertEquals("Open Song", track.title)
        assertEquals(210, track.durationSeconds)
        assertEquals("https://creativecommons.org/licenses/by/4.0/", track.licenseUrl)
        assertEquals("Open Album", track.album)
        assertTrue(PlaybackPolicy.isEligible(track))
    }

    @Test fun chartTrackUsesTheSameLicenseAndFullLengthRequirements() {
        val chartTrack = JSONObject()
            .put("id", 9876).put("name", "Trending Song").put("artist_name", "Chart Artist")
            .put("duration", 205).put("audio", "https://cdn.example.org/trending.mp3")
            .put("license_ccurl", "https://creativecommons.org/licenses/by-sa/4.0/")
        val accepted = JamendoRepository.parseTrack(chartTrack)
        assertNotNull(accepted)
        assertEquals("jamendo:9876", accepted!!.id)
        assertNull(JamendoRepository.parseTrack(JSONObject(chartTrack.toString())
            .put("license_ccurl", "https://creativecommons.org/licenses/by-nc/4.0/")))
        assertNull(JamendoRepository.parseTrack(JSONObject(chartTrack.toString()).put("duration", 30)))
    }

    @Test fun rejectsMissingLicenseShortTracksAndUnsafeStreams() {
        val base = JSONObject().put("id", 1).put("name", "Song").put("artist_name", "Artist")
            .put("duration", 180).put("audio", "https://cdn.example.org/song.mp3")
        assertNull(JamendoRepository.parseTrack(JSONObject(base.toString())))
        assertNull(JamendoRepository.parseTrack(JSONObject(base.toString())
            .put("license_ccurl", "https://creativecommons.org/licenses/by/4.0/").put("duration", 20)))
        assertNull(JamendoRepository.parseTrack(JSONObject(base.toString())
            .put("license_ccurl", "https://creativecommons.org/licenses/by/4.0/").put("audio", "http://cdn.example.org/song.mp3")))
    }
}
