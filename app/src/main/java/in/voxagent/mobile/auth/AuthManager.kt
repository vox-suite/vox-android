package `in`.voxagent.mobile.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import `in`.voxagent.mobile.BuildConfig
import `in`.voxagent.mobile.logging.RemoteLog
import `in`.voxagent.mobile.net.VoxHttp
import `in`.voxagent.mobile.usesCore
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

private const val TAG = "VoxAuth"

private val json = Json { ignoreUnknownKeys = true }

@Serializable private data class AuthExchangeRequest(val id_token: String)

@Serializable
private data class AuthExchangeResponse(
    val token: String,
    val user_id: String,
    val expires_at: String,
    val has_phone: Boolean = false,
)

data class UserProfile(
    val displayName: String? = null,
    val email: String? = null,
    val avatarUrl: String? = null,
)

private data class GoogleAuthResult(
    val idToken: String,
    val email: String?,
    val displayName: String?,
    val avatarUrl: String?,
)

sealed class AuthError(message: String, cause: Throwable? = null) : Exception(message, cause) {

    class NoCredential(cause: Throwable) :
        AuthError(
            "No Google account found. Please add a Google account in device Settings.",
            cause,
        )

    class UnexpectedCredentialType(type: String) : AuthError("Unexpected credential type: $type")

    class CredentialError(cause: Throwable) : AuthError(cause.message ?: "Credential error", cause)
}

class AuthManager(private val context: Context) {
    private val credentialManager = CredentialManager.create(context)
    private val sessionStore = SessionStore(context)

    fun currentToken(): String? = sessionStore.currentToken()

    fun userProfile(): UserProfile =
        UserProfile(
            displayName = sessionStore.getUserDisplayName(),
            email = sessionStore.getUserEmail(),
            avatarUrl = sessionStore.getUserAvatarUrl(),
        )

