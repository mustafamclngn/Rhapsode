package com.mustafamclngn.rhapsode.domain.matching

/** Compares song titles word by word. One different word usually means a different song ("Boy In Luv" / "Boy With Luv"). */
object TitleMatch {

    private val brackets = Regex("""[(\[]([^)\]]*)[)\]]""")
    /** Words that say nothing about the recording. Anything else extra in a title ("teaser", "slowed", "piano") is suspicious. */
    private val harmless = setOf(
        "official", "audio", "video", "music", "mv", "m", "v", "lyric", "lyrics", "visualizer", "visualiser", "hd", "hq", "4k",
        "feat", "ft", "featuring", "with", "and", "x", "by", "the", "a", "from", "album", "single", "song", "track", "full",
        "remaster", "remastered", "explicit", "clean", "version", "ver", "topic", "vevo",
    )
    private val year = Regex("""(19|20)\d\d""")

    private val aliases = mapOf("pt" to "part", "vol" to "volume")

    private fun words(normalized: String): List<String> =
        normalized.split(" ").filter { it.isNotBlank() }.map { aliases[it] ?: it }

    /** Share (0..1) of the song's words found in the video title. "Dont" and "Don't" count as the same. */
    fun coverage(core: String, videoTitle: String): Double {
        val wanted = words(core)
        val found = words(TitleNormalizer.normalize(videoTitle))
        if (wanted.isEmpty()) return 0.0
        if (containsJoined(found, wanted.joinToString(""))) return 1.0
        return wanted.toSet().let { w -> w.count { it in found }.toDouble() / w.size }
    }

    /**
     * True if the video title is this song's title with nothing extra. Meant for Topic uploads, whose
     * titles hold only the song name, sometimes translated: "작은 것들을 위한 시 (Boy With Luv) (feat. Halsey)".
     */
    fun isSameTitle(core: String, topicTitle: String): Boolean {
        val wanted = words(core).joinToString("")
        val main = listOf(true, false).map { TitleNormalizer.coreTitle(topicTitle, stripDashSuffix = it) }
        val inBrackets = brackets.findAll(topicTitle).map { TitleNormalizer.normalize(it.groupValues[1]) }
        return (main + inBrackets).any { part ->
            val w = words(part)
            w.joinToString("") == wanted || w.filter { isLatin(it) }.joinToString("") == wanted
        }
    }

    /**
     * The song's title in another script, learned from video titles such as "작은 것들을 위한 시 (Boy With Luv)" or
     * "Boy With Luv (작은 것들을 위한 시)". Topic uploads are often filed under that title. Needs at least two
     * videos to agree, so one odd upload can't mislead the search.
     */
    fun otherScriptTitle(core: String, videoTitles: List<String>): String? {
        val song = words(core).takeIf { it.isNotEmpty() }?.joinToString("[^\\p{L}\\p{N}]+") { Regex.escape(it) } ?: return null
        val phrase = "([\\p{L}\\p{N}][\\p{L}\\p{N}\\s]*)"
        val before = Regex("$phrase\\s*[(\\[]\\s*$song\\s*[)\\]]", RegexOption.IGNORE_CASE)
        val after = Regex("$song\\s*[(\\[]\\s*$phrase[)\\]]", RegexOption.IGNORE_CASE)
        return videoTitles.map { TitleNormalizer.decodeHtml(it) }
            .mapNotNull { (before.find(it) ?: after.find(it))?.groupValues?.get(1)?.trim() }
            .filter { found -> found.any { it.isLetter() } && words(found).none { w -> w.any { it.isLetter() } && isLatin(w) } }
            .groupingBy { it }.eachCount()
            .filterValues { it >= 2 }
            .maxByOrNull { it.value }?.key
    }

    /** Unexpected words in a video title: not from the song, its artists or album, and not harmless. Other scripts are ignored. */
    fun unexpectedWords(videoTitle: String, expected: List<String>): List<String> {
        val known = expected.flatMap { words(TitleNormalizer.normalize(it)) }.toSet()
        val knownJoined = expected.map { TitleNormalizer.compact(it) }.toSet()
        return words(TitleNormalizer.normalize(videoTitle)).distinct()
            .filter { isLatin(it) && it !in known && it !in knownJoined && it !in harmless && !year.matches(it) }
    }

    private fun containsJoined(found: List<String>, wanted: String): Boolean = found.indices.any { start ->
        var joined = ""
        var i = start
        while (i < found.size && joined.length < wanted.length) joined += found[i++]
        joined == wanted
    }

    private fun isLatin(word: String) = word.all { it.isDigit() || Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN }
}
