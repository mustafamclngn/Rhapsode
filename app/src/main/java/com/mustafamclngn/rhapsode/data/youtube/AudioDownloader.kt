package com.mustafamclngn.rhapsode.data.youtube

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(val progress: Int) : DownloadState
    data object Completed : DownloadState
    data class Error(val message: String) : DownloadState
}

@Singleton
class AudioDownloader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile
    private var initialized = false

    private fun ensureInitialized() {
        if (!initialized) {
            YoutubeDL.getInstance().init(context)
            FFmpeg.getInstance().init(context)
            runCatching {
                YoutubeDL.getInstance().updateYoutubeDL(
                    context,
                    YoutubeDL.UpdateChannel.NIGHTLY
                )
            }
            initialized = true
        }
    }

    suspend fun downloadMp3(
        youtubeUrl: String,
        trackTitle: String,
        artistName: String = "",
        albumName: String = "",
        onProgress: (Int) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val rawFileName = if (artistName.isNotBlank()) "$artistName - $trackTitle" else trackTitle
        val safeName = rawFileName.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        val tempDir = File(context.cacheDir, "rhapsode_dl").apply { mkdirs() }
        val outputTemplate = File(tempDir, "$safeName.%(ext)s").absolutePath

        try {
            ensureInitialized()

            val request = YoutubeDLRequest(youtubeUrl).apply {
                addOption("-x")
                addOption("--audio-format", "mp3")
                addOption("--audio-quality", "0")
                addOption("--embed-metadata")
                addOption("--embed-thumbnail")

                // Override YouTube tags with clean Spotify metadata
                addOption("--parse-metadata", "$trackTitle:%(meta_title)s")
                if (artistName.isNotBlank()) {
                    addOption("--parse-metadata", "$artistName:%(meta_artist)s")
                }
                if (albumName.isNotBlank()) {
                    addOption("--parse-metadata", "$albumName:%(meta_album)s")
                }

                addOption("--no-playlist")
                addOption("-o", outputTemplate)
            }

            YoutubeDL.getInstance().execute(request) { progress, _, _ ->
                if (progress >= 0f) {
                    onProgress(progress.toInt().coerceIn(0, 100))
                }
            }

            val mp3File = File(tempDir, "$safeName.mp3")
            if (!mp3File.exists()) {
                return@withContext Result.failure(IllegalStateException("MP3 output file not found"))
            }

            val savedPath = saveToMusicFolder(
                sourceFile = mp3File,
                displayName = "$safeName.mp3",
                trackTitle = trackTitle,
                artistName = artistName,
                albumName = albumName
            )
            mp3File.delete()
            Result.success(savedPath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun saveToMusicFolder(
        sourceFile: File,
        displayName: String,
        trackTitle: String,
        artistName: String,
        albumName: String
    ): String {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                put(MediaStore.Audio.Media.TITLE, trackTitle)
                if (artistName.isNotBlank()) {
                    put(MediaStore.Audio.Media.ARTIST, artistName)
                }
                if (albumName.isNotBlank()) {
                    put(MediaStore.Audio.Media.ALBUM, albumName)
                }
                put(
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MUSIC}/Rhapsode"
                )
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore entry")
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { it.copyTo(out) }
            }
            uri.toString()
        } else {
            val musicDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                "Rhapsode"
            ).apply { mkdirs() }
            val dest = File(musicDir, displayName)
            sourceFile.copyTo(dest, overwrite = true)
            dest.absolutePath
        }
    }
}