    suspend fun signIn(): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val profile = requestGoogleAuth() ?: error("No Google ID token returned")
                if (usesCore) {
                    val result =
                        session(
                            "id_token",
                            buildJsonObject {
                                put("provider", "google")
                                put("id_token", profile.idToken)
                            },
                        )
                    saveSession(result, profile)
                } else {
                    val body =
                        json.encodeToString(
                            AuthExchangeRequest.serializer(),
                            AuthExchangeRequest(profile.idToken),
                        )
                    val result =
                        json.decodeFromString<AuthExchangeResponse>(
                            VoxHttp.postJson("/v1/auth/exchange", body)
                        )
                    sessionStore.save(
                        result.token,
                        Instant.parse(result.expires_at),
                        profile.email,
                        profile.displayName,
                        profile.avatarUrl,
                        result.user_id,
                    )
                }
            }
        }

    private fun session(grant: String, body: JsonObject): JsonObject {
        val request =
            Request.Builder()
                .url(BuildConfig.VOX_SUPABASE_URL.trimEnd('/') + "/auth/v1/token?grant_type=$grant")
                .header("apikey", BuildConfig.VOX_SUPABASE_ANON_KEY)
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
        return VoxHttp.client.newCall(request).execute().use {
            check(it.isSuccessful) { "Account authentication failed" }
            json.parseToJsonElement(it.body.string()).jsonObject
        }
    }

    private fun saveSession(data: JsonObject, profile: GoogleAuthResult? = null) {
        val user = data.getValue("user").jsonObject.getValue("id").jsonPrimitive.content
        if (profile == null) check(user == sessionStore.getUserId())
        sessionStore.save(
            token = data.getValue("access_token").jsonPrimitive.content,
            expiresAt = Instant.ofEpochSecond(data.getValue("expires_at").jsonPrimitive.long),
            email = profile?.email,
            displayName = profile?.displayName,
            avatarUrl = profile?.avatarUrl,
            userId = user,
            refreshToken = data.getValue("refresh_token").jsonPrimitive.content,
        )
    }

    fun canRenew() = usesCore && sessionStore.refreshToken() != null

    fun untilRenewal() =
        (sessionStore.expiry() - System.currentTimeMillis() - 60_000L).coerceAtLeast(0L)

    suspend fun renew(): Boolean =
        withContext(Dispatchers.IO) {
            val refresh = sessionStore.refreshToken() ?: return@withContext false
            try {
                val response =
                    session("refresh_token", buildJsonObject { put("refresh_token", refresh) })
                if (sessionStore.refreshToken() != refresh) return@withContext false
                saveSession(response)
                true
            } catch (_: Exception) {
                false
            }
        }

    fun signOut() {
        `in`.voxagent.mobile.recordings.MeetingRecorder.stop(context)
        sessionStore.clear()
        `in`.voxagent.mobile.timeline.TimelinePersistence.clear(context.noBackupFilesDir)
    }

    private suspend fun requestGoogleAuth(): GoogleAuthResult? {
        val option =
            GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                .build()

        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        val result =
            try {
                credentialManager.getCredential(context, request)
            } catch (e: NoCredentialException) {

                RemoteLog.e(TAG, "requestGoogleAuth: no credential available: ${e.message}", e)
                throw AuthError.NoCredential(e)
            } catch (e: GetCredentialException) {
                RemoteLog.e(
                    TAG,
                    "requestGoogleAuth: getCredential failed: ${e::class.simpleName} - ${e.message}",
                    e,
                )
                throw AuthError.CredentialError(e)
            }
        val credential = result.credential
        if (
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleId = GoogleIdTokenCredential.createFrom(credential.data)
            val (jwtEmail, jwtDisplayName, jwtAvatarUrl) = parseJwtPayload(googleId.idToken)
            val email = googleId.id.takeIf { it.isNotBlank() } ?: jwtEmail
            val displayName = googleId.displayName?.takeIf { it.isNotBlank() } ?: jwtDisplayName
            val avatarUrl =
                googleId.profilePictureUri?.toString()?.takeIf { it.isNotBlank() } ?: jwtAvatarUrl
            return GoogleAuthResult(
                idToken = googleId.idToken,
                email = email,
                displayName = displayName,
                avatarUrl = avatarUrl,
            )
        }
        RemoteLog.e(TAG, "requestGoogleAuth: unexpected credential type: ${credential.type}")
        throw AuthError.UnexpectedCredentialType(credential.type)
    }

    suspend fun tryRefreshProfile(): UserProfile? =
        withContext(Dispatchers.IO) {
            runCatching {
                    val option =
                        GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(true)
                            .setAutoSelectEnabled(true)
                            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                            .build()

                    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

                    val result = credentialManager.getCredential(context, request)
                    val credential = result.credential
                    if (
                        credential is CustomCredential &&
                            credential.type ==
                                GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                    ) {
                        val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                        val (jwtEmail, jwtDisplayName, jwtAvatarUrl) =
                            parseJwtPayload(googleId.idToken)
                        val email = googleId.id.takeIf { it.isNotBlank() } ?: jwtEmail
                        val displayName =
                            googleId.displayName?.takeIf { it.isNotBlank() } ?: jwtDisplayName
                        val avatarUrl =
                            googleId.profilePictureUri?.toString()?.takeIf { it.isNotBlank() }
                                ?: jwtAvatarUrl

                        sessionStore.updateProfile(
                            email = email,
                            displayName = displayName,
                            avatarUrl = avatarUrl,
                        )
                        UserProfile(displayName = displayName, email = email, avatarUrl = avatarUrl)
                    } else null
                }
                .onFailure { e ->
                    RemoteLog.w(
                        TAG,
                        "tryRefreshProfile: failed: ${e::class.simpleName} - ${e.message}",
                        e,
                    )
                }
                .getOrNull()
        }

    private fun parseJwtPayload(jwt: String): Triple<String?, String?, String?> {
        return try {
            val parts = jwt.split(".")
            if (parts.size >= 2) {
                val decoded =
                    String(
                        android.util.Base64.decode(
                            parts[1],
                            android.util.Base64.URL_SAFE or
                                android.util.Base64.NO_PADDING or
                                android.util.Base64.NO_WRAP,
                        )
                    )
                val json = org.json.JSONObject(decoded)
                val email = json.optString("email").takeIf { it.isNotEmpty() }
                val name =
                    json.optString("name").takeIf { it.isNotEmpty() }
                        ?: json.optString("given_name").takeIf { it.isNotEmpty() }
                val picture =
                    json.optString("picture").takeIf { it.isNotEmpty() }
                        ?: json.optString("avatar_url").takeIf { it.isNotEmpty() }
                        ?: json.optString("picture_url").takeIf { it.isNotEmpty() }
                Triple(email, name, picture)
            } else {
                Triple(null, null, null)
            }
        } catch (_: Exception) {
            Triple(null, null, null)
        }
    }
}
