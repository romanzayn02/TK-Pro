package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.CustomerWithBalance
import com.example.data.MoneyMath
import com.example.data.PartySyncService
import com.example.data.TransactionEntity
import com.example.data.TransactionWithCustomer
import com.example.ui.AppStrings
import com.example.ui.LocalizationProvider
import com.example.ui.components.AnimatedBalanceText
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.IntentHelpers
import com.example.ui.components.IntentHelpers.safeLaunch
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.SpringyLiquidButton
import com.example.ui.theme.TallyCyanRefraction
import com.example.ui.theme.TallyEmeraldGreen
import com.example.ui.theme.TallyGoldAccent
import com.example.ui.theme.TallyRubyRed
import java.io.File
import kotlin.math.abs

internal fun buildSingleTransactionShareText(
    transaction: TransactionEntity,
    customerName: String?,
    balanceAfterTransaction: Double?,
    currency: String,
    isBn: Boolean,
    businessName: String = "",
    ownerPhone: String = "",
    liveStatementUrl: String? = null
): String {
    val isDebit = MoneyMath.normalizeTxType(transaction.type) == "DEBIT"
    val amountFormatted = LocalizationProvider.formatAmount(transaction.amount, currency, isBn)
    val dateFormatted = LocalizationProvider.formatTimestamp(transaction.timestamp, isBn)
    val methodLabel = LocalizationProvider.paymentMethodLabel(transaction.paymentMethod, isBn)
    val cleanSender = businessName.trim()
    val cleanPhone = ownerPhone.trim()
    val cleanUrl = liveStatementUrl?.trim().orEmpty()

    return buildString {
        if (isBn) {
            if (cleanSender.isNotEmpty()) {
                append("🧾 *$cleanSender — লেনদেন রশিদ*\n")
            } else {
                append("🧾 *লেনদেন রশিদ*\n")
            }
            append("────────────────────\n")
            if (!customerName.isNullOrBlank()) {
                append("গ্রাহক: *$customerName*\n")
            }
            if (isDebit) {
                append("ধরন: *বাকি যুক্ত* (+ $amountFormatted)\n")
            } else {
                append("ধরন: *জমা / পরিশোধ গৃহীত* ($amountFormatted)\n")
            }
            append("তারিখ ও সময়: $dateFormatted\n")
            if (methodLabel.isNotBlank()) {
                append("মাধ্যম: $methodLabel\n")
            }
            if (transaction.category.isNotBlank()) {
                append("খাত: ${transaction.category}\n")
            }
            if (transaction.note.isNotBlank()) {
                append("বিবরণ: ${transaction.note}\n")
            }
            if (balanceAfterTransaction != null) {
                val balFormatted = LocalizationProvider.formatAmount(abs(balanceAfterTransaction), currency, true)
                append("────────────────────\n")
                when {
                    balanceAfterTransaction >= MoneyMath.BALANCE_EPSILON ->
                        append("এই লেনদেনের পর মোট বকেয়া: *$balFormatted*\n")
                    balanceAfterTransaction <= -MoneyMath.BALANCE_EPSILON ->
                        append("এই লেনদেনের পর অগ্রিম জমা: *$balFormatted*\n")
                    else ->
                        append("এই লেনদেনের পর হিসাব পরিশোধিত (*$currency ০*)\n")
                }
            }
            if (cleanUrl.isNotEmpty()) {
                append("লাইভ হিসাব: $cleanUrl\n")
            }
            if (cleanPhone.isNotEmpty()) {
                append("যোগাযোগ: ${LocalizationProvider.toBengaliDigits(cleanPhone)}")
            }
        } else {
            if (cleanSender.isNotEmpty()) {
                append("🧾 *$cleanSender — Transaction Receipt*\n")
            } else {
                append("🧾 *Transaction Receipt*\n")
            }
            append("────────────────────\n")
            if (!customerName.isNullOrBlank()) {
                append("Party: *$customerName*\n")
            }
            if (isDebit) {
                append("Entry: *Due Added* ($amountFormatted)\n")
            } else {
                append("Entry: *Payment Received* ($amountFormatted)\n")
            }
            append("Date & Time: $dateFormatted\n")
            if (methodLabel.isNotBlank()) {
                append("Method: $methodLabel\n")
            }
            if (transaction.category.isNotBlank()) {
                append("Category: ${transaction.category}\n")
            }
            if (transaction.note.isNotBlank()) {
                append("Note: ${transaction.note}\n")
            }
            if (balanceAfterTransaction != null) {
                val balFormatted = LocalizationProvider.formatAmount(abs(balanceAfterTransaction), currency, false)
                append("────────────────────\n")
                when {
                    balanceAfterTransaction >= MoneyMath.BALANCE_EPSILON ->
                        append("Total due after entry: *$balFormatted*\n")
                    balanceAfterTransaction <= -MoneyMath.BALANCE_EPSILON ->
                        append("Advance credit after entry: *$balFormatted*\n")
                    else ->
                        append("Account settled after entry (*$currency 0*)\n")
                }
            }
            if (cleanUrl.isNotEmpty()) {
                append("Live statement: $cleanUrl\n")
            }
            if (cleanPhone.isNotEmpty()) {
                append("Contact: $cleanPhone")
            }
        }
    }.trimEnd()
}

