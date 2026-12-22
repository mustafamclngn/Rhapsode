package com.mustafamclngn.rhapsode.di

import android.content.Context
import androidx.room.Room
import com.mustafamclngn.rhapsode.BuildConfig
import com.mustafamclngn.rhapsode.data.cache.AppDatabase
import com.mustafamclngn.rhapsode.data.cache.MatchDao
import com.mustafamclngn.rhapsode.data.cache.RoomMatchCache
import com.mustafamclngn.rhapsode.data.spotify.SpotifyApi
import com.mustafamclngn.rhapsode.data.spotify.SpotifyAuthInterceptor
import com.mustafamclngn.rhapsode.data.spotify.SpotifyRepositoryImpl
import com.mustafamclngn.rhapsode.data.youtube.YouTubeApi
import com.mustafamclngn.rhapsode.data.youtube.YouTubeDataApiSource
import com.mustafamclngn.rhapsode.data.youtube.YouTubeKeyInterceptor
import com.mustafamclngn.rhapsode.domain.repository.MatchCache
import com.mustafamclngn.rhapsode.domain.repository.MatchCandidateSource
import com.mustafamclngn.rhapsode.domain.repository.SpotifyRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private val apiKeyInUrl = Regex("([?&]key=)[^&\\s]+")

    // Hides the API key, so logs can be shared safely
    private fun logging() = HttpLoggingInterceptor { message ->
        HttpLoggingInterceptor.Logger.DEFAULT.log(apiKeyInUrl.replace(message, "$1***"))
    }.apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
    }

    private fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides @Singleton
    fun spotifyApi(auth: SpotifyAuthInterceptor): SpotifyApi = retrofit(
        "https://api.spotify.com/v1/",
        OkHttpClient.Builder().addInterceptor(auth).addInterceptor(logging()).build(),
    ).create(SpotifyApi::class.java)

    @Provides @Singleton
    fun youTubeApi(key: YouTubeKeyInterceptor): YouTubeApi = retrofit(
        "https://www.googleapis.com/youtube/v3/",
        OkHttpClient.Builder().addInterceptor(key).addInterceptor(logging()).build(),
    ).create(YouTubeApi::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun db(@ApplicationContext ctx: Context): AppDatabase =
        Room.databaseBuilder(ctx, AppDatabase::class.java, "rhapsode.db")
            // Only a cache of matches that can be searched again, so a schema change may clear it.
            // Replace this with a real Migration before storing anything the user can't get back.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides fun matchDao(db: AppDatabase): MatchDao = db.matchDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds abstract fun spotifyRepo(impl: SpotifyRepositoryImpl): SpotifyRepository
    @Binds abstract fun candidateSource(impl: YouTubeDataApiSource): MatchCandidateSource
    @Binds abstract fun matchCache(impl: RoomMatchCache): MatchCache
    // Phase 2: @Binds abstract fun downloader(impl: YourDownloader): AudioDownloader  (in :feature:download)
}
