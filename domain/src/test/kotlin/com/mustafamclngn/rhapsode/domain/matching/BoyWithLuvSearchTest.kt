package com.mustafamclngn.rhapsode.domain.matching

import com.mustafamclngn.rhapsode.domain.model.Confidence
import com.mustafamclngn.rhapsode.domain.model.QuotaExceededException
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.model.YouTubeCandidate
import com.mustafamclngn.rhapsode.domain.repository.MatchCandidateSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Real YouTube results for "Boy With Luv (feat. Halsey)", logged on 2026-12-22. The original Topic
 * upload was missing from both searches. Descriptions weren't logged, so they're left empty.
 */
class BoyWithLuvSearchTest {

    private val track = Track("sp", "Boy With Luv (feat. Halsey)", "BTS", listOf("Halsey"), 229_000)
    private val original = YouTubeCandidate(
        "original", "작은 것들을 위한 시 (Boy With Luv) (Feat. Halsey)", "BTS - Topic", "Provided to YouTube by HYBE", 230_000,
    )

    private class FakeYouTube(val answer: (String) -> List<YouTubeCandidate>) : MatchCandidateSource {
        val queries = mutableListOf<String>()
        override suspend fun findCandidates(query: String, maxResults: Int): List<YouTubeCandidate> {
            queries += query
            return answer(query)
        }
    }

    private fun answer(query: String, third: () -> List<YouTubeCandidate>) = when (query) {
        "BTS boy with luv Halsey" -> RealResults.first
        "BTS boy with luv topic" -> RealResults.second
        else -> third()
    }

    @Test fun fallsBackToNightlyWhenTheOriginalIsMissing() {
        val match = runBlocking { TrackMatcher(FakeYouTube { answer(it) { emptyList() } }).match(track) }!!
        assertEquals("Nightly", match.candidate.channelTitle)
        assertEquals(Confidence.LOW, match.confidence)
    }

    @Test fun searchesByKoreanTitleLearnedFromTheResults() {
        val youTube = FakeYouTube { answer(it) { listOf(original) } }
        val match = runBlocking { TrackMatcher(youTube).match(track) }!!
        assertEquals("BTS 작은 것들을 위한 시 (boy with luv) topic", youTube.queries.last())
        assertEquals(3, youTube.queries.size)
        assertEquals("original", match.candidate.videoId)
        assertEquals(Confidence.HIGH, match.confidence)
    }

    @Test fun keepsTheMatchIfQuotaRunsOutOnTheThirdSearch() {
        val match = runBlocking { TrackMatcher(FakeYouTube { answer(it) { throw QuotaExceededException() } }).match(track) }!!
        assertEquals("Nightly", match.candidate.channelTitle)
    }

    @Test fun noOtherTitleForOrdinarySongs() {
        val titles = listOf("The Weeknd - Blinding Lights (Official Audio)", "Blinding Lights (Lyrics)", "Blinding Lights (Lyrics)")
        assertNull(TitleMatch.otherScriptTitle("blinding lights", titles))
    }
}

private fun video(id: String, seconds: Int, channel: String, title: String) =
    YouTubeCandidate(id, title, channel, "", seconds * 1000L)

