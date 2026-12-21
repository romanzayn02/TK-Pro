package com.example.data

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.example.BuildConfig
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class PartySyncProfile(
    val userId: String,
    val email: String,
    val displayName: String,
    val phone: String,
    val businessName: String,
    val currencySymbol: String
)

data class SharedLedgerDto(
    val ledgerId: String,
    val isOwner: Boolean,
    val ownerUserId: String,
    val ownerDisplayName: String,
    val ownerPhone: String,
    val partyName: String,
    val partyPhone: String,
    val partyUserId: String?,
    val ownerCustomerUuid: String,
    val partyCustomerUuid: String?,
    val status: String,
    val inviteCode: String,
    val viewToken: String,
    val currencySymbol: String,
    val updatedAt: Long,
    val partyType: String = "CUSTOMER",
    val partyAddress: String = ""
)

data class SharedTransactionDto(
    val id: String,
    val ledgerId: String,
    val type: String,
    val amount: Double,
    val category: String,
    val paymentMethod: String,
    val note: String,
    val timestamp: Long,
    val createdByUserId: String,
    val addedByRemote: Boolean,
    val confirmationStatus: String,
    val isDeleted: Boolean,
    val updatedAt: Long
)

data class PartyLookupResult(
    val exists: Boolean,
    val displayName: String = "",
    val businessName: String = "",
    val phone: String = "",
    val alreadyLinkedLedgerId: String? = null,
    val alreadyLinkedStatus: String? = null,
    val isSelf: Boolean = false
)

data class ShareLedgerOutcome(
    val ledger: SharedLedgerDto,
    val statementUrl: String,
    val partyRegistered: Boolean
)

data class JoinLedgerOutcome(
    val ledger: SharedLedgerDto,
    val transactions: List<SharedTransactionDto>
)

data class SyncPullOutcome(
    val serverTime: Long,
    val ledgers: List<SharedLedgerDto>,
    val transactions: List<SharedTransactionDto>,
    val incomingRequests: List<SharedLedgerDto>
)

data class WebLoginCodeOutcome(
    val code: String,
    val expiresAt: Long
)

sealed interface PartyGoogleTokenResult {
    data class Token(val accessToken: String) : PartyGoogleTokenResult
    data class NeedsConsent(val intent: Intent) : PartyGoogleTokenResult
    data class Error(val message: String) : PartyGoogleTokenResult
}

/**
 * HTTP + Auth client for TK Pro's Cloudflare Workers + D1 2-Way Party Sync & Live Statement API.
 * Uses basic Google OpenID profile/email scope (no restricted Drive/Sheets scopes).
 */
object PartySyncService {

    private const val BASIC_OAUTH_SCOPE = "oauth2:openid email profile"
    private const val PREFS_NAME = "tkpro_party_sync_prefs"
    private const val KEY_SESSION_TOKEN = "session_token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_EMAIL = "email"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_PHONE = "phone"
    private const val KEY_BUSINESS_NAME = "business_name"
    private const val KEY_CURRENCY_SYMBOL = "currency_symbol"
    private const val KEY_LAST_PULL_AT = "last_pull_at"
    private const val KEY_LAST_PUSH_AT = "last_push_at"
    private const val KEY_EXPLICIT_SIGN_OUT = "explicit_sign_out"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    val baseUrl: String
        get() = BuildConfig.PARTY_SYNC_BASE_URL.trimEnd('/')

    val webAppUrl: String
        get() = "$baseUrl/"

    fun normalizePhoneNumber(raw: String): String {
        val ascii = MoneyMath.normalizeBengaliDigitsToAscii(raw)
        val digitsOnly = StringBuilder(ascii.length)
        for (ch in ascii) {
            if (ch in '0'..'9') digitsOnly.append(ch)
        }
        var d = digitsOnly.toString()
        if (d.isEmpty()) return ""
        if (d.startsWith("00")) d = d.substring(2)
        if (d.startsWith("01") && d.length == 11) {
            return "880${d.substring(1)}"
        }
        if (d.length == 10 && d[0] == '1' && d[1] in '3'..'9') {
            return "880$d"
        }
        return d
    }

