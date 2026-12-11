package com.example.ui.components

import android.accounts.AccountManager
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.CustomerWithBalance
import com.example.data.GoogleDocsSyncService
import com.example.data.MoneyMath
import com.example.data.PartyLookupResult
import com.example.data.PartySyncService
import com.example.data.ShareLedgerOutcome
import com.example.ui.AppStrings
import com.example.ui.LedgerViewModel
import com.example.ui.LocalizationProvider
import com.example.ui.PartySyncUiState
import com.example.ui.components.IntentHelpers.safeLaunch
import com.example.ui.theme.TallyCyanRefraction
import com.example.ui.theme.TallyEmeraldGreen
import com.example.ui.theme.TallyGoldAccent
import kotlin.math.abs

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
fun PartySyncLoginDialog(
    strings: AppStrings,
    useDarkGlass: Boolean,
    initialPhone: String,
    initialBusinessName: String,
    isBusy: Boolean,
    viewModel: LedgerViewModel,
    onDismiss: () -> Unit,
    onSignedIn: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedEmail by rememberSaveable {
        mutableStateOf(
            GoogleDocsSyncService.getSignedInEmail(context).orEmpty()
        )
    }
    var phone by rememberSaveable { mutableStateOf(initialPhone) }
    var businessName by rememberSaveable { mutableStateOf(initialBusinessName) }
    var pendingContinueAfterConsent by remember { mutableStateOf(false) }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingContinueAfterConsent && selectedEmail.isNotBlank()) {
            pendingContinueAfterConsent = false
            viewModel.signInPartySync(
                email = selectedEmail,
                phone = phone,
                businessName = businessName,
                onNeedsConsentIntent = {},
                onComplete = { ok -> if (ok) onSignedIn() }
            )
        } else {
            pendingContinueAfterConsent = false
        }
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim()
            if (!picked.isNullOrBlank()) {
                selectedEmail = picked
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            useDarkGlass = useDarkGlass,
            accentTint = TallyCyanRefraction,
            cornerRadius = 24.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (strings.isBn) "২-ওয়ে পার্টি সিঙ্ক চালু করুন" else "Enable 2-Way Party Sync",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.closeButton)
                    }
                }

                Text(
                    text = if (strings.isBn) {
                        "Google অ্যাকাউন্ট ও WhatsApp নম্বর যুক্ত করলে আপনার কাস্টমাররা লাইভ ওয়েব লিংক দেখতে পারবেন এবং অ্যাপ থাকলে ২-ওয়ে সিঙ্ক করতে পারবেন (সম্পূর্ণ ফ্রি)।"
                    } else {
                        "Connect your Google account and WhatsApp number so parties can view a live web statement or sync 2-way in TK Pro (100% free)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SpringyLiquidButton(
                    onClick = {
                        accountPickerLauncher.safeLaunch(
                            input = GoogleDocsSyncService.buildGoogleSignInIntent(context),
                            onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                            onUnavailable = {
                                viewModel.showStatusMessage(
                                    if (strings.isBn) "Google অ্যাকাউন্ট পিকার পাওয়া যায়নি" else "Google account picker unavailable"
                                )
                            }
                        )
                    },
                    accentColor = Color(0xFF2563EB),
                    secondaryColor = Color(0xFF1D4ED8),
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "party_sync_pick_google_account"
                ) {
                    Icon(imageVector = Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedEmail.isBlank()) {
                            if (strings.isBn) "Google অ্যাকাউন্ট বাছাই করুন" else "Choose Google Account"
                        } else {
                            selectedEmail
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = {
                        Text(if (strings.isBn) "আপনার ফোন / WhatsApp নম্বর" else "Your Phone / WhatsApp Number")
                    },
                    placeholder = { Text("017XXXXXXXX") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it },
                    label = {
                        Text(if (strings.isBn) "দোকান বা আপনার নাম" else "Shop or Your Name")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                SpringyLiquidButton(
                    onClick = {
                        if (isBusy) return@SpringyLiquidButton
                        if (selectedEmail.isBlank()) {
                            viewModel.showStatusMessage(
                                if (strings.isBn) "প্রথমে একটি Google অ্যাকাউন্ট বাছাই করুন" else "Please choose a Google account first"
                            )
                            return@SpringyLiquidButton
                        }
                        viewModel.signInPartySync(
                            email = selectedEmail,
                            phone = phone,
                            businessName = businessName,
                            onNeedsConsentIntent = { intent ->
                                pendingContinueAfterConsent = true
                                consentLauncher.safeLaunch(
                                    input = intent,
                                    onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                                    onUnavailable = {
                                        pendingContinueAfterConsent = false
                                        viewModel.showStatusMessage(
                                            if (strings.isBn) "Google অনুমতি স্ক্রিন খোলা যায়নি" else "Cannot open Google consent screen"
                                        )
                                    }
                                )
                            },
                            onComplete = { ok -> if (ok) onSignedIn() }
                        )
                    },
                    accentColor = TallyEmeraldGreen,
                    secondaryColor = Color(0xFF059669),
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "party_sync_confirm_login_button"
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (strings.isBn) "চালু করুন" else "Continue",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareCustomerLiveLinkDialog(
    customerWithBalance: CustomerWithBalance,
    strings: AppStrings,
    currency: String,
    useDarkGlass: Boolean,
    businessName: String,
    partySyncState: PartySyncUiState,
    viewModel: LedgerViewModel,
    onOpenLogin: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val customer = customerWithBalance.customer
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var shareOutcome by remember { mutableStateOf<ShareLedgerOutcome?>(null) }
    var lookupResult by remember { mutableStateOf<PartyLookupResult?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isWorking by remember { mutableStateOf(false) }

    LaunchedEffect(customer.id, partySyncState.isSignedIn) {
        if (!partySyncState.isSignedIn) return@LaunchedEffect
        isWorking = true
        errorText = null
        viewModel.shareCustomerWithPartySync(customer.id, sendLinkRequest = false) { res ->
            res.fold(
                onSuccess = { outcome ->
                    shareOutcome = outcome
                    isWorking = false
                },
                onFailure = { err ->
                    errorText = err.localizedMessage
                    isWorking = false
                }
            )
        }
        if (customer.phone.isNotBlank()) {
            viewModel.lookupPartyByPhone(customer.phone) { found ->
                lookupResult = found
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (strings.isBn) "লাইভ লিংক ও ২-ওয়ে সিঙ্ক" else "Live Link & 2-Way Sync",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = customer.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = strings.closeButton)
                }
            }

            if (!partySyncState.isSignedIn) {
                Text(
                    text = if (strings.isBn) {
                        "এই কাস্টমারের জন্য লাইভ ওয়েব লিংক এবং ২-ওয়ে সিঙ্ক তৈরি করতে ১-ট্যাপ Google লগইন করুন।"
                    } else {
                        "Sign in once with Google + WhatsApp number to create a live web statement link and 2-way sync."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                SpringyLiquidButton(
                    onClick = {
                        onDismiss()
                        onOpenLogin()
                    },
                    accentColor = TallyCyanRefraction,
                    secondaryColor = Color(0xFF0077B6),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (strings.isBn) "Google দিয়ে চালু করুন (ফ্রি)" else "Enable with Google (Free)",
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            } else if (isWorking && shareOutcome == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(if (strings.isBn) "লাইভ লিংক তৈরি হচ্ছে..." else "Preparing live statement link...")
                }
            } else if (errorText != null && shareOutcome == null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                val activeUrl = shareOutcome?.statementUrl
                    ?: customer.sharedViewToken?.let { PartySyncService.buildStatementUrl(it) }
                    ?: ""
                val activeCode = shareOutcome?.ledger?.inviteCode
                    ?: customer.sharedInviteCode.orEmpty()
                val activeStatus = shareOutcome?.ledger?.status ?: customer.sharedLinkStatus

                val statusLabel = when (activeStatus) {
                    "LINKED" -> if (strings.isBn) "✓ ২-ওয়ে অ্যাপ সিঙ্ক যুক্ত" else "✓ 2-Way App Sync Linked"
                    "PENDING_ACCEPT" -> if (strings.isBn) "রিকোয়েস্ট পাঠানো হয়েছে" else "Link Request Sent"
                    else -> if (strings.isBn) "লাইভ ওয়েব স্টেটমেন্ট প্রস্তুত" else "Live Web Statement Ready"
                }
                val statusColor = when (activeStatus) {
                    "LINKED" -> TallyEmeraldGreen
                    "PENDING_ACCEPT" -> TallyGoldAccent
                    else -> TallyCyanRefraction
                }

                LiquidGlassCard(
                    useDarkGlass = useDarkGlass,
                    accentTint = statusColor,
                    cornerRadius = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                        if (activeUrl.isNotBlank()) {
                            Text(
                                text = activeUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (activeCode.isNotBlank()) {
                            Text(
                                text = if (strings.isBn) "ইনভাইট কোড: $activeCode" else "Invite Code: $activeCode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpringyLiquidButton(
                                onClick = {
                                    if (activeUrl.isNotBlank()) {
                                        copyText(context, "TK Pro Statement Link", activeUrl)
                                        viewModel.showStatusMessage(
                                            if (strings.isBn) "✅ লিংক কপি হয়েছে" else "✅ Link copied"
                                        )
                                    }
                                },
                                accentColor = MaterialTheme.colorScheme.surfaceVariant,
                                secondaryColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (strings.isBn) "লিংক কপি" else "Copy Link", fontWeight = FontWeight.SemiBold)
                            }
                            SpringyLiquidButton(
                                onClick = {
                                    if (activeUrl.isNotBlank()) {
                                        IntentHelpers.safeLaunchUrl(context, activeUrl) {
                                            viewModel.showStatusMessage(
                                                if (strings.isBn) "ব্রাউজার পাওয়া যায়নি" else "Browser unavailable"
                                            )
                                        }
                                    }
                                },
                                accentColor = TallyCyanRefraction,
                                secondaryColor = Color(0xFF0077B6),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(imageVector = Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (strings.isBn) "খুলে দেখুন" else "Open Page", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                if (lookupResult?.exists == true && activeStatus == "WEB_ONLY") {
                    SpringyLiquidButton(
                        onClick = {
                            isWorking = true
                            viewModel.shareCustomerWithPartySync(customer.id, sendLinkRequest = true) { res ->
                                isWorking = false
                                res.fold(
                                    onSuccess = { outcome ->
                                        shareOutcome = outcome
                                        viewModel.showStatusMessage(
                                            if (strings.isBn) "✅ ইন-অ্যাপ রিকোয়েস্ট পাঠানো হয়েছে" else "✅ In-app link request sent"
                                        )
                                    },
                                    onFailure = { err ->
                                        errorText = err.localizedMessage
                                    }
                                )
                            }
                        },
                        accentColor = TallyGoldAccent,
                        secondaryColor = Color(0xFFD97706),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        val partyFoundLabel = lookupResult?.businessName?.ifBlank { lookupResult?.displayName.orEmpty() }.orEmpty()
                        Text(
                            text = if (strings.isBn) {
                                "TK Pro-তে রিকোয়েস্ট পাঠান ($partyFoundLabel)"
                            } else {
                                "Send In-App Request ($partyFoundLabel)"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                SpringyLiquidButton(
                    onClick = {
                        val net = customerWithBalance.netBalance
                        val absFormatted = LocalizationProvider.formatAmount(abs(net), currency, strings.isBn)
                        val shop = businessName.ifBlank { partySyncState.businessName.ifBlank { "TK Pro" } }
                        val msg = if (strings.isBn) {
                            val balLine = when {
                                net >= MoneyMath.BALANCE_EPSILON -> "বর্তমান বকেয়া: *$absFormatted*"
                                net <= -MoneyMath.BALANCE_EPSILON -> "অগ্রিম জমা: *$absFormatted*"
                                else -> "হিসাব সম্পূর্ণ পরিশোধিত ($currency ০)"
                            }
                            buildString {
                                append("📒 *$shop — লাইভ হিসাব*\n")
                                append("────────────────────\n")
                                append("প্রিয় *${customer.name}*,\n")
                                append("$balLine\n\n")
                                if (activeUrl.isNotBlank()) {
                                    append("🔗 *লাইভ হিসাব ও রশিদ দেখুন:*\n$activeUrl\n\n")
                                }
                                if (activeCode.isNotBlank()) {
                                    append("📲 *২-ওয়ে অ্যাপ সিঙ্ক কোড:* `$activeCode`\n")
                                    append("_(আপনার ফোনে TK Pro অ্যাপ থাকলে কোডটি দিয়ে সরাসরি ২-ওয়ে সিঙ্ক যুক্ত করতে পারবেন)_")
                                }
                            }.trimEnd()
                        } else {
                            val balLine = when {
                                net >= MoneyMath.BALANCE_EPSILON -> "Current Due: *$absFormatted*"
                                net <= -MoneyMath.BALANCE_EPSILON -> "Advance Credit: *$absFormatted*"
                                else -> "Account Settled ($currency 0)"
                            }
                            buildString {
                                append("📒 *$shop — Live Ledger*\n")
                                append("────────────────────\n")
                                append("Dear *${customer.name}*,\n")
                                append("$balLine\n\n")
                                if (activeUrl.isNotBlank()) {
                                    append("🔗 *View Live Statement:*\n$activeUrl\n\n")
                                }
                                if (activeCode.isNotBlank()) {
                                    append("📲 *2-Way Sync Code:* `$activeCode`\n")
                                    append("_(Using TK Pro? Open this link or enter the code to sync 2-way)_")
                                }
                            }.trimEnd()
                        }
                        IntentHelpers.safeLaunchWhatsApp(
                            context = context,
                            rawPhone = customer.phone,
                            message = msg,
                            chooserTitle = if (strings.isBn) "হোয়াটসঅ্যাপে পাঠান" else "Share on WhatsApp",
                            onUnavailable = {
                                viewModel.showStatusMessage(
                                    if (strings.isBn) "WhatsApp বা শেয়ার অ্যাপ পাওয়া যায়নি" else "WhatsApp / share app unavailable"
                                )
                            }
                        )
                    },
                    accentColor = TallyEmeraldGreen,
                    secondaryColor = Color(0xFF059669),
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "share_live_link_whatsapp_button"
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (strings.isBn) "WhatsApp-এ লাইভ লিংক পাঠান" else "Send Live Link on WhatsApp",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
fun JoinByInviteCodeDialog(
    strings: AppStrings,
    useDarkGlass: Boolean,
    initialCode: String,
    partySyncState: PartySyncUiState,
    viewModel: LedgerViewModel,
    onRequireLogin: () -> Unit,
    onDismiss: () -> Unit
) {
    var codeInput by rememberSaveable(initialCode) { mutableStateOf(initialCode) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            useDarkGlass = useDarkGlass,
            accentTint = TallyCyanRefraction,
            cornerRadius = 24.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (strings.isBn) "ইনভাইট কোড দিয়ে খাতা যুক্ত করুন" else "Join Shared Ledger",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.closeButton)
                    }
                }

                Text(
                    text = if (strings.isBn) {
                        "অন্য পক্ষের পাঠানো ৬ অক্ষরের ইনভাইট কোড বা লিংক দিলে দুই ফোনে ২-ওয়ে সিঙ্ক শুরু হবে।"
                    } else {
                        "Enter the 6-character invite code shared with you to link and sync 2-way."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase() },
                    label = { Text(if (strings.isBn) "ইনভাইট কোড (যেমন A7K9M2)" else "Invite Code (e.g. A7K9M2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                if (!partySyncState.isSignedIn) {
                    SpringyLiquidButton(
                        onClick = {
                            onRequireLogin()
                        },
                        accentColor = Color(0xFF2563EB),
                        secondaryColor = Color(0xFF1D4ED8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (strings.isBn) "প্রথমে Google লগইন করুন" else "Sign in with Google First",
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    SpringyLiquidButton(
                        onClick = {
                            if (!partySyncState.isBusy && codeInput.isNotBlank()) {
                                viewModel.joinSharedLedgerByCode(codeInput) { ok ->
                                    if (ok) onDismiss()
                                }
                            }
                        },
                        accentColor = TallyEmeraldGreen,
                        secondaryColor = Color(0xFF059669),
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "join_shared_ledger_submit_button"
                    ) {
                        if (partySyncState.isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(imageVector = Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = if (strings.isBn) "খাতা যুক্ত করুন" else "Link Ledger",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
