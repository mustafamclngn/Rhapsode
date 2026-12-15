package com.mustafamclngn.rhapsode.domain.matching

import com.mustafamclngn.rhapsode.domain.model.AudioMatch
import com.mustafamclngn.rhapsode.domain.model.Confidence
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.repository.MatchCandidateSource
import javax.inject.Inject

class TrackMatcher @Inject constructor(
    private val source: MatchCandidateSource,
) {
    private val queryBuilder = QueryBuilder()
    private val scorer = MatchScorer()

    /** @return best match, or null if nothing passed the hard filters. Throws QuotaExceededException. */
    suspend fun match(track: Track): AudioMatch? {
        var best: ScoredCandidate? = null
        for (query in queryBuilder.build(track)) {
            val top = scorer.pickBest(track, source.findCandidates(query, maxResults = 10))
            if (top != null && (best == null || top.score > best.score)) best = top
            if (best?.confidence == Confidence.HIGH) break // don't spend another search
        }
        return best?.let { AudioMatch(it.candidate, it.score, it.confidence, it.reasons) }
    }
}