    fun matchesPhoneQuery(storedPhone: String, rawQuery: String): Boolean {
        val storedRaw = MoneyMath.normalizeBengaliDigitsToAscii(storedPhone).filter { it in '0'..'9' }
        if (storedRaw.isEmpty()) return false
        val qDigits = MoneyMath.normalizeBengaliDigitsToAscii(rawQuery).filter { it in '0'..'9' }
        if (qDigits.length < 3) return false
        val storedNorm = normalizePhoneNumber(storedRaw)
        val qNorm = normalizePhoneNumber(qDigits)
        val storedLocal = if (storedNorm.startsWith("8801") && storedNorm.length == 13) "0${storedNorm.substring(3)}" else storedRaw
        val qLocal = if (qNorm.startsWith("8801") && qNorm.length == 13) "0${qNorm.substring(3)}" else qDigits
        return storedRaw.contains(qDigits) ||
            storedNorm.contains(qDigits) ||
            (qNorm.length >= 3 && storedNorm.contains(qNorm)) ||
            storedLocal.contains(qDigits) ||
            (qLocal.length >= 3 && storedLocal.contains(qLocal))
    }

    fun flipPerspectiveType(type: String): String {
        return if (type.trim().equals("DEBIT", ignoreCase = true)) "CREDIT" else "DEBIT"
    }

    fun normalizeInviteCode(raw: String): String {
        val trimmed = raw.trim()
        val deepLinkMatch = Regex("[?&]code=([A-Za-z0-9-]+)").find(trimmed)
        val candidate = deepLinkMatch?.groupValues?.getOrNull(1) ?: trimmed
        return candidate.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
    }

    fun buildStatementUrl(viewToken: String): String {
        val clean = viewToken.trim()
        return if (clean.isBlank()) "" else "$baseUrl/s/$clean"
    }

