package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.CustomerWithBalance
import com.example.data.MoneyMath
import com.example.data.PartySyncService
import com.example.data.SharedLedgerDto
import com.example.ui.AppStrings
import com.example.ui.CustomerFilter
import com.example.ui.LedgerUiState
import com.example.ui.LocalizationProvider
import com.example.ui.components.AnimatedBalanceText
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
import kotlin.math.abs

@Composable
fun DashboardScreen(
    uiState: LedgerUiState,
    strings: AppStrings,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (CustomerFilter) -> Unit,
    onOpenCustomerDetail: (Long) -> Unit,
    onOpenAddCustomer: () -> Unit,
    onOpenAddCustomerWithPhone: (String) -> Unit = { onOpenAddCustomer() },
    onOpenQuickEntry: (String, Long?) -> Unit,
    onOpenSmsReminder: (CustomerWithBalance) -> Unit,
    onRetryOfflineSync: () -> Unit = {},
    onOpenWelcomeSetup: () -> Unit = {},
    incomingLinkRequests: List<SharedLedgerDto> = emptyList(),
    onRespondLinkRequest: (String, Boolean) -> Unit = { _, _ -> },
    onConfirmPendingTransaction: (Long, Boolean) -> Unit = { _, _ -> },
    onSearchingChanged: (Boolean) -> Unit = {},
    onScanContactPhotos: () -> Unit = {},
    onPermissionMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val useDarkGlass = uiState.settings.useDarkGlassTheme
    val currency = uiState.settings.currencySymbol

    var isSearchFocused by remember { mutableStateOf(false) }
    val isSearching = isSearchFocused || uiState.searchQuery.isNotEmpty()
    val latestOnSearchingChanged by rememberUpdatedState(onSearchingChanged)

    LaunchedEffect(isSearching) {
        latestOnSearchingChanged(isSearching)
    }

    BackHandler(enabled = isSearching) {
        onSearchQueryChange("")
        isSearchFocused = false
        focusManager.clearFocus()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = if (isSearching) 48.dp else 140.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (isSearching) 10.dp else 14.dp)
    ) {
        // 1. Hero Ledger Dashboard Card
        item(key = "hero_ledger_summary") {
            AnimatedVisibility(
                visible = !isSearching,
                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                    expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                    shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium))
            ) {
                LiquidGlassCard(
                    useDarkGlass = useDarkGlass,
                    accentTint = TallyCyanRefraction,
                    cornerRadius = 24.dp,
                    testTag = "ledger_summary_hero_card",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                val effectiveOwnerPhoto = uiState.settings.effectiveProfilePhoto
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(if (effectiveOwnerPhoto.isNotBlank()) CircleShape else RoundedCornerShape(14.dp))
                                        .background(TallyCyanRefraction.copy(alpha = 0.18f))
                                        .border(
                                            1.2.dp,
                                            TallyCyanRefraction.copy(alpha = 0.6f),
                                            if (effectiveOwnerPhoto.isNotBlank()) CircleShape else RoundedCornerShape(14.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (effectiveOwnerPhoto.isNotBlank()) {
                                        AsyncImage(
                                            model = if (effectiveOwnerPhoto.startsWith("/")) File(effectiveOwnerPhoto) else effectiveOwnerPhoto,
                                            contentDescription = uiState.settings.businessName.ifBlank { strings.appTitle },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (strings.isIndividual) Icons.Default.Person else Icons.Default.Storefront,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Column {
                                    val isGoogleConnected = uiState.settings.syncedGoogleDocId.isNotBlank() ||
                                        uiState.settings.syncedGoogleSheetId.isNotBlank()
                                    val isOfflineMode = uiState.isOfflineMode
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = uiState.settings.businessName.ifBlank { strings.appTitle },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (uiState.isSyncing) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 32.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(TallyCyanRefraction.copy(alpha = 0.14f))
                                                    .border(
                                                        1.dp,
                                                        TallyCyanRefraction.copy(alpha = 0.45f),
                                                        RoundedCornerShape(50)
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                                    .testTag("home_syncing_badge")
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(12.dp),
                                                    strokeWidth = 1.8.dp,
                                                    color = TallyCyanRefraction
                                                )
                                                Text(
                                                    text = if (strings.isBn) "সিঙ্ক হচ্ছে..." else "Syncing...",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TallyCyanRefraction,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else if (isOfflineMode) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 32.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(TallyGoldAccent.copy(alpha = 0.18f))
                                                    .border(
                                                        1.dp,
                                                        TallyGoldAccent.copy(alpha = 0.55f),
                                                        RoundedCornerShape(50)
                                                    )
                                                    .clickable { onRetryOfflineSync() }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                                    .testTag("home_offline_mode_badge")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CloudOff,
                                                    contentDescription = null,
                                                    tint = TallyGoldAccent,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (strings.isBn) "অফলাইন মোড" else "Offline Mode",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TallyGoldAccent,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else if (isGoogleConnected) {
                                            val connectedDesc = if (strings.isBn) "Google ক্লাউড সংযুক্ত" else "Google Cloud Connected"
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .semantics(mergeDescendants = true) {
                                                        contentDescription = connectedDesc
                                                    }
                                                    .clip(RoundedCornerShape(50))
                                                    .background(TallyEmeraldGreen.copy(alpha = 0.14f))
                                                    .border(
                                                        1.dp,
                                                        TallyEmeraldGreen.copy(alpha = 0.45f),
                                                        RoundedCornerShape(50)
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    .testTag("home_google_connected_badge")
                                            ) {
                                                Text(
                                                    text = "✅",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                                GoogleGLogoIcon(modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                    Text(
                                        text = strings.appSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(TallyCyanRefraction.copy(alpha = 0.15f))
                                    .border(1.dp, TallyCyanRefraction.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                val cText = if (strings.isBn) {
                                    val countStr = LocalizationProvider.toBengaliDigits(uiState.summary.customerCount.toString())
                                    if (strings.isIndividual) "$countStr হিসাব" else "$countStr পার্টি"
                                } else {
                                    if (strings.isIndividual) "${uiState.summary.customerCount} Accounts" else "${uiState.summary.customerCount} Parties"
                                }
                                Text(
                                    text = cText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        val net = uiState.summary.netBalance
                        val netColor = when {
                            net >= MoneyMath.BALANCE_EPSILON -> TallyRubyRed
                            net <= -MoneyMath.BALANCE_EPSILON -> TallyEmeraldGreen
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val netStatusText = when {
                            net >= MoneyMath.BALANCE_EPSILON ->
                                if (strings.isBn) "নিট পাওনা" else "Net Receivable"
                            net <= -MoneyMath.BALANCE_EPSILON ->
                                if (strings.isBn) "নিট দেনা" else "Net Payable"
                            else -> strings.settledBadge
                        }
                        val netSign = when {
                            net >= MoneyMath.BALANCE_EPSILON -> "+"
                            net <= -MoneyMath.BALANCE_EPSILON -> "-"
                            else -> ""
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                                .testTag("card_net_balance"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = netStatusText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                AnimatedBalanceText(
                                    amount = net,
                                    currencySymbol = currency,
                                    useBengaliDigits = strings.isBn,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = netColor,
                                    prefix = netSign
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = netColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val recSelected = uiState.activeFilter == CustomerFilter.RECEIVABLE
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(TallyRubyRed.copy(alpha = 0.10f))
                                    .border(
                                        width = if (recSelected) 1.5.dp else 1.dp,
                                        color = if (recSelected) TallyRubyRed else TallyRubyRed.copy(alpha = 0.28f),
                                        shape = RoundedCornerShape(15.dp)
                                    )
                                    .clickable {
                                        onFilterChange(if (recSelected) CustomerFilter.ALL else CustomerFilter.RECEIVABLE)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("card_total_receivable"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.receivableBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                AnimatedBalanceText(
                                    amount = uiState.summary.totalReceivable,
                                    currencySymbol = currency,
                                    useBengaliDigits = strings.isBn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TallyRubyRed
                                )
                            }

                            val paySelected = uiState.activeFilter == CustomerFilter.PAYABLE
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(TallyEmeraldGreen.copy(alpha = 0.10f))
                                    .border(
                                        width = if (paySelected) 1.5.dp else 1.dp,
                                        color = if (paySelected) TallyEmeraldGreen else TallyEmeraldGreen.copy(alpha = 0.28f),
                                        shape = RoundedCornerShape(15.dp)
                                    )
                                    .clickable {
                                        onFilterChange(if (paySelected) CustomerFilter.ALL else CustomerFilter.PAYABLE)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("card_total_payable"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.payableBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                AnimatedBalanceText(
                                    amount = uiState.summary.totalPayable,
                                    currencySymbol = currency,
                                    useBengaliDigits = strings.isBn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TallyEmeraldGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1b. Incoming 2-Way Party Link Requests Banner
        if (incomingLinkRequests.isNotEmpty() && !isSearching) {
            item(key = "incoming_party_link_requests") {
                LiquidGlassCard(
                    useDarkGlass = useDarkGlass,
                    accentTint = TallyGoldAccent,
                    cornerRadius = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (strings.isBn) "নতুন ২-ওয়ে খাতা রিকোয়েস্ট" else "Incoming 2-Way Ledger Requests",
                            style = MaterialTheme.typography.titleMedium,
                            color = TallyGoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                        incomingLinkRequests.forEach { req ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = req.ownerDisplayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (req.ownerPhone.isNotBlank()) {
                                        Text(
                                            text = req.ownerPhone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SpringyLiquidButton(
                                        onClick = { onRespondLinkRequest(req.ledgerId, true) },
                                        accentColor = TallyEmeraldGreen,
                                        secondaryColor = Color(0xFF059669),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = if (strings.isBn) "গ্রহণ" else "Accept",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    SpringyLiquidButton(
                                        onClick = { onRespondLinkRequest(req.ledgerId, false) },
                                        accentColor = TallyRubyRed,
                                        secondaryColor = Color(0xFFB71C1C),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = if (strings.isBn) "না" else "Decline",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1c. Incoming Pending Transaction Confirmation Banner (1-tap confirm/dispute from Home)
        if (uiState.pendingIncomingTransactions.isNotEmpty() && !isSearching) {
            item(key = "pending_incoming_tx_banner") {
                val pendingList = uiState.pendingIncomingTransactions
                val countLabel = if (strings.isBn) {
                    LocalizationProvider.toBengaliDigits(pendingList.size.toString())
                } else {
                    pendingList.size.toString()
                }
                LiquidGlassCard(
                    useDarkGlass = useDarkGlass,
                    accentTint = TallyGoldAccent,
                    cornerRadius = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (strings.isBn) "🔔 কনফার্ম বাকি ($countLabel)" else "🔔 Pending Confirmations ($countLabel)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TallyGoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (strings.isBn) "১ ট্যাপে নিশ্চিত" else "1-tap verify",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        pendingList.take(5).forEach { pending ->
                            val tx = pending.transaction
                            val isDebit = MoneyMath.normalizeTxType(tx.type) == "DEBIT"
                            val dirWord = if (isDebit) strings.debitShort else strings.creditShort
                            val dirColor = if (isDebit) TallyRubyRed else TallyEmeraldGreen
                            val amtText = LocalizationProvider.formatAmount(tx.amount, currency, strings.isBn)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (useDarkGlass) Color(0xFF1E293B).copy(alpha = 0.65f)
                                        else Color.White.copy(alpha = 0.78f)
                                    )
                                    .border(
                                        0.8.dp,
                                        TallyGoldAccent.copy(alpha = 0.30f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onOpenCustomerDetail(tx.customerId) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = pending.customerName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$dirWord • $amtText",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = dirColor,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    if (tx.note.isNotBlank()) {
                                        Text(
                                            text = tx.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SpringyLiquidButton(
                                        onClick = { onConfirmPendingTransaction(tx.id, true) },
                                        accentColor = TallyEmeraldGreen,
                                        secondaryColor = Color(0xFF059669),
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                                        testTag = "home_confirm_tx_${tx.id}"
                                    ) {
                                        Text(
                                            text = if (strings.isBn) "✓ ঠিক" else "✓ OK",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    SpringyLiquidButton(
                                        onClick = { onConfirmPendingTransaction(tx.id, false) },
                                        accentColor = TallyRubyRed,
                                        secondaryColor = Color(0xFFB71C1C),
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                                        testTag = "home_dispute_tx_${tx.id}"
                                    ) {
                                        Text(
                                            text = if (strings.isBn) "✕" else "✕",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        if (pendingList.size > 5) {
                            val extra = pendingList.size - 5
                            val extraText = if (strings.isBn) {
                                "+ আরও ${LocalizationProvider.toBengaliDigits(extra.toString())} টি অপেক্ষমান"
                            } else {
                                "+ $extra more pending"
                            }
                            Text(
                                text = extraText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 2. Search Bar & Filter Chips
        item(key = "search_and_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(strings.searchPlaceholder) },
                    leadingIcon = {
                        if (isSearching) {
                            IconButton(
                                onClick = {
                                    onSearchQueryChange("")
                                    isSearchFocused = false
                                    focusManager.clearFocus()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (strings.isBn) "খোঁজা বন্ধ করুন" else "Close search",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty() || isSearchFocused) {
                            IconButton(
                                onClick = {
                                    onSearchQueryChange("")
                                    isSearchFocused = false
                                    focusManager.clearFocus()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = if (strings.isBn) "খোঁজা মুছুন" else "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            isSearchFocused = focusState.isFocused
                        }
                        .testTag("customer_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                AnimatedVisibility(
                    visible = !isSearching,
                    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                        expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                        shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidFilterChip(
                            label = strings.filterAll,
                            selected = uiState.activeFilter == CustomerFilter.ALL,
                            onClick = { onFilterChange(CustomerFilter.ALL) },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyCyanRefraction,
                            testTag = "filter_chip_all"
                        )
                        LiquidFilterChip(
                            label = strings.filterReceivable,
                            selected = uiState.activeFilter == CustomerFilter.RECEIVABLE,
                            onClick = { onFilterChange(CustomerFilter.RECEIVABLE) },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyRubyRed,
                            testTag = "filter_chip_receivable"
                        )
                        LiquidFilterChip(
                            label = strings.filterPayable,
                            selected = uiState.activeFilter == CustomerFilter.PAYABLE,
                            onClick = { onFilterChange(CustomerFilter.PAYABLE) },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyEmeraldGreen,
                            testTag = "filter_chip_payable"
                        )
                        LiquidFilterChip(
                            label = strings.filterSupplier,
                            selected = uiState.activeFilter == CustomerFilter.SUPPLIER,
                            onClick = { onFilterChange(CustomerFilter.SUPPLIER) },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyGoldAccent,
                            testTag = "filter_chip_supplier"
                        )
                    }
                }
            }
        }

        // 3. Empty State or Customer Ledger Cards
        if (uiState.filteredCustomers.isEmpty()) {
            val isFilteredEmpty = uiState.customersWithBalance.isNotEmpty()
            item(key = "empty_customers") {
                LiquidGlassCard(
                    useDarkGlass = useDarkGlass,
                    accentTint = TallyCyanRefraction,
                    cornerRadius = 24.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isFilteredEmpty) Icons.Default.SearchOff else Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (isFilteredEmpty) {
                                if (strings.isBn) "কোনো মিল পাওয়া যায়নি" else "No Matching Results"
                            } else {
                                strings.noCustomersEmptyTitle
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (isFilteredEmpty) {
                                if (strings.isBn) {
                                    "আপনার খোঁজা বা ফিল্টার অনুযায়ী কোনো হিসাব পাওয়া যায়নি।"
                                } else {
                                    "No ledger entries match your current search or filter."
                                }
                            } else {
                                strings.noCustomersEmptyDesc
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (isFilteredEmpty) {
                            val normQueryPhone = PartySyncService.normalizePhoneNumber(uiState.searchQuery)
                            if (normQueryPhone.length >= 10) {
                                SpringyLiquidButton(
                                    onClick = {
                                        onOpenAddCustomerWithPhone(uiState.searchQuery.trim())
                                    },
                                    accentColor = TallyEmeraldGreen,
                                    secondaryColor = Color(0xFF059669),
                                    testTag = "add_or_find_searched_phone_button"
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (strings.isBn) "এই নম্বর যোগ করুন / খুঁজুন" else "Add / Find This Number",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            SpringyLiquidButton(
                                onClick = {
                                    onSearchQueryChange("")
                                    onFilterChange(CustomerFilter.ALL)
                                    isSearchFocused = false
                                    focusManager.clearFocus()
                                },
                                accentColor = TallyCyanRefraction,
                                secondaryColor = Color(0xFF0077B6),
                                testTag = "clear_search_filter_button"
                            ) {
                                Text(
                                    text = if (strings.isBn) "ফিল্টার ও সার্চ মুছুন" else "Clear Search & Filter",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SpringyLiquidButton(
                                    onClick = onOpenAddCustomer,
                                    accentColor = TallyCyanRefraction,
                                    secondaryColor = Color(0xFF0077B6),
                                    testTag = "empty_state_add_customer_button"
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.addCustomer, fontWeight = FontWeight.Bold)
                                }

                                if (uiState.settings.businessName.isBlank()) {
                                    SpringyLiquidButton(
                                        onClick = onOpenWelcomeSetup,
                                        accentColor = TallyEmeraldGreen,
                                        secondaryColor = Color(0xFF059669),
                                        testTag = "empty_state_open_welcome_setup_button"
                                    ) {
                                        Icon(
                                            imageVector = if (strings.isIndividual) Icons.Default.Person else Icons.Default.Storefront,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (strings.isIndividual) {
                                                if (strings.isBn) "প্রোফাইল সেটআপ" else "Setup Profile"
                                            } else {
                                                if (strings.isBn) "ব্যবসা সেটআপ" else "Setup Shop"
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(
                items = uiState.filteredCustomers,
                key = { it.customer.id }
            ) { item ->
                CustomerLedgerRowCard(
                    item = item,
                    strings = strings,
                    currency = currency,
                    useDarkGlass = useDarkGlass,
                    pendingCount = uiState.pendingCountByCustomerId[item.customer.id] ?: 0,
                    isSearching = isSearching,
                    showQuickActions = uiState.settings.showCardQuickActions,
                    onCardClick = { onOpenCustomerDetail(item.customer.id) },
                    onDirectCall = {
                        IntentHelpers.safeLaunchDialer(
                            context = context,
                            rawPhone = item.customer.phone,
                            onUnavailable = {
                                onPermissionMessage(
                                    if (strings.isBn) "ফোন নম্বর যুক্ত নেই বা ডায়ালার খোলা যায়নি"
                                    else "No phone number saved or dialer unavailable"
                                )
                            }
                        )
                    },
                    onSmsReminder = { onOpenSmsReminder(item) },
                    onQuickDebit = { onOpenQuickEntry("DEBIT", item.customer.id) },
                    onQuickCredit = { onOpenQuickEntry("CREDIT", item.customer.id) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun CustomerLedgerRowCard(
    item: CustomerWithBalance,
    strings: AppStrings,
    currency: String,
    useDarkGlass: Boolean,
    pendingCount: Int = 0,
    isSearching: Boolean = false,
    showQuickActions: Boolean = false,
    onCardClick: () -> Unit,
    onDirectCall: () -> Unit = {},
    onSmsReminder: () -> Unit = {},
    onQuickDebit: () -> Unit = {},
    onQuickCredit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val net = item.netBalance
    val badgeColor = when {
        net >= MoneyMath.BALANCE_EPSILON -> TallyRubyRed
        net <= -MoneyMath.BALANCE_EPSILON -> TallyEmeraldGreen
        else -> TallyCyanRefraction
    }
    val badgeLabel = when {
        net >= MoneyMath.BALANCE_EPSILON -> strings.receivableBadge
        net <= -MoneyMath.BALANCE_EPSILON -> strings.payableBadge
        else -> strings.settledBadge
    }
    val overlapRingColor = if (useDarkGlass) Color(0xFF162235) else Color(0xFFFDFEFF)

    LiquidGlassCard(
        useDarkGlass = useDarkGlass,
        accentTint = badgeColor,
        cornerRadius = 20.dp,
        onClick = onCardClick,
        testTag = "customer_card_${item.customer.id}",
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val avatarColor = Color(item.customer.avatarColorHex)
                    val customerPhoto = item.customer.photoUri?.trim().orEmpty()
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(avatarColor.copy(alpha = 0.24f))
                            .border(1.5.dp, avatarColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (customerPhoto.isNotBlank()) {
                            AsyncImage(
                                model = if (customerPhoto.startsWith("/")) File(customerPhoto) else customerPhoto,
                                contentDescription = item.customer.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Text(
                                text = item.customer.name.trim().take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = avatarColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.customer.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (pendingCount > 0) {
                                val pText = if (strings.isBn) {
                                    "${LocalizationProvider.toBengaliDigits(pendingCount.toString())} নতুন"
                                } else {
                                    "$pendingCount New"
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(TallyGoldAccent.copy(alpha = 0.22f))
                                        .border(0.8.dp, TallyGoldAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = pText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TallyGoldAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (item.customer.partyType == "SUPPLIER") {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(TallyGoldAccent.copy(alpha = 0.22f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = strings.partyTypeSupplier,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TallyGoldAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (item.customer.sharedLinkStatus != "LOCAL") {
                                val (syncPillText, syncPillColor) = when (item.customer.sharedLinkStatus) {
                                    "LINKED" -> (if (strings.isBn) "২-ওয়ে ✓" else "2-Way ✓") to TallyEmeraldGreen
                                    "PENDING_ACCEPT" -> (if (strings.isBn) "অপেক্ষমান" else "Pending") to TallyGoldAccent
                                    else -> (if (strings.isBn) "লাইভ" else "Live") to TallyCyanRefraction
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(syncPillColor.copy(alpha = 0.16f))
                                        .border(0.8.dp, syncPillColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = syncPillText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = syncPillColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = item.customer.phone.ifBlank {
                                if (strings.isBn) "নম্বর যুক্ত নেই" else "No phone"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = LocalizationProvider.formatAmount(abs(net), currency, strings.isBn),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(badgeColor.copy(alpha = 0.18f))
                            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Compact Slightly-Overlapping Quick Action Pairs (Call+SMS left, ↑+↓ right)
            AnimatedVisibility(
                visible = showQuickActions && !isSearching,
                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                    expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                    shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((-7).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(TallyEmeraldGreen.copy(alpha = 0.18f))
                                .border(1.8.dp, overlapRingColor, CircleShape)
                                .clickable(onClick = onDirectCall)
                                .testTag("call_customer_button_${item.customer.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = strings.callDirect,
                                tint = TallyEmeraldGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .zIndex(1f)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(TallyGoldAccent.copy(alpha = 0.22f))
                                .border(1.8.dp, overlapRingColor, CircleShape)
                                .clickable(onClick = onSmsReminder)
                                .testTag("sms_customer_button_${item.customer.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sms,
                                contentDescription = strings.smsReminder,
                                tint = TallyGoldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy((-7).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(TallyRubyRed.copy(alpha = 0.18f))
                                .border(1.8.dp, overlapRingColor, CircleShape)
                                .clickable(onClick = onQuickDebit)
                                .testTag("customer_quick_debit_${item.customer.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = strings.debitShort,
                                tint = TallyRubyRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .zIndex(1f)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(TallyEmeraldGreen.copy(alpha = 0.22f))
                                .border(1.8.dp, overlapRingColor, CircleShape)
                                .clickable(onClick = onQuickCredit)
                                .testTag("customer_quick_credit_${item.customer.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = strings.creditShort,
                                tint = TallyEmeraldGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleGLogoIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.22f
        val diameter = size.minDimension - stroke
        val topLeft = Offset(stroke / 2f, stroke / 2f)
        val arcSize = Size(diameter, diameter)
        val arcStroke = Stroke(width = stroke, cap = StrokeCap.Butt)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = arcStroke
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = arcStroke
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = arcStroke
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -12f,
            sweepAngle = 57f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = arcStroke
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.5f),
            end = Offset(size.width - stroke * 0.2f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Butt
        )
    }
}
