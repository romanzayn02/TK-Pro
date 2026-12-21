package com.example.data

import android.accounts.Account
import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.util.Base64
import com.example.ui.LocalizationProvider
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

sealed class GoogleDocsAuthOutcome {
    data class Authorized(val accessToken: String) : GoogleDocsAuthOutcome()
    data class NeedsResolution(val intentSender: IntentSender) : GoogleDocsAuthOutcome()
    data class NeedsSignInIntent(val signInIntent: Intent) : GoogleDocsAuthOutcome()
    data class Error(val message: String) : GoogleDocsAuthOutcome()
}

data class GoogleDocsSyncResult(
    val documentId: String,
    val documentUrl: String,
    val syncedAtMillis: Long,
    val customerCount: Int,
    val transactionCount: Int,
    val revisionId: String = ""
)

data class GoogleDocMetadata(
    val documentId: String,
    val title: String,
    val revisionId: String,
    val modifiedTimeMillis: Long? = null
)

data class DiscoveredCloudBackup(
    val id: String,
    val isSpreadsheet: Boolean,
    val jsonPayload: String
)

class HttpStatusException(val code: Int, message: String) : IllegalStateException(message)

/**
 * Handles Google OAuth2 authorization (`documents`, `spreadsheets`, & `drive.file` scopes) via
 * Android AccountManager + GoogleAuthUtil + Play Services Identity AuthorizationClient, and performs
 * live two-way sync and auto-discovery restore with Google Docs and Google Sheets.
 */
object GoogleDocsSyncService {

    private const val SCOPE_DOCS = "https://www.googleapis.com/auth/documents"
    private const val SCOPE_SPREADSHEETS = "https://www.googleapis.com/auth/spreadsheets"
    private const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
    private const val OAUTH_SCOPE_STRING = "oauth2:$SCOPE_DOCS $SCOPE_SPREADSHEETS $SCOPE_DRIVE_FILE"

    const val SYNC_START_MARKER = "===TKPRO_SYNC_JSON_START==="
    const val SYNC_END_MARKER = "===TKPRO_SYNC_JSON_END==="
    const val SYNC_B64_START_MARKER = "===TKPRO_SYNC_B64_START==="
    const val SYNC_B64_END_MARKER = "===TKPRO_SYNC_B64_END==="
    const val LEGACY_SYNC_START_MARKER = "===TALLYKHATA_SYNC_JSON_START==="
    const val LEGACY_SYNC_END_MARKER = "===TALLYKHATA_SYNC_JSON_END==="
    const val SHEET_SYNC_ROW_MARKER = "===TALLYKHATA_SHEET_SYNC_JSON==="
    const val SHEET_SYNC_B64_CHUNK_MARKER = "===TKPRO_SHEET_SYNC_B64_CHUNK==="

    private const val SHEETS_CHUNK_SIZE = 40_000
    private const val MAX_FALLBACK_DISCOVERY_CANDIDATES = 5

    private const val AUTH_PREFS_NAME = "tkpro_google_auth_prefs"
    private const val KEY_SIGNED_IN_EMAIL = "signed_in_google_email"
    private const val KEY_SIGNED_IN_PHOTO_URL = "signed_in_google_photo_url"

    private val DRIVE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{10,128}$")

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private sealed interface RemoteFileCheck {
        data class Found(val endIndex: Int = 1, val revisionId: String = "") : RemoteFileCheck
        data object NotFound : RemoteFileCheck
        data class Failed(val code: Int, val message: String) : RemoteFileCheck
    }

