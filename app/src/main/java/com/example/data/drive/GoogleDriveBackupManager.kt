package com.example.data.drive

import android.accounts.Account
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

object GoogleDriveBackupManager {

    private const val TAG = "GoogleDriveBackup"
    const val BACKUP_FILE_NAME = "electricity_bill_backup.json"
    private const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
    private const val SCOPE_USERINFO_EMAIL = "https://www.googleapis.com/auth/userinfo.email"
    private const val SCOPE_OPENID = "openid"
    private const val SCOPE_PROFILE = "profile"

    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
    private const val USERINFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo"

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val MULTIPART_RELATED_TYPE = "multipart/related".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    sealed class GoogleAccountPickResult {
        data class Selected(val email: String?) : GoogleAccountPickResult()
        data object Cancelled : GoogleAccountPickResult()
        data class FallbackToAuthClient(val reason: String? = null) : GoogleAccountPickResult()
    }

    sealed class DriveAuthCheckResult {
        data class Authorized(val accessToken: String, val email: String?) : DriveAuthCheckResult()
        data class NeedsResolution(val intentSender: IntentSender) : DriveAuthCheckResult()
        data class Error(
            val message: String,
            val isDeveloperConfigError: Boolean = false
        ) : DriveAuthCheckResult()
    }

    data class DriveRemoteFileMeta(
        val fileId: String,
        val name: String,
        val modifiedTime: String?,
        val sizeBytes: Long?
    )

    data class DriveSyncUploadResult(
        val fileId: String,
        val modifiedTime: String?,
        val uploadedAtMillis: Long
    )

    class DriveApiException(
        message: String,
        val statusCode: Int = -1,
        val isAuthExpired: Boolean = false
    ) : IOException(message)

    private val requestedScopes = listOf(
        Scope(SCOPE_DRIVE_FILE),
        Scope(SCOPE_USERINFO_EMAIL),
        Scope(SCOPE_OPENID),
        Scope(SCOPE_PROFILE)
    )

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun signInWithGoogleAccount(
        activity: Activity,
        forceAccountPicker: Boolean = true
    ): GoogleAccountPickResult {
        val clientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.w(TAG, "default_web_client_id unavailable: ${e.message}")
            return GoogleAccountPickResult.FallbackToAuthClient("Missing web client ID")
        }
        if (clientId.isBlank()) {
            return GoogleAccountPickResult.FallbackToAuthClient("Blank web client ID")
        }

