package com.mustafamclngn.rhapsode.ui.tracks

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import com.mustafamclngn.rhapsode.data.spotify.CoverArtReader

/**
 * Cover of a Spotify song or playlist. Shows [placeholder] until the picture has loaded, or for good if
 * there is none. Spotify's design rules: show covers uncropped with nothing on top, and link back to Spotify.
 */
@Composable
fun CoverArt(
    covers: CoverArtReader,
    spotifyUrl: String,
    name: String,
    size: Dp,
    corner: Dp,
    placeholder: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val cover by produceState(initialValue = covers.cached(spotifyUrl), spotifyUrl) {
        value = covers.find(spotifyUrl)
    }
    var loaded by remember(cover) { mutableStateOf(false) }

    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (!loaded) placeholder()
        if (cover != null) {
            AsyncImage(
                model = cover,
                contentDescription = "Cover of $name",
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(corner))
                    .clickable(enabled = loaded, onClickLabel = "Open in Spotify") {
                        try {
                            // Android hands it to the Spotify app if installed, else the browser
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(spotifyUrl)))
                        } catch (e: ActivityNotFoundException) {
                            // no app can open links
                        }
                    },
            )
        }
    }
}
