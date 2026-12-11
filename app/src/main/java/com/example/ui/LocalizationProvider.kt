package com.example.ui

import com.example.data.MoneyMath
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class AppStrings(
    val isBn: Boolean,
    val isIndividual: Boolean,
    val appTitle: String,
    val appSubtitle: String,
    val tabDashboard: String,
    val tabHistory: String,
    val tabSettings: String,
    val totalReceivable: String,
    val totalPayable: String,
    val netBalance: String,
    val receivableBadge: String,
    val payableBadge: String,
    val settledBadge: String,
    val debitTitle: String,
    val debitShort: String,
    val creditTitle: String,
    val creditShort: String,
    val addCustomer: String,
    val importContact: String,
    val customerNameLabel: String,
    val phoneNumberLabel: String,
    val addressLabel: String,
    val partyTypeCustomer: String,
    val partyTypeSupplier: String,
    val searchPlaceholder: String,
    val filterAll: String,
    val filterReceivable: String,
    val filterPayable: String,
    val filterSupplier: String,
    val addEntryButton: String,
    val amountLabel: String,
    val categoryLabel: String,
    val paymentMethodLabel: String,
    val noteLabel: String,
    val attachReceiptLabel: String,
    val cameraReceiptButton: String,
    val galleryReceiptButton: String,
    val saveButton: String,
    val cancelButton: String,
    val deleteButton: String,
    val callDirect: String,
    val smsReminder: String,
    val smsTemplateSheetTitle: String,
    val sendSmsAction: String,
    val copySmsAction: String,
    val settingsTitle: String,
    val businessBrandingTitle: String,
    val businessNameLabel: String,
    val ownerPhoneLabel: String,
    val currencySymbolLabel: String,
    val saveBrandingButton: String,
    val categoriesSectionTitle: String,
    val newCategoryPlaceholder: String,
    val addCategoryButton: String,
    val backupSectionTitle: String,
    val backupSubtitle: String,
    val exportJsonButton: String,
    val importJsonButton: String,
    val languageSectionTitle: String,
    val glassThemeSectionTitle: String,
    val darkGlassModeLabel: String,
    val lightGlassModeLabel: String,
    val noCustomersEmptyTitle: String,
    val noCustomersEmptyDesc: String,
    val noTransactionsEmptyTitle: String,
    val noTransactionsEmptyDesc: String,
    val quickNewEntry: String,
    val selectCustomerLabel: String,
    val dateTimeLabel: String,
    val receiptAttachedBadge: String,
    val viewReceiptTitle: String,
    val closeButton: String,
    val balanceAfterTxLabel: String
)

object LocalizationProvider {

