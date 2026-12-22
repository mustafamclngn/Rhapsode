package com.mustafamclngn.rhapsode.domain.matching

import com.mustafamclngn.rhapsode.domain.model.AudioMatch
import com.mustafamclngn.rhapsode.domain.model.Confidence
import com.mustafamclngn.rhapsode.domain.model.QuotaExceededException
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.repository.MatchCandidateSource
import javax.inject.Inject

/** A search costs the same quota for 50 results as for 10, and the official upload isn't always near the top. */
private const val RESULTS_PER_SEARCH = 50

class TrackMatcher @Inject constructor(
    private val source: MatchCandidateSource,
) {
    private val queryBuilder = QueryBuilder()
    private val scorer = MatchScorer()

    /** @return best match, or null if nothing passed the hard filters. Throws QuotaExceededException. */
    suspend fun match(track: Track): AudioMatch? {
        var best: ScoredCandidate? = null
        val titlesSeen = mutableListOf<String>()

        suspend fun search(query: String) {
            val found = source.findCandidates(query, maxResults = RESULTS_PER_SEARCH)
            titlesSeen += found.map { it.title }
            best = listOfNotNull(best, scorer.pickBest(track, found)).minWithOrNull(ScoredCandidate.BEST_FIRST)
        }

        for (query in queryBuilder.build(track)) {
            search(query)
            if (best?.confidence == Confidence.HIGH) break // don't spend another search
        }

        // Nothing trustworthy: the official upload may be filed under a Korean, Japanese... title
        if (best == null || best?.confidence == Confidence.LOW) {
            val otherTitle = TitleMatch.otherScriptTitle(TitleNormalizer.coreTitle(track.title), titlesSeen.distinct())
            if (otherTitle != null) {
                try {
                    search(queryBuilder.buildOtherScript(track, otherTitle))
                } catch (e: QuotaExceededException) {
                    if (best == null) throw e // otherwise keep what the first searches found
                }
            }
        }
        return best?.let { AudioMatch(it.candidate, it.score, it.confidence, it.reasons) }
    }
}
