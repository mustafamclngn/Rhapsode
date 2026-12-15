package com.mustafamclngn.rhapsode.domain.matching

import com.mustafamclngn.rhapsode.domain.model.Confidence
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.model.YouTubeCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Synthetic candidates modelled on what YouTube returns for a typical search.
 * Durations are illustrative, not the real values for these recordings.
 */
class MatchScorerTest {

    private val scorer = MatchScorer()

    private val inYourEyesRemix = Track(
        spotifyId = "sp1",
        title = "In Your Eyes (Remix) (feat. Doja Cat)",
        primaryArtist = "The Weeknd",
        featuredArtists = listOf("Doja Cat"),
        durationMs = 238_000,
    )

    private val topicRemix = YouTubeCandidate(
        videoId = "ozMBCFd7fFM", title = "In Your Eyes (Remix)", channelTitle = "The Weeknd - Topic",
        description = "Provided to YouTube by Republic Records\n\nIn Your Eyes (Remix) · The Weeknd · Doja Cat",
        durationMs = 238_500,
    )
    private val topicOriginal = YouTubeCandidate(
        "orig", "In Your Eyes", "The Weeknd - Topic",
        "Provided to YouTube by Republic Records", 237_000,
    )
    private val musicVideo = YouTubeCandidate(
        "mv", "The Weeknd - In Your Eyes (Official Video)", "TheWeekndVEVO", "", 278_000,
    )
    private val lyricVideo = YouTubeCandidate(
        "lyr", "The Weeknd ft. Doja Cat - In Your Eyes Remix (Lyrics)", "7clouds", "", 238_000,
    )
    private val spedUp = YouTubeCandidate(
        "sped", "The Weeknd, Doja Cat - In Your Eyes Remix (sped up)", "speed songs", "", 200_000,
    )
    private val officialAudio = YouTubeCandidate(
        "oa", "The Weeknd - In Your Eyes (Remix) ft. Doja Cat (Official Audio)", "The Weeknd", "", 239_000,
    )

    @Test fun topicRemixBeatsEverythingElse() {
        val best = scorer.pickBest(
            inYourEyesRemix,
            listOf(musicVideo, lyricVideo, spedUp, topicOriginal, officialAudio, topicRemix),
        )!!
        assertEquals("ozMBCFd7fFM", best.candidate.videoId)
        assertEquals(Confidence.HIGH, best.confidence)
    }

    @Test fun officialAudioWinsWhenNoTopicExists() {
        val best = scorer.pickBest(inYourEyesRemix, listOf(musicVideo, lyricVideo, officialAudio))!!
        assertEquals("oa", best.candidate.videoId)
    }

    @Test fun musicVideoWithLongIntroIsRejected() {
        assertTrue(scorer.score(inYourEyesRemix, musicVideo).rejected)
    }

    @Test fun spedUpIsHardRejected() {
        assertTrue(scorer.score(inYourEyesRemix, spedUp).rejected)
    }

    @Test fun originalLosesToRemixOnVersionTag() {
        val remix = scorer.score(inYourEyesRemix, topicRemix).score
        val orig = scorer.score(inYourEyesRemix, topicOriginal).score
        assertTrue("remix=$remix orig=$orig", remix - orig >= 40)
        // and the un-remixed original must not be trusted as HIGH on its own
        assertTrue(scorer.score(inYourEyesRemix, topicOriginal).confidence != Confidence.HIGH)
    }

    @Test fun liveVersionPenalisedForStudioTrack() {
        val studio = Track("sp2", "Blinding Lights", "The Weeknd", emptyList(), 200_000)
        val live = YouTubeCandidate("lv", "Blinding Lights (Live at SoFi Stadium)", "The Weeknd - Topic", "Provided to YouTube by XO", 205_000)
        val real = YouTubeCandidate("st", "Blinding Lights", "The Weeknd - Topic", "Provided to YouTube by XO", 200_000)
        assertEquals("st", scorer.pickBest(studio, listOf(live, real))!!.candidate.videoId)
    }

    @Test fun songTitleContainingLiveIsNotTreatedAsLiveVersion() {
        val t = Track("sp3", "Live Your Life", "T.I.", listOf("Rihanna"), 338_000)
        val c = YouTubeCandidate("x", "Live Your Life", "T.I. - Topic", "Provided to YouTube by Atlantic", 338_000)
        assertEquals(Confidence.HIGH, scorer.score(t, c).confidence)
    }

    @Test fun nothingAcceptableReturnsNull() {
        assertNull(scorer.pickBest(inYourEyesRemix, listOf(musicVideo, spedUp)))
    }
}

class TitleNormalizerTest {
    @Test fun coreTitleStripsFeatAndVersion() {
        assertEquals("in your eyes", TitleNormalizer.coreTitle("In Your Eyes (Remix) (feat. Doja Cat)"))
        assertEquals("here comes the sun", TitleNormalizer.coreTitle("Here Comes The Sun - Remastered 2009"))
        assertEquals("sunflower", TitleNormalizer.coreTitle("Sunflower - Spider-Man: Into the Spider-Verse"))
        assertEquals("tadhana", TitleNormalizer.coreTitle("Tadhana"))
    }

    @Test fun queryBuilderOutput() {
        val q = QueryBuilder().build(
            Track("id", "In Your Eyes (Remix) (feat. Doja Cat)", "The Weeknd", listOf("Doja Cat"), 1),
        )
        assertEquals("The Weeknd in your eyes remix Doja Cat", q.first())
    }
}
