package com.mustafamclngn.rhapsode

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mustafamclngn.rhapsode.ui.login.LoginScreen
import com.mustafamclngn.rhapsode.ui.paste.PasteLinkScreen
import com.mustafamclngn.rhapsode.ui.playlists.PlaylistsScreen
import com.mustafamclngn.rhapsode.ui.theme.RhapsodeTheme
import com.mustafamclngn.rhapsode.ui.tracks.TrackMatchScreen
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen() // must come before super.onCreate
        super.onCreate(savedInstanceState)
        // The app is always dark, so always use light status and navigation bar icons
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            RhapsodeTheme { Surface(color = MaterialTheme.colorScheme.background) { AppNav() } }
        }
    }
}

@Composable
private fun AppNav() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "paste") {
        composable("paste") {
            PasteLinkScreen(
                onScan = { encoded -> nav.navigate("public?link=$encoded") },
                onUseLogin = { nav.navigate("login") },
            )
        }
        composable(
            "public?link={link}",
            arguments = listOf(navArgument("link") { type = NavType.StringType; defaultValue = "" }),
        ) {
            TrackMatchScreen(onBack = { nav.popBackStack() })
        }
        composable("login") {
            LoginScreen(onLoggedIn = {
                nav.navigate("playlists") { popUpTo("login") { inclusive = true } }
            })
        }
        composable("playlists") {
            PlaylistsScreen(
                onOpen = { p -> nav.navigate("playlist/${p.id}?name=${Uri.encode(p.name)}") },
                onSessionExpired = { nav.navigate("login") { popUpTo(0) } },
            )
        }
        composable(
            "playlist/{id}?name={name}",
            arguments = listOf(
                navArgument("id") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType; defaultValue = "" },
            ),
        ) {
            TrackMatchScreen(onBack = { nav.popBackStack() })
        }
    }
}
