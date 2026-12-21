package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.CustomerWithBalance
import com.example.data.LedgerRepository
import com.example.data.MoneyMath
import com.example.data.TransactionEntity
import com.example.ui.AppStrings
import com.example.ui.LedgerViewModel
import com.example.ui.LocalizationProvider
import com.example.ui.components.IntentHelpers.safeLaunch
import com.example.ui.theme.TallyCyanRefraction
import com.example.ui.theme.TallyEmeraldGreen
import com.example.ui.theme.TallyGoldAccent
import com.example.ui.theme.TallyRubyRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionBottomSheet(
    strings: AppStrings,
    useDarkGlass: Boolean,
    currencySymbol: String,
    customers: List<CustomerWithBalance>,
    preselectedCustomerId: Long?,
    initialType: String = "DEBIT",
    categories: List<String>,
    paymentMethods: List<String> = LedgerRepository.DEFAULT_PAYMENT_METHODS,
    viewModel: LedgerViewModel,
    editingTransaction: TransactionEntity? = null,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedCustomerId by rememberSaveable(editingTransaction?.id, preselectedCustomerId) {
        mutableStateOf(
            editingTransaction?.customerId
                ?: preselectedCustomerId
                ?: customers.firstOrNull()?.customer?.id
        )
    }

    LaunchedEffect(customers, editingTransaction?.id, preselectedCustomerId) {
        if (selectedCustomerId == null && editingTransaction == null && preselectedCustomerId == null) {
            selectedCustomerId = customers.firstOrNull()?.customer?.id
        }
    }

    var txType by rememberSaveable(editingTransaction?.id, initialType) {
        mutableStateOf(editingTransaction?.type ?: initialType)
    }
    var amountText by rememberSaveable(editingTransaction?.id) {
        mutableStateOf(
            editingTransaction?.amount?.let { MoneyMath.formatPlainAmountInput(it) } ?: ""
        )
    }
    val mergedCategories = remember(categories, strings.isBn, strings.isIndividual) {
        LocalizationProvider.mergeCategories(categories, strings.isBn, strings.isIndividual)
    }

    var selectedCategory by rememberSaveable(editingTransaction?.id) {
        mutableStateOf(
            editingTransaction?.category?.let { raw ->
                if (raw.isBlank()) "" else LocalizationProvider.localizeCategory(raw, strings.isBn)
            } ?: ""
        )
    }
    var paymentMethod by rememberSaveable(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.paymentMethod ?: "")
    }
    var note by rememberSaveable(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.note ?: "")
    }
    var timestamp by rememberSaveable(editingTransaction?.id) {
        mutableLongStateOf(editingTransaction?.timestamp ?: System.currentTimeMillis())
    }
    var receiptPath by rememberSaveable(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.receiptUri)
    }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var showMoreTxOptions by rememberSaveable { mutableStateOf(false) }
    var showInlineAddMethod by rememberSaveable { mutableStateOf(false) }
    var inlineNewMethodText by rememberSaveable { mutableStateOf("") }
    var isManagingMethods by rememberSaveable { mutableStateOf(false) }
    var methodPendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var showInlineAddCategory by rememberSaveable { mutableStateOf(false) }
    var inlineNewCategoryText by rememberSaveable { mutableStateOf("") }
    var isManagingCategories by rememberSaveable { mutableStateOf(false) }
    var categoryPendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val amountFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        delay(150)
        try {
            amountFocusRequester.requestFocus()
            keyboardController?.show()
        } catch (_: Exception) {
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCameraFilePath
        pendingCameraFilePath = null
        if (success && !path.isNullOrBlank()) {
            receiptPath = path
        } else if (!path.isNullOrBlank()) {
            File(path).delete()
        }
    }

    val launchCameraCapture = {
        val pair = viewModel.createCameraReceiptUri(context)
        if (pair != null) {
            pendingCameraFilePath = pair.second
            takePictureLauncher.safeLaunch(
                input = pair.first,
                onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                onUnavailable = {
                    File(pair.second).delete()
                    pendingCameraFilePath = null
                    viewModel.showStatusMessage(
                        if (strings.isBn) "ক্যামেরা অ্যাপ পাওয়া যায়নি" else "Camera app unavailable"
                    )
                }
            )
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            viewModel.showStatusMessage(
                if (strings.isBn) "রশিদের ছবি তুলতে ক্যামেরা অনুমতি প্রয়োজন" else "Camera permission is required to capture receipts"
            )
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedPath = viewModel.copyGalleryReceiptToInternalStorage(context, uri)
                if (savedPath != null) {
                    receiptPath = savedPath
                } else {
                    viewModel.showStatusMessage(
                        if (strings.isBn) "রশিদের ছবি পড়া যায়নি" else "Could not load selected receipt image"
                    )
                }
            }
        }
    }

    val activeAccent = when (txType) {
        "DEBIT" -> TallyRubyRed
        "CREDIT" -> TallyEmeraldGreen
        else -> TallyCyanRefraction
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTransaction != null) {
                        if (strings.isBn) "লেনদেন এডিট করুন" else "Edit Ledger Entry"
                    } else {
                        strings.addEntryButton
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.closeButton,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isDebit = txType == "DEBIT"
                SpringyLiquidButton(
                    onClick = {
                        txType = "DEBIT"
                        errorMessage = null
                        try {
                            amountFocusRequester.requestFocus()
                            keyboardController?.show()
                        } catch (_: Exception) {
                        }
                    },
                    accentColor = if (isDebit) TallyRubyRed else TallyRubyRed.copy(alpha = 0.16f),
                    secondaryColor = if (isDebit) Color(0xFFB71C1C) else TallyRubyRed.copy(alpha = 0.16f),
                    contentColor = if (isDebit) Color.White else TallyRubyRed,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (!isDebit) {
                                Modifier.border(1.2.dp, TallyRubyRed.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                            } else {
                                Modifier
                            }
                        ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                    testTag = "toggle_debit_button"
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.debitTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val isCredit = txType == "CREDIT"
                SpringyLiquidButton(
                    onClick = {
                        txType = "CREDIT"
                        errorMessage = null
                        try {
                            amountFocusRequester.requestFocus()
                            keyboardController?.show()
                        } catch (_: Exception) {
                        }
                    },
                    accentColor = if (isCredit) TallyEmeraldGreen else TallyEmeraldGreen.copy(alpha = 0.16f),
                    secondaryColor = if (isCredit) Color(0xFF059669) else TallyEmeraldGreen.copy(alpha = 0.16f),
                    contentColor = if (isCredit) Color.White else TallyEmeraldGreen,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (!isCredit) {
                                Modifier.border(1.2.dp, TallyEmeraldGreen.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                            } else {
                                Modifier
                            }
                        ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                    testTag = "toggle_credit_button"
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.creditTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (preselectedCustomerId == null && customers.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = customers,
                        key = { it.customer.id }
                    ) { item ->
                        LiquidFilterChip(
                            label = item.customer.name,
                            selected = selectedCustomerId == item.customer.id,
                            onClick = {
                                selectedCustomerId = item.customer.id
                                try {
                                    amountFocusRequester.requestFocus()
                                    keyboardController?.show()
                                } catch (_: Exception) {
                                }
                            },
                            useDarkGlass = useDarkGlass,
                            accentColor = activeAccent,
                            testTag = "select_customer_chip_${item.customer.id}"
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = MoneyMath.sanitizeDecimalInput(it)
                    errorMessage = null
                },
                label = { Text("${strings.amountLabel} ($currencySymbol)") },
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = activeAccent
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(amountFocusRequester)
                    .testTag("transaction_amount_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = activeAccent,
                    unfocusedBorderColor = activeAccent.copy(alpha = 0.5f)
                )
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.noteLabel) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transaction_note_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = activeAccent,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            // 1-tap quick category strip (always visible without opening Tune menu)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = mergedCategories,
                    key = { "quick_cat_$it" }
                ) { cat ->
                    val isSelected = selectedCategory.equals(cat, ignoreCase = true) ||
                        LocalizationProvider.localizeCategory(selectedCategory, strings.isBn).equals(cat, ignoreCase = true)
                    LiquidFilterChip(
                        label = cat,
                        selected = isSelected,
                        onClick = {
                            selectedCategory = if (isSelected) "" else cat
                        },
                        useDarkGlass = useDarkGlass,
                        accentColor = activeAccent,
                        testTag = "quick_category_chip_$cat"
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(TallyCyanRefraction.copy(alpha = 0.16f))
                            .border(1.dp, TallyCyanRefraction.copy(alpha = 0.5f), CircleShape)
                            .testTag("timestamp_picker_card")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditCalendar,
                            contentDescription = strings.dateTimeLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val hasCam = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCam) {
                                launchCameraCapture()
                            } else {
                                cameraPermissionLauncher.safeLaunch(
                                    input = Manifest.permission.CAMERA,
                                    onBeforeLaunch = { viewModel.suppressNextAutoLock() }
                                )
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E88E5).copy(alpha = 0.16f))
                            .border(1.dp, Color(0xFF1E88E5).copy(alpha = 0.5f), CircleShape)
                            .testTag("camera_receipt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = strings.cameraReceiptButton,
                            tint = Color(0xFF1E88E5),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            photoPickerLauncher.safeLaunch(
                                input = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                onBeforeLaunch = { viewModel.suppressNextAutoLock() },
                                onUnavailable = {
                                    viewModel.showStatusMessage(
                                        if (strings.isBn) "গ্যালারি পিকার পাওয়া যায়নি" else "Gallery picker unavailable"
                                    )
                                }
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF8E24AA).copy(alpha = 0.16f))
                            .border(1.dp, Color(0xFF8E24AA).copy(alpha = 0.5f), CircleShape)
                            .testTag("gallery_receipt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = strings.galleryReceiptButton,
                            tint = Color(0xFF8E24AA),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { showMoreTxOptions = !showMoreTxOptions },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (showMoreTxOptions) {
                                    activeAccent.copy(alpha = 0.24f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (showMoreTxOptions) activeAccent else Color.Transparent,
                                shape = CircleShape
                            )
                            .testTag("toggle_tx_more_options")
                    ) {
                        Icon(
                            imageVector = if (showMoreTxOptions) Icons.Default.ExpandLess else Icons.Default.Tune,
                            contentDescription = if (strings.isBn) "আরও অপশন" else "More Options",
                            tint = if (showMoreTxOptions) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = receiptPath != null,
                    enter = fadeIn() + scaleIn(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                ) {
                    receiptPath?.let { path ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AsyncImage(
                                model = if (path.startsWith("/")) File(path) else Uri.parse(path),
                                contentDescription = strings.receiptAttachedBadge,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, TallyEmeraldGreen, CircleShape)
                            )
                            IconButton(
                                onClick = {
                                    if (path != editingTransaction?.receiptUri && path.startsWith("/")) {
                                        File(path).delete()
                                    }
                                    receiptPath = null
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(TallyRubyRed.copy(alpha = 0.2f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (strings.isBn) "রশিদ সরান" else "Remove receipt",
                                    tint = TallyRubyRed,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showMoreTxOptions,
                enter = fadeIn() + expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut() + shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(100, 500, 1000, 5000).forEach { inc ->
                            val labelText = if (strings.isBn) {
                                "+${LocalizationProvider.toBengaliDigits(inc.toString())}"
                            } else {
                                "+$inc"
                            }
                            LiquidFilterChip(
                                label = labelText,
                                selected = false,
                                onClick = {
                                    val current = MoneyMath.parsePositiveDecimalOrNull(amountText) ?: 0.0
                                    val updated = MoneyMath.addExact(current, inc.toDouble())
                                        .coerceAtMost(MoneyMath.MAX_AMOUNT)
                                    amountText = MoneyMath.formatPlainAmountInput(updated)
                                    errorMessage = null
                                },
                                useDarkGlass = useDarkGlass,
                                accentColor = activeAccent,
                                modifier = Modifier.weight(1f),
                                testTag = "quick_amount_$inc"
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (strings.isBn) "পেমেন্ট মাধ্যম (ঐচ্ছিক)" else "Payment Method (Optional)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LiquidFilterChip(
                                    label = if (strings.isBn) "+ যোগ" else "+ Add",
                                    selected = showInlineAddMethod,
                                    onClick = { showInlineAddMethod = !showInlineAddMethod },
                                    useDarkGlass = useDarkGlass,
                                    accentColor = TallyCyanRefraction,
                                    testTag = "toggle_inline_add_payment_method"
                                )
                                if (paymentMethods.isNotEmpty()) {
                                    LiquidFilterChip(
                                        label = if (isManagingMethods) {
                                            if (strings.isBn) "সম্পন্ন" else "Done"
                                        } else {
                                            if (strings.isBn) "মুছুন" else "Delete"
                                        },
                                        selected = isManagingMethods,
                                        onClick = { isManagingMethods = !isManagingMethods },
                                        useDarkGlass = useDarkGlass,
                                        accentColor = TallyRubyRed,
                                        testTag = "toggle_manage_payment_methods"
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = showInlineAddMethod) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = inlineNewMethodText,
                                    onValueChange = { inlineNewMethodText = it },
                                    placeholder = {
                                        Text(if (strings.isBn) "নতুন মাধ্যম লিখুন..." else "New method name...")
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("inline_new_payment_method_input")
                                )
                                IconButton(
                                    onClick = {
                                        val clean = inlineNewMethodText.trim()
                                        if (clean.isNotEmpty()) {
                                            viewModel.addPaymentMethod(clean)
                                            paymentMethod = clean
                                            inlineNewMethodText = ""
                                            showInlineAddMethod = false
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(TallyCyanRefraction.copy(alpha = 0.22f))
                                        .testTag("inline_add_payment_method_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = if (strings.isBn) "মাধ্যম যোগ করুন" else "Add Method",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        if (paymentMethods.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                paymentMethods.forEach { code ->
                                    val label = LocalizationProvider.paymentMethodLabel(code, strings.isBn)
                                    val tint = when (code.uppercase()) {
                                        "CASH" -> TallyEmeraldGreen
                                        "BKASH" -> Color(0xFFE2136E)
                                        "NAGAD" -> Color(0xFFF7941D)
                                        "BANK" -> TallyCyanRefraction
                                        else -> activeAccent
                                    }
                                    val isSelected = paymentMethod == code
                                    LiquidFilterChip(
                                        label = if (isManagingMethods) "$label  ✕" else label,
                                        selected = if (isManagingMethods) false else isSelected,
                                        onClick = {
                                            if (isManagingMethods) {
                                                methodPendingDelete = code
                                            } else {
                                                paymentMethod = if (isSelected) "" else code
                                            }
                                        },
                                        useDarkGlass = useDarkGlass,
                                        accentColor = if (isManagingMethods) TallyRubyRed else tint,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = when (code.uppercase()) {
                                                    "CASH" -> Icons.Default.Payments
                                                    "BANK" -> Icons.Default.AccountBalance
                                                    "BKASH", "NAGAD" -> Icons.Default.PhoneAndroid
                                                    else -> Icons.Default.Payments
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        testTag = "payment_method_$code"
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (strings.isBn) "খাত / ক্যাটাগরি (ঐচ্ছিক)" else "Category (Optional)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LiquidFilterChip(
                                    label = if (strings.isBn) "+ যোগ" else "+ Add",
                                    selected = showInlineAddCategory,
                                    onClick = { showInlineAddCategory = !showInlineAddCategory },
                                    useDarkGlass = useDarkGlass,
                                    accentColor = TallyGoldAccent,
                                    testTag = "toggle_inline_add_category"
                                )
                                if (categories.isNotEmpty()) {
                                    LiquidFilterChip(
                                        label = if (isManagingCategories) {
                                            if (strings.isBn) "সম্পন্ন" else "Done"
                                        } else {
                                            if (strings.isBn) "মুছুন" else "Delete"
                                        },
                                        selected = isManagingCategories,
                                        onClick = { isManagingCategories = !isManagingCategories },
                                        useDarkGlass = useDarkGlass,
                                        accentColor = TallyRubyRed,
                                        testTag = "toggle_manage_categories"
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = showInlineAddCategory) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = inlineNewCategoryText,
                                    onValueChange = { inlineNewCategoryText = it },
                                    placeholder = { Text(strings.newCategoryPlaceholder) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("inline_new_category_input")
                                )
                                IconButton(
                                    onClick = {
                                        val clean = inlineNewCategoryText.trim()
                                        if (clean.isNotEmpty()) {
                                            viewModel.addCustomCategory(clean)
                                            selectedCategory = clean
                                            inlineNewCategoryText = ""
                                            showInlineAddCategory = false
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(TallyGoldAccent.copy(alpha = 0.22f))
                                        .testTag("inline_add_category_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = strings.addCategoryButton,
                                        tint = TallyGoldAccent
                                    )
                                }
                            }
                        }

                        val displayCategories = if (isManagingCategories) {
                            categories
                        } else {
                            mergedCategories
                        }
                        if (displayCategories.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                displayCategories.forEach { cat ->
                                    val isSelected = selectedCategory.equals(cat, ignoreCase = true) ||
                                        LocalizationProvider.localizeCategory(selectedCategory, strings.isBn).equals(cat, ignoreCase = true)
                                    LiquidFilterChip(
                                        label = if (isManagingCategories) "$cat  ✕" else cat,
                                        selected = if (isManagingCategories) false else isSelected,
                                        onClick = {
                                            if (isManagingCategories) {
                                                categoryPendingDelete = cat
                                            } else {
                                                selectedCategory = if (isSelected) "" else cat
                                            }
                                        },
                                        useDarkGlass = useDarkGlass,
                                        accentColor = if (isManagingCategories) TallyRubyRed else activeAccent,
                                        testTag = "category_chip_$cat"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            methodPendingDelete?.let { code ->
                val label = LocalizationProvider.paymentMethodLabel(code, strings.isBn)
                ConfirmActionDialog(
                    title = if (strings.isBn) "মাধ্যম মুছে ফেলবেন?" else "Delete Payment Method?",
                    message = if (strings.isBn) {
                        "\"$label\" মাধ্যমটি তালিকা থেকে মুছে ফেলতে চান?"
                    } else {
                        "Do you want to delete \"$label\" from payment methods?"
                    },
                    confirmLabel = if (strings.isBn) "হ্যাঁ, মুছুন" else "Delete",
                    cancelLabel = strings.cancelButton,
                    accentColor = TallyRubyRed,
                    useDarkGlass = useDarkGlass,
                    onConfirm = {
                        viewModel.removePaymentMethod(code)
                        if (paymentMethod == code) paymentMethod = ""
                        methodPendingDelete = null
                    },
                    onDismiss = { methodPendingDelete = null },
                    confirmTestTag = "confirm_inline_delete_method_button",
                    cancelTestTag = "cancel_inline_delete_method_button"
                )
            }

            categoryPendingDelete?.let { cat ->
                ConfirmActionDialog(
                    title = if (strings.isBn) "খাত মুছে ফেলবেন?" else "Delete Category?",
                    message = if (strings.isBn) {
                        "\"$cat\" খাতটি তালিকা থেকে মুছে ফেলতে চান?"
                    } else {
                        "Do you want to delete \"$cat\" from categories?"
                    },
                    confirmLabel = if (strings.isBn) "হ্যাঁ, মুছুন" else "Delete",
                    cancelLabel = strings.cancelButton,
                    accentColor = TallyRubyRed,
                    useDarkGlass = useDarkGlass,
                    onConfirm = {
                        viewModel.removeCustomCategory(cat)
                        if (selectedCategory == cat) selectedCategory = ""
                        categoryPendingDelete = null
                    },
                    onDismiss = { categoryPendingDelete = null },
                    confirmTestTag = "confirm_inline_delete_category_button",
                    cancelTestTag = "cancel_inline_delete_category_button"
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = TallyRubyRed,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            SpringyLiquidButton(
                onClick = {
                    val parsedAmount = MoneyMath.parsePositiveDecimalOrNull(amountText)
                    val targetCustomerId = selectedCustomerId
                    if (targetCustomerId == null) {
                        errorMessage = if (strings.isBn) {
                            if (strings.isIndividual) {
                                "প্রথমে একজন ব্যক্তি বা প্রতিষ্ঠান নির্বাচন করুন"
                            } else {
                                "প্রথমে একজন কাস্টমার নির্বাচন করুন"
                            }
                        } else {
                            if (strings.isIndividual) {
                                "Please select a person or business first"
                            } else {
                                "Please select a customer first"
                            }
                        }
                    } else if (parsedAmount == null) {
                        errorMessage = if (strings.isBn) "সঠিক টাকার পরিমাণ লিখুন" else "Please enter a valid amount"
                    } else {
                        if (editingTransaction != null) {
                            viewModel.updateTransaction(
                                transactionId = editingTransaction.id,
                                customerId = targetCustomerId,
                                type = txType,
                                amount = parsedAmount,
                                category = selectedCategory.trim(),
                                paymentMethod = paymentMethod,
                                note = note,
                                receiptUri = receiptPath,
                                timestamp = timestamp
                            )
                        } else {
                            viewModel.addTransaction(
                                customerId = targetCustomerId,
                                type = txType,
                                amount = parsedAmount,
                                category = selectedCategory.trim(),
                                paymentMethod = paymentMethod,
                                note = note,
                                receiptUri = receiptPath,
                                timestamp = timestamp
                            )
                        }
                        onSaved()
                    }
                },
                accentColor = when (txType) {
                    "DEBIT" -> TallyRubyRed
                    "CREDIT" -> TallyEmeraldGreen
                    else -> TallyCyanRefraction
                },
                secondaryColor = when (txType) {
                    "DEBIT" -> Color(0xFFB71C1C)
                    "CREDIT" -> Color(0xFF059669)
                    else -> Color(0xFF0077B6)
                },
                contentColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 14.dp),
                testTag = "save_transaction_button"
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (txType) {
                        "DEBIT" -> "${strings.saveButton} (${strings.debitShort})"
                        "CREDIT" -> "${strings.saveButton} (${strings.creditShort})"
                        else -> if (strings.isBn) "লেনদেন সংরক্ষণ করুন" else "Save Transaction"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showDatePicker) {
        val localCalInit = remember(timestamp) {
            Calendar.getInstance().apply { timeInMillis = timestamp }
        }
        val utcInitMillis = remember(timestamp) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    localCalInit.get(Calendar.YEAR),
                    localCalInit.get(Calendar.MONTH),
                    localCalInit.get(Calendar.DAY_OF_MONTH)
                )
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = utcInitMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedUtcMillis ->
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedUtcMillis
                            }
                            val localCal = Calendar.getInstance().apply {
                                timeInMillis = timestamp
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            }
                            timestamp = localCal.timeInMillis
                        }
                        showDatePicker = false
                        showTimePicker = true
                    }
                ) {
                    Text(if (strings.isBn) "সময় নির্বাচন" else "Pick Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(strings.cancelButton)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val initialCal = remember(timestamp) {
            Calendar.getInstance().apply { timeInMillis = timestamp }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = initialCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = initialCal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updatedCal = Calendar.getInstance().apply {
                            timeInMillis = timestamp
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                        }
                        timestamp = updatedCal.timeInMillis
                        showTimePicker = false
                    }
                ) {
                    Text(if (strings.isBn) "ঠিক আছে" else "OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(strings.cancelButton)
                }
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            }
        )
    }
}
