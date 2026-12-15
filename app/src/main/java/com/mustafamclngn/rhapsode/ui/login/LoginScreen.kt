package com.mustafamclngn.rhapsode.ui.login

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import android.content.Intent
import com.mustafamclngn.rhapsode.data.spotify.SpotifyAuthManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(val checking: Boolean = true, val loggedIn: Boolean = false, val error: String? = null)

@HiltViewModel
class LoginViewModel @Inject constructor(private val auth: SpotifyAuthManager) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch { _state.value = LoginUiState(checking = false, loggedIn = auth.isAuthorized()) }
    }

    fun authIntent(): Intent = auth.authorizationIntent()

    fun onAuthResult(data: Intent?) = viewModelScope.launch {
        _state.value = LoginUiState(checking = true)
        auth.handleAuthorizationResult(data)
            .onSuccess { _state.value = LoginUiState(checking = false, loggedIn = true) }
            .onFailure { _state.value = LoginUiState(checking = false, error = it.message) }
    }
}

@Composable
fun LoginScreen(onLoggedIn: () -> Unit, vm: LoginViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.onAuthResult(it.data)
    }
    LaunchedEffect(state.loggedIn) { if (state.loggedIn) onLoggedIn() }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Rhapsode", style = MaterialTheme.typography.headlineMedium)
        Text("Find the official audio on YouTube for every song in a Spotify playlist.")
        if (state.checking) CircularProgressIndicator()
        else Button(onClick = { launcher.launch(vm.authIntent()) }) { Text("Connect Spotify") }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
