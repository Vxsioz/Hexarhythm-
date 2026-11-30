package com.hexarhythm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackFallbackTrackerTest {
    @Test fun failedProvidersAreExcludedForTheCurrentQueueOccurrence() {
        val tracker = PlaybackFallbackTracker()
        tracker.onMediaTransition("song-1", 2)

        tracker.recordFailure("song-1", 2, " Audius ")
        tracker.recordFailure("song-1", 2, "extension:provider-a")

        assertEquals(setOf("audius", "extension:provider-a"), tracker.excludedProviders("song-1", 2))
    }

    @Test fun resolutionCannotRunTwiceForTheSameQueueOccurrence() {
        val tracker = PlaybackFallbackTracker()
        assertTrue(tracker.beginResolution("song-1", 0))
        assertFalse(tracker.beginResolution("song-1", 0))

        tracker.finishResolution("song-1", 0)

        assertTrue(tracker.beginResolution("song-1", 0))
    }

    @Test fun attemptLimitStopsRepeatedProviderFailures() {
        val tracker = PlaybackFallbackTracker(maxAttempts = 2)
        tracker.recordFailure("song-1", 0, "audius")
        assertFalse(tracker.hasReachedLimit("song-1", 0))

        tracker.recordFailure("song-1", 0, "extension:one")

        assertTrue(tracker.hasReachedLimit("song-1", 0))
        assertFalse(tracker.beginResolution("song-1", 0))
    }

    @Test fun newQueueOccurrenceGetsAFreshAttemptBudget() {
        val tracker = PlaybackFallbackTracker(maxAttempts = 1)
        tracker.onMediaTransition("song-1", 0)
        tracker.recordFailure("song-1", 0, "audius")
        assertTrue(tracker.hasReachedLimit("song-1", 0))

        tracker.onMediaTransition("song-1", 1)

        assertFalse(tracker.hasReachedLimit("song-1", 1))
        assertTrue(tracker.excludedProviders("song-1", 1).isEmpty())
    }

    @Test fun sameTrackCanBeReplayedAfterAQueueTransition() {
        val tracker = PlaybackFallbackTracker(maxAttempts = 1)
        tracker.onMediaTransition("song-1", 0)
        tracker.recordFailure("song-1", 0, "audius")

        tracker.onMediaTransition("song-2", 1)
        tracker.onMediaTransition("song-1", 0)

        assertFalse(tracker.hasReachedLimit("song-1", 0))
    }
    @Test fun duplicateProviderFailureIsNotCountedTwice() {
        val tracker = PlaybackFallbackTracker(maxAttempts = 2)
        val first = tracker.recordFailure("song-1", 0, "Audius")
        val repeated = tracker.recordFailure("song-1", 0, " audius ")

        assertTrue(first.isNewFailure)
        assertFalse(repeated.isNewFailure)
        assertEquals(setOf("audius"), repeated.excludedProviders)
        assertFalse(tracker.hasReachedLimit("song-1", 0))
    }

    @Test fun blankProviderFailureDoesNotConsumeAttemptBudget() {
        val tracker = PlaybackFallbackTracker(maxAttempts = 1)
        val result = tracker.recordFailure("song-1", 0, "  ")

        assertFalse(result.isNewFailure)
        assertTrue(result.excludedProviders.isEmpty())
        assertFalse(tracker.hasReachedLimit("song-1", 0))
    }

}
