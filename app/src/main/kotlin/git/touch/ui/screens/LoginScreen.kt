package git.touch.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import git.touch.BuildConfig
import git.touch.R
import git.touch.data.Api
import git.touch.data.DeviceAuthorization
import git.touch.data.GitHubOAuth
import git.touch.data.OAuthException
import git.touch.data.Session
import git.touch.data.errMsg
import git.touch.ui.Routes
import git.touch.util.copyText
import git.touch.util.openUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.IOException

private const val NEW_TOKEN_URL =
    "https://github.com/settings/tokens/new?scopes=repo,user,gist,notifications,workflow,delete_repo,read:org&description=GitTouch"

@Composable
fun LoginScreen(nav: NavController) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var oauthBusy by remember { mutableStateOf(false) }
    var tokenError by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var authorization by remember { mutableStateOf<DeviceAuthorization?>(null) }
    var pendingOAuthToken by remember { mutableStateOf<String?>(null) }
    var oauthJob by remember { mutableStateOf<Job?>(null) }

    fun doLogin() {
        val t = token.trim()
        if (t.isEmpty() || busy) return
        busy = true
        tokenError = false
        error = null
        scope.launch {
            try {
                val user = Api.validate(t)
                Session.login(t, user)
                nav.navigate(Routes.HOME) { popUpTo(Routes.LOGIN) { inclusive = true } }
            } catch (e: Exception) {
                tokenError = true
                error = if (e is git.touch.data.ApiException && e.code == 401) "Invalid token" else errMsg(e)
            }
            busy = false
        }
    }

    fun startOAuthFlow(existingAuthorization: DeviceAuthorization? = null) {
        if (busy || BuildConfig.GITHUB_OAUTH_CLIENT_ID.isBlank()) return
        busy = true
        oauthBusy = true
        tokenError = false
        error = null
        if (existingAuthorization == null) {
            authorization = null
            pendingOAuthToken = null
        }
        oauthJob = scope.launch {
            try {
                val clientId = BuildConfig.GITHUB_OAUTH_CLIENT_ID
                val deviceAuthorization = existingAuthorization
                    ?: GitHubOAuth.requestDeviceAuthorization(clientId).also {
                        authorization = it
                        ctx.openUrl(it.verificationUri)
                    }

                val accessToken = pendingOAuthToken
                    ?: GitHubOAuth.awaitAccessToken(clientId, deviceAuthorization).also {
                        pendingOAuthToken = it
                    }
                val user = Api.validate(accessToken)
                Session.login(accessToken, user)
                pendingOAuthToken = null
                nav.navigate(Routes.HOME) { popUpTo(Routes.LOGIN) { inclusive = true } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                error = "Connection problem. Check your internet connection, then retry with the same code."
            } catch (e: OAuthException) {
                error = e.message
                if (e.message?.contains("expired", ignoreCase = true) == true ||
                    e.message?.contains("denied", ignoreCase = true) == true
                ) {
                    authorization = null
                    pendingOAuthToken = null
                }
            } catch (e: Exception) {
                error = errMsg(e)
                if (e is git.touch.data.ApiException && e.code == 401) {
                    authorization = null
                    pendingOAuthToken = null
                }
            } finally {
                busy = false
                oauthBusy = false
                oauthJob = null
            }
        }
    }

    fun doOAuthLogin() = startOAuthFlow()

    fun cancelOAuthLogin() {
        oauthJob?.cancel()
        oauthJob = null
        authorization = null
        pendingOAuthToken = null
        busy = false
        oauthBusy = false
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painterResource(R.drawable.ic_logo),
                contentDescription = "GitTouch",
                modifier = Modifier.size(104.dp).clip(RoundedCornerShape(26.dp)),
            )
            Spacer(Modifier.height(20.dp))
            Text("GitTouch", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "A full-featured GitHub client with no limits",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = { doOAuthLogin() },
                enabled = !busy && BuildConfig.GITHUB_OAUTH_CLIENT_ID.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (oauthBusy && authorization == null) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Continue with GitHub")
                }
            }
            if (BuildConfig.GITHUB_OAUTH_CLIENT_ID.isBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "GitHub sign-in is not configured for this build.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            authorization?.let { device ->
                Spacer(Modifier.height(16.dp))
                Text(
                    "Enter this code on GitHub",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(device.userCode, style = MaterialTheme.typography.headlineMedium)
                OutlinedButton(
                    onClick = { ctx.openUrl(device.verificationUri) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Open GitHub") }
                TextButton(onClick = { ctx.copyText("GitHub sign-in code", device.userCode) }) {
                    Text("Copy code")
                }
                if (busy) {
                    Text(
                        "Waiting for authorization…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { cancelOAuthLogin() }) { Text("Cancel") }
                } else {
                    OutlinedButton(
                        onClick = { startOAuthFlow(device) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { Text("Retry with this code") }
                }
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Text("Or sign in with a Personal Access Token", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = token,
                onValueChange = {
                    token = it
                    tokenError = false
                },
                label = { Text("Personal Access Token") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
                    }
                },
                isError = tokenError,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { doLogin() },
                enabled = token.isNotBlank() && !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (busy && !oauthBusy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Sign in with token")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { ctx.openUrl(NEW_TOKEN_URL) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Create a token on GitHub") }
            Spacer(Modifier.height(12.dp))
            Text(
                "Credentials are stored encrypted on this device (Android Keystore).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
