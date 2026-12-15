package com.mustafamclngn.rhapsode.data.spotify

import com.mustafamclngn.rhapsode.domain.model.Playlist
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.repository.SpotifyRepository
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class SpotifyRepositoryImpl @Inject constructor(
    private val api: SpotifyApi,
) : SpotifyRepository {

    override suspend fun getMyPlaylists(): List<Playlist> {
        val out = mutableListOf<Playlist>()
        var offset = 0
        do {
            val page = api.myPlaylists(offset = offset)
            out += page.items.map { p ->
                Playlist(
                    id = p.id,
                    name = p.name,
                    imageUrl = p.images?.firstOrNull()?.url,
                    ownerName = p.owner?.displayName,
                    trackCount = (p.items ?: p.tracks)?.total,
                )
            }
            offset += page.items.size
        } while (page.next != null && page.items.isNotEmpty())
        return out
    }

    override suspend fun getPlaylistTracks(playlistId: String): List<Track> {
        val out = mutableListOf<Track>()
        var page = api.playlistItems(playlistId)
        while (true) {
            page.items.mapNotNullTo(out) { it.resolved?.toDomain() }
            val next = page.next ?: break
            page = api.nextPlaylistItems(next)
        }
        return out
    }

    private fun TrackDto.toDomain(): Track? {
        if (type != "track" || isLocal || id == null) return null // skip podcasts & local files
        val names = artists.map { it.name }
        return Track(
            spotifyId = id,
            title = name,
            primaryArtist = names.firstOrNull().orEmpty(),
            featuredArtists = names.drop(1),
            durationMs = durationMs,
            isrc = externalIds?.get("isrc"),
            album = album?.name,
        )
    }
}

/** Adds the Bearer token. runBlocking is acceptable here: OkHttp calls interceptors on its own worker threads. */
class SpotifyAuthInterceptor @Inject constructor(
    private val auth: SpotifyAuthManager,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = runBlocking { auth.freshAccessToken() }
        val request = chain.request().newBuilder().apply {
            if (token != null) header("Authorization", "Bearer $token")
        }.build()
        return chain.proceed(request)
    }
}