    fun getStrings(lang: String, accountType: String = "BUSINESS"): AppStrings {
        val isBn = !lang.equals("EN", ignoreCase = true)
        val isInd = accountType.equals("INDIVIDUAL", ignoreCase = true)
        return if (isBn) {
            AppStrings(
                isBn = true,
                isIndividual = isInd,
                appTitle = "TK Pro",
                appSubtitle = if (isInd) "ব্যক্তিগত ও ব্যবসায়িক লেনদেন খাতা" else "ডিজিটাল হিসাব ও বাকি খাতা",
                tabDashboard = "খাতা",
                tabHistory = "ইতিহাস",
                tabSettings = "সেটিংস",
                totalReceivable = "মোট পাবেন",
                totalPayable = "মোট দেবেন",
                netBalance = "মোট ব্যালেন্স",
                receivableBadge = "পাবেন",
                payableBadge = "দেবেন",
                settledBadge = "পরিশোধিত",
                debitTitle = "টাকা পাব / দিয়েছি",
                debitShort = "দিয়েছি / পাব",
                creditTitle = "টাকা দেব / পেয়েছি",
                creditShort = "পেয়েছি / দেব",
                addCustomer = if (isInd) "নতুন ব্যক্তি / প্রতিষ্ঠান" else "নতুন কাস্টমার / পার্টি",
                importContact = "ফোন কন্টাক্ট থেকে নিন",
                customerNameLabel = if (isInd) "ব্যক্তি বা প্রতিষ্ঠানের নাম" else "কাস্টমার বা পার্টির নাম",
                phoneNumberLabel = "মোবাইল নম্বর",
                addressLabel = "ঠিকানা বা নোট (ঐচ্ছিক)",
                partyTypeCustomer = if (isInd) "ব্যক্তি" else "কাস্টমার",
                partyTypeSupplier = if (isInd) "ব্যবসা / শপ" else "সাপ্লায়ার",
                searchPlaceholder = "নাম বা মোবাইল নম্বর দিয়ে খুঁজুন...",
                filterAll = if (isInd) "সব হিসাব" else "সব পার্টি",
                filterReceivable = "পাবেন (বাকি)",
                filterPayable = "দেবেন",
                filterSupplier = if (isInd) "ব্যবসা / শপ" else "সাপ্লায়ার",
                addEntryButton = "নতুন হিসাব এন্ট্রি",
                amountLabel = "টাকার পরিমাণ",
                categoryLabel = "খাত / ক্যাটাগরি নির্বাচন করুন",
                paymentMethodLabel = "পেমেন্ট মাধ্যম",
                noteLabel = "বিবরণ বা পণ্যের তালিকা লিখুন",
                attachReceiptLabel = "ভাউচার বা রশিদের ছবি যুক্ত করুন",
                cameraReceiptButton = "ক্যামেরায় ছবি তুলুন",
                galleryReceiptButton = "গ্যালারি থেকে নিন",
                saveButton = "হিসাব সেভ করুন",
                cancelButton = "বাতিল",
                deleteButton = "মুছে ফেলুন",
                callDirect = "কল করুন",
                smsReminder = "তাগাদা মেসেজ",
                smsTemplateSheetTitle = "মেসেজ ও রিমাইন্ডার",
                sendSmsAction = "মেসেজ অ্যাপে পাঠান",
                copySmsAction = "টেক্সট কপি করুন",
                settingsTitle = if (isInd) "প্রোফাইল ও অ্যাপ সেটিংস" else "ব্যবসা ও অ্যাপ সেটিংস",
                businessBrandingTitle = if (isInd) "প্রোফাইল পরিচিতি ও কারেন্সি" else "ব্যবসার পরিচিতি ও কারেন্সি",
                businessNameLabel = if (isInd) "আপনার নাম" else "ব্যবসা প্রতিষ্ঠানের নাম",
                ownerPhoneLabel = if (isInd) "আপনার মোবাইল নম্বর" else "ব্যবসার মোবাইল নম্বর",
                currencySymbolLabel = "মুদ্রার চিহ্ন (৳, Tk, $)",
                saveBrandingButton = "তথ্য আপডেট করুন",
                categoriesSectionTitle = "কাস্টম হিসাবের খাতসমূহ",
                newCategoryPlaceholder = "নতুন খাতের নাম লিখুন...",
                addCategoryButton = "খাত যোগ করুন",
                backupSectionTitle = "ডাটাবেস ব্যাকআপ ও রিস্টোর (JSON)",
                backupSubtitle = "আপনার সব হিসাব ও লেনদেন নিরাপদে JSON ফাইলে এক্সপোর্ট বা ইমপোর্ট করুন।",
                exportJsonButton = "JSON ব্যাকআপ এক্সপোর্ট করুন",
                importJsonButton = "JSON ব্যাকআপ ইমপোর্ট করুন",
                languageSectionTitle = "অ্যাপের ভাষা",
                glassThemeSectionTitle = "থিম মোড",
                darkGlassModeLabel = "ডার্ক গ্লাস থিম",
                lightGlassModeLabel = "লাইট গ্লাস থিম",
                noCustomersEmptyTitle = if (isInd) "কোনো ব্যক্তি বা প্রতিষ্ঠান যুক্ত নেই" else "কোনো কাস্টমার পাওয়া যায়নি",
                noCustomersEmptyDesc = if (isInd) {
                    "নতুন ব্যক্তি বা ব্যবসা প্রতিষ্ঠানের হিসাব যোগ করতে নিচের '+' বাটনে চাপুন অথবা ফোন কন্টাক্ট থেকে ইমপোর্ট করুন।"
                } else {
                    "নতুন কাস্টমার যোগ করতে নিচের '+' বাটনে চাপুন অথবা ফোন কন্টাক্ট থেকে ইমপোর্ট করুন।"
                },
                noTransactionsEmptyTitle = "এখনো কোনো লেনদেন নেই",
                noTransactionsEmptyDesc = "'টাকা পাব / দিয়েছি' অথবা 'টাকা দেব / পেয়েছি' বাটনে চেপে প্রথম হিসাব লিখুন।",
                quickNewEntry = "দ্রুত হিসাব যোগ",
                selectCustomerLabel = if (isInd) "ব্যক্তি বা প্রতিষ্ঠান নির্বাচন করুন" else "কাস্টমার নির্বাচন করুন",
                dateTimeLabel = "সময় ও তারিখ",
                receiptAttachedBadge = "রশিদ যুক্ত আছে",
                viewReceiptTitle = "ভাউচার / রশিদের ছবি",
                closeButton = "বন্ধ করুন",
                balanceAfterTxLabel = "হিসাব শেষে দেনা/পাওনা"
            )
        } else {
            AppStrings(
                isBn = false,
                isIndividual = isInd,
                appTitle = "TK Pro",
                appSubtitle = if (isInd) "Personal & Party Ledger" else "Digital Ledger & Business Khata",
                tabDashboard = "Ledger",
                tabHistory = "History",
                tabSettings = "Settings",
                totalReceivable = "Total Receivable",
                totalPayable = "Total Payable",
                netBalance = "Net Balance",
                receivableBadge = "Receivable",
                payableBadge = "Payable",
                settledBadge = "Settled",
                debitTitle = "You Gave (Debit)",
                debitShort = "You Gave",
                creditTitle = "You Got (Credit)",
                creditShort = "You Got",
                addCustomer = if (isInd) "Add Person / Business" else "Add Customer / Party",
                importContact = "Pick from Contacts",
                customerNameLabel = if (isInd) "Person or Business Name" else "Customer or Party Name",
                phoneNumberLabel = "Mobile Number",
                addressLabel = "Address or Note (Optional)",
                partyTypeCustomer = if (isInd) "Person" else "Customer",
                partyTypeSupplier = if (isInd) "Business / Shop" else "Supplier",
                searchPlaceholder = "Search by name or phone...",
                filterAll = if (isInd) "All Accounts" else "All Parties",
                filterReceivable = "Receivable",
                filterPayable = "Payable",
                filterSupplier = if (isInd) "Businesses" else "Suppliers",
                addEntryButton = "Add Ledger Entry",
                amountLabel = "Amount",
                categoryLabel = "Select Category",
                paymentMethodLabel = "Payment Method",
                noteLabel = "Notes or Item Details",
                attachReceiptLabel = "Attach Receipt / Voucher Photo",
                cameraReceiptButton = "Take Camera Photo",
                galleryReceiptButton = "Pick from Gallery",
                saveButton = "Save Entry",
                cancelButton = "Cancel",
                deleteButton = "Delete",
                callDirect = "Direct Call",
                smsReminder = "Send Message",
                smsTemplateSheetTitle = "Messages & Reminders",
                sendSmsAction = "Open in SMS App",
                copySmsAction = "Copy Message",
                settingsTitle = if (isInd) "Profile & App Settings" else "Business & App Settings",
                businessBrandingTitle = if (isInd) "Personal Profile & Currency" else "Business Profile & Currency",
                businessNameLabel = if (isInd) "Your Full Name" else "Business Name",
                ownerPhoneLabel = if (isInd) "Your Phone Number" else "Business Phone Number",
                currencySymbolLabel = "Currency Symbol (BDT, Tk, $)",
                saveBrandingButton = if (isInd) "Update Profile" else "Update Business Info",
                categoriesSectionTitle = "Custom Transaction Categories",
                newCategoryPlaceholder = "Enter new category...",
                addCategoryButton = "Add Category",
                backupSectionTitle = "Database Backup & Restore (JSON)",
                backupSubtitle = "Export or import all accounts, transactions, and settings as a portable JSON file.",
                exportJsonButton = "Export JSON Backup",
                importJsonButton = "Import JSON Backup",
                languageSectionTitle = "App Language",
                glassThemeSectionTitle = "Theme Mode",
                darkGlassModeLabel = "Dark Glass Mode",
                lightGlassModeLabel = "Light Glass Mode",
                noCustomersEmptyTitle = if (isInd) "No Person or Business Found" else "No Customers Found",
                noCustomersEmptyDesc = if (isInd) {
                    "Tap '+' below to add a person or business, or import directly from your phone contacts."
                } else {
                    "Tap '+' below to add a customer or import directly from your phone contacts."
                },
                noTransactionsEmptyTitle = "No Transactions Recorded",
                noTransactionsEmptyDesc = "Tap 'You Gave (Debit)' or 'You Got (Credit)' to record your first entry.",
                quickNewEntry = "Quick Ledger Entry",
                selectCustomerLabel = if (isInd) "Select Person or Business" else "Select Customer",
                dateTimeLabel = "Timestamp",
                receiptAttachedBadge = "Receipt Attached",
                viewReceiptTitle = "Attached Receipt / Voucher",
                closeButton = "Close",
                balanceAfterTxLabel = "Balance after entry"
            )
        }
    }

