package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.PartySyncBackgroundJobService
import com.example.data.TransactionNotificationHelper
import com.example.ui.BiometricLockScreen
import com.example.ui.LedgerViewModel
import com.example.ui.LocalizationProvider
import com.example.ui.MainTab
import com.example.ui.components.AddCustomerBottomSheet
import com.example.ui.components.AddTransactionBottomSheet
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.FirstLaunchSetupDialog
import com.example.ui.components.JoinByInviteCodeDialog
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.PartySyncLoginDialog
import com.example.ui.components.ReceiptViewerDialog
import com.example.ui.components.ShareCustomerLiveLinkDialog
import com.example.ui.components.SmsReminderBottomSheet
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionHistoryScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TallyCyanRefraction
import com.example.ui.theme.TallyEmeraldGreen
import com.example.ui.theme.TallyRubyRed
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var attachedViewModel: LedgerViewModel? = null
    private var initialDeepLinkCode: String? = null

    private fun extractInviteCodeFromIntent(intent: Intent?): String? {
        val uri = intent?.data ?: return null
        if (!uri.scheme.equals("tkpro", ignoreCase = true)) return null
        if (!uri.host.equals("join", ignoreCase = true)) return null
        return uri.getQueryParameter("code")?.trim()?.takeIf { it.isNotEmpty() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initialDeepLinkCode = extractInviteCodeFromIntent(intent)
        PartySyncBackgroundJobService.schedule(this)
        setContent {
            val ledgerViewModel: LedgerViewModel = viewModel()
            attachedViewModel = ledgerViewModel
            LaunchedEffect(initialDeepLinkCode) {
                initialDeepLinkCode?.let {
                    ledgerViewModel.setPendingDeepLinkInviteCode(it)
                    initialDeepLinkCode = null
                }
            }
            val uiState by ledgerViewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(uiState.settings.biometricLockEnabled) {
                if (!BuildConfig.DEBUG && uiState.settings.biometricLockEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            val isDark = uiState.settings.useDarkGlassTheme

            MyApplicationTheme(darkTheme = isDark) {
                TallyKhataProApp(viewModel = ledgerViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val code = extractInviteCodeFromIntent(intent) ?: return
        val vm = attachedViewModel
        if (vm != null) {
            vm.setPendingDeepLinkInviteCode(code)
        } else {
            initialDeepLinkCode = code
        }
    }
}

@Composable
fun TallyKhataProApp(
    viewModel: LedgerViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val partySyncState by viewModel.partySyncState.collectAsStateWithLifecycle()
    val strings = LocalizationProvider.getStrings(
        lang = uiState.settings.language,
        accountType = uiState.settings.accountType
    )
    val useDarkGlass = uiState.settings.useDarkGlassTheme

    var showAddCustomerSheet by rememberSaveable { mutableStateOf(false) }
    var prefillAddCustomerPhone by rememberSaveable { mutableStateOf("") }
    var activeTxSheetType by rememberSaveable { mutableStateOf<String?>(null) }
    var activeTxSheetCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var activeSmsCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var viewingReceiptPath by rememberSaveable { mutableStateOf<String?>(null) }
    var isDashboardSearching by rememberSaveable { mutableStateOf(false) }
    var manualWelcomeStartStep by rememberSaveable { mutableStateOf<Int?>(null) }
    var showExitConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showPartySyncLoginDialog by rememberSaveable { mutableStateOf(false) }
    var showJoinByCodeDialog by rememberSaveable { mutableStateOf(false) }
    var partySyncShareCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(partySyncState.pendingDeepLinkInviteCode) {
        if (!partySyncState.pendingDeepLinkInviteCode.isNullOrBlank()) {
            showJoinByCodeDialog = true
        }
    }

    val partySyncShareCustomer = remember(partySyncShareCustomerId, uiState.customersWithBalance) {
        partySyncShareCustomerId?.let { id ->
            uiState.customersWithBalance.firstOrNull { it.customer.id == id }
        }
    }

    val context = LocalContext.current

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        TransactionNotificationHelper.markAskedNotificationPermission(context)
    }

    LaunchedEffect(partySyncState.isSignedIn) {
        if (partySyncState.isSignedIn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            TransactionNotificationHelper.shouldAskNotificationPermission(context)
        ) {
            TransactionNotificationHelper.markAskedNotificationPermission(context)
            try {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } catch (_: Exception) {
            }
        }
    }

    val editingTransaction = remember(editingTransactionId, uiState.allTransactionsWithCustomer) {
        editingTransactionId?.let { id ->
            uiState.allTransactionsWithCustomer.firstOrNull { it.transaction.id == id }?.transaction
        }
    }
    val activeSmsCustomer = remember(activeSmsCustomerId, uiState.customersWithBalance) {
        activeSmsCustomerId?.let { id ->
            uiState.customersWithBalance.firstOrNull { it.customer.id == id }
        }
    }

    val isSettingsReady = uiState.settings.isSettingsLoaded
    val showBiometricLock = isSettingsReady &&
        uiState.settings.biometricLockEnabled &&
        !uiState.isBiometricUnlocked

    val showWelcomeDialog = isSettingsReady &&
        !showBiometricLock &&
        (manualWelcomeStartStep != null ||
            (!uiState.settings.isSetupCompleted && uiState.customersWithBalance.isEmpty()))

    val hideBarsForSearch = isDashboardSearching &&
        uiState.currentTab == MainTab.DASHBOARD &&
        uiState.selectedCustomerDetail == null

    BackHandler(
        enabled = isSettingsReady && !showWelcomeDialog && !showBiometricLock &&
            uiState.selectedCustomerDetail == null && uiState.currentTab != MainTab.DASHBOARD
    ) {
        viewModel.selectTab(MainTab.DASHBOARD)
    }

    BackHandler(
        enabled = isSettingsReady && !showWelcomeDialog && !showBiometricLock &&
            uiState.selectedCustomerDetail == null &&
            uiState.currentTab == MainTab.DASHBOARD &&
            !showAddCustomerSheet &&
            activeTxSheetType == null &&
            editingTransactionId == null &&
            activeSmsCustomerId == null &&
            viewingReceiptPath == null &&
            !isDashboardSearching
    ) {
        showExitConfirmDialog = true
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForegroundStateChanged(isForeground = true)
                Lifecycle.Event.ON_STOP -> viewModel.onAppForegroundStateChanged(isForeground = false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.statusBannerMessage) {
        if (uiState.statusBannerMessage != null) {
            delay(3500)
            viewModel.clearStatusBanner()
        }
    }

    LiquidGlassBackdrop(useDarkGlass = useDarkGlass) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                !isSettingsReady -> {
                    // Prevent cold-start flash of unlocked ledger before DataStore emits settings
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = TallyCyanRefraction)
                    }
                }

                showBiometricLock -> {
                    BiometricLockScreen(
                        isBn = strings.isBn,
                        isIndividual = strings.isIndividual,
                        useDarkGlass = useDarkGlass,
                        profileName = uiState.settings.businessName.ifBlank { strings.appTitle },
                        profilePhotoUri = uiState.settings.effectiveProfilePhoto,
                        onUnlocked = { viewModel.unlockBiometric() }
                    )
                }

                showWelcomeDialog -> {
                    FirstLaunchSetupDialog(
                        strings = strings,
                        useDarkGlass = useDarkGlass,
                        initialLanguage = uiState.settings.language,
                        initialCurrency = uiState.settings.currencySymbol,
                        initialBusinessName = uiState.settings.businessName,
                        initialOwnerPhone = uiState.settings.ownerPhone,
                        initialAccountType = uiState.settings.accountType,
                        initialStep = manualWelcomeStartStep ?: 0,
                        profilePhotoUri = uiState.settings.effectiveProfilePhoto,
                        onSuppressAutoLock = { viewModel.suppressNextAutoLock() },
                        onUpdateProfilePhoto = { uri ->
                            viewModel.updateOwnerProfilePhoto(uri)
                        },
                        onLanguageChange = { lang -> viewModel.setLanguage(lang) },
                        onThemeChange = { dark -> viewModel.toggleGlassThemeMode(dark) },
                        onAccountTypeChange = { accType -> viewModel.setAccountType(accType) },
                        onSkipSetup = {
                            manualWelcomeStartStep = null
                            if (!uiState.settings.isSetupCompleted) {
                                viewModel.completeInitialSetup(
                                    businessName = uiState.settings.businessName,
                                    ownerPhone = uiState.settings.ownerPhone,
                                    currencySymbol = uiState.settings.currencySymbol,
                                    language = uiState.settings.language,
                                    accountType = uiState.settings.accountType
                                )
                            }
                        },
                        onRestoreFromCloudShortcut = {
                            manualWelcomeStartStep = null
                            viewModel.requestCloudRestoreFromWelcome()
                            viewModel.selectTab(MainTab.SETTINGS)
                        },
                        onCompleteSetup = { bName, oPhone, cSym, lang, accType, firstCustName, firstCustPhone, firstCustPartyType, openDebit, openCredit ->
                            manualWelcomeStartStep = null
                            viewModel.completeInitialSetup(
                                businessName = bName,
                                ownerPhone = oPhone,
                                currencySymbol = cSym,
                                language = lang,
                                accountType = accType,
                                firstCustomerName = firstCustName,
                                firstCustomerPhone = firstCustPhone,
                                firstCustomerPartyType = firstCustPartyType,
                                firstCustomerOpeningDebit = openDebit,
                                firstCustomerOpeningCredit = openCredit
                            )
                        }
                    )
                }

                else -> {
                    if (showExitConfirmDialog) {
                        val exitTitle = if (strings.isBn) "অ্যাপ থেকে বের হতে চান?" else "Exit TK Pro?"
                        val exitMsg = if (strings.isBn) {
                            "আপনি কি নিশ্চিতভাবে অ্যাপ থেকে বের হতে চান? আপনার সকল হিসাব ও লেনদেন নিরাপদে সেভ রয়েছে।"
                        } else {
                            "Are you sure you want to exit the app? All your ledger transactions are securely saved."
                        }

                        ConfirmActionDialog(
                            title = exitTitle,
                            message = exitMsg,
                            confirmLabel = if (strings.isBn) "বের হন" else "Exit",
                            cancelLabel = if (strings.isBn) "থাক" else "Cancel",
                            icon = Icons.AutoMirrored.Filled.ExitToApp,
                            accentColor = TallyRubyRed,
                            useDarkGlass = useDarkGlass,
                            onConfirm = {
                                (context as? Activity)?.finish()
                            },
                            onDismiss = { showExitConfirmDialog = false },
                            confirmTestTag = "confirm_exit_app_button",
                            cancelTestTag = "cancel_exit_app_button"
                        )
                    }

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        contentWindowInsets = WindowInsets.statusBars,
                        topBar = {
                            AnimatedVisibility(
                                visible = !hideBarsForSearch,
                                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                    expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                                    shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium))
                            ) {
                                TopLiquidAppBar(
                                    appTitle = strings.appTitle,
                                    currencySymbol = uiState.settings.currencySymbol.ifBlank { "৳" },
                                    useDarkGlass = useDarkGlass,
                                    profilePhotoUri = uiState.settings.effectiveProfilePhoto,
                                    isSettingsSelected = uiState.selectedCustomerDetail == null && uiState.currentTab == MainTab.SETTINGS,
                                    onSettingsClick = {
                                        if (uiState.selectedCustomerDetail == null && uiState.currentTab == MainTab.SETTINGS) {
                                            viewModel.selectTab(MainTab.DASHBOARD)
                                        } else {
                                            viewModel.selectTab(MainTab.SETTINGS)
                                        }
                                    },
                                    settingsLabel = strings.tabSettings
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            AnimatedContent(
                                targetState = Pair(uiState.selectedCustomerDetail?.customer?.id, uiState.currentTab),
                                transitionSpec = {
                                    val enteringDetail = initialState.first == null && targetState.first != null
                                    val leavingDetail = initialState.first != null && targetState.first == null
                                    when {
                                        enteringDetail -> {
                                            (slideInHorizontally(
                                                initialOffsetX = { fullWidth -> fullWidth / 3 },
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))).togetherWith(
                                                slideOutHorizontally(
                                                    targetOffsetX = { fullWidth -> -fullWidth / 6 },
                                                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                                ) + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
                                            )
                                        }
                                        leavingDetail -> {
                                            (slideInHorizontally(
                                                initialOffsetX = { fullWidth -> -fullWidth / 4 },
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                            ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))).togetherWith(
                                                slideOutHorizontally(
                                                    targetOffsetX = { fullWidth -> fullWidth / 3 },
                                                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                                ) + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
                                            )
                                        }
                                        else -> {
                                            (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                                scaleIn(
                                                    initialScale = 0.97f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )).togetherWith(
                                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                                                    scaleOut(targetScale = 0.97f)
                                            )
                                        }
                                    }
                                },
                                label = "screen_transition"
                            ) { (selectedCustomerId, currentTab) ->
                                val selectedDetail = if (selectedCustomerId != null) {
                                    uiState.selectedCustomerDetail
                                } else {
                                    null
                                }
                                if (selectedDetail != null) {
                                    CustomerDetailScreen(
                                        customerDetail = selectedDetail,
                                        transactions = uiState.selectedCustomerTransactions,
                                        strings = strings,
                                        currency = uiState.settings.currencySymbol,
                                        useDarkGlass = useDarkGlass,
                                        businessName = uiState.settings.businessName,
                                        ownerPhone = uiState.settings.ownerPhone,
                                        onBack = { viewModel.closeCustomerDetail() },
                                        onAddDebit = {
                                            activeTxSheetType = "DEBIT"
                                            activeTxSheetCustomerId = selectedDetail.customer.id
                                        },
                                        onAddCredit = {
                                            activeTxSheetType = "CREDIT"
                                            activeTxSheetCustomerId = selectedDetail.customer.id
                                        },
                                        onOpenSmsReminder = {
                                            activeSmsCustomerId = selectedDetail.customer.id
                                        },
                                        onViewReceipt = { path ->
                                            viewingReceiptPath = path
                                        },
                                        onEditTransaction = { tx ->
                                            editingTransactionId = tx.id
                                        },
                                        onDeleteTransaction = { txId ->
                                            viewModel.deleteTransaction(txId)
                                        },
                                        onDeleteCustomer = {
                                            viewModel.deleteCustomer(selectedDetail.customer.id)
                                        },
                                        onUpdateCustomerPhoto = { uri ->
                                            viewModel.updateCustomerPhoto(selectedDetail.customer.id, uri)
                                        },
                                        onOpenPartySync = {
                                            partySyncShareCustomerId = selectedDetail.customer.id
                                        },
                                        onConfirmTransaction = { txId, confirm ->
                                            viewModel.confirmOrDisputeSharedTransaction(txId, confirm)
                                        },
                                        onSuppressAutoLock = { viewModel.suppressNextAutoLock() },
                                        onErrorMessage = { msg -> viewModel.showStatusMessage(msg) }
                                    )
                                } else {
                                    when (currentTab) {
                                        MainTab.DASHBOARD -> DashboardScreen(
                                            uiState = uiState,
                                            strings = strings,
                                            onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                            onFilterChange = { viewModel.setCustomerFilter(it) },
                                            onOpenCustomerDetail = { viewModel.openCustomerDetail(it) },
                                            onOpenAddCustomer = {
                                                prefillAddCustomerPhone = ""
                                                showAddCustomerSheet = true
                                            },
                                            onOpenAddCustomerWithPhone = { ph ->
                                                prefillAddCustomerPhone = ph
                                                showAddCustomerSheet = true
                                            },
                                            onOpenQuickEntry = { type, customerId ->
                                                if (uiState.customersWithBalance.isEmpty()) {
                                                    showAddCustomerSheet = true
                                                } else {
                                                    activeTxSheetType = type
                                                    activeTxSheetCustomerId = customerId
                                                }
                                            },
                                            onOpenSmsReminder = { customerWithBalance ->
                                                activeSmsCustomerId = customerWithBalance.customer.id
                                            },
                                            onRetryOfflineSync = {
                                                viewModel.retryOfflineCloudSync()
                                            },
                                            onOpenWelcomeSetup = {
                                                manualWelcomeStartStep = 1
                                            },
                                            incomingLinkRequests = partySyncState.incomingRequests,
                                            onRespondLinkRequest = { ledgerId, accept ->
                                                viewModel.respondToIncomingLinkRequest(ledgerId, accept)
                                            },
                                            onConfirmPendingTransaction = { txId, confirm ->
                                                viewModel.confirmOrDisputeSharedTransaction(txId, confirm)
                                            },
                                            onSearchingChanged = { searching ->
                                                isDashboardSearching = searching
                                            },
                                            onScanContactPhotos = {
                                                viewModel.scanExistingCustomersForContactPhotos(
                                                    showBannerOnResult = true
                                                )
                                            },
                                            onPermissionMessage = { msg ->
                                                viewModel.showStatusMessage(msg)
                                            }
                                        )

                                        MainTab.HISTORY -> TransactionHistoryScreen(
                                            transactionsWithCustomer = uiState.allTransactionsWithCustomer,
                                            strings = strings,
                                            currency = uiState.settings.currencySymbol,
                                            useDarkGlass = useDarkGlass,
                                            businessName = uiState.settings.businessName,
                                            ownerPhone = uiState.settings.ownerPhone,
                                            onViewReceipt = { path -> viewingReceiptPath = path },
                                            onEditTransaction = { tx -> editingTransactionId = tx.id },
                                            onDeleteTransaction = { txId -> viewModel.deleteTransaction(txId) },
                                            onOpenCustomerDetail = { cId -> viewModel.openCustomerDetail(cId) }
                                        )

                                        MainTab.SETTINGS -> SettingsScreen(
                                            settings = uiState.settings,
                                            strings = strings,
                                            viewModel = viewModel,
                                            onLockAppNow = { viewModel.lockBiometricNow() },
                                            onOpenPartySyncLogin = { showPartySyncLoginDialog = true },
                                            onOpenJoinByCode = { showJoinByCodeDialog = true }
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = uiState.selectedCustomerDetail == null && !hideBarsForSearch,
                                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                    expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                                    shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                BottomLiquidNavigationBar(
                                    currentTab = uiState.currentTab,
                                    strings = strings,
                                    useDarkGlass = useDarkGlass,
                                    onSelectTab = { viewModel.selectTab(it) },
                                    onAddCustomerClick = {
                                        prefillAddCustomerPhone = ""
                                        showAddCustomerSheet = true
                                    }
                                )
                            }
                        }
                    }

                    if (showAddCustomerSheet) {
                        AddCustomerBottomSheet(
                            strings = strings,
                            useDarkGlass = useDarkGlass,
                            currencySymbol = uiState.settings.currencySymbol,
                            initialPhone = prefillAddCustomerPhone,
                            existingCustomers = uiState.customersWithBalance,
                            isPartySyncSignedIn = partySyncState.isSignedIn,
                            onLookupPartyByPhone = { ph, cb -> viewModel.lookupPartyByPhone(ph, cb) },
                            onOpenExistingCustomer = { id ->
                                showAddCustomerSheet = false
                                prefillAddCustomerPhone = ""
                                viewModel.openCustomerDetail(id)
                            },
                            onSuppressAutoLock = { viewModel.suppressNextAutoLock() },
                            onDismiss = {
                                showAddCustomerSheet = false
                                prefillAddCustomerPhone = ""
                            },
                            onSaveCustomer = { name, phone, partyType, address, openingDebit, openingCredit, photoUri, sendLinkRequest ->
                                viewModel.addCustomer(
                                    name = name,
                                    phone = phone,
                                    partyType = partyType,
                                    address = address,
                                    openingDebit = openingDebit,
                                    openingCredit = openingCredit,
                                    photoUri = photoUri,
                                    sendLinkRequestIfRegistered = sendLinkRequest
                                ) {
                                    showAddCustomerSheet = false
                                    prefillAddCustomerPhone = ""
                                }
                            },
                            onPermissionMessage = { msg ->
                                viewModel.showStatusMessage(msg)
                            }
                        )
                    }

                    activeTxSheetType?.let { type ->
                        AddTransactionBottomSheet(
                            strings = strings,
                            useDarkGlass = useDarkGlass,
                            currencySymbol = uiState.settings.currencySymbol,
                            customers = uiState.customersWithBalance,
                            preselectedCustomerId = activeTxSheetCustomerId,
                            initialType = type,
                            categories = uiState.settings.customCategories,
                            paymentMethods = uiState.settings.paymentMethods,
                            viewModel = viewModel,
                            onDismiss = {
                                activeTxSheetType = null
                                activeTxSheetCustomerId = null
                            },
                            onSaved = {
                                activeTxSheetType = null
                                activeTxSheetCustomerId = null
                            }
                        )
                    }

                    editingTransaction?.let { txToEdit ->
                        AddTransactionBottomSheet(
                            strings = strings,
                            useDarkGlass = useDarkGlass,
                            currencySymbol = uiState.settings.currencySymbol,
                            customers = uiState.customersWithBalance,
                            preselectedCustomerId = txToEdit.customerId,
                            initialType = txToEdit.type,
                            categories = uiState.settings.customCategories,
                            paymentMethods = uiState.settings.paymentMethods,
                            viewModel = viewModel,
                            editingTransaction = txToEdit,
                            onDismiss = { editingTransactionId = null },
                            onSaved = { editingTransactionId = null }
                        )
                    }

                    activeSmsCustomer?.let { item ->
                        val latestTx = remember(item.customer.id, uiState.allTransactionsWithCustomer) {
                            uiState.allTransactionsWithCustomer
                                .asSequence()
                                .map { it.transaction }
                                .filter { it.customerId == item.customer.id }
                                .maxByOrNull { it.timestamp }
                        }
                        SmsReminderBottomSheet(
                            strings = strings,
                            useDarkGlass = useDarkGlass,
                            customerName = item.customer.name,
                            customerPhone = item.customer.phone,
                            balanceAmount = item.netBalance,
                            currencySymbol = uiState.settings.currencySymbol,
                            businessName = uiState.settings.businessName,
                            ownerPhone = uiState.settings.ownerPhone,
                            lastTransactionAmount = latestTx?.amount,
                            lastTransactionType = latestTx?.type,
                            onDismiss = { activeSmsCustomerId = null },
                            onCopiedNotice = { msg -> viewModel.showStatusMessage(msg) }
                        )
                    }

                    viewingReceiptPath?.let { path ->
                        ReceiptViewerDialog(
                            receiptPath = path,
                            strings = strings,
                            useDarkGlass = useDarkGlass,
                            onDismiss = { viewingReceiptPath = null }
                        )
                    }

                    partySyncShareCustomer?.let { item ->
                        ShareCustomerLiveLinkDialog(
                            customerWithBalance = item,
                            strings = strings,
                            currency = uiState.settings.currencySymbol,
                            useDarkGlass = useDarkGlass,
                            businessName = uiState.settings.businessName,
                            partySyncState = partySyncState,
                            viewModel = viewModel,
                            onOpenLogin = { showPartySyncLoginDialog = true },
                            onDismiss = { partySyncShareCustomerId = null }
                        )
                    }

                    if (showPartySyncLoginDialog) {
                        PartySyncLoginDialog(
                            strings = strings,
                            useDarkGlass = useDarkGlass,
                            initialPhone = partySyncState.phone.ifBlank { uiState.settings.ownerPhone },
                            initialBusinessName = partySyncState.businessName.ifBlank { uiState.settings.businessName },
                            isBusy = partySyncState.isBusy,
                            viewModel = viewModel,
                            onDismiss = { showPartySyncLoginDialog = false },
                            onSignedIn = { showPartySyncLoginDialog = false }
                        )
                    }

                    if (showJoinByCodeDialog) {
                        JoinByInviteCodeDialog(
                            strings = strings,
                            useDarkGlass = useDarkGlass,
                            initialCode = partySyncState.pendingDeepLinkInviteCode.orEmpty(),
                            partySyncState = partySyncState,
                            viewModel = viewModel,
                            onRequireLogin = { showPartySyncLoginDialog = true },
                            onDismiss = {
                                showJoinByCodeDialog = false
                                viewModel.consumePendingDeepLinkInviteCode()
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.statusBannerMessage != null,
                enter = slideInVertically(
                    initialOffsetY = { -it },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(),
                exit = slideOutVertically(
                    targetOffsetY = { -it },
                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                ) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                uiState.statusBannerMessage?.let { msg ->
                    LiquidGlassCard(
                        useDarkGlass = true,
                        accentTint = TallyEmeraldGreen,
                        cornerRadius = 50.dp,
                        testTag = "status_banner_toast"
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { viewModel.clearStatusBanner() },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = strings.closeButton,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopLiquidAppBar(
    appTitle: String,
    currencySymbol: String,
    useDarkGlass: Boolean,
    profilePhotoUri: String = "",
    isSettingsSelected: Boolean = false,
    onSettingsClick: () -> Unit,
    settingsLabel: String
) {
    val barBg = if (useDarkGlass) Color(0xFF0E1729).copy(alpha = 0.94f) else Color(0xFFF4F8FF).copy(alpha = 0.94f)
    val hairline = if (useDarkGlass) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(barBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.1.dp, TallyCyanRefraction.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_tkpro),
                        contentDescription = appTitle,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    text = appTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }

            val settingsBg = when {
                isSettingsSelected && useDarkGlass -> Color(0xFF004A77)
                isSettingsSelected && !useDarkGlass -> Color(0xFFD3E3FD)
                useDarkGlass -> Color(0xFF1E293B)
                else -> Color.White
            }
            val settingsIconTint = when {
                isSettingsSelected && useDarkGlass -> Color(0xFFD3E3FD)
                isSettingsSelected && !useDarkGlass -> Color(0xFF041E49)
                useDarkGlass -> Color(0xFFCBD5E1)
                else -> Color(0xFF475569)
            }

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(settingsBg)
                    .border(
                        width = if (isSettingsSelected) 1.5.dp else 1.dp,
                        color = if (isSettingsSelected) TallyCyanRefraction else if (useDarkGlass) Color(0xFF334155) else Color(0xFFE2E8F0),
                        shape = CircleShape
                    )
                    .testTag("top_bar_settings_button")
            ) {
                if (profilePhotoUri.isNotBlank() && !isSettingsSelected) {
                    coil.compose.AsyncImage(
                        model = if (profilePhotoUri.startsWith("/")) java.io.File(profilePhotoUri) else profilePhotoUri,
                        contentDescription = settingsLabel,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = settingsLabel,
                        tint = settingsIconTint
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.8.dp)
                .background(hairline)
        )
    }
}

private data class M3ExpressiveTabItem(
    val tab: MainTab,
    val label: String,
    val icon: ImageVector
)

@Composable
private fun BottomLiquidNavigationBar(
    currentTab: MainTab,
    strings: com.example.ui.AppStrings,
    useDarkGlass: Boolean,
    onSelectTab: (MainTab) -> Unit,
    onAddCustomerClick: () -> Unit
) {
    val tabs = remember(strings) {
        listOf(
            M3ExpressiveTabItem(
                tab = MainTab.DASHBOARD,
                label = strings.tabDashboard,
                icon = Icons.Filled.MenuBook
            ),
            M3ExpressiveTabItem(
                tab = MainTab.HISTORY,
                label = strings.tabHistory,
                icon = Icons.Filled.History
            )
        )
    }

    val dockContainerColor = if (useDarkGlass) Color(0xFF282A2F) else Color(0xFFEAF0F8)
    val dockBorderColor = if (useDarkGlass) {
        Color(0xFF3E424B)
    } else {
        Color(0xFFD5DFEC)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(60.dp),
            shape = CircleShape,
            color = dockContainerColor,
            shadowElevation = if (useDarkGlass) 12.dp else 8.dp,
            tonalElevation = 0.dp,
            border = BorderStroke(0.8.dp, dockBorderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { item ->
                    val isSelected = currentTab == item.tab
                    val tabWeight by animateFloatAsState(
                        targetValue = if (isSelected) 1.18f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "m3_tab_weight"
                    )

                    val activePillColor by animateColorAsState(
                        targetValue = when {
                            isSelected && useDarkGlass -> Color(0xFF004A77)
                            isSelected && !useDarkGlass -> Color(0xFFC2E7FF)
                            else -> Color.Transparent
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "m3_pill_bg"
                    )

                    val activeContentColor by animateColorAsState(
                        targetValue = when {
                            isSelected && useDarkGlass -> Color(0xFFC2E7FF)
                            isSelected && !useDarkGlass -> Color(0xFF001D35)
                            useDarkGlass -> Color(0xFFE2E2E6)
                            else -> Color(0xFF1F1F1F)
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "m3_pill_text"
                    )

                    Box(
                        modifier = Modifier
                            .weight(tabWeight.coerceAtLeast(0.5f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(activePillColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = { onSelectTab(item.tab) }
                            )
                            .padding(horizontal = 6.dp)
                            .testTag("nav_tab_${item.tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = activeContentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            Text(
                                text = item.label,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = activeContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        val fabInteractionSource = remember { MutableInteractionSource() }
        val isFabPressed by fabInteractionSource.collectIsPressedAsState()
        val fabScale by animateFloatAsState(
            targetValue = if (isFabPressed) 0.92f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "m3_fab_scale"
        )

        Surface(
            modifier = Modifier
                .size(60.dp)
                .scale(fabScale),
            shape = CircleShape,
            color = dockContainerColor,
            shadowElevation = if (useDarkGlass) 12.dp else 8.dp,
            tonalElevation = 0.dp,
            border = BorderStroke(0.8.dp, dockBorderColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = fabInteractionSource,
                        indication = ripple(bounded = true),
                        onClick = onAddCustomerClick
                    )
                    .testTag("fab_add_customer"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PersonAdd,
                    contentDescription = strings.addCustomer,
                    tint = if (useDarkGlass) Color(0xFFE2E2E6) else Color(0xFF1F1F1F),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
