package com.mustafamclngn.rhapsode.data.spotify

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mustafamclngn.rhapsode.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

private val Context.authStore by preferencesDataStore(name = "spotify_auth")
private val AUTH_STATE = stringPreferencesKey("auth_state_json")

/**
 * Authorization Code + PKCE via AppAuth (Custom Tab, no client secret in the app).
 * AppAuth generates the code_verifier/challenge and handles token refresh.
 *
 * Spotify refresh tokens expire 6 months after the user authorized; a refresh then
 * fails with invalid_grant. We clear state and the UI sends the user back to login.
 *
 * TODO(security): encrypt the AuthState JSON at rest (Tink + Android Keystore).
 * androidx.security EncryptedSharedPreferences is deprecated, so don't start on it.
 */
@Singleton
class SpotifyAuthManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val serviceConfig = AuthorizationServiceConfiguration(
        Uri.parse("https://accounts.spotify.com/authorize"),
        Uri.parse("https://accounts.spotify.com/api/token"),
    )
    private val service by lazy { AuthorizationService(context) }
    private val mutex = Mutex()
    private var cached: AuthState? = null

    private val scopes = listOf("playlist-read-private", "playlist-read-collaborative")

    fun authorizationIntent(): Intent {
        val request = AuthorizationRequest.Builder(
            serviceConfig,
            BuildConfig.SPOTIFY_CLIENT_ID,
            ResponseTypeValues.CODE,
            Uri.parse(BuildConfig.SPOTIFY_REDIRECT_URI),
        ).setScopes(scopes).build() // PKCE S256 is added by default
        return service.getAuthorizationRequestIntent(request)
    }

    /** Call with the result Intent from the auth Custom Tab. */
    suspend fun handleAuthorizationResult(data: Intent?): Result<Unit> = runCatching {
        requireNotNull(data) { "Login cancelled" }
        AuthorizationException.fromIntent(data)?.let { throw it }
        val response = requireNotNull(AuthorizationResponse.fromIntent(data)) { "No auth response" }
        val state = AuthState(response, null)

        val tokenResponse = suspendCancellableCoroutine { cont ->
            service.performTokenRequest(response.createTokenExchangeRequest()) { tr, ex ->
                cont.resume(tr to ex)
            }
        }
        tokenResponse.second?.let { throw it }
        state.update(tokenResponse.first, null)
        save(state)
    }

    suspend fun isAuthorized(): Boolean = load()?.isAuthorized == true

    /** Returns a valid access token (refreshing if needed) or null if the user must log in again. */
    suspend fun freshAccessToken(): String? = mutex.withLock {
        val state = load() ?: return null
        val (token, error) = suspendCancellableCoroutine { cont ->
            state.performActionWithFreshTokens(service) { access, _, ex -> cont.resume(access to ex) }
        }
        if (error != null) {
            if (error.code == AuthorizationException.TokenRequestErrors.INVALID_GRANT.code) clear()
            return null // never retry a failed refresh in a loop
        }
        save(state) // persist rotated refresh token
        token
    }

    suspend fun clear() {
        cached = null
        context.authStore.edit { it.remove(AUTH_STATE) }
    }

    private suspend fun load(): AuthState? = cached ?: context.authStore.data.first()[AUTH_STATE]
        ?.let { runCatching { AuthState.jsonDeserialize(it) }.getOrNull() }
        ?.also { cached = it }

    private suspend fun save(state: AuthState) {
        cached = state
        context.authStore.edit { it[AUTH_STATE] = state.jsonSerializeString() }
    }
}
