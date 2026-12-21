package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "tallykhata_settings")

data class AppSettings(
    val accountType: String = "BUSINESS", // "BUSINESS" (ব্যবসা) or "INDIVIDUAL" (ব্যক্তিগত)
    val businessName: String = "",
    val ownerPhone: String = "",
    val currencySymbol: String = "৳",
    val language: String = "BN", // "BN" (বাংলা) default, or "EN" (English)
    val profilePhotoUri: String = "", // Local override image path on device (no cloud sync)
    val googlePhotoUrl: String = "",  // Default Google Account profile picture URL
    val customCategories: List<String> = emptyList(), // User-managed transaction categories
    val paymentMethods: List<String> = LedgerRepository.DEFAULT_PAYMENT_METHODS, // User-managed payment/transaction methods
    val useDarkGlassTheme: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val isSetupCompleted: Boolean = false,
    val isSettingsLoaded: Boolean = false,
    val syncedGoogleDocId: String = "",
    val syncedGoogleSheetId: String = "",
    val autoSyncGoogleDocs: Boolean = true,
    val lastSyncedAtMillis: Long = 0L,
    val lastSheetSyncedAtMillis: Long = 0L,
    val lastSyncedDocRevisionId: String = "",
    val hasPendingCloudSync: Boolean = false,
    val lastSyncError: String = "",
    val localMutationVersion: Long = 0L,
    val lastDocsSyncedVersion: Long = 0L,
    val lastSheetsSyncedVersion: Long = 0L,
    val showCardQuickActions: Boolean = false
) {
    val effectiveProfilePhoto: String
        get() = profilePhotoUri.ifBlank { googlePhotoUrl }
}

data class PendingDeletionTombstones(
    val customerIds: Set<Long> = emptySet(),
    val txIds: Set<Long> = emptySet(),
    val customerUuids: Set<String> = emptySet(),
    val txUuids: Set<String> = emptySet()
)

