package com.mustafamclngn.rhapsode.domain.matching

import java.text.Normalizer

/** Version markers that change the actual audio. A mismatch means "different recording". */
enum class VersionTag(val regex: Regex, val hardReject: Boolean) {
    REMIX(Regex("""\b(remix|rmx)\b"""), hardReject = false),
    LIVE(Regex("""([(\[\-|]\s*live\b|\blive (at|from|in|on|session|performance|version)\b)"""), hardReject = false),
    ACOUSTIC(Regex("""\b(acoustic|unplugged)\b"""), hardReject = false),
    INSTRUMENTAL(Regex("""\binstrumental\b"""), hardReject = false),
    EXTENDED(Regex("""\bextended\b"""), hardReject = false),
    JAPANESE(Regex("""\b(japanese|jp|jpn|jap)\s*(?:ver\.?(?!\w)|version\b)"""), hardReject = false),
    KOREAN(Regex("""\b(korean|kr|kor)\s*(?:ver\.?(?!\w)|version\b)"""), hardReject = false),
    CHINESE(Regex("""\b(chinese|ch|chn|mandarin|cantonese)\s*(?:ver\.?(?!\w)|version\b)"""), hardReject = false),
    ENGLISH(Regex("""\b(english|eng)\s*(?:ver\.?(?!\w)|version\b)"""), hardReject = false),
    SPANISH(Regex("""\b(spanish|esp|latin)\s*(?:ver\.?(?!\w)|version\b)"""), hardReject = false),
    COVER(Regex("""\bcover\b"""), hardReject = true),
    KARAOKE(Regex("""\bkaraoke\b"""), hardReject = true),
    SPED_UP(Regex("""\b(sped up|speed up|nightcore)\b"""), hardReject = true),
    SLOWED(Regex("""\b(slowed|reverb)\b"""), hardReject = true),
    EIGHT_D(Regex("""\b8d\b"""), hardReject = true),
}

/** YouTube-only markers describing the *video format*, not the recording. */
enum class FormatTag(val regex: Regex) {
    OFFICIAL_AUDIO(Regex("""\b(official audio|audio oficial|audio)\b""")),
    MUSIC_VIDEO(Regex("""\b(official (music )?video|music video|official mv|mv|m/v)\b""")),
    LYRICS(Regex("""\b(lyrics?|lyric video|letra|visualizer lyrics)\b""")),
    VISUALIZER(Regex("""\b(visuali[sz]er)\b""")),
    MASHUP(Regex("""\b(mashup|medley|full album|reaction)\b""")),
}

object TitleNormalizer {

    private val bracketFeat = Regex("""\s*[(\[](feat\.?|ft\.?|featuring|with)\s[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)
    private val trailingFeat = Regex("""\s+(feat\.?|ft\.?|featuring)\s.+$""", RegexOption.IGNORE_CASE)
    private val anyBracket = Regex("""\s*[(\[][^)\]]*[)\]]""")
    /**
     * Spotify puts version/context info after " - " ("Remastered 2011", "Live",
     * "From 'Movie'", "Spider-Man: Into the Spider-Verse"). Version info is captured
     * separately by [versionTags], so the whole suffix can go.
     */
    private val dashSuffix = Regex("""\s+[-–—]\s+.*$""")
    private val diacritics = Regex("""\p{Mn}+""")
    private val nonWord = Regex("""[^\p{L}\p{N}]+""")
    private val htmlEntities = mapOf("&amp;" to "&", "&#39;" to "'", "&quot;" to "\"", "&lt;" to "<", "&gt;" to ">")

    fun decodeHtml(s: String): String = htmlEntities.entries.fold(s) { acc, (k, v) -> acc.replace(k, v) }

    /** lowercase, strip accents, '&' -> 'and', punctuation -> space. Keeps non-Latin scripts. */
    fun normalize(s: String): String =
        Normalizer.normalize(decodeHtml(s), Normalizer.Form.NFD)
            .replace(diacritics, "")
            .lowercase()
            .replace("&", " and ")
            .replace(nonWord, " ")
            .trim()
            .replace(Regex("""\s+"""), " ")

    /** Normalized with spaces removed: "TheWeekndVEVO" and "The Weeknd" become comparable. */
    fun compact(s: String): String = normalize(s).replace(" ", "")

    /**
     * "In Your Eyes (Remix) (feat. Doja Cat)" -> "in your eyes".
     * Use stripDashSuffix=false for YouTube titles, where " - " usually separates "Artist - Song".
     */
    fun coreTitle(raw: String, stripDashSuffix: Boolean = true): String {
        var t = decodeHtml(raw)
        t = bracketFeat.replace(t, "")
        t = trailingFeat.replace(t, "")
        if (stripDashSuffix) t = dashSuffix.replace(t, "")
        t = anyBracket.replace(t, "")
        return normalize(t).ifBlank { normalize(raw) }
    }

    fun versionTags(raw: String): Set<VersionTag> {
        val lower = decodeHtml(raw).lowercase()
        return VersionTag.entries.filter { it.regex.containsMatchIn(lower) }.toSet()
    }

    fun formatTags(raw: String): Set<FormatTag> {
        val lower = decodeHtml(raw).lowercase()
        return FormatTag.entries.filter { it.regex.containsMatchIn(lower) }.toSet()
    }

    fun tokens(s: String): Set<String> = normalize(s).split(" ").filter { it.isNotBlank() }.toSet()
}