    /**
     * Thread-safe, locale-independent South Asian (lakh/crore) currency formatter.
     * Groups the last 3 integer digits, then every 2 digits (e.g. 100000 -> 1,00,000).
     */
    fun formatIndianNumber(amount: Double): String {
        if (!amount.isFinite()) return "0"
        val rounded = BigDecimal.valueOf(abs(amount))
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        val plain = if (rounded.scale() < 0) {
            rounded.setScale(0).toPlainString()
        } else {
            rounded.toPlainString()
        }
        val dotIndex = plain.indexOf('.')
        val intPart = if (dotIndex >= 0) plain.substring(0, dotIndex) else plain
        val fracPart = if (dotIndex >= 0) plain.substring(dotIndex) else ""

        val groupedInt = if (intPart.length <= 3) {
            intPart
        } else {
            val lastThree = intPart.substring(intPart.length - 3)
            val remaining = intPart.substring(0, intPart.length - 3)
            val sb = StringBuilder()
            var i = remaining.length
            while (i > 0) {
                val start = (i - 2).coerceAtLeast(0)
                if (sb.isNotEmpty()) sb.insert(0, ',')
                sb.insert(0, remaining.substring(start, i))
                i -= 2
            }
            "$sb,$lastThree"
        }
        return "$groupedInt$fracPart"
    }