internal fun buildCustomerLedgerStatementText(
    customerDetail: CustomerWithBalance,
    transactions: List<TransactionEntity>,
    currency: String,
    isBn: Boolean,
    businessName: String = "",
    ownerPhone: String = "",
    liveStatementUrl: String? = null
): String {
    val customer = customerDetail.customer
    val net = customerDetail.netBalance
    val cleanSender = businessName.trim()
    val cleanPhone = ownerPhone.trim()
    val cleanUrl = liveStatementUrl?.trim().orEmpty()

    return buildString {
        if (isBn) {
            if (cleanSender.isNotEmpty()) {
                append("📊 *$cleanSender — হিসাবের বিবরণী*\n")
            } else {
                append("📊 *হিসাবের বিবরণী*\n")
            }
            append("────────────────────\n")
            append("নাম: *${customer.name}*\n")
            append("মোট বাকি: ${LocalizationProvider.formatAmount(customerDetail.totalDebit, currency, true)}\n")
            append("মোট জমা: ${LocalizationProvider.formatAmount(customerDetail.totalCredit, currency, true)}\n")
            val netFormatted = LocalizationProvider.formatAmount(abs(net), currency, true)
            when {
                net >= MoneyMath.BALANCE_EPSILON -> append("বর্তমান মোট বকেয়া: *$netFormatted*\n")
                net <= -MoneyMath.BALANCE_EPSILON -> append("বর্তমান অগ্রিম জমা: *$netFormatted*\n")
                else -> append("বর্তমান অবস্থা: *সম্পূর্ণ পরিশোধিত ($currency ০)*\n")
            }
            if (transactions.isNotEmpty()) {
                append("────────────────────\n")
                append("*সাম্প্রতিক লেনদেন:*\n")
                transactions.take(15).forEach { tx ->
                    val txWord = if (MoneyMath.normalizeTxType(tx.type) == "DEBIT") "বাকি" else "জমা"
                    val tAmt = LocalizationProvider.formatAmount(tx.amount, currency, true)
                    val tDate = LocalizationProvider.formatTimestamp(tx.timestamp, true)
                    val catTag = if (tx.category.isNotBlank()) " (${tx.category})" else ""
                    append("• $tDate — $txWord: $tAmt$catTag")
                    if (tx.note.isNotBlank()) append(" — ${tx.note}")
                    append("\n")
                }
            }
            if (cleanUrl.isNotEmpty()) {
                append("────────────────────\n")
                append("লাইভ হিসাব দেখুন: $cleanUrl\n")
            }
            if (cleanPhone.isNotEmpty()) {
                append("যোগাযোগ: ${LocalizationProvider.toBengaliDigits(cleanPhone)}")
            }
        } else {
            if (cleanSender.isNotEmpty()) {
                append("📊 *$cleanSender — Account Statement*\n")
            } else {
                append("📊 *Account Statement*\n")
            }
            append("────────────────────\n")
            append("Party: *${customer.name}*\n")
            append("Total Due Added: ${LocalizationProvider.formatAmount(customerDetail.totalDebit, currency, false)}\n")
            append("Total Paid / Received: ${LocalizationProvider.formatAmount(customerDetail.totalCredit, currency, false)}\n")
            val netFormatted = LocalizationProvider.formatAmount(abs(net), currency, false)
            when {
                net >= MoneyMath.BALANCE_EPSILON -> append("Current Total Due: *$netFormatted*\n")
                net <= -MoneyMath.BALANCE_EPSILON -> append("Current Advance Credit: *$netFormatted*\n")
                else -> append("Current Status: *Settled ($currency 0)*\n")
            }
            if (transactions.isNotEmpty()) {
                append("────────────────────\n")
                append("*Recent Transactions:*\n")
                transactions.take(15).forEach { tx ->
                    val txWord = if (MoneyMath.normalizeTxType(tx.type) == "DEBIT") "Due" else "Paid"
                    val tAmt = LocalizationProvider.formatAmount(tx.amount, currency, false)
                    val tDate = LocalizationProvider.formatTimestamp(tx.timestamp, false)
                    val catTag = if (tx.category.isNotBlank()) " (${tx.category})" else ""
                    append("• $tDate — $txWord: $tAmt$catTag")
                    if (tx.note.isNotBlank()) append(" — ${tx.note}")
                    append("\n")
                }
            }
            if (cleanUrl.isNotEmpty()) {
                append("────────────────────\n")
                append("Live statement: $cleanUrl\n")
            }
            if (cleanPhone.isNotEmpty()) {
                append("Contact: $cleanPhone")
            }
        }
    }.trimEnd()
}

