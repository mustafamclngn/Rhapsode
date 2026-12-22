package com.mustafamclngn.rhapsode.data.youtube

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.mustafamclngn.rhapsode.BuildConfig
import com.mustafamclngn.rhapsode.domain.model.QuotaExceededException
import com.mustafamclngn.rhapsode.domain.model.YouTubeCandidate
import com.mustafamclngn.rhapsode.domain.repository.MatchCandidateSource
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.HttpException
import java.security.MessageDigest
import java.time.Duration
import javax.inject.Inject

/**
 * Official YouTube Data API v3 source. Per track: 1 search.list + 1 videos.list.
 * Swap this binding in DI for another MatchCandidateSource without touching the matcher.
 */
class YouTubeDataApiSource @Inject constructor(
    private val api: YouTubeApi,
) : MatchCandidateSource {

    override suspend fun findCandidates(query: String, maxResults: Int): List<YouTubeCandidate> = try {
        val ids = api.search(query, maxResults = maxResults).items.mapNotNull { it.id.videoId }
        if (ids.isEmpty()) emptyList()
        else api.videos(ids.joinToString(",")).items.map { v ->
            YouTubeCandidate(
                videoId = v.id,
                title = v.snippet.title,
                channelTitle = v.snippet.channelTitle,
                description = v.snippet.description,
                durationMs = parseIsoDuration(v.contentDetails.duration),
            )
        }.also { logResults(query, it) }
    } catch (e: HttpException) {
        val body = e.response()?.errorBody()?.string().orEmpty()
        if (e.code() == 403 && ("quotaExceeded" in body || "rateLimitExceeded" in body)) throw QuotaExceededException()
        throw e
    }

    /** Debug builds only: shows what YouTube returned. In Logcat, filter by tag:RhapsodeSearch */
    private fun logResults(query: String, results: List<YouTubeCandidate>) {
        if (!BuildConfig.DEBUG) return
        Log.d(LOG_TAG, "\"$query\" -> ${results.size} results")
        results.forEach { Log.d(LOG_TAG, "${it.videoId} | ${it.durationMs / 1000}s | ${it.channelTitle} | ${it.title}") }
    }

    private companion object { const val LOG_TAG = "RhapsodeSearch" }

    private fun parseIsoDuration(iso: String): Long =
        runCatching { Duration.parse(iso).toMillis() }.getOrDefault(0L) // "PT3M58S" -> 238000
}

/**
 * Adds ?key=... and, for an API key restricted to this Android app, the
 * X-Android-Package / X-Android-Cert headers Google checks for plain HTTP calls.
 */
class YouTubeKeyInterceptor @Inject constructor(
    @ApplicationContext private val context: Context,
) : Interceptor {

    private val certSha1: String by lazy {
        val pm = context.packageManager
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        val cert = sigs?.firstOrNull()?.toByteArray() ?: return@lazy ""
        MessageDigest.getInstance("SHA-1").digest(cert).joinToString("") { "%02X".format(it) }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val url = original.url.newBuilder().addQueryParameter("key", BuildConfig.YOUTUBE_API_KEY).build()
        val request = original.newBuilder()
            .url(url)
            .header("X-Android-Package", context.packageName)
            .header("X-Android-Cert", certSha1)
            .build()
        return chain.proceed(request)
    }
}