    fun formatAmount(amount: Double, currencySymbol: String, useBengaliDigits: Boolean): String {
        val formatted = formatIndianNumber(amount)
        val localizedDigits = if (useBengaliDigits) toBengaliDigits(formatted) else formatted
        return "$currencySymbol $localizedDigits"
    }

    fun toBengaliDigits(input: String): String {
        val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bnDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatTimestamp(timestamp: Long, useBengaliDigits: Boolean): String {
        if (!useBengaliDigits) {
            val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
            return sdf.format(Date(timestamp))
        }
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val day = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val monthNamesBn = arrayOf(
            "জানু", "ফেব্রু", "মার্চ", "এপ্রিল", "মে", "জুন",
            "জুলাই", "আগস্ট", "সেপ্টে", "অক্টো", "নভে", "ডিসে"
        )
        val monthBn = monthNamesBn[cal.get(Calendar.MONTH).coerceIn(0, 11)]
        val year = cal.get(Calendar.YEAR).toString()
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val hour12 = when (val h = hour24 % 12) {
            0 -> 12
            else -> h
        }.toString().padStart(2, '0')
        val minute = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        val periodBn = when (hour24) {
            in 5..11 -> "সকাল"
            in 12..15 -> "দুপুর"
            in 16..17 -> "বিকাল"
            in 18..19 -> "সন্ধ্যা"
            else -> "রাত"
        }
        return toBengaliDigits("$day $monthBn $year, $periodBn $hour12:$minute")
    }

    fun paymentMethodLabel(method: String, isBn: Boolean): String {
        val trimmed = method.trim()
        return when (trimmed.uppercase()) {
            "" -> ""
            "CASH" -> if (isBn) "নগদ" else "Cash"
            "BKASH" -> if (isBn) "বিকাশ" else "bKash"
            "NAGAD" -> if (isBn) "নগদ অ্যাপ" else "Nagad"
            "BANK" -> if (isBn) "ব্যাংক" else "Bank"
            else -> trimmed
        }
    }

    fun generateBengaliSmsTemplates(
        customerName: String,
        balanceAmount: Double,
        currencySymbol: String,
        businessName: String,
        ownerPhone: String,
        isCreditMode: Boolean = balanceAmount <= -MoneyMath.BALANCE_EPSILON,
        lastTxAmount: Double? = null,
        isBn: Boolean = true,
        lastTxType: String? = null
    ): List<Pair<String, String>> {
        val bnShopAt = if (businessName.isNotBlank()) "‘$businessName’" else "আমাদের হিসাবে"
        val bnShopFrom = if (businessName.isNotBlank()) "‘$businessName’-এর পক্ষ থেকে" else "আমাদের পক্ষ থেকে"
        val enShopAt = if (businessName.isNotBlank()) "at $businessName" else "with us"
        val enShopFrom = if (businessName.isNotBlank()) "from $businessName" else "from us"
        val enShopRecords = if (businessName.isNotBlank()) "$businessName records" else "our records"

        val contactSuffix = if (ownerPhone.isNotBlank()) {
            if (isBn) "\nযোগাযোগ: ${toBengaliDigits(ownerPhone)}" else "\nContact: $ownerPhone"
        } else {
            ""
        }
        val cleanBalance = if (isBn) {
            toBengaliDigits(formatIndianNumber(balanceAmount))
        } else {
            formatIndianNumber(balanceAmount)
        }

        val expectedType = if (isCreditMode) "CREDIT" else "DEBIT"
        val matchingTxAmount = lastTxAmount
            ?.takeIf { it > 0.0 && (lastTxType == null || lastTxType.equals(expectedType, ignoreCase = true)) }
            ?.let { amt ->
                if (isBn) toBengaliDigits(formatIndianNumber(amt)) else formatIndianNumber(amt)
            }

        val isReceivable = balanceAmount >= MoneyMath.BALANCE_EPSILON
        val isPayable = balanceAmount <= -MoneyMath.BALANCE_EPSILON

        val currentStatusText = when {
            isReceivable -> if (isBn) {
                "বর্তমান মোট বকেয়া: $currencySymbol $cleanBalance।"
            } else {
                "Current due balance: $currencySymbol $cleanBalance."
            }
            isPayable -> if (isBn) {
                "আমাদের কাছে আপনার অগ্রিম জমা: $currencySymbol $cleanBalance।"
            } else {
                "Your advance credit with us: $currencySymbol $cleanBalance."
            }
            else -> if (isBn) {
                "আপনার সব হিসাব বর্তমানে পরিশোধিত (বকেয়া: $currencySymbol ০)।"
            } else {
                "Your account is completely settled (Due: $currencySymbol 0)."
            }
        }

        return if (!isCreditMode) {
            if (isBn) {
                val primaryMsg = when {
                    isReceivable ->
                        "আসসালামু আলাইকুম, $customerName।\n$bnShopFrom বিনীত স্মরণ—আপনার বর্তমান বকেয়া $currencySymbol $cleanBalance। আপনার সুবিধামতো সময়ে পরিশোধ করার অনুরোধ রইল। ধন্যবাদ।$contactSuffix"
                    isPayable ->
                        "আসসালামু আলাইকুম, $customerName।\n$bnShopAt-এর হিসাব অনুযায়ী বর্তমানে আপনার কোনো বকেয়া নেই; বরং আমাদের কাছে আপনার $currencySymbol $cleanBalance অগ্রিম জমা রয়েছে। ধন্যবাদ।$contactSuffix"
                    else ->
                        "আসসালামু আলাইকুম, $customerName।\n$bnShopAt-এ আপনার সকল লেনদেন সম্পূর্ণ পরিশোধিত (বকেয়া: $currencySymbol ০)। আমাদের সাথে থাকার জন্য ধন্যবাদ!$contactSuffix"
                }

                val entryMsg = if (matchingTxAmount != null) {
                    "প্রিয় $customerName,\n$bnShopAt-এ আপনার হিসাবে $currencySymbol $matchingTxAmount নতুন বাকি যুক্ত হয়েছে।\n$currentStatusText$contactSuffix"
                } else {
                    "প্রিয় $customerName,\n$bnShopAt-এ আপনার হিসাব হালনাগাদ করা হয়েছে।\n$currentStatusText$contactSuffix"
                }

                val walletHint = if (currencySymbol.trim() == "৳") {
                    " চাইলে নগদ, বিকাশ বা নগদ অ্যাপে পরিশোধ করতে পারেন।"
                } else {
                    ""
                }
                val thirdTitleAndMsg = if (isReceivable) {
                    "জরুরি বকেয়া বার্তা" to
                        "সম্মানিত $customerName,\n$bnShopAt-এ আপনার বকেয়া $currencySymbol $cleanBalance দ্রুত পরিশোধ করলে খুব উপকার হয়।$walletHint সহযোগিতার জন্য আন্তরিক ধন্যবাদ।$contactSuffix"
                } else {
                    "হিসাবের সারসংক্ষেপ" to
                        "প্রিয় $customerName,\n$bnShopFrom আপনার সর্বশেষ হিসাব: $currentStatusText সাথে থাকার জন্য ধন্যবাদ।$contactSuffix"
                }

                val primaryTitle = when {
                    isReceivable -> "বকেয়া অনুরোধ"
                    isPayable -> "অগ্রিম জমা তথ্য"
                    else -> "হিসাব পরিশোধিত"
                }

                listOf(
                    primaryTitle to primaryMsg,
                    "নতুন বাকি রশিদ" to entryMsg,
                    thirdTitleAndMsg
                )
            } else {
                val primaryMsg = when {
                    isReceivable ->
                        "Hello $customerName,\nA polite reminder $enShopFrom: your current due balance is $currencySymbol $cleanBalance. Kindly clear it at your convenience. Thank you!$contactSuffix"
                    isPayable ->
                        "Hello $customerName,\nPer $enShopRecords, you have no due balance — you hold an advance credit of $currencySymbol $cleanBalance with us. Thank you!$contactSuffix"
                    else ->
                        "Hello $customerName,\nYour account $enShopAt is completely settled with zero balance ($currencySymbol 0). Thank you for your business!$contactSuffix"
                }

                val entryMsg = if (matchingTxAmount != null) {
                    "Dear $customerName,\nA new due of $currencySymbol $matchingTxAmount has been recorded $enShopAt.\n$currentStatusText$contactSuffix"
                } else {
                    "Dear $customerName,\nYour ledger account $enShopAt has been updated.\n$currentStatusText$contactSuffix"
                }

                val thirdTitleAndMsg = if (isReceivable) {
                    "Priority Reminder" to
                        "Dear $customerName,\nWe kindly request you to settle your pending balance of $currencySymbol $cleanBalance $enShopAt at the earliest. Thank you for your cooperation!$contactSuffix"
                } else {
                    "Account Summary" to
                        "Dear $customerName,\nLatest ledger summary $enShopFrom: $currentStatusText Thank you!$contactSuffix"
                }

                val primaryTitle = when {
                    isReceivable -> "Friendly Reminder"
                    isPayable -> "Credit Notice"
                    else -> "Account Settled"
                }

                listOf(
                    primaryTitle to primaryMsg,
                    "New Due Notice" to entryMsg,
                    thirdTitleAndMsg
                )
            }
        } else {
            if (isBn) {
                val paymentReceivedMsg = if (matchingTxAmount != null) {
                    "প্রিয় $customerName,\nআপনার দেওয়া $currencySymbol $matchingTxAmount ($bnShopAt) সাদরে গ্রহণ করা হয়েছে। ধন্যবাদ!\n$currentStatusText$contactSuffix"
                } else {
                    "প্রিয় $customerName,\n$bnShopAt-এ আপনার জমা ও পরিশোধের হিসাব হালনাগাদ করা হয়েছে। ধন্যবাদ!\n$currentStatusText$contactSuffix"
                }

                val secondTitleAndMsg = when {
                    isPayable ->
                        "অগ্রিম জমার হিসাব" to
                            "আসসালামু আলাইকুম, $customerName।\n$bnShopAt-এর হিসাব অনুযায়ী আমাদের কাছে আপনার $currencySymbol $cleanBalance জমা রয়েছে। প্রয়োজনমতো সমন্বয় বা পরিশোধ করা হবে। ধন্যবাদ।$contactSuffix"
                    isReceivable ->
                        "জমার পর অবশিষ্ট" to
                            "প্রিয় $customerName,\nসর্বশেষ জমার পর $bnShopAt-এ আপনার অবশিষ্ট বকেয়া $currencySymbol $cleanBalance। সুবিধামতো সময়ে বাকি অংশ পরিশোধ করার অনুরোধ রইল।$contactSuffix"
                    else ->
                        "সম্পূর্ণ পরিশোধিত" to
                            "প্রিয় $customerName,\nসম্পূর্ণ টাকা পরিশোধ হওয়ায় $bnShopAt-এ আপনার কোনো বকেয়া নেই ($currencySymbol ০)। আন্তরিক ধন্যবাদ!$contactSuffix"
                }

                val summaryMsg =
                    "প্রিয় $customerName,\n$bnShopFrom আপনার বর্তমান হিসাব: $currentStatusText আমাদের সাথে লেনদেনের জন্য ধন্যবাদ।$contactSuffix"

                listOf(
                    "জমা প্রাপ্তি রশিদ" to paymentReceivedMsg,
                    secondTitleAndMsg,
                    "হিসাবের সারসংক্ষেপ" to summaryMsg
                )
            } else {
                val paymentReceivedMsg = if (matchingTxAmount != null) {
                    "Dear $customerName,\nThank you! We received your payment of $currencySymbol $matchingTxAmount $enShopAt.\n$currentStatusText$contactSuffix"
                } else {
                    "Dear $customerName,\nYour payment records $enShopAt have been updated. Thank you!\n$currentStatusText$contactSuffix"
                }

                val secondTitleAndMsg = when {
                    isPayable ->
                        "Advance Credit Notice" to
                            "Hello $customerName,\nPer $enShopRecords, you have an advance credit of $currencySymbol $cleanBalance with us, which will be adjusted or settled promptly.$contactSuffix"
                    isReceivable ->
                        "Updated Balance" to
                            "Dear $customerName,\nFollowing your recent payment $enShopAt, your remaining due balance is $currencySymbol $cleanBalance. Thank you!$contactSuffix"
                    else ->
                        "Account Settled" to
                            "Dear $customerName,\nAll dues $enShopAt are cleared and your balance is $currencySymbol 0. Thank you for settling promptly!$contactSuffix"
                }

                val summaryMsg =
                    "Dear $customerName,\nLatest ledger summary $enShopFrom: $currentStatusText Thank you!$contactSuffix"

                listOf(
                    "Payment Receipt" to paymentReceivedMsg,
                    secondTitleAndMsg,
                    "Account Summary" to summaryMsg
                )
            }
        }
    }
}
