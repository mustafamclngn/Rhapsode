package com.mustafamclngn.rhapsode.data.spotify

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

/** Base URL: https://api.spotify.com/v1/  (auth header added by SpotifyAuthInterceptor) */
interface SpotifyApi {

    @GET("me/playlists")
    suspend fun myPlaylists(
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0,
    ): PagingDto<PlaylistDto>

    /**
     * Since Feb 2026 the endpoint is /playlists/{id}/items (the old /tracks path
     * returns 403 for Personal/Development-mode apps) and each entry's track
     * lives under "item" instead of "track". PlaylistItemDto accepts both.
     */
    @GET("playlists/{id}/items")
    suspend fun playlistItems(
        @Path("id") playlistId: String,
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0,
        @Query("additional_types") types: String = "track",
    ): PagingDto<PlaylistItemDto>

    /** Follow a `next` URL from a paging object. */
    @GET
    suspend fun nextPlaylistItems(@Url url: String): PagingDto<PlaylistItemDto>
}

@Serializable
data class PagingDto<T>(
    val items: List<T> = emptyList(),
    val next: String? = null,
    val total: Int = 0,
)

@Serializable
data class PlaylistDto(
    val id: String,
    val name: String = "",
    val images: List<ImageDto>? = null,
    val owner: OwnerDto? = null,
    val tracks: TotalRefDto? = null, // legacy field name
    val items: TotalRefDto? = null,  // post-2026 field name
)

@Serializable data class TotalRefDto(val total: Int = 0)
@Serializable data class ImageDto(val url: String)
@Serializable data class OwnerDto(@SerialName("display_name") val displayName: String? = null)

@Serializable
data class PlaylistItemDto(
    val item: TrackDto? = null,
    val track: TrackDto? = null,
) {
    val resolved: TrackDto? get() = item ?: track
}

@Serializable
data class TrackDto(
    val id: String? = null,
    val name: String = "",
    val type: String = "track",
    @SerialName("duration_ms") val durationMs: Long = 0,
    @SerialName("is_local") val isLocal: Boolean = false,
    val artists: List<ArtistDto> = emptyList(),
    val album: AlbumDto? = null,
    @SerialName("external_ids") val externalIds: Map<String, String>? = null,
)

@Serializable data class ArtistDto(val name: String)
@Serializable data class AlbumDto(val name: String = "")
