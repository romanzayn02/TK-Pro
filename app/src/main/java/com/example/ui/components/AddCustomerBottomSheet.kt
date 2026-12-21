package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.CustomerWithBalance
import com.example.data.MoneyMath
import com.example.data.PartyLookupResult
import com.example.data.PartySyncService
import com.example.ui.AppStrings
import com.example.ui.components.IntentHelpers.safeLaunch
import com.example.ui.theme.TallyCyanRefraction
import com.example.ui.theme.TallyEmeraldGreen
import com.example.ui.theme.TallyGoldAccent
import com.example.ui.theme.TallyRubyRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val MAX_AVATAR_BYTES = 15 * 1024 * 1024

private fun copyUriToLocalAvatarFile(context: Context, sourceUri: Uri, prefix: String): String? {
    val appCtx = context.applicationContext
    var destFile: File? = null
    return try {
        val dir = File(appCtx.filesDir, "avatars").apply { mkdirs() }
        destFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val input = appCtx.contentResolver.openInputStream(sourceUri) ?: return null
        val ok = input.use { inStream ->
            FileOutputStream(destFile).use { outStream ->
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = inStream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_AVATAR_BYTES) return null
                    outStream.write(buf, 0, read)
                }
                outStream.flush()
            }
            destFile.exists() && destFile.length() > 0L
        }
        if (ok) destFile.absolutePath else {
            destFile.delete()
            null
        }
    } catch (_: Exception) {
        destFile?.delete()
        null
    }
}

