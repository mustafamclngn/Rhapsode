package com.mustafamclngn.rhapsode.ui.tracks

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mustafamclngn.rhapsode.data.spotify.CoverArtReader
import com.mustafamclngn.rhapsode.data.spotify.PublicPlaylistReader
import com.mustafamclngn.rhapsode.data.youtube.AudioDownloader
import com.mustafamclngn.rhapsode.data.youtube.DownloadState
import com.mustafamclngn.rhapsode.domain.matching.OfficialChannel
import com.mustafamclngn.rhapsode.domain.model.Confidence
import com.mustafamclngn.rhapsode.domain.model.MatchStatus
import com.mustafamclngn.rhapsode.domain.model.Track
import com.mustafamclngn.rhapsode.domain.repository.SpotifyRepository
import com.mustafamclngn.rhapsode.domain.usecase.MatchTracksUseCase
import com.mustafamclngn.rhapsode.ui.theme.RhapsodeColors
import com.mustafamclngn.rhapsode.ui.theme.RhapsodeLogo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrackRow(val track: Track, val status: MatchStatus = MatchStatus.Pending)

data class TrackMatchUiState(
    val title: String = "",
    val playlistId: String? = null,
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
    val covers: CoverArtReader,
) : ViewModel() {
    /** Either "id" (logged-in API route) or "link" (public, no-login route) is set. */
    private val playlistId: String? = savedState["id"]
    private val publicLink: String? = savedState.get<String>("link")?.let { Uri.decode(it) }
    private val _state = MutableStateFlow(TrackMatchUiState(title = savedState["name"] ?: "", playlistId = playlistId))
    val state = _state.asStateFlow()

    private var scanJob: Job? = null

    init { scan() }

    /** forceRefresh ignores saved matches and searches YouTube again (uses quota). */
    fun scan(forceRefresh: Boolean = false) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch { runScan(forceRefresh) }
    }

    private suspend fun runScan(forceRefresh: Boolean) {
        _state.update { it.copy(loading = true, error = null) }
        val tracks = runCatching {
            if (publicLink != null) {
                publicReader.read(publicLink).also { r -> _state.update { it.copy(title = r.playlist.name, playlistId = r.playlist.id) } }.tracks
            } else {
                spotify.getPlaylistTracks(checkNotNull(playlistId))
            }
        }.getOrElse {
            if (it is CancellationException) throw it
            _state.update { s -> s.copy(loading = false, error = it.message ?: "Couldn't load the playlist") }; return
        }
        _state.update { it.copy(loading = false, rows = tracks.map { t -> TrackRow(t) }) }
        // A song can be in a playlist twice: show both rows, but search for it only once
        matchTracks(tracks.distinctBy { it.spotifyId }, forceRefresh = forceRefresh).collect { (id, status) ->
            _state.update { s -> s.copy(rows = s.rows.map { if (it.track.spotifyId == id) it.copy(status = status) else it }) }
        }
    }

    fun downloadTrack(track: Track, youtubeUrl: String) = viewModelScope.launch {
        val id = track.spotifyId
        val artist = track.allArtists.joinToString(", ")
        _state.update { s -> s.copy(downloadStates = s.downloadStates + (id to DownloadState.Downloading(0))) }

        val result = audioDownloader.downloadMp3(
            youtubeUrl = youtubeUrl,
            trackTitle = track.title,
            artistName = artist,
            albumName = "", // Replace with track.album.orEmpty() if your Track model has an album field
            onProgress = { pct ->
                _state.update { s -> s.copy(downloadStates = s.downloadStates + (id to DownloadState.Downloading(pct))) }
            },
        )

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

// ---------------------------------------------------------------------------
// UI (Rhapsode dark theme)
// ---------------------------------------------------------------------------

private val TileColors = listOf(RhapsodeColors.Gold, RhapsodeColors.Coral, RhapsodeColors.Blue, RhapsodeColors.Mint)

@Composable
fun TrackMatchScreen(onBack: () -> Unit, vm: TrackMatchViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val matched = state.rows.count { it.status is MatchStatus.Matched }
    var confirmRescan by remember { mutableStateOf(false) }

    if (confirmRescan) {
        AlertDialog(
            onDismissRequest = { confirmRescan = false },
            title = { Text("Rescan playlist?") },
            text = { Text("This searches YouTube again for every song and replaces the saved matches. It uses 1–3 of your ~100 daily searches per song.") },
            confirmButton = {
                TextButton(onClick = { confirmRescan = false; vm.scan(forceRefresh = true) }) { Text("Rescan") }
            },
            dismissButton = { TextButton(onClick = { confirmRescan = false }) { Text("Cancel") } },
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(RhapsodeColors.Background)
            .safeDrawingPadding(),
    ) {
        // Top bar
        Row(Modifier.padding(start = 8.dp, top = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RhapsodeColors.Text)
            }
            Text(
                "Playlist",
                color = RhapsodeColors.TextDim,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            if (!state.loading && state.done == state.rows.size) {
                IconButton(onClick = { confirmRescan = true }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Rescan playlist", tint = RhapsodeColors.TextDim)
                }
            }
        }

        Box(Modifier.fillMaxSize()) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = RhapsodeColors.Gold)
                state.error != null -> Text(
                    state.error!!,
                    color = RhapsodeColors.TextDim,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "header") {
                        PlaylistHeader(
                            covers = vm.covers,
                            playlistId = state.playlistId,
                            title = state.title,
                            total = state.rows.size,
                            matched = matched,
                            progress = if (state.rows.isEmpty()) 0f else state.done / state.rows.size.toFloat(),
                        )
                    }
                    item(key = "label") {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 8.dp, top = 12.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "TRACKS",
                                color = RhapsodeColors.TextDim,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text("Covers from Spotify", color = RhapsodeColors.TextFaint, fontSize = 11.sp)
                        }
                    }
                    itemsIndexed(state.rows, key = { index, row -> "$index-${row.track.spotifyId}" }) { index, row ->
                        val dlState = state.downloadStates[row.track.spotifyId] ?: DownloadState.Idle
                        TrackRowItem(
                            covers = vm.covers,
                            row = row,
                            tileColor = TileColors[index % TileColors.size],
                            downloadState = dlState,
                            onDownload = { url -> vm.downloadTrack(row.track, url) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistHeader(
    covers: CoverArtReader,
    playlistId: String?,
    title: String,
    total: Int,
    matched: Int,
    progress: Float,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .background(RhapsodeColors.Surface, RoundedCornerShape(20.dp))
            .border(1.dp, RhapsodeColors.Border, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CoverArt(
            covers = covers,
            spotifyUrl = CoverArtReader.playlistUrl(playlistId.orEmpty()),
            name = title,
            size = 88.dp,
            corner = 8.dp,
        ) {
            Box(
                Modifier.size(88.dp).background(RhapsodeColors.GoldSoft, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                RhapsodeLogo(size = 44.dp)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                title.ifBlank { "Playlist" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = RhapsodeColors.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text("$total tracks · $matched matched", color = RhapsodeColors.TextDim, style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(
                progress = { progress },
                color = RhapsodeColors.Gold,
                trackColor = RhapsodeColors.Border,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
private fun TrackRowItem(
    covers: CoverArtReader,
    row: TrackRow,
    tileColor: Color,
    downloadState: DownloadState,
    onDownload: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val t = row.track
    val status = row.status
    val isMatched = status is MatchStatus.Matched

    Column(
        Modifier
            .fillMaxWidth()
            .background(RhapsodeColors.SurfaceRow, RoundedCornerShape(16.dp))
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CoverArt(
                covers = covers,
                spotifyUrl = CoverArtReader.songUrl(t.spotifyId),
                name = t.title,
                size = 48.dp,
                corner = 4.dp,
            ) {
                // No cover: a tile that is coloured once matched, muted while waiting
                Box(
                    Modifier.size(48.dp).background(if (isMatched) tileColor else RhapsodeColors.Muted, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = RhapsodeColors.Background, modifier = Modifier.size(22.dp))
                }
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    t.title,
                    color = RhapsodeColors.Text,
                    style = MaterialTheme.typography.titleSmall,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${t.allArtists.joinToString(", ")} · ${formatMs(t.durationMs)}",
                    color = RhapsodeColors.TextDim,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusLine(status, t)
            }

            if (status is MatchStatus.Matched) {
                val c = status.match.candidate
                Row {
                    IconButton(onClick = {
                        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("YouTube URL", c.url))) }
                    }) { Icon(Icons.Filled.ContentCopy, "Copy link", tint = RhapsodeColors.TextDim, modifier = Modifier.size(19.dp)) }
                    IconButton(onClick = {
                        // https link: Android hands it to the YouTube app if installed, else the browser
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.url)))
                    }) { Icon(Icons.Filled.OpenInNew, "Open in YouTube", tint = RhapsodeColors.Coral, modifier = Modifier.size(19.dp)) }
                    IconButton(
                        onClick = { onDownload(c.url) },
                        enabled = downloadState !is DownloadState.Downloading,
                    ) {
                        when (downloadState) {
                            is DownloadState.Idle -> Icon(
                                Icons.Filled.Download,
                                "Download MP3",
                                tint = RhapsodeColors.Gold,
                                modifier = Modifier.size(19.dp),
                            )
                            is DownloadState.Downloading -> CircularProgressIndicator(
                                progress = { downloadState.progress / 100f },
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = RhapsodeColors.Gold,
                                trackColor = RhapsodeColors.Border,
                            )
                            is DownloadState.Completed -> Icon(
                                Icons.Filled.CheckCircle,
                                "Downloaded",
                                tint = RhapsodeColors.Mint,
                                modifier = Modifier.size(19.dp),
                            )
                            is DownloadState.Error -> Icon(
                                Icons.Filled.Refresh,
                                "Retry download",
                                tint = RhapsodeColors.LowFg,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }

        if (isMatched && downloadState is DownloadState.Error) {
            Text(
                "Download error: ${downloadState.message}",
                color = RhapsodeColors.LowFg,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 60.dp, top = 6.dp, end = 8.dp),
            )
        }
    }
}

@Composable
private fun StatusLine(status: MatchStatus, track: Track) {
    when (status) {
        MatchStatus.Pending -> Text("Queued", color = RhapsodeColors.TextFaint, fontSize = 11.sp)
        MatchStatus.Searching -> Text("Searching YouTube…", color = RhapsodeColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        MatchStatus.NotFound -> Text("No official audio found", color = RhapsodeColors.LowFg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        MatchStatus.QuotaExhausted -> Text("Daily YouTube quota used up · retry tomorrow", color = RhapsodeColors.MedFg, fontSize = 11.sp)
        is MatchStatus.Failed -> Text("Error: ${status.message}", color = RhapsodeColors.LowFg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        is MatchStatus.Matched -> {
            val match = status.match
            val source = when {
                OfficialChannel.isTopic(match.candidate.channelTitle) -> "Topic"
                OfficialChannel.isOfficial(match.candidate.channelTitle, track.allArtists) -> "Official"
                else -> "Unverified"
            }
            val (bg, fg) = when (match.confidence) {
                Confidence.HIGH -> RhapsodeColors.HighBg to RhapsodeColors.HighFg
                Confidence.MEDIUM -> RhapsodeColors.MedBg to RhapsodeColors.MedFg
                Confidence.LOW -> RhapsodeColors.LowBg to RhapsodeColors.LowFg
            }
            Text(
                "${match.confidence} · $source${if (status.fromCache) " · cached" else ""}",
                color = fg,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .background(bg, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

private fun formatMs(ms: Long): String = "%d:%02d".format(ms / 60_000, (ms / 1000) % 60)