class LedgerRepository(
    private val dao: LedgerDao,
    private val context: Context
) {
    companion object {
        val DEFAULT_PAYMENT_METHODS = listOf("CASH", "BKASH", "NAGAD", "BANK")
        private const val LEGACY_EMPTY_SENTINEL = "__EMPTY__"
    }

    private val dbMutex = Mutex()

    private object Keys {
        val ACCOUNT_TYPE = stringPreferencesKey("account_type")
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val OWNER_PHONE = stringPreferencesKey("owner_phone")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val LANGUAGE = stringPreferencesKey("language")
        val PROFILE_PHOTO_URI = stringPreferencesKey("profile_photo_uri")
        val GOOGLE_PHOTO_URL = stringPreferencesKey("google_photo_url")
        val CUSTOM_CATEGORIES = stringPreferencesKey("custom_categories")
        val PAYMENT_METHODS = stringPreferencesKey("payment_methods")
        val USE_DARK_GLASS = booleanPreferencesKey("use_dark_glass")
        val SHOW_CARD_QUICK_ACTIONS = booleanPreferencesKey("show_card_quick_actions")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val IS_SETUP_COMPLETED = booleanPreferencesKey("is_setup_completed")
        val SYNCED_GOOGLE_DOC_ID = stringPreferencesKey("synced_google_doc_id")
        val SYNCED_GOOGLE_SHEET_ID = stringPreferencesKey("synced_google_sheet_id")
        val AUTO_SYNC_GOOGLE_DOCS = booleanPreferencesKey("auto_sync_google_docs")
        val LAST_SYNCED_AT_MILLIS = longPreferencesKey("last_synced_at_millis")
        val LAST_SHEET_SYNCED_AT_MILLIS = longPreferencesKey("last_sheet_synced_at_millis")
        val LAST_SYNCED_DOC_REVISION_ID = stringPreferencesKey("last_synced_doc_revision_id")
        val HAS_PENDING_CLOUD_SYNC = booleanPreferencesKey("has_pending_cloud_sync")
        val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
        val LOCAL_MUTATION_VERSION = longPreferencesKey("local_mutation_version")
        val LAST_DOCS_SYNCED_VERSION = longPreferencesKey("last_docs_synced_version")
        val LAST_SHEETS_SYNCED_VERSION = longPreferencesKey("last_sheets_synced_version")
        val PENDING_DELETED_CUSTOMER_IDS = stringPreferencesKey("pending_deleted_customer_ids")
        val PENDING_DELETED_TX_IDS = stringPreferencesKey("pending_deleted_tx_ids")
        val PENDING_DELETED_CUSTOMER_UUIDS = stringPreferencesKey("pending_deleted_customer_uuids")
        val PENDING_DELETED_TX_UUIDS = stringPreferencesKey("pending_deleted_tx_uuids")
    }

    private fun decodeStringList(raw: String?, defaultIfNull: List<String>): List<String> {
        if (raw == null) return defaultIfNull
        if (raw.isBlank() || raw == LEGACY_EMPTY_SENTINEL) return emptyList()
        val trimmed = raw.trim()
        if (trimmed.startsWith("[")) {
            return try {
                val arr = JSONArray(trimmed)
                val out = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotBlank() && item !in out) out.add(item)
                }
                out
            } catch (_: Exception) {
                emptyList()
            }
        }
        return raw.split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun encodeStringList(items: List<String>): String {
        return JSONArray(items.map { it.trim() }.filter { it.isNotBlank() }.distinct()).toString()
    }

    private fun decodeLongSet(raw: String?): MutableSet<Long> {
        if (raw.isNullOrBlank()) return mutableSetOf()
        return try {
            val arr = JSONArray(raw)
            val set = mutableSetOf<Long>()
            for (i in 0 until arr.length()) {
                val v = arr.optLong(i, -1L)
                if (v > 0L) set.add(v)
            }
            set
        } catch (_: Exception) {
            mutableSetOf()
        }
    }

    private fun decodeStringSet(raw: String?): MutableSet<String> {
        if (raw.isNullOrBlank()) return mutableSetOf()
        return try {
            val arr = JSONArray(raw)
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val v = arr.optString(i).trim()
                if (v.isNotBlank()) set.add(v)
            }
            set
        } catch (_: Exception) {
            mutableSetOf()
        }
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val categories = decodeStringList(prefs[Keys.CUSTOM_CATEGORIES], emptyList())
        val methods = decodeStringList(prefs[Keys.PAYMENT_METHODS], DEFAULT_PAYMENT_METHODS)
        AppSettings(
            accountType = prefs[Keys.ACCOUNT_TYPE] ?: "BUSINESS",
            businessName = prefs[Keys.BUSINESS_NAME] ?: "",
            ownerPhone = prefs[Keys.OWNER_PHONE] ?: "",
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "৳",
            language = prefs[Keys.LANGUAGE] ?: "BN",
            profilePhotoUri = prefs[Keys.PROFILE_PHOTO_URI] ?: "",
            googlePhotoUrl = prefs[Keys.GOOGLE_PHOTO_URL] ?: "",
            customCategories = categories,
            paymentMethods = methods,
            useDarkGlassTheme = prefs[Keys.USE_DARK_GLASS] ?: false,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            isSetupCompleted = prefs[Keys.IS_SETUP_COMPLETED] ?: false,
            isSettingsLoaded = true,
            syncedGoogleDocId = prefs[Keys.SYNCED_GOOGLE_DOC_ID] ?: "",
            syncedGoogleSheetId = prefs[Keys.SYNCED_GOOGLE_SHEET_ID] ?: "",
            autoSyncGoogleDocs = prefs[Keys.AUTO_SYNC_GOOGLE_DOCS] ?: true,
            lastSyncedAtMillis = prefs[Keys.LAST_SYNCED_AT_MILLIS] ?: 0L,
            lastSheetSyncedAtMillis = prefs[Keys.LAST_SHEET_SYNCED_AT_MILLIS] ?: 0L,
            lastSyncedDocRevisionId = prefs[Keys.LAST_SYNCED_DOC_REVISION_ID] ?: "",
            hasPendingCloudSync = prefs[Keys.HAS_PENDING_CLOUD_SYNC] ?: false,
            lastSyncError = prefs[Keys.LAST_SYNC_ERROR] ?: "",
            localMutationVersion = prefs[Keys.LOCAL_MUTATION_VERSION] ?: 0L,
            lastDocsSyncedVersion = prefs[Keys.LAST_DOCS_SYNCED_VERSION] ?: 0L,
            lastSheetsSyncedVersion = prefs[Keys.LAST_SHEETS_SYNCED_VERSION] ?: 0L,
            showCardQuickActions = prefs[Keys.SHOW_CARD_QUICK_ACTIONS] ?: false
        )
    }

    suspend fun getAllCustomersSnapshot(): List<CustomerEntity> = dao.getAllCustomersSnapshot()
    suspend fun getAllTransactionsSnapshot(): List<TransactionEntity> = dao.getAllTransactionsSnapshot()

    val allCustomersFlow: Flow<List<CustomerEntity>> = dao.getAllCustomersFlow()
    val allTransactionsFlow: Flow<List<TransactionEntity>> = dao.getAllTransactionsFlow()

    fun getCustomerByIdFlow(customerId: Long): Flow<CustomerEntity?> =
        dao.getCustomerByIdFlow(customerId)

    fun getTransactionsForCustomerFlow(customerId: Long): Flow<List<TransactionEntity>> =
        dao.getTransactionsForCustomerFlow(customerId)

    suspend fun getPendingDeletionTombstones(): PendingDeletionTombstones {
        val prefs = context.dataStore.data.first()
        return PendingDeletionTombstones(
            customerIds = decodeLongSet(prefs[Keys.PENDING_DELETED_CUSTOMER_IDS]),
            txIds = decodeLongSet(prefs[Keys.PENDING_DELETED_TX_IDS]),
            customerUuids = decodeStringSet(prefs[Keys.PENDING_DELETED_CUSTOMER_UUIDS]),
            txUuids = decodeStringSet(prefs[Keys.PENDING_DELETED_TX_UUIDS])
        )
    }

    suspend fun clearPendingDeletionTombstones() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.PENDING_DELETED_CUSTOMER_IDS)
            prefs.remove(Keys.PENDING_DELETED_TX_IDS)
            prefs.remove(Keys.PENDING_DELETED_CUSTOMER_UUIDS)
            prefs.remove(Keys.PENDING_DELETED_TX_UUIDS)
        }
    }

    private fun deleteManagedInternalFileIfUnused(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            val receiptsDir = File(context.filesDir, "receipts").canonicalFile
            val avatarsDir = File(context.filesDir, "avatars").canonicalFile
            val canonical = file.canonicalFile
            val inManagedDir = canonical.path.startsWith(receiptsDir.path + File.separator) ||
                canonical.path.startsWith(avatarsDir.path + File.separator)
            if (inManagedDir && canonical.exists()) {
                canonical.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun sanitizeImportedReceiptUri(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return try {
            val candidatePath = if (raw.startsWith("file://", ignoreCase = true)) {
                Uri.parse(raw).path ?: return null
            } else if (raw.contains("://")) {
                // Reject external http/https/content URIs from untrusted JSON imports
                return null
            } else {
                raw
            }
            val receiptsDir = File(context.filesDir, "receipts").canonicalFile
            val candidateFile = File(candidatePath).canonicalFile
            if (candidateFile.path.startsWith(receiptsDir.path + File.separator)) {
                candidateFile.path
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun addCustomer(
        name: String,
        phone: String,
        partyType: String,
        address: String = "",
        avatarColorHex: Long = 0xFF0091EA,
        photoUri: String? = null
    ): Long = dbMutex.withLock {
        val now = System.currentTimeMillis()
        val id = dao.insertCustomer(
            CustomerEntity(
                name = name.trim(),
                phone = phone.trim(),
                partyType = partyType,
                address = address.trim(),
                avatarColorHex = avatarColorHex,
                photoUri = photoUri?.takeIf { it.isNotBlank() },
                createdAt = now,
                updatedAt = now,
                uuid = UUID.randomUUID().toString()
            )
        )
        markPendingCloudSync()
        id
    }

    suspend fun addCustomerWithOpeningTransactions(
        name: String,
        phone: String,
        partyType: String,
        address: String = "",
        avatarColorHex: Long = 0xFF0091EA,
        photoUri: String? = null,
        openingDebit: Double = 0.0,
        openingCredit: Double = 0.0,
        openingCategory: String = "Opening Balance",
        openingNote: String = ""
    ): Long = dbMutex.withLock {
        val now = System.currentTimeMillis()
        val customer = CustomerEntity(
            name = name.trim(),
            phone = phone.trim(),
            partyType = partyType,
            address = address.trim(),
            avatarColorHex = avatarColorHex,
            photoUri = photoUri?.takeIf { it.isNotBlank() },
            createdAt = now,
            updatedAt = now,
            uuid = UUID.randomUUID().toString()
        )
        val openings = mutableListOf<TransactionEntity>()
        if (MoneyMath.isValidPositiveAmount(openingDebit)) {
            openings.add(
                TransactionEntity(
                    customerId = 0L,
                    type = "DEBIT",
                    amount = MoneyMath.roundCurrency(openingDebit),
                    category = openingCategory,
                    paymentMethod = "CASH",
                    note = openingNote,
                    timestamp = now,
                    updatedAt = now,
                    uuid = UUID.randomUUID().toString()
                )
            )
        }
        if (MoneyMath.isValidPositiveAmount(openingCredit)) {
            openings.add(
                TransactionEntity(
                    customerId = 0L,
                    type = "CREDIT",
                    amount = MoneyMath.roundCurrency(openingCredit),
                    category = openingCategory,
                    paymentMethod = "CASH",
                    note = openingNote,
                    timestamp = now + 1L,
                    updatedAt = now + 1L,
                    uuid = UUID.randomUUID().toString()
                )
            )
        }
        val id = dao.insertCustomerWithOpeningTransactions(customer, openings)
        markPendingCloudSync()
        id
    }

    suspend fun updateCustomer(customer: CustomerEntity) = dbMutex.withLock {
        val existing = dao.getCustomerByIdSnapshot(customer.id)
        if (existing != null && existing.photoUri != customer.photoUri) {
            deleteManagedInternalFileIfUnused(existing.photoUri)
        }
        dao.updateCustomer(
            customer.copy(
                name = customer.name.trim(),
                phone = customer.phone.trim(),
                address = customer.address.trim(),
                updatedAt = System.currentTimeMillis(),
                uuid = customer.uuid.ifBlank { UUID.randomUUID().toString() }
            )
        )
        markPendingCloudSync()
    }

    suspend fun updateCustomerPhoto(customerId: Long, photoUri: String?) = dbMutex.withLock {
        val existing = dao.getCustomerByIdSnapshot(customerId) ?: return@withLock
        val normalized = photoUri?.takeIf { it.isNotBlank() }
        if (existing.photoUri != normalized) {
            deleteManagedInternalFileIfUnused(existing.photoUri)
        }
        dao.updateCustomerPhotoUri(
            customerId = customerId,
            photoUri = normalized,
            updatedAt = System.currentTimeMillis()
        )
        // Customer photos are device-local only and do not need cloud sync.
    }

    suspend fun deleteCustomer(customerId: Long) = dbMutex.withLock {
        val existingCustomer = dao.getCustomerByIdSnapshot(customerId)
        val existingTxs = dao.getAllTransactionsSnapshot().filter { it.customerId == customerId }
        dao.deleteCustomerById(customerId)
        deleteManagedInternalFileIfUnused(existingCustomer?.photoUri)
        existingTxs.forEach { deleteManagedInternalFileIfUnused(it.receiptUri) }

        context.dataStore.edit { prefs ->
            val custIds = decodeLongSet(prefs[Keys.PENDING_DELETED_CUSTOMER_IDS])
            custIds.add(customerId)
            prefs[Keys.PENDING_DELETED_CUSTOMER_IDS] = JSONArray(custIds.toList()).toString()

            val custUuid = existingCustomer?.uuid?.takeIf { it.isNotBlank() }
            if (custUuid != null) {
                val custUuids = decodeStringSet(prefs[Keys.PENDING_DELETED_CUSTOMER_UUIDS])
                custUuids.add(custUuid)
                prefs[Keys.PENDING_DELETED_CUSTOMER_UUIDS] = JSONArray(custUuids.toList()).toString()
            }

            if (existingTxs.isNotEmpty()) {
                val txIds = decodeLongSet(prefs[Keys.PENDING_DELETED_TX_IDS])
                val txUuids = decodeStringSet(prefs[Keys.PENDING_DELETED_TX_UUIDS])
                existingTxs.forEach { tx ->
                    txIds.add(tx.id)
                    if (tx.uuid.isNotBlank()) txUuids.add(tx.uuid)
                }
                prefs[Keys.PENDING_DELETED_TX_IDS] = JSONArray(txIds.toList()).toString()
                prefs[Keys.PENDING_DELETED_TX_UUIDS] = JSONArray(txUuids.toList()).toString()
            }
        }
        markPendingCloudSync()
    }

    suspend fun addTransaction(
        customerId: Long,
        type: String,
        amount: Double,
        category: String,
        paymentMethod: String,
        note: String,
        receiptUri: String?,
        timestamp: Long = System.currentTimeMillis()
    ): Long = dbMutex.withLock {
        val normalizedType = MoneyMath.normalizeTxType(type)
            ?: throw IllegalArgumentException("Invalid transaction type: $type")
        if (!MoneyMath.isValidPositiveAmount(amount)) {
            throw IllegalArgumentException("Invalid transaction amount: $amount")
        }
        val now = System.currentTimeMillis()
        val customer = dao.getCustomerByIdSnapshot(customerId)
        val initialSyncStatus = when (customer?.sharedLinkStatus) {
            "LINKED" -> "PENDING"
            "WEB_ONLY", "PENDING_ACCEPT" -> "CONFIRMED"
            else -> "LOCAL"
        }
        val txId = dao.insertTransactionAndTouchCustomer(
            transaction = TransactionEntity(
                customerId = customerId,
                type = normalizedType,
                amount = MoneyMath.roundCurrency(amount),
                category = category.trim(),
                paymentMethod = paymentMethod.trim(),
                note = note.trim(),
                receiptUri = receiptUri?.takeIf { it.isNotBlank() },
                timestamp = timestamp,
                updatedAt = now,
                uuid = UUID.randomUUID().toString(),
                syncStatus = initialSyncStatus,
                addedByRemote = false
            ),
            updatedAt = now
        )
        markPendingCloudSync()
        txId
    }

    suspend fun updateTransaction(
        transactionId: Long,
        customerId: Long,
        type: String,
        amount: Double,
        category: String,
        paymentMethod: String,
        note: String,
        receiptUri: String?,
        timestamp: Long
    ) = dbMutex.withLock {
        val normalizedType = MoneyMath.normalizeTxType(type)
            ?: throw IllegalArgumentException("Invalid transaction type: $type")
        if (!MoneyMath.isValidPositiveAmount(amount)) {
            throw IllegalArgumentException("Invalid transaction amount: $amount")
        }
        val existing = dao.getTransactionByIdSnapshot(transactionId)
        val cleanReceipt = receiptUri?.takeIf { it.isNotBlank() }
        if (existing != null && existing.receiptUri != cleanReceipt) {
            deleteManagedInternalFileIfUnused(existing.receiptUri)
        }
        val now = System.currentTimeMillis()
        val customer = dao.getCustomerByIdSnapshot(customerId)
        val nextSyncStatus = when (customer?.sharedLinkStatus) {
            "LINKED" -> "PENDING"
            "WEB_ONLY", "PENDING_ACCEPT" -> "CONFIRMED"
            else -> existing?.syncStatus ?: "LOCAL"
        }
        dao.updateTransactionAndTouchCustomer(
            transaction = TransactionEntity(
                id = transactionId,
                customerId = customerId,
                type = normalizedType,
                amount = MoneyMath.roundCurrency(amount),
                category = category.trim(),
                paymentMethod = paymentMethod.trim(),
                note = note.trim(),
                receiptUri = cleanReceipt,
                timestamp = timestamp,
                updatedAt = now,
                uuid = existing?.uuid?.ifBlank { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString(),
                syncStatus = nextSyncStatus,
                addedByRemote = existing?.addedByRemote ?: false
            ),
            updatedAt = now
        )
        markPendingCloudSync()
    }

    suspend fun deleteTransaction(transactionId: Long) = dbMutex.withLock {
        val existing = dao.getTransactionByIdSnapshot(transactionId)
        dao.deleteTransactionById(transactionId)
        deleteManagedInternalFileIfUnused(existing?.receiptUri)
        if (existing != null) {
            dao.touchCustomerUpdatedAt(existing.customerId, System.currentTimeMillis())
        }
        context.dataStore.edit { prefs ->
            val txIds = decodeLongSet(prefs[Keys.PENDING_DELETED_TX_IDS])
            txIds.add(transactionId)
            prefs[Keys.PENDING_DELETED_TX_IDS] = JSONArray(txIds.toList()).toString()
            val txUuid = existing?.uuid?.takeIf { it.isNotBlank() }
            if (txUuid != null) {
                val txUuids = decodeStringSet(prefs[Keys.PENDING_DELETED_TX_UUIDS])
                txUuids.add(txUuid)
                prefs[Keys.PENDING_DELETED_TX_UUIDS] = JSONArray(txUuids.toList()).toString()
            }
        }
        markPendingCloudSync()
    }

    private suspend fun markPendingCloudSync() {
        context.dataStore.edit { prefs ->
            val nextVersion = (prefs[Keys.LOCAL_MUTATION_VERSION] ?: 0L) + 1L
            prefs[Keys.LOCAL_MUTATION_VERSION] = nextVersion
            val hasDoc = !prefs[Keys.SYNCED_GOOGLE_DOC_ID].isNullOrBlank()
            val hasSheet = !prefs[Keys.SYNCED_GOOGLE_SHEET_ID].isNullOrBlank()
            if (hasDoc || hasSheet) {
                prefs[Keys.HAS_PENDING_CLOUD_SYNC] = true
            }
        }
    }

    suspend fun setPendingCloudSync(pending: Boolean, errorMessage: String = "") {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_PENDING_CLOUD_SYNC] = pending
            prefs[Keys.LAST_SYNC_ERROR] = errorMessage
        }
    }

    suspend fun updateLanguage(lang: String) {
        val normalized = if (lang.equals("EN", ignoreCase = true)) "EN" else "BN"
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = normalized
        }
    }

    suspend fun updateOwnerProfilePhoto(photoUri: String) {
        val trimmed = photoUri.trim()
        val old = settingsFlow.first().profilePhotoUri
        if (old != trimmed) {
            deleteManagedInternalFileIfUnused(old)
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.PROFILE_PHOTO_URI] = trimmed
        }
    }

    suspend fun updateGooglePhotoUrl(googlePhotoUrl: String) {
        val clean = googlePhotoUrl.trim()
        if (clean.isNotEmpty() && !clean.startsWith("https://", ignoreCase = true)) return
        context.dataStore.edit { prefs ->
            prefs[Keys.GOOGLE_PHOTO_URL] = clean
        }
    }

    suspend fun updateBusinessSettings(
        businessName: String,
        ownerPhone: String,
        currencySymbol: String,
        accountType: String? = null
    ) {
        context.dataStore.edit { prefs ->
            if (accountType != null) {
                prefs[Keys.ACCOUNT_TYPE] = accountType
            }
            prefs[Keys.BUSINESS_NAME] = businessName.trim()
            prefs[Keys.OWNER_PHONE] = ownerPhone.trim()
            prefs[Keys.CURRENCY_SYMBOL] = currencySymbol.trim().ifEmpty { "৳" }
            prefs[Keys.IS_SETUP_COMPLETED] = true
        }
    }

    suspend fun updateAccountType(accountType: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCOUNT_TYPE] = accountType
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    suspend fun completeInitialSetup(
        businessName: String,
        ownerPhone: String,
        currencySymbol: String,
        language: String,
        accountType: String = "BUSINESS"
    ) {
        val normalizedLang = if (language.equals("EN", ignoreCase = true)) "EN" else "BN"
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCOUNT_TYPE] = accountType
            prefs[Keys.BUSINESS_NAME] = businessName.trim()
            prefs[Keys.OWNER_PHONE] = ownerPhone.trim()
            prefs[Keys.CURRENCY_SYMBOL] = currencySymbol.trim().ifEmpty { "৳" }
            prefs[Keys.LANGUAGE] = normalizedLang
            prefs[Keys.IS_SETUP_COMPLETED] = true
        }
    }

    suspend fun toggleThemeMode(useDarkGlass: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_DARK_GLASS] = useDarkGlass
        }
    }

    suspend fun setShowCardQuickActions(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_CARD_QUICK_ACTIONS] = enabled
        }
    }

    suspend fun updateGoogleDocsSyncInfo(
        docId: String,
        syncedAtMillis: Long = System.currentTimeMillis(),
        revisionId: String = "",
        syncedMutationVersion: Long? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SYNCED_GOOGLE_DOC_ID] = docId.trim()
            if (syncedAtMillis > 0L) {
                prefs[Keys.LAST_SYNCED_AT_MILLIS] = syncedAtMillis
                val localVer = prefs[Keys.LOCAL_MUTATION_VERSION] ?: 0L
                val ackVer = syncedMutationVersion ?: localVer
                prefs[Keys.LAST_DOCS_SYNCED_VERSION] = maxOf(prefs[Keys.LAST_DOCS_SYNCED_VERSION] ?: 0L, ackVer)
                val sheetId = prefs[Keys.SYNCED_GOOGLE_SHEET_ID] ?: ""
                val sheetAckVer = prefs[Keys.LAST_SHEETS_SYNCED_VERSION] ?: 0L
                val sheetsUpToDate = sheetId.isBlank() || sheetAckVer >= localVer
                if (ackVer >= localVer && sheetsUpToDate) {
                    prefs[Keys.HAS_PENDING_CLOUD_SYNC] = false
                }
                prefs[Keys.LAST_SYNC_ERROR] = ""
            }
            if (revisionId.isNotBlank()) {
                prefs[Keys.LAST_SYNCED_DOC_REVISION_ID] = revisionId.trim()
            }
        }
    }

    suspend fun updateGoogleSheetsSyncInfo(
        sheetId: String,
        syncedAtMillis: Long = System.currentTimeMillis(),
        syncedMutationVersion: Long? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SYNCED_GOOGLE_SHEET_ID] = sheetId.trim()
            if (syncedAtMillis > 0L) {
                prefs[Keys.LAST_SHEET_SYNCED_AT_MILLIS] = syncedAtMillis
                val localVer = prefs[Keys.LOCAL_MUTATION_VERSION] ?: 0L
                val ackVer = syncedMutationVersion ?: localVer
                prefs[Keys.LAST_SHEETS_SYNCED_VERSION] = maxOf(prefs[Keys.LAST_SHEETS_SYNCED_VERSION] ?: 0L, ackVer)
                val docId = prefs[Keys.SYNCED_GOOGLE_DOC_ID] ?: ""
                val docAckVer = prefs[Keys.LAST_DOCS_SYNCED_VERSION] ?: 0L
                val docsUpToDate = docId.isBlank() || docAckVer >= localVer
                if (ackVer >= localVer && docsUpToDate) {
                    prefs[Keys.HAS_PENDING_CLOUD_SYNC] = false
                }
                prefs[Keys.LAST_SYNC_ERROR] = ""
            }
        }
    }

    suspend fun setAutoSyncGoogleDocs(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_SYNC_GOOGLE_DOCS] = enabled
        }
    }

    suspend fun addCustomCategory(newCategory: String, @Suppress("UNUSED_PARAMETER") currentCategories: List<String> = emptyList()) {
        val trimmed = newCategory.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { prefs ->
            val base = decodeStringList(prefs[Keys.CUSTOM_CATEGORIES], emptyList())
            if (base.any { it.equals(trimmed, ignoreCase = true) }) return@edit
            prefs[Keys.CUSTOM_CATEGORIES] = encodeStringList(base + trimmed)
        }
    }

    suspend fun removeCustomCategory(category: String, @Suppress("UNUSED_PARAMETER") currentCategories: List<String> = emptyList()) {
        context.dataStore.edit { prefs ->
            val base = decodeStringList(prefs[Keys.CUSTOM_CATEGORIES], emptyList())
            prefs[Keys.CUSTOM_CATEGORIES] = encodeStringList(base.filterNot { it == category })
        }
    }

    suspend fun clearAllCategories() {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_CATEGORIES] = "[]"
        }
    }

    suspend fun addPaymentMethod(newMethod: String) {
        val trimmed = newMethod.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { prefs ->
            val base = decodeStringList(prefs[Keys.PAYMENT_METHODS], DEFAULT_PAYMENT_METHODS)
            val alreadyExists = base.any { existing ->
                existing.equals(trimmed, ignoreCase = true) ||
                    com.example.ui.LocalizationProvider.paymentMethodLabel(existing, true).equals(trimmed, ignoreCase = true) ||
                    com.example.ui.LocalizationProvider.paymentMethodLabel(existing, false).equals(trimmed, ignoreCase = true)
            }
            if (alreadyExists) return@edit
            prefs[Keys.PAYMENT_METHODS] = encodeStringList(base + trimmed)
        }
    }

    suspend fun removePaymentMethod(method: String) {
        context.dataStore.edit { prefs ->
            val base = decodeStringList(prefs[Keys.PAYMENT_METHODS], DEFAULT_PAYMENT_METHODS)
            prefs[Keys.PAYMENT_METHODS] = encodeStringList(base.filterNot { it == method })
        }
    }

    suspend fun clearAllPaymentMethods() {
        context.dataStore.edit { prefs ->
            prefs[Keys.PAYMENT_METHODS] = "[]"
        }
    }

    suspend fun exportBackupJson(
        currentSettings: AppSettings,
        includeLocalReceiptPaths: Boolean = false,
        prettyPrint: Boolean = false,
        includeExportedAt: Boolean = true
    ): String = withContext(Dispatchers.Default) {
        val (customers, transactions) = dbMutex.withLock {
            dao.getConsistentSnapshot()
        }

        val root = JSONObject()
        root.put("app", "TallyKhata Pro")
        root.put("version", 2)
        if (includeExportedAt) {
            root.put("exportedAt", System.currentTimeMillis())
        }

        val settingsJson = JSONObject().apply {
            put("accountType", currentSettings.accountType)
            put("businessName", currentSettings.businessName)
            put("ownerPhone", currentSettings.ownerPhone)
            put("currencySymbol", currentSettings.currencySymbol)
            put("language", currentSettings.language)
            put("customCategories", JSONArray(currentSettings.customCategories))
            put("paymentMethods", JSONArray(currentSettings.paymentMethods))
        }
        root.put("settings", settingsJson)

        val customersArray = JSONArray()
        customers.forEach { c ->
            customersArray.put(
                JSONObject().apply {
                    put("id", c.id)
                    if (c.uuid.isNotBlank()) put("uuid", c.uuid)
                    put("name", c.name)
                    put("phone", c.phone)
                    put("partyType", c.partyType)
                    put("address", c.address)
                    put("avatarColorHex", c.avatarColorHex)
                    put("createdAt", c.createdAt)
                    put("updatedAt", c.updatedAt)
                    if (!c.sharedLedgerId.isNullOrBlank()) put("sharedLedgerId", c.sharedLedgerId)
                    if (!c.sharedInviteCode.isNullOrBlank()) put("sharedInviteCode", c.sharedInviteCode)
                    if (!c.sharedViewToken.isNullOrBlank()) put("sharedViewToken", c.sharedViewToken)
                    if (c.sharedLinkStatus != "LOCAL") put("sharedLinkStatus", c.sharedLinkStatus)
                }
            )
        }
        root.put("customers", customersArray)

        val transactionsArray = JSONArray()
        transactions.forEach { t ->
            val cleanAmount = if (MoneyMath.isValidPositiveAmount(t.amount)) {
                MoneyMath.roundCurrency(t.amount)
            } else {
                0.0
            }
            val cleanType = MoneyMath.normalizeTxType(t.type) ?: "DEBIT"
            transactionsArray.put(
                JSONObject().apply {
                    put("id", t.id)
                    if (t.uuid.isNotBlank()) put("uuid", t.uuid)
                    put("customerId", t.customerId)
                    put("type", cleanType)
                    put("amount", cleanAmount)
                    put("category", t.category)
                    put("paymentMethod", t.paymentMethod)
                    put("note", t.note)
                    if (includeLocalReceiptPaths && !t.receiptUri.isNullOrBlank()) {
                        put("receiptUri", t.receiptUri)
                    } else {
                        put("receiptUri", JSONObject.NULL)
                    }
                    put("timestamp", t.timestamp)
                    put("updatedAt", t.updatedAt)
                    if (t.syncStatus != "LOCAL") put("syncStatus", t.syncStatus)
                    if (t.addedByRemote) put("addedByRemote", true)
                }
            )
        }
        root.put("transactions", transactionsArray)

        if (prettyPrint) root.toString(2) else root.toString()
    }

    suspend fun importBackupJson(
        jsonContent: String,
        excludedCustomerIds: Set<Long> = emptySet(),
        excludedTxIds: Set<Long> = emptySet(),
        preserveLocalNewerThanMillis: Long = 0L,
        excludedCustomerUuids: Set<String> = emptySet(),
        excludedTxUuids: Set<String> = emptySet()
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.Default) {
        dbMutex.withLock {
            try {
                val cleanJson = GoogleDocsSyncService.extractSyncJsonFromText(jsonContent)
                    ?: run {
                        val normalized = GoogleDocsSyncService.normalizeDocJsonText(jsonContent)
                        val firstBrace = normalized.indexOf('{')
                        val lastBrace = normalized.lastIndexOf('}')
                        if (firstBrace >= 0 && lastBrace > firstBrace) {
                            normalized.substring(firstBrace, lastBrace + 1).trim()
                        } else {
                            normalized.trim()
                        }
                    }

                val root = JSONObject(cleanJson)
                val customersJson = root.optJSONArray("customers") ?: JSONArray()
                val transactionsJson = root.optJSONArray("transactions") ?: JSONArray()

                val (existingLocalCustomers, existingLocalTransactions) = dao.getConsistentSnapshot()

                val localPhotoByUuid = existingLocalCustomers.mapNotNull { c ->
                    val photo = c.photoUri?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val uuid = c.uuid.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    uuid to photo
                }.toMap()
                val localPhotoByPhoneIdentity = existingLocalCustomers.mapNotNull { c ->
                    val photo = c.photoUri?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    if (c.phone.isBlank()) return@mapNotNull null
                    "${c.name.trim().lowercase()}_${c.phone.trim()}" to photo
                }.toMap()
                val localPhotoByIdAndName = existingLocalCustomers.mapNotNull { c ->
                    val photo = c.photoUri?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    (c.id to c.name.trim().lowercase()) to photo
                }.toMap()

                val customers = mutableListOf<CustomerEntity>()
                val usedCustomerIds = mutableSetOf<Long>()
                val remappedCustomerId = mutableMapOf<Long, Long>()
                var maxCustomerId = 0L

                for (i in 0 until customersJson.length()) {
                    val obj = customersJson.optJSONObject(i) ?: continue
                    val rawId = obj.optLong("id", 0L)
                    val uuid = obj.optString("uuid", "").trim().ifBlank { UUID.randomUUID().toString() }
                    var resolvedId = if (rawId > 0L) rawId else (maxCustomerId + 1L)
                    while (resolvedId in usedCustomerIds) {
                        resolvedId = ++maxCustomerId
                    }
                    if (resolvedId > maxCustomerId) maxCustomerId = resolvedId

                    if (resolvedId in excludedCustomerIds || rawId in excludedCustomerIds || uuid in excludedCustomerUuids) {
                        continue
                    }
                    usedCustomerIds.add(resolvedId)
                    if (rawId >= 0L && rawId !in remappedCustomerId) {
                        remappedCustomerId[rawId] = resolvedId
                    }

                    val cName = obj.optString("name", "Customer").trim().ifEmpty { "Customer" }
                    val cPhone = obj.optString("phone", "").trim()
                    val preservedPhoto = localPhotoByUuid[uuid]
                        ?: if (cPhone.isNotBlank()) localPhotoByPhoneIdentity["${cName.lowercase()}_$cPhone"] else null
                        ?: localPhotoByIdAndName[resolvedId to cName.lowercase()]

                    val created = obj.optLong("createdAt", System.currentTimeMillis())
                    val updated = obj.optLong("updatedAt", created)
                    customers.add(
                        CustomerEntity(
                            id = resolvedId,
                            name = cName,
                            phone = cPhone,
                            partyType = obj.optString("partyType", "CUSTOMER").ifBlank { "CUSTOMER" },
                            address = obj.optString("address", "").trim(),
                            avatarColorHex = obj.optLong("avatarColorHex", 0xFF0091EA),
                            photoUri = preservedPhoto,
                            createdAt = created,
                            updatedAt = updated,
                            uuid = uuid,
                            sharedLedgerId = obj.optString("sharedLedgerId", "").takeIf { it.isNotBlank() && it != "null" },
                            sharedInviteCode = obj.optString("sharedInviteCode", "").takeIf { it.isNotBlank() && it != "null" },
                            sharedViewToken = obj.optString("sharedViewToken", "").takeIf { it.isNotBlank() && it != "null" },
                            sharedLinkStatus = obj.optString("sharedLinkStatus", "LOCAL").ifBlank { "LOCAL" }
                        )
                    )
                }

                val transactions = mutableListOf<TransactionEntity>()
                val usedTxIds = mutableSetOf<Long>()
                var maxTxId = 0L

                for (i in 0 until transactionsJson.length()) {
                    val obj = transactionsJson.optJSONObject(i) ?: continue
                    val rawCustId = obj.optLong("customerId", -1L)
                    val resolvedCustId = remappedCustomerId[rawCustId]
                        ?: if (rawCustId > 0L) rawCustId else continue

                    val rawTxId = obj.optLong("id", 0L)
                    val uuid = obj.optString("uuid", "").trim().ifBlank { UUID.randomUUID().toString() }
                    var resolvedTxId = if (rawTxId > 0L) rawTxId else (maxTxId + 1L)
                    while (resolvedTxId in usedTxIds) {
                        resolvedTxId = ++maxTxId
                    }
                    if (resolvedTxId > maxTxId) maxTxId = resolvedTxId

                    if (resolvedTxId in excludedTxIds || rawTxId in excludedTxIds ||
                        resolvedCustId in excludedCustomerIds || rawCustId in excludedCustomerIds ||
                        uuid in excludedTxUuids
                    ) {
                        continue
                    }

                    val normalizedType = MoneyMath.normalizeTxType(obj.optString("type", "DEBIT").ifBlank { "DEBIT" })
                        ?: continue
                    val rawAmount = obj.optDouble("amount", Double.NaN)
                    if (!MoneyMath.isValidPositiveAmount(rawAmount)) continue

                    usedTxIds.add(resolvedTxId)
                    val rawReceipt = if (obj.isNull("receiptUri")) null else obj.optString("receiptUri")
                    val safeReceipt = sanitizeImportedReceiptUri(rawReceipt)
                    val ts = obj.optLong("timestamp", System.currentTimeMillis())
                    val updated = obj.optLong("updatedAt", ts)

                    transactions.add(
                        TransactionEntity(
                            id = resolvedTxId,
                            customerId = resolvedCustId,
                            type = normalizedType,
                            amount = MoneyMath.roundCurrency(rawAmount),
                            category = obj.optString("category", "").trim(),
                            paymentMethod = obj.optString("paymentMethod", "").trim(),
                            note = obj.optString("note", "").trim(),
                            receiptUri = safeReceipt,
                            timestamp = ts,
                            updatedAt = updated,
                            uuid = uuid,
                            syncStatus = obj.optString("syncStatus", "LOCAL").ifBlank { "LOCAL" },
                            addedByRemote = obj.optBoolean("addedByRemote", false)
                        )
                    )
                }

                // Parse optional settings payload BEFORE mutating DataStore or Room
                val settingsObj = root.optJSONObject("settings")
                val currentPrefs = context.dataStore.data.first()
                val lastSyncMillis = if (preserveLocalNewerThanMillis > 0L) {
                    preserveLocalNewerThanMillis
                } else {
                    maxOf(
                        currentPrefs[Keys.LAST_SYNCED_AT_MILLIS] ?: 0L,
                        currentPrefs[Keys.LAST_SHEET_SYNCED_AT_MILLIS] ?: 0L
                    )
                }

                // Merge unsynced local customers & transactions
                val localCustomers = existingLocalCustomers.filter {
                    it.id !in excludedCustomerIds && it.uuid !in excludedCustomerUuids
                }
                val localTransactions = existingLocalTransactions.filter {
                    it.id !in excludedTxIds && it.customerId !in excludedCustomerIds &&
                        it.uuid !in excludedTxUuids
                }

                val cloudCustomerIds = customers.map { it.id }.toMutableSet()
                val cloudCustomersBySharedLedgerId = customers.filter { !it.sharedLedgerId.isNullOrBlank() }
                    .associateBy { it.sharedLedgerId!! }.toMutableMap()
                val cloudCustomersByUuid = customers.filter { it.uuid.isNotBlank() }
                    .associateBy { it.uuid }.toMutableMap()
                val cloudCustomersByNormalizedPhone = customers.mapNotNull { cust ->
                    val norm = PartySyncService.normalizePhoneNumber(cust.phone)
                    if (norm.length >= 7) norm to cust else null
                }.toMap().toMutableMap()
                val cloudCustomersByPhoneIdentity = customers.filter { it.phone.isNotBlank() }
                    .associateBy { "${it.name.trim().lowercase()}_${it.phone.trim()}" }.toMutableMap()
                val cloudCustomersByIdAndName = customers
                    .associateBy { it.id to it.name.trim().lowercase() }.toMutableMap()
                val localToMergedCustomerId = mutableMapOf<Long, Long>()

                for (localCustomer in localCustomers) {
                    val normLocalPhone = PartySyncService.normalizePhoneNumber(localCustomer.phone)
                    val phoneIdentityKey = "${localCustomer.name.trim().lowercase()}_${localCustomer.phone.trim()}"
                    val existingCloud = (localCustomer.sharedLedgerId?.takeIf { it.isNotBlank() }?.let { cloudCustomersBySharedLedgerId[it] })
                        ?: (localCustomer.uuid.takeIf { it.isNotBlank() }?.let { cloudCustomersByUuid[it] })
                        ?: (if (normLocalPhone.length >= 7) cloudCustomersByNormalizedPhone[normLocalPhone] else null)
                        ?: (if (localCustomer.phone.isNotBlank()) cloudCustomersByPhoneIdentity[phoneIdentityKey] else null)
                        ?: cloudCustomersByIdAndName[localCustomer.id to localCustomer.name.trim().lowercase()]

                    if (existingCloud != null) {
                        localToMergedCustomerId[localCustomer.id] = existingCloud.id
                        if (localCustomer.updatedAt > existingCloud.updatedAt) {
                            val updatedCust = existingCloud.copy(
                                name = localCustomer.name,
                                phone = localCustomer.phone,
                                partyType = localCustomer.partyType,
                                address = localCustomer.address,
                                avatarColorHex = localCustomer.avatarColorHex,
                                photoUri = localCustomer.photoUri ?: existingCloud.photoUri,
                                updatedAt = localCustomer.updatedAt,
                                sharedLedgerId = existingCloud.sharedLedgerId ?: localCustomer.sharedLedgerId,
                                sharedInviteCode = existingCloud.sharedInviteCode ?: localCustomer.sharedInviteCode,
                                sharedViewToken = existingCloud.sharedViewToken ?: localCustomer.sharedViewToken,
                                sharedLinkStatus = if (existingCloud.sharedLinkStatus != "LOCAL") {
                                    existingCloud.sharedLinkStatus
                                } else {
                                    localCustomer.sharedLinkStatus
                                }
                            )
                            val idx = customers.indexOfFirst { it.id == existingCloud.id }
                            if (idx >= 0) customers[idx] = updatedCust
                            updatedCust.sharedLedgerId?.takeIf { it.isNotBlank() }?.let {
                                cloudCustomersBySharedLedgerId[it] = updatedCust
                            }
                            if (updatedCust.uuid.isNotBlank()) cloudCustomersByUuid[updatedCust.uuid] = updatedCust
                            val normUpdatedPhone = PartySyncService.normalizePhoneNumber(updatedCust.phone)
                            if (normUpdatedPhone.length >= 7) {
                                cloudCustomersByNormalizedPhone[normUpdatedPhone] = updatedCust
                            }
                            if (updatedCust.phone.isNotBlank()) {
                                cloudCustomersByPhoneIdentity["${updatedCust.name.trim().lowercase()}_${updatedCust.phone.trim()}"] = updatedCust
                            }
                            cloudCustomersByIdAndName[updatedCust.id to updatedCust.name.trim().lowercase()] = updatedCust
                        }
                    } else if (lastSyncMillis == 0L || localCustomer.updatedAt > lastSyncMillis || localCustomer.createdAt > lastSyncMillis) {
                        val newId = if (localCustomer.id !in cloudCustomerIds) {
                            localCustomer.id
                        } else {
                            ++maxCustomerId
                        }
                        val mergedCust = localCustomer.copy(
                            id = newId,
                            uuid = localCustomer.uuid.ifBlank { UUID.randomUUID().toString() }
                        )
                        customers.add(mergedCust)
                        cloudCustomerIds.add(newId)
                        mergedCust.sharedLedgerId?.takeIf { it.isNotBlank() }?.let {
                            cloudCustomersBySharedLedgerId[it] = mergedCust
                        }
                        cloudCustomersByUuid[mergedCust.uuid] = mergedCust
                        if (normLocalPhone.length >= 7) {
                            cloudCustomersByNormalizedPhone[normLocalPhone] = mergedCust
                        }
                        if (mergedCust.phone.isNotBlank()) {
                            cloudCustomersByPhoneIdentity[phoneIdentityKey] = mergedCust
                        }
                        cloudCustomersByIdAndName[mergedCust.id to mergedCust.name.trim().lowercase()] = mergedCust
                        localToMergedCustomerId[localCustomer.id] = newId
                    }
                }

                val cloudTxByUuid = transactions.filter { it.uuid.isNotBlank() }
                    .associateBy { it.uuid }.toMutableMap()
                val cloudTxKeys = transactions.map {
                    "${it.customerId}_${it.type}_${MoneyMath.roundCurrency(it.amount)}_${it.timestamp}_${it.note}"
                }.toMutableSet()
                val cloudTxIds = transactions.map { it.id }.toMutableSet()

                for (localTx in localTransactions) {
                    if (!MoneyMath.isValidPositiveAmount(localTx.amount)) continue
                    val normalizedLocalType = MoneyMath.normalizeTxType(localTx.type) ?: continue
                    val targetCustomerId = localToMergedCustomerId[localTx.customerId]
                        ?: localTx.customerId.takeIf { it in cloudCustomerIds }
                        ?: continue

                    val localUuid = localTx.uuid.takeIf { it.isNotBlank() }
                    val existingByUuid = localUuid?.let { cloudTxByUuid[it] }
                    if (existingByUuid != null) {
                        if (localTx.updatedAt > existingByUuid.updatedAt) {
                            val updatedTx = existingByUuid.copy(
                                customerId = targetCustomerId,
                                type = normalizedLocalType,
                                amount = MoneyMath.roundCurrency(localTx.amount),
                                category = localTx.category,
                                paymentMethod = localTx.paymentMethod,
                                note = localTx.note,
                                receiptUri = localTx.receiptUri ?: existingByUuid.receiptUri,
                                timestamp = localTx.timestamp,
                                updatedAt = localTx.updatedAt,
                                syncStatus = if (existingByUuid.syncStatus != "LOCAL") {
                                    existingByUuid.syncStatus
                                } else {
                                    localTx.syncStatus
                                },
                                addedByRemote = existingByUuid.addedByRemote || localTx.addedByRemote
                            )
                            val idx = transactions.indexOfFirst { it.id == existingByUuid.id }
                            if (idx >= 0) transactions[idx] = updatedTx
                            cloudTxByUuid[updatedTx.uuid] = updatedTx
                        }
                        continue
                    }

                    val key = "${targetCustomerId}_${normalizedLocalType}_${MoneyMath.roundCurrency(localTx.amount)}_${localTx.timestamp}_${localTx.note}"
                    val localWasTouchedAfterSync = lastSyncMillis == 0L ||
                        localTx.updatedAt > lastSyncMillis ||
                        localTx.timestamp > lastSyncMillis
                    if (key !in cloudTxKeys && localWasTouchedAfterSync) {
                        val ensuredId = if (localTx.id !in cloudTxIds) localTx.id else ++maxTxId
                        val newTx = localTx.copy(
                            id = ensuredId,
                            customerId = targetCustomerId,
                            type = normalizedLocalType,
                            amount = MoneyMath.roundCurrency(localTx.amount),
                            uuid = localUuid ?: UUID.randomUUID().toString()
                        )
                        transactions.add(newTx)
                        cloudTxIds.add(ensuredId)
                        cloudTxKeys.add(key)
                        cloudTxByUuid[newTx.uuid] = newTx
                    }
                }

                // Guarantee foreign-key integrity before replacing database
                val validCustomerIds = customers.map { it.id }.toSet()
                val safeTransactions = transactions.filter { it.customerId in validCustomerIds }

                // Atomic Room replacement FIRST
                dao.replaceFullDatabase(customers, safeTransactions)

                // Update DataStore settings ONLY after Room replacement succeeded
                if (settingsObj != null) {
                    val accType = settingsObj.optString("accountType", "BUSINESS").ifBlank { "BUSINESS" }
                    val bName = settingsObj.optString("businessName")
                    val oPhone = settingsObj.optString("ownerPhone")
                    val cSymbol = settingsObj.optString("currencySymbol")
                    val lang = settingsObj.optString("language")
                    val catsArray = settingsObj.optJSONArray("customCategories")
                    val importedCats = mutableListOf<String>()
                    if (catsArray != null) {
                        for (idx in 0 until catsArray.length()) {
                            val c = catsArray.optString(idx).trim()
                            if (c.isNotEmpty() && c !in importedCats) importedCats.add(c)
                        }
                    }
                    val methodsArray = settingsObj.optJSONArray("paymentMethods")
                    val importedMethods = mutableListOf<String>()
                    if (methodsArray != null) {
                        for (idx in 0 until methodsArray.length()) {
                            val m = methodsArray.optString(idx).trim()
                            if (m.isNotEmpty() && m !in importedMethods) importedMethods.add(m)
                        }
                    }
                    context.dataStore.edit { prefs ->
                        prefs[Keys.ACCOUNT_TYPE] = accType
                        if (bName.isNotBlank()) prefs[Keys.BUSINESS_NAME] = bName.trim()
                        if (oPhone.isNotBlank()) prefs[Keys.OWNER_PHONE] = oPhone.trim()
                        if (cSymbol.isNotBlank()) prefs[Keys.CURRENCY_SYMBOL] = cSymbol.trim()
                        if (lang.equals("BN", ignoreCase = true) || lang.equals("EN", ignoreCase = true)) {
                            prefs[Keys.LANGUAGE] = lang.uppercase()
                        }
                        if (catsArray != null) {
                            prefs[Keys.CUSTOM_CATEGORIES] = encodeStringList(importedCats)
                        }
                        if (methodsArray != null) {
                            prefs[Keys.PAYMENT_METHODS] = encodeStringList(importedMethods)
                        }
                        prefs[Keys.IS_SETUP_COMPLETED] = true
                        prefs[Keys.HAS_PENDING_CLOUD_SYNC] = false
                        prefs[Keys.LAST_SYNC_ERROR] = ""
                    }
                } else {
                    context.dataStore.edit { prefs ->
                        prefs[Keys.IS_SETUP_COMPLETED] = true
                        prefs[Keys.HAS_PENDING_CLOUD_SYNC] = false
                        prefs[Keys.LAST_SYNC_ERROR] = ""
                    }
                }

                Result.success(customers.size to safeTransactions.size)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(e)
            }
        }
    }

    suspend fun getCustomerByIdSnapshot(customerId: Long): CustomerEntity? =
        dao.getCustomerByIdSnapshot(customerId)

    suspend fun getTransactionByIdSnapshot(transactionId: Long): TransactionEntity? =
        dao.getTransactionByIdSnapshot(transactionId)

    suspend fun getTransactionsForCustomerSnapshot(customerId: Long): List<TransactionEntity> =
        dao.getAllTransactionsSnapshot().filter { it.customerId == customerId }

    suspend fun backfillMissingUuids() = dbMutex.withLock {
        val (customers, transactions) = dao.getConsistentSnapshot()
        for (c in customers) {
            if (c.uuid.isBlank()) {
                dao.updateCustomerUuid(c.id, UUID.randomUUID().toString())
            }
        }
        for (tx in transactions) {
            if (tx.uuid.isBlank()) {
                dao.updateTransactionUuid(tx.id, UUID.randomUUID().toString())
            }
        }
    }

    suspend fun ensureCustomerAndTransactionsHaveUuids(
        customerId: Long
    ): Pair<CustomerEntity, List<TransactionEntity>>? = dbMutex.withLock {
        val existingCustomer = dao.getCustomerByIdSnapshot(customerId) ?: return@withLock null
        val guaranteedCustomer = if (existingCustomer.uuid.isBlank()) {
            val generated = UUID.randomUUID().toString()
            dao.updateCustomerUuid(existingCustomer.id, generated)
            existingCustomer.copy(uuid = generated)
        } else {
            existingCustomer
        }

        val txs = dao.getAllTransactionsSnapshot().filter { it.customerId == customerId }
        val guaranteedTxs = txs.map { tx ->
            if (tx.uuid.isBlank()) {
                val generated = UUID.randomUUID().toString()
                dao.updateTransactionUuid(tx.id, generated)
                tx.copy(uuid = generated)
            } else {
                tx
            }
        }
        guaranteedCustomer to guaranteedTxs
    }

    suspend fun ensureTransactionUuid(transactionId: Long): TransactionEntity? = dbMutex.withLock {
        val tx = dao.getTransactionByIdSnapshot(transactionId) ?: return@withLock null
        if (tx.uuid.isBlank()) {
            val generated = UUID.randomUUID().toString()
            dao.updateTransactionUuid(tx.id, generated)
            tx.copy(uuid = generated)
        } else {
            tx
        }
    }

    suspend fun updateCustomerShareInfo(
        customerId: Long,
        ledger: SharedLedgerDto
    ) = dbMutex.withLock {
        val now = System.currentTimeMillis()
        dao.updateCustomerShareInfo(
            customerId = customerId,
            sharedLedgerId = ledger.ledgerId,
            sharedInviteCode = ledger.inviteCode,
            sharedViewToken = ledger.viewToken,
            sharedLinkStatus = ledger.status,
            updatedAt = maxOf(now, ledger.updatedAt)
        )
    }

    suspend fun updateTransactionSyncStatus(
        transactionId: Long,
        syncStatus: String
    ) = dbMutex.withLock {
        dao.updateTransactionSyncStatus(
            transactionId = transactionId,
            syncStatus = syncStatus,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun applyRemotePartySyncDelta(
        ledgers: List<SharedLedgerDto>,
        transactions: List<SharedTransactionDto>,
        myUserId: String
    ): Int = dbMutex.withLock {
        var appliedCount = 0
        val now = System.currentTimeMillis()
        val ledgerToLocalCustomerId = mutableMapOf<String, Long>()
        val allCustomersCache = dao.getAllCustomersSnapshot().toMutableList()

        for (ledger in ledgers) {
            // Pending invitations meant for this user wait in incomingRequests until accepted
            if (!ledger.isOwner && ledger.status == "PENDING_ACCEPT") {
                continue
            }
            val remoteName = if (ledger.isOwner) ledger.partyName else ledger.ownerDisplayName
            val remotePhone = if (ledger.isOwner) ledger.partyPhone else ledger.ownerPhone
            val normRemotePhone = PartySyncService.normalizePhoneNumber(remotePhone)
            val targetUuid = if (ledger.isOwner) {
                ledger.ownerCustomerUuid
            } else {
                ledger.partyCustomerUuid?.takeIf { it.isNotBlank() } ?: ""
            }
            val existingByLedger = dao.getCustomerBySharedLedgerIdSnapshot(ledger.ledgerId)
            val existingByUuid = if (existingByLedger == null && targetUuid.isNotBlank()) {
                dao.getCustomerByUuidSnapshot(targetUuid)
            } else {
                null
            }
            val existingByPhone = if (existingByLedger == null && existingByUuid == null && normRemotePhone.length >= 7) {
                allCustomersCache.firstOrNull { cust ->
                    PartySyncService.normalizePhoneNumber(cust.phone) == normRemotePhone &&
                        (cust.sharedLedgerId.isNullOrBlank() || cust.sharedLedgerId == ledger.ledgerId)
                }
            } else {
                null
            }
            val matched = existingByLedger ?: existingByUuid ?: existingByPhone
            val resolvedCustomerId: Long
            if (matched != null) {
                val updatedCustomer = if (ledger.isOwner && ledger.updatedAt > matched.updatedAt) {
                    matched.copy(
                        name = ledger.partyName.ifBlank { matched.name },
                        phone = ledger.partyPhone.ifBlank { matched.phone },
                        partyType = ledger.partyType.ifBlank { matched.partyType },
                        address = ledger.partyAddress,
                        sharedLedgerId = ledger.ledgerId,
                        sharedInviteCode = ledger.inviteCode,
                        sharedViewToken = ledger.viewToken,
                        sharedLinkStatus = ledger.status,
                        updatedAt = maxOf(matched.updatedAt, ledger.updatedAt)
                    ).also { dao.updateCustomer(it) }
                } else {
                    dao.updateCustomerShareInfo(
                        customerId = matched.id,
                        sharedLedgerId = ledger.ledgerId,
                        sharedInviteCode = ledger.inviteCode,
                        sharedViewToken = ledger.viewToken,
                        sharedLinkStatus = ledger.status,
                        updatedAt = maxOf(matched.updatedAt, ledger.updatedAt)
                    )
                    matched.copy(
                        sharedLedgerId = ledger.ledgerId,
                        sharedInviteCode = ledger.inviteCode,
                        sharedViewToken = ledger.viewToken,
                        sharedLinkStatus = ledger.status,
                        updatedAt = maxOf(matched.updatedAt, ledger.updatedAt)
                    )
                }
                resolvedCustomerId = matched.id
                val cacheIdx = allCustomersCache.indexOfFirst { it.id == matched.id }
                if (cacheIdx >= 0) allCustomersCache[cacheIdx] = updatedCustomer else allCustomersCache.add(updatedCustomer)
                ledgerToLocalCustomerId[ledger.ledgerId] = resolvedCustomerId
                appliedCount++
            } else {
                val resolvedUuid = targetUuid.ifBlank { UUID.randomUUID().toString() }
                val palette = listOf(0xFF0284C7, 0xFFE11D48, 0xFF10B981, 0xFFD97706, 0xFF8B5CF6, 0xFF2563EB)
                val color = palette[Math.floorMod(remoteName.hashCode(), palette.size)]
                val newCustomer = CustomerEntity(
                    name = remoteName.ifBlank { "Party" },
                    phone = remotePhone,
                    partyType = if (ledger.isOwner) ledger.partyType.ifBlank { "CUSTOMER" } else "CUSTOMER",
                    address = if (ledger.isOwner) ledger.partyAddress else "",
                    avatarColorHex = color,
                    createdAt = now,
                    updatedAt = if (ledger.updatedAt > 0L) ledger.updatedAt else now,
                    uuid = resolvedUuid,
                    sharedLedgerId = ledger.ledgerId,
                    sharedInviteCode = ledger.inviteCode,
                    sharedViewToken = ledger.viewToken,
                    sharedLinkStatus = ledger.status
                )
                resolvedCustomerId = dao.insertCustomer(newCustomer)
                allCustomersCache.add(newCustomer.copy(id = resolvedCustomerId))
                ledgerToLocalCustomerId[ledger.ledgerId] = resolvedCustomerId
                appliedCount++
            }

            // Auto-merge redundant LOCAL duplicate customers sharing the same normalized phone into this ledger.
            if (normRemotePhone.length >= 7) {
                val dupLocals = allCustomersCache.filter { dup ->
                    dup.id != resolvedCustomerId &&
                        dup.sharedLedgerId.isNullOrBlank() &&
                        dup.sharedLinkStatus == "LOCAL" &&
                        PartySyncService.normalizePhoneNumber(dup.phone) == normRemotePhone
                }
                if (dupLocals.isNotEmpty()) {
                    val allTxs = dao.getAllTransactionsSnapshot()
                    val existingUuids = allTxs
                        .filter { it.customerId == resolvedCustomerId && it.uuid.isNotBlank() }
                        .map { it.uuid }
                        .toMutableSet()
                    for (dup in dupLocals) {
                        val dupTxs = allTxs.filter { it.customerId == dup.id }
                        for (tx in dupTxs) {
                            if (tx.uuid.isNotBlank() && tx.uuid in existingUuids) continue
                            dao.updateTransaction(tx.copy(customerId = resolvedCustomerId))
                            if (tx.uuid.isNotBlank()) existingUuids.add(tx.uuid)
                        }
                        dao.deleteCustomerById(dup.id)
                        allCustomersCache.removeAll { it.id == dup.id }
                        appliedCount++
                    }
                }
            }
        }

        for (tx in transactions) {
            val localCustomerId = ledgerToLocalCustomerId[tx.ledgerId]
                ?: dao.getCustomerBySharedLedgerIdSnapshot(tx.ledgerId)?.id
                ?: continue
            val existingTx = dao.getTransactionByUuidSnapshot(tx.id)
            if (tx.isDeleted) {
                if (existingTx != null) {
                    deleteManagedInternalFileIfUnused(existingTx.receiptUri)
                    dao.deleteTransactionById(existingTx.id)
                    dao.touchCustomerUpdatedAt(localCustomerId, maxOf(now, tx.updatedAt))
                    appliedCount++
                }
                continue
            }
            val normalizedType = MoneyMath.normalizeTxType(tx.type) ?: continue
            if (!MoneyMath.isValidPositiveAmount(tx.amount)) continue
            val isRemote = tx.createdByUserId != myUserId
            if (existingTx == null) {
                dao.insertTransactionAndTouchCustomer(
                    transaction = TransactionEntity(
                        customerId = localCustomerId,
                        type = normalizedType,
                        amount = MoneyMath.roundCurrency(tx.amount),
                        category = tx.category,
                        paymentMethod = tx.paymentMethod,
                        note = tx.note,
                        timestamp = tx.timestamp,
                        updatedAt = maxOf(now, tx.updatedAt),
                        uuid = tx.id,
                        syncStatus = tx.confirmationStatus,
                        addedByRemote = isRemote
                    ),
                    updatedAt = maxOf(now, tx.updatedAt)
                )
                appliedCount++
            } else if (tx.updatedAt >= existingTx.updatedAt) {
                dao.updateTransactionAndTouchCustomer(
                    transaction = existingTx.copy(
                        customerId = localCustomerId,
                        type = normalizedType,
                        amount = MoneyMath.roundCurrency(tx.amount),
                        category = tx.category,
                        paymentMethod = tx.paymentMethod,
                        note = tx.note,
                        timestamp = tx.timestamp,
                        updatedAt = maxOf(existingTx.updatedAt, tx.updatedAt),
                        syncStatus = tx.confirmationStatus,
                        addedByRemote = isRemote
                    ),
                    updatedAt = maxOf(existingTx.updatedAt, tx.updatedAt)
                )
                appliedCount++
            } else if (existingTx.syncStatus != tx.confirmationStatus) {
                dao.updateTransactionAndTouchCustomer(
                    transaction = existingTx.copy(syncStatus = tx.confirmationStatus),
                    updatedAt = existingTx.updatedAt
                )
                appliedCount++
            }
        }
        if (appliedCount > 0) {
            markPendingCloudSync()
        }
        appliedCount
    }
}
