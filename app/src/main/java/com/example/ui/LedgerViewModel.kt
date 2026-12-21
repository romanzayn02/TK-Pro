package com.example.ui

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.CustomerEntity
import com.example.data.CustomerWithBalance
import com.example.data.GoogleDocsAuthOutcome
import com.example.data.GoogleDocsSyncService
import com.example.data.HttpStatusException
import com.example.data.LedgerRepository
import com.example.data.LedgerSummary
import com.example.data.MoneyMath
import com.example.data.PartyGoogleTokenResult
import com.example.data.PartyLookupResult
import com.example.data.PartySyncService
import com.example.data.ShareLedgerOutcome
import com.example.data.SharedLedgerDto
import com.example.data.TransactionEntity
import com.example.data.TransactionNotificationHelper
import com.example.data.TransactionWithCustomer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

enum class MainTab {
    DASHBOARD,
    HISTORY,
    SETTINGS
}

enum class CustomerFilter {
    ALL,
    RECEIVABLE,
    PAYABLE,
    SUPPLIER
}

enum class GoogleDocsSyncAction {
    SIGN_IN_ONLY,
    AUTO_RESTORE,
    PUSH_TO_DOCS,
    PULL_FROM_DOCS,
    PUSH_TO_SHEETS,
    PULL_FROM_SHEETS
}

data class LedgerUiState(
    val settings: AppSettings = AppSettings(),
    val summary: LedgerSummary = LedgerSummary(),
    val customersWithBalance: List<CustomerWithBalance> = emptyList(),
    val filteredCustomers: List<CustomerWithBalance> = emptyList(),
    val allTransactionsWithCustomer: List<TransactionWithCustomer> = emptyList(),
    val selectedCustomerId: Long? = null,
    val selectedCustomerDetail: CustomerWithBalance? = null,
    val selectedCustomerTransactions: List<TransactionEntity> = emptyList(),
    val searchQuery: String = "",
    val activeFilter: CustomerFilter = CustomerFilter.ALL,
    val currentTab: MainTab = MainTab.DASHBOARD,
    val statusBannerMessage: String? = null,
    val isSyncingGoogleDocs: Boolean = false,
    val isSyncingPartyCloud: Boolean = false,
    val isNetworkOnline: Boolean = true,
    val isSyncFailedOfflineMode: Boolean = false,
    val isBiometricUnlocked: Boolean = false,
    val pendingIncomingTransactions: List<TransactionWithCustomer> = emptyList(),
    val pendingCountByCustomerId: Map<Long, Int> = emptyMap()
) {
    val isSyncing: Boolean
        get() = isSyncingGoogleDocs || isSyncingPartyCloud

    val isOfflineMode: Boolean
        get() = !isSyncing && (
            !isNetworkOnline ||
                isSyncFailedOfflineMode ||
                ((settings.syncedGoogleDocId.isNotBlank() || settings.syncedGoogleSheetId.isNotBlank()) &&
                    settings.lastSyncError.isNotBlank())
            )
}

data class PartySyncUiState(
    val isSignedIn: Boolean = false,
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val phone: String = "",
    val businessName: String = "",
    val isBusy: Boolean = false,
    val incomingRequests: List<SharedLedgerDto> = emptyList(),
    val pendingDeepLinkInviteCode: String? = null,
    val lastPullAtMillis: Long = 0L,
    val webLoginCode: String? = null,
    val webLoginCodeExpiresAt: Long = 0L
)

private data class ComputedLedgerData(
    val settings: AppSettings,
    val summary: LedgerSummary,
    val customersWithBalance: List<CustomerWithBalance>,
    val filteredCustomers: List<CustomerWithBalance>,
    val allTransactionsWithCustomer: List<TransactionWithCustomer>,
    val selectedCustomerId: Long?,
    val selectedCustomerDetail: CustomerWithBalance?,
    val selectedCustomerTransactions: List<TransactionEntity>,
    val searchQuery: String,
    val activeFilter: CustomerFilter,
    val pendingIncomingTransactions: List<TransactionWithCustomer>,
    val pendingCountByCustomerId: Map<Long, Int>
)

