package com.hexarhythm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioInfoTest {
    @Test
    fun describesKnownFormats() {
        assertEquals("MP3 · 320 kbps · 44.1 kHz · Stereo", AudioInfo.describe("audio/mpeg", 320_000, 44_100, 2))
        assertEquals("FLAC · 48 kHz · Stereo", AudioInfo.describe("audio/flac", -1, 48_000, 2))
        assertEquals("AAC · 256 kbps", AudioInfo.describe("audio/mp4a-latm", 256_000, -1, 0))
    }

    @Test
    fun leavesOutUnknownValuesAndReturnsNullWhenNothingIsKnown() {
        assertEquals("Opus · Mono", AudioInfo.describe("audio/opus", 0, 0, 1))
        assertNull(AudioInfo.describe(null, -1, -1, -1))
    }

    @Test
    fun namesUncommonCodecsFromTheirMimeType() {
        assertEquals("MS-WMA", AudioInfo.codecName("audio/x-ms-wma"))
        assertEquals("PCM", AudioInfo.codecName("audio/raw"))
    }
}
