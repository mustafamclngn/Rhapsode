package com.mustafamclngn.rhapsode.ui.paste

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** No-login entry point: paste a public playlist link (Share → Copy link in the Spotify app). */
@Composable
fun PasteLinkScreen(onScan: (encodedLink: String) -> Unit, onUseLogin: () -> Unit) {
    var link by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Rhapsode", style = MaterialTheme.typography.headlineMedium)
        Text("In Spotify: open a public playlist → ⋯ → Share → Copy link, then paste it here.")
        OutlinedTextField(
            value = link,
            onValueChange = { link = it },
            label = { Text("Spotify playlist link") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { onScan(Uri.encode(link.trim())) }, enabled = link.isNotBlank()) {
            Text("Scan playlist")
        }
        TextButton(onClick = onUseLogin) { Text("Log in with Spotify instead (needs a Premium developer app)") }
    }
}
