package com.mustafamclngn.rhapsode.domain.matching

import com.mustafamclngn.rhapsode.domain.model.Track

/**
 * Builds an ordered list of search queries. The matcher runs them in order and
 * stops as soon as one yields a HIGH-confidence match, so usually only the
 * first query is spent (each search costs scarce quota).
 *
 * Example: "In Your Eyes (Remix) (feat. Doja Cat)" by The Weeknd, Doja Cat
 *   1. The Weeknd In Your Eyes Remix Doja Cat
 *   2. The Weeknd In Your Eyes Remix official audio
 */
class QueryBuilder {

    fun build(track: Track): List<String> {
        val core = TitleNormalizer.coreTitle(track.title)
        val versionWords = TitleNormalizer.versionTags(track.title)
            .joinToString(" ") { tag ->
                if (tag == VersionTag.RERECORDED) tag.regex.find(track.title.lowercase())?.value.orEmpty()
                else tag.name.lowercase().replace('_', ' ')
            }
        val featured = track.featuredArtists.firstOrNull().orEmpty()
        val album = track.album.orEmpty()

        val primary = listOf(track.primaryArtist, core, versionWords, featured, album)
            .filter { it.isNotBlank() }
            .joinToString(" ")

        val fallback = listOf(track.primaryArtist, core, versionWords, "official audio")
            .filter { it.isNotBlank() }
            .joinToString(" ")

        return listOf(primary, fallback).distinct()
    }
}