        val credentialManager = CredentialManager.create(activity)
        if (forceAccountPicker) {
            // Clear cached default account selection so the user can choose ANY Google account on the phone
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Exception) {
                // Non-fatal
            }
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val response = credentialManager.getCredential(activity, request)
            val cred = response.credential
            val isGoogleIdToken = cred is CustomCredential && (
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ||
                    cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
                )
            if (isGoogleIdToken) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val email = extractEmailFromGoogleCredential(googleCred)
                GoogleAccountPickResult.Selected(email)
            } else {
                GoogleAccountPickResult.FallbackToAuthClient("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            GoogleAccountPickResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Credential Manager Google credential found, falling back: ${e.message}", e)
            GoogleAccountPickResult.FallbackToAuthClient(e.localizedMessage)
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Credential Manager error, falling back to AuthorizationClient: ${e.message}", e)
            GoogleAccountPickResult.FallbackToAuthClient(e.localizedMessage)
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected Credential Manager error, falling back: ${e.message}", e)
            GoogleAccountPickResult.FallbackToAuthClient(e.localizedMessage)
        }
    }

    private fun extractEmailFromGoogleCredential(cred: GoogleIdTokenCredential): String? {
        val direct = cred.id.trim().takeIf { it.contains("@") }
        if (direct != null) return direct
        return try {
            val parts = cred.idToken.split(".")
            if (parts.size < 2) return null
            val payloadJson = String(Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
            JSONObject(payloadJson).optString("email", "").trim().takeIf { it.contains("@") }
        } catch (_: Exception) {
            null
        }
    }

    private fun authorizationClientFor(context: Context) =
        (context as? Activity)?.let { Identity.getAuthorizationClient(it) }
            ?: Identity.getAuthorizationClient(context)

    suspend fun checkOrRequestAuthorization(
        context: Context,
        targetAccountEmail: String? = null,
        fallbackEmail: String? = null
    ): DriveAuthCheckResult {
        val cleanTargetEmail = targetAccountEmail?.trim()?.takeIf { it.contains("@") }
        val requestBuilder = AuthorizationRequest.builder()
            .setRequestedScopes(requestedScopes)
        if (cleanTargetEmail != null) {
            requestBuilder.setAccount(Account(cleanTargetEmail, "com.google"))
        }
        val request = requestBuilder.build()

        val taskResult = suspendCancellableCoroutine<Result<com.google.android.gms.auth.api.identity.AuthorizationResult>> { cont ->
            authorizationClientFor(context)
                .authorize(request)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(Result.success(result))
                }
                .addOnFailureListener { ex ->
                    if (cont.isActive) cont.resume(Result.failure(ex))
                }
        }

        val authResult = taskResult.getOrElse { error ->
            return mapAuthException(error)
        }

        if (authResult.hasResolution()) {
            val intentSender = authResult.pendingIntent?.intentSender
            if (intentSender != null) {
                return DriveAuthCheckResult.NeedsResolution(intentSender)
            }
        }

        val token = authResult.accessToken
        if (token.isNullOrBlank()) {
            return DriveAuthCheckResult.Error("Unable to obtain Google Drive access token.")
        }

        val email = fetchUserEmail(token) ?: cleanTargetEmail ?: fallbackEmail
        return DriveAuthCheckResult.Authorized(token, email)
    }

    suspend fun parseAuthorizationResultFromIntent(
        context: Context,
        data: Intent?,
        fallbackEmail: String? = null
    ): DriveAuthCheckResult {
        return try {
            val authResult = authorizationClientFor(context)
                .getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            if (token.isNullOrBlank()) {
                DriveAuthCheckResult.Error("Authorization canceled or token missing.")
            } else {
                val email = fetchUserEmail(token) ?: fallbackEmail
                DriveAuthCheckResult.Authorized(token, email)
            }
        } catch (ex: Exception) {
            mapAuthException(ex)
        }
    }

    private fun mapAuthException(error: Throwable): DriveAuthCheckResult.Error {
        val statusCode = (error as? ApiException)?.statusCode ?: -1
        val isConfigError = statusCode == CommonStatusCodes.DEVELOPER_ERROR ||
            statusCode == 16 || // API_NOT_CONNECTED / Play Services error
            statusCode == CommonStatusCodes.SIGN_IN_REQUIRED
        val friendly = when (statusCode) {
            CommonStatusCodes.DEVELOPER_ERROR ->
                "OAuth client configuration for this app package is not linked yet (Error 10)."
            CommonStatusCodes.CANCELED ->
                "Google Drive sign-in was canceled."
            CommonStatusCodes.NETWORK_ERROR ->
                "Network error while connecting to Google Drive."
            CommonStatusCodes.SIGN_IN_REQUIRED ->
                "Please sign into a Google account on this device first."
            else -> error.localizedMessage ?: "Google Drive authorization failed ($statusCode)."
        }
        return DriveAuthCheckResult.Error(friendly, isDeveloperConfigError = isConfigError)
    }

    suspend fun signOutDrive(context: Context) {
        try {
            CredentialManager.create(context)
                .clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Safe best-effort clear of cached credential selection
        }
    }

    suspend fun fetchUserEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(USERINFO_URL)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@withContext null
                JSONObject(body).optString("email", "").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun findSingleBackupFile(accessToken: String): DriveRemoteFileMeta? = withContext(Dispatchers.IO) {
        val rawQuery = "name = '$BACKUP_FILE_NAME' and trashed = false"
        val encodedQ = URLEncoder.encode(rawQuery, "UTF-8")
        val url = "$DRIVE_FILES_URL?q=$encodedQ&spaces=drive&fields=files(id,name,modifiedTime,size)&orderBy=modifiedTime%20desc&pageSize=1"

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw DriveApiException(
                    message = parseDriveErrorMessage(body, response.code),
                    statusCode = response.code,
                    isAuthExpired = response.code == 401
                )
            }
            parseFileListFirst(body)
        }
    }

    private suspend fun fetchFileMetaById(accessToken: String, fileId: String): DriveRemoteFileMeta? =
        withContext(Dispatchers.IO) {
            val url = "$DRIVE_FILES_URL/$fileId?fields=id,name,modifiedTime,size,trashed"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code == 404) return@withContext null
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw DriveApiException(
                        message = parseDriveErrorMessage(body, response.code),
                        statusCode = response.code,
                        isAuthExpired = response.code == 401
                    )
                }
                val json = JSONObject(body)
                if (json.optBoolean("trashed", false)) return@withContext null
                DriveRemoteFileMeta(
                    fileId = json.optString("id"),
                    name = json.optString("name", BACKUP_FILE_NAME),
                    modifiedTime = json.optString("modifiedTime", "").takeIf { it.isNotBlank() },
                    sizeBytes = json.optString("size", "").toLongOrNull()
                )
            }
        }

    suspend fun uploadOrUpdateSingleBackup(
        accessToken: String,
        existingFileId: String?,
        jsonContent: String
    ): DriveSyncUploadResult = withContext(Dispatchers.IO) {
        var targetId = existingFileId?.takeIf { it.isNotBlank() }
        if (targetId == null) {
            targetId = findSingleBackupFile(accessToken)?.fileId
        }

        if (targetId != null) {
            try {
                return@withContext executeMultipartUpload(
                    accessToken = accessToken,
                    targetFileId = targetId,
                    jsonContent = jsonContent
                )
            } catch (e: DriveApiException) {
                if (e.statusCode != 404) throw e
                // Cached file ID was removed externally; look up by name or create a new single file
                val lookup = findSingleBackupFile(accessToken)
                return@withContext executeMultipartUpload(
                    accessToken = accessToken,
                    targetFileId = lookup?.fileId,
                    jsonContent = jsonContent
                )
            }
        } else {
            return@withContext executeMultipartUpload(
                accessToken = accessToken,
                targetFileId = null,
                jsonContent = jsonContent
            )
        }
    }

    private fun executeMultipartUpload(
        accessToken: String,
        targetFileId: String?,
        jsonContent: String
    ): DriveSyncUploadResult {
        val isUpdate = !targetFileId.isNullOrBlank()
        val metadataJson = buildBackupMetadataJson(isUpdate)
        val multipartBody = buildMultipartRelatedBody(metadataJson, jsonContent)

        val url = if (isUpdate) {
            "$DRIVE_UPLOAD_URL/$targetFileId?uploadType=multipart&fields=id,name,modifiedTime"
        } else {
            "$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id,name,modifiedTime"
        }

        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")

        val request = if (isUpdate) {
            builder.patch(multipartBody).build()
        } else {
            builder.post(multipartBody).build()
        }

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw DriveApiException(
                    message = parseDriveErrorMessage(body, response.code),
                    statusCode = response.code,
                    isAuthExpired = response.code == 401
                )
            }
            val obj = JSONObject(body)
            val id = obj.optString("id", targetFileId.orEmpty())
            val modifiedTime = obj.optString("modifiedTime", "").takeIf { it.isNotBlank() }
            return DriveSyncUploadResult(
                fileId = id,
                modifiedTime = modifiedTime,
                uploadedAtMillis = System.currentTimeMillis()
            )
        }
    }

    suspend fun downloadBackupFile(
        accessToken: String,
        cachedFileId: String?
    ): Pair<DriveRemoteFileMeta, String>? = withContext(Dispatchers.IO) {
        val resolvedMeta = (cachedFileId?.takeIf { it.isNotBlank() }?.let { fetchFileMetaById(accessToken, it) }
            ?: findSingleBackupFile(accessToken))
            ?: return@withContext null

        val downloadUrl = "$DRIVE_FILES_URL/${resolvedMeta.fileId}?alt=media"
        val request = Request.Builder()
            .url(downloadUrl)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 404) return@withContext null
            if (!response.isSuccessful) {
                throw DriveApiException(
                    message = parseDriveErrorMessage(body, response.code),
                    statusCode = response.code,
                    isAuthExpired = response.code == 401
                )
            }
            Pair(resolvedMeta, body)
        }
    }

    internal fun buildBackupMetadataJson(isUpdate: Boolean): String {
        return JSONObject().apply {
            put("name", BACKUP_FILE_NAME)
            if (!isUpdate) {
                put("mimeType", "application/json")
            }
            put("description", "Electricity Bill Ledger auto-updating cloud backup")
        }.toString()
    }

    internal fun buildMultipartRelatedBody(metadataJson: String, contentJson: String): MultipartBody {
        return MultipartBody.Builder()
            .setType(MULTIPART_RELATED_TYPE)
            .addPart(metadataJson.toRequestBody(JSON_MEDIA_TYPE))
            .addPart(contentJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    internal fun parseFileListFirst(rawJson: String): DriveRemoteFileMeta? {
        if (rawJson.isBlank()) return null
        val root = JSONObject(rawJson)
        val files = root.optJSONArray("files") ?: return null
        if (files.length() == 0) return null
        val first = files.optJSONObject(0) ?: return null
        val id = first.optString("id", "").trim()
        if (id.isEmpty()) return null
        return DriveRemoteFileMeta(
            fileId = id,
            name = first.optString("name", BACKUP_FILE_NAME),
            modifiedTime = first.optString("modifiedTime", "").takeIf { it.isNotBlank() },
            sizeBytes = first.optString("size", "").toLongOrNull()
        )
    }

    internal fun parseDriveErrorMessage(rawBody: String, statusCode: Int): String {
        return try {
            val errObj = JSONObject(rawBody).optJSONObject("error")
            val msg = errObj?.optString("message", "").orEmpty()
            if (msg.isNotBlank()) "Drive API ($statusCode): $msg" else "Drive API error ($statusCode)"
        } catch (_: Exception) {
            "Drive API error ($statusCode)"
        }
    }
}