private object RealResults {
    val first = listOf(
        video("XsX3ATc3FbA", 253, "HYBE LABELS", "BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)' Official MV"),
        video("WmBFO9YDLlo", 250, "Ayberk MusiC", "BTS & Halsey - Boy with Luv (Live on Billboard Music Awards) 4K"),
        video("62E_xyj_oDA", 244, "HYBE LABELS", "BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)' Official MV ('ARMY With Luv' ver.)"),
        video("i4ywHpSXThs", 233, "Planet Lyrics", "Boy With Luv - BTS (Ft.Halsey) | Lyrics Video"),
        video("3J7rt7bkDCY", 231, "Nightly", "BTS (방탄소년단) - 작은 것들을 위한 시 (Boy With Luv) feat. Halsey (Official Audio)"),
        video("L2J6do28Oj4", 415, "Larinala", "190607 4K- Boy with Luv WITH HALSEY @ BTS 방탄소년단 Speak Yourself Stade de France Paris Concert Fancam"),
        video("OEnvXsyGZmU", 233, "Jaeguchi", "BTS (방탄소년단) - Boy With Luv (작은 것들을 위한 시) feat. Halsey (Color Coded Lyrics Eng/Rom/Han/가사)"),
        video("bePxdFGQKFQ", 233, "ShadowByYoongi", "BTS (방탄소년단) 'Boy With Luv (Feat. Halsey)' Lyrics [Color Coded Han_Rom_Eng] | UNTIL 2025 #30"),
        video("8cE4vVnVlvI", 230, "Lemonade", "BTS Boy With Luv (Feat. Halsey) Easy Lyrics"),
        video("W0u1R2H1iHQ", 233, "BANGTANTV", "[BANGTAN BOMB] '작은 것들을 위한 시 (Boy With Luv)' Stage CAM @ BBMAs 2019 - BTS (방탄소년단)"),
        video("Q2J1Zu8EIrw", 229, "AR Lyrics", "BTS - Boy With Luv (ft. Halsey) Easy Lyrics"),
        video("WEq2f_kX4-Q", 243, "Lemoring", "BTS - Boy With Luv (feat. Halsey) (방탄소년단 - 작은 것들을 위한 시) [Color Coded Lyrics/Han/Rom/Eng/가사]"),
        video("vDAzcyaY8hk", 262, "Leader Of Lyrics", "BTS (방탄소년단) - Boy With Luv (Lyrics) ft. Halsey"),
        video("am3iJavzYi8", 251, "Ysabelle", "BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv) feat. Halsey [English Cover]"),
        video("qCwdJFwztl8", 238, "BANGTANTV", "[BANGTAN BOMB] '작은 것들을 위한 시 (Boy With Luv) feat. Halsey’ Special Stage @iHR Jingle Ball - BTS(방탄소년단)"),
        video("5IvZO4CTUe0", 229, "Coastal Vibes", "BTS - Boy With Luv (feat. Halsey) (Official Radio Edit)"),
        video("btlw6m4XP0A", 228, "lυ вαɴɢтαɴ", "BTS (방탄소년단) 'Boy With Luv (Without Halsey ver.)' | (Color Coded LYRICS Han/Rom/Eng/가사)"),
        video("AvZjJRK3CQE", 227, "휘황찬란", "☆BTS. 작은 것들을 위한 시(Boy with Love)(feat.Halsey)"),
        video("_ESNJyfciCo", 226, "jyeoms", "BTS & BLACKPINK - BOY WITH LUV X AS IF IT'S YOUR LAST (MASHUP) [feat. HALSEY]"),
        video("9UZClc-CXYU", 243, "Luke Holland Drums", "BTS ft. Halsey - Boy With Luv - Luke Holland ft. Bubby Lewis Remix"),
        video("4XyPdnTz_Q0", 240, "HYBE LABELS", "BTS (방탄소년단) '상남자 (Boy In Luv)' Official MV (Choreography Version)"),
        video("o03lR8ErvL0", 230, "BANGTANTV", "[BANGTAN BOMB] '작은 것들을 위한 시 (Boy With Luv)' Dance Practice (Eye contact ver.) - BTS (방탄소년단)"),
        video("ZkNf0YMvdqQ", 252, "Sing King", "BTS (방탄소년단) - Boy With Luv (작은 것들을 위한 시) feat. Halsey (Karaoke Version)"),
        video("C76wRWdOgjc", 10, "Yoonkookie 7", "Namjoon and Halsey handcheck in front of cute BTS"),
        video("9EsEs5Xs8uM", 336, "random_k", "BTS - Boy With Luv feat. Halsey (Line Distribution + Lyrics Karaoke) PATREON REQUESTED"),
        video("1zDd-3J1nTg", 29, "HYBE LABELS", "BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)' Official Teaser 2"),
        video("SNIEPBnMBb0", 248, "Emma Heesters", "Boy With Luv - BTS (방탄소년단) ft. Halsey [English Cover]"),
        video("MkS7XXx9veA", 228, "Revo-luution", "BTS (방탄소년단) - Boy With Luv feat. Halsey (8D AUDIO)"),
        video("CzvfbRbEjww", 231, "BANGTANTV", "[CHOREOGRAPHY] BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv)' Dance Practice"),
        video("m8MfJg68oCs", 283, "1theK (원더케이)", "[MV] BTS(방탄소년단) _ Boy In Luv(상남자)"),
        video("TiexOsvQoOs", 260, "Jova Musique - Pianella Piano", "Boy With Luv - BTS (feat. Halsey) | Piano Cover by Pianella Piano"),
        video("7c9i1fhy1Ig", 253, "also in a dream;", "18. Boy With Luv (BTS 5th Muster: Magic Shop in Seoul)"),
        video("LHHjp3IMjMk", 283, "HYBE LABELS", "BTS (방탄소년단) '상남자 (Boy In Luv)' Official MV"),
        video("VchfGtsI-bs", 298, "srgryph", "BTS - 'Boy With Luv' feat. Halsey Billboards Music Awards 2019 [HD PERFORMANCE]"),
        video("DBIH0QKxDiQ", 254, "KBS WORLD TV", "BTS - Boy With LUV"),
        video("AiI7eL778g0", 242, "BANGTANTV", "[BANGTAN BOMB] '작은 것들을 위한 시 (Boy With Luv)' Special Stage (BTS focus) @ 2019 MMA - BTS (방탄소년단)"),
        video("7NBqcM9_e8Q", 41, "Lucid cuts", "Boy with luv - BTS ft.Halsey"),
        video("3lrLDGQf5EQ", 7, "Summypiano", "Boy With Luv - BTS ft. Halsey (Piano Tutorial) #easypianotutorial #pianobeginner #boywithluvbts"),
        video("UbibhcTvNlU", 234, "BANGTANTV", "[BANGTAN BOMB] '작은 것들을 위한 시 (Boy With Luv)' Special Stage (BTS focus) @ NYRE 2020 - BTS (방탄소년단)"),
        video("8XDkCSOuewc", 230, "Soumaya jp", "BTS (방탄소년단) - BOY WITH LUV  (작은 것들을 위한 시) feat. HALSEY [8D USE HEADPHONE] 🎧"),
        video("HvNUmaBXzYI", 234, "Brilliant", "BTS (방탄소년단) 작은 것들을 위한 시(Boy With Luv) feat. Halsey 무대 교차편집  (special edit ver)(stage mix)"),
        video("GOGij8QhGg8", 241, "10D AUDIO", "🔇 BTS - Boy With Luv feat. Halsey (10D AUDIO | better than 8D or 9D) 🔇"),
        video("fgQr04lHIgQ", 290, "Trap Cosmos", "BTS ft. Halsey - Boy With Luv (Romen Jewels Remix)"),
        video("gqz6Adx63w8", 231, "HYBE LABELS", "방탄소년단 '상남자(Boy In Luv)' dance practice"),
        video("mesZwk4dmBg", 90, "Without Music", "BTS ft. HALSEY - Boy With Luv (#WITHOUTMUSIC Parody)"),
        video("-SKpx8Uawjg", 227, "LYRICS", "Boy With Luv - BTS (방탄소년단) ft. Halsey (English Cover byEmma Heesters) [Full HD] lyrics"),
        video("BBLbKib4e50", 17, "Jeonwapia🧸🌷", "Boy In Luv | BTS Mexico | Boy In Luv as a surprise song in CDMX D1 | #boyinluv #btsarirang #spotify"),
        video("vomvBmVGTCY", 236, "Areia Creations", "BTS - Boy With LUV feat. Halsey (Areia Remix)"),
        video("uM1vpFIRWMk", 229, "MusicNeverSleeps", "Boy With Luv - BTS (방탄소년단) ft. Halsey | Jason Chen Cover"),
        video("M3C5tmt08nI", 236, "SBSKPOP X INKIGAYO", "BTS(방탄소년단) - Boy With Luv(작은 것들을 위한 시) @인기가요 Inkigayo 20190421"),
    )

