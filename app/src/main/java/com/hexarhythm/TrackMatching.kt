package com.hexarhythm

import java.text.Normalizer
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/** Conservative cross-catalogue matching. Metadata matches never grant playback rights. */
object TrackMatcher {
    data class Match(val track: Track, val score: Int)

    fun rank(target: Track, candidates: Iterable<Track>): List<Match> =
        candidates.mapNotNull { candidate -> score(target, candidate)?.let { Match(candidate, it) } }
            .sortedWith(
                compareByDescending<Match> { it.score }
                    // Prefer full-length audio over metadata-only or preview entries on equal matches.
                    .thenBy { if (it.track.isPreview) 1 else 0 }
                    .thenBy { if (it.track.streamUrl.isBlank()) 1 else 0 }
                    .thenByDescending { sourcePreference(it.track) }
                    .thenBy { it.track.providerKey }
                    .thenBy { it.track.id }
            )

    /**
     * Deterministic tie-breaker for equally good playable matches.
     * It prefers device-owned or community/publicly licensed delivery paths;
     * it does not claim to detect advertisements embedded inside audio.
     */
    internal fun sourcePreference(track: Track): Int = when {
        track.providerKey == "local_files" -> 100
        track.providerKey == "community_uploads" -> 90
        track.source.equals("Internet Archive", ignoreCase = true) -> 80
        track.source.equals("Jamendo", ignoreCase = true) -> 75
        track.providerKey == "audius" -> 70
        track.id.startsWith("ext:") -> 40
        else -> 20
    }

    fun rankAlternatives(target: Track, candidates: Iterable<Track>, excludedSources: Set<String>): List<Match> {
        val excluded = excludedSources.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        return rank(target, candidates).filterNot { match ->
            match.track.providerKey in excluded ||
                match.track.source.trim().lowercase(Locale.ROOT) in excluded
        }
    }

