package com.mustafamclngn.rhapsode.data.youtube

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

/** Base URL: https://www.googleapis.com/youtube/v3/  (key added by YouTubeKeyInterceptor) */
interface YouTubeApi {

    /** search.list — the expensive call; it has its own small daily bucket. Ask only for IDs. */
    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "video",
        @Query("videoCategoryId") categoryId: String = "10", // Music
        @Query("maxResults") maxResults: Int = 10,
        @Query("fields") fields: String = "items(id/videoId)",
    ): YtSearchResponse

    /** videos.list — cheap (1 unit for up to 50 IDs). Gives full description + ISO-8601 duration. */
    @GET("videos")
    suspend fun videos(
        @Query("id") commaSeparatedIds: String,
        @Query("part") part: String = "snippet,contentDetails",
        @Query("fields") fields: String =
            "items(id,snippet(title,channelTitle,description),contentDetails(duration))",
    ): YtVideosResponse
}

@Serializable data class YtSearchResponse(val items: List<YtSearchItem> = emptyList())
@Serializable data class YtSearchItem(val id: YtVideoRef)
@Serializable data class YtVideoRef(val videoId: String? = null)

@Serializable data class YtVideosResponse(val items: List<YtVideo> = emptyList())
@Serializable data class YtVideo(val id: String, val snippet: YtSnippet, val contentDetails: YtContentDetails)
@Serializable data class YtSnippet(val title: String, val channelTitle: String, val description: String = "")
@Serializable data class YtContentDetails(val duration: String)
