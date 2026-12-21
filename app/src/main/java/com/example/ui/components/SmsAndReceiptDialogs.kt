package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.MoneyMath
import com.example.ui.AppStrings
import com.example.ui.LocalizationProvider
import com.example.ui.theme.TallyCyanRefraction
import com.example.ui.theme.TallyEmeraldGreen
import com.example.ui.theme.TallyGoldAccent
import com.example.ui.theme.TallyRubyRed
import java.io.File

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsReminderBottomSheet(
    strings: AppStrings,
    useDarkGlass: Boolean,
    customerName: String,
    customerPhone: String,
    balanceAmount: Double,
    currencySymbol: String,
    businessName: String,
    ownerPhone: String,
    lastTransactionAmount: Double? = null,
    lastTransactionType: String? = null,
    onDismiss: () -> Unit,
    onCopiedNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isCreditMode by rememberSaveable(balanceAmount, lastTransactionType) {
        mutableStateOf(
            when {
                balanceAmount <= -MoneyMath.BALANCE_EPSILON -> true
                balanceAmount >= MoneyMath.BALANCE_EPSILON -> false
                else -> lastTransactionType == "CREDIT"
            }
        )
    }

    val templates = remember(
        customerName,
        balanceAmount,
        currencySymbol,
        businessName,
        ownerPhone,
        isCreditMode,
        lastTransactionAmount,
        lastTransactionType,
        strings.isBn,
        strings.isIndividual
    ) {
        LocalizationProvider.generateBengaliSmsTemplates(
            customerName = customerName,
            balanceAmount = balanceAmount,
            currencySymbol = currencySymbol,
            businessName = businessName,
            ownerPhone = ownerPhone,
            isCreditMode = isCreditMode,
            lastTxAmount = lastTransactionAmount,
            isBn = strings.isBn,
            lastTxType = lastTransactionType,
            isIndividual = strings.isIndividual
        )
    }
    var selectedIdx by rememberSaveable(isCreditMode) { mutableIntStateOf(0) }
    var customSmsText by rememberSaveable(selectedIdx, isCreditMode, templates) {
        mutableStateOf(templates.getOrElse(selectedIdx) { templates.first() }.second)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isCreditMode) {
                    if (strings.isIndividual) {
                        if (strings.isBn) "পেয়েছি / জমার মেসেজ" else "Received & Payment Messages"
                    } else {
                        if (strings.isBn) "জমা ও পাওনা মেসেজ" else "Payment & Credit Messages"
                    }
                } else {
                    if (strings.isIndividual) {
                        if (strings.isBn) "দিয়েছি / পাওনা মেসেজ" else "Balance Messages"
                    } else {
                        if (strings.isBn) "বকেয়া ও তাগাদা মেসেজ" else "Due & Debit Messages"
                    }
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidFilterChip(
                    label = if (strings.isIndividual) {
                        if (strings.isBn) "পাওনা / দিয়েছি" else "Lent / Due"
                    } else {
                        if (strings.isBn) "বকেয়া / তাগাদা" else "Due / Debit"
                    },
                    selected = !isCreditMode,
                    onClick = { isCreditMode = false },
                    useDarkGlass = useDarkGlass,
                    accentColor = TallyRubyRed,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "sms_mode_debit_chip"
                )
                LiquidFilterChip(
                    label = if (strings.isIndividual) {
                        if (strings.isBn) "পেয়েছি / জমা" else "Got / Paid"
                    } else {
                        if (strings.isBn) "জমা / পাওনা" else "Payment / Credit"
                    },
                    selected = isCreditMode,
                    onClick = { isCreditMode = true },
                    useDarkGlass = useDarkGlass,
                    accentColor = TallyEmeraldGreen,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "sms_mode_credit_chip"
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                templates.forEachIndexed { idx, (title, _) ->
                    LiquidFilterChip(
                        label = title,
                        selected = selectedIdx == idx,
                        onClick = {
                            selectedIdx = idx
                            customSmsText = templates[idx].second
                        },
                        useDarkGlass = useDarkGlass,
                        accentColor = if (isCreditMode) TallyEmeraldGreen else TallyGoldAccent,
                        testTag = "sms_template_chip_$idx"
                    )
                }
            }

            OutlinedTextField(
                value = customSmsText,
                onValueChange = { customSmsText = it },
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sms_template_body_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpringyLiquidButton(
                    onClick = {
                        copyToClipboard(context, "TK Pro SMS", customSmsText)
                        onCopiedNotice(
                            if (strings.isBn) "✅ মেসেজ কপি করা হয়েছে" else "✅ Message copied to clipboard"
                        )
                        onDismiss()
                    },
                    accentColor = Color(0xFF3949AB),
                    secondaryColor = Color(0xFF1A237E),
                    modifier = Modifier.weight(0.85f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    testTag = "copy_sms_button"
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (strings.isBn) "কপি" else "Copy",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                SpringyLiquidButton(
                    onClick = {
                        try {
                            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("smsto:${Uri.encode(customerPhone)}")
                                putExtra("sms_body", customSmsText)
                            }
                            context.startActivity(smsIntent)
                        } catch (_: Exception) {
                            copyToClipboard(context, "TK Pro SMS", customSmsText)
                            onCopiedNotice(
                                if (strings.isBn) "মেসেজ অ্যাপ খোলা যায়নি, টেক্সট কপি করা হয়েছে" else "Could not open SMS app; message copied to clipboard"
                            )
                        }
                        onDismiss()
                    },
                    accentColor = TallyCyanRefraction,
                    secondaryColor = Color(0xFF0077B6),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    testTag = "send_sms_intent_button"
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SMS",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                SpringyLiquidButton(
                    onClick = {
                        IntentHelpers.safeLaunchWhatsApp(
                            context = context,
                            rawPhone = customerPhone,
                            message = customSmsText,
                            chooserTitle = if (strings.isBn) "মেসেজ পাঠান" else "Send Message",
                            onUnavailable = {
                                copyToClipboard(context, "TK Pro WhatsApp", customSmsText)
                                onCopiedNotice(
                                    if (strings.isBn) "হোয়াটসঅ্যাপ পাওয়া যায়নি, মেসেজ কপি করা হয়েছে" else "WhatsApp unavailable; message copied to clipboard"
                                )
                            }
                        )
                        onDismiss()
                    },
                    accentColor = Color(0xFF25D366),
                    secondaryColor = Color(0xFF128C7E),
                    modifier = Modifier.weight(1.25f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    testTag = "send_whatsapp_message_button"
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "WhatsApp",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun ReceiptViewerDialog(
    receiptPath: String,
    strings: AppStrings,
    useDarkGlass: Boolean = false,
    onDismiss: () -> Unit
) {
    var hasLoadError by remember(receiptPath) { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            useDarkGlass = useDarkGlass,
            accentTint = TallyCyanRefraction,
            cornerRadius = 24.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.viewReceiptTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.closeButton,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (hasLoadError) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BrokenImage,
                                contentDescription = null,
                                tint = TallyRubyRed,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = if (strings.isBn) "রশিদের ছবি পাওয়া যায়নি বা মুছে ফেলা হয়েছে" else "Receipt image not found or unreadable",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    AsyncImage(
                        model = if (receiptPath.startsWith("/")) File(receiptPath) else Uri.parse(receiptPath),
                        contentDescription = strings.viewReceiptTitle,
                        contentScale = ContentScale.Fit,
                        onError = { hasLoadError = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }

                SpringyLiquidButton(
                    onClick = onDismiss,
                    accentColor = TallyCyanRefraction,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "close_receipt_dialog_button"
                ) {
                    Text(strings.closeButton, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
