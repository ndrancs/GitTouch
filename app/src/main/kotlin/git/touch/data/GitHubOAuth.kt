package git.touch.data

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.Request
import java.io.IOException

class OAuthException(message: String) : Exception(message)

class DeviceAuthorization internal constructor(
    val userCode: String,
    val verificationUri: String,
    internal val deviceCode: String,
    internal val expiresAtElapsedRealtime: Long,
    internal val intervalSeconds: Int,
)

object GitHubOAuth {
    private const val DEVICE_CODE_URL = "https://github.com/login/device/code"
    private const val ACCESS_TOKEN_URL = "https://github.com/login/oauth/access_token"
    private const val GRANT_TYPE = "urn:ietf:params:oauth:grant-type:device_code"
    private const val SCOPES = "repo user gist notifications workflow delete_repo read:org"

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class OAuthResponse(
        @SerialName("device_code") val deviceCode: String? = null,
        @SerialName("user_code") val userCode: String? = null,
        @SerialName("verification_uri") val verificationUri: String? = null,
        @SerialName("expires_in") val expiresIn: Int? = null,
        val interval: Int? = null,
        @SerialName("access_token") val accessToken: String? = null,
        val error: String? = null,
        @SerialName("error_description") val errorDescription: String? = null,
    )

    suspend fun requestDeviceAuthorization(clientId: String): DeviceAuthorization {
        val response = postForm(
            DEVICE_CODE_URL,
            "client_id" to clientId,
            "scope" to SCOPES,
        )
        response.throwIfError()
        val deviceCode = response.deviceCode
            ?: throw OAuthException("GitHub did not return a device code")
        val userCode = response.userCode
            ?: throw OAuthException("GitHub did not return a user code")
        val verificationUri = response.verificationUri
            ?: throw OAuthException("GitHub did not return a verification URL")
        val expiresIn = response.expiresIn
            ?: throw OAuthException("GitHub did not return the code expiration time")
        if (expiresIn <= 0) throw OAuthException("GitHub returned an invalid code expiration time")

        return DeviceAuthorization(
            userCode = userCode,
            verificationUri = verificationUri,
            deviceCode = deviceCode,
            expiresAtElapsedRealtime = SystemClock.elapsedRealtime() + expiresIn * 1_000L,
            intervalSeconds = (response.interval ?: 5).coerceAtLeast(1),
        )
    }

    suspend fun awaitAccessToken(clientId: String, authorization: DeviceAuthorization): String {
        var intervalSeconds = authorization.intervalSeconds
        while (SystemClock.elapsedRealtime() < authorization.expiresAtElapsedRealtime) {
            delay(intervalSeconds * 1_000L)
            if (SystemClock.elapsedRealtime() >= authorization.expiresAtElapsedRealtime) break

            val response = try {
                postForm(
                    ACCESS_TOKEN_URL,
                    "client_id" to clientId,
                    "device_code" to authorization.deviceCode,
                    "grant_type" to GRANT_TYPE,
                )
            } catch (_: IOException) {
                intervalSeconds = (intervalSeconds + 5).coerceAtMost(30)
                continue
            }
            response.accessToken?.let { return it }

            when (response.error) {
                "authorization_pending" -> Unit
                "slow_down" -> intervalSeconds += 5
                "access_denied" -> throw OAuthException("Authorization was denied on GitHub")
                "expired_token" -> throw OAuthException("The sign-in code expired. Please try again")
                null -> throw OAuthException("GitHub did not return an access token")
                else -> throw OAuthException(response.errorDescription ?: response.error)
            }
        }
        throw OAuthException("The sign-in code expired. Please try again")
    }

    private suspend fun postForm(url: String, vararg fields: Pair<String, String>): OAuthResponse =
        withContext(Dispatchers.IO) {
            val form = FormBody.Builder().apply {
                fields.forEach { (name, value) -> add(name, value) }
            }.build()
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .post(form)
                .build()

            Api.client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val parsed = try {
                    json.decodeFromString<OAuthResponse>(body)
                } catch (e: Exception) {
                    throw OAuthException("GitHub returned an invalid sign-in response")
                }
                if (!response.isSuccessful && parsed.error == null) {
                    throw OAuthException("GitHub sign-in failed (HTTP ${response.code})")
                }
                parsed
            }
        }

    private fun OAuthResponse.throwIfError() {
        if (error != null) throw OAuthException(errorDescription ?: error)
    }
}