    /** Typo-tolerant ranking for user-entered catalogue searches. */
    fun rankSearch(query: String, candidates: Iterable<Track>): List<Match> {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isBlank()) return emptyList()
        return candidates.mapNotNull { track ->
            val title = normalize(track.title)
            val artist = normalize(track.artist)
            val combined = "$title $artist"
            val exact = when {
                title == normalizedQuery -> 100
                title.startsWith(normalizedQuery) -> 96
                title.contains(normalizedQuery) -> 92
                artist == normalizedQuery -> 90
                combined.contains(normalizedQuery) -> 86
                else -> 0
            }
            val fuzzyTitle = similarity(normalizedQuery, title)
            val fuzzyArtist = similarity(normalizedQuery, artist)
            val fuzzyCombined = similarity(normalizedQuery, combined)
            val fuzzy = (maxOf(fuzzyTitle, fuzzyArtist * 0.94, fuzzyCombined * 0.98) * 84).roundToInt()
            val score = maxOf(exact, fuzzy)
            if (score >= 42) Match(track, score) else null
        }.sortedWith(compareByDescending<Match> { it.score }.thenBy { it.track.title.lowercase(Locale.ROOT) })
    }

    fun score(target: Track, candidate: Track): Int? {
        val targetIsrc = target.isrc.normalizedIsrc()
        val candidateIsrc = candidate.isrc.normalizedIsrc()
        if (targetIsrc != null && candidateIsrc != null) return if (targetIsrc == candidateIsrc) 100 else null

        // A live take, remix, acoustic or instrumental cut is a different recording.
        if (versionTags(target.title) != versionTags(candidate.title)) return null
        val titleScore = similarity(normalize(target.title), normalize(candidate.title))
        val artistScore = similarity(normalize(target.artist), normalize(candidate.artist))
        if (titleScore < 0.94 || artistScore < 0.90) return null
        if (target.durationSeconds > 0 && candidate.durationSeconds > 0) {
            val difference = kotlin.math.abs(target.durationSeconds - candidate.durationSeconds)
            val tolerance = max(12, (max(target.durationSeconds, candidate.durationSeconds) * 0.05).toInt())
            if (difference > tolerance) return null
        }
        val titleBonus = (titleScore * 3).roundToInt()
        val artistBonus = (artistScore * 2).roundToInt()
        val durationBonus = if (target.durationSeconds > 0 && candidate.durationSeconds > 0) {
            val difference = kotlin.math.abs(target.durationSeconds - candidate.durationSeconds)
            val tolerance = max(12, (max(target.durationSeconds, candidate.durationSeconds) * 0.05).toInt())
            (3.0 * (1.0 - difference.toDouble() / tolerance.coerceAtLeast(1))).coerceIn(0.0, 3.0).roundToInt()
        } else 0
        val albumBonus = if (normalize(target.album).isNotBlank() && normalize(target.album) == normalize(candidate.album)) 1 else 0
        val isrcBonus = if (targetIsrc == null && candidateIsrc != null) 1 else 0
        return (90 + titleBonus + artistBonus + durationBonus + albumBonus + isrcBonus).coerceAtMost(99)
    }

    private val versionWords = listOf(
        "live" to Regex("\\blive\\b|\\bunplugged\\b|\\bin concert\\b"),
        "remix" to Regex("\\bremix(ed)?\\b|\\bbootleg\\b|\\bmashup\\b|\\bvip mix\\b|\\b(club|dub|extended) (mix|edit)\\b|\\brework\\b|\\bflip\\b"),
        "acoustic" to Regex("\\bacoustic\\b|\\bstripped\\b"),
        "instrumental" to Regex("\\binstrumental\\b|\\bkaraoke\\b|\\bbacking track\\b|\\ba cappella\\b|\\bacapella\\b"),
        "cover" to Regex("\\bcover\\b|\\btribute\\b|\\bin the style of\\b"),
        "demo" to Regex("\\bdemo\\b|\\bearly version\\b|\\balternate (version|take)\\b"),
        "tempo" to Regex("\\bsped up\\b|\\bslowed\\b|\\breverb\\b|\\bnightcore\\b|\\b8d\\b")
    )

    /**
     * Version markers that make a different recording. Only text inside brackets or after a
     * " - " suffix counts, so titles such as "Live Forever" or "Cover Me" are not misread.
     */
    internal fun versionTags(title: String): Set<String> {
        val lowered = Normalizer.normalize(title, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
        val segments = Regex("\\(([^)]*)\\)|\\[([^]]*)]").findAll(lowered)
            .map { (it.groupValues[1] + " " + it.groupValues[2]).trim() }.toMutableList()
        lowered.substringAfter(" - ", "").takeIf { it.isNotBlank() }?.let { segments += it }
        val text = segments.joinToString(" ")
        return versionWords.filter { (_, pattern) -> pattern.containsMatchIn(text) }.mapTo(sortedSetOf()) { it.first }
    }

    internal fun normalize(value: String): String =
        Normalizer.normalize(value.trim(), Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^]]*]"), " ")
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ")
            .trim().replace(Regex("\\s+"), " ")

    private fun String?.normalizedIsrc(): String? =
        this?.uppercase(Locale.ROOT)?.filter { it.isLetterOrDigit() }?.takeIf { it.length == 12 }

    private fun similarity(first: String, second: String): Double {
        if (first.isBlank() || second.isBlank()) return 0.0
        if (first == second) return 1.0
        val previous = IntArray(second.length + 1) { it }
        val current = IntArray(second.length + 1)
        for (i in first.indices) {
            current[0] = i + 1
            for (j in second.indices) {
                val cost = if (first[i] == second[j]) 0 else 1
                current[j + 1] = minOf(current[j] + 1, previous[j + 1] + 1, previous[j] + cost)
            }
            for (j in previous.indices) previous[j] = current[j]
        }
        return 1.0 - previous[second.length].toDouble() / max(first.length, second.length)
    }
}


/** Stable provider identity, independent of a provider's user-facing display name. */
object TrackProviderIdentity {
    const val EXTRA_PROVIDER_KEY = "com.hexarhythm.extra.PROVIDER_KEY"
    const val EXTRA_IDENTITY_KEY = "com.hexarhythm.extra.IDENTITY_KEY"
}

val Track.providerKey: String
    get() {
        if (id.startsWith("ext:")) {
            val packageId = id.removePrefix("ext:").substringBefore(':')
            if (packageId.isNotBlank()) return "extension:${packageId.lowercase(Locale.ROOT)}"
        }
        if (source.equals("Audius", ignoreCase = true)) return "audius"
        if (source.equals("Jamendo", ignoreCase = true)) return "jamendo"
        if (streamUrl.contains("/storage/v1/object/public/community-audio/", ignoreCase = true)) {
            return "community_uploads"
        }
        if (source.equals("On device", ignoreCase = true) || streamUrl.startsWith("file:", ignoreCase = true)) {
            return "local_files"
        }
        return "source:${source.trim().lowercase(Locale.ROOT)}"
    }
