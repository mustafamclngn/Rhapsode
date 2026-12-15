package com.mustafamclngn.rhapsode.data.spotify

import com.mustafamclngn.rhapsode.domain.model.Playlist
import com.mustafamclngn.rhapsode.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads a PUBLIC playlist without login or Premium, from Spotify's embed page
 * (open.spotify.com/embed/playlist/{id}). That page ships its data as JSON in a
 * <script id="__NEXT_DATA__"> tag, including a "trackList" array.
 *
 * Limits: playlist must be public; the embed only lists roughly the first 100 tracks;
 * this is not an official API, so Spotify can change it at any time. The parser
 * searches the JSON for "trackList" instead of a fixed path to survive small layout changes.
 */
@Singleton
class PublicPlaylistReader @Inject constructor() {

    private val client = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }
    private val nextData = Regex("""<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
    private val playlistId = Regex("""(?:playlist[/:])([A-Za-z0-9]{22})""")
    private val bareId = Regex("""^[A-Za-z0-9]{22}$""")

    class Result(val playlist: Playlist, val tracks: List<Track>)

    suspend fun read(linkOrId: String): Result = withContext(Dispatchers.IO) {
        val id = resolveId(linkOrId.trim())
        val html = get("https://open.spotify.com/embed/playlist/$id")
        val raw = nextData.find(html)?.groupValues?.get(1)
            ?: error("Couldn't read the playlist page. Is the playlist public?")
        val root = json.parseToJsonElement(raw)

        val entity = findObjectWithKey(root, "trackList")
            ?: error("No track list found. Make sure the playlist is public.")
        val name = (entity["name"] ?: entity["title"])?.str().orEmpty()
        val list = entity["trackList"] as? JsonArray ?: JsonArray(emptyList())

        val tracks = list.mapNotNull { (it as? JsonObject)?.toTrack() }
        if (tracks.isEmpty()) error("The playlist is empty or private.")
        Result(Playlist(id, name.ifBlank { "Playlist" }, null, null, tracks.size), tracks)
    }

    private fun JsonObject.toTrack(): Track? {
        val uri = this["uri"]?.str() ?: return null
        if (!uri.startsWith("spotify:track:")) return null // skip episodes/local files
        // "subtitle" holds the artists as one string, e.g. "The Weeknd, Doja Cat"
        val artists = this["subtitle"]?.str().orEmpty()
            .split(',')
            .map { it.replace(' ', ' ').trim() }
            .filter { it.isNotEmpty() }
        return Track(
            spotifyId = uri.removePrefix("spotify:track:"),
            title = this["title"]?.str() ?: this["name"]?.str() ?: return null,
            primaryArtist = artists.firstOrNull().orEmpty(),
            featuredArtists = artists.drop(1),
            durationMs = (this["duration"] as? JsonPrimitive)?.longOrNull ?: 0L,
        )
    }

    /** Accepts open.spotify.com links, spotify:playlist: URIs, bare IDs and spotify.link short links. */
    private fun resolveId(input: String): String {
        playlistId.find(input)?.let { return it.groupValues[1] }
        if (bareId.matches(input)) return input
        if (input.startsWith("http")) {
            // Short links redirect to the full URL; OkHttp follows redirects.
            client.newCall(request(input)).execute().use { resp ->
                playlistId.find(resp.request.url.toString())?.let { return it.groupValues[1] }
            }
        }
        error("That doesn't look like a Spotify playlist link.")
    }

    private fun get(url: String): String = client.newCall(request(url)).execute().use { resp ->
        if (!resp.isSuccessful) error("Spotify returned HTTP ${resp.code}")
        resp.body?.string().orEmpty()
    }

    private fun request(url: String) = Request.Builder()
        .url(url)
        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Mobile Safari/537.36")
        .header("Accept-Language", "en")
        .build()

    private fun JsonElement.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun findObjectWithKey(e: JsonElement, key: String): JsonObject? = when (e) {
        is JsonObject -> if (e[key] is JsonArray) e else e.values.firstNotNullOfOrNull { findObjectWithKey(it, key) }
        is JsonArray -> e.firstNotNullOfOrNull { findObjectWithKey(it, key) }
        else -> null
    }
}
