package com.mustafamclngn.rhapsode.domain.repository

import com.mustafamclngn.rhapsode.domain.model.AudioMatch
import com.mustafamclngn.rhapsode.domain.model.Playlist
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.model.YouTubeCandidate

interface SpotifyRepository {
    suspend fun getMyPlaylists(): List<Playlist>
    suspend fun getPlaylistTracks(playlistId: String): List<Track>
}

/**
 * Anything that can turn a text query into YouTube candidates WITH durations.
 * Implementations: YouTube Data API v3 (official, quota-limited) or, later,
 * an alternative source. The matcher never knows which one it is talking to.
 */
interface MatchCandidateSource {
    /** @throws com.mustafamclngn.rhapsode.domain.model.QuotaExceededException */
    suspend fun findCandidates(query: String, maxResults: Int = 10): List<YouTubeCandidate>
}

/** Persistent cache so a track is only ever searched once (quota is the bottleneck). */
interface MatchCache {
    suspend fun get(track: Track): AudioMatch?
    suspend fun put(track: Track, match: AudioMatch)
    suspend fun remove(track: Track)
}

// ---------------------------------------------------------------------------
// Phase 2 seam (NOT implemented yet). A future :feature:download module
// provides an implementation and binds it in DI; nothing else has to change.
// ---------------------------------------------------------------------------
data class DownloadRequest(val track: Track, val match: AudioMatch, val targetFormat: String = "mp3")

sealed interface DownloadState {
    data class Progress(val fraction: Float) : DownloadState
    data class Done(val fileUri: String) : DownloadState
    data class Error(val message: String) : DownloadState
}

interface AudioDownloader {
    fun download(request: DownloadRequest): kotlinx.coroutines.flow.Flow<DownloadState>
}
