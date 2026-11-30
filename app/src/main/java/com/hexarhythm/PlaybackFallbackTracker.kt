package com.hexarhythm

/**
 * Tracks provider failures per queue occurrence so a failed source is not retried
 * indefinitely, while a later replay of the same track gets a fresh attempt budget.
 */
class PlaybackFallbackTracker(
    private val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS
) {
    private val attempts = mutableMapOf<String, LinkedHashSet<String>>()
    private val resolving = mutableSetOf<String>()
    private var activeOccurrence: String? = null

    init {
        require(maxAttempts > 0)
    }

    @Synchronized
    fun onMediaTransition(mediaId: String, itemIndex: Int) {
        val occurrence = occurrenceKey(mediaId, itemIndex)
        if (activeOccurrence != occurrence) {
            attempts.clear()
            resolving.clear()
            activeOccurrence = occurrence
        }
    }

    @Synchronized
    fun recordFailure(mediaId: String, itemIndex: Int, provider: String): Set<String> {
        val normalized = provider.trim().lowercase(java.util.Locale.ROOT)
        if (normalized.isBlank()) return emptySet()
        val key = occurrenceKey(mediaId, itemIndex)
        return attempts.getOrPut(key) { linkedSetOf() }.apply { add(normalized) }.toSet()
    }

    @Synchronized
    fun hasReachedLimit(mediaId: String, itemIndex: Int): Boolean =
        attempts[occurrenceKey(mediaId, itemIndex)].orEmpty().size >= maxAttempts

    @Synchronized
    fun beginResolution(mediaId: String, itemIndex: Int): Boolean {
        val key = occurrenceKey(mediaId, itemIndex)
        if (hasReachedLimit(mediaId, itemIndex)) return false
        return resolving.add(key)
    }

    @Synchronized
    fun finishResolution(mediaId: String, itemIndex: Int) {
        resolving.remove(occurrenceKey(mediaId, itemIndex))
    }

    @Synchronized
    fun excludedProviders(mediaId: String, itemIndex: Int): Set<String> =
        attempts[occurrenceKey(mediaId, itemIndex)].orEmpty().toSet()

    private fun occurrenceKey(mediaId: String, itemIndex: Int) = "$itemIndex:$mediaId"

    companion object {
        const val DEFAULT_MAX_ATTEMPTS = 8
    }
}