    val second = listOf(
        video("3J7rt7bkDCY", 231, "Nightly", "BTS (방탄소년단) - 작은 것들을 위한 시 (Boy With Luv) feat. Halsey (Official Audio)"),
        video("GsFvjsatO-k", 231, "BTS - Topic", "Boy In Luv"),
        video("uLDbwmrN7u8", 232, "BTS - Topic", "Boy With Luv (Japanese ver.)"),
        video("XsX3ATc3FbA", 253, "HYBE LABELS", "BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)' Official MV"),
        video("apUsvFnYgOk", 231, "BTS - Topic", "Boy In Luv"),
        video("1zDd-3J1nTg", 29, "HYBE LABELS", "BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)' Official Teaser 2"),
        video("1-YzDt2SXTg", 231, "BTS - Topic", "Boy With Luv (Japanese ver.)"),
        video("OEnvXsyGZmU", 233, "Jaeguchi", "BTS (방탄소년단) - Boy With Luv (작은 것들을 위한 시) feat. Halsey (Color Coded Lyrics Eng/Rom/Han/가사)"),
        video("62E_xyj_oDA", 244, "HYBE LABELS", "BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)' Official MV ('ARMY With Luv' ver.)"),
        video("l8anaX7sgIA", 238, "SBSKPOP X INKIGAYO", "BTS(방탄소년단) - Boy With Luv(작은 것들을 위한 시) @인기가요 Inkigayo 20190428"),
        video("hfZlchxT9oo", 237, "BTS - Topic", "작은 것들을 위한 시 (Boy With Luv) (Feat. Halsey) - Live"),
        video("OCxBOgjZc6s", 37, "HYBE LABELS", "BTS (방탄소년단) '상남자 (Boy In Luv)' Official Teaser"),
        video("e5_Z2AGVhOQ", 236, "ShadowByYoongi", "BTS (방탄소년단) 'Boy In Luv' Lyrics [Color Coded Han_Rom_Eng] | UNTIL 2025 #64"),
        video("eKYd_sd02LU", 233, "Lemoring", "BTS - Boy In Luv (방탄소년단 - 상남자) [Color Coded Lyrics/Han/Rom/Eng/가사]"),
        video("NT8ePWlgx_Y", 243, "BTS - Topic", "FAKE LOVE"),
        video("8cE4vVnVlvI", 230, "Lemonade", "BTS Boy With Luv (Feat. Halsey) Easy Lyrics"),
        video("AkDIRW64rLo", 220, "Jabaekhun", "BTS - Boy In Luv (Demo Version)"),
        video("tuEZ_8HdnwQ", 218, "BTS - Topic", "Blood Sweat & Tears"),
        video("9IVhjh15ofo", 223, "BTS - Topic", "IDOL"),
        video("SxAvr92fRg4", 224, "BTS - Topic", "DNA"),
        video("lpr-hsmClqQ", 237, "BTS - Topic", "JUMP"),
        video("ghJURdZKq3I", 235, "BTS - Topic", "HOME"),
        video("4QMp7lCxEb4", 185, "BTS - Topic", "NORMAL (Clean Ver.)"),
        video("UsyiBESROnQ", 234, "BTS - Topic", "뱁새"),
        video("jrSsNzsi4eQ", 47, "HYBE LABELS", "BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv) (Feat. Halsey)' Official Teaser 1"),
        video("BGQveM9aiBM", 197, "BTS - Topic", "Dimple"),
        video("a4YwJCZRh5M", 205, "BTS - Topic", "달려라 방탄"),
        video("jip9EXrrf0o", 211, "BTS - Topic", "I NEED U"),
        video("iZLt0FfCsKI", 222, "BTS - Topic", "Love is not over (full length edition)"),
        video("9mwRYgMmSGE", 252, "BTS - Topic", "Answer : Love Myself"),
        video("zdLvqiOmWq4", 282, "BTS - Topic", "So What"),
        video("0tWU94w_3ig", 243, "BTS - Topic", "FAKE LOVE"),
        video("DwRndYRTuyw", 250, "BTS - Topic", "Dionysus"),
        video("1BiWkZDiY7s", 190, "BTS - Topic", "Like Animals"),
        video("RBaSiVjtKR4", 190, "BTS - Topic", "Body to Body"),
        video("n_R0-YosZ3g", 222, "BTS - Topic", "Love Maze"),
        video("VMqDSntAbC0", 228, "BTS - Topic", "Best Of Me"),
        video("bf0cjpzXlg4", 240, "BTS - Topic", "Just One Day"),
        video("GawPSFPlSK8", 225, "emptyXa.rena", "BTS Boy With Luv - Empty Arena Ver"),
        video("EBf6lwkChnQ", 233, "BTS - Topic", "Anpanman"),
        video("VEZ_Ui6d9AM", 246, "BTS - Topic", "Pied Piper"),
        video("h-Y97xErGL8", 172, "HYBE LABELS", "BTS (방탄소년단) 'SWIM' Official Performance Video"),
        video("WMweEpGlu_U", 183, "HYBE LABELS", "BTS (방탄소년단) 'Butter' Official MV"),
        video("8yCaPLFq0Ys", 228, "Violinist Jenny Yun", "방탄소년단(BTS)_작은것들을위한시(Boy With Luv) Violin Cover( by Jenny Yun)"),
        video("I7na3x3mGZ8", 232, "BTS - Topic", "Like"),
        video("BfEeONIxR54", 584, "imlisarhee", "BTS (방탄소년단) '작은 것들을 위한 시 (Boy With Luv) feat. Halsey' Lisa Rhee Dance Tutorial"),
        video("b4iVv91Z6lY", 245, "HYBE LABELS", "BTS (방탄소년단) ‘SWIM’ Official MV"),
        video("qvu4nPMyl3U", 186, "BANGTANTV", "BTS (방탄소년단) 'Savage Love' (Laxed – Siren Beat) [BTS Remix] Lyric Video"),
        video("CuklIb9d3fI", 300, "HYBE LABELS", "BTS (방탄소년단) 'Permission to Dance' Official MV"),
        video("QWDayFgPDjQ", 181, "BTS - Topic", "FYA"),
    )
}
