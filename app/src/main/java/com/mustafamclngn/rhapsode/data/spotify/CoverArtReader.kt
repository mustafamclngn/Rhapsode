package com.mustafamclngn.rhapsode.data.spotify

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Finds the cover of a public song or playlist through Spotify's oEmbed lookup
 * (open.spotify.com/oembed). No login needed, and it uses no YouTube quota.
 * Covers are optional: any failure returns null and the screen keeps its placeholder.
 */
@Singleton
class CoverArtReader @Inject constructor() {

    private val client = OkHttpClient()
    private val known = ConcurrentHashMap<String, String>()
    private val limit = Semaphore(4) // don't flood Spotify while the list is scrolled

    /** Cover already found since the app started, if any. */
    fun cached(spotifyUrl: String): String? = known[spotifyUrl]

    suspend fun find(spotifyUrl: String): String? = known[spotifyUrl] ?: limit.withPermit {
        withContext(Dispatchers.IO) { request(spotifyUrl)?.also { known[spotifyUrl] = it } }
    }

    private fun request(spotifyUrl: String): String? = try {
        val url = "https://open.spotify.com/oembed".toHttpUrl().newBuilder()
            .addQueryParameter("url", spotifyUrl)
            .build()
        client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (resp.isSuccessful) thumbnailUrl(resp.body?.string().orEmpty()) else null
        }
    } catch (e: IOException) {
        null // offline or timed out
    }

    companion object {
        fun songUrl(id: String) = "https://open.spotify.com/track/$id"
        fun playlistUrl(id: String) = "https://open.spotify.com/playlist/$id"

        fun thumbnailUrl(body: String): String? = try {
            ((Json.parseToJsonElement(body) as? JsonObject)?.get("thumbnail_url") as? JsonPrimitive)
                ?.takeIf { it.isString }?.content?.takeIf { it.startsWith("https://") }
        } catch (e: IllegalArgumentException) { // not JSON
            null
        }
    }
}
