package com.mustafamclngn.rhapsode.domain.usecase

import com.mustafamclngn.rhapsode.domain.matching.TrackMatcher
import com.mustafamclngn.rhapsode.domain.model.AudioMatch
import com.mustafamclngn.rhapsode.domain.model.Confidence
import com.mustafamclngn.rhapsode.domain.model.MatchStatus
import com.mustafamclngn.rhapsode.domain.model.QuotaExceededException
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.model.YouTubeCandidate
import com.mustafamclngn.rhapsode.domain.repository.MatchCache
import com.mustafamclngn.rhapsode.domain.repository.MatchCandidateSource
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MatchTracksUseCaseTest {

    private val track = Track("sp1", "Blinding Lights", "The Weeknd", emptyList(), 200_000)
    private val oldMatch = AudioMatch(YouTubeCandidate("old", "x", "x", "", 1), 80, Confidence.HIGH, emptyList())
    private val good = YouTubeCandidate("new", "Blinding Lights", "The Weeknd - Topic", "Provided to YouTube by XO", 200_000)

    private class FakeCache(vararg saved: Pair<String, AudioMatch>) : MatchCache {
        val map = mutableMapOf(*saved)
        override suspend fun get(track: Track) = map[track.spotifyId]
        override suspend fun put(track: Track, match: AudioMatch) { map[track.spotifyId] = match }
        override suspend fun remove(track: Track) { map.remove(track.spotifyId) }
    }

    private fun source(results: () -> List<YouTubeCandidate>) = object : MatchCandidateSource {
        override suspend fun findCandidates(query: String, maxResults: Int) = results()
    }

    private fun run(cache: MatchCache, force: Boolean, results: () -> List<YouTubeCandidate>): MatchStatus = runBlocking {
        MatchTracksUseCase(TrackMatcher(source(results)), cache)(listOf(track), forceRefresh = force).toList().last().second
    }

    private fun MatchStatus.videoId() = (this as MatchStatus.Matched).match.candidate.videoId

    @Test fun normalScanUsesSavedMatchWithoutSearching() {
        assertEquals("old", run(FakeCache("sp1" to oldMatch), force = false) { error("must not search") }.videoId())
    }

    @Test fun rescanReplacesSavedMatch() {
        val cache = FakeCache("sp1" to oldMatch)
        assertEquals("new", run(cache, force = true) { listOf(good) }.videoId())
        assertEquals("new", cache.map["sp1"]!!.candidate.videoId)
    }

    @Test fun rescanDropsSavedMatchWhenNothingFitsAnymore() {
        val cache = FakeCache("sp1" to oldMatch)
        assertEquals(MatchStatus.NotFound, run(cache, force = true) { emptyList() })
        assertNull(cache.map["sp1"])
    }

    @Test fun rescanKeepsSavedMatchWhenQuotaRunsOut() {
        val cache = FakeCache("sp1" to oldMatch)
        assertEquals("old", run(cache, force = true) { throw QuotaExceededException() }.videoId())
        assertEquals("old", cache.map["sp1"]!!.candidate.videoId)
    }
}
