package com.mustafamclngn.rhapsode.domain.matching

/**
 * Decides whether a channel looks like it belongs to the artist. Titles can't be trusted for
 * this: anyone can write "(Official Audio)" in a title.
 *
 * Record-label channels can't be recognised by name, so they count as unverified, not as fake.
 */
object OfficialChannel {

    private val brackets = Regex("""\s*[(\[][^)\]]*[)\]]""")
    private val suffixes = listOf("official", "channel", "music", "band", "vevo", "tv")

    fun isTopic(channelTitle: String): Boolean = channelTitle.trim().endsWith("- Topic", ignoreCase = true)

    /** Topic, VEVO, or a channel named exactly after one of the artists ("Ben&Ben Official" counts, "BTS Lyrics" doesn't). */
    fun isOfficial(channelTitle: String, artists: List<String>): Boolean {
        if (isTopic(channelTitle)) return true
        val channel = TitleNormalizer.compact(channelTitle)
        if (channel.endsWith("vevo")) return true
        val names = artists.map { TitleNormalizer.compact(it) }.filter { it.isNotBlank() }
        return names.any { matches(channel, it) || matches(TitleNormalizer.compact(brackets.replace(channelTitle, "")), it) }
    }

    private fun matches(channel: String, artist: String): Boolean {
        var rest = channel.removePrefix("official")
        while (true) {
            if (rest == artist || channel == artist) return true
            val suffix = suffixes.firstOrNull { rest.endsWith(it) } ?: return false
            rest = rest.removeSuffix(suffix)
        }
    }
}
