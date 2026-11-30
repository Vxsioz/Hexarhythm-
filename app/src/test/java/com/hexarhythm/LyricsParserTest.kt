package com.hexarhythm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {
    @Test
    fun parsesMinutesSecondsAndFractionalTimestamps() {
        val lines = LyricsRepository.parseLrc(
            "[00:01.2]First line\n[02:03.45]Second line\n[03:04.567]Third line"
        )

        assertEquals(3, lines.size)
        assertEquals(1200L, lines[0].timestampMs)
        assertEquals(123450L, lines[1].timestampMs)
        assertEquals(184567L, lines[2].timestampMs)
        assertEquals("First line", lines[0].text)
    }

    @Test
    fun expandsMultipleTimestampsOnOneLine() {
        val lines = LyricsRepository.parseLrc("[00:01.00][00:02.50]Repeated lyric")

        assertEquals(listOf(1000L, 2500L), lines.map { it.timestampMs })
        assertTrue(lines.all { it.text == "Repeated lyric" })
    }

    @Test
    fun ignoresMetadataAndMalformedLines() {
        val lines = LyricsRepository.parseLrc(
            "[ar:Artist]\nnot a timestamp\n[00:03.00]Valid lyric\n[00:99.00]Invalid seconds\n[00:60.00]Also invalid"
        )

        assertEquals(1, lines.size)
        assertEquals("Valid lyric", lines.single().text)
    }


    @Test
    fun appliesPositiveAndNegativeGlobalOffsets() {
        val positive = LyricsRepository.parseLrc(
            "[offset:150]\n[00:01.00]Shifted forward"
        )
        val negative = LyricsRepository.parseLrc(
            "[offset:-1500]\n[00:01.00]Clamped to zero\n[00:03.00]Shifted backward"
        )

        assertEquals(1150L, positive.single().timestampMs)
        assertEquals(listOf(0L, 1500L), negative.map { it.timestampMs })
    }


    @Test
    fun parsesTimestampsBeyondNinetyNineMinutes() {
        val lines = LyricsRepository.parseLrc("[123:45.00]Long recording")

        assertEquals(1, lines.size)
        assertEquals(7_425_000L, lines.single().timestampMs)
        assertEquals("Long recording", lines.single().text)
    }


    @Test
    fun rejectsLyricsFromDifferentArtists() {
        assertTrue(
            !LyricsRepository.isCompatibleSearchResult(
                "Stay", "Rihanna", "Stay", "The Kid LAROI"
            )
        )
    }

    @Test
    fun acceptsMatchingArtistWithFeaturingCredit() {
        assertTrue(
            LyricsRepository.isCompatibleSearchResult(
                "Stay", "Rihanna", "Stay", "Rihanna feat. Mikky Ekko"
            )
        )
    }

    @Test
    fun rejectsDifferentSongTitlesEvenWhenArtistMatches() {
        assertTrue(
            !LyricsRepository.isCompatibleSearchResult(
                "Hello", "Adele", "Rolling in the Deep", "Adele"
            )
        )
    }


    @Test
    fun rejectsLyricsForRecordingsWithVeryDifferentDurations() {
        assertTrue(!LyricsRepository.isCompatibleDuration(210.0, 260.0))
        assertTrue(LyricsRepository.isCompatibleDuration(210.0, 220.0))
    }

    @Test
    fun allowsDurationMatchingWhenOneDurationIsUnavailable() {
        assertTrue(LyricsRepository.isCompatibleDuration(0.0, 245.0))
        assertTrue(LyricsRepository.isCompatibleDuration(245.0, -1.0))
    }


    @Test
    fun matchesNonLatinSongAndArtistNames() {
        assertTrue(
            LyricsRepository.isCompatibleSearchResult(
                "夜に駆ける",
                "YOASOBI",
                "夜に駆ける",
                "YOASOBI"
            )
        )
        assertTrue(
            LyricsRepository.isCompatibleSearchResult(
                "사건의 지평선",
                "윤하",
                "사건의 지평선",
                "윤하"
            )
        )
    }

    @Test
    fun matchesCanonicallyEquivalentUnicodeNames() {
        assertTrue(
            LyricsRepository.isCompatibleSearchResult(
                "Café", "Beyoncé", "Cafe\u0301", "Beyonce\u0301"
            )
        )
        assertTrue(
            LyricsRepository.isCompatibleSearchResult(
                "ＡＢＣ", "Ａｒｔｉｓｔ", "ABC", "Artist"
            )
        )
    }

    @Test
    fun removesInlineEnhancedLrcWordTimestamps() {
        val lines = LyricsRepository.parseLrc(
            "[00:01.00]<00:01.20>Hello <00:01.60>there"
        )

        assertEquals(1, lines.size)
        assertEquals(1000L, lines.single().timestampMs)
        assertEquals("Hello there", lines.single().text)
    }


    @Test
    fun preservesEnhancedLrcWordTimestampsAndTextSegments() {
        val lines = LyricsRepository.parseLrc(
            "[00:01.00]<00:01.20>Hello <00:01.60>there"
        )

        assertEquals(1, lines.size)
        assertEquals("Hello there", lines.single().text)
        assertEquals(
            listOf(LyricWord(1200L, "Hello "), LyricWord(1600L, "there")),
            lines.single().wordTimestamps
        )
    }

    @Test
    fun appliesGlobalOffsetToEnhancedWordTimestamps() {
        val lines = LyricsRepository.parseLrc(
            "[offset:100]\n[00:01.00]<00:01.20>Word"
        )

        assertEquals(listOf(LyricWord(1300L, "Word")), lines.single().wordTimestamps)
    }

    @Test
    fun findsActiveWordUsingPlaybackPosition() {
        val words = listOf(
            LyricWord(1200L, "Hello"),
            LyricWord(1600L, "there"),
            LyricWord(2400L, "friend")
        )

        assertEquals(-1, LyricsRepository.findActiveWordIndex(words, 1199L))
        assertEquals(0, LyricsRepository.findActiveWordIndex(words, 1200L))
        assertEquals(1, LyricsRepository.findActiveWordIndex(words, 2399L))
        assertEquals(2, LyricsRepository.findActiveWordIndex(words, 5000L))
        assertEquals(-1, LyricsRepository.findActiveWordIndex(emptyList(), 5000L))
    }

    @Test
    fun findsActiveLyricLineUsingPlaybackPosition() {
        val lines = listOf(
            LyricLine(1000L, "First"),
            LyricLine(2500L, "Second"),
            LyricLine(5000L, "Third")
        )

        assertEquals(-1, LyricsRepository.findActiveLyricIndex(lines, 999L))
        assertEquals(0, LyricsRepository.findActiveLyricIndex(lines, 1000L))
        assertEquals(1, LyricsRepository.findActiveLyricIndex(lines, 4999L))
        assertEquals(2, LyricsRepository.findActiveLyricIndex(lines, 9000L))
        assertEquals(-1, LyricsRepository.findActiveLyricIndex(emptyList(), 9000L))
    }

    @Test
    fun sortsLinesByTimestamp() {
        val lines = LyricsRepository.parseLrc(
            "[00:05.00]Later\n[00:02.00]Earlier"
        )

        assertEquals(listOf("Earlier", "Later"), lines.map { it.text })
    }
    @Test
    fun preservesEnhancedLrcSpacingAndPunctuation() {
        val lines = LyricsRepository.parseLrc("[00:01.00]<00:01.20>Hello, <00:01.60>  there!")
        assertEquals("Hello,   there!", lines.single().text)
        assertEquals(
            listOf(LyricWord(1200L, "Hello, "), LyricWord(1600L, "  there!")),
            lines.single().wordTimestamps
        )
        assertEquals(lines.single().text, lines.single().wordTimestamps.joinToString("") { it.text })
    }

    @Test
    fun handlesMalformedEnhancedWordTimestampsWithoutLosingLyricText() {
        val lines = LyricsRepository.parseLrc("[00:01.00]Before <00:99.00>broken <00:01.50>valid")
        assertEquals("Before broken valid", lines.single().text)
        assertEquals(
            listOf(LyricWord(1000L, "Before broken "), LyricWord(1500L, "valid")),
            lines.single().wordTimestamps
        )
    }

    @Test
    fun combinesRepeatedEnhancedWordTimestampsInOriginalOrder() {
        val lines = LyricsRepository.parseLrc("[00:01.00]<00:01.20>one<00:01.20> two")
        assertEquals(listOf(LyricWord(1200L, "one two")), lines.single().wordTimestamps)
    }

}