    fun getSavedProfile(context: Context): PartySyncProfile? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val token = prefs.getString(KEY_SESSION_TOKEN, null)?.trim().orEmpty()
        val userId = prefs.getString(KEY_USER_ID, null)?.trim().orEmpty()
        val email = prefs.getString(KEY_EMAIL, null)?.trim().orEmpty()
        if (token.isEmpty() || userId.isEmpty() || email.isEmpty()) return null
        return PartySyncProfile(
            userId = userId,
            email = email,
            displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
            phone = prefs.getString(KEY_PHONE, "").orEmpty(),
            businessName = prefs.getString(KEY_BUSINESS_NAME, "").orEmpty(),
            currencySymbol = prefs.getString(KEY_CURRENCY_SYMBOL, "৳").orEmpty().ifBlank { "৳" }
        )
    }

    fun getSessionToken(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SESSION_TOKEN, null)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun getLastPullAtMillis(context: Context): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_PULL_AT, 0L)
    }

    fun saveLastPullAtMillis(context: Context, timestamp: Long) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_PULL_AT, timestamp.coerceAtLeast(0L))
            .apply()
    }

    fun getLastPushAtMillis(context: Context): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_PUSH_AT, 0L)
    }

    fun saveLastPushAtMillis(context: Context, timestamp: Long) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_PUSH_AT, timestamp.coerceAtLeast(0L))
            .apply()
    }

    fun wasExplicitlySignedOut(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_EXPLICIT_SIGN_OUT, false)
    }

    private fun saveSession(context: Context, token: String, profile: PartySyncProfile) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SESSION_TOKEN, token)
            .putString(KEY_USER_ID, profile.userId)
            .putString(KEY_EMAIL, profile.email)
            .putString(KEY_DISPLAY_NAME, profile.displayName)
            .putString(KEY_PHONE, profile.phone)
            .putString(KEY_BUSINESS_NAME, profile.businessName)
            .putString(KEY_CURRENCY_SYMBOL, profile.currencySymbol)
            .putLong(KEY_LAST_PULL_AT, 0L)
            .putLong(KEY_LAST_PUSH_AT, 0L)
            .putBoolean(KEY_EXPLICIT_SIGN_OUT, false)
            .apply()
    }

    fun saveUpdatedProfile(context: Context, profile: PartySyncProfile) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISPLAY_NAME, profile.displayName)
            .putString(KEY_PHONE, profile.phone)
            .putString(KEY_BUSINESS_NAME, profile.businessName)
            .putString(KEY_CURRENCY_SYMBOL, profile.currencySymbol)
            .apply()
    }

    fun signOut(context: Context, userInitiated: Boolean = true) {
        val editor = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
        if (userInitiated) {
            editor.putBoolean(KEY_EXPLICIT_SIGN_OUT, true)
        }
        editor.apply()
    }

    @Suppress("DEPRECATION")
    suspend fun acquireBasicGoogleToken(context: Context, email: String): PartyGoogleTokenResult =
        withContext(Dispatchers.IO) {
            val cleanEmail = email.trim()
            if (cleanEmail.isBlank()) {
                return@withContext PartyGoogleTokenResult.Error("Google email is required")
            }
            try {
                val account = Account(cleanEmail, "com.google")
                val token = GoogleAuthUtil.getToken(context.applicationContext, account, BASIC_OAUTH_SCOPE)
                if (token.isNullOrBlank()) {
                    PartyGoogleTokenResult.Error("Could not obtain Google sign-in token")
                } else {
                    PartyGoogleTokenResult.Token(token)
                }
            } catch (recoverable: UserRecoverableAuthException) {
                val consentIntent = recoverable.intent
                if (consentIntent != null) {
                    PartyGoogleTokenResult.NeedsConsent(consentIntent)
                } else {
                    PartyGoogleTokenResult.Error(recoverable.localizedMessage ?: "Consent required")
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                PartyGoogleTokenResult.Error(e.localizedMessage ?: "Google authentication error")
            }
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

    private fun parseErrorMessage(bodyStr: String, code: Int): String {
        return try {
            val obj = JSONObject(bodyStr)
            obj.optString("error").takeIf { it.isNotBlank() } ?: "Server error ($code)"
        } catch (_: Exception) {
            "Server error ($code)"
        }
    }

    private fun parseLedger(obj: JSONObject): SharedLedgerDto {
        return SharedLedgerDto(
            ledgerId = obj.getString("ledgerId"),
            isOwner = obj.optBoolean("isOwner", false),
            ownerUserId = obj.optString("ownerUserId", ""),
            ownerDisplayName = obj.optString("ownerDisplayName", ""),
            ownerPhone = obj.optString("ownerPhone", ""),
            partyName = obj.optString("partyName", ""),
            partyPhone = obj.optString("partyPhone", ""),
            partyUserId = obj.optString("partyUserId", "").takeIf { it.isNotBlank() && it != "null" },
            ownerCustomerUuid = obj.optString("ownerCustomerUuid", ""),
            partyCustomerUuid = obj.optString("partyCustomerUuid", "").takeIf { it.isNotBlank() && it != "null" },
            status = obj.optString("status", "WEB_ONLY"),
            inviteCode = obj.optString("inviteCode", ""),
            viewToken = obj.optString("viewToken", ""),
            currencySymbol = obj.optString("currencySymbol", "৳").ifBlank { "৳" },
            updatedAt = obj.optLong("updatedAt", 0L),
            partyType = obj.optString("partyType", "CUSTOMER").ifBlank { "CUSTOMER" },
            partyAddress = obj.optString("partyAddress", "")
        )
    }

    private fun parseTransaction(obj: JSONObject): SharedTransactionDto {
        return SharedTransactionDto(
            id = obj.getString("id"),
            ledgerId = obj.getString("ledgerId"),
            type = obj.optString("type", "DEBIT"),
            amount = obj.optDouble("amount", 0.0),
            category = obj.optString("category", ""),
            paymentMethod = obj.optString("paymentMethod", ""),
            note = obj.optString("note", ""),
            timestamp = obj.optLong("timestamp", 0L),
            createdByUserId = obj.optString("createdByUserId", ""),
            addedByRemote = obj.optBoolean("addedByRemote", false),
            confirmationStatus = obj.optString("confirmationStatus", "CONFIRMED"),
            isDeleted = obj.optBoolean("isDeleted", false),
            updatedAt = obj.optLong("updatedAt", 0L)
        )
    }

    suspend fun authenticateWithGoogle(
        context: Context,
        googleAccessToken: String,
        phone: String,
        businessName: String,
        currencySymbol: String
    ): Result<PartySyncProfile> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("googleAccessToken", googleAccessToken)
                .put("phone", phone)
                .put("businessName", businessName)
                .put("currencySymbol", currencySymbol)
                .toString()
            val req = Request.Builder()
                .url("$baseUrl/api/auth/google")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeOnce(req).use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(parseErrorMessage(body, resp.code)))
                }
                val root = JSONObject(body)
                val sessionToken = root.getString("sessionToken")
                val u = root.getJSONObject("user")
                val profile = PartySyncProfile(
                    userId = u.getString("id"),
                    email = u.getString("email"),
                    displayName = u.optString("displayName", ""),
                    phone = u.optString("phone", ""),
                    businessName = u.optString("businessName", ""),
                    currencySymbol = u.optString("currencySymbol", "৳").ifBlank { "৳" }
                )
                saveSession(context, sessionToken, profile)
                Result.success(profile)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        context: Context,
        phone: String,
        businessName: String,
        currencySymbol: String
    ): Result<PartySyncProfile> = withContext(Dispatchers.IO) {
        try {
            val token = getSessionToken(context)
                ?: return@withContext Result.failure(IllegalStateException("Not signed in to Party Sync"))
            val payload = JSONObject()
                .put("phone", phone)
                .put("businessName", businessName)
                .put("currencySymbol", currencySymbol)
                .toString()
            val req = Request.Builder()
                .url("$baseUrl/api/profile")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeOnce(req).use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                }
                val u = JSONObject(body).getJSONObject("user")
                val profile = PartySyncProfile(
                    userId = u.getString("id"),
                    email = u.getString("email"),
                    displayName = u.optString("displayName", ""),
                    phone = u.optString("phone", ""),
                    businessName = u.optString("businessName", ""),
                    currencySymbol = u.optString("currencySymbol", "৳").ifBlank { "৳" }
                )
                saveUpdatedProfile(context, profile)
                Result.success(profile)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun lookupUserByPhone(context: Context, phone: String): Result<PartyLookupResult> =
        withContext(Dispatchers.IO) {
            try {
                val token = getSessionToken(context)
                    ?: return@withContext Result.success(PartyLookupResult(false))
                val payload = JSONObject().put("phone", phone).toString()
                val req = Request.Builder()
                    .url("$baseUrl/api/users/lookup")
                    .addHeader("Authorization", "Bearer $token")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                executeOnce(req).use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                    }
                    val root = JSONObject(body)
                    Result.success(
                        PartyLookupResult(
                            exists = root.optBoolean("exists", false),
                            displayName = root.optString("displayName", ""),
                            businessName = root.optString("businessName", ""),
                            phone = root.optString("phone", ""),
                            alreadyLinkedLedgerId = if (root.isNull("alreadyLinkedLedgerId")) null else root.optString("alreadyLinkedLedgerId", "").takeIf { it.isNotBlank() },
                            alreadyLinkedStatus = if (root.isNull("alreadyLinkedStatus")) null else root.optString("alreadyLinkedStatus", "").takeIf { it.isNotBlank() },
                            isSelf = root.optBoolean("isSelf", false)
                        )
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(e)
            }
        }

    suspend fun shareLedger(
        context: Context,
        customer: CustomerEntity,
        transactions: List<TransactionEntity>,
        currencySymbol: String,
        sendLinkRequest: Boolean
    ): Result<ShareLedgerOutcome> = withContext(Dispatchers.IO) {
        try {
            val token = getSessionToken(context)
                ?: return@withContext Result.failure(IllegalStateException("Sign in to Party Sync first"))
            val txArr = JSONArray()
            transactions.forEach { tx ->
                txArr.put(
                    JSONObject()
                        .put("id", tx.uuid)
                        .put("type", tx.type)
                        .put("amount", tx.amount)
                        .put("category", tx.category)
                        .put("paymentMethod", tx.paymentMethod)
                        .put("note", tx.note)
                        .put("timestamp", tx.timestamp)
                )
            }
            val payload = JSONObject()
                .put("customerUuid", customer.uuid)
                .put("partyName", customer.name)
                .put("partyPhone", customer.phone)
                .put("partyType", customer.partyType)
                .put("partyAddress", customer.address)
                .put("currencySymbol", currencySymbol)
                .put("sendLinkRequest", sendLinkRequest)
                .put("transactions", txArr)
                .toString()

            val req = Request.Builder()
                .url("$baseUrl/api/ledgers/share")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeOnce(req).use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                }
                val root = JSONObject(body)
                val ledger = parseLedger(root.getJSONObject("ledger"))
                val statementUrl = root.optString("statementUrl", buildStatementUrl(ledger.viewToken))
                val partyRegistered = root.optBoolean("partyRegistered", false)
                Result.success(ShareLedgerOutcome(ledger, statementUrl, partyRegistered))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun joinLedger(
        context: Context,
        inviteCode: String,
        partyCustomerUuid: String
    ): Result<JoinLedgerOutcome> = withContext(Dispatchers.IO) {
        try {
            val token = getSessionToken(context)
                ?: return@withContext Result.failure(IllegalStateException("Sign in to Party Sync first"))
            val cleanCode = normalizeInviteCode(inviteCode)
            val payload = JSONObject()
                .put("inviteCode", cleanCode)
                .put("partyCustomerUuid", partyCustomerUuid)
                .toString()
            val req = Request.Builder()
                .url("$baseUrl/api/ledgers/join")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
                executeOnce(req).use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                    }
                    val root = JSONObject(body)
                    val ledger = parseLedger(root.getJSONObject("ledger"))
                    val txArr = root.optJSONArray("transactions") ?: JSONArray()
                    val txs = (0 until txArr.length()).map { parseTransaction(txArr.getJSONObject(it)) }
                    Result.success(JoinLedgerOutcome(ledger, txs))
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(e)
            }
        }

    suspend fun respondToRequest(
        context: Context,
        ledgerId: String,
        accept: Boolean,
        partyCustomerUuid: String
    ): Result<JoinLedgerOutcome> = withContext(Dispatchers.IO) {
        try {
            val token = getSessionToken(context)
                ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
            val url = "$baseUrl/api/ledgers".toHttpUrl().newBuilder()
                .addPathSegment(ledgerId)
                .addPathSegment("respond")
                .build()
            val payload = JSONObject()
                .put("action", if (accept) "ACCEPT" else "REJECT")
                .put("partyCustomerUuid", partyCustomerUuid)
                .toString()
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeOnce(req).use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                }
                val root = JSONObject(body)
                val ledger = parseLedger(root.getJSONObject("ledger"))
                val txArr = root.optJSONArray("transactions") ?: JSONArray()
                val txs = (0 until txArr.length()).map { parseTransaction(txArr.getJSONObject(it)) }
                Result.success(JoinLedgerOutcome(ledger, txs))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun pushTransaction(
        context: Context,
        ledgerId: String,
        tx: TransactionEntity,
        isDeleted: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val token = getSessionToken(context)
                ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
            val url = "$baseUrl/api/ledgers".toHttpUrl().newBuilder()
                .addPathSegment(ledgerId)
                .addPathSegment("transactions")
                .addPathSegment("push")
                .build()
            val arr = JSONArray().put(
                JSONObject()
                    .put("id", tx.uuid)
                    .put("type", tx.type)
                    .put("amount", tx.amount)
                    .put("category", tx.category)
                    .put("paymentMethod", tx.paymentMethod)
                    .put("note", tx.note)
                    .put("timestamp", tx.timestamp)
                    .put("isDeleted", isDeleted)
            )
            val payload = JSONObject().put("transactions", arr).toString()
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeOnce(req).use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun deleteLedger(
        context: Context,
        ledgerId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val token = getSessionToken(context)
                ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
            val url = "$baseUrl/api/ledgers".toHttpUrl().newBuilder()
                .addPathSegment(ledgerId)
                .build()
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $token")
                .delete()
                .build()
            executeOnce(req).use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful && resp.code != 404) {
                    return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun confirmTransaction(
        context: Context,
        ledgerId: String,
        txUuid: String,
        confirm: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val token = getSessionToken(context)
                ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
            val status = if (confirm) "CONFIRMED" else "DISPUTED"
            val url = "$baseUrl/api/ledgers".toHttpUrl().newBuilder()
                .addPathSegment(ledgerId)
                .addPathSegment("transactions")
                .addPathSegment(txUuid)
                .addPathSegment("confirm")
                .build()
            val payload = JSONObject().put("status", status).toString()
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            executeOnce(req).use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                }
                Result.success(status)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun pullDelta(context: Context, sinceMillis: Long): Result<SyncPullOutcome> =
        withContext(Dispatchers.IO) {
            try {
                val token = getSessionToken(context)
                    ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
                var cursorSince = sinceMillis.coerceAtLeast(0L)
                var afterId = ""
                var ledgers: List<SharedLedgerDto> = emptyList()
                var incomingRequests: List<SharedLedgerDto> = emptyList()
                var serverTime = System.currentTimeMillis()
                val txMap = LinkedHashMap<String, SharedTransactionDto>()

                for (page in 0 until 20) {
                    val urlBuilder = "$baseUrl/api/sync/pull".toHttpUrl().newBuilder()
                        .addQueryParameter("since", cursorSince.toString())
                    if (afterId.isNotBlank()) {
                        urlBuilder.addQueryParameter("afterId", afterId)
                    }
                    val req = Request.Builder()
                        .url(urlBuilder.build())
                        .addHeader("Authorization", "Bearer $token")
                        .get()
                        .build()
                    var hasMore = false
                    var nextSince = cursorSince
                    var nextAfterId = ""
                    executeOnce(req).use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                        }
                        val root = JSONObject(body)
                        serverTime = root.optLong("serverTime", serverTime)
                        if (page == 0) {
                            val ledgersArr = root.optJSONArray("ledgers") ?: JSONArray()
                            val reqsArr = root.optJSONArray("incomingRequests") ?: JSONArray()
                            ledgers = (0 until ledgersArr.length()).map { parseLedger(ledgersArr.getJSONObject(it)) }
                            incomingRequests = (0 until reqsArr.length()).map { parseLedger(reqsArr.getJSONObject(it)) }
                        }
                        val txsArr = root.optJSONArray("transactions") ?: JSONArray()
                        for (i in 0 until txsArr.length()) {
                            val dto = parseTransaction(txsArr.getJSONObject(i))
                            txMap[dto.id] = dto
                        }
                        hasMore = root.optBoolean("hasMore", false)
                        nextSince = root.optLong("nextSince", cursorSince)
                        nextAfterId = root.optString("nextAfterId", "")
                    }
                    if (!hasMore) break
                    cursorSince = nextSince
                    afterId = nextAfterId
                }

                Result.success(
                    SyncPullOutcome(
                        serverTime = serverTime,
                        ledgers = ledgers,
                        transactions = txMap.values.toList(),
                        incomingRequests = incomingRequests
                    )
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(e)
            }
        }

    suspend fun requestWebLoginCode(context: Context): Result<WebLoginCodeOutcome> =
        withContext(Dispatchers.IO) {
            try {
                val token = getSessionToken(context)
                    ?: return@withContext Result.failure(IllegalStateException("Sign in to Party Sync first"))
                val req = Request.Builder()
                    .url("$baseUrl/api/auth/web-code")
                    .addHeader("Authorization", "Bearer $token")
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()
                executeOnce(req).use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(HttpStatusException(resp.code, parseErrorMessage(body, resp.code)))
                    }
                    val root = JSONObject(body)
                    val code = root.optString("code", "").trim()
                    val expiresAt = root.optLong("expiresAt", 0L)
                    if (code.isBlank()) {
                        return@withContext Result.failure(IllegalStateException("Server did not return a login code"))
                    }
                    Result.success(WebLoginCodeOutcome(code = code, expiresAt = expiresAt))
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(e)
            }
        }
}
