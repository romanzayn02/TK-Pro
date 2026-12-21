package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.AppSettings
import com.example.data.PartySyncService
import com.example.ui.AppStrings
import com.example.ui.BiometricAuthHelper
import com.example.ui.GoogleDocsSyncAction
import com.example.ui.LedgerViewModel
import com.example.ui.LocalizationProvider
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.IntentHelpers
import com.example.ui.components.IntentHelpers.safeLaunch
import com.example.ui.components.LiquidFilterChip
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.SpringyLiquidButton
import com.example.ui.theme.TallyCyanRefraction
import com.example.ui.theme.TallyEmeraldGreen
import com.example.ui.theme.TallyGoldAccent
import com.example.ui.theme.TallyRubyRed
import java.io.File

private enum class DestructiveRestoreAction {
    IMPORT_JSON,
    PULL_DOCS,
    PULL_SHEETS,
    AUTO_RESTORE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    strings: AppStrings,
    viewModel: LedgerViewModel,
    onLockAppNow: () -> Unit = {},
    onOpenPartySyncLogin: () -> Unit = {},
    onOpenJoinByCode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val partySyncState by viewModel.partySyncState.collectAsStateWithLifecycle()
    val signedInEmail by viewModel.signedInEmail.collectAsStateWithLifecycle()
    val pendingSyncAction by viewModel.pendingSyncAction.collectAsStateWithLifecycle()
    val pendingCustomDocId by viewModel.pendingCustomDocId.collectAsStateWithLifecycle()
    val pendingWelcomeRestore by viewModel.pendingWelcomeCloudRestore.collectAsStateWithLifecycle()

    val useDarkGlass = settings.useDarkGlassTheme
    val isSyncingDocs = uiState.isSyncingGoogleDocs

    var businessName by remember(settings.businessName) { mutableStateOf(settings.businessName) }
    var ownerPhone by remember(settings.ownerPhone) { mutableStateOf(settings.ownerPhone) }
    var currencySymbol by remember(settings.currencySymbol) { mutableStateOf(settings.currencySymbol) }
    var newCategoryText by rememberSaveable { mutableStateOf("") }
    var newPaymentMethodText by rememberSaveable { mutableStateOf("") }
    var customDocInput by remember(settings.syncedGoogleDocId) {
        mutableStateOf(settings.syncedGoogleDocId)
    }
    var customSheetInput by remember(settings.syncedGoogleSheetId) {
        mutableStateOf(settings.syncedGoogleSheetId)
    }

    var requestAccessEmail by rememberSaveable(signedInEmail) {
        mutableStateOf(signedInEmail ?: "")
    }
    var showDocsSection by rememberSaveable { mutableStateOf(false) }
    var showSheetsSection by rememberSaveable { mutableStateOf(false) }
    var showPartySyncSection by rememberSaveable { mutableStateOf(true) }
    var partyPhoneInput by remember(partySyncState.phone, settings.ownerPhone) {
        mutableStateOf(partySyncState.phone.ifBlank { settings.ownerPhone })
    }
    var partyBizInput by remember(partySyncState.businessName, settings.businessName) {
        mutableStateOf(partySyncState.businessName.ifBlank { settings.businessName })
    }
    var showAccessErrorHelp by rememberSaveable { mutableStateOf(false) }
    var categoryToDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearCategoriesConfirm by rememberSaveable { mutableStateOf(false) }
    var methodToDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearMethodsConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingDestructiveRestore by rememberSaveable { mutableStateOf<DestructiveRestoreAction?>(null) }
    var pendingBiometricTarget by rememberSaveable { mutableStateOf<Boolean?>(null) }

    val isDocConnected = settings.syncedGoogleDocId.isNotBlank()
    val isSheetConnected = settings.syncedGoogleSheetId.isNotBlank()
    val isSignedIn = !signedInEmail.isNullOrBlank()

    val show403HelpControl = shouldShowAccess403Help(
        isSignedIn = isSignedIn,
        isDocConnected = isDocConnected,
        isSheetConnected = isSheetConnected,
        lastSyncedAtMillis = settings.lastSyncedAtMillis,
        lastSheetSyncedAtMillis = settings.lastSheetSyncedAtMillis,
        lastSyncError = settings.lastSyncError,
        isSyncFailedOfflineMode = uiState.isSyncFailedOfflineMode
    )

    LaunchedEffect(Unit) {
        viewModel.refreshSignedInEmail()
    }

    LaunchedEffect(show403HelpControl) {
        if (!show403HelpControl && showAccessErrorHelp) {
            showAccessErrorHelp = false
        }
    }