private fun extractContactDetails(context: Context, contactUri: Uri): Triple<String, String, String?> {
    val appCtx = context.applicationContext
    var name = ""
    var phone = ""
    var contactId = ""
    var photoUriStr: String? = null

    appCtx.contentResolver.query(
        contactUri,
        arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME,
            ContactsContract.Contacts.PHOTO_URI,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI
        ),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
            val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
            val photoIdx = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)
            val thumbIdx = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
            if (idIdx >= 0) contactId = cursor.getString(idIdx) ?: ""
            if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: ""
            val rawPhoto = (if (photoIdx >= 0) cursor.getString(photoIdx) else null)
                ?: (if (thumbIdx >= 0) cursor.getString(thumbIdx) else null)
            if (!rawPhoto.isNullOrBlank()) {
                photoUriStr = copyUriToLocalAvatarFile(appCtx, Uri.parse(rawPhoto), "contact_avatar")
            }
        }
    }

    if (contactId.isNotEmpty()) {
        appCtx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(contactId),
            null
        )?.use { phoneCursor ->
            if (phoneCursor.moveToFirst()) {
                val numIdx = phoneCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (numIdx >= 0) {
                    phone = phoneCursor.getString(numIdx) ?: ""
                }
            }
        }
    }
    return Triple(name.trim(), phone.trim(), photoUriStr)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCustomerBottomSheet(
    strings: AppStrings,
    useDarkGlass: Boolean,
    currencySymbol: String,
    initialPhone: String = "",
    existingCustomers: List<CustomerWithBalance> = emptyList(),
    isPartySyncSignedIn: Boolean = false,
    onLookupPartyByPhone: (String, (PartyLookupResult) -> Unit) -> Unit = { _, cb -> cb(PartyLookupResult(false)) },
    onOpenExistingCustomer: (Long) -> Unit = {},
    onSuppressAutoLock: () -> Unit = {},
    onDismiss: () -> Unit,
    onSaveCustomer: (
        name: String,
        phone: String,
        partyType: String,
        address: String,
        openingDebit: Double,
        openingCredit: Double,
        photoUri: String?,
        sendLinkRequest: Boolean
    ) -> Unit,
    onPermissionMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable(initialPhone) { mutableStateOf(initialPhone) }
    var partyType by rememberSaveable { mutableStateOf("CUSTOMER") }
    var address by rememberSaveable { mutableStateOf("") }
    var openingDebitText by rememberSaveable { mutableStateOf("") }
    var openingCreditText by rememberSaveable { mutableStateOf("") }
    var customerPhotoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var showMoreCustomerOptions by rememberSaveable { mutableStateOf(false) }
    var sendLinkRequest by rememberSaveable { mutableStateOf(true) }
    var isLookingUp by remember { mutableStateOf(false) }
    var lookupResult by remember { mutableStateOf<PartyLookupResult?>(null) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val localDuplicate = remember(phone, existingCustomers) {
        val norm = PartySyncService.normalizePhoneNumber(phone)
        if (norm.length < 7) {
            null
        } else {
            existingCustomers.firstOrNull { PartySyncService.normalizePhoneNumber(it.customer.phone) == norm }
        }
    }

    LaunchedEffect(phone, isPartySyncSignedIn, localDuplicate) {
        val norm = PartySyncService.normalizePhoneNumber(phone)
        if (localDuplicate != null || !isPartySyncSignedIn || norm.length < 10) {
            isLookingUp = false
            lookupResult = null
            return@LaunchedEffect
        }
        val queryPhone = phone
        delay(450L)
        isLookingUp = true
        onLookupPartyByPhone(queryPhone) { res ->
            if (phone == queryPhone) {
                isLookingUp = false
                lookupResult = res
                if (res.exists && name.isBlank()) {
                    val foundName = res.businessName.ifBlank { res.displayName }
                    if (foundName.isNotBlank()) name = foundName
                }
            }
        }
    }

    val customerGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) {
                    copyUriToLocalAvatarFile(context, uri, "customer_avatar")
                }
                if (!copied.isNullOrBlank()) {
                    customerPhotoUri = copied
                } else {
                    onPermissionMessage(
                        if (strings.isBn) "ছবি পড়া যায়নি" else "Could not load selected image"
                    )
                }
            }
        }
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val (pickedName, pickedPhone, pickedPhoto) = withContext(Dispatchers.IO) {
                        extractContactDetails(context, uri)
                    }
                    if (pickedName.isNotBlank()) name = pickedName
                    if (pickedPhone.isNotBlank()) phone = pickedPhone
                    if (!pickedPhoto.isNullOrBlank()) customerPhotoUri = pickedPhoto
                    errorMessage = null
                } catch (_: Exception) {
                    onPermissionMessage(
                        if (strings.isBn) "কন্টাক্ট তথ্য পড়তে সমস্যা হয়েছে" else "Could not read contact details"
                    )
                }
            }
        }
    }

    val contactPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            contactPickerLauncher.safeLaunch(
                input = null,
                onBeforeLaunch = onSuppressAutoLock,
                onUnavailable = {
                    onPermissionMessage(
                        if (strings.isBn) "কন্টাক্ট পিকার পাওয়া যায়নি" else "Contacts app unavailable"
                    )
                }
            )
        } else {
            onPermissionMessage(
                if (strings.isBn) {
                    "কন্টাক্ট ইমপোর্ট করতে Contacts অনুমতি প্রয়োজন"
                } else {
                    "Contacts permission is required to auto-fill phone numbers"
                }
            )
        }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(TallyCyanRefraction.copy(alpha = 0.2f))
                            .border(1.dp, TallyCyanRefraction, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = strings.addCustomer,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = strings.addCustomer,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CONTACTS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                contactPickerLauncher.safeLaunch(
                                    input = null,
                                    onBeforeLaunch = onSuppressAutoLock,
                                    onUnavailable = {
                                        onPermissionMessage(
                                            if (strings.isBn) "কন্টাক্ট পিকার পাওয়া যায়নি" else "Contacts app unavailable"
                                        )
                                    }
                                )
                            } else {
                                contactPermissionLauncher.safeLaunch(
                                    input = Manifest.permission.READ_CONTACTS,
                                    onBeforeLaunch = onSuppressAutoLock
                                )
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(TallyCyanRefraction.copy(alpha = 0.18f))
                            .border(1.dp, TallyCyanRefraction.copy(alpha = 0.6f), CircleShape)
                            .testTag("contact_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContactPhone,
                            contentDescription = strings.importContact,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.closeButton,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable {
                            customerGalleryLauncher.safeLaunch(
                                input = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                onBeforeLaunch = onSuppressAutoLock,
                                onUnavailable = {
                                    onPermissionMessage(
                                        if (strings.isBn) "গ্যালারি পিকার পাওয়া যায়নি" else "Gallery picker unavailable"
                                    )
                                }
                            )
                        }
                        .testTag("add_customer_avatar_picker"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(TallyCyanRefraction.copy(alpha = 0.18f))
                            .border(1.5.dp, TallyCyanRefraction, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!customerPhotoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = if (customerPhotoUri!!.startsWith("/")) File(customerPhotoUri!!) else customerPhotoUri,
                                contentDescription = name.ifBlank { strings.customerNameLabel },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else if (name.isNotBlank()) {
                            Text(
                                text = name.trim().take(1).uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AddAPhoto,
                                contentDescription = if (strings.isBn) "ছবি যোগ করুন" else "Add Photo",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                if (!customerPhotoUri.isNullOrBlank()) {
                    IconButton(
                        onClick = {
                            customerPhotoUri?.let { path ->
                                if (path.startsWith("/")) File(path).delete()
                            }
                            customerPhotoUri = null
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(TallyRubyRed.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (strings.isBn) "ছবি সরান" else "Remove photo",
                            tint = TallyRubyRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text(strings.customerNameLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("customer_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(strings.phoneNumberLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_phone_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            when {
                localDuplicate != null -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(TallyGoldAccent.copy(alpha = 0.14f))
                            .border(1.dp, TallyGoldAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("duplicate_customer_phone_banner"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (strings.isBn) {
                                "আগে থেকেই খাতায় আছে: ${localDuplicate.customer.name}"
                            } else {
                                "Already in ledger: ${localDuplicate.customer.name}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = { onOpenExistingCustomer(localDuplicate.customer.id) }
                        ) {
                            Text(
                                text = if (strings.isBn) "খুলুন" else "Open",
                                color = TallyGoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                isLookingUp -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(TallyCyanRefraction.copy(alpha = 0.11f))
                            .border(1.dp, TallyCyanRefraction.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = TallyCyanRefraction
                        )
                        Text(
                            text = if (strings.isBn) "TK Pro-তে খোঁজা হচ্ছে..." else "Checking TK Pro...",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = TallyCyanRefraction
                        )
                    }
                }
                lookupResult?.isSelf == true -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(TallyCyanRefraction.copy(alpha = 0.11f))
                            .border(1.dp, TallyCyanRefraction.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (strings.isBn) {
                                "এটি আপনার নিজের TK Pro নম্বর"
                            } else {
                                "This is your own TK Pro number"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = TallyCyanRefraction
                        )
                    }
                }
                lookupResult?.exists == true -> {
                    val foundName = lookupResult?.businessName?.ifBlank { lookupResult?.displayName.orEmpty() }.orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(TallyEmeraldGreen.copy(alpha = 0.12f))
                            .border(1.dp, TallyEmeraldGreen.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("found_tkpro_user_banner"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (strings.isBn) {
                                "✓ TK Pro-তে পাওয়া গেছে: $foundName"
                            } else {
                                "✓ Found on TK Pro: $foundName"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = TallyEmeraldGreen
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { sendLinkRequest = !sendLinkRequest }
                        ) {
                            Checkbox(
                                checked = sendLinkRequest,
                                onCheckedChange = { sendLinkRequest = it },
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (strings.isBn) {
                                    "২-ওয়ে সিঙ্ক রিকোয়েস্ট পাঠান"
                                } else {
                                    "Send 2-Way Sync Request"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showMoreCustomerOptions = !showMoreCustomerOptions },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (showMoreCustomerOptions) {
                                TallyCyanRefraction.copy(alpha = 0.24f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (showMoreCustomerOptions) TallyCyanRefraction else Color.Transparent,
                            shape = CircleShape
                        )
                        .testTag("toggle_customer_more_options")
                ) {
                    Icon(
                        imageVector = if (showMoreCustomerOptions) Icons.Default.ExpandLess else Icons.Default.Tune,
                        contentDescription = if (strings.isBn) "আরও অপশন" else "More Options",
                        tint = if (showMoreCustomerOptions) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = showMoreCustomerOptions,
                enter = fadeIn() + expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut() + shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidFilterChip(
                            label = strings.partyTypeCustomer,
                            selected = partyType == "CUSTOMER",
                            onClick = { partyType = "CUSTOMER" },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyCyanRefraction,
                            modifier = Modifier.weight(1f),
                            testTag = "party_type_customer_chip"
                        )
                        LiquidFilterChip(
                            label = strings.partyTypeSupplier,
                            selected = partyType == "SUPPLIER",
                            onClick = { partyType = "SUPPLIER" },
                            useDarkGlass = useDarkGlass,
                            accentColor = TallyGoldAccent,
                            modifier = Modifier.weight(1f),
                            testTag = "party_type_supplier_chip"
                        )
                    }

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(strings.addressLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_address_input"),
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
                                errorMessage = null
                            },
                            label = {
                                Text(
                                    if (strings.isBn) "পূর্বের পাব ($currencySymbol)" else "Opening Receivable ($currencySymbol)"
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("opening_debit_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TallyRubyRed,
                                unfocusedBorderColor = TallyRubyRed.copy(alpha = 0.45f)
                            )
                        )
                        OutlinedTextField(
                            value = openingCreditText,
                            onValueChange = {
                                openingCreditText = MoneyMath.sanitizeDecimalInput(it)
                                errorMessage = null
                            },
                            label = {
                                Text(
                                    if (strings.isBn) "পূর্বের দেব ($currencySymbol)" else "Opening Payable ($currencySymbol)"
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("opening_credit_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TallyEmeraldGreen,
                                unfocusedBorderColor = TallyEmeraldGreen.copy(alpha = 0.45f)
                            )
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = TallyRubyRed,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("cancel_add_customer_button")
                ) {
                    Text(strings.cancelButton)
                }
                SpringyLiquidButton(
                    onClick = {
                        if (localDuplicate != null) {
                            onOpenExistingCustomer(localDuplicate.customer.id)
                            return@SpringyLiquidButton
                        }
                        val trimmedDebit = openingDebitText.trim()
                        val trimmedCredit = openingCreditText.trim()
                        val debitVal = if (trimmedDebit.isEmpty()) 0.0 else (MoneyMath.parsePositiveDecimalOrNull(trimmedDebit) ?: -1.0)
                        val creditVal = if (trimmedCredit.isEmpty()) 0.0 else (MoneyMath.parsePositiveDecimalOrNull(trimmedCredit) ?: -1.0)
                        when {
                            name.trim().isEmpty() -> {
                                errorMessage = if (strings.isBn) {
                                    if (strings.isIndividual) {
                                        "অনুগ্রহ করে ব্যক্তি বা প্রতিষ্ঠানের নাম লিখুন"
                                    } else {
                                        "অনুগ্রহ করে কাস্টমারের নাম লিখুন"
                                    }
                                } else {
                                    if (strings.isIndividual) {
                                        "Please enter a person or business name"
                                    } else {
                                        "Please enter customer name"
                                    }
                                }
                            }
                            debitVal < 0.0 || creditVal < 0.0 -> {
                                errorMessage = if (strings.isBn) {
                                    "প্রারম্ভিক ব্যালেন্সের পরিমাণ সঠিক নয়"
                                } else {
                                    "Please enter a valid opening balance amount"
                                }
                            }
                            else -> {
                                onSaveCustomer(
                                    name,
                                    phone,
                                    partyType,
                                    address,
                                    debitVal,
                                    creditVal,
                                    customerPhotoUri,
                                    lookupResult?.exists == true && sendLinkRequest
                                )
                            }
                        }
                    },
                    accentColor = TallyEmeraldGreen,
                    secondaryColor = Color(0xFF059669),
                    modifier = Modifier.weight(1.6f),
                    testTag = "save_customer_button"
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.saveButton,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
