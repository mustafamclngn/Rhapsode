package com.mustafamclngn.rhapsode.ui.paste

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mustafamclngn.rhapsode.ui.theme.RhapsodeColors
import com.mustafamclngn.rhapsode.ui.theme.RhapsodeLogo
import kotlinx.coroutines.launch

/** No-login entry point: paste a public playlist link (Share › Copy link in the Spotify app). */
@Composable
fun PasteLinkScreen(onScan: (encodedLink: String) -> Unit, onUseLogin: () -> Unit) {
    var link by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .background(RhapsodeColors.Background)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(48.dp))

        // Logo, name, tagline
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(76.dp)
                    .background(RhapsodeColors.Surface, RoundedCornerShape(22.dp))
                    .border(1.dp, Color2E, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center,
            ) {
                RhapsodeLogo(size = 46.dp)
            }
            Text(
                "Rhapsode",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp, letterSpacing = (-0.6).sp),
                color = RhapsodeColors.Text,
            )
            Text(
                "Your playlist, just accessed locally",
                style = MaterialTheme.typography.bodyLarge,
                color = RhapsodeColors.TextDim,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(40.dp))

        // Numbered steps
        Column(
            Modifier
                .fillMaxWidth()
                .background(RhapsodeColors.Surface, RoundedCornerShape(20.dp))
                .border(1.dp, RhapsodeColors.Border, RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Step(1, "Open a public playlist in Spotify")
            Step(2, "Tap ⋯ › Share › Copy link")
            Step(3, "Paste it below and scan")
        }

        Spacer(Modifier.height(28.dp))

        // Link field with a built-in Paste button
        OutlinedTextField(
            value = link,
            onValueChange = { link = it },
            label = { Text("Spotify playlist link") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
            trailingIcon = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val clip = clipboard.getClipEntry()?.clipData
                            val text = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).text?.toString() else null
                            if (!text.isNullOrBlank()) link = text.trim()
                        }
                    },
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Paste", fontWeight = FontWeight.SemiBold)
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = RhapsodeColors.Gold,
                unfocusedBorderColor = RhapsodeColors.Gold.copy(alpha = 0.6f),
                focusedContainerColor = RhapsodeColors.Surface,
                unfocusedContainerColor = RhapsodeColors.Surface,
                focusedLabelColor = RhapsodeColors.Gold,
                unfocusedLabelColor = RhapsodeColors.TextDim,
                cursorColor = RhapsodeColors.Gold,
                focusedTextColor = RhapsodeColors.Text,
                unfocusedTextColor = RhapsodeColors.Text,
            ),
        )

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = { onScan(Uri.encode(link.trim())) },
            enabled = link.isNotBlank(),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RhapsodeColors.Gold,
                contentColor = RhapsodeColors.OnGold,
                disabledContainerColor = RhapsodeColors.GoldSoft,
                disabledContentColor = RhapsodeColors.TextFaint,
            ),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text("Scan playlist", style = MaterialTheme.typography.titleMedium)
        }

        Spacer(Modifier.height(48.dp))

        TextButton(onClick = onUseLogin, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Log in with Spotify instead", color = RhapsodeColors.TextDim, style = MaterialTheme.typography.bodyMedium)
                Text("needs Premium", color = RhapsodeColors.TextFaint, style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

private val Color2E = androidx.compose.ui.graphics.Color(0xFF2E2E38)

@Composable
private fun Step(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(26.dp).background(RhapsodeColors.GoldSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", color = RhapsodeColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(text, color = RhapsodeColors.TextBody, style = MaterialTheme.typography.bodyMedium)
    }
}