    private suspend fun executeOnce(request: Request): Response = suspendCancellableCoroutine { cont ->
        val call = httpClient.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) {
                    cont.resume(response)
                } else {
                    response.close()
                }
            }
        })
    }

    private suspend fun executeWithBackoff(request: Request, maxRetries: Int = 2): Response {
        var attempt = 0
        var backoffMs = 600L
        while (true) {
            val response = executeOnce(request)
            if ((response.code == 429 || response.code == 503) && attempt < maxRetries) {
                response.close()
                delay(backoffMs)
                attempt++
                backoffMs *= 2L
                continue
            }
            return response
        }
    }

    private fun summarizeApiError(action: String, code: Int, errBody: String): String {
        val reason = try {
            val obj = JSONObject(errBody)
            val errObj = obj.optJSONObject("error")
            errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("error_description").takeIf { it.isNotBlank() }
                ?: obj.optString("error").takeIf { it.isNotBlank() }
                ?: ""
        } catch (_: Exception) {
            ""
        }.take(160)
        return if (reason.isNotBlank()) "$action ($code): $reason" else "$action ($code)"
    }

    private fun buildAuthRequest(account: Account? = null): AuthorizationRequest {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(
                listOf(
                    Scope(SCOPE_DOCS),
                    Scope(SCOPE_SPREADSHEETS),
                    Scope(SCOPE_DRIVE_FILE)
                )
            )
        if (account != null) {
            builder.setAccount(account)
        }
        return builder.build()
    }

    private fun saveSignedInEmail(context: Context, email: String?) {
        val prefs = context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
        if (email.isNullOrBlank()) {
            prefs.edit().remove(KEY_SIGNED_IN_EMAIL).apply()
        } else {
            prefs.edit().putString(KEY_SIGNED_IN_EMAIL, email.trim()).apply()
        }
    }

    fun saveSignedInPhotoUrl(context: Context, photoUrl: String?) {
        val prefs = context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
        val clean = photoUrl?.trim().orEmpty()
        if (clean.isEmpty() || !clean.startsWith("https://", ignoreCase = true)) {
            prefs.edit().remove(KEY_SIGNED_IN_PHOTO_URL).apply()
        } else {
            prefs.edit().putString(KEY_SIGNED_IN_PHOTO_URL, clean).apply()
        }
    }

    @Suppress("DEPRECATION")
    fun getSignedInPhotoUrl(context: Context): String? {
        val prefs = context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_SIGNED_IN_PHOTO_URL, null)?.trim()
        if (!saved.isNullOrEmpty() && saved.startsWith("https://", ignoreCase = true)) {
            return saved
        }
        val gsoPhoto = GoogleSignIn.getLastSignedInAccount(context)?.photoUrl?.toString()?.trim()
        if (!gsoPhoto.isNullOrEmpty() && gsoPhoto.startsWith("https://", ignoreCase = true)) {
            saveSignedInPhotoUrl(context, gsoPhoto)
            return gsoPhoto
        }
        return null
    }

    suspend fun clearCachedToken(context: Context, token: String) = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext
        try {
            GoogleAuthUtil.clearToken(context.applicationContext, token)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
    }

    /**
     * Fetches the user's Google Account profile picture URL using the authorized Drive API v3 `about` endpoint
     * or GoogleSignInAccount fallback.
     */
    @Suppress("DEPRECATION")
    suspend fun fetchAndSaveGoogleProfilePhoto(context: Context, accessToken: String): String? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/about?fields=user(displayName,emailAddress,photoLink)")
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            executeWithBackoff(req, maxRetries = 1).use { resp ->
                if (resp.isSuccessful) {
                    val bodyStr = resp.body?.string().orEmpty()
                    val userObj = JSONObject(bodyStr).optJSONObject("user")
                    val email = userObj?.optString("emailAddress")?.trim()
                    if (!email.isNullOrEmpty()) {
                        saveSignedInEmail(context, email)
                    }
                    val rawPhoto = userObj?.optString("photoLink")?.trim()
                    if (!rawPhoto.isNullOrEmpty()) {
                        val normalizedPhoto = if (rawPhoto.startsWith("//")) "https:$rawPhoto" else rawPhoto
                        if (normalizedPhoto.startsWith("https://", ignoreCase = true)) {
                            saveSignedInPhotoUrl(context, normalizedPhoto)
                            return@withContext normalizedPhoto
                        }
                    }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }

        val fallback = GoogleSignIn.getLastSignedInAccount(context)?.photoUrl?.toString()?.trim()
        if (!fallback.isNullOrEmpty() && fallback.startsWith("https://", ignoreCase = true)) {
            saveSignedInPhotoUrl(context, fallback)
            return@withContext fallback
        }
        return@withContext getSignedInPhotoUrl(context)
    }

    @Suppress("DEPRECATION")
    fun getSignedInEmail(context: Context): String? {
        val prefs = context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_SIGNED_IN_EMAIL, null)?.trim()
        if (!saved.isNullOrEmpty()) {
            return saved
        }
        val gsoEmail = GoogleSignIn.getLastSignedInAccount(context)?.email?.trim()
        if (!gsoEmail.isNullOrEmpty()) {
            saveSignedInEmail(context, gsoEmail)
            return gsoEmail
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun getSavedGoogleAccount(context: Context): Account? {
        val savedEmail = getSignedInEmail(context)
        if (!savedEmail.isNullOrBlank()) {
            return Account(savedEmail, "com.google")
        }
        val lastAccount = GoogleSignIn.getLastSignedInAccount(context)?.account
        if (lastAccount != null && !lastAccount.name.isNullOrBlank()) {
            saveSignedInEmail(context, lastAccount.name)
            return lastAccount
        }
        return null
    }

    /**
     * Uses Android's native system Google Account Picker (`AccountManager.newChooseAccountIntent`)
     * so account selection never fails with `GoogleSignIn` ApiException code 10.
     */
    @Suppress("DEPRECATION")
    fun buildGoogleSignInIntent(context: Context): Intent {
        return try {
            AccountManager.newChooseAccountIntent(
                null,
                null,
                arrayOf("com.google"),
                null,
                null,
                null,
                null
            )
        } catch (_: Exception) {
            val gsoBuilder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
            GoogleSignIn.getClient(context, gsoBuilder.build()).signInIntent
        }
    }

    @Suppress("DEPRECATION")
    suspend fun signOutAndBuildSignInIntent(context: Context): Intent = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val oldAccount = getSavedGoogleAccount(appContext)
        if (oldAccount != null) {
            try {
                val cached = GoogleAuthUtil.getToken(appContext, oldAccount, OAUTH_SCOPE_STRING)
                if (!cached.isNullOrBlank()) {
                    GoogleAuthUtil.clearToken(appContext, cached)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
        saveSignedInEmail(appContext, null)
        saveSignedInPhotoUrl(appContext, null)
        try {
            val gsoBuilder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
            val client = GoogleSignIn.getClient(appContext, gsoBuilder.build())
            suspendCancellableCoroutine<Unit> { cont ->
                client.signOut()
                    .addOnCompleteListener {
                        if (cont.isActive) cont.resume(Unit)
                    }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
        buildGoogleSignInIntent(appContext)
    }

    private suspend fun requestTokenForAccount(
        context: Context,
        account: Account
    ): GoogleDocsAuthOutcome = withContext(Dispatchers.IO) {
        saveSignedInEmail(context, account.name)

        // 1. Primary path: GoogleAuthUtil with explicit selected Account
        try {
            val token = GoogleAuthUtil.getToken(context, account, OAUTH_SCOPE_STRING)
            if (!token.isNullOrBlank()) {
                return@withContext GoogleDocsAuthOutcome.Authorized(token)
            }
        } catch (recoverable: UserRecoverableAuthException) {
            val recoverIntent = recoverable.intent
            if (recoverIntent != null) {
                return@withContext GoogleDocsAuthOutcome.NeedsSignInIntent(recoverIntent)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Fall through to GIS AuthorizationClient
        }

        // 2. Fallback path: Play Services Identity AuthorizationClient
        return@withContext try {
            val client: AuthorizationClient = Identity.getAuthorizationClient(context)
            val result = awaitAuthorization(client, buildAuthRequest(account))
            if (result.hasResolution()) {
                val pendingIntent = result.pendingIntent
                if (pendingIntent != null) {
                    GoogleDocsAuthOutcome.NeedsResolution(pendingIntent.intentSender)
                } else {
                    GoogleDocsAuthOutcome.Error("Google Cloud permission consent required.")
                }
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    GoogleDocsAuthOutcome.Authorized(token)
                } else {
                    GoogleDocsAuthOutcome.Error("Could not obtain Google Cloud access token.")
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            GoogleDocsAuthOutcome.Error(
                e.localizedMessage ?: "Google Cloud authorization failed."
            )
        }
    }

    suspend fun authorizeGoogleDocs(context: Context): GoogleDocsAuthOutcome = withContext(Dispatchers.IO) {
        val savedAccount = getSavedGoogleAccount(context)
        if (savedAccount != null) {
            return@withContext requestTokenForAccount(context, savedAccount)
        }

        try {
            val client: AuthorizationClient = Identity.getAuthorizationClient(context)
            val result = awaitAuthorization(client, buildAuthRequest(null))
            if (!result.hasResolution() && !result.accessToken.isNullOrBlank()) {
                return@withContext GoogleDocsAuthOutcome.Authorized(result.accessToken!!)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }

        return@withContext GoogleDocsAuthOutcome.NeedsSignInIntent(buildGoogleSignInIntent(context))
    }

    suspend fun extractTokenFromResolution(
        context: Context,
        data: Intent?
    ): GoogleDocsAuthOutcome = withContext(Dispatchers.IO) {
        val client = Identity.getAuthorizationClient(context)
        if (data != null) {
            try {
                val result = client.getAuthorizationResultFromIntent(data)
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    return@withContext GoogleDocsAuthOutcome.Authorized(token)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }

        val savedAccount = getSavedGoogleAccount(context)
        if (savedAccount != null) {
            try {
                val token = GoogleAuthUtil.getToken(context, savedAccount, OAUTH_SCOPE_STRING)
                if (!token.isNullOrBlank()) {
                    return@withContext GoogleDocsAuthOutcome.Authorized(token)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }

        try {
            val checkResult = awaitAuthorization(client, buildAuthRequest(savedAccount))
            if (!checkResult.hasResolution() && !checkResult.accessToken.isNullOrBlank()) {
                return@withContext GoogleDocsAuthOutcome.Authorized(checkResult.accessToken!!)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }

        return@withContext GoogleDocsAuthOutcome.NeedsSignInIntent(buildGoogleSignInIntent(context))
    }

    @Suppress("DEPRECATION")
    suspend fun extractTokenFromGoogleSignInIntent(
        context: Context,
        data: Intent?,
        resultCode: Int = Activity.RESULT_OK
    ): GoogleDocsAuthOutcome = withContext(Dispatchers.IO) {
        if (resultCode != Activity.RESULT_OK && data == null) {
            return@withContext GoogleDocsAuthOutcome.Error(
                "Google Sign-In was cancelled."
            )
        }

        if (resultCode == Activity.RESULT_OK && data?.extras?.containsKey("authtoken") == true) {
            val directToken = data.getStringExtra("authtoken")?.trim()
            val chosenEmail = data.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!chosenEmail.isNullOrBlank()) {
                saveSignedInEmail(context, chosenEmail)
            }
            if (!directToken.isNullOrEmpty() && !directToken.any { it.isWhitespace() }) {
                return@withContext GoogleDocsAuthOutcome.Authorized(directToken)
            }
        }

        val pickedAccountName = data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim()
        if (!pickedAccountName.isNullOrEmpty()) {
            val pickedAccountType = data.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE)
                ?.takeIf { it.isNotBlank() } ?: "com.google"
            saveSignedInEmail(context, pickedAccountName)
            val account = Account(pickedAccountName, pickedAccountType)
            return@withContext requestTokenForAccount(context, account)
        }

        val existingAccount = getSavedGoogleAccount(context)
        val signInAccount: Account? = if (data != null) {
            try {
                val task = GoogleSignIn.getSignedInAccountFromIntent(data)
                val gAccount = task.getResult(ApiException::class.java)
                gAccount?.account?.also { acc ->
                    if (!acc.name.isNullOrBlank()) {
                        saveSignedInEmail(context, acc.name)
                    }
                } ?: existingAccount
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                existingAccount
            }
        } else {
            existingAccount
        }

        if (signInAccount != null) {
            return@withContext requestTokenForAccount(context, signInAccount)
        }

        return@withContext try {
            val client = Identity.getAuthorizationClient(context)
            val result = awaitAuthorization(client, buildAuthRequest(null))
            if (result.hasResolution() && result.pendingIntent != null) {
                GoogleDocsAuthOutcome.NeedsResolution(result.pendingIntent!!.intentSender)
            } else if (!result.accessToken.isNullOrBlank()) {
                GoogleDocsAuthOutcome.Authorized(result.accessToken!!)
            } else {
                GoogleDocsAuthOutcome.Error(
                    "No Google account selected. Please select or add a Google account on your device."
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            GoogleDocsAuthOutcome.Error(
                "Google Sign-In was cancelled or no Google account is signed in on this device."
            )
        }
    }

    private suspend fun awaitAuthorization(
        client: AuthorizationClient,
        request: AuthorizationRequest
    ): AuthorizationResult = suspendCancellableCoroutine { cont ->
        client.authorize(request)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            .addOnFailureListener { err ->
                if (cont.isActive) cont.resumeWithException(err)
            }
            .addOnCanceledListener {
                if (cont.isActive) cont.cancel()
            }
    }

    private suspend fun tagDriveFileAsBackup(accessToken: String, fileId: String) {
        val cleanId = extractDriveFileIdFromInput(fileId)
        if (cleanId.isEmpty()) return
        try {
            val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
                .addPathSegment(cleanId)
                .build()
            val body = JSONObject()
                .put("appProperties", JSONObject().put("tkpro_backup", "true"))
                .toString()
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $accessToken")
                .patch(body.toRequestBody(jsonMediaType))
                .build()
            executeOnce(req).close()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
    }

    private suspend fun queryDriveBackupFiles(
        accessToken: String,
        rawDriveQuery: String,
        pageSize: Int
    ): List<Triple<String, String, Boolean>> {
        val encodedQuery = URLEncoder.encode(rawDriveQuery, "UTF-8")
        val url = "https://www.googleapis.com/drive/v3/files?q=$encodedQuery&orderBy=modifiedTime%20desc&pageSize=$pageSize&fields=files(id,name,mimeType,modifiedTime)"
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()
        val list = mutableListOf<Triple<String, String, Boolean>>()
        executeWithBackoff(req).use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val bodyStr = resp.body?.string().orEmpty()
            val files = JSONObject(bodyStr).optJSONArray("files") ?: return emptyList()
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val id = extractDriveFileIdFromInput(f.optString("id"))
                val name = f.optString("name", "")
                val mime = f.optString("mimeType", "")
                if (id.isNotEmpty()) {
                    list.add(Triple(id, name, mime == "application/vnd.google-apps.spreadsheet"))
                }
            }
        }
        return list
    }

    suspend fun findLatestBackupDocId(accessToken: String): String? = withContext(Dispatchers.IO) {
        try {
            val tagged = queryDriveBackupFiles(
                accessToken,
                "mimeType='application/vnd.google-apps.document' and trashed=false and appProperties has { key='tkpro_backup' and value='true' }",
                pageSize = 5
            )
            for ((docId, _, _) in tagged) {
                if (pullLedgerFromGoogleDoc(accessToken, docId).isSuccess) {
                    return@withContext docId
                }
            }

            val allRecent = queryDriveBackupFiles(
                accessToken,
                "mimeType='application/vnd.google-apps.document' and trashed=false",
                pageSize = 15
            )
            val prioritized = allRecent.sortedByDescending { (_, name, _) ->
                val lower = name.lowercase()
                lower.contains("ledger") || lower.contains("khata") || lower.contains("tk pro") || lower.contains("tally")
            }.take(MAX_FALLBACK_DISCOVERY_CANDIDATES)

            for ((docId, _, _) in prioritized) {
                if (pullLedgerFromGoogleDoc(accessToken, docId).isSuccess) {
                    tagDriveFileAsBackup(accessToken, docId)
                    return@withContext docId
                }
            }
            null
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }

    suspend fun findLatestBackupSheetId(accessToken: String): String? = withContext(Dispatchers.IO) {
        try {
            val tagged = queryDriveBackupFiles(
                accessToken,
                "mimeType='application/vnd.google-apps.spreadsheet' and trashed=false and appProperties has { key='tkpro_backup' and value='true' }",
                pageSize = 5
            )
            for ((sheetId, _, _) in tagged) {
                if (pullLedgerFromGoogleSheet(accessToken, sheetId).isSuccess) {
                    return@withContext sheetId
                }
            }

            val allRecent = queryDriveBackupFiles(
                accessToken,
                "mimeType='application/vnd.google-apps.spreadsheet' and trashed=false",
                pageSize = 15
            )
            val prioritized = allRecent.sortedByDescending { (_, name, _) ->
                val lower = name.lowercase()
                lower.contains("ledger") || lower.contains("khata") || lower.contains("tk pro") || lower.contains("tally") || lower.contains("sheet")
            }.take(MAX_FALLBACK_DISCOVERY_CANDIDATES)

            for ((sheetId, _, _) in prioritized) {
                if (pullLedgerFromGoogleSheet(accessToken, sheetId).isSuccess) {
                    tagDriveFileAsBackup(accessToken, sheetId)
                    return@withContext sheetId
                }
            }
            null
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }

    suspend fun findAndPullLatestCloudBackup(
        accessToken: String,
        preferredDocId: String? = null,
        preferredSheetId: String? = null
    ): Result<DiscoveredCloudBackup> = withContext(Dispatchers.IO) {
        try {
            val cleanSheetId = preferredSheetId?.let { extractSheetIdFromInput(it) }.orEmpty()
            if (cleanSheetId.isNotEmpty()) {
                val res = pullLedgerFromGoogleSheet(accessToken, cleanSheetId)
                if (res.isSuccess) {
                    return@withContext Result.success(
                        DiscoveredCloudBackup(
                            id = cleanSheetId,
                            isSpreadsheet = true,
                            jsonPayload = res.getOrThrow()
                        )
                    )
                }
            }

            val cleanDocId = preferredDocId?.let { extractDocIdFromInput(it) }.orEmpty()
            if (cleanDocId.isNotEmpty()) {
                val res = pullLedgerFromGoogleDoc(accessToken, cleanDocId)
                if (res.isSuccess) {
                    return@withContext Result.success(
                        DiscoveredCloudBackup(
                            id = cleanDocId,
                            isSpreadsheet = false,
                            jsonPayload = res.getOrThrow()
                        )
                    )
                }
            }

            val taggedCandidates = queryDriveBackupFiles(
                accessToken,
                "(mimeType='application/vnd.google-apps.spreadsheet' or mimeType='application/vnd.google-apps.document') and trashed=false and appProperties has { key='tkpro_backup' and value='true' }",
                pageSize = 8
            )
            for ((id, _, isSheet) in taggedCandidates) {
                val res = if (isSheet) pullLedgerFromGoogleSheet(accessToken, id) else pullLedgerFromGoogleDoc(accessToken, id)
                if (res.isSuccess) {
                    return@withContext Result.success(DiscoveredCloudBackup(id, isSheet, res.getOrThrow()))
                }
            }

            val fallbackFiles = queryDriveBackupFiles(
                accessToken,
                "(mimeType='application/vnd.google-apps.spreadsheet' or mimeType='application/vnd.google-apps.document') and trashed=false",
                pageSize = 15
            ).sortedByDescending { (_, name, _) ->
                val lower = name.lowercase()
                lower.contains("ledger") || lower.contains("khata") || lower.contains("tk pro") || lower.contains("tally")
            }.take(MAX_FALLBACK_DISCOVERY_CANDIDATES)

            for ((id, _, isSheet) in fallbackFiles) {
                val res = if (isSheet) pullLedgerFromGoogleSheet(accessToken, id) else pullLedgerFromGoogleDoc(accessToken, id)
                if (res.isSuccess) {
                    tagDriveFileAsBackup(accessToken, id)
                    return@withContext Result.success(DiscoveredCloudBackup(id, isSheet, res.getOrThrow()))
                }
            }

            Result.failure(
                IllegalStateException("No TK Pro cloud backup found in this Google account's Drive.")
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun syncLedgerToGoogleDoc(
        accessToken: String,
        existingDocId: String?,
        settings: AppSettings,
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>,
        rawBackupJson: String
    ): Result<GoogleDocsSyncResult> = withContext(Dispatchers.IO) {
        try {
            val docTitle = "${settings.businessName.ifBlank { "TK Pro" }} - Live Ledger Khata"
            var targetDocId = existingDocId?.trim()?.let { extractDocIdFromInput(it) }.orEmpty()
            var endIndex = 1
            var requiredRevisionId = ""

            if (targetDocId.isNotEmpty()) {
                when (val check = fetchDocumentState(accessToken, targetDocId)) {
                    is RemoteFileCheck.Found -> {
                        endIndex = check.endIndex
                        requiredRevisionId = check.revisionId
                    }
                    is RemoteFileCheck.NotFound -> {
                        targetDocId = ""
                    }
                    is RemoteFileCheck.Failed -> {
                        return@withContext Result.failure(HttpStatusException(check.code, check.message))
                    }
                }
            }

            if (targetDocId.isEmpty()) {
                val existingInDrive = findLatestBackupDocId(accessToken)
                if (!existingInDrive.isNullOrBlank()) {
                    when (val check = fetchDocumentState(accessToken, existingInDrive)) {
                        is RemoteFileCheck.Found -> {
                            targetDocId = existingInDrive
                            endIndex = check.endIndex
                            requiredRevisionId = check.revisionId
                        }
                        is RemoteFileCheck.NotFound -> Unit
                        is RemoteFileCheck.Failed -> {
                            return@withContext Result.failure(HttpStatusException(check.code, check.message))
                        }
                    }
                }
            }

            if (targetDocId.isEmpty()) {
                val createdId = createNewGoogleDoc(accessToken, docTitle)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Could not create Google Doc. Verify Google Docs API is enabled.")
                    )
                targetDocId = createdId
                endIndex = 1
                requiredRevisionId = ""
                tagDriveFileAsBackup(accessToken, targetDocId)
            }

            val docContent = buildFormattedGoogleDocContent(
                settings = settings,
                customers = customers,
                transactions = transactions,
                rawBackupJson = rawBackupJson
            )

            val requestsArray = JSONArray()
            if (endIndex > 2) {
                requestsArray.put(
                    JSONObject().put(
                        "deleteContentRange",
                        JSONObject().put(
                            "range",
                            JSONObject()
                                .put("startIndex", 1)
                                .put("endIndex", endIndex - 1)
                        )
                    )
                )
            }

            requestsArray.put(
                JSONObject().put(
                    "insertText",
                    JSONObject()
                        .put("location", JSONObject().put("index", 1))
                        .put("text", docContent)
                )
            )

            val batchJson = JSONObject().put("requests", requestsArray)
            if (requiredRevisionId.isNotBlank()) {
                batchJson.put(
                    "writeControl",
                    JSONObject().put("requiredRevisionId", requiredRevisionId)
                )
            }

            val updateUrl = "https://docs.googleapis.com/v1/documents".toHttpUrl().newBuilder()
                .addPathSegment("$targetDocId:batchUpdate")
                .build()
            val updateReq = Request.Builder()
                .url(updateUrl)
                .addHeader("Authorization", "Bearer $accessToken")
                .post(batchJson.toString().toRequestBody(jsonMediaType))
                .build()

            var newRevisionId = ""
            executeWithBackoff(updateReq).use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        HttpStatusException(resp.code, summarizeApiError("Google Docs update failed", resp.code, respBody))
                    )
                }
                newRevisionId = try {
                    JSONObject(respBody).optJSONObject("writeControl")?.optString("requiredRevisionId").orEmpty()
                } catch (_: Exception) {
                    ""
                }
            }

            if (newRevisionId.isBlank()) {
                newRevisionId = getDocMetadata(accessToken, targetDocId).getOrNull()?.revisionId.orEmpty()
            }
            val now = System.currentTimeMillis()
            Result.success(
                GoogleDocsSyncResult(
                    documentId = targetDocId,
                    documentUrl = "https://docs.google.com/document/d/$targetDocId/edit",
                    syncedAtMillis = now,
                    customerCount = customers.size,
                    transactionCount = transactions.size,
                    revisionId = newRevisionId
                )
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    fun normalizeDocJsonText(rawText: String): String {
        // Preserve \u200C (ZWNJ) and \u200D (ZWJ) so Bengali conjuncts remain intact.
        return rawText
            .replace('\u201c', '"')
            .replace('\u201d', '"')
            .replace('\u2018', '\'')
            .replace('\u2019', '\'')
            .replace("“", "\"")
            .replace("”", "\"")
            .replace("‘", "'")
            .replace("’", "'")
            .replace("\\u200B", "")
            .replace("\\u200b", "")
            .replace("\\uFEFF", "")
            .replace("\\ufeff", "")
            .filter { it != '\u200B' && it != '\uFEFF' }
    }

    fun extractSyncJsonFromText(rawText: String): String? {
        // 1. Prefer Base64-encoded sync payload (immune to smart quotes & Unicode mangling)
        val b64End = rawText.lastIndexOf(SYNC_B64_END_MARKER)
        val b64Start = if (b64End > 0) rawText.lastIndexOf(SYNC_B64_START_MARKER, b64End) else -1
        if (b64Start >= 0 && b64End > b64Start) {
            val encoded = rawText
                .substring(b64Start + SYNC_B64_START_MARKER.length, b64End)
                .replace(Regex("\\s+"), "")
            if (encoded.isNotEmpty()) {
                try {
                    val decodedBytes = Base64.decode(encoded, Base64.DEFAULT)
                    val decoded = String(decodedBytes, Charsets.UTF_8).trim()
                    if (decoded.startsWith("{")) return decoded
                } catch (_: Exception) {
                }
            }
        }

        // 2. Legacy plain JSON markers (use lastIndexOf to defend against marker strings inside user notes)
        val normalized = normalizeDocJsonText(rawText)
        val e1 = normalized.lastIndexOf(SYNC_END_MARKER)
        val s1 = if (e1 > 0) normalized.lastIndexOf(SYNC_START_MARKER, e1) else -1
        if (s1 >= 0 && e1 > s1) {
            return normalized.substring(s1 + SYNC_START_MARKER.length, e1).trim()
        }
        val e2 = normalized.lastIndexOf(LEGACY_SYNC_END_MARKER)
        val s2 = if (e2 > 0) normalized.lastIndexOf(LEGACY_SYNC_START_MARKER, e2) else -1
        if (s2 >= 0 && e2 > s2) {
            return normalized.substring(s2 + LEGACY_SYNC_START_MARKER.length, e2).trim()
        }
        val firstBrace = normalized.indexOf('{')
        val lastBrace = normalized.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            val candidate = normalized.substring(firstBrace, lastBrace + 1).trim()
            if (candidate.contains("\"customers\"") || candidate.contains("\"transactions\"")) {
                return candidate
            }
        }
        return null
    }

    suspend fun getDocMetadata(
        accessToken: String,
        documentId: String
    ): Result<GoogleDocMetadata> = withContext(Dispatchers.IO) {
        try {
            val cleanId = extractDocIdFromInput(documentId)
            if (cleanId.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Invalid Google Doc ID"))

            val url = "https://docs.googleapis.com/v1/documents".toHttpUrl().newBuilder()
                .addPathSegment(cleanId)
                .addQueryParameter("fields", "documentId,title,revisionId")
                .build()
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            executeWithBackoff(req).use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        HttpStatusException(resp.code, summarizeApiError("Docs metadata failed", resp.code, bodyStr))
                    )
                }
                val json = JSONObject(bodyStr)
                val docId = json.optString("documentId", cleanId)
                val title = json.optString("title", "")
                val revId = json.optString("revisionId", "")
                val modTime = getFileModifiedTimeMillis(accessToken, cleanId)

                Result.success(
                    GoogleDocMetadata(
                        documentId = docId,
                        title = title,
                        revisionId = revId,
                        modifiedTimeMillis = modTime
                    )
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun pullLedgerFromGoogleDoc(
        accessToken: String,
        documentId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanId = extractDocIdFromInput(documentId)
            if (cleanId.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Invalid Google Doc ID"))
            }

            val url = "https://docs.googleapis.com/v1/documents".toHttpUrl().newBuilder()
                .addPathSegment(cleanId)
                .build()
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            executeWithBackoff(req).use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        HttpStatusException(resp.code, summarizeApiError("Could not read Google Doc", resp.code, bodyStr))
                    )
                }

                val docJson = JSONObject(bodyStr)
                val fullText = extractPlainTextFromGoogleDoc(docJson)
                val payload = extractSyncJsonFromText(fullText)

                if (!payload.isNullOrBlank()) {
                    Result.success(payload)
                } else {
                    Result.failure(
                        IllegalStateException("No TK Pro sync data found in this Google Doc.")
                    )
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    fun extractDocIdFromInput(rawInput: String): String {
        val trimmed = rawInput.trim()
        val docRegex = Regex("/document/d/([a-zA-Z0-9_-]{10,128})")
        docRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        val genericIdRegex = Regex("[?&]id=([a-zA-Z0-9_-]{10,128})")
        genericIdRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        return if (DRIVE_ID_REGEX.matches(trimmed)) trimmed else ""
    }

    fun extractSheetIdFromInput(rawInput: String): String {
        val trimmed = rawInput.trim()
        val sheetRegex = Regex("/spreadsheets/d/([a-zA-Z0-9_-]{10,128})")
        sheetRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        val genericIdRegex = Regex("[?&]id=([a-zA-Z0-9_-]{10,128})")
        genericIdRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        return if (DRIVE_ID_REGEX.matches(trimmed)) trimmed else ""
    }

    fun extractDriveFileIdFromInput(rawInput: String): String {
        val sheetId = extractSheetIdFromInput(rawInput)
        if (sheetId.isNotEmpty()) return sheetId
        return extractDocIdFromInput(rawInput)
    }

    suspend fun getFileModifiedTimeMillis(
        accessToken: String,
        fileId: String
    ): Long? = withContext(Dispatchers.IO) {
        try {
            val cleanId = extractDriveFileIdFromInput(fileId)
            if (cleanId.isEmpty()) return@withContext null

            val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
                .addPathSegment(cleanId)
                .addQueryParameter("fields", "modifiedTime")
                .build()
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            executeWithBackoff(req).use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                val modifiedTimeStr = json.optString("modifiedTime")
                if (modifiedTimeStr.isNotBlank()) {
                    parseRfc3339ToMillis(modifiedTimeStr)
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }

    private fun parseRfc3339ToMillis(dateStr: String): Long? {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            try {
                return java.time.Instant.parse(dateStr).toEpochMilli()
            } catch (_: Exception) {
            }
        }
        val normalized = dateStr.trim()
            .replace(Regex("\\.(\\d{3})\\d+"), ".$1")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    suspend fun syncLedgerToGoogleSheet(
        accessToken: String,
        existingSheetId: String?,
        settings: AppSettings,
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>,
        rawBackupJson: String
    ): Result<GoogleDocsSyncResult> = withContext(Dispatchers.IO) {
        try {
            val sheetTitle = "${settings.businessName.ifBlank { "TK Pro" }} - Live Ledger Sheet"
            var targetSheetId = existingSheetId?.trim()?.let { extractSheetIdFromInput(it) }.orEmpty()

            if (targetSheetId.isNotEmpty()) {
                when (val check = checkSpreadsheetStatus(accessToken, targetSheetId)) {
                    is RemoteFileCheck.Found -> Unit
                    is RemoteFileCheck.NotFound -> targetSheetId = ""
                    is RemoteFileCheck.Failed -> {
                        return@withContext Result.failure(HttpStatusException(check.code, check.message))
                    }
                }
            }

            if (targetSheetId.isEmpty()) {
                val existingInDrive = findLatestBackupSheetId(accessToken)
                if (!existingInDrive.isNullOrBlank()) {
                    when (val check = checkSpreadsheetStatus(accessToken, existingInDrive)) {
                        is RemoteFileCheck.Found -> targetSheetId = existingInDrive
                        is RemoteFileCheck.NotFound -> Unit
                        is RemoteFileCheck.Failed -> {
                            return@withContext Result.failure(HttpStatusException(check.code, check.message))
                        }
                    }
                }
            }

            if (targetSheetId.isEmpty()) {
                val createdId = createNewGoogleSheet(accessToken, sheetTitle)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Could not create Google Sheet. Verify Google Sheets API is enabled.")
                    )
                targetSheetId = createdId
                tagDriveFileAsBackup(accessToken, targetSheetId)
            }

            val valuesArray = buildGoogleSheetValuesArray(
                settings = settings,
                customers = customers,
                transactions = transactions,
                rawBackupJson = rawBackupJson
            )
            val newRowCount = valuesArray.length()

            // Write new data FIRST (using valueInputOption=RAW to block formula injection and preserve leading 0s)
            val bodyJson = JSONObject()
                .put("majorDimension", "ROWS")
                .put("values", valuesArray)
                .toString()

            val updateUrl = "https://sheets.googleapis.com/v4/spreadsheets".toHttpUrl().newBuilder()
                .addPathSegment(targetSheetId)
                .addPathSegment("values")
                .addPathSegment("A1")
                .addQueryParameter("valueInputOption", "RAW")
                .build()

            val updateReq = Request.Builder()
                .url(updateUrl)
                .addHeader("Authorization", "Bearer $accessToken")
                .put(bodyJson.toRequestBody(jsonMediaType))
                .build()

            executeWithBackoff(updateReq).use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty()
                    return@withContext Result.failure(
                        HttpStatusException(resp.code, summarizeApiError("Google Sheets update failed", resp.code, errBody))
                    )
                }
            }

            // Clear ONLY trailing rows AFTER the new write succeeded
            val clearUrl = "https://sheets.googleapis.com/v4/spreadsheets".toHttpUrl().newBuilder()
                .addPathSegment(targetSheetId)
                .addPathSegment("values")
                .addPathSegment("A${newRowCount + 1}:Z:clear")
                .build()
            val clearReq = Request.Builder()
                .url(clearUrl)
                .addHeader("Authorization", "Bearer $accessToken")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            executeOnce(clearReq).close()

            val now = System.currentTimeMillis()
            Result.success(
                GoogleDocsSyncResult(
                    documentId = targetSheetId,
                    documentUrl = "https://docs.google.com/spreadsheets/d/$targetSheetId/edit",
                    syncedAtMillis = now,
                    customerCount = customers.size,
                    transactionCount = transactions.size
                )
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun pullLedgerFromGoogleSheet(
        accessToken: String,
        spreadsheetId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanId = extractSheetIdFromInput(spreadsheetId)
            if (cleanId.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Invalid Google Sheet ID"))
            }

            val url = "https://sheets.googleapis.com/v4/spreadsheets".toHttpUrl().newBuilder()
                .addPathSegment(cleanId)
                .addPathSegment("values")
                .addPathSegment("A:Z")
                .build()

            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            executeWithBackoff(req).use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        HttpStatusException(resp.code, summarizeApiError("Could not read Google Sheet", resp.code, bodyStr))
                    )
                }

                val sheetJson = JSONObject(bodyStr)
                val rows = sheetJson.optJSONArray("values")
                    ?: return@withContext Result.failure(
                        IllegalStateException("Google Sheet is empty.")
                    )

                val chunkMap = sortedMapOf<Int, String>()
                var expectedTotal = -1
                var legacyJson: String? = null

                for (i in 0 until rows.length()) {
                    val row = rows.optJSONArray(i) ?: continue
                    val marker = row.optString(0)
                    if (marker == SHEET_SYNC_B64_CHUNK_MARKER && row.length() >= 3) {
                        val header = row.optString(1).trim()
                        val parts = header.split("/")
                        val idx = parts.getOrNull(0)?.toIntOrNull()
                        val total = parts.getOrNull(1)?.toIntOrNull()
                        val chunkData = row.optString(2)
                        if (idx != null && total != null && idx >= 0 && total > 0 && chunkData.isNotEmpty()) {
                            chunkMap[idx] = chunkData
                            expectedTotal = total
                        }
                    } else if (marker == SHEET_SYNC_ROW_MARKER && row.length() >= 2) {
                        val candidate = row.optString(1).trim()
                        if (candidate.isNotEmpty()) {
                            legacyJson = candidate
                        }
                    }
                }

                if (chunkMap.isNotEmpty() && expectedTotal > 0 && chunkMap.size == expectedTotal) {
                    val combinedB64 = buildString {
                        for (idx in 0 until expectedTotal) {
                            append(chunkMap[idx].orEmpty())
                        }
                    }
                    try {
                        val decoded = String(Base64.decode(combinedB64, Base64.DEFAULT), Charsets.UTF_8).trim()
                        if (decoded.startsWith("{")) {
                            return@withContext Result.success(decoded)
                        }
                    } catch (_: Exception) {
                    }
                }

                if (!legacyJson.isNullOrEmpty()) {
                    return@withContext Result.success(legacyJson)
                }

                return@withContext Result.failure(
                    IllegalStateException("No TK Pro sync data found in this Google Sheet.")
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    private suspend fun checkSpreadsheetStatus(accessToken: String, sheetId: String): RemoteFileCheck {
        val url = "https://sheets.googleapis.com/v4/spreadsheets".toHttpUrl().newBuilder()
            .addPathSegment(sheetId)
            .addQueryParameter("includeGridData", "false")
            .build()
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()
        executeWithBackoff(req).use { resp ->
            return when {
                resp.isSuccessful -> RemoteFileCheck.Found()
                resp.code == 404 || resp.code == 410 -> RemoteFileCheck.NotFound
                else -> {
                    val err = resp.body?.string().orEmpty()
                    RemoteFileCheck.Failed(resp.code, summarizeApiError("Google Sheets check failed", resp.code, err))
                }
            }
        }
    }

    private suspend fun createNewGoogleSheet(accessToken: String, title: String): String? {
        val payload = JSONObject()
            .put("properties", JSONObject().put("title", title))
            .toString()
        val req = Request.Builder()
            .url("https://sheets.googleapis.com/v4/spreadsheets")
            .addHeader("Authorization", "Bearer $accessToken")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        executeWithBackoff(req).use { resp ->
            if (!resp.isSuccessful) return null
            val str = resp.body?.string() ?: return null
            val json = JSONObject(str)
            return json.optString("spreadsheetId").takeIf { it.isNotBlank() }
        }
    }

    fun buildChunkedBase64Rows(rawBackupJson: String): List<List<String>> {
        val b64 = Base64.encodeToString(rawBackupJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val chunks = if (b64.isEmpty()) listOf("") else b64.chunked(SHEETS_CHUNK_SIZE)
        val total = chunks.size
        return chunks.mapIndexed { idx, chunk ->
            listOf(SHEET_SYNC_B64_CHUNK_MARKER, "$idx/$total", chunk)
        }
    }

    private fun buildGoogleSheetValuesArray(
        settings: AppSettings,
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>,
        rawBackupJson: String
    ): JSONArray {
        val isBn = !settings.language.equals("EN", ignoreCase = true)
        val isInd = settings.accountType.equals("INDIVIDUAL", ignoreCase = true)
        val rows = JSONArray()
        val nowStr = LocalizationProvider.formatTimestamp(System.currentTimeMillis(), isBn)
        val txByCustomer = transactions.groupBy { it.customerId }
        val customerMap = customers.associateBy { it.id }

        var totalReceivable = 0.0
        var totalPayable = 0.0
        customers.forEach { c ->
            val cTxs = txByCustomer[c.id].orEmpty()
            val debit = MoneyMath.sumExact(cTxs.filter { MoneyMath.normalizeTxType(it.type) == "DEBIT" }.map { it.amount })
            val credit = MoneyMath.sumExact(cTxs.filter { MoneyMath.normalizeTxType(it.type) == "CREDIT" }.map { it.amount })
            val net = MoneyMath.subtractExact(debit, credit)
            if (net >= MoneyMath.BALANCE_EPSILON) totalReceivable = MoneyMath.addExact(totalReceivable, net)
            if (net <= -MoneyMath.BALANCE_EPSILON) totalPayable = MoneyMath.addExact(totalPayable, abs(net))
        }
        val netOverall = MoneyMath.subtractExact(totalReceivable, totalPayable)

        rows.put(
            JSONArray()
                .put("TK Pro Live Ledger")
                .put(settings.businessName.ifBlank { "TK Pro" })
                .put(if (isBn) "মোবাইল" else "Phone")
                .put(settings.ownerPhone)
                .put(if (isBn) "সর্বশেষ সিঙ্ক" else "Last Synced")
                .put(nowStr)
        )
        rows.put(
            JSONArray()
                .put(if (isBn) "সারসংক্ষেপ" else "SUMMARY")
                .put(if (isBn) "মোট পাবেন" else "Total Receivable")
                .put(totalReceivable)
                .put(if (isBn) "মোট দেবেন" else "Total Payable")
                .put(totalPayable)
                .put(if (isBn) "মোট ব্যালেন্স" else "Net Balance")
                .put(netOverall)
        )
        rows.put(JSONArray())

        rows.put(
            JSONArray()
                .put(if (isBn) "হিসাব আইডি" else "ACCOUNT ID")
                .put(if (isBn) "নাম" else "NAME")
                .put(if (isBn) "মোবাইল" else "PHONE")
                .put(if (isBn) "ধরন" else if (isInd) "ACCOUNT TYPE" else "PARTY TYPE")
                .put(if (isBn) "ঠিকানা" else "ADDRESS")
                .put(if (isBn) "মোট টাকা পাব / দিয়েছি" else "TOTAL DEBIT")
                .put(if (isBn) "মোট টাকা দেব / পেয়েছি" else "TOTAL CREDIT")
                .put(if (isBn) "নিট ব্যালেন্স" else "NET BALANCE")
                .put(if (isBn) "অবস্থা" else "STATUS")
        )
        customers.forEach { c ->
            val cTxs = txByCustomer[c.id].orEmpty()
            val debit = MoneyMath.sumExact(cTxs.filter { MoneyMath.normalizeTxType(it.type) == "DEBIT" }.map { it.amount })
            val credit = MoneyMath.sumExact(cTxs.filter { MoneyMath.normalizeTxType(it.type) == "CREDIT" }.map { it.amount })
            val net = MoneyMath.subtractExact(debit, credit)
            val status = when {
                net >= MoneyMath.BALANCE_EPSILON -> if (isBn) "পাবেন" else "Receivable"
                net <= -MoneyMath.BALANCE_EPSILON -> if (isBn) "দেবেন" else "Payable"
                else -> if (isBn) "পরিশোধিত" else "Settled"
            }
            rows.put(
                JSONArray()
                    .put(c.id)
                    .put(c.name)
                    .put(c.phone)
                    .put(c.partyType)
                    .put(c.address)
                    .put(debit)
                    .put(credit)
                    .put(net)
                    .put(status)
            )
        }
        rows.put(JSONArray())

        rows.put(
            JSONArray()
                .put(if (isBn) "লেনদেন আইডি" else "TX ID")
                .put(if (isBn) "তারিখ ও সময়" else "DATE & TIME")
                .put(if (isBn) "নাম" else if (isInd) "NAME" else "CUSTOMER NAME")
                .put(if (isBn) "মোবাইল" else "PHONE")
                .put(if (isBn) "ধরন" else "TYPE")
                .put(if (isBn) "পরিমাণ" else "AMOUNT")
                .put(if (isBn) "খাত" else "CATEGORY")
                .put(if (isBn) "পেমেন্ট মাধ্যম" else "PAYMENT METHOD")
                .put(if (isBn) "নোট" else "NOTE")
        )
        transactions.sortedWith(compareByDescending<TransactionEntity> { it.timestamp }.thenByDescending { it.id }).forEach { t ->
            val cust = customerMap[t.customerId]
            rows.put(
                JSONArray()
                    .put(t.id)
                    .put(LocalizationProvider.formatTimestamp(t.timestamp, isBn))
                    .put(cust?.name ?: "")
                    .put(cust?.phone ?: "")
                    .put(MoneyMath.normalizeTxType(t.type) ?: t.type)
                    .put(MoneyMath.roundCurrency(t.amount))
                    .put(t.category)
                    .put(t.paymentMethod)
                    .put(t.note)
            )
        }
        rows.put(JSONArray())

        // Chunked Base64 sync rows (each cell <= 40,000 chars, safely below Google Sheets' 50,000-char limit)
        buildChunkedBase64Rows(rawBackupJson).forEach { chunkRow ->
            val rowArr = JSONArray()
            chunkRow.forEach { rowArr.put(it) }
            rows.put(rowArr)
        }
        return rows
    }

    private suspend fun createNewGoogleDoc(accessToken: String, title: String): String? {
        val payload = JSONObject().put("title", title).toString()
        val req = Request.Builder()
            .url("https://docs.googleapis.com/v1/documents")
            .addHeader("Authorization", "Bearer $accessToken")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        executeWithBackoff(req).use { resp ->
            if (!resp.isSuccessful) return null
            val str = resp.body?.string() ?: return null
            val json = JSONObject(str)
            return json.optString("documentId").takeIf { it.isNotBlank() }
        }
    }

    private suspend fun fetchDocumentState(accessToken: String, docId: String): RemoteFileCheck {
        val url = "https://docs.googleapis.com/v1/documents".toHttpUrl().newBuilder()
            .addPathSegment(docId)
            .addQueryParameter("fields", "revisionId,body/content/endIndex")
            .build()
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()

        executeWithBackoff(req).use { resp ->
            val body = resp.body?.string().orEmpty()
            return when {
                resp.isSuccessful -> {
                    val json = JSONObject(body)
                    val revId = json.optString("revisionId", "")
                    val content = json.optJSONObject("body")?.optJSONArray("content")
                    val endIdx = if (content == null || content.length() == 0) {
                        1
                    } else {
                        content.getJSONObject(content.length() - 1).optInt("endIndex", 1)
                    }
                    RemoteFileCheck.Found(endIndex = endIdx, revisionId = revId)
                }
                resp.code == 404 || resp.code == 410 -> RemoteFileCheck.NotFound
                else -> RemoteFileCheck.Failed(resp.code, summarizeApiError("Docs fetch failed", resp.code, body))
            }
        }
    }

    private fun extractPlainTextFromStructuralElements(content: JSONArray?, sb: StringBuilder) {
        if (content == null) return
        for (i in 0 until content.length()) {
            val structuralElement = content.optJSONObject(i) ?: continue
            structuralElement.optJSONObject("paragraph")?.optJSONArray("elements")?.let { elements ->
                for (j in 0 until elements.length()) {
                    val textRun = elements.optJSONObject(j)?.optJSONObject("textRun") ?: continue
                    sb.append(textRun.optString("content", ""))
                }
            }
            structuralElement.optJSONObject("table")?.optJSONArray("tableRows")?.let { rows ->
                for (r in 0 until rows.length()) {
                    val cells = rows.optJSONObject(r)?.optJSONArray("tableCells") ?: continue
                    for (c in 0 until cells.length()) {
                        extractPlainTextFromStructuralElements(
                            cells.optJSONObject(c)?.optJSONArray("content"),
                            sb
                        )
                    }
                }
            }
        }
    }

    private fun extractPlainTextFromGoogleDoc(docJson: JSONObject): String {
        val sb = StringBuilder()
        extractPlainTextFromStructuralElements(
            docJson.optJSONObject("body")?.optJSONArray("content"),
            sb
        )
        return sb.toString()
    }

    private fun buildFormattedGoogleDocContent(
        settings: AppSettings,
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>,
        rawBackupJson: String
    ): String {
        val isBn = !settings.language.equals("EN", ignoreCase = true)
        val isInd = settings.accountType.equals("INDIVIDUAL", ignoreCase = true)
        val currency = settings.currencySymbol.ifBlank { "৳" }
        val nowStr = LocalizationProvider.formatTimestamp(System.currentTimeMillis(), isBn)

        val txByCustomer = transactions.groupBy { it.customerId }
        var totalReceivable = 0.0
        var totalPayable = 0.0

        val customerLines = StringBuilder()
        customers.forEachIndexed { index, c ->
            val cTxs = txByCustomer[c.id].orEmpty()
                .sortedWith(compareBy<TransactionEntity> { it.timestamp }.thenBy { it.id })
            val debitSum = MoneyMath.sumExact(cTxs.filter { MoneyMath.normalizeTxType(it.type) == "DEBIT" }.map { it.amount })
            val creditSum = MoneyMath.sumExact(cTxs.filter { MoneyMath.normalizeTxType(it.type) == "CREDIT" }.map { it.amount })
            val net = MoneyMath.subtractExact(debitSum, creditSum)
            if (net >= MoneyMath.BALANCE_EPSILON) totalReceivable = MoneyMath.addExact(totalReceivable, net)
            if (net <= -MoneyMath.BALANCE_EPSILON) totalPayable = MoneyMath.addExact(totalPayable, abs(net))

            val statusLabel = when {
                net >= MoneyMath.BALANCE_EPSILON -> if (isBn) "পাবেন" else "Receivable"
                net <= -MoneyMath.BALANCE_EPSILON -> if (isBn) "দেবেন" else "Payable"
                else -> if (isBn) "পরিশোধিত" else "Settled"
            }

            val phonePart = if (c.phone.isNotBlank()) " (${c.phone})" else ""
            customerLines.append("${index + 1}. ${c.name}$phonePart\n")
            customerLines.append(
                if (isBn) {
                    "   • ব্যালেন্স: ${LocalizationProvider.formatAmount(abs(net), currency, true)} [$statusLabel]\n"
                } else {
                    "   • Balance: ${LocalizationProvider.formatAmount(abs(net), currency, false)} [$statusLabel]\n"
                }
            )

            if (cTxs.isNotEmpty()) {
                var running = 0.0
                cTxs.forEach { t ->
                    val normalizedType = MoneyMath.normalizeTxType(t.type)
                    if (normalizedType == "DEBIT") {
                        running = MoneyMath.addExact(running, t.amount)
                    } else if (normalizedType == "CREDIT") {
                        running = MoneyMath.subtractExact(running, t.amount)
                    }
                    val tTypeLabel = if (normalizedType == "DEBIT") {
                        if (isBn) "টাকা পাব / দিয়েছি" else "Debit"
                    } else {
                        if (isBn) "টাকা দেব / পেয়েছি" else "Credit"
                    }
                    val tDate = LocalizationProvider.formatTimestamp(t.timestamp, isBn)
                    val runStatus = when {
                        running >= MoneyMath.BALANCE_EPSILON -> if (isBn) "পাবেন" else "Receivable"
                        running <= -MoneyMath.BALANCE_EPSILON -> if (isBn) "দেবেন" else "Payable"
                        else -> if (isBn) "পরিশোধিত" else "Settled"
                    }
                    val txMethodLabel = LocalizationProvider.paymentMethodLabel(t.paymentMethod, isBn)
                    val metaParts = buildList {
                        if (t.category.isNotBlank()) add(t.category)
                        if (txMethodLabel.isNotBlank()) add(txMethodLabel)
                    }.joinToString(" • ")
                    val metaSection = if (metaParts.isNotBlank()) " | ($metaParts)" else ""
                    val amtStr = LocalizationProvider.formatAmount(t.amount, currency, isBn)
                    val runStr = LocalizationProvider.formatAmount(abs(running), currency, isBn)
                    val noteSuffix = if (t.note.isNotBlank()) {
                        if (isBn) " | নোট: ${t.note}" else " | Note: ${t.note}"
                    } else {
                        ""
                    }
                    customerLines.append(
                        if (isBn) {
                            "     - [$tDate] $tTypeLabel: $amtStr$metaSection -> জের: $runStr ($runStatus)$noteSuffix\n"
                        } else {
                            "     - [$tDate] $tTypeLabel: $amtStr$metaSection -> Balance After: $runStr ($runStatus)$noteSuffix\n"
                        }
                    )
                }
            }
            customerLines.append("\n")
        }

        val netOverall = MoneyMath.subtractExact(totalReceivable, totalPayable)
        val netSign = when {
            netOverall >= MoneyMath.BALANCE_EPSILON -> "+"
            netOverall <= -MoneyMath.BALANCE_EPSILON -> "-"
            else -> ""
        }
        val netStatus = when {
            netOverall >= MoneyMath.BALANCE_EPSILON -> if (isBn) "নিট পাওনা" else "Net Receivable"
            netOverall <= -MoneyMath.BALANCE_EPSILON -> if (isBn) "নিট দেনা" else "Net Payable"
            else -> if (isBn) "পরিশোধিত" else "Settled"
        }

        val encodedPayload = Base64.encodeToString(rawBackupJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

        return buildString {
            append("====================================================\n")
            if (isBn) {
                val subtitle = if (isInd) "ব্যক্তিগত ও ব্যবসায়িক লেনদেন খাতা" else "ডিজিটাল হিসাব ও বাকি খাতা"
                append("   ${settings.businessName.ifBlank { "হিসাব খাতা" }} — $subtitle\n")
                if (settings.ownerPhone.isNotBlank()) {
                    append("   মোবাইল: ${settings.ownerPhone}\n")
                }
                append("   সর্বশেষ সিঙ্ক: $nowStr\n")
                append("====================================================\n\n")
                append("📊 সারসংক্ষেপ\n")
                append("• মোট পাবেন: ${LocalizationProvider.formatAmount(totalReceivable, currency, true)}\n")
                append("• মোট দেবেন: ${LocalizationProvider.formatAmount(totalPayable, currency, true)}\n")
                append("• মোট ব্যালেন্স: $netSign${LocalizationProvider.formatAmount(netOverall, currency, true)} ($netStatus)\n")
                val partyLabel = if (isInd) "মোট হিসাব" else "মোট কাস্টমার/পার্টি"
                append("• $partyLabel: ${customers.size} | মোট লেনদেন: ${transactions.size}\n\n")
                append("----------------------------------------------------\n")
                val sectionLabel = if (isInd) "👥 হিসাব ও লেনদেন বিবরণী" else "👥 কাস্টমার ও লেনদেন বিবরণী"
                append("$sectionLabel\n")
                append("----------------------------------------------------\n\n")
                if (customers.isEmpty()) {
                    append("(এখনো কোনো হিসাব যুক্ত হয়নি)\n\n")
                } else {
                    append(customerLines.toString())
                }
            } else {
                val subtitle = if (isInd) "Personal & Shared Ledger" else "Digital Ledger & Khata"
                append("   ${settings.businessName.ifBlank { "TK Pro" }} — $subtitle\n")
                if (settings.ownerPhone.isNotBlank()) {
                    append("   Phone: ${settings.ownerPhone}\n")
                }
                append("   Last Synced: $nowStr\n")
                append("====================================================\n\n")
                append("📊 LEDGER SUMMARY\n")
                append("• Total Receivable: ${LocalizationProvider.formatAmount(totalReceivable, currency, false)}\n")
                append("• Total Payable: ${LocalizationProvider.formatAmount(totalPayable, currency, false)}\n")
                append("• Net Balance: $netSign${LocalizationProvider.formatAmount(netOverall, currency, false)} ($netStatus)\n")
                val partyLabel = if (isInd) "Total Accounts" else "Total Customers/Parties"
                append("• $partyLabel: ${customers.size} | Total Transactions: ${transactions.size}\n\n")
                append("----------------------------------------------------\n")
                val sectionLabel = if (isInd) "👥 ACCOUNT LEDGERS & RUNNING BALANCES" else "👥 CUSTOMER LEDGERS & RUNNING BALANCES"
                append("$sectionLabel\n")
                append("----------------------------------------------------\n\n")
                if (customers.isEmpty()) {
                    append("(No accounts recorded yet)\n\n")
                } else {
                    append(customerLines.toString())
                }
            }
            append("\n----------------------------------------------------\n")
            append("🔒 MACHINE-READABLE SYNC DATA (DO NOT EDIT BELOW THIS LINE)\n")
            append("$SYNC_B64_START_MARKER\n")
            append(encodedPayload)
            append("\n$SYNC_B64_END_MARKER\n")
        }
    }
}
