package com.mustafamclngn.rhapsode.ui.tracks

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mustafamclngn.rhapsode.data.spotify.PublicPlaylistReader
import com.mustafamclngn.rhapsode.data.youtube.AudioDownloader
import com.mustafamclngn.rhapsode.data.youtube.DownloadState
import com.mustafamclngn.rhapsode.domain.model.MatchStatus
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.repository.SpotifyRepository
import com.mustafamclngn.rhapsode.domain.usecase.MatchTracksUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrackRow(val track: Track, val status: MatchStatus = MatchStatus.Pending)

data class TrackMatchUiState(
    val title: String = "",
    val loading: Boolean = true,
    val rows: List<TrackRow> = emptyList(),
    val downloadStates: Map<String, DownloadState> = emptyMap(),
    val error: String? = null,
) {
    val done get() = rows.count { it.status !is MatchStatus.Pending && it.status !is MatchStatus.Searching }
}

@HiltViewModel
class TrackMatchViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val spotify: SpotifyRepository,
    private val publicReader: PublicPlaylistReader,
    private val matchTracks: MatchTracksUseCase,
    private val audioDownloader: AudioDownloader,
) : ViewModel() {
    /** Either "id" (logged-in API route) or "link" (public, no-login route) is set. */
    private val playlistId: String? = savedState["id"]
    private val publicLink: String? = savedState.get<String>("link")?.let { Uri.decode(it) }
    private val _state = MutableStateFlow(TrackMatchUiState(title = savedState["name"] ?: ""))
    val state = _state.asStateFlow()

    init { scan() }

    fun scan() = viewModelScope.launch {
        val tracks = runCatching {
            if (publicLink != null) {
                publicReader.read(publicLink).also { r -> _state.update { it.copy(title = r.playlist.name) } }.tracks
            } else {
                spotify.getPlaylistTracks(checkNotNull(playlistId))
            }
        }.getOrElse {
            _state.update { s -> s.copy(loading = false, error = it.message) }; return@launch
        }
        _state.update { it.copy(loading = false, rows = tracks.map { t -> TrackRow(t) }) }
        matchTracks(tracks).collect { (id, status) ->
            _state.update { s -> s.copy(rows = s.rows.map { if (it.track.spotifyId == id) it.copy(status = status) else it }) }
        }
    }

    fun downloadTrack(track: Track, youtubeUrl: String) = viewModelScope.launch {
        val id = track.spotifyId
        val fileTitle = "${track.allArtists.firstOrNull().orEmpty()} - ${track.title}".trim(' ', '-')
        _state.update { s -> s.copy(downloadStates = s.downloadStates + (id to DownloadState.Downloading(0))) }

        val result = audioDownloader.downloadMp3(youtubeUrl, fileTitle) { pct ->
            _state.update { s -> s.copy(downloadStates = s.downloadStates + (id to DownloadState.Downloading(pct))) }
        }

        _state.update { s ->
            val next = if (result.isSuccess) {
                DownloadState.Completed
            } else {
                DownloadState.Error(result.exceptionOrNull()?.message ?: "Download failed")
            }
            s.copy(downloadStates = s.downloadStates + (id to next))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMatchScreen(onBack: () -> Unit, vm: TrackMatchViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (state.rows.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { state.done / state.rows.size.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("${state.done} / ${state.rows.size} resolved", Modifier.padding(16.dp, 8.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
            Box(Modifier.fillMaxSize()) {
                when {
                    state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    state.error != null -> Text(state.error!!, Modifier.align(Alignment.Center))
                    else -> LazyColumn {
                        items(state.rows, key = { it.track.spotifyId }) { row ->
                            val dlState = state.downloadStates[row.track.spotifyId] ?: DownloadState.Idle
                            TrackRowItem(
                                row = row,
                                downloadState = dlState,
                                onDownload = { url -> vm.downloadTrack(row.track, url) },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowItem(
    row: TrackRow,
    downloadState: DownloadState,
    onDownload: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var showWhy by remember { mutableStateOf(false) }
    val t = row.track

    Column(Modifier.fillMaxWidth().padding(16.dp, 12.dp)) {
        Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "${t.allArtists.joinToString(", ")} · ${formatMs(t.durationMs)}",
            style = MaterialTheme.typography.bodySmall,
        )
        when (val s = row.status) {
            MatchStatus.Pending -> Text("Queued", style = MaterialTheme.typography.labelSmall)
            MatchStatus.Searching -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            MatchStatus.NotFound -> Text("No official audio found", color = MaterialTheme.colorScheme.error)
            MatchStatus.QuotaExhausted -> Text("Daily YouTube quota used up. Will retry tomorrow")
            is MatchStatus.Failed -> Text("Error: ${s.message}", color = MaterialTheme.colorScheme.error)
            is MatchStatus.Matched -> {
                val c = s.match.candidate
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = { showWhy = !showWhy },
                        label = { Text("${s.match.confidence} · ${s.match.score}${if (s.fromCache) " · cached" else ""}") },
                    )
                    Text(c.url, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = {
                        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("YouTube URL", c.url))) }
                    }) { Icon(Icons.Filled.ContentCopy, "Copy link") }
                    IconButton(onClick = {
                        // https link: Android hands it to the YouTube app if installed, else the browser
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.url)))
                    }) { Icon(Icons.Filled.OpenInNew, "Open in YouTube") }
                    IconButton(
                        onClick = { onDownload(c.url) },
                        enabled = downloadState !is DownloadState.Downloading,
                    ) {
                        when (downloadState) {
                            is DownloadState.Idle -> Icon(Icons.Filled.Download, "Download MP3")
                            is DownloadState.Downloading -> CircularProgressIndicator(
                                progress = { downloadState.progress / 100f },
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            is DownloadState.Completed -> Icon(
                                Icons.Filled.CheckCircle,
                                "Downloaded",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            is DownloadState.Error -> Icon(
                                Icons.Filled.Refresh,
                                "Retry download",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                Text("${c.channelTitle} · ${formatMs(c.durationMs)}", style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable { showWhy = !showWhy })
                if (downloadState is DownloadState.Error) {
                    Text(
                        "Download error: ${downloadState.message}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (showWhy) s.match.reasons.forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

private fun formatMs(ms: Long): String = "%d:%02d".format(ms / 60_000, (ms / 1000) % 60)