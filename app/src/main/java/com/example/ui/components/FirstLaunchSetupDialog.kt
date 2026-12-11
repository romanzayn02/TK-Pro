package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.MoneyMath
import com.example.ui.AppStrings
import com.example.ui.components.IntentHelpers.safeLaunch
import com.example.ui.theme.TallyCyanRefraction
import com.example.ui.theme.TallyEmeraldGreen
import com.example.ui.theme.TallyGoldAccent
import com.example.ui.theme.TallyRubyRed
import java.io.File

@Composable
fun FirstLaunchSetupDialog(
    strings: AppStrings,
    useDarkGlass: Boolean,
    initialLanguage: String,
    initialCurrency: String,
    initialBusinessName: String = "",
    initialOwnerPhone: String = "",
    initialAccountType: String = "BUSINESS",
    initialStep: Int = 0,
    profilePhotoUri: String = "",
    onSuppressAutoLock: () -> Unit = {},
    onUpdateProfilePhoto: ((Uri?) -> Unit)? = null,
    onLanguageChange: (String) -> Unit,
    onThemeChange: ((Boolean) -> Unit)? = null,
    onAccountTypeChange: ((String) -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onSkipSetup: () -> Unit = {},
    onRestoreFromCloudShortcut: (() -> Unit)? = null,
    onCompleteSetup: (
        businessName: String,
        ownerPhone: String,
        currencySymbol: String,
        language: String,
        accountType: String,
        firstCustomerName: String,
        firstCustomerPhone: String,
        firstCustomerPartyType: String,
        firstCustomerOpeningDebit: Double,
        firstCustomerOpeningCredit: Double
    ) -> Unit
) {
    val setupPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onUpdateProfilePhoto?.invoke(uri)
        }
    }

    var currentStep by rememberSaveable { mutableIntStateOf(initialStep.coerceIn(0, 2)) }
    var accountType by rememberSaveable(initialAccountType) {
        mutableStateOf(
            if (initialAccountType.equals("INDIVIDUAL", ignoreCase = true)) "INDIVIDUAL" else "BUSINESS"
        )
    }
    var businessName by rememberSaveable(initialBusinessName) { mutableStateOf(initialBusinessName) }
    var ownerPhone by rememberSaveable(initialOwnerPhone) { mutableStateOf(initialOwnerPhone) }
    var currencySymbol by rememberSaveable(initialCurrency) { mutableStateOf(initialCurrency.ifBlank { "৳" }) }
    var firstCustomerName by rememberSaveable { mutableStateOf("") }
    var firstCustomerPhone by rememberSaveable { mutableStateOf("") }
    var firstCustomerPartyType by rememberSaveable { mutableStateOf("CUSTOMER") }
    var openingDebitText by rememberSaveable { mutableStateOf("") }
    var openingCreditText by rememberSaveable { mutableStateOf("") }

    val isIndividual = accountType == "INDIVIDUAL"

    val finishWithCurrentInputs = { includeCustomer: Boolean ->
        val safeDebit = if (includeCustomer) (MoneyMath.parsePositiveDecimalOrNull(openingDebitText) ?: 0.0) else 0.0
        val safeCredit = if (includeCustomer) (MoneyMath.parsePositiveDecimalOrNull(openingCreditText) ?: 0.0) else 0.0
        onCompleteSetup(
            businessName.trim(),
            ownerPhone.trim(),
            currencySymbol.ifBlank { "৳" },
            initialLanguage,
            accountType,
            if (includeCustomer) firstCustomerName.trim() else "",
            if (includeCustomer) firstCustomerPhone.trim() else "",
            firstCustomerPartyType,
            safeDebit,
            safeCredit
        )
    }

    BackHandler {
        if (currentStep > 0) {
            currentStep -= 1
        } else {
            finishWithCurrentInputs(false)
        }
    }

    LiquidGlassBackdrop(useDarkGlass = useDarkGlass) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("first_launch_setup_dialog")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (useDarkGlass) Color(0xFF1E293B) else Color(0xFFE2E8F0))
                        .border(1.dp, TallyCyanRefraction.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("BN" to "বাংলা", "EN" to "EN").forEach { (code, label) ->
                        val selected = initialLanguage.equals(code, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 44.dp, minHeight = 36.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) TallyCyanRefraction else Color.Transparent)
                                .clickable(role = Role.Tab) { onLanguageChange(code) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("welcome_lang_${code.lowercase()}_chip"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (idx in 0..2) {
                        val isActive = currentStep == idx
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 36.dp, minHeight = 48.dp)
                                .clickable(
                                    onClickLabel = if (strings.isBn) "ধাপ ${idx + 1}" else "Step ${idx + 1}"
                                ) { currentStep = idx }
                                .testTag("welcome_step_dot_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(9.dp)
                                    .width(if (isActive) 28.dp else 9.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (isActive) TallyCyanRefraction
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(TallyGoldAccent.copy(alpha = 0.16f))
                        .border(1.dp, TallyGoldAccent.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .clickable(role = Role.Button) { finishWithCurrentInputs(false) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("skip_welcome_setup_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (strings.isBn) "এড়িয়ে যান ⏭" else "Skip ⏭",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = TallyGoldAccent
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                scaleIn(initialScale = 0.96f)).togetherWith(
                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                                    scaleOut(targetScale = 0.96f)
                            )
                        },
                        label = "welcome_step_transition"
                    ) { step ->
                        when (step) {
                            0 -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(TallyRubyRed.copy(alpha = 0.18f))
                                            .border(2.dp, TallyRubyRed, RoundedCornerShape(24.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = currencySymbol,
                                            style = MaterialTheme.typography.displaySmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = TallyRubyRed
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (strings.isBn) "TK Pro-তে স্বাগতম!" else "Welcome to TK Pro!",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold
                                        )

                                        Text(
                                            text = if (strings.isBn) {
                                                "ব্যবসা অথবা ব্যক্তিগত লেনদেনের আধুনিক, দ্রুত ও নিরাপদ ডিজিটাল হিসাব খাতা।"
                                            } else {
                                                "Modern, offline-first digital ledger for your business or personal transactions."
                                            },
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = if (strings.isBn) {
                                                "আপনি কীভাবে অ্যাপটি ব্যবহার করতে চান?"
                                            } else {
                                                "How would you like to use TK Pro?"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            AccountModeOptionCard(
                                                selected = !isIndividual,
                                                useDarkGlass = useDarkGlass,
                                                icon = Icons.Default.Storefront,
                                                accentColor = TallyEmeraldGreen,
                                                title = if (strings.isBn) "ব্যবসা / দোকান" else "Business / Shop",
                                                subtitle = if (strings.isBn) {
                                                    "কাস্টমার ও সাপ্লায়ারের বাকি-জমা হিসাব"
                                                } else {
                                                    "Track customers, suppliers & shop dues"
                                                },
                                                onClick = {
                                                    accountType = "BUSINESS"
                                                    onAccountTypeChange?.invoke("BUSINESS")
                                                },
                                                modifier = Modifier.weight(1f),
                                                testTag = "welcome_account_type_business_card"
                                            )

                                            AccountModeOptionCard(
                                                selected = isIndividual,
                                                useDarkGlass = useDarkGlass,
                                                icon = Icons.Default.Person,
                                                accentColor = TallyCyanRefraction,
                                                title = if (strings.isBn) "ব্যক্তিগত" else "Individual",
                                                subtitle = if (strings.isBn) {
                                                    "ব্যক্তি বা প্রতিষ্ঠানের সাথে লেনদেন হিসাব"
                                                } else {
                                                    "Track personal transactions with people or shops"
                                                },
                                                onClick = {
                                                    accountType = "INDIVIDUAL"
                                                    onAccountTypeChange?.invoke("INDIVIDUAL")
                                                },
                                                modifier = Modifier.weight(1f),
                                                testTag = "welcome_account_type_individual_card"
                                            )
                                        }
                                    }

                                    LiquidGlassCard(
                                        useDarkGlass = useDarkGlass,
                                        accentTint = if (isIndividual) TallyCyanRefraction else TallyEmeraldGreen,
                                        cornerRadius = 22.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            WelcomeFeatureRow(
                                                icon = Icons.Default.Payments,
                                                iconTint = TallyEmeraldGreen,
                                                title = if (strings.isBn) {
                                                    if (isIndividual) "ব্যক্তি ও প্রতিষ্ঠানের দেনা-পাওনা" else "দ্রুত বাকি ও জমা এন্ট্রি"
                                                } else {
                                                    if (isIndividual) "Personal & Shop Transactions" else "1-Tap Debit & Credit"
                                                },
                                                subtitle = if (strings.isBn) {
                                                    if (isIndividual) {
                                                        "বন্ধু, পরিচিত ব্যক্তি বা দোকানের সাথে লেনদেনের অটো-ব্যালেন্স"
                                                    } else {
                                                        "অটো-ব্যালেন্স হিসাব ও কাস্টমার ফিল্টার"
                                                    }
                                                } else {
                                                    if (isIndividual) {
                                                        "Track money lent, borrowed, or paid to individuals & businesses"
                                                    } else {
                                                        "Instant running balance & smart customer filters"
                                                    }
                                                }
                                            )
                                            WelcomeFeatureRow(
                                                icon = Icons.AutoMirrored.Filled.Chat,
                                                iconTint = Color(0xFF16A34A),
                                                title = if (strings.isBn) "ডিরেক্ট WhatsApp ও SMS রশিদ" else "Direct WhatsApp & SMS Receipts",
                                                subtitle = if (strings.isBn) "১ ট্যাপে লেনদেনের হিসাব ও রিমাইন্ডার পাঠান" else "Send formatted receipts & reminders in one tap"
                                            )
                                            WelcomeFeatureRow(
                                                icon = Icons.Default.CloudDone,
                                                iconTint = MaterialTheme.colorScheme.primary,
                                                title = if (strings.isBn) "অফলাইন মোড + Google ক্লাউড সিঙ্ক" else "Offline Mode + Google Cloud Sync",
                                                subtitle = if (strings.isBn) "ইন্টারনেট ছাড়াই চলে, অনলাইনে Google Sheets/Docs-এ সিঙ্ক হয়" else "Works 100% offline & auto-syncs to Google Sheets/Docs"
                                            )
                                        }
                                    }

                                    if (onThemeChange != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (strings.isBn) "থিম মোড:" else "Theme:",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            LiquidFilterChip(
                                                label = if (strings.isBn) "☀️ লাইট থিম" else "☀️ Light Mode",
                                                selected = !useDarkGlass,
                                                onClick = { onThemeChange(false) },
                                                useDarkGlass = useDarkGlass,
                                                accentColor = TallyGoldAccent,
                                                modifier = Modifier.weight(1f)
                                            )
                                            LiquidFilterChip(
                                                label = if (strings.isBn) "🌙 ডার্ক থিম" else "🌙 Dark Mode",
                                                selected = useDarkGlass,
                                                onClick = { onThemeChange(true) },
                                                useDarkGlass = useDarkGlass,
                                                accentColor = TallyCyanRefraction,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            1 -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        LiquidFilterChip(
                                            label = if (strings.isBn) "🏪 ব্যবসা" else "🏪 Business",
                                            selected = !isIndividual,
                                            onClick = {
                                                accountType = "BUSINESS"
                                                onAccountTypeChange?.invoke("BUSINESS")
                                            },
                                            useDarkGlass = useDarkGlass,
                                            accentColor = TallyEmeraldGreen,
                                            modifier = Modifier.weight(1f),
                                            testTag = "step1_account_type_business_chip"
                                        )
                                        LiquidFilterChip(
                                            label = if (strings.isBn) "👤 ব্যক্তিগত" else "👤 Individual",
                                            selected = isIndividual,
                                            onClick = {
                                                accountType = "INDIVIDUAL"
                                                onAccountTypeChange?.invoke("INDIVIDUAL")
                                            },
                                            useDarkGlass = useDarkGlass,
                                            accentColor = TallyCyanRefraction,
                                            modifier = Modifier.weight(1f),
                                            testTag = "step1_account_type_individual_chip"
                                        )
                                    }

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
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                val stepAccent = if (isIndividual) TallyCyanRefraction else TallyEmeraldGreen
                                                val pickerDesc = if (strings.isBn) "প্রোফাইল ছবি নির্বাচন করুন" else "Choose profile photo"
                                                Box(
                                                    modifier = Modifier
                                                        .size(54.dp)
                                                        .semantics { contentDescription = pickerDesc }
                                                        .clickable(
                                                            enabled = onUpdateProfilePhoto != null,
                                                            role = Role.Button
                                                        ) {
                                                            setupPhotoLauncher.safeLaunch(
                                                                input = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                                onBeforeLaunch = onSuppressAutoLock
                                                            )
                                                        }
                                                        .testTag("setup_profile_photo_picker"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(50.dp)
                                                            .clip(CircleShape)
                                                            .background(stepAccent.copy(alpha = 0.18f))
                                                            .border(1.5.dp, stepAccent, CircleShape),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (profilePhotoUri.isNotBlank()) {
                                                            AsyncImage(
                                                                model = if (profilePhotoUri.startsWith("/")) File(profilePhotoUri) else profilePhotoUri,
                                                                contentDescription = pickerDesc,
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .clip(CircleShape)
                                                            )
                                                        } else {
                                                            Icon(
                                                                imageVector = if (isIndividual) Icons.Default.Person else Icons.Default.Storefront,
                                                                contentDescription = null,
                                                                tint = stepAccent,
                                                                modifier = Modifier.size(24.dp)
                                                            )
                                                        }
                                                    }
                                                    if (onUpdateProfilePhoto != null) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.BottomEnd)
                                                                .size(18.dp)
                                                                .clip(CircleShape)
                                                                .background(stepAccent)
                                                                .border(1.dp, Color.White, CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.AddAPhoto,
                                                                contentDescription = null,
                                                                tint = Color.White,
                                                                modifier = Modifier.size(10.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Column {
                                                    Text(
                                                        text = if (strings.isBn) {
                                                            if (isIndividual) "আপনার ব্যক্তিগত প্রোফাইল (ঐচ্ছিক)" else "আপনার ব্যবসার তথ্য (ঐচ্ছিক)"
                                                        } else {
                                                            if (isIndividual) "Your Personal Profile (Optional)" else "Your Business Profile (Optional)"
                                                        },
                                                        style = MaterialTheme.typography.titleLarge,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = if (strings.isBn) {
                                                            if (isIndividual) {
                                                                "ধাপ ১/২ • রশিদ ও মেসেজে আপনার নাম দেখাতে সাহায্য করে"
                                                            } else {
                                                                "ধাপ ১/২ • রশিদ ও মেসেজে ব্যবসার নাম দেখাতে সাহায্য করে"
                                                            }
                                                        } else {
                                                            if (isIndividual) {
                                                                "Step 1 of 2 • Shown on WhatsApp/SMS transaction receipts"
                                                            } else {
                                                                "Step 1 of 2 • Used on customer WhatsApp/SMS receipts"
                                                            }
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            OutlinedTextField(
                                                value = businessName,
                                                onValueChange = { businessName = it },
                                                label = {
                                                    Text(
                                                        if (strings.isBn) {
                                                            if (isIndividual) "আপনার নাম" else "ব্যবসা প্রতিষ্ঠানের নাম"
                                                        } else {
                                                            if (isIndividual) "Your Full Name" else "Business Name"
                                                        }
                                                    )
                                                },
                                                placeholder = {
                                                    Text(
                                                        if (strings.isBn) {
                                                            if (isIndividual) "যেমন: রহিম উদ্দিন" else "যেমন: বিসমিল্লাহ স্টোর"
                                                        } else {
                                                            if (isIndividual) "e.g., Rahim Uddin" else "e.g., Bismillah Store"
                                                        }
                                                    )
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("setup_business_name_input"),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = if (isIndividual) MaterialTheme.colorScheme.primary else TallyEmeraldGreen,
                                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                                )
                                            )

                                            OutlinedTextField(
                                                value = ownerPhone,
                                                onValueChange = { ownerPhone = it },
                                                label = {
                                                    Text(
                                                        if (strings.isBn) {
                                                            if (isIndividual) "আপনার মোবাইল নম্বর" else "ব্যবসার মোবাইল নম্বর"
                                                        } else {
                                                            if (isIndividual) "Your Phone Number" else "Business Phone Number"
                                                        }
                                                    )
                                                },
                                                placeholder = { Text("01XXXXXXXXX") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("setup_owner_phone_input"),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = if (isIndividual) MaterialTheme.colorScheme.primary else TallyEmeraldGreen,
                                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                                )
                                            )

                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = if (strings.isBn) "মুদ্রা নির্বাচন করুন:" else "Select Currency:",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    listOf("৳", "Tk", "₹", "$", "£", "€").forEach { sym ->
                                                        LiquidFilterChip(
                                                            label = sym,
                                                            selected = currencySymbol == sym,
                                                            onClick = { currencySymbol = sym },
                                                            useDarkGlass = useDarkGlass,
                                                            accentColor = TallyEmeraldGreen
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    LiquidGlassCard(
                                        useDarkGlass = useDarkGlass,
                                        accentTint = TallyEmeraldGreen,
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
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(TallyEmeraldGreen.copy(alpha = 0.18f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.PersonAdd,
                                                        contentDescription = null,
                                                        tint = TallyEmeraldGreen,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = if (strings.isBn) {
                                                            if (isIndividual) {
                                                                "প্রথম ব্যক্তি বা প্রতিষ্ঠান যুক্ত করুন (ঐচ্ছিক)"
                                                            } else {
                                                                "প্রথম কাস্টমার যুক্ত করুন (ঐচ্ছিক)"
                                                            }
                                                        } else {
                                                            if (isIndividual) {
                                                                "Add First Person or Business (Optional)"
                                                            } else {
                                                                "Add First Customer (Optional)"
                                                            }
                                                        },
                                                        style = MaterialTheme.typography.titleLarge,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = if (strings.isBn) {
                                                            if (isIndividual) {
                                                                "ধাপ ২/২ • যাঁর সাথে বা যে প্রতিষ্ঠানের সাথে লেনদেন করেন তার নাম লিখুন"
                                                            } else {
                                                                "ধাপ ২/২ • চাইলে এখনই ১ জন কাস্টমার যুক্ত করুন অথবা এড়িয়ে যান"
                                                            }
                                                        } else {
                                                            if (isIndividual) {
                                                                "Step 2 of 2 • Add a person or business you transact with, or skip"
                                                            } else {
                                                                "Step 2 of 2 • Add your first customer now or skip to Dashboard"
                                                            }
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                LiquidFilterChip(
                                                    label = if (strings.isBn) {
                                                        if (isIndividual) "👤 ব্যক্তি" else "👤 কাস্টমার"
                                                    } else {
                                                        if (isIndividual) "👤 Person" else "👤 Customer"
                                                    },
                                                    selected = firstCustomerPartyType == "CUSTOMER",
                                                    onClick = { firstCustomerPartyType = "CUSTOMER" },
                                                    useDarkGlass = useDarkGlass,
                                                    accentColor = TallyCyanRefraction,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                LiquidFilterChip(
                                                    label = if (strings.isBn) {
                                                        if (isIndividual) "🏪 ব্যবসা / শপ" else "🏪 সাপ্লায়ার"
                                                    } else {
                                                        if (isIndividual) "🏪 Business / Shop" else "🏪 Supplier"
                                                    },
                                                    selected = firstCustomerPartyType == "SUPPLIER",
                                                    onClick = { firstCustomerPartyType = "SUPPLIER" },
                                                    useDarkGlass = useDarkGlass,
                                                    accentColor = TallyGoldAccent,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }

                                            OutlinedTextField(
                                                value = firstCustomerName,
                                                onValueChange = { firstCustomerName = it },
                                                label = {
                                                    Text(
                                                        if (strings.isBn) {
                                                            if (isIndividual) "ব্যক্তি বা প্রতিষ্ঠানের নাম" else "কাস্টমার বা পার্টির নাম"
                                                        } else {
                                                            if (isIndividual) "Person or Business Name" else "Customer or Party Name"
                                                        }
                                                    )
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("setup_first_customer_name_input"),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                                )
                                            )

                                            OutlinedTextField(
                                                value = firstCustomerPhone,
                                                onValueChange = { firstCustomerPhone = it },
                                                label = { Text(strings.phoneNumberLabel) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("setup_first_customer_phone_input"),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                                )
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                OutlinedTextField(
                                                    value = openingDebitText,
                                                    onValueChange = {
                                                        openingDebitText = MoneyMath.sanitizeDecimalInput(it)
                                                    },
                                                    label = {
                                                        Text(
                                                            if (strings.isBn) "পূর্বের পাব ($currencySymbol)" else "Opening Receivable ($currencySymbol)"
                                                        )
                                                    },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    shape = RoundedCornerShape(16.dp),
                                                    modifier = Modifier.weight(1f),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = TallyRubyRed,
                                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                                    )
                                                )
                                                OutlinedTextField(
                                                    value = openingCreditText,
                                                    onValueChange = {
                                                        openingCreditText = MoneyMath.sanitizeDecimalInput(it)
                                                    },
                                                    label = {
                                                        Text(
                                                            if (strings.isBn) "পূর্বের দেব ($currencySymbol)" else "Opening Payable ($currencySymbol)"
                                                        )
                                                    },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    shape = RoundedCornerShape(16.dp),
                                                    modifier = Modifier.weight(1f),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = TallyEmeraldGreen,
                                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                                    )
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (currentStep) {
                    0 -> {
                        SpringyLiquidButton(
                            onClick = { currentStep = 1 },
                            accentColor = if (isIndividual) TallyCyanRefraction else TallyEmeraldGreen,
                            secondaryColor = if (isIndividual) Color(0xFF0077B6) else Color(0xFF059669),
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                            testTag = "welcome_next_step_button"
                        ) {
                            Icon(
                                imageVector = if (isIndividual) Icons.Default.Person else Icons.Default.Storefront,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (strings.isBn) {
                                    if (isIndividual) {
                                        "ব্যক্তিগত প্রোফাইল সেটআপ করুন (৩০ সেকেন্ড)"
                                    } else {
                                        "ব্যবসা সেটআপ করুন (৩০ সেকেন্ড)"
                                    }
                                } else {
                                    if (isIndividual) {
                                        "Set Up Personal Profile (30 sec)"
                                    } else {
                                        "Set Up Business (30 sec)"
                                    }
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpringyLiquidButton(
                                onClick = { finishWithCurrentInputs(false) },
                                accentColor = Color(0xFF475569),
                                secondaryColor = Color(0xFF334155),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                testTag = "welcome_skip_now_button"
                            ) {
                                Text(
                                    text = if (strings.isBn) "এড়িয়ে শুরু করুন" else "Skip & Start Now",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (onRestoreFromCloudShortcut != null) {
                                SpringyLiquidButton(
                                    onClick = {
                                        finishWithCurrentInputs(false)
                                        onRestoreFromCloudShortcut()
                                    },
                                    accentColor = TallyGoldAccent,
                                    secondaryColor = Color(0xFFE65100),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                    testTag = "welcome_restore_cloud_button"
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (strings.isBn) "ক্লাউড রিস্টোর" else "Cloud Restore",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpringyLiquidButton(
                                onClick = { currentStep = 0 },
                                accentColor = Color(0xFF475569),
                                secondaryColor = Color(0xFF334155),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (strings.isBn) "পেছনে যান" else "Back",
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            SpringyLiquidButton(
                                onClick = { finishWithCurrentInputs(false) },
                                accentColor = TallyCyanRefraction,
                                secondaryColor = Color(0xFF0077B6),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                testTag = "skip_business_step_button"
                            ) {
                                Text(
                                    text = if (strings.isBn) "এড়িয়ে শুরু করুন" else "Skip & Start",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            SpringyLiquidButton(
                                onClick = { currentStep = 2 },
                                accentColor = TallyEmeraldGreen,
                                secondaryColor = Color(0xFF059669),
                                modifier = Modifier.weight(1.15f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                testTag = "business_step_next_button"
                            ) {
                                Text(
                                    text = if (strings.isBn) "পরবর্তী →" else "Next →",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpringyLiquidButton(
                                onClick = { currentStep = 1 },
                                accentColor = Color(0xFF475569),
                                secondaryColor = Color(0xFF334155),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (strings.isBn) "পেছনে যান" else "Back",
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            SpringyLiquidButton(
                                onClick = { finishWithCurrentInputs(false) },
                                accentColor = TallyCyanRefraction,
                                secondaryColor = Color(0xFF0077B6),
                                modifier = Modifier.weight(0.9f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                testTag = "skip_first_customer_button"
                            ) {
                                Text(
                                    text = if (strings.isBn) "এড়িয়ে যান" else "Skip",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            SpringyLiquidButton(
                                onClick = { finishWithCurrentInputs(true) },
                                accentColor = TallyEmeraldGreen,
                                secondaryColor = Color(0xFF059669),
                                modifier = Modifier.weight(1.3f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                testTag = "complete_setup_button"
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (strings.isBn) "শুরু করুন" else "Start Ledger",
                                    style = MaterialTheme.typography.bodyMedium,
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

@Composable
private fun AccountModeOptionCard(
    selected: Boolean,
    useDarkGlass: Boolean,
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val bgColor = when {
        selected && useDarkGlass -> accentColor.copy(alpha = 0.22f)
        selected && !useDarkGlass -> accentColor.copy(alpha = 0.14f)
        useDarkGlass -> Color(0xFF162235)
        else -> Color(0xFFF1F5F9)
    }
    val borderColor = if (selected) {
        accentColor
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            minLines = 2
        )
    }
}

@Composable
private fun WelcomeFeatureRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.18f))
                .border(1.dp, iconTint.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
