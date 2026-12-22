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

    // --- Free text in descriptions must not change which recording we think it is ---

    private val blindingLights = Track("sp4", "Blinding Lights", "The Weeknd", emptyList(), 200_000)
    private fun official(description: String) = YouTubeCandidate(
        "official", "The Weeknd - Blinding Lights (Official Audio)", "The Weeknd", description, 200_000,
    )

    @Test fun descriptionFreeTextDoesNotAffectOfficialAudio() {
        val plain = scorer.score(blindingLights, official("")).score
        for (text in listOf("Cover art by John Doe", "See The Weeknd live on tour", "Slowed + reverb version out now")) {
            val s = scorer.score(blindingLights, official(text))
            assertTrue(text, !s.rejected)
            assertEquals(plain, s.score)
        }
    }

    @Test fun originalMentioningRemixIsNotTrustedAsTheRemix() {
        val mentions = topicOriginal.copy(description = "Provided to YouTube by Republic Records\n\nIn Your Eyes · The Weeknd\n\nAfter Hours\n\n℗ 2020\n\nAlso hear the remix with Doja Cat")
        assertTrue(scorer.score(inYourEyesRemix, mentions).confidence != Confidence.HIGH)
    }

    @Test fun languageOnTopicAlbumLineStillCounts() {
        val jp = Track("sp5", "Blood Sweat & Tears - Japanese Ver.", "BTS", emptyList(), 217_000)
        val kr = YouTubeCandidate("kr", "Blood Sweat & Tears", "BTS - Topic", "Provided to YouTube by A\n\nBlood Sweat & Tears · BTS\n\nWings\n\n℗ 2016", 217_000)
        val ja = kr.copy(videoId = "jp", description = "Provided to YouTube by B\n\nBlood Sweat & Tears · BTS\n\nBlood Sweat & Tears (Japanese Ver.)\n\n℗ 2017", durationMs = 218_000)
        assertEquals("jp", scorer.pickBest(jp, listOf(kr, ja))!!.candidate.videoId)
    }

    @Test fun reRecordingAndOriginalAreToldApart() {
        val original = YouTubeCandidate("orig", "Love Story", "Taylor Swift - Topic", "Provided to YouTube by A", 235_600)
        val rerecorded = YouTubeCandidate("tv", "Love Story (Taylor’s Version)", "Taylor Swift - Topic", "Provided to YouTube by B", 236_200)
        val both = listOf(original, rerecorded)
        val tv = Track("sp6", "Love Story (Taylor's Version)", "Taylor Swift", emptyList(), 235_800)
        assertEquals("tv", scorer.pickBest(tv, both)!!.candidate.videoId)
        assertEquals("orig", scorer.pickBest(tv.copy(title = "Love Story", durationMs = 236_100), both)!!.candidate.videoId)
        assertEquals("Taylor Swift love story taylor's version", QueryBuilder().build(tv).first())
    }

    // --- Uploads from channels that aren't clearly the artist's ---

    private val boyWithLuv = Track("sp7", "Boy With Luv (feat. Halsey)", "BTS", listOf("Halsey"), 229_000)
    private val fanUpload = YouTubeCandidate(
        "fan", "BTS (방탄소년단) - 작은 것들을 위한 시 (Boy With Luv) feat. Halsey (Official Audio)", "Nightly", "", 229_000,
    )

    @Test fun fanUploadCallingItselfOfficialIsLow() {
        val s = scorer.score(boyWithLuv, fanUpload)
        assertEquals(Confidence.LOW, s.confidence)
        assertTrue("+15 'audio' in title" !in s.reasons)
    }

    @Test fun fanUploadIsStillOfferedWhenNothingElseExists() {
        assertEquals("fan", scorer.pickBest(boyWithLuv, listOf(fanUpload))!!.candidate.videoId)
    }

    @Test fun topicBeatsFanUploadDespiteKoreanTitle() {
        val topic = YouTubeCandidate("topic", "작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)", "BTS - Topic", "Provided to YouTube by HYBE", 230_000)
        val best = scorer.pickBest(boyWithLuv, listOf(fanUpload, topic))!!
        assertEquals("topic", best.candidate.videoId)
        assertEquals(Confidence.HIGH, best.confidence)
    }

    @Test fun officialUploadBeatsHigherScoringFanUpload() {
        // The album bonus and an exact length give the fan upload more points
        val track = blindingLights.copy(album = "Blinding Lights")
        val fan = YouTubeCandidate("fan", "Blinding Lights", "The Weeknd Lyrics", "", 200_000)
        val own = YouTubeCandidate("own", "The Weeknd - Blinding Lights (Audio)", "The Weeknd", "", 212_000)
        val ownNoAlbum = own.copy(durationMs = 204_000)
        assertTrue(scorer.score(track, fan).score > scorer.score(track, own).score)
        assertEquals("own", scorer.pickBest(track, listOf(fan, own))!!.candidate.videoId)
        assertEquals("own", scorer.pickBest(track, listOf(fan, ownNoAlbum))!!.candidate.videoId)
    }

    // --- Similar titles that are different songs ---

    private fun topic(title: String, artist: String, ms: Long) =
        YouTubeCandidate(title, title, "$artist - Topic", "Provided to YouTube by X", ms)

    @Test fun boyInLuvIsNotBoyWithLuv() {
        val boyInLuv = topic("Boy In Luv", "BTS", 231_000)
        assertTrue(scorer.score(boyWithLuv, boyInLuv).rejected)
        assertNull(scorer.pickBest(boyWithLuv, listOf(boyInLuv)))
        assertEquals("fan", scorer.pickBest(boyWithLuv, listOf(boyInLuv, fanUpload))!!.candidate.videoId)
    }

    @Test fun topicTitleWithExtraWordsIsAnotherSong() {
        val love = Track("sp8", "Love", "Taylor Swift", emptyList(), 235_000)
        val s = scorer.score(love, topic("Love Story", "Taylor Swift", 235_000))
        assertEquals(Confidence.LOW, s.confidence)
        assertTrue(s.score < 50)
    }

    @Test fun sameSongWrittenDifferentlyStillMatches() {
        for ((spotify, youtube) in listOf(
            "Here Comes The Sun - Remastered 2009" to "Here Comes The Sun (Remastered 2009)",
            "Sunflower - Spider-Man: Into the Spider-Verse" to "Sunflower (Spider-Man: Into the Spider-Verse)",
            "Don’t Stop Me Now" to "Dont Stop Me Now",
            "Song For You, Pt. 2" to "Song for You, Part 2",
            "Spring Day" to "봄날 (Spring Day)",
            "Boy With Luv (feat. Halsey)" to "작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)",
            "Boy With Luv (feat. Halsey)" to "작은 것들을 위한 시 Boy With Luv feat. Halsey",
            "(I Can't Get No) Satisfaction" to "(I Can't Get No) Satisfaction",
            "Rock & Roll" to "Rock and Roll",
        )) {
            val s = scorer.score(Track("x", spotify, "Artist", emptyList(), 200_000), topic(youtube, "Artist", 200_000))
            assertEquals("$spotify / $youtube ${s.reasons}", Confidence.HIGH, s.confidence)
        }
    }

    @Test fun japaneseVersionLosesToFanUploadOfTheOriginal() {
        val japanese = topic("Boy With Luv (Japanese ver.)", "BTS", 229_000)
        assertEquals(Confidence.LOW, scorer.score(boyWithLuv, japanese).confidence)
        assertEquals("fan", scorer.pickBest(boyWithLuv, listOf(japanese, fanUpload))!!.candidate.videoId)

        val original = topic("작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)", "BTS", 230_000)
        val best = scorer.pickBest(boyWithLuv, listOf(japanese, fanUpload, original))!!
        assertEquals(original.videoId, best.candidate.videoId)
        assertEquals(Confidence.HIGH, best.confidence)
    }

    @Test fun wrongVersionsAreNeverTrusted() {
        for (version in listOf("Live at Wembley", "Acoustic", "Instrumental", "Remix", "English Version")) {
            val s = scorer.score(blindingLights, topic("Blinding Lights ($version)", "The Weeknd", 200_000))
            assertEquals(version, Confidence.LOW, s.confidence)
        }
    }

    @Test fun plainFanUploadBeatsFanEdits() {
        // All the same length as the song, so only the titles tell them apart
        val edits = listOf(
            "BTS 「Boy With Luv (feat. Halsey)」 Acapella", "BTS - Boy With Luv (feat. Halsey) Instrumental",
            "BTS - Boy With Luv feat. Halsey (Piano Version)", "BTS Boy With Luv feat Halsey bass boosted",
            "BTS - Boy With Luv feat. Halsey Dance Practice", "BTS - Boy With Luv (feat. Halsey) but it's empty arena",
        ).map { YouTubeCandidate(it, it, "twtan_", "", 229_000) }
        val nightly = fanUpload.copy(durationMs = 231_000) // slightly further off than the edits
        for (edit in edits)
            assertEquals(edit.title, "fan", scorer.pickBest(boyWithLuv, listOf(edit, nightly))!!.candidate.videoId)
        assertEquals("fan", scorer.pickBest(boyWithLuv, edits + nightly)!!.candidate.videoId)
    }

    @Test fun ordinaryTitlesHaveNoUnexpectedWords() {
        val expected = listOf("The Weeknd", "Doja Cat", "In Your Eyes (Remix)")
        for (title in listOf("The Weeknd - In Your Eyes (Remix) ft. Doja Cat (Official Audio)", "TheWeeknd & DojaCat - In Your Eyes Remix [HD] 2020"))
            assertEquals(title, emptyList<String>(), TitleMatch.unexpectedWords(title, expected))
    }

    @Test fun officialChannelNames() {
        fun ok(channel: String, vararg artists: String) = OfficialChannel.isOfficial(channel, artists.toList())
        for ((ch, artist) in listOf(
            "The Weeknd" to "The Weeknd", "TheWeekndVEVO" to "The Weeknd", "BTS - Topic" to "BTS",
            "Ben&Ben Official" to "Ben&Ben", "Coldplay Official Channel" to "Coldplay", "BTS (방탄소년단)" to "BTS",
            "Official HIGE DANdism" to "Official HIGE DANdism", "Roxy Music" to "Roxy Music",
        )) assertTrue(ch, ok(ch, artist))
        for ((ch, artist) in listOf("Nightly" to "BTS", "BTS Lyrics" to "BTS", "Taylor Swift Fans" to "Taylor Swift", "7clouds" to "The Weeknd", "Official" to "BTS"))
            assertTrue(ch, !ok(ch, artist))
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
