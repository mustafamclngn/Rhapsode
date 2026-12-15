package com.mustafamclngn.rhapsode.ui.playlists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.mustafamclngn.rhapsode.domain.model.Playlist
import com.mustafamclngn.rhapsode.domain.repository.SpotifyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

sealed interface PlaylistsUiState {
    data object Loading : PlaylistsUiState
    data class Ready(val playlists: List<Playlist>) : PlaylistsUiState
    data class Error(val message: String) : PlaylistsUiState
    data object SessionExpired : PlaylistsUiState
}

@HiltViewModel
class PlaylistsViewModel @Inject constructor(private val repo: SpotifyRepository) : ViewModel() {
    private val _state = MutableStateFlow<PlaylistsUiState>(PlaylistsUiState.Loading)
    val state = _state.asStateFlow()

    init { load() }

    fun load() = viewModelScope.launch {
        _state.value = PlaylistsUiState.Loading
        _state.value = try {
            PlaylistsUiState.Ready(repo.getMyPlaylists())
        } catch (e: HttpException) {
            if (e.code() == 401) PlaylistsUiState.SessionExpired else PlaylistsUiState.Error("Spotify error ${e.code()}")
        } catch (e: Exception) {
            PlaylistsUiState.Error(e.message ?: "Network error")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    onOpen: (Playlist) -> Unit,
    onSessionExpired: () -> Unit,
    vm: PlaylistsViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state) { if (state is PlaylistsUiState.SessionExpired) onSessionExpired() }

    Scaffold(topBar = { TopAppBar(title = { Text("Your playlists") }) }) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (val s = state) {
                PlaylistsUiState.Loading, PlaylistsUiState.SessionExpired ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                is PlaylistsUiState.Error -> Text(s.message, Modifier.align(Alignment.Center))
                is PlaylistsUiState.Ready -> LazyColumn {
                    items(s.playlists, key = { it.id }) { p ->
                        ListItem(
                            modifier = Modifier.clickable { onOpen(p) },
                            leadingContent = { AsyncImage(p.imageUrl, null, Modifier.size(48.dp)) },
                            headlineContent = { Text(p.name) },
                            supportingContent = {
                                Text(listOfNotNull(p.ownerName, p.trackCount?.let { "$it tracks" }).joinToString(" · "))
                            },
                        )
                    }
                }
            }
        }
    }
}