class LedgerViewModel(
    application: Application,
    private val repository: LedgerRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        LedgerRepository(AppDatabase.getInstance(application).ledgerDao(), application)
    )

    companion object {
        private const val MAX_JSON_IMPORT_BYTES = 10 * 1024 * 1024
        private const val MAX_MEDIA_COPY_BYTES = 15 * 1024 * 1024
    }

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _searchQuery = MutableStateFlow("")
    private val _activeFilter = MutableStateFlow(CustomerFilter.ALL)
    private val _currentTab = MutableStateFlow(MainTab.DASHBOARD)
    private val _selectedCustomerId = MutableStateFlow<Long?>(null)
    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    private val _isSyncingGoogleDocs = MutableStateFlow(false)
    private val _isSyncingPartyCloud = MutableStateFlow(false)
    private val _isNetworkOnline = MutableStateFlow(checkIsOnline())
    private val _isSyncFailedOfflineMode = MutableStateFlow(false)
    private val _isBiometricUnlocked = MutableStateFlow(false)
    private val _pendingWelcomeCloudRestore = MutableStateFlow(false)
    private val _pendingSyncAction = MutableStateFlow(GoogleDocsSyncAction.PUSH_TO_DOCS)
    private val _pendingCustomDocId = MutableStateFlow<String?>(null)
    private val _signedInEmail = MutableStateFlow<String?>(null)
    private val _partySyncState = MutableStateFlow(PartySyncUiState())

    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()
    val pendingWelcomeCloudRestore: StateFlow<Boolean> = _pendingWelcomeCloudRestore.asStateFlow()
    val pendingSyncAction: StateFlow<GoogleDocsSyncAction> = _pendingSyncAction.asStateFlow()
    val pendingCustomDocId: StateFlow<String?> = _pendingCustomDocId.asStateFlow()
    val signedInEmail: StateFlow<String?> = _signedInEmail.asStateFlow()
    val partySyncState: StateFlow<PartySyncUiState> = _partySyncState.asStateFlow()

    private val syncMutex = Mutex()
    private val isPullingPartySync = AtomicBoolean(false)
    private val isPushingPendingPartySync = AtomicBoolean(false)
    private val activePartySyncOps = AtomicInteger(0)
    private val googleAutoPushSeq = AtomicLong(0L)
    @Volatile
    private var isAppInForeground: Boolean = true
    @Volatile
    private var suppressAutoLockOnce: Boolean = false
    private val lastLocalMutationAtMillis = AtomicLong(0L)

    private var cloudPollingJob: Job? = null
    private var autoPushJob: Job? = null
    private var reconnectSyncJob: Job? = null

    @Volatile
    private var lastKnownRemoteDocHash: String = ""
    @Volatile
    private var lastKnownRemoteSheetHash: String = ""
    @Volatile
    private var lastPushedPayloadHash: String = ""

    private fun recordLocalMutation() {
        lastLocalMutationAtMillis.set(System.currentTimeMillis())
    }

    fun setPendingSyncTarget(action: GoogleDocsSyncAction, customDocId: String?) {
        _pendingSyncAction.value = action
        _pendingCustomDocId.value = customDocId
    }

    fun refreshSignedInEmail() {
        viewModelScope.launch(Dispatchers.IO) {
            _signedInEmail.value = GoogleDocsSyncService.getSignedInEmail(getApplication())
        }
    }

    fun unlockBiometric() {
        _isBiometricUnlocked.value = true
    }

    fun lockBiometricNow() {
        suppressAutoLockOnce = false
        _isBiometricUnlocked.value = false
    }

    fun suppressNextAutoLock() {
        suppressAutoLockOnce = true
    }

    private fun computeCanonicalHash(input: String): String {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(input.toByteArray(Charsets.UTF_8))
            digest.fold(StringBuilder()) { sb, b -> sb.append(String.format("%02x", b)) }.toString()
        } catch (_: Exception) {
            input.hashCode().toString()
        }
    }

    private fun canonicalizeJsonForHash(rawJson: String): String {
        return try {
            val obj = org.json.JSONObject(rawJson)
            obj.remove("exportedAt")
            obj.toString()
        } catch (_: Exception) {
            rawJson
        }
    }

    fun requestCloudRestoreFromWelcome() {
        _pendingWelcomeCloudRestore.value = true
    }

    fun consumePendingWelcomeCloudRestore() {
        _pendingWelcomeCloudRestore.value = false
    }

    fun onAppForegroundStateChanged(isForeground: Boolean) {
        isAppInForeground = isForeground
        if (isForeground) {
            suppressAutoLockOnce = false
            viewModelScope.launch {
                checkForCloudChangesAndMerge()
                if (_partySyncState.value.isSignedIn && checkIsOnline()) {
                    pullPartySyncDelta(showBanner = false)
                }
            }
        } else {
            if (suppressAutoLockOnce) {
                suppressAutoLockOnce = false
            } else {
                _isBiometricUnlocked.value = false
            }
        }
    }

    private fun startCloudPollingLoop() {
        cloudPollingJob?.cancel()
        cloudPollingJob = viewModelScope.launch {
            while (isActive) {
                delay(30000L)
                if (isAppInForeground && !syncMutex.isLocked) {
                    checkForCloudChangesAndMerge()
                    if (_partySyncState.value.isSignedIn && checkIsOnline()) {
                        pullPartySyncDelta(showBanner = false)
                    }
                }
            }
        }
    }

    private fun scheduleReconnectSync() {
        reconnectSyncJob?.cancel()
        reconnectSyncJob = viewModelScope.launch {
            delay(700L)
            if (_partySyncState.value.isSignedIn && checkIsOnline()) {
                pullPartySyncDelta(showBanner = false)
            }
            val latestSettings = repository.settingsFlow.first { it.isSettingsLoaded }
            val hasCloudTarget = latestSettings.syncedGoogleDocId.isNotBlank() ||
                latestSettings.syncedGoogleSheetId.isNotBlank()
            if (hasCloudTarget) {
                if (latestSettings.hasPendingCloudSync) {
                    triggerAutoSyncGoogleDocsIfConfigured(
                        delayMillis = 0L,
                        notifyOnOfflineRecovery = true,
                        forceEvenIfAutoSyncOff = true
                    )
                } else if (latestSettings.autoSyncGoogleDocs) {
                    checkForCloudChangesAndMerge()
                }
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val online = checkIsOnline()
            val wasOffline = !_isNetworkOnline.value
            _isNetworkOnline.value = online
            if (online && wasOffline) {
                scheduleReconnectSync()
            }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            val wasOffline = !_isNetworkOnline.value
            _isNetworkOnline.value = online
            if (online && wasOffline) {
                scheduleReconnectSync()
            }
        }

        override fun onLost(network: Network) {
            _isNetworkOnline.value = checkIsOnline()
        }
    }

    init {
        try {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            repository.backfillMissingUuids()
            loadSavedPartySyncProfile(appCtx)
            val email = withContext(Dispatchers.IO) {
                GoogleDocsSyncService.getSignedInEmail(appCtx)
            }
            _signedInEmail.value = email

            val cachedGooglePhoto = withContext(Dispatchers.IO) {
                GoogleDocsSyncService.getSignedInPhotoUrl(appCtx).orEmpty()
            }
            if (cachedGooglePhoto.isNotBlank()) {
                repository.updateGooglePhotoUrl(cachedGooglePhoto)
            }
            val initialSettings = repository.settingsFlow.first { it.isSettingsLoaded }
            if (checkIsOnline() && !email.isNullOrBlank()) {
                val auth = GoogleDocsSyncService.authorizeGoogleDocs(appCtx)
                if (auth is GoogleDocsAuthOutcome.Authorized) {
                    val fetchedPhoto = GoogleDocsSyncService.fetchAndSaveGoogleProfilePhoto(appCtx, auth.accessToken)
                    if (!fetchedPhoto.isNullOrBlank()) {
                        repository.updateGooglePhotoUrl(fetchedPhoto)
                    }
                    _signedInEmail.value = withContext(Dispatchers.IO) {
                        GoogleDocsSyncService.getSignedInEmail(appCtx)
                    }
                }
            }
            val hasCloudTarget = initialSettings.syncedGoogleDocId.isNotBlank() ||
                initialSettings.syncedGoogleSheetId.isNotBlank()
            if (hasCloudTarget) {
                if (initialSettings.hasPendingCloudSync) {
                    if (checkIsOnline()) {
                        triggerAutoSyncGoogleDocsIfConfigured(
                            delayMillis = 0L,
                            notifyOnOfflineRecovery = true,
                            forceEvenIfAutoSyncOff = true
                        )
                    } else {
                        _isSyncFailedOfflineMode.value = true
                    }
                } else if (initialSettings.autoSyncGoogleDocs && checkIsOnline()) {
                    checkForCloudChangesAndMerge()
                }
            }
            startCloudPollingLoop()
            val signedInGoogleEmail = _signedInEmail.value.orEmpty()
            if (signedInGoogleEmail.isNotBlank()) {
                tryAutoConnectPartySyncForGoogleEmail(signedInGoogleEmail, ignoreExplicitSignOut = false)
            }
            if (_partySyncState.value.isSignedIn && checkIsOnline()) {
                pullPartySyncDelta(showBanner = false)
            }
            scanExistingCustomersForContactPhotos(appCtx, showBannerOnResult = false)
        }
    }

    override fun onCleared() {
        super.onCleared()
        cloudPollingJob?.cancel()
        cloudPollingJob = null
        autoPushJob?.cancel()
        reconnectSyncJob?.cancel()
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
    }

    private fun checkIsOnline(): Boolean {
        return try {
            val cm = connectivityManager ?: return false
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: Exception) {
            false
        }
    }

    private val computedDataFlow = combine(
        repository.settingsFlow,
        repository.allCustomersFlow,
        repository.allTransactionsFlow,
        _searchQuery,
        _activeFilter,
        _selectedCustomerId
    ) { arr ->
        val settings = arr[0] as AppSettings
        @Suppress("UNCHECKED_CAST")
        val customers = arr[1] as List<CustomerEntity>
        @Suppress("UNCHECKED_CAST")
        val transactions = arr[2] as List<TransactionEntity>
        val query = arr[3] as String
        val filter = arr[4] as CustomerFilter
        val selectedId = arr[5] as Long?

        val txByCustomer = transactions.groupBy { it.customerId }
        val customerMap = customers.associateBy { it.id }

        val customersWithBalance = customers.map { customer ->
            val cTxs = txByCustomer[customer.id].orEmpty()
            val debitList = mutableListOf<Double>()
            val creditList = mutableListOf<Double>()
            var lastTime: Long? = null
            for (tx in cTxs) {
                val normalizedType = MoneyMath.normalizeTxType(tx.type)
                if (normalizedType == "DEBIT") {
                    debitList.add(tx.amount)
                } else if (normalizedType == "CREDIT") {
                    creditList.add(tx.amount)
                }
                if (lastTime == null || tx.timestamp > lastTime) {
                    lastTime = tx.timestamp
                }
            }
            CustomerWithBalance(
                customer = customer,
                totalDebit = MoneyMath.sumExact(debitList),
                totalCredit = MoneyMath.sumExact(creditList),
                lastTransactionTime = lastTime ?: customer.updatedAt,
                transactionCount = cTxs.size
            )
        }.sortedWith(
            compareByDescending<CustomerWithBalance> { it.lastTransactionTime ?: it.customer.updatedAt }
                .thenByDescending { it.customer.id }
        )

        val receivableParts = mutableListOf<Double>()
        val payableParts = mutableListOf<Double>()
        val debitVolumeParts = mutableListOf<Double>()
        val creditVolumeParts = mutableListOf<Double>()

        for (item in customersWithBalance) {
            debitVolumeParts.add(item.totalDebit)
            creditVolumeParts.add(item.totalCredit)
            val net = item.netBalance
            if (net >= MoneyMath.BALANCE_EPSILON) {
                receivableParts.add(net)
            } else if (net <= -MoneyMath.BALANCE_EPSILON) {
                payableParts.add(abs(net))
            }
        }

        val totalReceivable = MoneyMath.sumExact(receivableParts)
        val totalPayable = MoneyMath.sumExact(payableParts)
        val summary = LedgerSummary(
            totalReceivable = totalReceivable,
            totalPayable = totalPayable,
            netBalance = MoneyMath.subtractExact(totalReceivable, totalPayable),
            totalDebitVolume = MoneyMath.sumExact(debitVolumeParts),
            totalCreditVolume = MoneyMath.sumExact(creditVolumeParts),
            customerCount = customers.size,
            transactionCount = transactions.size
        )

        val trimmedQuery = query.trim().lowercase()
        val filtered = customersWithBalance.filter { item ->
            val matchesQuery = if (trimmedQuery.isEmpty()) {
                true
            } else {
                item.customer.name.lowercase().contains(trimmedQuery) ||
                    item.customer.phone.lowercase().contains(trimmedQuery) ||
                    item.customer.address.lowercase().contains(trimmedQuery) ||
                    PartySyncService.matchesPhoneQuery(item.customer.phone, query)
            }
            val matchesFilter = when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.RECEIVABLE -> item.netBalance >= MoneyMath.BALANCE_EPSILON
                CustomerFilter.PAYABLE -> item.netBalance <= -MoneyMath.BALANCE_EPSILON
                CustomerFilter.SUPPLIER -> item.customer.partyType == "SUPPLIER"
            }
            matchesQuery && matchesFilter
        }

        val isBnFallback = !settings.language.equals("EN", ignoreCase = true)
        val isIndFallback = settings.accountType.equals("INDIVIDUAL", ignoreCase = true)
        val unknownPartyFallback = if (isBnFallback) {
            if (isIndFallback) "অজানা হিসাব" else "অজানা কাস্টমার"
        } else {
            if (isIndFallback) "Unknown Account" else "Unknown Customer"
        }
        val txWithCustomer = transactions.map { tx ->
            val c = customerMap[tx.customerId]
            TransactionWithCustomer(
                transaction = tx,
                customerName = c?.name ?: unknownPartyFallback,
                customerPhone = c?.phone ?: ""
            )
        }

        val selectedDetail = selectedId?.let { id ->
            customersWithBalance.find { it.customer.id == id }
        }
        val selectedTxs = selectedId?.let { id ->
            txByCustomer[id].orEmpty().sortedWith(
                compareByDescending<TransactionEntity> { it.timestamp }
                    .thenByDescending { it.id }
            )
        }.orEmpty()

        val pendingIncoming = txWithCustomer
            .filter { it.transaction.addedByRemote && it.transaction.syncStatus == "PENDING" }
            .sortedWith(
                compareByDescending<TransactionWithCustomer> { it.transaction.timestamp }
                    .thenByDescending { it.transaction.id }
            )
        val pendingCountMap = pendingIncoming.groupingBy { it.transaction.customerId }.eachCount()

        ComputedLedgerData(
            settings = settings,
            summary = summary,
            customersWithBalance = customersWithBalance,
            filteredCustomers = filtered,
            allTransactionsWithCustomer = txWithCustomer,
            selectedCustomerId = selectedId,
            selectedCustomerDetail = selectedDetail,
            selectedCustomerTransactions = selectedTxs,
            searchQuery = query,
            activeFilter = filter,
            pendingIncomingTransactions = pendingIncoming,
            pendingCountByCustomerId = pendingCountMap
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<LedgerUiState> = combine(
        computedDataFlow,
        _currentTab,
        _statusBannerMessage,
        _isSyncingGoogleDocs,
        _isNetworkOnline,
        _isSyncFailedOfflineMode,
        _isBiometricUnlocked,
        _isSyncingPartyCloud
    ) { arr ->
        val computed = arr[0] as ComputedLedgerData
        val tab = arr[1] as MainTab
        val bannerMsg = arr[2] as String?
        val syncing = arr[3] as Boolean
        val online = arr[4] as Boolean
        val syncFailedOffline = arr[5] as Boolean
        val biometricUnlocked = arr[6] as Boolean
        val syncingPartyCloud = arr[7] as Boolean

        LedgerUiState(
            settings = computed.settings,
            summary = computed.summary,
            customersWithBalance = computed.customersWithBalance,
            filteredCustomers = computed.filteredCustomers,
            allTransactionsWithCustomer = computed.allTransactionsWithCustomer,
            selectedCustomerId = computed.selectedCustomerId,
            selectedCustomerDetail = computed.selectedCustomerDetail,
            selectedCustomerTransactions = computed.selectedCustomerTransactions,
            searchQuery = computed.searchQuery,
            activeFilter = computed.activeFilter,
            currentTab = tab,
            statusBannerMessage = bannerMsg,
            isSyncingGoogleDocs = syncing,
            isSyncingPartyCloud = syncingPartyCloud,
            isNetworkOnline = online,
            isSyncFailedOfflineMode = syncFailedOffline,
            isBiometricUnlocked = biometricUnlocked,
            pendingIncomingTransactions = computed.pendingIncomingTransactions,
            pendingCountByCustomerId = computed.pendingCountByCustomerId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LedgerUiState()
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCustomerFilter(filter: CustomerFilter) {
        _activeFilter.value = filter
    }

    fun selectTab(tab: MainTab) {
        _selectedCustomerId.value = null
        _currentTab.value = tab
    }

    fun openCustomerDetail(customerId: Long) {
        _selectedCustomerId.value = customerId
    }

    fun closeCustomerDetail() {
        _selectedCustomerId.value = null
    }

    fun clearStatusBanner() {
        _statusBannerMessage.value = null
    }

    fun showStatusMessage(message: String) {
        _statusBannerMessage.value = message
    }

    private suspend fun currentSettingsSnapshot(): AppSettings {
        return repository.settingsFlow.first { it.isSettingsLoaded }
    }

    fun addCustomer(
        name: String,
        phone: String,
        partyType: String,
        address: String,
        openingDebit: Double = 0.0,
        openingCredit: Double = 0.0,
        photoUri: String? = null,
        sendLinkRequestIfRegistered: Boolean = false,
        onCreated: (Long) -> Unit = {}
    ) {
        if (name.isBlank()) return
        val palette = listOf(
            0xFF0284C7,
            0xFFE11D48,
            0xFF10B981,
            0xFFD97706,
            0xFF8B5CF6,
            0xFF2563EB
        )
        val color = palette[Math.floorMod(name.hashCode(), palette.size)]
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            val currentSettings = currentSettingsSnapshot()
            val isBn = !currentSettings.language.equals("EN", ignoreCase = true)
            val normPhone = PartySyncService.normalizePhoneNumber(phone)
            if (normPhone.length >= 7) {
                val existing = repository.getAllCustomersSnapshot().firstOrNull {
                    PartySyncService.normalizePhoneNumber(it.phone) == normPhone
                }
                if (existing != null) {
                    _selectedCustomerId.value = existing.id
                    _statusBannerMessage.value = if (isBn) {
                        "এই নম্বরের হিসাব আগে থেকেই আছে — ${existing.name} খোলা হলো"
                    } else {
                        "Account already exists — opened ${existing.name}"
                    }
                    onCreated(existing.id)
                    return@launch
                }
            }
            recordLocalMutation()
            val resolvedPhoto = if (!photoUri.isNullOrBlank()) {
                photoUri
            } else {
                lookupAndSaveContactPhotoForPhone(appCtx, phone, "customer_new")
            }
            val safeDebit = if (MoneyMath.isValidPositiveAmount(openingDebit)) openingDebit else 0.0
            val safeCredit = if (MoneyMath.isValidPositiveAmount(openingCredit)) openingCredit else 0.0
            val newId = repository.addCustomerWithOpeningTransactions(
                name = name,
                phone = phone,
                partyType = partyType,
                address = address,
                avatarColorHex = color,
                photoUri = resolvedPhoto,
                openingDebit = safeDebit,
                openingCredit = safeCredit,
                openingCategory = if (isBn) "প্রারম্ভিক জের" else "Opening Balance",
                openingNote = if (isBn) "প্রারম্ভিক জের" else "Opening Balance"
            )
            _statusBannerMessage.value = if (isBn) {
                "✅ ${name.trim()} খাতায় যুক্ত হয়েছে"
            } else {
                "✅ ${name.trim()} added to ledger"
            }
            onCreated(newId)
            if (_partySyncState.value.isSignedIn && checkIsOnline()) {
                launch {
                    syncCustomerToCloudflareIfSignedIn(
                        customerId = newId,
                        sendLinkRequest = sendLinkRequestIfRegistered
                    )
                }
            }
            triggerAutoSyncGoogleDocsIfConfigured()
        }
    }

    fun updateCustomerPhoto(customerId: Long, sourceUri: Uri?) {
        updateCustomerPhoto(getApplication<Application>(), customerId, sourceUri)
    }

    fun updateCustomerPhoto(@Suppress("UNUSED_PARAMETER") context: Context, customerId: Long, sourceUri: Uri?) {
        recordLocalMutation()
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            val savedPath = if (sourceUri != null) {
                copyAvatarToInternalStorage(appCtx, sourceUri, "customer_$customerId")
            } else {
                null
            }
            if (sourceUri != null && savedPath == null) {
                val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
                _statusBannerMessage.value = if (isBn) "⚠️ ছবিটি পড়া যায়নি" else "⚠️ Could not read selected image"
                return@launch
            }
            repository.updateCustomerPhoto(customerId, savedPath)
            val currentSettings = currentSettingsSnapshot()
            val isBn = !currentSettings.language.equals("EN", ignoreCase = true)
            val isInd = currentSettings.accountType.equals("INDIVIDUAL", ignoreCase = true)
            _statusBannerMessage.value = if (savedPath != null) {
                if (isBn) {
                    if (isInd) "✅ প্রোফাইল ছবি সেভ হয়েছে (ডিভাইসে)" else "✅ কাস্টমারের ছবি সেভ হয়েছে (ডিভাইসে)"
                } else {
                    if (isInd) "✅ Account photo saved on device" else "✅ Customer photo saved on device"
                }
            } else {
                if (isBn) {
                    if (isInd) "✅ ছবি সরানো হয়েছে" else "✅ কাস্টমারের ছবি সরানো হয়েছে"
                } else {
                    if (isInd) "✅ Account photo removed" else "✅ Customer photo removed"
                }
            }
        }
    }

    fun updateOwnerProfilePhoto(sourceUri: Uri?) {
        updateOwnerProfilePhoto(getApplication<Application>(), sourceUri)
    }

    fun updateOwnerProfilePhoto(@Suppress("UNUSED_PARAMETER") context: Context, sourceUri: Uri?) {
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            val savedPath = if (sourceUri != null) {
                val copied = copyAvatarToInternalStorage(appCtx, sourceUri, "owner_profile")
                if (copied == null) {
                    val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
                    _statusBannerMessage.value = if (isBn) "⚠️ ছবিটি পড়া যায়নি" else "⚠️ Could not read selected image"
                    return@launch
                }
                copied
            } else {
                ""
            }
            repository.updateOwnerProfilePhoto(savedPath)
            val currentSettings = currentSettingsSnapshot()
            val isBn = !currentSettings.language.equals("EN", ignoreCase = true)
            _statusBannerMessage.value = if (savedPath.isNotBlank()) {
                if (isBn) "✅ প্রোফাইল ছবি সেভ হয়েছে (শুধুমাত্র এই ডিভাইসে)" else "✅ Profile photo saved on device"
            } else {
                val hasGooglePhoto = currentSettings.googlePhotoUrl.isNotBlank()
                if (hasGooglePhoto) {
                    if (isBn) "✅ ডিফল্ট Google প্রোফাইল ছবি সেট করা হয়েছে" else "✅ Reset to default Google profile photo"
                } else {
                    if (isBn) "✅ প্রোফাইল ছবি রিসেট করা হয়েছে" else "✅ Profile photo reset"
                }
            }
        }
    }

    fun deleteCustomer(customerId: Long) {
        recordLocalMutation()
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            val existing = repository.getCustomerByIdSnapshot(customerId)
            repository.deleteCustomer(customerId)
            if (_selectedCustomerId.value == customerId) {
                _selectedCustomerId.value = null
            }
            val currentSettings = currentSettingsSnapshot()
            val isBn = !currentSettings.language.equals("EN", ignoreCase = true)
            val isInd = currentSettings.accountType.equals("INDIVIDUAL", ignoreCase = true)
            _statusBannerMessage.value = if (isBn) {
                if (isInd) "হিসাবটি মুছে ফেলা হয়েছে" else "কাস্টমার হিসাব মুছে ফেলা হয়েছে"
            } else {
                if (isInd) "Account deleted" else "Customer account deleted"
            }
            val sharedLedgerId = existing?.sharedLedgerId
            if (!sharedLedgerId.isNullOrBlank() && _partySyncState.value.isSignedIn && checkIsOnline()) {
                launch {
                    val res = PartySyncService.deleteLedger(appCtx, sharedLedgerId)
                    res.onFailure { err ->
                        if ((err as? HttpStatusException)?.code == 401) {
                            handlePartySyncUnauthorized(appCtx)
                        }
                    }
                }
            }
            triggerAutoSyncGoogleDocsIfConfigured()
        }
    }

    fun addTransaction(
        customerId: Long,
        type: String,
        amount: Double,
        category: String,
        paymentMethod: String,
        note: String,
        receiptUri: String?,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val normalizedType = MoneyMath.normalizeTxType(type) ?: return
        if (!MoneyMath.isValidPositiveAmount(amount)) return
        recordLocalMutation()
        viewModelScope.launch {
            val savedTxId = repository.addTransaction(
                customerId = customerId,
                type = normalizedType,
                amount = MoneyMath.roundCurrency(amount),
                category = category,
                paymentMethod = paymentMethod,
                note = note,
                receiptUri = receiptUri,
                timestamp = timestamp
            )
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            val label = if (isBn) {
                if (normalizedType == "DEBIT") "বাকি" else "জমা"
            } else {
                if (normalizedType == "DEBIT") "Due" else "Payment"
            }
            _statusBannerMessage.value = if (isBn) {
                "✅ $label এন্ট্রি সফলভাবে সংরক্ষিত হয়েছে"
            } else {
                "✅ $label entry saved"
            }
            val customer = repository.getCustomerByIdSnapshot(customerId)
            val savedTx = repository.getTransactionByIdSnapshot(savedTxId)
            if (_partySyncState.value.isSignedIn && checkIsOnline()) {
                if (customer?.sharedLedgerId != null && savedTx != null) {
                    launch {
                        pushSingleTransactionToPartySync(customer.sharedLedgerId, savedTx, isDeleted = false)
                    }
                } else if (customer != null) {
                    launch {
                        syncCustomerToCloudflareIfSignedIn(customerId)
                    }
                }
            }
            triggerAutoSyncGoogleDocsIfConfigured()
        }
    }

    fun updateTransaction(
        transactionId: Long,
        customerId: Long,
        type: String,
        amount: Double,
        category: String,
        paymentMethod: String,
        note: String,
        receiptUri: String?,
        timestamp: Long
    ) {
        val normalizedType = MoneyMath.normalizeTxType(type) ?: return
        if (!MoneyMath.isValidPositiveAmount(amount)) return
        recordLocalMutation()
        viewModelScope.launch {
            repository.updateTransaction(
                transactionId = transactionId,
                customerId = customerId,
                type = normalizedType,
                amount = MoneyMath.roundCurrency(amount),
                category = category,
                paymentMethod = paymentMethod,
                note = note,
                receiptUri = receiptUri,
                timestamp = timestamp
            )
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            _statusBannerMessage.value = if (isBn) {
                "✅ লেনদেন হালনাগাদ করা হয়েছে"
            } else {
                "✅ Entry updated"
            }
            val customer = repository.getCustomerByIdSnapshot(customerId)
            val updatedTx = repository.getTransactionByIdSnapshot(transactionId)
            if (_partySyncState.value.isSignedIn && checkIsOnline()) {
                if (customer?.sharedLedgerId != null && updatedTx != null) {
                    launch {
                        pushSingleTransactionToPartySync(customer.sharedLedgerId, updatedTx, isDeleted = false)
                    }
                } else if (customer != null) {
                    launch {
                        syncCustomerToCloudflareIfSignedIn(customerId)
                    }
                }
            }
            triggerAutoSyncGoogleDocsIfConfigured()
        }
    }

    fun switchGoogleAccountForDocsSync(
        @Suppress("UNUSED_PARAMETER") context: Context,
        action: GoogleDocsSyncAction,
        customDocIdInput: String?,
        onLaunchSignInIntent: (Intent, GoogleDocsSyncAction, String?) -> Unit
    ) {
        setPendingSyncTarget(action, customDocIdInput)
        suppressNextAutoLock()
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            repository.updateGooglePhotoUrl("")
            _signedInEmail.value = null
            val intent = GoogleDocsSyncService.signOutAndBuildSignInIntent(appCtx)
            onLaunchSignInIntent(intent, action, customDocIdInput)
        }
    }

    fun deleteTransaction(transactionId: Long) {
        recordLocalMutation()
        viewModelScope.launch {
            val existingTx = repository.getTransactionByIdSnapshot(transactionId)
            val customer = existingTx?.let { repository.getCustomerByIdSnapshot(it.customerId) }
            repository.deleteTransaction(transactionId)
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            _statusBannerMessage.value = if (isBn) {
                "🗑️ লেনদেনটি মুছে ফেলা হয়েছে"
            } else {
                "🗑️ Entry deleted"
            }
            if (customer?.sharedLedgerId != null && existingTx != null &&
                !existingTx.addedByRemote && _partySyncState.value.isSignedIn && checkIsOnline()
            ) {
                launch {
                    pushSingleTransactionToPartySync(customer.sharedLedgerId, existingTx, isDeleted = true)
                }
            }
            triggerAutoSyncGoogleDocsIfConfigured()
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val current = currentSettingsSnapshot().language
            val next = if (current.equals("BN", ignoreCase = true)) "EN" else "BN"
            repository.updateLanguage(next)
        }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            repository.updateLanguage(lang)
        }
    }

    fun toggleGlassThemeMode(useDarkGlass: Boolean) {
        viewModelScope.launch {
            repository.toggleThemeMode(useDarkGlass)
        }
    }

    fun setShowCardQuickActions(enabled: Boolean) {
        viewModelScope.launch {
            repository.setShowCardQuickActions(enabled)
        }
    }

    fun updateBusinessSettings(
        businessName: String,
        ownerPhone: String,
        currencySymbol: String,
        accountType: String? = null
    ) {
        recordLocalMutation()
        viewModelScope.launch {
            repository.updateBusinessSettings(businessName, ownerPhone, currencySymbol, accountType)
            if (_partySyncState.value.isSignedIn && checkIsOnline()) {
                PartySyncService.updateProfile(
                    context = getApplication(),
                    phone = ownerPhone.trim(),
                    businessName = businessName.trim(),
                    currencySymbol = currencySymbol.ifBlank { "৳" }
                ).onSuccess { profile ->
                    _partySyncState.value = _partySyncState.value.copy(
                        phone = profile.phone,
                        businessName = profile.businessName
                    )
                }
            }
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            _statusBannerMessage.value = if (isBn) {
                "✅ প্রোফাইল তথ্য ও কারেন্সি আপডেট করা হয়েছে"
            } else {
                "✅ Profile & currency updated"
            }
            triggerAutoSyncGoogleDocsIfConfigured()
        }
    }

    fun setAccountType(accountType: String) {
        viewModelScope.launch {
            repository.updateAccountType(accountType)
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            val isInd = accountType.equals("INDIVIDUAL", ignoreCase = true)
            _statusBannerMessage.value = if (isBn) {
                if (isInd) "✅ ব্যক্তিগত (Individual) খাতা মোড চালু হয়েছে" else "✅ ব্যবসা (Business) খাতা মোড চালু হয়েছে"
            } else {
                if (isInd) "✅ Switched to Individual Ledger mode" else "✅ Switched to Business Ledger mode"
            }
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBiometricLockEnabled(enabled)
            if (enabled) {
                _isBiometricUnlocked.value = true
            }
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            _statusBannerMessage.value = if (enabled) {
                if (isBn) "🔒 বায়োমেট্রিক লগইন চালু করা হয়েছে" else "🔒 Biometric App Lock enabled"
            } else {
                if (isBn) "🔓 বায়োমেট্রিক লগইন বন্ধ করা হয়েছে" else "🔓 Biometric App Lock disabled"
            }
        }
    }

    fun completeInitialSetup(
        businessName: String,
        ownerPhone: String,
        currencySymbol: String,
        language: String,
        accountType: String = "BUSINESS",
        firstCustomerName: String = "",
        firstCustomerPhone: String = "",
        firstCustomerPartyType: String = "CUSTOMER",
        firstCustomerOpeningDebit: Double = 0.0,
        firstCustomerOpeningCredit: Double = 0.0
    ) {
        viewModelScope.launch {
            repository.completeInitialSetup(
                businessName = businessName,
                ownerPhone = ownerPhone,
                currencySymbol = currencySymbol,
                language = language,
                accountType = accountType
            )
            if (_partySyncState.value.isSignedIn && checkIsOnline()) {
                PartySyncService.updateProfile(
                    context = getApplication(),
                    phone = ownerPhone.trim(),
                    businessName = businessName.trim(),
                    currencySymbol = currencySymbol.ifBlank { "৳" }
                ).onSuccess { profile ->
                    _partySyncState.value = _partySyncState.value.copy(
                        phone = profile.phone,
                        businessName = profile.businessName
                    )
                }
            }
            if (firstCustomerName.isNotBlank()) {
                val appCtx = getApplication<Application>()
                val resolvedPhoto = lookupAndSaveContactPhotoForPhone(appCtx, firstCustomerPhone, "customer_new")
                val isBn = !language.equals("EN", ignoreCase = true)
                val safeDebit = if (MoneyMath.isValidPositiveAmount(firstCustomerOpeningDebit)) firstCustomerOpeningDebit else 0.0
                val safeCredit = if (MoneyMath.isValidPositiveAmount(firstCustomerOpeningCredit)) firstCustomerOpeningCredit else 0.0
                val palette = listOf(0xFF0284C7, 0xFFE11D48, 0xFF10B981, 0xFFD97706, 0xFF8B5CF6, 0xFF2563EB)
                val color = palette[Math.floorMod(firstCustomerName.trim().hashCode(), palette.size)]
                repository.addCustomerWithOpeningTransactions(
                    name = firstCustomerName.trim(),
                    phone = firstCustomerPhone.trim(),
                    partyType = firstCustomerPartyType,
                    address = "",
                    avatarColorHex = color,
                    photoUri = resolvedPhoto,
                    openingDebit = safeDebit,
                    openingCredit = safeCredit,
                    openingCategory = if (isBn) "প্রারম্ভিক জের" else "Opening Balance",
                    openingNote = if (isBn) "প্রারম্ভিক জের" else "Opening Balance"
                )
                triggerAutoSyncGoogleDocsIfConfigured()
            }
        }
    }

    fun addCustomCategory(category: String) {
        viewModelScope.launch {
            repository.addCustomCategory(category)
        }
    }

    fun removeCustomCategory(category: String) {
        viewModelScope.launch {
            repository.removeCustomCategory(category)
        }
    }

    fun clearAllCategories() {
        viewModelScope.launch {
            repository.clearAllCategories()
        }
    }

    fun addPaymentMethod(method: String) {
        viewModelScope.launch {
            repository.addPaymentMethod(method)
        }
    }

    fun removePaymentMethod(method: String) {
        viewModelScope.launch {
            repository.removePaymentMethod(method)
        }
    }

    fun clearAllPaymentMethods() {
        viewModelScope.launch {
            repository.clearAllPaymentMethods()
        }
    }

    fun setAutoSyncGoogleDocs(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoSyncGoogleDocs(enabled)
        }
    }

    fun updateCustomGoogleDocId(docIdOrUrl: String) {
        val cleanId = GoogleDocsSyncService.extractDocIdFromInput(docIdOrUrl)
        viewModelScope.launch {
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            if (docIdOrUrl.isNotBlank() && cleanId.isEmpty()) {
                _statusBannerMessage.value = if (isBn) {
                    "⚠️ সঠিক Google Doc লিংক বা ID দিন"
                } else {
                    "⚠️ Please enter a valid Google Doc link or ID"
                }
                return@launch
            }
            repository.updateGoogleDocsSyncInfo(cleanId, syncedAtMillis = 0L)
            _statusBannerMessage.value = if (isBn) {
                "✅ Google Doc লিংক যুক্ত হয়েছে"
            } else {
                "✅ Linked Google Doc ID saved"
            }
        }
    }

    fun performGoogleDocsSync(
        @Suppress("UNUSED_PARAMETER") context: Context,
        action: GoogleDocsSyncAction,
        customDocIdInput: String? = null,
        onNeedsConsent: (IntentSender, GoogleDocsSyncAction, String?) -> Unit,
        onNeedsSignInIntent: (Intent, GoogleDocsSyncAction, String?) -> Unit = { _, _, _ -> }
    ) {
        setPendingSyncTarget(action, customDocIdInput)
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            syncMutex.withLock {
                _isSyncingGoogleDocs.value = true
                try {
                    handleAuthOutcome(
                        authOutcome = GoogleDocsSyncService.authorizeGoogleDocs(appCtx),
                        action = action,
                        customDocIdInput = customDocIdInput,
                        onNeedsConsent = { sender, act, doc ->
                            suppressNextAutoLock()
                            onNeedsConsent(sender, act, doc)
                        },
                        onNeedsSignInIntent = { intent, act, doc ->
                            suppressNextAutoLock()
                            onNeedsSignInIntent(intent, act, doc)
                        }
                    )
                } finally {
                    _isSyncingGoogleDocs.value = false
                }
            }
        }
    }

    fun onGoogleDocsConsentResult(
        @Suppress("UNUSED_PARAMETER") context: Context,
        intent: Intent?,
        action: GoogleDocsSyncAction,
        customDocIdInput: String?,
        onNeedsConsent: (IntentSender, GoogleDocsSyncAction, String?) -> Unit = { _, _, _ -> },
        onNeedsSignInIntent: (Intent, GoogleDocsSyncAction, String?) -> Unit
    ) {
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            syncMutex.withLock {
                _isSyncingGoogleDocs.value = true
                try {
                    val outcome = GoogleDocsSyncService.extractTokenFromResolution(appCtx, intent)
                    handleAuthOutcome(
                        authOutcome = outcome,
                        action = action,
                        customDocIdInput = customDocIdInput,
                        onNeedsConsent = { sender, act, doc ->
                            suppressNextAutoLock()
                            onNeedsConsent(sender, act, doc)
                        },
                        onNeedsSignInIntent = { siIntent, act, doc ->
                            suppressNextAutoLock()
                            onNeedsSignInIntent(siIntent, act, doc)
                        }
                    )
                } finally {
                    _isSyncingGoogleDocs.value = false
                }
            }
        }
    }

    fun onGoogleSignInActivityResult(
        @Suppress("UNUSED_PARAMETER") context: Context,
        intent: Intent?,
        action: GoogleDocsSyncAction,
        customDocIdInput: String?,
        resultCode: Int = Activity.RESULT_OK,
        onNeedsConsent: (IntentSender, GoogleDocsSyncAction, String?) -> Unit = { _, _, _ -> },
        onNeedsSignInIntent: (Intent, GoogleDocsSyncAction, String?) -> Unit
    ) {
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            syncMutex.withLock {
                _isSyncingGoogleDocs.value = true
                try {
                    val outcome = GoogleDocsSyncService.extractTokenFromGoogleSignInIntent(
                        appCtx,
                        intent,
                        resultCode
                    )
                    handleAuthOutcome(
                        authOutcome = outcome,
                        action = action,
                        customDocIdInput = customDocIdInput,
                        onNeedsConsent = { sender, act, doc ->
                            suppressNextAutoLock()
                            onNeedsConsent(sender, act, doc)
                        },
                        onNeedsSignInIntent = { siIntent, act, doc ->
                            suppressNextAutoLock()
                            onNeedsSignInIntent(siIntent, act, doc)
                        }
                    )
                } finally {
                    _isSyncingGoogleDocs.value = false
                }
            }
        }
    }

    private suspend fun <T> withTokenRefresh(
        appContext: Context,
        initialToken: String,
        block: suspend (String) -> Result<T>
    ): Pair<String, Result<T>> {
        val first = block(initialToken)
        val err = first.exceptionOrNull()
        if (err is HttpStatusException && err.code == 401) {
            GoogleDocsSyncService.clearCachedToken(appContext, initialToken)
            val refreshed = GoogleDocsSyncService.authorizeGoogleDocs(appContext)
            if (refreshed is GoogleDocsAuthOutcome.Authorized) {
                return refreshed.accessToken to block(refreshed.accessToken)
            }
        }
        return initialToken to first
    }

    private suspend fun handleAuthOutcome(
        authOutcome: GoogleDocsAuthOutcome,
        action: GoogleDocsSyncAction,
        customDocIdInput: String?,
        onNeedsConsent: (IntentSender, GoogleDocsSyncAction, String?) -> Unit,
        onNeedsSignInIntent: (Intent, GoogleDocsSyncAction, String?) -> Unit
    ) {
        when (authOutcome) {
            is GoogleDocsAuthOutcome.Authorized -> {
                executeAuthorizedGoogleDocsSync(
                    accessToken = authOutcome.accessToken,
                    action = action,
                    customDocIdInput = customDocIdInput
                )
            }
            is GoogleDocsAuthOutcome.NeedsResolution -> {
                onNeedsConsent(authOutcome.intentSender, action, customDocIdInput)
            }
            is GoogleDocsAuthOutcome.NeedsSignInIntent -> {
                onNeedsSignInIntent(authOutcome.signInIntent, action, customDocIdInput)
            }
            is GoogleDocsAuthOutcome.Error -> {
                val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
                if (action == GoogleDocsSyncAction.SIGN_IN_ONLY) {
                    _statusBannerMessage.value = if (isBn) {
                        "⚠️ গুগল লগইন সম্পন্ন হয়নি: ${authOutcome.message}"
                    } else {
                        "⚠️ Google sign-in not completed: ${authOutcome.message}"
                    }
                } else {
                    _isSyncFailedOfflineMode.value = true
                    repository.setPendingCloudSync(true, authOutcome.message)
                    _statusBannerMessage.value = if (isBn) {
                        "📴 অফলাইন মোড (সিঙ্ক ব্যর্থ): ${authOutcome.message}"
                    } else {
                        "📴 Offline Mode (Sync failed): ${authOutcome.message}"
                    }
                }
            }
        }
    }

    private suspend fun executeAuthorizedGoogleDocsSync(
        accessToken: String,
        action: GoogleDocsSyncAction,
        customDocIdInput: String?
    ) {
        val appContext = getApplication<Application>()
        var activeToken = accessToken
        val fetchedGooglePhoto = GoogleDocsSyncService.fetchAndSaveGoogleProfilePhoto(appContext, activeToken)
        if (!fetchedGooglePhoto.isNullOrBlank()) {
            repository.updateGooglePhotoUrl(fetchedGooglePhoto)
        }
        _signedInEmail.value = GoogleDocsSyncService.getSignedInEmail(appContext)
        val syncedEmail = _signedInEmail.value.orEmpty()
        if (syncedEmail.isNotBlank()) {
            viewModelScope.launch {
                tryAutoConnectPartySyncForGoogleEmail(syncedEmail, ignoreExplicitSignOut = true)
            }
        }
        val currentSettings = currentSettingsSnapshot()
        val isBn = !currentSettings.language.equals("EN", ignoreCase = true)
        val tombstones = repository.getPendingDeletionTombstones()

        when (action) {
            GoogleDocsSyncAction.SIGN_IN_ONLY -> {
                _isSyncFailedOfflineMode.value = false
                repository.setPendingCloudSync(false, "")
                val email = _signedInEmail.value.orEmpty()
                val localCustomers = repository.getAllCustomersSnapshot()
                val localTransactions = repository.getAllTransactionsSnapshot()

                if (localCustomers.isEmpty() && localTransactions.isEmpty()) {
                    val (nextToken, discovered) = withTokenRefresh(appContext, activeToken) { tok ->
                        GoogleDocsSyncService.findAndPullLatestCloudBackup(
                            accessToken = tok,
                            preferredDocId = currentSettings.syncedGoogleDocId,
                            preferredSheetId = currentSettings.syncedGoogleSheetId
                        )
                    }
                    activeToken = nextToken
                    if (discovered.isSuccess) {
                        val backup = discovered.getOrThrow()
                        val importRes = repository.importBackupJson(backup.jsonPayload)
                        if (importRes.isSuccess) {
                            val (cCount, tCount) = importRes.getOrThrow()
                            if (backup.isSpreadsheet) {
                                repository.updateGoogleSheetsSyncInfo(backup.id, System.currentTimeMillis())
                            } else {
                                repository.updateGoogleDocsSyncInfo(backup.id, System.currentTimeMillis())
                            }
                            scanExistingCustomersForContactPhotos(appContext, showBannerOnResult = false)
                            val isInd = currentSettings.accountType.equals("INDIVIDUAL", ignoreCase = true)
                            _statusBannerMessage.value = if (isBn) {
                                val partyUnitBn = if (isInd) "টি হিসাব" else "জন কাস্টমার"
                                "✅ লগইন সফল ও ক্লাউড থেকে $cCount $partyUnitBn এবং $tCount টি লেনদেন রিস্টোর হয়েছে!"
                            } else {
                                val partyUnitEn = if (isInd) "accounts" else "customers"
                                "✅ Signed in & restored $cCount $partyUnitEn and $tCount transactions from Cloud!"
                            }
                            return
                        }
                    }
                }

                _statusBannerMessage.value = if (isBn) {
                    if (email.isNotBlank()) "✅ Google অ্যাকাউন্ট লগইন সফল ($email)" else "✅ Google অ্যাকাউন্ট লগইন সফল!"
                } else {
                    if (email.isNotBlank()) "✅ Signed in to Google ($email)" else "✅ Signed in to Google!"
                }
            }

            GoogleDocsSyncAction.AUTO_RESTORE -> {
                val hadPendingOffline = currentSettings.hasPendingCloudSync
                val (nextToken, discoveredRes) = withTokenRefresh(appContext, activeToken) { tok ->
                    GoogleDocsSyncService.findAndPullLatestCloudBackup(
                        accessToken = tok,
                        preferredDocId = customDocIdInput?.takeIf { it.isNotBlank() } ?: currentSettings.syncedGoogleDocId,
                        preferredSheetId = currentSettings.syncedGoogleSheetId
                    )
                }
                activeToken = nextToken

                discoveredRes.onSuccess { backup ->
                    val preserveSince = if (backup.isSpreadsheet) {
                        currentSettings.lastSheetSyncedAtMillis
                    } else {
                        currentSettings.lastSyncedAtMillis
                    }
                    val importRes = repository.importBackupJson(
                        jsonContent = backup.jsonPayload,
                        excludedCustomerIds = tombstones.customerIds,
                        excludedTxIds = tombstones.txIds,
                        preserveLocalNewerThanMillis = preserveSince,
                        excludedCustomerUuids = tombstones.customerUuids,
                        excludedTxUuids = tombstones.txUuids
                    )
                    importRes.onSuccess { (cCount, tCount) ->
                        _isSyncFailedOfflineMode.value = false
                        if (backup.isSpreadsheet) {
                            repository.updateGoogleSheetsSyncInfo(backup.id, System.currentTimeMillis())
                            if (hadPendingOffline) {
                                val mergedSettings = currentSettingsSnapshot()
                                val pushRes = GoogleDocsSyncService.syncLedgerToGoogleSheet(
                                    accessToken = activeToken,
                                    existingSheetId = backup.id,
                                    settings = mergedSettings,
                                    customers = repository.getAllCustomersSnapshot(),
                                    transactions = repository.getAllTransactionsSnapshot(),
                                    rawBackupJson = repository.exportBackupJson(mergedSettings)
                                )
                                pushRes.onSuccess { pRes ->
                                    repository.updateGoogleSheetsSyncInfo(
                                        sheetId = pRes.documentId,
                                        syncedAtMillis = pRes.syncedAtMillis,
                                        syncedMutationVersion = mergedSettings.localMutationVersion
                                    )
                                    repository.clearPendingDeletionTombstones()
                                }
                            }
                        } else {
                            val meta = GoogleDocsSyncService.getDocMetadata(activeToken, backup.id).getOrNull()
                            val revId = meta?.revisionId.orEmpty()
                            val effectiveTime = meta?.modifiedTimeMillis ?: System.currentTimeMillis()
                            repository.updateGoogleDocsSyncInfo(backup.id, effectiveTime, revId)
                            if (hadPendingOffline) {
                                val mergedSettings = currentSettingsSnapshot()
                                val pushRes = GoogleDocsSyncService.syncLedgerToGoogleDoc(
                                    accessToken = activeToken,
                                    existingDocId = backup.id,
                                    settings = mergedSettings,
                                    customers = repository.getAllCustomersSnapshot(),
                                    transactions = repository.getAllTransactionsSnapshot(),
                                    rawBackupJson = repository.exportBackupJson(mergedSettings)
                                )
                                pushRes.onSuccess { pRes ->
                                    repository.updateGoogleDocsSyncInfo(
                                        docId = pRes.documentId,
                                        syncedAtMillis = pRes.syncedAtMillis,
                                        revisionId = pRes.revisionId,
                                        syncedMutationVersion = mergedSettings.localMutationVersion
                                    )
                                    repository.clearPendingDeletionTombstones()
                                }
                            }
                        }
                        scanExistingCustomersForContactPhotos(appContext, showBannerOnResult = false)
                        val sourceName = if (backup.isSpreadsheet) "Google Sheets" else "Google Docs"
                        val isInd = currentSettings.accountType.equals("INDIVIDUAL", ignoreCase = true)
                        _statusBannerMessage.value = if (isBn) {
                            val partyUnitBn = if (isInd) "টি হিসাব" else "জন কাস্টমার"
                            "✅ $sourceName থেকে $cCount $partyUnitBn ও $tCount টি লেনদেন রিস্টোর হয়েছে!"
                        } else {
                            val partyUnitEn = if (isInd) "accounts" else "customers"
                            "✅ Restored $cCount $partyUnitEn & $tCount transactions from $sourceName!"
                        }
                    }.onFailure { err ->
                        _statusBannerMessage.value = if (isBn) {
                            "❌ ডাটা রিস্টোর ত্রুটি: ${err.localizedMessage}"
                        } else {
                            "❌ Restore parse error: ${err.localizedMessage}"
                        }
                    }
                }.onFailure {
                    _statusBannerMessage.value = if (isBn) {
                        "ℹ️ এই Google অ্যাকাউন্টের Drive-এ পূর্বের কোনো ব্যাকআপ পাওয়া যায়নি। লিংক থাকলে নিচে দিন।"
                    } else {
                        "ℹ️ No existing TK Pro backup found in this Google Drive. Paste a Doc/Sheet link if you have one."
                    }
                }
            }

            GoogleDocsSyncAction.PUSH_TO_DOCS -> {
                val resolvedDocId = customDocIdInput?.takeIf { it.isNotBlank() }
                    ?.let { GoogleDocsSyncService.extractDocIdFromInput(it) }
                    ?: currentSettings.syncedGoogleDocId
                val customers = repository.getAllCustomersSnapshot()
                val transactions = repository.getAllTransactionsSnapshot()
                val rawJson = repository.exportBackupJson(currentSettings)
                val (_, result) = withTokenRefresh(appContext, activeToken) { tok ->
                    GoogleDocsSyncService.syncLedgerToGoogleDoc(
                        accessToken = tok,
                        existingDocId = resolvedDocId,
                        settings = currentSettings,
                        customers = customers,
                        transactions = transactions,
                        rawBackupJson = rawJson
                    )
                }
                result.onSuccess { syncRes ->
                    _isSyncFailedOfflineMode.value = false
                    repository.updateGoogleDocsSyncInfo(
                        docId = syncRes.documentId,
                        syncedAtMillis = syncRes.syncedAtMillis,
                        revisionId = syncRes.revisionId,
                        syncedMutationVersion = currentSettings.localMutationVersion
                    )
                    if (currentSettings.syncedGoogleSheetId.isBlank()) {
                        repository.clearPendingDeletionTombstones()
                    }
                    lastPushedPayloadHash = computeCanonicalHash(canonicalizeJsonForHash(rawJson))
                    _statusBannerMessage.value = if (isBn) {
                        "✅ Google Docs-এ লাইভ সিঙ্ক সম্পন্ন হয়েছে!"
                    } else {
                        "✅ Live synced to Google Docs!"
                    }
                }.onFailure { err ->
                    _isSyncFailedOfflineMode.value = true
                    repository.setPendingCloudSync(true, err.localizedMessage ?: "Doc sync failed")
                    _statusBannerMessage.value = if (isBn) {
                        "📴 অফলাইন মোড — Google Docs সিঙ্ক ব্যর্থ: ${err.localizedMessage}"
                    } else {
                        "📴 Offline Mode — Google Docs sync failed: ${err.localizedMessage}"
                    }
                }
            }

            GoogleDocsSyncAction.PULL_FROM_DOCS -> {
                var resolvedDocId = customDocIdInput?.takeIf { it.isNotBlank() }
                    ?.let { GoogleDocsSyncService.extractDocIdFromInput(it) }
                    ?: currentSettings.syncedGoogleDocId

                if (resolvedDocId.isBlank()) {
                    resolvedDocId = GoogleDocsSyncService.findLatestBackupDocId(activeToken).orEmpty()
                }

                if (resolvedDocId.isBlank()) {
                    executeAuthorizedGoogleDocsSync(
                        accessToken = activeToken,
                        action = GoogleDocsSyncAction.AUTO_RESTORE,
                        customDocIdInput = null
                    )
                    return
                }

                val hadPendingOffline = currentSettings.hasPendingCloudSync
                val (nextToken, pullRes) = withTokenRefresh(appContext, activeToken) { tok ->
                    GoogleDocsSyncService.pullLedgerFromGoogleDoc(
                        accessToken = tok,
                        documentId = resolvedDocId
                    )
                }
                activeToken = nextToken

                pullRes.onSuccess { jsonPayload ->
                    val importRes = repository.importBackupJson(
                        jsonContent = jsonPayload,
                        excludedCustomerIds = tombstones.customerIds,
                        excludedTxIds = tombstones.txIds,
                        preserveLocalNewerThanMillis = currentSettings.lastSyncedAtMillis,
                        excludedCustomerUuids = tombstones.customerUuids,
                        excludedTxUuids = tombstones.txUuids
                    )
                    importRes.onSuccess { (cCount, tCount) ->
                        _isSyncFailedOfflineMode.value = false
                        val meta = GoogleDocsSyncService.getDocMetadata(activeToken, resolvedDocId).getOrNull()
                        val revId = meta?.revisionId.orEmpty()
                        val effectiveTime = meta?.modifiedTimeMillis ?: System.currentTimeMillis()
                        repository.updateGoogleDocsSyncInfo(
                            docId = resolvedDocId,
                            syncedAtMillis = effectiveTime,
                            revisionId = revId
                        )
                        if (hadPendingOffline) {
                            val mergedSettings = currentSettingsSnapshot()
                            val pushRes = GoogleDocsSyncService.syncLedgerToGoogleDoc(
                                accessToken = activeToken,
                                existingDocId = resolvedDocId,
                                settings = mergedSettings,
                                customers = repository.getAllCustomersSnapshot(),
                                transactions = repository.getAllTransactionsSnapshot(),
                                rawBackupJson = repository.exportBackupJson(mergedSettings)
                            )
                            pushRes.onSuccess { pRes ->
                                repository.updateGoogleDocsSyncInfo(
                                    docId = pRes.documentId,
                                    syncedAtMillis = pRes.syncedAtMillis,
                                    revisionId = pRes.revisionId,
                                    syncedMutationVersion = mergedSettings.localMutationVersion
                                )
                                repository.clearPendingDeletionTombstones()
                            }
                        }
                        scanExistingCustomersForContactPhotos(appContext, showBannerOnResult = false)
                        val isInd = currentSettings.accountType.equals("INDIVIDUAL", ignoreCase = true)
                        _statusBannerMessage.value = if (isBn) {
                            val partyUnitBn = if (isInd) "টি হিসাব" else "জন কাস্টমার"
                            "✅ Google Docs থেকে $cCount $partyUnitBn ও $tCount টি লেনদেন রিস্টোর হয়েছে!"
                        } else {
                            val partyUnitEn = if (isInd) "accounts" else "customers"
                            "✅ Restored $cCount $partyUnitEn & $tCount transactions from Google Docs!"
                        }
                    }.onFailure { err ->
                        _isSyncFailedOfflineMode.value = true
                        _statusBannerMessage.value = if (isBn) {
                            "📴 অফলাইন মোড — ডাটা পার্সিং ত্রুটি: ${err.localizedMessage}"
                        } else {
                            "📴 Offline Mode — Data parse error: ${err.localizedMessage}"
                        }
                    }
                }.onFailure { err ->
                    _isSyncFailedOfflineMode.value = true
                    repository.setPendingCloudSync(true, err.localizedMessage ?: "Pull failed")
                    _statusBannerMessage.value = if (isBn) {
                        "📴 অফলাইন মোড — Google Docs থেকে পড়া যায়নি: ${err.localizedMessage}"
                    } else {
                        "📴 Offline Mode — Failed to pull from Google Docs: ${err.localizedMessage}"
                    }
                }
            }

            GoogleDocsSyncAction.PUSH_TO_SHEETS -> {
                val resolvedSheetId = customDocIdInput?.takeIf { it.isNotBlank() }
                    ?.let { GoogleDocsSyncService.extractSheetIdFromInput(it) }
                    ?: currentSettings.syncedGoogleSheetId
                val customers = repository.getAllCustomersSnapshot()
                val transactions = repository.getAllTransactionsSnapshot()
                val rawJson = repository.exportBackupJson(currentSettings)
                val (_, result) = withTokenRefresh(appContext, activeToken) { tok ->
                    GoogleDocsSyncService.syncLedgerToGoogleSheet(
                        accessToken = tok,
                        existingSheetId = resolvedSheetId,
                        settings = currentSettings,
                        customers = customers,
                        transactions = transactions,
                        rawBackupJson = rawJson
                    )
                }
                result.onSuccess { syncRes ->
                    _isSyncFailedOfflineMode.value = false
                    repository.updateGoogleSheetsSyncInfo(
                        sheetId = syncRes.documentId,
                        syncedAtMillis = syncRes.syncedAtMillis,
                        syncedMutationVersion = currentSettings.localMutationVersion
                    )
                    if (currentSettings.syncedGoogleDocId.isBlank()) {
                        repository.clearPendingDeletionTombstones()
                    }
                    lastPushedPayloadHash = computeCanonicalHash(canonicalizeJsonForHash(rawJson))
                    _statusBannerMessage.value = if (isBn) {
                        "✅ Google Sheets-এ লাইভ সিঙ্ক সম্পন্ন হয়েছে!"
                    } else {
                        "✅ Live synced to Google Sheets!"
                    }
                }.onFailure { err ->
                    _isSyncFailedOfflineMode.value = true
                    repository.setPendingCloudSync(true, err.localizedMessage ?: "Sheet sync failed")
                    _statusBannerMessage.value = if (isBn) {
                        "📴 অফলাইন মোড — Google Sheets সিঙ্ক ব্যর্থ: ${err.localizedMessage}"
                    } else {
                        "📴 Offline Mode — Google Sheets sync failed: ${err.localizedMessage}"
                    }
                }
            }

            GoogleDocsSyncAction.PULL_FROM_SHEETS -> {
                var resolvedSheetId = customDocIdInput?.takeIf { it.isNotBlank() }
                    ?.let { GoogleDocsSyncService.extractSheetIdFromInput(it) }
                    ?: currentSettings.syncedGoogleSheetId

                if (resolvedSheetId.isBlank()) {
                    resolvedSheetId = GoogleDocsSyncService.findLatestBackupSheetId(activeToken).orEmpty()
                }

                if (resolvedSheetId.isBlank()) {
                    executeAuthorizedGoogleDocsSync(
                        accessToken = activeToken,
                        action = GoogleDocsSyncAction.AUTO_RESTORE,
                        customDocIdInput = null
                    )
                    return
                }

                val hadPendingOffline = currentSettings.hasPendingCloudSync
                val (nextToken, pullRes) = withTokenRefresh(appContext, activeToken) { tok ->
                    GoogleDocsSyncService.pullLedgerFromGoogleSheet(
                        accessToken = tok,
                        spreadsheetId = resolvedSheetId
                    )
                }
                activeToken = nextToken

                pullRes.onSuccess { jsonPayload ->
                    val importRes = repository.importBackupJson(
                        jsonContent = jsonPayload,
                        excludedCustomerIds = tombstones.customerIds,
                        excludedTxIds = tombstones.txIds,
                        preserveLocalNewerThanMillis = currentSettings.lastSheetSyncedAtMillis,
                        excludedCustomerUuids = tombstones.customerUuids,
                        excludedTxUuids = tombstones.txUuids
                    )
                    importRes.onSuccess { (cCount, tCount) ->
                        _isSyncFailedOfflineMode.value = false
                        val modTime = GoogleDocsSyncService.getFileModifiedTimeMillis(activeToken, resolvedSheetId)
                        repository.updateGoogleSheetsSyncInfo(
                            sheetId = resolvedSheetId,
                            syncedAtMillis = modTime ?: System.currentTimeMillis()
                        )
                        if (hadPendingOffline) {
                            val mergedSettings = currentSettingsSnapshot()
                            val pushRes = GoogleDocsSyncService.syncLedgerToGoogleSheet(
                                accessToken = activeToken,
                                existingSheetId = resolvedSheetId,
                                settings = mergedSettings,
                                customers = repository.getAllCustomersSnapshot(),
                                transactions = repository.getAllTransactionsSnapshot(),
                                rawBackupJson = repository.exportBackupJson(mergedSettings)
                            )
                            pushRes.onSuccess { pRes ->
                                repository.updateGoogleSheetsSyncInfo(
                                    sheetId = pRes.documentId,
                                    syncedAtMillis = pRes.syncedAtMillis,
                                    syncedMutationVersion = mergedSettings.localMutationVersion
                                )
                                repository.clearPendingDeletionTombstones()
                            }
                        }
                        scanExistingCustomersForContactPhotos(appContext, showBannerOnResult = false)
                        val isInd = currentSettings.accountType.equals("INDIVIDUAL", ignoreCase = true)
                        _statusBannerMessage.value = if (isBn) {
                            val partyUnitBn = if (isInd) "টি হিসাব" else "জন কাস্টমার"
                            "✅ Google Sheets থেকে $cCount $partyUnitBn ও $tCount টি লেনদেন রিস্টোর হয়েছে!"
                        } else {
                            val partyUnitEn = if (isInd) "accounts" else "customers"
                            "✅ Restored $cCount $partyUnitEn & $tCount transactions from Google Sheets!"
                        }
                    }.onFailure { err ->
                        _isSyncFailedOfflineMode.value = true
                        _statusBannerMessage.value = if (isBn) {
                            "📴 অফলাইন মোড — ডাটা পার্সিং ত্রুটি: ${err.localizedMessage}"
                        } else {
                            "📴 Offline Mode — Data parse error: ${err.localizedMessage}"
                        }
                    }
                }.onFailure { err ->
                    _isSyncFailedOfflineMode.value = true
                    repository.setPendingCloudSync(true, err.localizedMessage ?: "Sheet pull failed")
                    _statusBannerMessage.value = if (isBn) {
                        "📴 অফলাইন মোড — Google Sheets থেকে পড়া যায়নি: ${err.localizedMessage}"
                    } else {
                        "📴 Offline Mode — Failed to pull from Google Sheets: ${err.localizedMessage}"
                    }
                }
            }
        }
    }

    fun retryOfflineCloudSync() {
        if (_partySyncState.value.isSignedIn && checkIsOnline()) {
            pullPartySyncDelta(showBanner = true, pushPendingAfterPull = true)
        }
        triggerAutoSyncGoogleDocsIfConfigured(
            delayMillis = 0L,
            notifyOnOfflineRecovery = true,
            forceEvenIfAutoSyncOff = true
        )
    }

    private fun triggerAutoSyncGoogleDocsIfConfigured(
        delayMillis: Long = 1200L,
        notifyOnOfflineRecovery: Boolean = false,
        forceEvenIfAutoSyncOff: Boolean = false
    ) {
        val myPushId = googleAutoPushSeq.incrementAndGet()
        autoPushJob?.cancel()
        autoPushJob = viewModelScope.launch {
            var markedSyncing = false
            try {
                val preSettings = currentSettingsSnapshot()
                val hasCloudTarget = preSettings.syncedGoogleDocId.isNotBlank() ||
                    preSettings.syncedGoogleSheetId.isNotBlank()
                if ((preSettings.autoSyncGoogleDocs || forceEvenIfAutoSyncOff) &&
                    hasCloudTarget &&
                    checkIsOnline()
                ) {
                    _isSyncingGoogleDocs.value = true
                    markedSyncing = true
                }
                if (delayMillis > 0L) {
                    delay(delayMillis)
                }
                performAutoPushInternal(notifyOnOfflineRecovery, forceEvenIfAutoSyncOff)
            } finally {
                if (markedSyncing && googleAutoPushSeq.get() == myPushId && !syncMutex.isLocked) {
                    _isSyncingGoogleDocs.value = false
                }
            }
        }
    }

    private suspend fun performAutoPushInternal(
        notifyOnOfflineRecovery: Boolean,
        forceEvenIfAutoSyncOff: Boolean
    ) {
        val appContext = getApplication<Application>()
        val preCheckSettings = currentSettingsSnapshot()
        val hasDoc = preCheckSettings.syncedGoogleDocId.isNotBlank()
        val hasSheet = preCheckSettings.syncedGoogleSheetId.isNotBlank()
        if ((!preCheckSettings.autoSyncGoogleDocs && !forceEvenIfAutoSyncOff) || (!hasDoc && !hasSheet)) {
            return
        }

        val isBn = !preCheckSettings.language.equals("EN", ignoreCase = true)
        if (!checkIsOnline()) {
            _isNetworkOnline.value = false
            _isSyncFailedOfflineMode.value = true
            repository.setPendingCloudSync(
                pending = true,
                errorMessage = if (isBn) "ইন্টারনেট সংযোগ নেই (অফলাইন মোড)" else "No internet connection (Offline Mode)"
            )
            return
        }

        syncMutex.withLock {
            _isSyncingGoogleDocs.value = true
            try {
                val currentSettings = currentSettingsSnapshot()
                val docIdConfigured = currentSettings.syncedGoogleDocId.isNotBlank()
                val sheetIdConfigured = currentSettings.syncedGoogleSheetId.isNotBlank()
                if ((!currentSettings.autoSyncGoogleDocs && !forceEvenIfAutoSyncOff) || (!docIdConfigured && !sheetIdConfigured)) {
                    return
                }

                val authOutcome = GoogleDocsSyncService.authorizeGoogleDocs(appContext)
                if (authOutcome !is GoogleDocsAuthOutcome.Authorized) {
                    _isSyncFailedOfflineMode.value = true
                    val errMsg = (authOutcome as? GoogleDocsAuthOutcome.Error)?.message
                        ?: if (isBn) "ক্লাউড সিঙ্ক অনুমোদন প্রয়োজন" else "Cloud sync authorization required"
                    repository.setPendingCloudSync(true, errMsg)
                    return
                }

                var token = authOutcome.accessToken
                val fetchedGooglePhoto = GoogleDocsSyncService.fetchAndSaveGoogleProfilePhoto(appContext, token)
                if (!fetchedGooglePhoto.isNullOrBlank()) {
                    repository.updateGooglePhotoUrl(fetchedGooglePhoto)
                }

                val tombstones = repository.getPendingDeletionTombstones()

                // 1. Pre-Push Remote Check + Smart Merge before pushing (Docs & Sheets)
                if (docIdConfigured) {
                    val docId = currentSettings.syncedGoogleDocId
                    val (nextToken, metaRes) = withTokenRefresh(appContext, token) { tok ->
                        GoogleDocsSyncService.getDocMetadata(tok, docId)
                    }
                    token = nextToken
                    if (metaRes.isSuccess) {
                        val meta = metaRes.getOrThrow()
                        val lastRevId = currentSettings.lastSyncedDocRevisionId
                        val lastSyncedAt = currentSettings.lastSyncedAtMillis
                        val remoteModTime = meta.modifiedTimeMillis

                        val isRevisionChanged = meta.revisionId.isNotBlank() && lastRevId.isNotBlank() && meta.revisionId != lastRevId
                        val isTimeNewer = remoteModTime != null && remoteModTime > (lastSyncedAt + 2000L)

                        if (isRevisionChanged || isTimeNewer) {
                            val pullRes = GoogleDocsSyncService.pullLedgerFromGoogleDoc(token, docId)
                            if (pullRes.isSuccess) {
                                repository.importBackupJson(
                                    jsonContent = pullRes.getOrThrow(),
                                    excludedCustomerIds = tombstones.customerIds,
                                    excludedTxIds = tombstones.txIds,
                                    preserveLocalNewerThanMillis = lastSyncedAt,
                                    excludedCustomerUuids = tombstones.customerUuids,
                                    excludedTxUuids = tombstones.txUuids
                                )
                            }
                        }
                    }
                }

                if (sheetIdConfigured) {
                    val sheetId = currentSettings.syncedGoogleSheetId
                    val remoteSheetMod = GoogleDocsSyncService.getFileModifiedTimeMillis(token, sheetId)
                    if (remoteSheetMod != null && remoteSheetMod > (currentSettings.lastSheetSyncedAtMillis + 2000L)) {
                        val pullRes = GoogleDocsSyncService.pullLedgerFromGoogleSheet(token, sheetId)
                        if (pullRes.isSuccess) {
                            repository.importBackupJson(
                                jsonContent = pullRes.getOrThrow(),
                                excludedCustomerIds = tombstones.customerIds,
                                excludedTxIds = tombstones.txIds,
                                preserveLocalNewerThanMillis = currentSettings.lastSheetSyncedAtMillis,
                                excludedCustomerUuids = tombstones.customerUuids,
                                excludedTxUuids = tombstones.txUuids
                            )
                        }
                    }
                }

                // 2. Prepare post-merge snapshot
                val refreshedSettings = currentSettingsSnapshot()
                val mutationVersionAtPush = refreshedSettings.localMutationVersion
                val rawJson = repository.exportBackupJson(refreshedSettings)
                val postMergeHash = computeCanonicalHash(canonicalizeJsonForHash(rawJson))

                val customers = repository.getAllCustomersSnapshot()
                val transactions = repository.getAllTransactionsSnapshot()
                var allSucceeded = true
                var failureReason = ""

                if (docIdConfigured) {
                    val (nextToken, res) = withTokenRefresh(appContext, token) { tok ->
                        GoogleDocsSyncService.syncLedgerToGoogleDoc(
                            accessToken = tok,
                            existingDocId = refreshedSettings.syncedGoogleDocId,
                            settings = refreshedSettings,
                            customers = customers,
                            transactions = transactions,
                            rawBackupJson = rawJson
                        )
                    }
                    token = nextToken
                    res.onSuccess { syncRes ->
                        repository.updateGoogleDocsSyncInfo(
                            docId = syncRes.documentId,
                            syncedAtMillis = syncRes.syncedAtMillis,
                            revisionId = syncRes.revisionId,
                            syncedMutationVersion = mutationVersionAtPush
                        )
                    }.onFailure { err ->
                        allSucceeded = false
                        failureReason = err.localizedMessage ?: "Google Docs sync failed"
                    }
                }

                if (sheetIdConfigured) {
                    val (_, sheetRes) = withTokenRefresh(appContext, token) { tok ->
                        GoogleDocsSyncService.syncLedgerToGoogleSheet(
                            accessToken = tok,
                            existingSheetId = refreshedSettings.syncedGoogleSheetId,
                            settings = refreshedSettings,
                            customers = customers,
                            transactions = transactions,
                            rawBackupJson = rawJson
                        )
                    }
                    sheetRes.onSuccess { syncRes ->
                        repository.updateGoogleSheetsSyncInfo(
                            sheetId = syncRes.documentId,
                            syncedAtMillis = syncRes.syncedAtMillis,
                            syncedMutationVersion = mutationVersionAtPush
                        )
                    }.onFailure { err ->
                        allSucceeded = false
                        failureReason = err.localizedMessage ?: "Google Sheets sync failed"
                    }
                }

                if (allSucceeded) {
                    repository.clearPendingDeletionTombstones()
                    lastPushedPayloadHash = postMergeHash
                    lastKnownRemoteDocHash = postMergeHash
                    lastKnownRemoteSheetHash = postMergeHash
                    _isSyncFailedOfflineMode.value = false
                    repository.setPendingCloudSync(false, "")
                    if (notifyOnOfflineRecovery) {
                        _statusBannerMessage.value = if (isBn) {
                            "✅ অফলাইন লেনদেনগুলো Google ক্লাউডে সিঙ্ক হয়েছে!"
                        } else {
                            "✅ Offline transactions synced to Google Cloud!"
                        }
                    }
                } else {
                    _isSyncFailedOfflineMode.value = true
                    repository.setPendingCloudSync(true, failureReason)
                    if (notifyOnOfflineRecovery) {
                        _statusBannerMessage.value = if (isBn) {
                            "📴 অফলাইন মোড: সিঙ্ক ব্যর্থ ($failureReason)"
                        } else {
                            "📴 Offline Mode: Sync failed ($failureReason)"
                        }
                    }
                }
            } finally {
                _isSyncingGoogleDocs.value = false
            }
        }
    }

    /**
     * Checks if Google Docs or Google Sheets has newer changes made outside this device (e.g. from web app)
     * using lightweight metadata calls first, avoiding rate limits and battery drain.
     */
    suspend fun checkForCloudChangesAndMerge(isManual: Boolean = false): Boolean {
        val appContext = getApplication<Application>()
        val preSettings = currentSettingsSnapshot()
        val hasDoc = preSettings.syncedGoogleDocId.isNotBlank()
        val hasSheet = preSettings.syncedGoogleSheetId.isNotBlank()
        if ((!preSettings.autoSyncGoogleDocs && !isManual) || (!hasDoc && !hasSheet)) {
            return false
        }
        if (!checkIsOnline()) {
            return false
        }
        if (!isManual && (syncMutex.isLocked || (System.currentTimeMillis() - lastLocalMutationAtMillis.get() < 8000L))) {
            return false
        }

        if (preSettings.hasPendingCloudSync) {
            performAutoPushInternal(notifyOnOfflineRecovery = false, forceEvenIfAutoSyncOff = true)
            return false
        }

        return syncMutex.withLock {
            val currentSettings = currentSettingsSnapshot()
            if (currentSettings.hasPendingCloudSync) {
                return@withLock false
            }
            if (!isManual && (System.currentTimeMillis() - lastLocalMutationAtMillis.get() < 8000L)) {
                return@withLock false
            }

            val authOutcome = GoogleDocsSyncService.authorizeGoogleDocs(appContext)
            if (authOutcome !is GoogleDocsAuthOutcome.Authorized) {
                return@withLock false
            }

            var token = authOutcome.accessToken
            // Keep silent background metadata checks spinner-free; only show spinner on manual sync or actual pull.
            if (isManual) {
                _isSyncingGoogleDocs.value = true
            }
            var mergedAny = false
            var cloudCheckSucceeded = false
            val isBn = !currentSettings.language.equals("EN", ignoreCase = true)
            val tombstones = repository.getPendingDeletionTombstones()

            try {
                if (hasDoc) {
                    val docId = currentSettings.syncedGoogleDocId
                    val (nextToken, metaRes) = withTokenRefresh(appContext, token) { tok ->
                        GoogleDocsSyncService.getDocMetadata(tok, docId)
                    }
                    token = nextToken
                    if (metaRes.isSuccess) {
                        cloudCheckSucceeded = true
                        val meta = metaRes.getOrThrow()
                        val lastRevId = currentSettings.lastSyncedDocRevisionId
                        val lastSyncedAt = currentSettings.lastSyncedAtMillis
                        val remoteModTime = meta.modifiedTimeMillis

                        val isRevisionChanged = meta.revisionId.isNotBlank() && (lastRevId.isBlank() || meta.revisionId != lastRevId)
                        val isTimeNewer = remoteModTime != null && remoteModTime > (lastSyncedAt + 2000L)

                        if (isManual || isRevisionChanged || isTimeNewer) {
                            if (!isManual && (System.currentTimeMillis() - lastLocalMutationAtMillis.get() < 8000L)) {
                                return@withLock false
                            }
                            _isSyncingGoogleDocs.value = true
                            val pullRes = GoogleDocsSyncService.pullLedgerFromGoogleDoc(token, docId)
                            if (pullRes.isSuccess) {
                                if (!isManual && (System.currentTimeMillis() - lastLocalMutationAtMillis.get() < 8000L)) {
                                    return@withLock false
                                }
                                val rawJson = pullRes.getOrThrow()
                                val remoteHash = computeCanonicalHash(canonicalizeJsonForHash(rawJson))
                                if (remoteHash.isNotBlank() && (isManual || (remoteHash != lastKnownRemoteDocHash && remoteHash != lastPushedPayloadHash))) {
                                    val importRes = repository.importBackupJson(
                                        jsonContent = rawJson,
                                        excludedCustomerIds = tombstones.customerIds,
                                        excludedTxIds = tombstones.txIds,
                                        preserveLocalNewerThanMillis = lastSyncedAt,
                                        excludedCustomerUuids = tombstones.customerUuids,
                                        excludedTxUuids = tombstones.txUuids
                                    )
                                    if (importRes.isSuccess) {
                                        lastKnownRemoteDocHash = remoteHash
                                        val effectiveTimestamp = remoteModTime ?: System.currentTimeMillis()
                                        repository.updateGoogleDocsSyncInfo(
                                            docId = docId,
                                            syncedAtMillis = effectiveTimestamp,
                                            revisionId = meta.revisionId
                                        )
                                        mergedAny = true
                                    }
                                } else if (remoteHash.isNotBlank()) {
                                    lastKnownRemoteDocHash = remoteHash
                                }
                            }
                        }
                    }
                }

                if (hasSheet) {
                    val sheetId = currentSettings.syncedGoogleSheetId
                    // Lightweight Drive modifiedTime check FIRST so Sheets are not downloaded every 12 seconds!
                    val remoteModTime = GoogleDocsSyncService.getFileModifiedTimeMillis(token, sheetId)
                    if (remoteModTime != null) {
                        cloudCheckSucceeded = true
                    }
                    val lastSheetSync = currentSettings.lastSheetSyncedAtMillis
                    val isSheetTimeNewer = remoteModTime != null && remoteModTime > (lastSheetSync + 2000L)
                    if (isManual || isSheetTimeNewer) {
                        if (!isManual && (System.currentTimeMillis() - lastLocalMutationAtMillis.get() < 8000L)) {
                            return@withLock false
                        }
                        _isSyncingGoogleDocs.value = true
                        val (nextToken, pullRes) = withTokenRefresh(appContext, token) { tok ->
                            GoogleDocsSyncService.pullLedgerFromGoogleSheet(tok, sheetId)
                        }
                        token = nextToken
                        if (pullRes.isSuccess) {
                            cloudCheckSucceeded = true
                            if (!isManual && (System.currentTimeMillis() - lastLocalMutationAtMillis.get() < 8000L)) {
                                return@withLock false
                            }
                            val rawJson = pullRes.getOrThrow()
                            val remoteHash = computeCanonicalHash(canonicalizeJsonForHash(rawJson))
                            if (remoteHash.isNotBlank() && (isManual || (remoteHash != lastKnownRemoteSheetHash && remoteHash != lastPushedPayloadHash))) {
                                val importRes = repository.importBackupJson(
                                    jsonContent = rawJson,
                                    excludedCustomerIds = tombstones.customerIds,
                                    excludedTxIds = tombstones.txIds,
                                    preserveLocalNewerThanMillis = lastSheetSync,
                                    excludedCustomerUuids = tombstones.customerUuids,
                                    excludedTxUuids = tombstones.txUuids
                                )
                                if (importRes.isSuccess) {
                                    lastKnownRemoteSheetHash = remoteHash
                                    repository.updateGoogleSheetsSyncInfo(
                                        sheetId = sheetId,
                                        syncedAtMillis = remoteModTime ?: System.currentTimeMillis()
                                    )
                                    mergedAny = true
                                }
                            } else if (remoteHash.isNotBlank()) {
                                lastKnownRemoteSheetHash = remoteHash
                            }
                        }
                    }
                }

                if (cloudCheckSucceeded && !currentSettings.hasPendingCloudSync &&
                    (_isSyncFailedOfflineMode.value || currentSettings.lastSyncError.isNotBlank())
                ) {
                    _isSyncFailedOfflineMode.value = false
                    repository.setPendingCloudSync(false, "")
                }

                if (mergedAny) {
                    _statusBannerMessage.value = if (isBn) {
                        "🔄 ওয়েব অ্যাপ থেকে নতুন তথ্য সিঙ্ক হয়েছে!"
                    } else {
                        "🔄 Synced latest updates from web app!"
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            } finally {
                _isSyncingGoogleDocs.value = false
            }

            mergedAny
        }
    }

    fun exportDatabaseToUri(targetUri: Uri) {
        exportDatabaseToUri(getApplication<Application>(), targetUri)
    }

    fun exportDatabaseToUri(@Suppress("UNUSED_PARAMETER") context: Context, targetUri: Uri) {
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            val currentSettings = currentSettingsSnapshot()
            val isBn = !currentSettings.language.equals("EN", ignoreCase = true)
            try {
                withContext(Dispatchers.IO) {
                    val json = repository.exportBackupJson(
                        currentSettings = currentSettings,
                        includeLocalReceiptPaths = true,
                        prettyPrint = true
                    )
                    val out = appCtx.contentResolver.openOutputStream(targetUri)
                        ?: throw IOException("Unable to open destination file for writing.")
                    out.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    }
                }
                _statusBannerMessage.value = if (isBn) {
                    "✅ JSON ডাটাবেস ব্যাকআপ সফলভাবে সেভ হয়েছে!"
                } else {
                    "✅ JSON database backup saved successfully!"
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _statusBannerMessage.value = if (isBn) {
                    "❌ ব্যাকআপ এক্সপোর্ট ব্যর্থ: ${e.localizedMessage}"
                } else {
                    "❌ Backup export failed: ${e.localizedMessage}"
                }
            }
        }
    }

    fun importDatabaseFromUri(sourceUri: Uri) {
        importDatabaseFromUri(getApplication<Application>(), sourceUri)
    }

    fun importDatabaseFromUri(@Suppress("UNUSED_PARAMETER") context: Context, sourceUri: Uri) {
        viewModelScope.launch {
            val appCtx = getApplication<Application>()
            val preSettings = currentSettingsSnapshot()
            val isBn = !preSettings.language.equals("EN", ignoreCase = true)
            try {
                val result = withContext(Dispatchers.IO) {
                    val stream = appCtx.contentResolver.openInputStream(sourceUri)
                        ?: throw IllegalArgumentException("Empty or unreadable file")
                    val text = stream.use { input ->
                        val buffer = ByteArray(8192)
                        val out = ByteArrayOutputStream()
                        var totalRead = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalRead += read
                            if (totalRead > MAX_JSON_IMPORT_BYTES) {
                                throw IllegalArgumentException("Backup file exceeds maximum 10 MB size limit")
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toString(Charsets.UTF_8.name())
                    }
                    if (text.isBlank()) throw IllegalArgumentException("Empty file")
                    repository.importBackupJson(text)
                }
                val currentSettings = currentSettingsSnapshot()
                val postBn = !currentSettings.language.equals("EN", ignoreCase = true)
                val isInd = currentSettings.accountType.equals("INDIVIDUAL", ignoreCase = true)
                result.onSuccess { (cCount, tCount) ->
                    _isSyncFailedOfflineMode.value = false
                    scanExistingCustomersForContactPhotos(appCtx, showBannerOnResult = false)
                    _statusBannerMessage.value = if (postBn) {
                        val partyUnitBn = if (isInd) "টি হিসাব" else "জন কাস্টমার"
                        "✅ $cCount $partyUnitBn ও $tCount টি লেনদেন রিস্টোর হয়েছে!"
                    } else {
                        val partyUnitEn = if (isInd) "accounts" else "customers"
                        "✅ Restored $cCount $partyUnitEn & $tCount transactions!"
                    }
                }.onFailure { err ->
                    _statusBannerMessage.value = if (postBn) {
                        "❌ JSON ইমপোর্ট ত্রুটি: ${err.localizedMessage}"
                    } else {
                        "❌ JSON import error: ${err.localizedMessage}"
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _statusBannerMessage.value = if (isBn) {
                    "❌ ফাইল পড়তে সমস্যা হয়েছে: ${e.localizedMessage}"
                } else {
                    "❌ Could not read file: ${e.localizedMessage}"
                }
            }
        }
    }

    fun createCameraReceiptUri(context: Context): Pair<Uri, String>? {
        val appCtx = context.applicationContext
        return try {
            val dir = File(appCtx.filesDir, "receipts").apply { mkdirs() }
            val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                appCtx,
                "${appCtx.packageName}.fileprovider",
                file
            )
            uri to file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun copyStreamBounded(
        appContext: Context,
        sourceUri: Uri,
        destFile: File
    ): Boolean {
        val input = appContext.contentResolver.openInputStream(sourceUri) ?: return false
        return input.use { inStream ->
            FileOutputStream(destFile).use { outStream ->
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = inStream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_MEDIA_COPY_BYTES) {
                        throw IOException("Selected image exceeds 15 MB limit")
                    }
                    outStream.write(buf, 0, read)
                }
                outStream.flush()
            }
            destFile.exists() && destFile.length() > 0L
        }
    }

    suspend fun copyGalleryReceiptToInternalStorage(context: Context, sourceUri: Uri): String? {
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            var destFile: File? = null
            try {
                val dir = File(appCtx.filesDir, "receipts").apply { mkdirs() }
                destFile = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
                if (copyStreamBounded(appCtx, sourceUri, destFile)) {
                    destFile.absolutePath
                } else {
                    destFile.delete()
                    null
                }
            } catch (e: Exception) {
                if (e is CancellationException) {
                    destFile?.delete()
                    throw e
                }
                destFile?.delete()
                null
            }
        }
    }

    suspend fun copyAvatarToInternalStorage(
        context: Context,
        sourceUri: Uri,
        prefix: String = "avatar"
    ): String? {
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            var destFile: File? = null
            try {
                val dir = File(appCtx.filesDir, "avatars").apply { mkdirs() }
                destFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
                if (copyStreamBounded(appCtx, sourceUri, destFile)) {
                    destFile.absolutePath
                } else {
                    destFile.delete()
                    null
                }
            } catch (e: Exception) {
                if (e is CancellationException) {
                    destFile?.delete()
                    throw e
                }
                destFile?.delete()
                null
            }
        }
    }

    fun scanExistingCustomersForContactPhotos(showBannerOnResult: Boolean = true) {
        scanExistingCustomersForContactPhotos(getApplication<Application>(), showBannerOnResult)
    }

    fun scanExistingCustomersForContactPhotos(
        @Suppress("UNUSED_PARAMETER") context: Context,
        showBannerOnResult: Boolean = true
    ) {
        val appCtx = getApplication<Application>()
        val hasPermission = ContextCompat.checkSelfPermission(
            appCtx,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            if (showBannerOnResult) {
                viewModelScope.launch {
                    val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
                    _statusBannerMessage.value = if (isBn) {
                        "⚠️ কন্টাক্ট ছবি স্ক্যান করতে Contacts পারমিশন প্রয়োজন"
                    } else {
                        "⚠️ Contacts permission is required to scan contact photos"
                    }
                }
            }
            return
        }

        viewModelScope.launch {
            val matchedCount = withContext(Dispatchers.IO) {
                val customers = repository.getAllCustomersSnapshot()
                val candidates = customers.filter { customer ->
                    val hasPhone = customer.phone.any { it.isDigit() }
                    val existingPhoto = customer.photoUri
                    val missingOrBrokenPhoto = existingPhoto.isNullOrBlank() ||
                        (existingPhoto.startsWith("/") && !File(existingPhoto).exists())
                    hasPhone && missingOrBrokenPhoto
                }
                if (candidates.isEmpty()) return@withContext 0

                val suffixPhotoMap = buildContactSuffixPhotoMap(appCtx)
                var updated = 0

                for (customer in candidates) {
                    val photoUriString = queryPhoneLookupPhotoUri(appCtx, customer.phone)
                        ?: normalizePhoneSuffix(customer.phone)?.let { suffixPhotoMap[it] }

                    if (!photoUriString.isNullOrBlank()) {
                        val savedPath = copyAvatarToInternalStorage(
                            context = appCtx,
                            sourceUri = Uri.parse(photoUriString),
                            prefix = "contact_sync_${customer.id}"
                        )
                        if (!savedPath.isNullOrBlank()) {
                            repository.updateCustomerPhoto(customer.id, savedPath)
                            updated++
                        }
                    }
                }
                updated
            }

            if (showBannerOnResult) {
                val currentSettings = currentSettingsSnapshot()
                val isBn = !currentSettings.language.equals("EN", ignoreCase = true)
                val isInd = currentSettings.accountType.equals("INDIVIDUAL", ignoreCase = true)
                _statusBannerMessage.value = if (matchedCount > 0) {
                    if (isBn) {
                        val partyUnitBn = if (isInd) "টি হিসাবের" else "জন কাস্টমারের"
                        "✅ কন্টাক্ট লিস্ট থেকে $matchedCount $partyUnitBn ছবি যুক্ত হয়েছে!"
                    } else {
                        val partyUnitEn = if (isInd) "accounts" else "customers"
                        "✅ Matched & saved contact photos for $matchedCount $partyUnitEn!"
                    }
                } else {
                    if (isBn) {
                        "ℹ️ কন্টাক্ট লিস্টে নতুন কোনো প্রোফাইল ছবি পাওয়া যায়নি"
                    } else {
                        "ℹ️ No additional contact photos found for existing ledger numbers"
                    }
                }
            }
        }
    }

    private suspend fun lookupAndSaveContactPhotoForPhone(
        context: Context,
        phone: String,
        prefix: String
    ): String? {
        if (phone.isBlank()) return null
        val appCtx = context.applicationContext
        val hasPermission = ContextCompat.checkSelfPermission(
            appCtx,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return null

        return withContext(Dispatchers.IO) {
            val photoUriString = queryPhoneLookupPhotoUri(appCtx, phone)
                ?: normalizePhoneSuffix(phone)?.let { buildContactSuffixPhotoMap(appCtx)[it] }
            if (!photoUriString.isNullOrBlank()) {
                copyAvatarToInternalStorage(appCtx, Uri.parse(photoUriString), prefix)
            } else {
                null
            }
        }
    }

    private fun queryPhoneLookupPhotoUri(context: Context, rawPhone: String): String? {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(trimmed)
            )
            val projection = arrayOf(
                ContactsContract.PhoneLookup.PHOTO_URI,
                ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
            )
            context.contentResolver.query(lookupUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val idxFull = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_URI)
                    val idxThumb = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI)
                    val full = if (idxFull >= 0) cursor.getString(idxFull) else null
                    val thumb = if (idxThumb >= 0) cursor.getString(idxThumb) else null
                    val resolved = full ?: thumb
                    if (!resolved.isNullOrBlank()) {
                        return resolved
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun buildContactSuffixPhotoMap(context: Context): Map<String, String> {
        val map = mutableMapOf<String, String>()
        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
            )
            val selection = "${ContactsContract.CommonDataKinds.Phone.PHOTO_URI} IS NOT NULL OR " +
                "${ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI} IS NOT NULL"
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                null,
                null
            )?.use { cursor ->
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val fullIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                val thumbIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                while (cursor.moveToNext()) {
                    val num = if (numIdx >= 0) cursor.getString(numIdx) else null
                    val photo = (if (fullIdx >= 0) cursor.getString(fullIdx) else null)
                        ?: (if (thumbIdx >= 0) cursor.getString(thumbIdx) else null)
                    val key = normalizePhoneSuffix(num)
                    if (key != null && !photo.isNullOrBlank() && !map.containsKey(key)) {
                        map[key] = photo
                    }
                }
            }
        } catch (_: Exception) {
        }
        return map
    }

    private fun normalizePhoneSuffix(rawPhone: String?): String? {
        if (rawPhone.isNullOrBlank()) return null
        val digits = MoneyMath.normalizeBengaliDigitsToAscii(rawPhone)
            .filter { it.isDigit() }
        if (digits.length < 6) return null
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    // ==================== 2-WAY PARTY SYNC (CLOUDFLARE WORKERS + D1) ====================

    private fun loadSavedPartySyncProfile(context: Context) {
        val profile = PartySyncService.getSavedProfile(context)
        val lastPull = PartySyncService.getLastPullAtMillis(context)
        if (profile != null) {
            _partySyncState.value = _partySyncState.value.copy(
                isSignedIn = true,
                userId = profile.userId,
                email = profile.email,
                displayName = profile.displayName,
                phone = profile.phone,
                businessName = profile.businessName,
                lastPullAtMillis = lastPull
            )
        }
    }

    fun setPendingDeepLinkInviteCode(code: String?) {
        val clean = code?.let { PartySyncService.normalizeInviteCode(it) }?.takeIf { it.isNotBlank() }
        _partySyncState.value = _partySyncState.value.copy(pendingDeepLinkInviteCode = clean)
    }

    fun consumePendingDeepLinkInviteCode() {
        _partySyncState.value = _partySyncState.value.copy(pendingDeepLinkInviteCode = null)
    }

    fun signInPartySync(
        email: String,
        phone: String,
        businessName: String,
        onNeedsConsentIntent: (Intent) -> Unit,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            _partySyncState.value = _partySyncState.value.copy(isBusy = true)
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            val currency = currentSettingsSnapshot().currencySymbol.ifBlank { "৳" }
            when (val tokenRes = PartySyncService.acquireBasicGoogleToken(appCtx, email)) {
                is PartyGoogleTokenResult.NeedsConsent -> {
                    suppressNextAutoLock()
                    _partySyncState.value = _partySyncState.value.copy(isBusy = false)
                    onNeedsConsentIntent(tokenRes.intent)
                    onComplete(false)
                }
                is PartyGoogleTokenResult.Error -> {
                    _partySyncState.value = _partySyncState.value.copy(isBusy = false)
                    _statusBannerMessage.value = tokenRes.message
                    onComplete(false)
                }
                is PartyGoogleTokenResult.Token -> {
                    val authRes = PartySyncService.authenticateWithGoogle(
                        context = appCtx,
                        googleAccessToken = tokenRes.accessToken,
                        phone = phone,
                        businessName = businessName,
                        currencySymbol = currency
                    )
                    authRes.fold(
                        onSuccess = { profile ->
                            _partySyncState.value = _partySyncState.value.copy(
                                isSignedIn = true,
                                userId = profile.userId,
                                email = profile.email,
                                displayName = profile.displayName,
                                phone = profile.phone,
                                businessName = profile.businessName,
                                lastPullAtMillis = 0L,
                                isBusy = false
                            )
                            if (businessName.isNotBlank() || phone.isNotBlank()) {
                                val currSettings = currentSettingsSnapshot()
                                repository.updateBusinessSettings(
                                    businessName = businessName.ifBlank { currSettings.businessName },
                                    ownerPhone = phone.ifBlank { currSettings.ownerPhone },
                                    currencySymbol = currSettings.currencySymbol
                                )
                            }
                            _statusBannerMessage.value = if (isBn) {
                                "✅ ২-ওয়ে পার্টি সিঙ্ক চালু হয়েছে (${profile.email})"
                            } else {
                                "✅ 2-Way Party Sync signed in (${profile.email})"
                            }
                            onComplete(true)
                            pullPartySyncDelta(showBanner = false, pushPendingAfterPull = true)
                        },
                        onFailure = { err ->
                            _partySyncState.value = _partySyncState.value.copy(isBusy = false)
                            _statusBannerMessage.value = err.localizedMessage ?: "Party Sync login failed"
                            onComplete(false)
                        }
                    )
                }
            }
        }
    }

    fun updatePartySyncProfile(phone: String, businessName: String) {
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            _partySyncState.value = _partySyncState.value.copy(isBusy = true)
            val curr = currentSettingsSnapshot()
            val isBn = !curr.language.equals("EN", ignoreCase = true)
            val res = PartySyncService.updateProfile(
                context = appCtx,
                phone = phone,
                businessName = businessName,
                currencySymbol = curr.currencySymbol.ifBlank { "৳" }
            )
            res.fold(
                onSuccess = { profile ->
                    _partySyncState.value = _partySyncState.value.copy(
                        phone = profile.phone,
                        businessName = profile.businessName,
                        displayName = profile.displayName,
                        isBusy = false
                    )
                    _statusBannerMessage.value = if (isBn) {
                        "✅ পার্টি সিঙ্ক প্রোফাইল আপডেট হয়েছে"
                    } else {
                        "✅ Party Sync profile updated"
                    }
                },
                onFailure = { err ->
                    _partySyncState.value = _partySyncState.value.copy(isBusy = false)
                    _statusBannerMessage.value = err.localizedMessage ?: "Profile update failed"
                }
            )
        }
    }

    fun signOutPartySync() {
        val appCtx = getApplication<Application>()
        PartySyncService.signOut(appCtx)
        _partySyncState.value = PartySyncUiState()
        val isBn = !uiState.value.settings.language.equals("EN", ignoreCase = true)
        _statusBannerMessage.value = if (isBn) "পার্টি সিঙ্ক লগআউট সম্পন্ন" else "Signed out of Party Sync"
    }

    fun lookupPartyByPhone(phone: String, onResult: (PartyLookupResult) -> Unit) {
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            val res = PartySyncService.lookupUserByPhone(appCtx, phone)
            onResult(res.getOrDefault(PartyLookupResult(false)))
        }
    }

    fun shareCustomerWithPartySync(
        customerId: Long,
        sendLinkRequest: Boolean,
        onResult: (Result<ShareLedgerOutcome>) -> Unit
    ) {
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            _partySyncState.value = _partySyncState.value.copy(isBusy = true)
            val ensured = repository.ensureCustomerAndTransactionsHaveUuids(customerId)
            if (ensured == null) {
                _partySyncState.value = _partySyncState.value.copy(isBusy = false)
                onResult(Result.failure(IllegalStateException("Customer not found")))
                return@launch
            }
            val (customer, txs) = ensured
            val curr = currentSettingsSnapshot()
            val res = PartySyncService.shareLedger(
                context = appCtx,
                customer = customer,
                transactions = txs,
                currencySymbol = curr.currencySymbol.ifBlank { "৳" },
                sendLinkRequest = sendLinkRequest
            )
            res.onSuccess { outcome ->
                repository.updateCustomerShareInfo(customerId, outcome.ledger)
            }
            _partySyncState.value = _partySyncState.value.copy(isBusy = false)
            onResult(res)
        }
    }

    fun joinSharedLedgerByCode(inviteCode: String, onComplete: (Boolean) -> Unit = {}) {
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            val cleanCode = PartySyncService.normalizeInviteCode(inviteCode)
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            if (cleanCode.length < 4) {
                _statusBannerMessage.value = if (isBn) "সঠিক ইনভাইট কোড লিখুন" else "Enter a valid invite code"
                onComplete(false)
                return@launch
            }
            _partySyncState.value = _partySyncState.value.copy(isBusy = true)
            val localUuid = java.util.UUID.randomUUID().toString()
            val res = PartySyncService.joinLedger(appCtx, cleanCode, localUuid)
            res.fold(
                onSuccess = { outcome ->
                    val myUid = _partySyncState.value.userId
                    repository.applyRemotePartySyncDelta(
                        ledgers = listOf(outcome.ledger),
                        transactions = outcome.transactions,
                        myUserId = myUid
                    )
                    _partySyncState.value = _partySyncState.value.copy(
                        isBusy = false,
                        pendingDeepLinkInviteCode = null
                    )
                    _statusBannerMessage.value = if (isBn) {
                        "✅ '${outcome.ledger.ownerDisplayName}'-এর সাথে ২-ওয়ে খাতা যুক্ত হয়েছে"
                    } else {
                        "✅ Linked 2-way ledger with '${outcome.ledger.ownerDisplayName}'"
                    }
                    onComplete(true)
                },
                onFailure = { err ->
                    _partySyncState.value = _partySyncState.value.copy(isBusy = false)
                    _statusBannerMessage.value = err.localizedMessage ?: "Failed to join ledger"
                    onComplete(false)
                }
            )
        }
    }

    fun respondToIncomingLinkRequest(ledgerId: String, accept: Boolean) {
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            _partySyncState.value = _partySyncState.value.copy(isBusy = true)
            val matchingReq = _partySyncState.value.incomingRequests.firstOrNull { it.ledgerId == ledgerId }
            val normReqPhone = matchingReq?.ownerPhone?.let { PartySyncService.normalizePhoneNumber(it) }.orEmpty()
            val localCustomerMatch = if (accept && normReqPhone.length >= 7) {
                repository.getAllCustomersSnapshot().firstOrNull {
                    PartySyncService.normalizePhoneNumber(it.phone) == normReqPhone
                }
            } else {
                null
            }
            val localUuid = if (localCustomerMatch != null) {
                repository.ensureCustomerAndTransactionsHaveUuids(localCustomerMatch.id)?.first?.uuid
                    ?.takeIf { it.isNotBlank() }
                    ?: java.util.UUID.randomUUID().toString()
            } else {
                java.util.UUID.randomUUID().toString()
            }
            val res = PartySyncService.respondToRequest(appCtx, ledgerId, accept, localUuid)
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            res.fold(
                onSuccess = { outcome ->
                    if (accept) {
                        repository.applyRemotePartySyncDelta(
                            ledgers = listOf(outcome.ledger),
                            transactions = outcome.transactions,
                            myUserId = _partySyncState.value.userId
                        )
                    }
                    val remaining = _partySyncState.value.incomingRequests.filterNot { it.ledgerId == ledgerId }
                    _partySyncState.value = _partySyncState.value.copy(
                        isBusy = false,
                        incomingRequests = remaining
                    )
                    _statusBannerMessage.value = if (accept) {
                        if (isBn) "✅ খাতা রিকোয়েস্ট গৃহীত হয়েছে" else "✅ Ledger link request accepted"
                    } else {
                        if (isBn) "রিকোয়েস্ট বাতিল করা হয়েছে" else "Link request declined"
                    }
                },
                onFailure = { err ->
                    _partySyncState.value = _partySyncState.value.copy(isBusy = false)
                    _statusBannerMessage.value = err.localizedMessage ?: "Request update failed"
                }
            )
        }
    }

    fun confirmOrDisputeSharedTransaction(transactionId: Long, confirm: Boolean) {
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            val tx = repository.ensureTransactionUuid(transactionId) ?: return@launch
            val customer = repository.getCustomerByIdSnapshot(tx.customerId) ?: return@launch
            val ledgerId = customer.sharedLedgerId ?: return@launch
            val res = PartySyncService.confirmTransaction(appCtx, ledgerId, tx.uuid, confirm)
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            res.fold(
                onSuccess = { status ->
                    TransactionNotificationHelper.markTransactionNotified(appCtx, tx.uuid)
                    repository.updateTransactionSyncStatus(transactionId, status)
                    _statusBannerMessage.value = if (confirm) {
                        if (isBn) "✅ লেনদেনটি নিশ্চিত করা হয়েছে" else "✅ Entry confirmed"
                    } else {
                        if (isBn) "⚠️ লেনদেনটিতে আপত্তি জানানো হয়েছে" else "⚠️ Entry marked as disputed"
                    }
                },
                onFailure = { err ->
                    _statusBannerMessage.value = err.localizedMessage ?: "Could not update status"
                }
            )
        }
    }

    private suspend fun handlePartySyncUnauthorized(appCtx: Context) {
        PartySyncService.signOut(appCtx, userInitiated = false)
        _partySyncState.value = PartySyncUiState()
        val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
        _statusBannerMessage.value = if (isBn) {
            "⚠️ পার্টি সিঙ্ক সেশন শেষ হয়েছে — সেটিংস → ২-ওয়ে পার্টি সিঙ্কে আবার সাইন ইন করুন"
        } else {
            "⚠️ Cloud sync session expired — please sign in again in Settings → 2-Way Party Sync"
        }
    }

    private suspend fun tryAutoConnectPartySyncForGoogleEmail(
        email: String,
        ignoreExplicitSignOut: Boolean
    ) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !checkIsOnline()) return
        val appCtx = getApplication<Application>()
        if (!ignoreExplicitSignOut && PartySyncService.wasExplicitlySignedOut(appCtx)) return
        val currentState = _partySyncState.value
        if (currentState.isSignedIn && currentState.email.equals(cleanEmail, ignoreCase = true)) return

        val tokenRes = PartySyncService.acquireBasicGoogleToken(appCtx, cleanEmail)
        if (tokenRes !is PartyGoogleTokenResult.Token) return
        val curr = currentSettingsSnapshot()
        val authRes = PartySyncService.authenticateWithGoogle(
            context = appCtx,
            googleAccessToken = tokenRes.accessToken,
            phone = curr.ownerPhone,
            businessName = curr.businessName,
            currencySymbol = curr.currencySymbol.ifBlank { "৳" }
        )
        authRes.onSuccess { profile ->
            if ((curr.ownerPhone.isBlank() && profile.phone.isNotBlank()) ||
                (curr.businessName.isBlank() && profile.businessName.isNotBlank())
            ) {
                repository.updateBusinessSettings(
                    businessName = curr.businessName.ifBlank { profile.businessName },
                    ownerPhone = curr.ownerPhone.ifBlank { profile.phone },
                    currencySymbol = curr.currencySymbol.ifBlank { profile.currencySymbol }
                )
            }
            _partySyncState.value = _partySyncState.value.copy(
                isSignedIn = true,
                userId = profile.userId,
                email = profile.email,
                displayName = profile.displayName,
                phone = profile.phone,
                businessName = profile.businessName,
                lastPullAtMillis = 0L,
                isBusy = false
            )
            pullPartySyncDelta(showBanner = false, pushPendingAfterPull = true)
        }
    }

    private suspend fun <T> withPartySyncIndicator(block: suspend () -> T): T {
        if (activePartySyncOps.incrementAndGet() > 0) {
            _isSyncingPartyCloud.value = true
        }
        return try {
            block()
        } finally {
            if (activePartySyncOps.decrementAndGet() <= 0) {
                activePartySyncOps.set(0)
                _isSyncingPartyCloud.value = false
            }
        }
    }

    private suspend fun syncPendingLocalChangesToCloudflare(excludeTxUuids: Set<String> = emptySet()) {
        if (!_partySyncState.value.isSignedIn || !checkIsOnline()) return
        if (!isPushingPendingPartySync.compareAndSet(false, true)) return
        val appCtx = getApplication<Application>()
        try {
            val lastPushAt = PartySyncService.getLastPushAtMillis(appCtx)
            val curr = currentSettingsSnapshot()
            val currencySymbol = curr.currencySymbol.ifBlank { "৳" }
            val customers = repository.getAllCustomersSnapshot()
            val allTxs = repository.getAllTransactionsSnapshot()
            val customersById = customers.associateBy { it.id }

            val customersNeedingShare = customers.filter { it.sharedLedgerId.isNullOrBlank() }
            val txsNeedingPush = allTxs.filter { tx ->
                !tx.addedByRemote &&
                    tx.updatedAt > lastPushAt &&
                    tx.uuid !in excludeTxUuids &&
                    !customersById[tx.customerId]?.sharedLedgerId.isNullOrBlank()
            }
            if (customersNeedingShare.isEmpty() && txsNeedingPush.isEmpty()) return

            withPartySyncIndicator {
                val justSharedCustomerIds = mutableSetOf<Long>()
                var hadFailure = false
                var unauthorized = false

                for (customer in customersNeedingShare) {
                    if (!_partySyncState.value.isSignedIn || !checkIsOnline()) break
                    val ensured = repository.ensureCustomerAndTransactionsHaveUuids(customer.id) ?: continue
                    val (cust, txs) = ensured
                    val res = PartySyncService.shareLedger(
                        context = appCtx,
                        customer = cust,
                        transactions = txs,
                        currencySymbol = currencySymbol,
                        sendLinkRequest = false
                    )
                    res.fold(
                        onSuccess = { outcome ->
                            repository.updateCustomerShareInfo(customer.id, outcome.ledger)
                            justSharedCustomerIds.add(customer.id)
                        },
                        onFailure = { err ->
                            if ((err as? HttpStatusException)?.code == 401) {
                                handlePartySyncUnauthorized(appCtx)
                                unauthorized = true
                            } else {
                                hadFailure = true
                            }
                        }
                    )
                    if (unauthorized) return@withPartySyncIndicator
                }

                for (tx in txsNeedingPush) {
                    if (!_partySyncState.value.isSignedIn || !checkIsOnline()) break
                    if (tx.customerId in justSharedCustomerIds) continue
                    val customer = customersById[tx.customerId] ?: continue
                    val ledgerId = customer.sharedLedgerId?.takeIf { it.isNotBlank() } ?: continue
                    val safeTx = if (tx.uuid.isBlank()) {
                        repository.ensureTransactionUuid(tx.id) ?: tx
                    } else {
                        tx
                    }
                    if (safeTx.uuid in excludeTxUuids) continue
                    val pushRes = PartySyncService.pushTransaction(appCtx, ledgerId, safeTx, isDeleted = false)
                    pushRes.onFailure { err ->
                        if ((err as? HttpStatusException)?.code == 401) {
                            handlePartySyncUnauthorized(appCtx)
                            unauthorized = true
                        } else {
                            hadFailure = true
                        }
                    }
                    if (unauthorized) return@withPartySyncIndicator
                }

                if (!hadFailure) {
                    _isSyncFailedOfflineMode.value = false
                    PartySyncService.saveLastPushAtMillis(appCtx, maxOf(lastPushAt, System.currentTimeMillis()))
                } else {
                    _isSyncFailedOfflineMode.value = true
                }
            }
        } finally {
            isPushingPendingPartySync.set(false)
        }
    }

    private suspend fun syncCustomerToCloudflareIfSignedIn(
        customerId: Long,
        sendLinkRequest: Boolean = false
    ) {
        if (!_partySyncState.value.isSignedIn || !checkIsOnline()) return
        val appCtx = getApplication<Application>()
        withPartySyncIndicator {
            val ensured = repository.ensureCustomerAndTransactionsHaveUuids(customerId) ?: return@withPartySyncIndicator
            val (cust, txs) = ensured
            val curr = currentSettingsSnapshot()
            val currencySymbol = curr.currencySymbol.ifBlank { "৳" }
            val res = PartySyncService.shareLedger(
                context = appCtx,
                customer = cust,
                transactions = txs,
                currencySymbol = currencySymbol,
                sendLinkRequest = sendLinkRequest
            )
            res.fold(
                onSuccess = { outcome ->
                    _isSyncFailedOfflineMode.value = false
                    repository.updateCustomerShareInfo(customerId, outcome.ledger)
                },
                onFailure = { err ->
                    if ((err as? HttpStatusException)?.code == 401) {
                        handlePartySyncUnauthorized(appCtx)
                    } else {
                        _isSyncFailedOfflineMode.value = true
                        val isBn = !curr.language.equals("EN", ignoreCase = true)
                        _statusBannerMessage.value = if (isBn) {
                            "⚠️ ওয়েব খাতায় সিঙ্ক ব্যর্থ হয়েছে: ${err.localizedMessage ?: "আবার চেষ্টা করুন"}"
                        } else {
                            "⚠️ Could not sync entry to Web App: ${err.localizedMessage ?: "try Sync All"}"
                        }
                    }
                }
            )
        }
    }

    private suspend fun pushSingleTransactionToPartySync(
        ledgerId: String,
        tx: TransactionEntity,
        isDeleted: Boolean
    ) {
        val appCtx = getApplication<Application>()
        withPartySyncIndicator {
            val safeTx = if (tx.uuid.isBlank()) {
                repository.ensureTransactionUuid(tx.id) ?: tx
            } else {
                tx
            }
            val res = PartySyncService.pushTransaction(appCtx, ledgerId, safeTx, isDeleted)
            res.fold(
                onSuccess = {
                    _isSyncFailedOfflineMode.value = false
                },
                onFailure = { err ->
                    if ((err as? HttpStatusException)?.code == 401) {
                        handlePartySyncUnauthorized(appCtx)
                    } else {
                        _isSyncFailedOfflineMode.value = true
                        val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
                        _statusBannerMessage.value = if (isBn) {
                            "⚠️ ওয়েব খাতায় লেনদেন পাঠানো যায়নি: ${err.localizedMessage ?: "ইন্টারনেট পরীক্ষা করুন"}"
                        } else {
                            "⚠️ Web sync push failed: ${err.localizedMessage ?: "check connection"}"
                        }
                    }
                }
            )
        }
    }

    fun pullPartySyncDelta(
        showBanner: Boolean = true,
        pushPendingAfterPull: Boolean = true
    ) {
        val appCtx = getApplication<Application>()
        if (!_partySyncState.value.isSignedIn || !checkIsOnline()) return
        if (!isPullingPartySync.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val runPull: suspend () -> Unit = {
                    val since = PartySyncService.getLastPullAtMillis(appCtx)
                    val res = PartySyncService.pullDelta(appCtx, since)
                    val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
                    res.fold(
                        onSuccess = { outcome ->
                            _isSyncFailedOfflineMode.value = false
                            val applied = repository.applyRemotePartySyncDelta(
                                ledgers = outcome.ledgers,
                                transactions = outcome.transactions,
                                myUserId = _partySyncState.value.userId
                            )
                            PartySyncService.saveLastPullAtMillis(appCtx, outcome.serverTime)
                            _partySyncState.value = _partySyncState.value.copy(
                                incomingRequests = outcome.incomingRequests,
                                lastPullAtMillis = outcome.serverTime
                            )

                            val currSettings = currentSettingsSnapshot()
                            val currSymbol = currSettings.currencySymbol.ifBlank { "৳" }
                            val namesByLedger = HashMap<String, String>()
                            outcome.ledgers.forEach { l ->
                                val nm = if (l.isOwner) l.partyName else l.ownerDisplayName
                                if (nm.isNotBlank()) namesByLedger[l.ledgerId] = nm
                            }
                            val pendingIncomingTriples = outcome.transactions
                                .filter { it.addedByRemote && !it.isDeleted && it.confirmationStatus == "PENDING" }
                                .map { tx ->
                                    val who = namesByLedger[tx.ledgerId].orEmpty().ifBlank {
                                        if (isBn) "একটি হিসাব" else "A connection"
                                    }
                                    val amtText = LocalizationProvider.formatAmount(tx.amount, currSymbol, isBn)
                                    Triple(tx.id, who, amtText)
                                }
                            val unseenTxCount = TransactionNotificationHelper.notifyNewIncomingTransactions(
                                context = appCtx,
                                newPendingTxs = pendingIncomingTriples,
                                isBn = isBn,
                                postSystemNotification = !isAppInForeground
                            )
                            if (!isAppInForeground) {
                                TransactionNotificationHelper.notifyNewLinkRequests(
                                    context = appCtx,
                                    requests = outcome.incomingRequests,
                                    isBn = isBn
                                )
                            } else if (unseenTxCount > 0 && !showBanner) {
                                _statusBannerMessage.value = if (isBn) {
                                    "🔔 নতুন লেনদেন এসেছে — হোম স্ক্রিনে কনফার্ম করুন"
                                } else {
                                    "🔔 New incoming entry — confirm on Home"
                                }
                            }

                            if (showBanner) {
                                _statusBannerMessage.value = if (isBn) {
                                    "✅ পার্টি সিঙ্ক সম্পন্ন ($applied টি আপডেট)"
                                } else {
                                    "✅ Party sync complete ($applied updates)"
                                }
                            }
                            if (pushPendingAfterPull) {
                                val pulledUuids = outcome.transactions.map { it.id }.toSet()
                                syncPendingLocalChangesToCloudflare(excludeTxUuids = pulledUuids)
                            }
                        },
                        onFailure = { err ->
                            if ((err as? HttpStatusException)?.code == 401) {
                                handlePartySyncUnauthorized(appCtx)
                            } else {
                                _isSyncFailedOfflineMode.value = true
                                if (showBanner) {
                                    _statusBannerMessage.value = err.localizedMessage ?: "Party sync pull failed"
                                }
                            }
                        }
                    )
                }
                if (showBanner) {
                    withPartySyncIndicator { runPull() }
                } else {
                    runPull()
                }
            } finally {
                isPullingPartySync.set(false)
            }
        }
    }

    fun generateWebLoginCode() {
        val state = _partySyncState.value
        if (!state.isSignedIn || state.isBusy) return
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            _partySyncState.value = _partySyncState.value.copy(isBusy = true)
            val isBn = !currentSettingsSnapshot().language.equals("EN", ignoreCase = true)
            val res = PartySyncService.requestWebLoginCode(appCtx)
            res.fold(
                onSuccess = { outcome ->
                    _partySyncState.value = _partySyncState.value.copy(
                        isBusy = false,
                        webLoginCode = outcome.code,
                        webLoginCodeExpiresAt = outcome.expiresAt
                    )
                    _statusBannerMessage.value = if (isBn) {
                        "✅ ওয়েব লগইন কোড তৈরি হয়েছে (৫ মিনিট মেয়াদ)"
                    } else {
                        "✅ Web Login Code ready (valid 5 min)"
                    }
                },
                onFailure = { err ->
                    _partySyncState.value = _partySyncState.value.copy(isBusy = false)
                    _statusBannerMessage.value = err.localizedMessage ?: "Could not create Web Login Code"
                }
            )
        }
    }

    fun syncAllCustomersToCloudflareWeb() {
        val state = _partySyncState.value
        if (!state.isSignedIn || state.isBusy) return
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            val curr = currentSettingsSnapshot()
            val isBn = !curr.language.equals("EN", ignoreCase = true)
            if (!checkIsOnline()) {
                _statusBannerMessage.value = if (isBn) "ইন্টারনেট সংযোগ নেই" else "No internet connection"
                return@launch
            }
            _partySyncState.value = _partySyncState.value.copy(isBusy = true)
            try {
                val customerIds = repository.getAllCustomersSnapshot().map { it.id }
                val currencySymbol = curr.currencySymbol.ifBlank { "৳" }
                var synced = 0
                var failed = 0
                for (customerId in customerIds) {
                    val ensured = repository.ensureCustomerAndTransactionsHaveUuids(customerId)
                    if (ensured == null) {
                        failed++
                        continue
                    }
                    val (cust, txs) = ensured
                    val existingLedgerId = cust.sharedLedgerId
                    if (!existingLedgerId.isNullOrBlank() && cust.sharedLinkStatus == "LINKED") {
                        var txPushFailed = false
                        for (localTx in txs) {
                            if (localTx.addedByRemote) continue
                            val pushRes = PartySyncService.pushTransaction(appCtx, existingLedgerId, localTx, isDeleted = false)
                            if (pushRes.isFailure) {
                                txPushFailed = true
                                break
                            }
                        }
                        if (txPushFailed) failed++ else synced++
                    } else {
                        val res = PartySyncService.shareLedger(
                            context = appCtx,
                            customer = cust,
                            transactions = txs,
                            currencySymbol = currencySymbol,
                            sendLinkRequest = false
                        )
                        res.fold(
                            onSuccess = { outcome ->
                                repository.updateCustomerShareInfo(customerId, outcome.ledger)
                                synced++
                            },
                            onFailure = {
                                failed++
                            }
                        )
                    }
                }
                _statusBannerMessage.value = if (failed == 0) {
                    if (isBn) {
                        "✅ $synced টি কাস্টমার ওয়েব খাতায় সিঙ্ক হয়েছে"
                    } else {
                        "✅ Synced $synced customers to Web App"
                    }
                } else {
                    if (isBn) {
                        "⚠️ $synced টি সিঙ্ক হয়েছে, $failed টি ব্যর্থ হয়েছে"
                    } else {
                        "⚠️ Synced $synced customers, $failed failed"
                    }
                }
            } finally {
                _partySyncState.value = _partySyncState.value.copy(isBusy = false)
            }
        }
    }
}