private fun shareSingleTransaction(
    context: android.content.Context,
    transaction: TransactionEntity,
    customerName: String?,
    customerPhone: String?,
    balanceAfterTransaction: Double?,
    currency: String,
    strings: AppStrings,
    businessName: String,
    ownerPhone: String,
    liveStatementUrl: String? = null,
    onUnavailable: () -> Unit
) {
    val shareText = buildSingleTransactionShareText(
        transaction = transaction,
        customerName = customerName,
        balanceAfterTransaction = balanceAfterTransaction,
        currency = currency,
        isBn = strings.isBn,
        businessName = businessName,
        ownerPhone = ownerPhone,
        liveStatementUrl = liveStatementUrl
    )

    IntentHelpers.safeLaunchWhatsApp(
        context = context,
        rawPhone = customerPhone.orEmpty(),
        message = shareText,
        chooserTitle = if (strings.isBn) "লেনদেন শেয়ার করুন" else "Share Transaction",
        onUnavailable = onUnavailable
    )
}

private fun shareCustomerLedgerStatement(
    context: android.content.Context,
    customerDetail: CustomerWithBalance,
    transactions: List<TransactionEntity>,
    currency: String,
    strings: AppStrings,
    businessName: String,
    ownerPhone: String,
    liveStatementUrl: String? = null,
    onUnavailable: () -> Unit
) {
    val statementText = buildCustomerLedgerStatementText(
        customerDetail = customerDetail,
        transactions = transactions,
        currency = currency,
        isBn = strings.isBn,
        businessName = businessName,
        ownerPhone = ownerPhone,
        liveStatementUrl = liveStatementUrl
    )

    IntentHelpers.safeLaunchWhatsApp(
        context = context,
        rawPhone = customerDetail.customer.phone,
        message = statementText,
        chooserTitle = if (strings.isBn) "হিসাব বিবরণী শেয়ার করুন" else "Share Ledger Statement",
        onUnavailable = onUnavailable
    )
}

@Composable
private fun DeleteTransactionConfirmDialog(
    transaction: TransactionEntity,
    strings: AppStrings,
    currency: String,
    useDarkGlass: Boolean,
    confirmTestTag: String,
    cancelTestTag: String,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val txTypeName = if (MoneyMath.normalizeTxType(transaction.type) == "DEBIT") strings.debitShort else strings.creditShort
    val txAmountStr = LocalizationProvider.formatAmount(transaction.amount, currency, strings.isBn)
    val deleteTxTitle = if (strings.isBn) "লেনদেন মুছে ফেলবেন?" else "Delete Transaction?"
    val deleteTxMsg = if (strings.isBn) {
        "$txTypeName ($txAmountStr)-এর এই এন্ট্রিটি স্থায়ীভাবে মুছে ফেলতে চান? এটি অ্যাকাউন্টের মোট ব্যালেন্সে প্রভাব ফেলবে।"
    } else {
        "Permanently delete this $txTypeName entry of $txAmountStr? This will adjust the account balance."
    }

    ConfirmActionDialog(
        title = deleteTxTitle,
        message = deleteTxMsg,
        confirmLabel = if (strings.isBn) "হ্যাঁ, মুছুন" else "Delete",
        cancelLabel = strings.cancelButton,
        accentColor = TallyRubyRed,
        useDarkGlass = useDarkGlass,
        onConfirm = onConfirmDelete,
        onDismiss = onDismiss,
        confirmTestTag = confirmTestTag,
        cancelTestTag = cancelTestTag
    )
}

