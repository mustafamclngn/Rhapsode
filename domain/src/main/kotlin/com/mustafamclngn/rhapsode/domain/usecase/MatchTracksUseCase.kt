package com.mustafamclngn.rhapsode.domain.usecase

import com.mustafamclngn.rhapsode.domain.matching.TrackMatcher
import com.mustafamclngn.rhapsode.domain.model.MatchStatus
import com.mustafamclngn.rhapsode.domain.model.QuotaExceededException
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.repository.MatchCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * Emits (spotifyTrackId, status) updates as each track is resolved.
 * Cache first, then YouTube with bounded parallelism. Once quota runs out,
 * every remaining track is marked QuotaExhausted instead of failing.
 */
class MatchTracksUseCase @Inject constructor(
    private val matcher: TrackMatcher,
    private val cache: MatchCache,
) {
    operator fun invoke(tracks: List<Track>, parallelism: Int = 3): Flow<Pair<String, MatchStatus>> = channelFlow {
        val gate = Semaphore(parallelism)
        val quotaGone = AtomicBoolean(false)

        for (track in tracks) {
            launch {
                gate.withPermit {
                    cache.get(track)?.let {
                        send(track.spotifyId to MatchStatus.Matched(it, fromCache = true)); return@withPermit
                    }
                    if (quotaGone.get()) { send(track.spotifyId to MatchStatus.QuotaExhausted); return@withPermit }

                    send(track.spotifyId to MatchStatus.Searching)
                    val status = try {
                        matcher.match(track)
                            ?.also { cache.put(track, it) }
                            ?.let { MatchStatus.Matched(it) }
                            ?: MatchStatus.NotFound
                    } catch (e: QuotaExceededException) {
                        quotaGone.set(true); MatchStatus.QuotaExhausted
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        MatchStatus.Failed(e.message ?: e::class.simpleName.orEmpty())
                    }
                    send(track.spotifyId to status)
                }
            }
        }
    }
}
