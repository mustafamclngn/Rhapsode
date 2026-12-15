package com.mustafamclngn.rhapsode.domain.model

data class Playlist(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val ownerName: String?,
    val trackCount: Int?,
)

/**
 * A Spotify track, reduced to what the matcher needs.
 * Spotify's `artists` array does not mark who is "featured", so by convention
 * artists[0] is primary and the rest are treated as featured/co-artists.
 */
data class Track(
    val spotifyId: String,
    val title: String,
    val primaryArtist: String,
    val featuredArtists: List<String>,
    val durationMs: Long,
    val isrc: String? = null,
    val album: String? = null,
) {
    val allArtists: List<String> get() = listOf(primaryArtist) + featuredArtists
}

data class YouTubeCandidate(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val description: String,
    val durationMs: Long,
) {
    val url: String get() = "https://www.youtube.com/watch?v=$videoId"
}

enum class Confidence { HIGH, MEDIUM, LOW }

data class AudioMatch(
    val candidate: YouTubeCandidate,
    val score: Int,
    val confidence: Confidence,
    /** Human-readable scoring trace, e.g. "+40 Topic channel". Shown in the UI for debugging. */
    val reasons: List<String>,
)

sealed interface MatchStatus {
    data object Pending : MatchStatus
    data object Searching : MatchStatus
    data class Matched(val match: AudioMatch, val fromCache: Boolean = false) : MatchStatus
    data object NotFound : MatchStatus
    /** Daily YouTube quota is used up; the track stays queued for tomorrow. */
    data object QuotaExhausted : MatchStatus
    data class Failed(val message: String) : MatchStatus
}

class QuotaExceededException(message: String = "YouTube API quota exceeded") : Exception(message)