@Composable
fun CustomerDetailScreen(
    customerDetail: CustomerWithBalance,
    transactions: List<TransactionEntity>,
    strings: AppStrings,
    currency: String,
    useDarkGlass: Boolean,
    businessName: String = "",
    ownerPhone: String = "",
    onBack: () -> Unit,
    onAddDebit: () -> Unit,
    onAddCredit: () -> Unit,
    onOpenSmsReminder: () -> Unit,
    onViewReceipt: (String) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onDeleteCustomer: () -> Unit,
    onUpdateCustomerPhoto: (Uri?) -> Unit = {},
    onOpenPartySync: () -> Unit = {},
    onConfirmTransaction: ((Long, Boolean) -> Unit)? = null,
    onSuppressAutoLock: () -> Unit = {},
    onErrorMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val customer = customerDetail.customer
    val net = customerDetail.netBalance
    val statusAccent = when {
        net >= MoneyMath.BALANCE_EPSILON -> TallyRubyRed
        net <= -MoneyMath.BALANCE_EPSILON -> TallyEmeraldGreen
        else -> TallyCyanRefraction
    }

    val customerPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onUpdateCustomerPhoto(uri)
        }
    }

    var showDeleteCustomerConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }

    val pendingDeleteTransaction = remember(pendingDeleteTransactionId, transactions) {
        pendingDeleteTransactionId?.let { id -> transactions.firstOrNull { it.id == id } }
    }

    val runningBalancesMap = remember(transactions) {
        val chronologicalList = transactions.sortedWith(compareBy<TransactionEntity> { it.timestamp }.thenBy { it.id })
        var currentRunning = 0.0
        val map = mutableMapOf<Long, Double>()
        for (t in chronologicalList) {
            val normalizedType = MoneyMath.normalizeTxType(t.type)
            if (normalizedType == "DEBIT") {
                currentRunning = MoneyMath.addExact(currentRunning, t.amount)
            } else if (normalizedType == "CREDIT") {
                currentRunning = MoneyMath.subtractExact(currentRunning, t.amount)
            }
            map[t.id] = currentRunning
        }
        map
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("customer_detail_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "customer_header_card") {
                LiquidGlassCard(
                    useDarkGlass = useDarkGlass,
                    accentTint = statusAccent,
                    cornerRadius = 26.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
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
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                        .testTag("back_from_customer_detail_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = if (strings.isBn) "পেছনে যান" else "Back",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                val avatarColor = Color(customer.avatarColorHex)
                                val customerPhoto = customer.photoUri?.trim().orEmpty()
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clickable {
                                            customerPhotoPickerLauncher.safeLaunch(
                                                input = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                onBeforeLaunch = onSuppressAutoLock,
                                                onUnavailable = {
                                                    onErrorMessage(
                                                        if (strings.isBn) "গ্যালারি অ্যাপ পাওয়া যায়নি" else "Gallery picker unavailable"
                                                    )
                                                }
                                            )
                                        }
                                        .testTag("customer_detail_avatar_picker"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(avatarColor.copy(alpha = 0.24f))
                                            .border(1.5.dp, avatarColor, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (customerPhoto.isNotBlank()) {
                                            AsyncImage(
                                                model = if (customerPhoto.startsWith("/")) File(customerPhoto) else customerPhoto,
                                                contentDescription = customer.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Text(
                                                text = customer.name.trim().take(1).uppercase(),
                                                style = MaterialTheme.typography.titleLarge,
                                                color = avatarColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(TallyCyanRefraction)
                                            .border(1.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddAPhoto,
                                            contentDescription = if (strings.isBn) "ছবি পরিবর্তন" else "Change Photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f, fill = false)) {
                                    Text(
                                        text = customer.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(customer.phone.ifBlank { "---" })
                                            if (customer.address.isNotBlank()) {
                                                append(" • ")
                                                append(customer.address)
                                            }
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (customer.sharedLinkStatus != "LOCAL") {
                                        val linkBadgeText = when (customer.sharedLinkStatus) {
                                            "LINKED" -> if (strings.isBn) "✓ ২-ওয়ে সিঙ্ক যুক্ত" else "✓ 2-Way Synced"
                                            "PENDING_ACCEPT" -> if (strings.isBn) "রিকোয়েস্ট পাঠানো" else "Request Sent"
                                            else -> if (strings.isBn) "লাইভ ওয়েব লিংক চালু" else "Live Web Link"
                                        }
                                        val linkBadgeColor = when (customer.sharedLinkStatus) {
                                            "LINKED" -> TallyEmeraldGreen
                                            "PENDING_ACCEPT" -> TallyGoldAccent
                                            else -> TallyCyanRefraction
                                        }
                                        Text(
                                            text = linkBadgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = linkBadgeColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        val liveUrl = customer.sharedViewToken?.takeIf { it.isNotBlank() }?.let {
                                            PartySyncService.buildStatementUrl(it)
                                        }
                                        shareCustomerLedgerStatement(
                                            context = context,
                                            customerDetail = customerDetail,
                                            transactions = transactions,
                                            currency = currency,
                                            strings = strings,
                                            businessName = businessName,
                                            ownerPhone = ownerPhone,
                                            liveStatementUrl = liveUrl,
                                            onUnavailable = {
                                                onErrorMessage(
                                                    if (strings.isBn) "শেয়ার অ্যাপ পাওয়া যায়নি" else "No sharing app available"
                                                )
                                            }
                                        )
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(TallyCyanRefraction.copy(alpha = 0.18f))
                                        .border(1.dp, TallyCyanRefraction.copy(alpha = 0.5f), CircleShape)
                                        .testTag("detail_share_ledger_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = if (strings.isBn) "হিসাব শেয়ার" else "Share Statement",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { showDeleteCustomerConfirm = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(TallyRubyRed.copy(alpha = 0.16f))
                                        .testTag("delete_customer_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = strings.deleteButton,
                                        tint = TallyRubyRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MiniStatBox(
                                label = strings.debitShort,
                                amount = customerDetail.totalDebit,
                                currency = currency,
                                isBn = strings.isBn,
                                color = TallyRubyRed,
                                modifier = Modifier.weight(1f)
                            )
                            MiniStatBox(
                                label = strings.creditShort,
                                amount = customerDetail.totalCredit,
                                currency = currency,
                                isBn = strings.isBn,
                                color = TallyEmeraldGreen,
                                modifier = Modifier.weight(1f)
                            )
                            MiniStatBox(
                                label = when {
                                    net >= MoneyMath.BALANCE_EPSILON -> strings.receivableBadge
                                    net <= -MoneyMath.BALANCE_EPSILON -> strings.payableBadge
                                    else -> strings.settledBadge
                                },
                                amount = abs(net),
                                currency = currency,
                                isBn = strings.isBn,
                                color = statusAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val hasPhone = customer.phone.isNotBlank()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpringyLiquidButton(
                                onClick = {
                                    IntentHelpers.safeLaunchDialer(
                                        context = context,
                                        rawPhone = customer.phone,
                                        onUnavailable = {
                                            onErrorMessage(
                                                if (strings.isBn) "⚠️ ফোন নম্বর নেই বা ডায়ালার অ্যাপ পাওয়া যায়নি"
                                                else "⚠️ No phone number or dialer unavailable"
                                            )
                                        }
                                    )
                                },
                                accentColor = if (hasPhone) TallyEmeraldGreen else MaterialTheme.colorScheme.surfaceVariant,
                                secondaryColor = if (hasPhone) Color(0xFF059669) else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                testTag = "detail_direct_dial_button"
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Call,
                                    contentDescription = strings.callDirect,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.callDirect,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            SpringyLiquidButton(
                                onClick = onOpenSmsReminder,
                                accentColor = TallyGoldAccent,
                                secondaryColor = Color(0xFFE65100),
                                modifier = Modifier.weight(1.2f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                testTag = "detail_sms_reminder_button"
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sms,
                                    contentDescription = strings.smsReminder,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.smsReminder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        SpringyLiquidButton(
                            onClick = onOpenPartySync,
                            accentColor = if (customer.sharedLinkStatus == "LINKED") TallyEmeraldGreen else TallyCyanRefraction,
                            secondaryColor = if (customer.sharedLinkStatus == "LINKED") Color(0xFF059669) else Color(0xFF0077B6),
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            testTag = "detail_party_sync_button"
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (customer.sharedLinkStatus) {
                                    "LINKED" -> if (strings.isBn) "২-ওয়ে সিঙ্ক ও লাইভ লিংক (যুক্ত)" else "Live Link & 2-Way Sync (Linked)"
                                    else -> if (strings.isBn) "লাইভ লিংক শেয়ার / ২-ওয়ে সিঙ্ক" else "Live Link / 2-Way Sync"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (transactions.isEmpty()) {
                item(key = "empty_customer_txs") {
                    LiquidGlassCard(
                        useDarkGlass = useDarkGlass,
                        accentTint = TallyCyanRefraction,
                        cornerRadius = 20.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = strings.noTransactionsEmptyTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.noTransactionsEmptyDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = transactions,
                    key = { it.id }
                ) { tx ->
                    val balanceAfter = runningBalancesMap[tx.id]
                    TransactionItemGlassCard(
                        transaction = tx,
                        customerName = customer.name,
                        customerPhone = customer.phone,
                        showCustomerNameTitle = false,
                        balanceAfterTransaction = balanceAfter,
                        strings = strings,
                        currency = currency,
                        useDarkGlass = useDarkGlass,
                        businessName = businessName,
                        ownerPhone = ownerPhone,
                        onViewReceipt = onViewReceipt,
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { pendingDeleteTransactionId = tx.id },
                        onConfirmTransaction = onConfirmTransaction?.let { handler ->
                            { confirm -> handler(tx.id, confirm) }
                        },
                        liveStatementUrl = customer.sharedViewToken?.takeIf { it.isNotBlank() }?.let {
                            PartySyncService.buildStatementUrl(it)
                        },
                        onShareError = onErrorMessage,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }

        LiquidGlassCard(
            useDarkGlass = useDarkGlass,
            accentTint = TallyCyanRefraction,
            cornerRadius = 24.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpringyLiquidButton(
                    onClick = onAddDebit,
                    accentColor = TallyRubyRed,
                    secondaryColor = Color(0xFFB71C1C),
                    modifier = Modifier.weight(1f),
                    testTag = "detail_add_debit_button"
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.debitTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                SpringyLiquidButton(
                    onClick = onAddCredit,
                    accentColor = TallyEmeraldGreen,
                    secondaryColor = Color(0xFF059669),
                    modifier = Modifier.weight(1f),
                    testTag = "detail_add_credit_button"
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.creditTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showDeleteCustomerConfirm) {
        val deleteCustomerTitle = if (strings.isBn) {
            if (strings.isIndividual) "হিসাব মুছে ফেলবেন?" else "কাস্টমার মুছে ফেলবেন?"
        } else {
            if (strings.isIndividual) "Delete Person / Account?" else "Delete Customer?"
        }
        val deleteCustomerMsg = if (strings.isBn) {
            "\"${customer.name}\"-এর প্রোফাইল এবং এর সাথে যুক্ত সকল লেনদেন স্থায়ীভাবে মুছে যাবে। আপনি কি নিশ্চিত?"
        } else {
            "All transaction history and details for \"${customer.name}\" will be permanently deleted. Are you sure?"
        }

        ConfirmActionDialog(
            title = deleteCustomerTitle,
            message = deleteCustomerMsg,
            confirmLabel = if (strings.isBn) "হ্যাঁ, মুছে ফেলুন" else "Delete",
            cancelLabel = strings.cancelButton,
            accentColor = TallyRubyRed,
            useDarkGlass = useDarkGlass,
            onConfirm = onDeleteCustomer,
            onDismiss = { showDeleteCustomerConfirm = false },
            confirmTestTag = "confirm_delete_customer_button",
            cancelTestTag = "cancel_delete_customer_button"
        )
    }

    pendingDeleteTransaction?.let { txToDelete ->
        DeleteTransactionConfirmDialog(
            transaction = txToDelete,
            strings = strings,
            currency = currency,
            useDarkGlass = useDarkGlass,
            confirmTestTag = "confirm_delete_transaction_button",
            cancelTestTag = "cancel_delete_transaction_button",
            onConfirmDelete = {
                onDeleteTransaction(txToDelete.id)
                pendingDeleteTransactionId = null
            },
            onDismiss = { pendingDeleteTransactionId = null }
        )
    }
}

@Composable
private fun MiniStatBox(
    label: String,
    amount: Double,
    currency: String,
    isBn: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        AnimatedBalanceText(
            amount = amount,
            currencySymbol = currency,
            useBengaliDigits = isBn,
            style = MaterialTheme.typography.titleMedium,
            color = color
        )
    }
}

@Composable
fun TransactionHistoryScreen(
    transactionsWithCustomer: List<TransactionWithCustomer>,
    strings: AppStrings,
    currency: String,
    useDarkGlass: Boolean,
    businessName: String = "",
    ownerPhone: String = "",
    onViewReceipt: (String) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onOpenCustomerDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDeleteTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }
    val pendingDeleteTransaction = remember(pendingDeleteTransactionId, transactionsWithCustomer) {
        pendingDeleteTransactionId?.let { id ->
            transactionsWithCustomer.firstOrNull { it.transaction.id == id }?.transaction
        }
    }

    val runningBalancesMap = remember(transactionsWithCustomer) {
        val byCustomer = transactionsWithCustomer.groupBy { it.transaction.customerId }
        val map = mutableMapOf<Long, Double>()
        for ((_, list) in byCustomer) {
            val chronological = list.map { it.transaction }
                .sortedWith(compareBy<TransactionEntity> { it.timestamp }.thenBy { it.id })
            var currentRunning = 0.0
            for (t in chronological) {
                val normalizedType = MoneyMath.normalizeTxType(t.type)
                if (normalizedType == "DEBIT") {
                    currentRunning = MoneyMath.addExact(currentRunning, t.amount)
                } else if (normalizedType == "CREDIT") {
                    currentRunning = MoneyMath.subtractExact(currentRunning, t.amount)
                }
                map[t.id] = currentRunning
            }
        }
        map
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("transaction_history_lazy_column"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 140.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "history_header") {
            Text(
                text = strings.tabHistory,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        if (transactionsWithCustomer.isEmpty()) {
            item(key = "empty_all_txs") {
                LiquidGlassCard(
                    useDarkGlass = useDarkGlass,
                    accentTint = TallyCyanRefraction,
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = strings.noTransactionsEmptyTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.noTransactionsEmptyDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = transactionsWithCustomer,
                key = { it.transaction.id }
            ) { item ->
                val balanceAfter = runningBalancesMap[item.transaction.id]
                TransactionItemGlassCard(
                    transaction = item.transaction,
                    customerName = item.customerName,
                    customerPhone = item.customerPhone,
                    balanceAfterTransaction = balanceAfter,
                    strings = strings,
                    currency = currency,
                    useDarkGlass = useDarkGlass,
                    businessName = businessName,
                    ownerPhone = ownerPhone,
                    onViewReceipt = onViewReceipt,
                    onEdit = { onEditTransaction(item.transaction) },
                    onDelete = { pendingDeleteTransactionId = item.transaction.id },
                    onCardClick = { onOpenCustomerDetail(item.transaction.customerId) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }

    pendingDeleteTransaction?.let { txToDelete ->
        DeleteTransactionConfirmDialog(
            transaction = txToDelete,
            strings = strings,
            currency = currency,
            useDarkGlass = useDarkGlass,
            confirmTestTag = "confirm_delete_history_transaction_button",
            cancelTestTag = "cancel_delete_history_transaction_button",
            onConfirmDelete = {
                onDeleteTransaction(txToDelete.id)
                pendingDeleteTransactionId = null
            },
            onDismiss = { pendingDeleteTransactionId = null }
        )
    }
}

@Composable
fun TransactionItemGlassCard(
    transaction: TransactionEntity,
    customerName: String?,
    customerPhone: String? = null,
    showCustomerNameTitle: Boolean = true,
    balanceAfterTransaction: Double? = null,
    strings: AppStrings,
    currency: String,
    useDarkGlass: Boolean,
    businessName: String = "",
    ownerPhone: String = "",
    onViewReceipt: (String) -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: () -> Unit,
    onConfirmTransaction: ((Boolean) -> Unit)? = null,
    onCardClick: (() -> Unit)? = null,
    onShareError: (String) -> Unit = {},
    liveStatementUrl: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDebit = MoneyMath.normalizeTxType(transaction.type) == "DEBIT"
    val accent = if (isDebit) TallyRubyRed else TallyEmeraldGreen
    val typeBadgeText = if (isDebit) strings.debitTitle else strings.creditTitle

    val formattedTime = remember(transaction.timestamp, strings.isBn) {
        LocalizationProvider.formatTimestamp(transaction.timestamp, strings.isBn)
    }
    val formattedAmount = remember(transaction.amount, currency, strings.isBn) {
        LocalizationProvider.formatAmount(transaction.amount, currency, strings.isBn)
    }
    val txMethodLabel = remember(transaction.paymentMethod, strings.isBn) {
        LocalizationProvider.paymentMethodLabel(transaction.paymentMethod, strings.isBn)
    }

    LiquidGlassCard(
        useDarkGlass = useDarkGlass,
        accentTint = accent,
        cornerRadius = 20.dp,
        onClick = onCardClick,
        testTag = "transaction_card_${transaction.id}",
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.22f))
                            .border(1.dp, accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isDebit) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        if (customerName != null && showCustomerNameTitle) {
                            Text(
                                text = customerName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = typeBadgeText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formattedAmount,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (txMethodLabel.isNotBlank()) {
                        Text(
                            text = txMethodLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (balanceAfterTransaction != null) {
                val balColor = when {
                    balanceAfterTransaction >= MoneyMath.BALANCE_EPSILON -> TallyRubyRed
                    balanceAfterTransaction <= -MoneyMath.BALANCE_EPSILON -> TallyEmeraldGreen
                    else -> TallyCyanRefraction
                }
                val balLabel = when {
                    balanceAfterTransaction >= MoneyMath.BALANCE_EPSILON -> strings.receivableBadge
                    balanceAfterTransaction <= -MoneyMath.BALANCE_EPSILON -> strings.payableBadge
                    else -> strings.settledBadge
                }
                val formattedBalAfter = remember(balanceAfterTransaction, currency, strings.isBn) {
                    LocalizationProvider.formatAmount(abs(balanceAfterTransaction), currency, strings.isBn)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (useDarkGlass) Color(0xFF16253B) else Color(0xFFF1F5F9))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.balanceAfterTxLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formattedBalAfter,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = balColor
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(balColor.copy(alpha = 0.18f))
                                .border(1.dp, balColor.copy(alpha = 0.5f), RoundedCornerShape(50))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = balLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = balColor
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (transaction.category.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (useDarkGlass) Color(0xFF334155) else Color(0xFFE2E8F0))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = transaction.category,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!transaction.receiptUri.isNullOrBlank()) {
                        IconButton(
                            onClick = { onViewReceipt(transaction.receiptUri) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(TallyEmeraldGreen.copy(alpha = 0.2f))
                                .border(1.dp, TallyEmeraldGreen.copy(alpha = 0.6f), CircleShape)
                                .testTag("view_receipt_badge_${transaction.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Receipt,
                                contentDescription = strings.receiptAttachedBadge,
                                tint = TallyEmeraldGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            shareSingleTransaction(
                                context = context,
                                transaction = transaction,
                                customerName = customerName,
                                customerPhone = customerPhone,
                                balanceAfterTransaction = balanceAfterTransaction,
                                currency = currency,
                                strings = strings,
                                businessName = businessName,
                                ownerPhone = ownerPhone,
                                liveStatementUrl = liveStatementUrl,
                                onUnavailable = {
                                    onShareError(
                                        if (strings.isBn) "শেয়ার অ্যাপ পাওয়া যায়নি" else "No sharing app available"
                                    )
                                }
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("share_transaction_button_${transaction.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = if (strings.isBn) "হোয়াটসঅ্যাপে শেয়ার করুন" else "Share on WhatsApp",
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (onEdit != null) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("edit_transaction_button_${transaction.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = if (strings.isBn) "এডিট করুন" else "Edit",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_transaction_button_${transaction.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = strings.deleteButton,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (transaction.note.isNotBlank()) {
                Text(
                    text = transaction.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                )
            }

            if (transaction.syncStatus != "LOCAL") {
                val (badgeLabel, badgeColor) = when (transaction.syncStatus) {
                    "CONFIRMED" -> (if (strings.isBn) "✓ দুই পক্ষ কনফার্ম করেছে" else "✓ Confirmed") to TallyEmeraldGreen
                    "DISPUTED" -> (if (strings.isBn) "! আপত্তি জানানো হয়েছে" else "! Disputed") to TallyRubyRed
                    else -> (if (strings.isBn) "অপেক্ষমান কনফার্মেশন" else "Pending Confirmation") to TallyGoldAccent
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(badgeColor.copy(alpha = 0.14f))
                            .border(0.8.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (transaction.syncStatus == "PENDING" && transaction.addedByRemote && onConfirmTransaction != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpringyLiquidButton(
                                onClick = { onConfirmTransaction(true) },
                                accentColor = TallyEmeraldGreen,
                                secondaryColor = Color(0xFF059669),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (strings.isBn) "কনফার্ম" else "Confirm",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            SpringyLiquidButton(
                                onClick = { onConfirmTransaction(false) },
                                accentColor = TallyRubyRed,
                                secondaryColor = Color(0xFFB71C1C),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (strings.isBn) "আপত্তি" else "Dispute",
                                    style = MaterialTheme.typography.labelMedium,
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
}
