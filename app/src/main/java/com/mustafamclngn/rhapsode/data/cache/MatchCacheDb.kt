package com.mustafamclngn.rhapsode.data.cache

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.mustafamclngn.rhapsode.domain.matching.MatchScorer
import com.mustafamclngn.rhapsode.domain.model.AudioMatch
import com.mustafamclngn.rhapsode.domain.model.Confidence
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.model.YouTubeCandidate
import com.mustafamclngn.rhapsode.domain.repository.MatchCache
import javax.inject.Inject

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val spotifyTrackId: String,
    val isrc: String?,
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val durationMs: Long,
    val score: Int,
    val confidence: String,
    val reasons: String,
    val matchedAt: Long = System.currentTimeMillis(),
    /** The MatchScorer.RULES_VERSION this match was made with. */
    val rulesVersion: Int = MatchScorer.RULES_VERSION,
    /** Phase 2: the download module can store the local file URI here (add a migration). */
)

@Dao
interface MatchDao {
    @Query(
        "SELECT * FROM matches WHERE rulesVersion = :rulesVersion " +
            "AND (spotifyTrackId = :id OR (isrc IS NOT NULL AND isrc = :isrc)) LIMIT 1",
    )
    suspend fun find(id: String, isrc: String?, rulesVersion: Int): MatchEntity?

    @Query("DELETE FROM matches WHERE spotifyTrackId = :id OR (isrc IS NOT NULL AND isrc = :isrc)")
    suspend fun delete(id: String, isrc: String?)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MatchEntity)
}

@Database(entities = [MatchEntity::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun matchDao(): MatchDao
}

/** Same ISRC on another playlist/album = same recording, so it reuses the match for free. */
class RoomMatchCache @Inject constructor(private val dao: MatchDao) : MatchCache {

    override suspend fun get(track: Track): AudioMatch? = dao.find(track.spotifyId, track.isrc, MatchScorer.RULES_VERSION)?.let {
        AudioMatch(
            candidate = YouTubeCandidate(it.videoId, it.title, it.channelTitle, "", it.durationMs),
            score = it.score,
            confidence = Confidence.valueOf(it.confidence),
            reasons = it.reasons.split("\n"),
        )
    }

    override suspend fun remove(track: Track) = dao.delete(track.spotifyId, track.isrc)

    override suspend fun put(track: Track, match: AudioMatch) {
        // LOW matches are saved too, or they'd cost searches on every scan. Rescan replaces them.
        dao.upsert(
            MatchEntity(
                spotifyTrackId = track.spotifyId,
                isrc = track.isrc,
                videoId = match.candidate.videoId,
                title = match.candidate.title,
                channelTitle = match.candidate.channelTitle,
                durationMs = match.candidate.durationMs,
                score = match.score,
                confidence = match.confidence.name,
                reasons = match.reasons.joinToString("\n"),
            ),
        )
    }
}