    // Top-level biometric credential launcher (never inside a LazyColumn item)
    val biometricCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val target = pendingBiometricTarget
        pendingBiometricTarget = null
        if (result.resultCode == Activity.RESULT_OK && target != null) {
            viewModel.setBiometricLockEnabled(target)
        } else if (target != null) {
            viewModel.showStatusMessage(
                if (strings.isBn) "যাচাইকরণ সম্পন্ন হয়নি।" else "Verification did not complete."
            )
        }
    }

    val googleDocsConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.refreshSignedInEmail()
        viewModel.onGoogleDocsConsentResult(
            context = context,
            intent = result.data,
            action = pendingSyncAction,
            customDocIdInput = pendingCustomDocId,
            onNeedsSignInIntent = { _, _, _ -> }
        )
    }

    val scopeConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.refreshSignedInEmail()
        viewModel.onGoogleSignInActivityResult(
            context = context,
            intent = result.data,
            action = pendingSyncAction,
            customDocIdInput = pendingCustomDocId,
            resultCode = result.resultCode,
            onNeedsConsent = { intentSender, action, docId ->
                viewModel.setPendingSyncTarget(action, docId)
                googleDocsConsentLauncher.safeLaunch(
                    input = IntentSenderRequest.Builder(intentSender).build(),
                    onBeforeLaunch = { viewModel.suppressNextAutoLock() }
                )
            },
            onNeedsSignInIntent = { _, _, _ -> }
        )
    }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.refreshSignedInEmail()
        viewModel.onGoogleSignInActivityResult(
            context = context,
            intent = result.data,
            action = pendingSyncAction,
            customDocIdInput = pendingCustomDocId,
            resultCode = result.resultCode,
            onNeedsConsent = { intentSender, action, docId ->
                viewModel.setPendingSyncTarget(action, docId)
                googleDocsConsentLauncher.safeLaunch(
                    input = IntentSenderRequest.Builder(intentSender).build(),
                    onBeforeLaunch = { viewModel.suppressNextAutoLock() }
                )
            },
            onNeedsSignInIntent = { recoverIntent, action, docId ->
                viewModel.setPendingSyncTarget(action, docId)
                scopeConsentLauncher.safeLaunch(
                    input = recoverIntent,
                    onBeforeLaunch = { viewModel.suppressNextAutoLock() }
                )
            }
        )
    }

    val launchSyncAction: (GoogleDocsSyncAction, String?) -> Unit = { action, customInput ->
        if (!isSyncingDocs) {
            viewModel.performGoogleDocsSync(
                context = context,
                action = action,
                customDocIdInput = customInput,
                onNeedsConsent = { intentSender: IntentSender, act, docId ->
                    viewModel.setPendingSyncTarget(act, docId)
                    googleDocsConsentLauncher.safeLaunch(
                        input = IntentSenderRequest.Builder(intentSender).build(),
                        onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                        onUnavailable = {
                            viewModel.showStatusMessage(
                                if (strings.isBn) "Google অনুমতি স্ক্রিন খোলা যায়নি" else "Could not open Google consent prompt"
                            )
                        }
                    )
                },
                onNeedsSignInIntent = { signInIntent, act, docId ->
                    viewModel.setPendingSyncTarget(act, docId)
                    googleSignInLauncher.safeLaunch(
                        input = signInIntent,
                        onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                        onUnavailable = {
                            viewModel.showStatusMessage(
                                if (strings.isBn) "Google লগইন স্ক্রিন খোলা যায়নি" else "Google Sign-In unavailable on this device"
                            )
                        }
                    )
                }
            )
        }
    }

    LaunchedEffect(pendingWelcomeRestore) {
        if (pendingWelcomeRestore) {
            viewModel.consumePendingWelcomeCloudRestore()
            launchSyncAction(GoogleDocsSyncAction.AUTO_RESTORE, null)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportDatabaseToUri(uri)
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importDatabaseFromUri(uri)
        }
    }

    val ownerPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.updateOwnerProfilePhoto(uri)
        }
    }

    val contactsPhotoScanPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            viewModel.scanExistingCustomersForContactPhotos(showBannerOnResult = true)
        } else {
            viewModel.showStatusMessage(
                if (strings.isBn) "⚠️ কন্টাক্ট ছবি স্ক্যান করতে Contacts অনুমতি প্রয়োজন"
                else "⚠️ Contacts permission is required to scan contact photos"
            )
        }
    }

    val triggerContactPhotoScan = {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            viewModel.scanExistingCustomersForContactPhotos(showBannerOnResult = true)
        } else {
            contactsPhotoScanPermissionLauncher.safeLaunch(
                input = Manifest.permission.READ_CONTACTS,
                onBeforeLaunch = { viewModel.suppressNextAutoLock() }
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_lazy_column"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "settings_title") {
            Text(
                text = strings.settingsTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // 00. 2-Way Party Sync (Free Cloudflare Workers + D1)
        item(key = "party_sync_settings_card") {
            LiquidGlassCard(
                useDarkGlass = useDarkGlass,
                accentTint = TallyEmeraldGreen,
                cornerRadius = 22.dp,
                testTag = "party_sync_settings_card",
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showPartySyncSection = !showPartySyncSection }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = TallyEmeraldGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = if (strings.isBn) "২-ওয়ে পার্টি সিঙ্ক (ফ্রি ক্লাউড)" else "2-Way Party Sync (Free Cloud)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (partySyncState.isSignedIn) {
                                        "${partySyncState.email} • ${partySyncState.phone.ifBlank { if (strings.isBn) "নম্বর যোগ করুন" else "Add phone" }}"
                                    } else {
                                        if (strings.isBn) "লাইভ ওয়েব লিংক ও ২-ওয়ে সিঙ্ক (Google + WhatsApp)" else "Live web statement & 2-way sync (Google + WhatsApp)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showPartySyncSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null
                        )
                    }

                    AnimatedVisibility(visible = showPartySyncSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!partySyncState.isSignedIn) {
                                SpringyLiquidButton(
                                    onClick = onOpenPartySyncLogin,
                                    accentColor = TallyEmeraldGreen,
                                    secondaryColor = Color(0xFF059669),
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "settings_party_sync_login_button"
                                ) {
                                    Icon(imageVector = Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (strings.isBn) "Google ও WhatsApp নম্বর দিয়ে চালু করুন" else "Sign in with Google + WhatsApp Number",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                OutlinedTextField(
                                    value = partyPhoneInput,
                                    onValueChange = { partyPhoneInput = it },
                                    label = { Text(if (strings.isBn) "আপনার WhatsApp / ফোন নম্বর" else "Your WhatsApp / Phone Number") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = partyBizInput,
                                    onValueChange = { partyBizInput = it },
                                    label = { Text(if (strings.isBn) "দোকান বা আপনার নাম" else "Shop or Display Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SpringyLiquidButton(
                                        onClick = {
                                            if (!partySyncState.isBusy) {
                                                viewModel.updatePartySyncProfile(partyPhoneInput, partyBizInput)
                                            }
                                        },
                                        accentColor = TallyCyanRefraction,
                                        secondaryColor = Color(0xFF0077B6),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = if (strings.isBn) "প্রোফাইল সেভ" else "Save Profile",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    SpringyLiquidButton(
                                        onClick = {
                                            if (!partySyncState.isBusy) {
                                                viewModel.pullPartySyncDelta(showBanner = true)
                                            }
                                        },
                                        accentColor = TallyEmeraldGreen,
                                        secondaryColor = Color(0xFF059669),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (strings.isBn) "সিঙ্ক করুন" else "Sync Now",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SpringyLiquidButton(
                                        onClick = onOpenJoinByCode,
                                        accentColor = TallyGoldAccent,
                                        secondaryColor = Color(0xFFD97706),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (strings.isBn) "কোড দিয়ে যুক্ত" else "Join by Code",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    SpringyLiquidButton(
                                        onClick = { viewModel.signOutPartySync() },
                                        accentColor = MaterialTheme.colorScheme.surfaceVariant,
                                        secondaryColor = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = if (strings.isBn) "লগআউট" else "Sign Out",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SpringyLiquidButton(
                                        onClick = { if (!partySyncState.isBusy) viewModel.generateWebLoginCode() },
                                        accentColor = TallyCyanRefraction,
                                        secondaryColor = Color(0xFF0284C7),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        if (partySyncState.isBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (strings.isBn) "ওয়েব লগইন কোড" else "Web Login Code",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    SpringyLiquidButton(
                                        onClick = { if (!partySyncState.isBusy) viewModel.syncAllCustomersToCloudflareWeb() },
                                        accentColor = TallyEmeraldGreen,
                                        secondaryColor = Color(0xFF059669),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        if (partySyncState.isBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.CloudUpload,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (strings.isBn) "সব ওয়েবে সিঙ্ক" else "Sync All to Web",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                val webCode = partySyncState.webLoginCode
                                val isCodeValid = !webCode.isNullOrBlank() &&
                                    (partySyncState.webLoginCodeExpiresAt == 0L ||
                                        partySyncState.webLoginCodeExpiresAt > System.currentTimeMillis())
                                if (isCodeValid) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = 1.dp,
                                                color = TallyCyanRefraction.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .background(TallyCyanRefraction.copy(alpha = 0.08f))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (strings.isBn) {
                                                "ওয়েব অ্যাপে এই কোডটি দিন (৫ মিনিট মেয়াদ):"
                                            } else {
                                                "Enter this code in the Web App (5 min):"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = webCode.orEmpty(),
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = TallyCyanRefraction
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                IconButton(
                                                    onClick = {
                                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                        cb?.setPrimaryClip(ClipData.newPlainText("TK Pro Web Code", webCode))
                                                        viewModel.showStatusMessage(
                                                            if (strings.isBn) "কোড কপি হয়েছে" else "Web login code copied"
                                                        )
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ContentCopy,
                                                        contentDescription = if (strings.isBn) "কোড কপি" else "Copy Code"
                                                    )
                                                }
                                                SpringyLiquidButton(
                                                    onClick = {
                                                        IntentHelpers.safeLaunchUrl(context, PartySyncService.webAppUrl) {
                                                            viewModel.showStatusMessage(
                                                                if (strings.isBn) "ব্রাউজার খোলা যায়নি" else "No browser app found"
                                                            )
                                                        }
                                                    },
                                                    accentColor = TallyCyanRefraction,
                                                    secondaryColor = Color(0xFF0284C7),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text(
                                                        text = if (strings.isBn) "ওয়েব খুলুন" else "Open Web",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (partySyncState.incomingRequests.isNotEmpty()) {
                                    Text(
                                        text = if (strings.isBn) "অপেক্ষমান খাতা রিকোয়েস্ট:" else "Pending Link Requests:",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TallyGoldAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    partySyncState.incomingRequests.forEach { req ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${req.ownerDisplayName} (${req.ownerPhone.ifBlank { "-" }})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                SpringyLiquidButton(
                                                    onClick = { viewModel.respondToIncomingLinkRequest(req.ledgerId, true) },
                                                    accentColor = TallyEmeraldGreen,
                                                    secondaryColor = Color(0xFF059669),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text(if (strings.isBn) "গ্রহণ" else "Accept", style = MaterialTheme.typography.labelMedium)
                                                }
                                                SpringyLiquidButton(
                                                    onClick = { viewModel.respondToIncomingLinkRequest(req.ledgerId, false) },
                                                    accentColor = TallyRubyRed,
                                                    secondaryColor = Color(0xFFB71C1C),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text(if (strings.isBn) "না" else "Decline", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 0. Expandable Google Docs & Sheets Cloud Sync Card
        item(key = "google_docs_live_sync_card") {
            LiquidGlassCard(
                useDarkGlass = useDarkGlass,
                accentTint = TallyCyanRefraction,
                cornerRadius = 22.dp,
                testTag = "google_docs_sync_card",
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = if (strings.isBn) "Google ক্লাউড সিঙ্ক" else "Google Cloud Sync",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (strings.isBn) {
                                        "অটো-সিঙ্ক চালু করুন অথবা Docs / Sheets অপশন খুলুন"
                                    } else {
                                        "Toggle auto-sync or expand Docs / Sheets options"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Switch(
                                checked = settings.autoSyncGoogleDocs,
                                onCheckedChange = { viewModel.setAutoSyncGoogleDocs(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = TallyEmeraldGreen
                                ),
                                modifier = Modifier.testTag("auto_sync_google_docs_switch")
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState.isOfflineMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TallyGoldAccent.copy(alpha = 0.14f))
                                .border(1.dp, TallyGoldAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .clickable { viewModel.retryOfflineCloudSync() }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("settings_offline_mode_badge"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = TallyGoldAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = if (strings.isBn) "অফলাইন মোড চালু" else "Offline Mode Active",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TallyGoldAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (settings.lastSyncError.isNotBlank()) {
                                            settings.lastSyncError
                                        } else if (strings.isBn) {
                                            "অফলাইনে করা লেনদেনগুলো ইন্টারনেট চালু হলে অটো-সিঙ্ক হবে (সিঙ্ক করতে ট্যাপ করুন)"
                                        } else {
                                            "Offline transactions are queued and will sync when online (Tap to retry)"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = if (strings.isBn) "পুনরায় সিঙ্ক" else "Retry Sync",
                                tint = TallyGoldAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Google Docs expandable section
                    CloudTargetExpandableCard(
                        title = "Google Docs",
                        icon = Icons.Default.Description,
                        iconTint = if (isDocConnected) TallyEmeraldGreen else MaterialTheme.colorScheme.primary,
                        isConnected = isDocConnected,
                        connectedId = settings.syncedGoogleDocId,
                        lastSyncedAtMillis = settings.lastSyncedAtMillis,
                        expanded = showDocsSection,
                        onToggleExpand = { showDocsSection = !showDocsSection },
                        toggleTestTag = "toggle_google_docs_section",
                        openButtonTestTag = "open_synced_google_doc_button",
                        openContentDesc = if (strings.isBn) "ডক খুলুন" else "Open Doc",
                        onOpenExternal = {
                            val encodedId = Uri.encode(settings.syncedGoogleDocId)
                            IntentHelpers.safeLaunchUrl(
                                context = context,
                                url = "https://docs.google.com/document/d/$encodedId/edit",
                                onUnavailable = {
                                    viewModel.showStatusMessage(
                                        if (strings.isBn) "ব্রাউজার বা Docs অ্যাপ পাওয়া যায়নি" else "No browser or Docs app available"
                                    )
                                }
                            )
                        },
                        inputValue = customDocInput,
                        onInputChange = { customDocInput = it },
                        inputLabel = if (strings.isBn) {
                            "Google Doc লিংক বা ID (নতুন তৈরির জন্য খালি রাখুন)"
                        } else {
                            "Google Doc URL or ID (Leave blank for new)"
                        },
                        inputTestTag = "google_doc_id_input",
                        pushLabel = if (strings.isBn) "Docs সিঙ্ক" else "Sync Docs",
                        pushTestTag = "push_google_docs_sync_button",
                        pushColor = TallyCyanRefraction,
                        pushSecondaryColor = Color(0xFF0077B6),
                        onPushClick = { launchSyncAction(GoogleDocsSyncAction.PUSH_TO_DOCS, customDocInput) },
                        pullLabel = if (strings.isBn) "ডক রিস্টোর" else "Restore Doc",
                        pullTestTag = "pull_google_docs_sync_button",
                        pullColor = TallyEmeraldGreen,
                        pullSecondaryColor = Color(0xFF059669),
                        onPullClick = { pendingDestructiveRestore = DestructiveRestoreAction.PULL_DOCS },
                        strings = strings
                    )

                    // Google Sheets expandable section
                    CloudTargetExpandableCard(
                        title = "Google Sheets",
                        icon = Icons.Default.TableChart,
                        iconTint = TallyEmeraldGreen,
                        isConnected = isSheetConnected,
                        connectedId = settings.syncedGoogleSheetId,
                        lastSyncedAtMillis = settings.lastSheetSyncedAtMillis,
                        expanded = showSheetsSection,
                        onToggleExpand = { showSheetsSection = !showSheetsSection },
                        toggleTestTag = "toggle_google_sheets_section",
                        openButtonTestTag = "open_synced_google_sheet_button",
                        openContentDesc = if (strings.isBn) "শিট খুলুন" else "Open Sheet",
                        onOpenExternal = {
                            val encodedId = Uri.encode(settings.syncedGoogleSheetId)
                            IntentHelpers.safeLaunchUrl(
                                context = context,
                                url = "https://docs.google.com/spreadsheets/d/$encodedId/edit",
                                onUnavailable = {
                                    viewModel.showStatusMessage(
                                        if (strings.isBn) "ব্রাউজার বা Sheets অ্যাপ পাওয়া যায়নি" else "No browser or Sheets app available"
                                    )
                                }
                            )
                        },
                        inputValue = customSheetInput,
                        onInputChange = { customSheetInput = it },
                        inputLabel = if (strings.isBn) {
                            "Google Sheet লিংক বা ID (নতুন তৈরির জন্য খালি রাখুন)"
                        } else {
                            "Google Sheet URL or ID (Leave blank for new)"
                        },
                        inputTestTag = "google_sheet_id_input",
                        pushLabel = if (strings.isBn) "Sheets সিঙ্ক" else "Sync Sheets",
                        pushTestTag = "push_google_sheets_sync_button",
                        pushColor = TallyEmeraldGreen,
                        pushSecondaryColor = Color(0xFF059669),
                        onPushClick = { launchSyncAction(GoogleDocsSyncAction.PUSH_TO_SHEETS, customSheetInput) },
                        pullLabel = if (strings.isBn) "শিট রিস্টোর" else "Restore Sheet",
                        pullTestTag = "pull_google_sheets_sync_button",
                        pullColor = TallyCyanRefraction,
                        pullSecondaryColor = Color(0xFF0077B6),
                        onPullClick = { pendingDestructiveRestore = DestructiveRestoreAction.PULL_SHEETS },
                        strings = strings
                    )

                    // Account Status Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isSignedIn) {
                                    if (useDarkGlass) Color(0xFF0F2E22) else Color(0xFFE8F5E9)
                                } else {
                                    if (useDarkGlass) Color(0xFF1E293B) else Color(0xFFF1F5F9)
                                }
                            )
                            .border(
                                1.dp,
                                if (isSignedIn) TallyEmeraldGreen.copy(alpha = 0.4f) else (if (useDarkGlass) Color(0xFF334155) else Color(0xFFCBD5E1)),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (settings.googlePhotoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = settings.googlePhotoUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, TallyEmeraldGreen, CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (isSignedIn) TallyEmeraldGreen.copy(alpha = 0.2f) else TallyCyanRefraction.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AccountCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                            tint = if (isSignedIn) TallyEmeraldGreen else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isSignedIn) {
                                            signedInEmail!!
                                        } else {
                                            if (strings.isBn) "Google অ্যাকাউন্ট সংযুক্ত নেই" else "No Google Account Linked"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (isSignedIn) {
                                            if (useDarkGlass) Color(0xFF81C784) else Color(0xFF1B5E20)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = if (isSignedIn) {
                                            if (strings.isBn) "লাইভ ক্লাউড ব্যাকআপ সক্রিয়" else "Live Cloud Backup Active"
                                        } else {
                                            if (strings.isBn) "সিঙ্ক করতে লগইন করুন" else "Sign in to enable sync"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            SpringyLiquidButton(
                                onClick = {
                                    if (!isSyncingDocs) {
                                        viewModel.switchGoogleAccountForDocsSync(
                                            context = context,
                                            action = GoogleDocsSyncAction.SIGN_IN_ONLY,
                                            customDocIdInput = null,
                                            onLaunchSignInIntent = { signInIntent, action, docId ->
                                                viewModel.setPendingSyncTarget(action, docId)
                                                googleSignInLauncher.safeLaunch(
                                                    input = signInIntent,
                                                    onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                                                    onUnavailable = {
                                                        viewModel.showStatusMessage(
                                                            if (strings.isBn) "Google লগইন স্ক্রিন খোলা যায়নি" else "Google Sign-In unavailable"
                                                        )
                                                    }
                                                )
                                            }
                                        )
                                    }
                                },
                                accentColor = if (isSignedIn) TallyEmeraldGreen else TallyCyanRefraction,
                                secondaryColor = if (isSignedIn) Color(0xFF059669) else Color(0xFF0077B6),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                testTag = "switch_google_account_button"
                            ) {
                                Text(
                                    text = if (isSignedIn) {
                                        if (strings.isBn) "বদলান" else "Switch"
                                    } else {
                                        if (strings.isBn) "লগইন" else "Sign In"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidFilterChip(
                            label = if (strings.isBn) "অটো রিস্টোর" else "Auto Restore",
                            selected = false,
                            onClick = { pendingDestructiveRestore = DestructiveRestoreAction.AUTO_RESTORE },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyEmeraldGreen,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = TallyEmeraldGreen
                                )
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "auto_cloud_restore_button"
                        )

                        if (show403HelpControl) {
                            LiquidFilterChip(
                                label = if (strings.isBn) "403 সমাধান" else "403 Fix",
                                selected = showAccessErrorHelp,
                                onClick = { showAccessErrorHelp = !showAccessErrorHelp },
                                useDarkGlass = useDarkGlass,
                                accentColor = TallyGoldAccent,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.HelpOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "toggle_403_help_chip"
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showAccessErrorHelp && show403HelpControl,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        val effectiveEmail = requestAccessEmail.trim().ifBlank {
                            if (strings.isBn) "[এখানে আপনার জিমেইল লিখুন]" else "[Enter your Gmail here]"
                        }
                        val automatedDraftMessage = if (strings.isBn) {
                            "হ্যালো ডেভেলপার,\nআমি TK Pro অ্যাপে Google Docs লাইভ সিঙ্ক ব্যবহার করতে চাই কিন্তু Error 403 (access_denied) দেখাচ্ছে।\nঅনুগ্রহ করে আমার জিমেইল অ্যাকাউন্টে অ্যাক্সেস দিন:\n📧 ইমেইল: $effectiveEmail"
                        } else {
                            "Hello,\nI would like to use Google Docs Live Sync in TK Pro, but I am getting Error 403 (access_denied).\nPlease grant access to my Gmail account:\n📧 Email: $effectiveEmail"
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(TallyGoldAccent.copy(alpha = 0.12f))
                                .border(1.dp, TallyGoldAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (strings.isBn) {
                                    "কেন অ্যাক্সেস ব্লক দেখায়?\n" +
                                        "নিরাপত্তার জন্য শুধুমাত্র অনুমোদিত জিমেইল অ্যাকাউন্টগুলো Google Docs সিঙ্ক ব্যবহার করতে পারে। নিচে আপনার জিমেইল লিখে অনুরোধ মেসেজটি শেয়ার বা কপি করে পাঠান।"
                                } else {
                                    "How to fix Error 403 (Access blocked):\n" +
                                        "Google Cloud sync requires developer approval for your Gmail account while in testing mode. Enter your Gmail below and share or copy the request message."
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )

                            OutlinedTextField(
                                value = requestAccessEmail,
                                onValueChange = { requestAccessEmail = it },
                                label = {
                                    Text(
                                        if (strings.isBn) {
                                            "আপনার জিমেইল অ্যাড্রেস লিখুন (যেমন: name@gmail.com)"
                                        } else {
                                            "Enter your Gmail address (e.g. name@gmail.com)"
                                        }
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("request_access_email_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = TallyGoldAccent,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .padding(10.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (strings.isBn) "অ্যাক্সেস রিকোয়েস্ট ড্রাফট:" else "Access Request Draft:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = automatedDraftMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SpringyLiquidButton(
                                    onClick = {
                                        IntentHelpers.safeLaunchShareText(
                                            context = context,
                                            text = automatedDraftMessage,
                                            chooserTitle = if (strings.isBn) "অনুরোধ পাঠান" else "Share Access Request",
                                            onUnavailable = {
                                                viewModel.showStatusMessage(
                                                    if (strings.isBn) "শেয়ার অ্যাপ পাওয়া যায়নি" else "No sharing app available"
                                                )
                                            }
                                        )
                                    },
                                    accentColor = TallyEmeraldGreen,
                                    secondaryColor = Color(0xFF059669),
                                    modifier = Modifier.weight(1.3f),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    testTag = "send_whatsapp_access_request_button"
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (strings.isBn) "শেয়ার করুন" else "Share Request",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                LiquidFilterChip(
                                    label = if (strings.isBn) "মেসেজ কপি" else "Copy Draft",
                                    selected = false,
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText("TK Pro Access Request", automatedDraftMessage)
                                        )
                                        viewModel.showStatusMessage(
                                            if (strings.isBn) "✅ ড্রাফট মেসেজ কপি হয়েছে" else "✅ Draft message copied"
                                        )
                                    },
                                    useDarkGlass = useDarkGlass,
                                    accentColor = TallyCyanRefraction,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "copy_whatsapp_draft_button"
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1. Language & Theme Mode
        item(key = "language_and_theme_card") {
            LiquidGlassCard(
                useDarkGlass = useDarkGlass,
                accentTint = TallyCyanRefraction,
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.languageSectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidFilterChip(
                            label = "বাংলা",
                            selected = !settings.language.equals("EN", ignoreCase = true),
                            onClick = { viewModel.setLanguage("BN") },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyEmeraldGreen,
                            modifier = Modifier.weight(1f),
                            testTag = "lang_bn_chip"
                        )
                        LiquidFilterChip(
                            label = "English",
                            selected = settings.language.equals("EN", ignoreCase = true),
                            onClick = { viewModel.setLanguage("EN") },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyCyanRefraction,
                            modifier = Modifier.weight(1f),
                            testTag = "lang_en_chip"
                        )
                    }

                    Text(
                        text = strings.glassThemeSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidFilterChip(
                            label = strings.darkGlassModeLabel,
                            selected = settings.useDarkGlassTheme,
                            onClick = { viewModel.toggleGlassThemeMode(true) },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyCyanRefraction,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.DarkMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "theme_dark_glass_chip"
                        )
                        LiquidFilterChip(
                            label = strings.lightGlassModeLabel,
                            selected = !settings.useDarkGlassTheme,
                            onClick = { viewModel.toggleGlassThemeMode(false) },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyGoldAccent,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.LightMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "theme_light_glass_chip"
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                viewModel.setShowCardQuickActions(!settings.showCardQuickActions)
                            }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = if (strings.isBn) "কার্ডে দ্রুত অ্যাকশন বাটন" else "Card Quick Action Buttons",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (strings.isBn) {
                                    "কন্ট্যাক্টের নিচে কল, মেসেজ, ↑, ↓ বাটন দেখান"
                                } else {
                                    "Show Call, SMS, ↑, ↓ buttons under each card"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.showCardQuickActions,
                            onCheckedChange = { enabled ->
                                viewModel.setShowCardQuickActions(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = TallyCyanRefraction
                            ),
                            modifier = Modifier.testTag("toggle_card_quick_actions_switch")
                        )
                    }
                }
            }
        }

        // 1.5 Biometric Login & App Lock Card (requires authentication for BOTH enable and disable)
        item(key = "biometric_login_card") {
            LiquidGlassCard(
                useDarkGlass = useDarkGlass,
                accentTint = TallyCyanRefraction,
                cornerRadius = 24.dp,
                testTag = "biometric_login_card",
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(TallyCyanRefraction.copy(alpha = 0.18f))
                                    .border(1.dp, TallyCyanRefraction.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (strings.isBn) "বায়োমেট্রিক ও অ্যাপ লক" else "Biometric Login & App Lock",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (strings.isBn) {
                                        "ফিঙ্গারপ্রিন্ট বা ফোনের স্ক্রিন লক পিন দিয়ে হিসাব নিরাপদ রাখুন"
                                    } else {
                                        "Protect your ledger with Fingerprint or device screen lock PIN"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = settings.biometricLockEnabled,
                            onCheckedChange = { shouldEnable ->
                                if (!shouldEnable && !BiometricAuthHelper.isDeviceSecureOrBiometricAvailable(context)) {
                                    // If user previously enabled lock and later removed OS screen lock, allow disabling safely
                                    viewModel.setBiometricLockEnabled(false)
                                } else {
                                    BiometricAuthHelper.authenticate(
                                        context = context,
                                        isBn = strings.isBn,
                                        onSuccess = {
                                            viewModel.setBiometricLockEnabled(shouldEnable)
                                        },
                                        onError = { err ->
                                            if (err.isNotBlank()) {
                                                viewModel.showStatusMessage(err)
                                            }
                                        },
                                        onLaunchKeyguardCredentialIntent = { intent ->
                                            pendingBiometricTarget = shouldEnable
                                            biometricCredentialLauncher.safeLaunch(
                                                input = intent,
                                                onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                                                onUnavailable = {
                                                    pendingBiometricTarget = null
                                                    viewModel.showStatusMessage(
                                                        if (strings.isBn) "ডিভাইস লক যাচাই করা যায়নি" else "Credential prompt unavailable"
                                                    )
                                                }
                                            )
                                        }
                                    )
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = TallyEmeraldGreen
                            ),
                            modifier = Modifier.testTag("biometric_login_switch")
                        )
                    }

                    AnimatedVisibility(visible = settings.biometricLockEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (strings.isBn) {
                                    "✅ অ্যাপ চালুর সময় ও ব্যাকগ্রাউন্ড থেকে ফিরলে লক সক্রিয়"
                                } else {
                                    "✅ Biometric unlock required on launch & app resume"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TallyEmeraldGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )

                            LiquidFilterChip(
                                label = if (strings.isBn) "এখনই লক করুন" else "Lock Now",
                                selected = false,
                                onClick = onLockAppNow,
                                useDarkGlass = useDarkGlass,
                                accentColor = TallyCyanRefraction,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                testTag = "lock_app_now_button"
                            )
                        }
                    }
                }
            }
        }

        // 2. Profile / Business Branding & Account Mode
        item(key = "business_branding_card") {
            val isIndividual = settings.accountType.equals("INDIVIDUAL", ignoreCase = true)

            LiquidGlassCard(
                useDarkGlass = useDarkGlass,
                accentTint = if (isIndividual) TallyCyanRefraction else TallyEmeraldGreen,
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isIndividual) Icons.Default.Person else Icons.Default.Storefront,
                            contentDescription = null,
                            tint = if (isIndividual) MaterialTheme.colorScheme.primary else TallyEmeraldGreen
                        )
                        Text(
                            text = strings.businessBrandingTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val effectivePhoto = settings.effectiveProfilePhoto
                    val hasCustomLocalPhoto = settings.profilePhotoUri.isNotBlank()
                    val hasGooglePhoto = settings.googlePhotoUrl.isNotBlank()
                    val profileAccent = if (isIndividual) TallyCyanRefraction else TallyEmeraldGreen

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(profileAccent.copy(alpha = 0.10f))
                            .border(1.dp, profileAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clickable {
                                    ownerPhotoPickerLauncher.safeLaunch(
                                        input = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                                        onUnavailable = {
                                            viewModel.showStatusMessage(
                                                if (strings.isBn) "গ্যালারি অ্যাপ পাওয়া যায়নি" else "Gallery picker unavailable"
                                            )
                                        }
                                    )
                                }
                                .testTag("settings_owner_avatar_picker"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(profileAccent.copy(alpha = 0.22f))
                                    .border(2.dp, profileAccent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (effectivePhoto.isNotBlank()) {
                                    AsyncImage(
                                        model = if (effectivePhoto.startsWith("/")) File(effectivePhoto) else effectivePhoto,
                                        contentDescription = settings.businessName.ifBlank { strings.appTitle },
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isIndividual) Icons.Default.Person else Icons.Default.Storefront,
                                        contentDescription = null,
                                        tint = profileAccent,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(profileAccent)
                                    .border(1.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddAPhoto,
                                    contentDescription = if (strings.isBn) "ছবি আপলোড" else "Upload Photo",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (strings.isBn) {
                                    when {
                                        hasCustomLocalPhoto -> "প্রোফাইল ছবি (ডিভাইস গ্যালারি)"
                                        hasGooglePhoto -> "প্রোফাইল ছবি (Google অ্যাকাউন্ট ডিফল্ট)"
                                        else -> "প্রোফাইল ছবি যুক্ত করুন"
                                    }
                                } else {
                                    when {
                                        hasCustomLocalPhoto -> "Profile Photo (Custom Device Image)"
                                        hasGooglePhoto -> "Profile Photo (Google Account Default)"
                                        else -> "Profile Picture"
                                    }
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (strings.isBn) {
                                    "ডিফল্টভাবে Google ছবি দেখায়। গ্যালারি থেকে আপলোড করা ছবি ক্লাউডে সিঙ্ক ছাড়াই শুধু এই ফোনে থাকে।"
                                } else {
                                    "Uses your Google photo by default. Uploaded photos stay on this device only (no cloud sync)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LiquidFilterChip(
                                    label = if (strings.isBn) "গ্যালারি থেকে" else "Upload Photo",
                                    selected = false,
                                    onClick = {
                                        ownerPhotoPickerLauncher.safeLaunch(
                                            input = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                                            onUnavailable = {
                                                viewModel.showStatusMessage(
                                                    if (strings.isBn) "গ্যালারি অ্যাপ পাওয়া যায়নি" else "Gallery picker unavailable"
                                                )
                                            }
                                        )
                                    },
                                    useDarkGlass = useDarkGlass,
                                    accentColor = profileAccent,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.AddAPhoto,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                            tint = profileAccent
                                        )
                                    },
                                    testTag = "upload_owner_photo_button"
                                )
                                if (hasCustomLocalPhoto) {
                                    LiquidFilterChip(
                                        label = if (hasGooglePhoto) {
                                            if (strings.isBn) "Google ছবি" else "Google Photo"
                                        } else {
                                            if (strings.isBn) "রিসেট" else "Reset"
                                        },
                                        selected = false,
                                        onClick = { viewModel.updateOwnerProfilePhoto(null) },
                                        useDarkGlass = useDarkGlass,
                                        accentColor = TallyGoldAccent,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Sync,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = TallyGoldAccent
                                            )
                                        },
                                        testTag = "reset_owner_photo_to_google_button"
                                    )
                                }
                            }
                        }
                    }

                    // Single clickable row for Contact Photo Scan (no nested clickable chip!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(TallyCyanRefraction.copy(alpha = 0.08f))
                            .border(1.dp, TallyCyanRefraction.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                            .clickable { triggerContactPhotoScan() }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("settings_scan_contact_photos_button"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (strings.isBn) {
                                    "📇 খাতার নাম্বারগুলো থেকে কন্টাক্ট ছবি স্ক্যান করুন"
                                } else {
                                    "📇 Scan Contact Photos for Existing Ledger Numbers"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (strings.isBn) {
                                    "ফোনের কন্টাক্ট লিস্টে সেভ থাকা নাম্বারগুলোর ছবি স্বয়ংক্রিয়ভাবে কাস্টমার প্রোফাইলে বসিয়ে দেয় (ক্লাউডে সিঙ্ক ছাড়াই)"
                                } else {
                                    "Matches existing customer phone numbers with your Contacts & saves their photos locally on device"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (useDarkGlass) Color(0xFF334155) else Color(0xFFE2E8F0))
                                .border(1.dp, TallyCyanRefraction.copy(alpha = 0.5f), RoundedCornerShape(50))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("settings_scan_contact_photos_chip")
                        ) {
                            Text(
                                text = if (strings.isBn) "স্ক্যান" else "Scan",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Text(
                        text = if (strings.isBn) "অ্যাকাউন্টের ধরন" else "Account Type (Mode)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidFilterChip(
                            label = if (strings.isBn) "🏪 ব্যবসা" else "🏪 Business",
                            selected = !isIndividual,
                            onClick = { viewModel.setAccountType("BUSINESS") },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyEmeraldGreen,
                            modifier = Modifier.weight(1f),
                            testTag = "settings_account_type_business_chip"
                        )
                        LiquidFilterChip(
                            label = if (strings.isBn) "👤 ব্যক্তিগত" else "👤 Individual",
                            selected = isIndividual,
                            onClick = { viewModel.setAccountType("INDIVIDUAL") },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyCyanRefraction,
                            modifier = Modifier.weight(1f),
                            testTag = "settings_account_type_individual_chip"
                        )
                    }

                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text(strings.businessNameLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_business_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (isIndividual) MaterialTheme.colorScheme.primary else TallyEmeraldGreen,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )

                    OutlinedTextField(
                        value = ownerPhone,
                        onValueChange = { ownerPhone = it },
                        label = { Text(strings.ownerPhoneLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_owner_phone_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (isIndividual) MaterialTheme.colorScheme.primary else TallyEmeraldGreen,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )

                    Text(
                        text = strings.currencySymbolLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("৳", "Tk", "₹", "$").forEach { sym ->
                            LiquidFilterChip(
                                label = sym,
                                selected = currencySymbol == sym,
                                onClick = { currencySymbol = sym },
                                useDarkGlass = useDarkGlass,
                                accentColor = TallyEmeraldGreen,
                                testTag = "currency_preset_$sym"
                            )
                        }
                        OutlinedTextField(
                            value = currencySymbol,
                            onValueChange = { if (it.length <= 4) currencySymbol = it },
                            label = { Text(if (strings.isBn) "কাস্টম" else "Custom") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_currency_input")
                        )
                    }

                    SpringyLiquidButton(
                        onClick = {
                            viewModel.updateBusinessSettings(
                                businessName = businessName,
                                ownerPhone = ownerPhone,
                                currencySymbol = currencySymbol,
                                accountType = settings.accountType
                            )
                        },
                        accentColor = if (isIndividual) TallyCyanRefraction else TallyEmeraldGreen,
                        secondaryColor = if (isIndividual) Color(0xFF0077B6) else Color(0xFF059669),
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "save_branding_button"
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.saveBrandingButton,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3A. Payment Methods Management
        item(key = "custom_payment_methods_card") {
            LiquidGlassCard(
                useDarkGlass = useDarkGlass,
                accentTint = TallyCyanRefraction,
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (strings.isBn) "পেমেন্ট ও লেনদেনের মাধ্যম" else "Payment & Transaction Methods",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (settings.paymentMethods.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showClearMethodsConfirm = true }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                                    .testTag("clear_all_payment_methods_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (strings.isBn) "সব মুছুন" else "Clear All",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TallyRubyRed
                                )
                            }
                        }
                    }

                    if (settings.paymentMethods.isEmpty()) {
                        Text(
                            text = if (strings.isBn) {
                                "কোনো পেমেন্ট মাধ্যম যুক্ত নেই। প্রয়োজন হলে নিচে নতুন মাধ্যম যোগ করুন।"
                            } else {
                                "No payment methods configured. Add methods below if needed."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            settings.paymentMethods.forEach { method ->
                                val label = LocalizationProvider.paymentMethodLabel(method, strings.isBn)
                                LiquidFilterChip(
                                    label = "$label  ✕",
                                    selected = false,
                                    onClick = { methodToDelete = method },
                                    useDarkGlass = useDarkGlass,
                                    accentColor = TallyCyanRefraction,
                                    testTag = "settings_payment_method_chip_$method"
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newPaymentMethodText,
                            onValueChange = { newPaymentMethodText = it },
                            placeholder = {
                                Text(
                                    if (strings.isBn) "নতুন মাধ্যমের নাম লিখুন..." else "Enter new payment method..."
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_payment_method_input")
                        )
                        SpringyLiquidButton(
                            onClick = {
                                if (newPaymentMethodText.isNotBlank()) {
                                    viewModel.addPaymentMethod(newPaymentMethodText)
                                    newPaymentMethodText = ""
                                }
                            },
                            accentColor = TallyCyanRefraction,
                            secondaryColor = Color(0xFF0077B6),
                            testTag = "add_payment_method_button"
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = if (strings.isBn) "মাধ্যম যোগ করুন" else "Add Payment Method"
                            )
                        }
                    }
                }
            }
        }

        // 3B. Categories Management
        item(key = "custom_categories_card") {
            LiquidGlassCard(
                useDarkGlass = useDarkGlass,
                accentTint = TallyGoldAccent,
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Category,
                                contentDescription = null,
                                tint = TallyGoldAccent
                            )
                            Text(
                                text = strings.categoriesSectionTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (settings.customCategories.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showClearCategoriesConfirm = true }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                                    .testTag("clear_all_categories_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (strings.isBn) "সব মুছুন" else "Clear All",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TallyRubyRed
                                )
                            }
                        }
                    }

                    if (settings.customCategories.isEmpty()) {
                        Text(
                            text = if (strings.isBn) "কোনো খাত যুক্ত নেই। প্রয়োজন হলে নিচে নতুন খাত যোগ করতে পারেন।" else "No categories added yet. Add custom categories below if needed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            settings.customCategories.forEach { cat ->
                                LiquidFilterChip(
                                    label = "$cat  ✕",
                                    selected = false,
                                    onClick = { categoryToDelete = cat },
                                    useDarkGlass = useDarkGlass,
                                    accentColor = TallyGoldAccent
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCategoryText,
                            onValueChange = { newCategoryText = it },
                            placeholder = { Text(strings.newCategoryPlaceholder) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_category_input")
                        )
                        SpringyLiquidButton(
                            onClick = {
                                if (newCategoryText.isNotBlank()) {
                                    viewModel.addCustomCategory(newCategoryText)
                                    newCategoryText = ""
                                }
                            },
                            accentColor = TallyGoldAccent,
                            secondaryColor = Color(0xFFE65100),
                            testTag = "add_category_button"
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = strings.addCategoryButton
                            )
                        }
                    }
                }
            }
        }

        // 4. Full JSON Database Export & Import
        item(key = "json_backup_restore_card") {
            LiquidGlassCard(
                useDarkGlass = useDarkGlass,
                accentTint = TallyRubyRed,
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.backupSectionTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.backupSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SpringyLiquidButton(
                            onClick = {
                                val fileName = "tallykhata_backup_${System.currentTimeMillis()}.json"
                                exportJsonLauncher.safeLaunch(
                                    input = fileName,
                                    onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                                    onUnavailable = {
                                        viewModel.showStatusMessage(
                                            if (strings.isBn) "ফাইল সেভ পিকার পাওয়া যায়নি" else "File saver unavailable"
                                        )
                                    }
                                )
                            },
                            accentColor = TallyCyanRefraction,
                            secondaryColor = Color(0xFF0077B6),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            testTag = "export_json_backup_button"
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.exportJsonButton,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        SpringyLiquidButton(
                            onClick = {
                                pendingDestructiveRestore = DestructiveRestoreAction.IMPORT_JSON
                            },
                            accentColor = TallyRubyRed,
                            secondaryColor = Color(0xFFB71C1C),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            testTag = "import_json_backup_button"
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.importJsonButton,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDestructiveRestore?.let { action ->
        val title = when (action) {
            DestructiveRestoreAction.IMPORT_JSON ->
                if (strings.isBn) "JSON ব্যাকআপ রিস্টোর করবেন?" else "Import JSON Backup?"
            DestructiveRestoreAction.PULL_DOCS ->
                if (strings.isBn) "Google Docs থেকে রিস্টোর করবেন?" else "Restore from Google Docs?"
            DestructiveRestoreAction.PULL_SHEETS ->
                if (strings.isBn) "Google Sheets থেকে রিস্টোর করবেন?" else "Restore from Google Sheets?"
            DestructiveRestoreAction.AUTO_RESTORE ->
                if (strings.isBn) "ক্লাউড থেকে অটো রিস্টোর করবেন?" else "Auto Restore from Cloud?"
        }
        val msg = if (strings.isBn) {
            "এতে ক্লাউড/ফাইলের হিসাবের সাথে বর্তমান ফোনের ডাটা মার্জ বা রিপ্লেস হবে। এগিয়ে যেতে চান?"
        } else {
            "This will restore and merge ledger records from the selected backup source. Continue?"
        }

        ConfirmActionDialog(
            title = title,
            message = msg,
            confirmLabel = if (strings.isBn) "হ্যাঁ, রিস্টোর করুন" else "Restore",
            cancelLabel = strings.cancelButton,
            icon = Icons.Default.CloudDownload,
            accentColor = TallyGoldAccent,
            useDarkGlass = useDarkGlass,
            onConfirm = {
                when (action) {
                    DestructiveRestoreAction.IMPORT_JSON -> {
                        importJsonLauncher.safeLaunch(
                            input = arrayOf("application/json", "text/plain", "*/*"),
                            onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                            onUnavailable = {
                                viewModel.showStatusMessage(
                                    if (strings.isBn) "ফাইল পিকার পাওয়া যায়নি" else "File picker unavailable"
                                )
                            }
                        )
                    }
                    DestructiveRestoreAction.PULL_DOCS ->
                        launchSyncAction(GoogleDocsSyncAction.PULL_FROM_DOCS, customDocInput)
                    DestructiveRestoreAction.PULL_SHEETS ->
                        launchSyncAction(GoogleDocsSyncAction.PULL_FROM_SHEETS, customSheetInput)
                    DestructiveRestoreAction.AUTO_RESTORE ->
                        launchSyncAction(GoogleDocsSyncAction.AUTO_RESTORE, null)
                }
            },
            onDismiss = { pendingDestructiveRestore = null },
            confirmTestTag = "confirm_destructive_restore_button",
            cancelTestTag = "cancel_destructive_restore_button"
        )
    }

    categoryToDelete?.let { cat ->
        ConfirmActionDialog(
            title = if (strings.isBn) "খাত মুছে ফেলবেন?" else "Remove Category?",
            message = if (strings.isBn) {
                "\"$cat\" খাতটি তালিকা থেকে মুছে ফেলতে চান?"
            } else {
                "Do you want to remove \"$cat\" from your custom categories?"
            },
            confirmLabel = if (strings.isBn) "হ্যাঁ, মুছুন" else "Remove",
            cancelLabel = strings.cancelButton,
            accentColor = TallyGoldAccent,
            useDarkGlass = useDarkGlass,
            onConfirm = {
                viewModel.removeCustomCategory(cat)
                categoryToDelete = null
            },
            onDismiss = { categoryToDelete = null },
            confirmTestTag = "confirm_remove_category_button",
            cancelTestTag = "cancel_remove_category_button"
        )
    }

    if (showClearCategoriesConfirm) {
        ConfirmActionDialog(
            title = if (strings.isBn) "সব খাত মুছে ফেলবেন?" else "Clear All Categories?",
            message = if (strings.isBn) {
                "আপনি কি আপনার সব কাস্টম খাত তালিকা থেকে মুছে ফেলতে চান?"
            } else {
                "Are you sure you want to remove all custom categories from your list?"
            },
            confirmLabel = if (strings.isBn) "হ্যাঁ, সব মুছুন" else "Clear All",
            cancelLabel = strings.cancelButton,
            accentColor = TallyRubyRed,
            useDarkGlass = useDarkGlass,
            onConfirm = {
                viewModel.clearAllCategories()
                showClearCategoriesConfirm = false
            },
            onDismiss = { showClearCategoriesConfirm = false },
            confirmTestTag = "confirm_clear_all_categories_button",
            cancelTestTag = "cancel_clear_all_categories_button"
        )
    }

    methodToDelete?.let { method ->
        val label = LocalizationProvider.paymentMethodLabel(method, strings.isBn)
        ConfirmActionDialog(
            title = if (strings.isBn) "মাধ্যম মুছে ফেলবেন?" else "Remove Payment Method?",
            message = if (strings.isBn) {
                "\"$label\" মাধ্যমটি তালিকা থেকে মুছে ফেলতে চান?"
            } else {
                "Do you want to remove \"$label\" from your payment methods?"
            },
            confirmLabel = if (strings.isBn) "হ্যাঁ, মুছুন" else "Remove",
            cancelLabel = strings.cancelButton,
            accentColor = TallyCyanRefraction,
            useDarkGlass = useDarkGlass,
            onConfirm = {
                viewModel.removePaymentMethod(method)
                methodToDelete = null
            },
            onDismiss = { methodToDelete = null },
            confirmTestTag = "confirm_remove_payment_method_button",
            cancelTestTag = "cancel_remove_payment_method_button"
        )
    }

    if (showClearMethodsConfirm) {
        ConfirmActionDialog(
            title = if (strings.isBn) "সব পেমেন্ট মাধ্যম মুছবেন?" else "Clear All Payment Methods?",
            message = if (strings.isBn) {
                "আপনি কি সব পেমেন্ট ও লেনদেনের মাধ্যম তালিকা থেকে মুছে ফেলতে চান?"
            } else {
                "Are you sure you want to clear all payment methods from your list?"
            },
            confirmLabel = if (strings.isBn) "হ্যাঁ, সব মুছুন" else "Clear All",
            cancelLabel = strings.cancelButton,
            accentColor = TallyRubyRed,
            useDarkGlass = useDarkGlass,
            onConfirm = {
                viewModel.clearAllPaymentMethods()
                showClearMethodsConfirm = false
            },
            onDismiss = { showClearMethodsConfirm = false },
            confirmTestTag = "confirm_clear_all_payment_methods_button",
            cancelTestTag = "cancel_clear_all_payment_methods_button"
        )
    }
}

@Composable
private fun CloudTargetExpandableCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    isConnected: Boolean,
    connectedId: String,
    lastSyncedAtMillis: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    toggleTestTag: String,
    openButtonTestTag: String,
    openContentDesc: String,
    onOpenExternal: () -> Unit,
    inputValue: String,
    onInputChange: (String) -> Unit,
    inputLabel: String,
    inputTestTag: String,
    pushLabel: String,
    pushTestTag: String,
    pushColor: Color,
    pushSecondaryColor: Color,
    onPushClick: () -> Unit,
    pullLabel: String,
    pullTestTag: String,
    pullColor: Color,
    pullSecondaryColor: Color,
    onPullClick: () -> Unit,
    strings: AppStrings
) {
    val expandDesc = if (expanded) {
        if (strings.isBn) "প্রসারিত" else "Expanded"
    } else {
        if (strings.isBn) "সংকুচিত" else "Collapsed"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isConnected) {
                    TallyEmeraldGreen.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                }
            )
            .border(
                1.dp,
                if (isConnected) {
                    TallyEmeraldGreen.copy(alpha = 0.4f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                },
                RoundedCornerShape(14.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .semantics { stateDescription = expandDesc }
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag(toggleTestTag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (isConnected) {
                    Text(
                        text = if (strings.isBn) "✅ যুক্ত" else "✅ Connected",
                        style = MaterialTheme.typography.labelMedium,
                        color = TallyEmeraldGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isConnected) {
                    IconButton(
                        onClick = onOpenExternal,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(TallyEmeraldGreen.copy(alpha = 0.18f))
                            .testTag(openButtonTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = openContentDesc,
                            tint = TallyEmeraldGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) {
                        if (strings.isBn) "সংকুচিত করুন" else "Collapse"
                    } else {
                        if (strings.isBn) "প্রসারিত করুন" else "Expand"
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isConnected) {
                    val timeStr = if (lastSyncedAtMillis > 0L) {
                        " • " + LocalizationProvider.formatTimestamp(lastSyncedAtMillis, strings.isBn)
                    } else {
                        ""
                    }
                    Text(
                        text = "ID: $connectedId$timeStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedTextField(
                    value = inputValue,
                    onValueChange = onInputChange,
                    label = { Text(inputLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(inputTestTag),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = pushColor,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpringyLiquidButton(
                        onClick = onPushClick,
                        accentColor = pushColor,
                        secondaryColor = pushSecondaryColor,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        testTag = pushTestTag
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = pushLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    SpringyLiquidButton(
                        onClick = onPullClick,
                        accentColor = pullColor,
                        secondaryColor = pullSecondaryColor,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        testTag = pullTestTag
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = pullLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

internal fun shouldShowAccess403Help(
    isSignedIn: Boolean,
    isDocConnected: Boolean,
    isSheetConnected: Boolean,
    lastSyncedAtMillis: Long,
    lastSheetSyncedAtMillis: Long,
    lastSyncError: String,
    isSyncFailedOfflineMode: Boolean
): Boolean {
    val errLower = lastSyncError.lowercase()
    val isExplicitAuthOr403Error = errLower.contains("403") ||
        errLower.contains("access_denied") ||
        errLower.contains("access blocked") ||
        errLower.contains("forbidden") ||
        errLower.contains("unauthorized") ||
        errLower.contains("permission") ||
        errLower.contains("consent")
    if (isExplicitAuthOr403Error) return true

    val hasWorkingSync = (isDocConnected || isSheetConnected || lastSyncedAtMillis > 0L || lastSheetSyncedAtMillis > 0L) &&
        !isSyncFailedOfflineMode &&
        lastSyncError.isBlank()
    return !(isSignedIn && hasWorkingSync)
}
