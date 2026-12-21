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
                appSubtitle = if (isInd) "ব্যক্তিগত ও সবার লেনদেনের হিসাব" else "ডিজিটাল ব্যবসা ও বাকি খাতা",
                tabDashboard = "খাতা",
                tabHistory = "ইতিহাস",
                tabSettings = "সেটিংস",
                totalReceivable = "মোট পাবেন",
                totalPayable = "মোট দেবেন",
                netBalance = "মোট ব্যালেন্স",
                receivableBadge = "পাবেন",
                payableBadge = "দেবেন",
                settledBadge = "পরিশোধিত",
                debitTitle = if (isInd) "দিয়েছি" else "বাকি দিলাম",
                debitShort = if (isInd) "দিয়েছি" else "বাকি",
                creditTitle = if (isInd) "পেয়েছি" else "জমা পেলাম",
                creditShort = if (isInd) "পেয়েছি" else "জমা",
                addCustomer = if (isInd) "নতুন ব্যক্তি / প্রতিষ্ঠান" else "নতুন কাস্টমার / পার্টি",
                importContact = "ফোন কন্টাক্ট থেকে নিন",
                customerNameLabel = if (isInd) "ব্যক্তি বা প্রতিষ্ঠানের নাম" else "কাস্টমার বা পার্টির নাম",
                phoneNumberLabel = "মোবাইল নম্বর",
                addressLabel = "ঠিকানা বা নোট (ঐচ্ছিক)",
                partyTypeCustomer = if (isInd) "ব্যক্তি / বন্ধু" else "কাস্টমার",
                partyTypeSupplier = if (isInd) "দোকান / ব্যবসা" else "সাপ্লায়ার",
                searchPlaceholder = "নাম বা মোবাইল নম্বর দিয়ে খুঁজুন...",
                filterAll = if (isInd) "সব হিসাব" else "সব পার্টি",
                filterReceivable = if (isInd) "পাব" else "পাবেন (বাকি)",
                filterPayable = if (isInd) "দেব" else "দেবেন",
                filterSupplier = if (isInd) "দোকান / ব্যবসা" else "সাপ্লায়ার",
                addEntryButton = "নতুন হিসাব এন্ট্রি",
                amountLabel = "টাকার পরিমাণ",
                categoryLabel = "খাত / ক্যাটাগরি নির্বাচন করুন",
                paymentMethodLabel = "পেমেন্ট মাধ্যম",
                noteLabel = if (isInd) "বিবরণ বা নোট লিখুন (ঐচ্ছিক)" else "বিবরণ বা পণ্যের তালিকা লিখুন",
                attachReceiptLabel = if (isInd) "রশিদ বা ছবি যুক্ত করুন (ঐচ্ছিক)" else "ভাউচার বা রশিদের ছবি যুক্ত করুন",
                cameraReceiptButton = "ক্যামেরায় ছবি তুলুন",
                galleryReceiptButton = "গ্যালারি থেকে নিন",
                saveButton = "হিসাব সেভ করুন",
                cancelButton = "বাতিল",
                deleteButton = "মুছে ফেলুন",
                callDirect = "কল করুন",
                smsReminder = if (isInd) "মেসেজ" else "তাগাদা মেসেজ",
                smsTemplateSheetTitle = if (isInd) "হিসাবের মেসেজ" else "মেসেজ ও রিমাইন্ডার",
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
                noTransactionsEmptyDesc = if (isInd) {
                    "'দিয়েছি' অথবা 'পেয়েছি' বাটনে চেপে প্রথম হিসাব লিখুন।"
                } else {
                    "'বাকি দিলাম' অথবা 'জমা পেলাম' বাটনে চেপে প্রথম হিসাব লিখুন।"
                },
                quickNewEntry = "দ্রুত হিসাব যোগ",
                selectCustomerLabel = if (isInd) "ব্যক্তি বা প্রতিষ্ঠান নির্বাচন করুন" else "কাস্টমার নির্বাচন করুন",
                dateTimeLabel = "সময় ও তারিখ",
                receiptAttachedBadge = if (isInd) "ছবি / রশিদ যুক্ত" else "রশিদ যুক্ত আছে",
                viewReceiptTitle = if (isInd) "সংযুক্ত রশিদ / ছবি" else "ভাউচার / রশিদের ছবি",
                closeButton = "বন্ধ করুন",
                balanceAfterTxLabel = "হিসাব শেষে দেনা/পাওনা"
            )
        } else {
            AppStrings(
                isBn = false,
                isIndividual = isInd,
                appTitle = "TK Pro",
                appSubtitle = if (isInd) "Personal & Shared Money Tracker" else "Digital Business Ledger",
                tabDashboard = "Ledger",
                tabHistory = "History",
                tabSettings = "Settings",
                totalReceivable = "Total Receivable",
                totalPayable = "Total Payable",
                netBalance = "Net Balance",
                receivableBadge = "Receivable",
                payableBadge = "Payable",
                settledBadge = "Settled",
                debitTitle = "You Gave",
                debitShort = "You Gave",
                creditTitle = "You Got",
                creditShort = "You Got",
                addCustomer = if (isInd) "Add Person / Business" else "Add Customer / Party",
                importContact = "Pick from Contacts",
                customerNameLabel = if (isInd) "Person or Business Name" else "Customer or Party Name",
                phoneNumberLabel = "Mobile Number",
                addressLabel = "Address or Note (Optional)",
                partyTypeCustomer = if (isInd) "Person" else "Customer",
                partyTypeSupplier = if (isInd) "Shop / Business" else "Supplier",
                searchPlaceholder = "Search by name or phone...",
                filterAll = if (isInd) "All Accounts" else "All Parties",
                filterReceivable = if (isInd) "To Receive" else "Receivable",
                filterPayable = if (isInd) "To Pay" else "Payable",
                filterSupplier = if (isInd) "Shops" else "Suppliers",
                addEntryButton = "Add Ledger Entry",
                amountLabel = "Amount",
                categoryLabel = "Select Category",
                paymentMethodLabel = "Payment Method",
                noteLabel = if (isInd) "Add a note (optional)" else "Notes or Item Details",
                attachReceiptLabel = if (isInd) "Attach Photo or Receipt" else "Attach Receipt / Voucher Photo",
                cameraReceiptButton = "Take Camera Photo",
                galleryReceiptButton = "Pick from Gallery",
                saveButton = "Save Entry",
                cancelButton = "Cancel",
                deleteButton = "Delete",
                callDirect = "Direct Call",
                smsReminder = if (isInd) "Message" else "Send Message",
                smsTemplateSheetTitle = if (isInd) "Account Messages" else "Messages & Reminders",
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
                noTransactionsEmptyDesc = "Tap 'You Gave' or 'You Got' to record your first entry.",
                quickNewEntry = "Quick Ledger Entry",
                selectCustomerLabel = if (isInd) "Select Person or Business" else "Select Customer",
                dateTimeLabel = "Timestamp",
                receiptAttachedBadge = if (isInd) "Photo Attached" else "Receipt Attached",
                viewReceiptTitle = if (isInd) "Attached Photo / Receipt" else "Attached Receipt / Voucher",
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

    fun formatPhoneDisplay(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val bnDigits = "০১২৩৪৫৬৭৮৯"
        val asciiDigits = buildString {
            for (ch in trimmed) {
                val bnIdx = bnDigits.indexOf(ch)
                if (bnIdx >= 0) {
                    append(('0' + bnIdx))
                } else if (ch in '0'..'9') {
                    append(ch)
                }
            }
        }
        val normalized = when {
            asciiDigits.startsWith("008801") && asciiDigits.length == 15 -> asciiDigits.substring(2)
            asciiDigits.startsWith("8801") && asciiDigits.length == 13 -> asciiDigits
            asciiDigits.startsWith("01") && asciiDigits.length == 11 -> "880" + asciiDigits.substring(1)
            asciiDigits.length == 10 && asciiDigits[0] == '1' && asciiDigits[1] in '3'..'9' -> "880$asciiDigits"
            else -> ""
        }
        return if (normalized.length == 13 && normalized.startsWith("8801")) {
            "+880 ${normalized.substring(3, 7)}-${normalized.substring(7)}"
        } else {
            trimmed
        }
    }

    fun defaultSuggestedCategories(isBn: Boolean, isIndividual: Boolean): List<String> {
        return when {
            isIndividual && isBn -> listOf("ধার", "পরিশোধ", "ফেরত", "বাকি", "অগ্রিম", "খরচ", "ভাড়া / বিল", "অন্যান্য")
            isIndividual && !isBn -> listOf("Loan", "Repayment", "Return", "Due", "Advance", "Expense", "Rent / Bills", "Other")
            !isIndividual && isBn -> listOf("বাকি", "পরিশোধ", "ফেরত", "ধার", "অগ্রিম", "পাইকারি", "বেতন", "পরিবহন")
            else -> listOf("Due", "Repayment", "Return", "Loan", "Advance", "Wholesale", "Salary", "Transport")
        }
    }

    fun localizeCategory(raw: String, isBn: Boolean): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return when (trimmed.lowercase(Locale.ROOT)) {
            "ধার", "ব্যক্তিগত ধার", "loan", "personal loan" -> if (isBn) "ধার" else "Loan"
            "পরিশোধ", "বকেয়া আদায়", "বকেয়া আদায়", "বাকি পরিশোধ", "repayment", "due payment" -> if (isBn) "পরিশোধ" else "Repayment"
            "ফেরত", "return", "refund", "return / refund" -> if (isBn) "ফেরত" else "Return"
            "বাকি", "বাকিতে বিক্রি", "due", "credit sale" -> if (isBn) "বাকি" else "Due"
            "অগ্রিম", "advance", "cash advance" -> if (isBn) "অগ্রিম" else "Advance"
            "খরচ", "দৈনন্দিন খরচ", "expense", "daily expense" -> if (isBn) "খরচ" else "Expense"
            "ভাড়া / বিল", "ভাড়া / বিল", "বাসা ভাড়া / বিল", "বাসা ভাড়া / বিল", "rent / bills", "rent & bills" -> if (isBn) "ভাড়া / বিল" else "Rent / Bills"
            "শেয়ার খরচ", "শেয়ার খরচ", "shared split" -> if (isBn) "শেয়ার খরচ" else "Shared Split"
            "দোকানের হিসাব", "shop purchase" -> if (isBn) "দোকানের হিসাব" else "Shop Purchase"
            "পাইকারি", "wholesale" -> if (isBn) "পাইকারি" else "Wholesale"
            "বেতন", "salary" -> if (isBn) "বেতন" else "Salary"
            "পরিবহন", "transport" -> if (isBn) "পরিবহন" else "Transport"
            "অন্যান্য", "other" -> if (isBn) "অন্যান্য" else "Other"
            else -> trimmed
        }
    }

    fun mergeCategories(customCategories: List<String>, isBn: Boolean, isIndividual: Boolean): List<String> {
        val seen = linkedSetOf<String>()
        val result = mutableListOf<String>()
        fun addUnique(candidate: String) {
            val localized = localizeCategory(candidate, isBn)
            if (localized.isBlank()) return
            val key = localized.lowercase(Locale.ROOT)
            if (seen.add(key)) {
                result.add(localized)
            }
        }
        defaultSuggestedCategories(isBn, isIndividual).forEach(::addUnique)
        customCategories.forEach(::addUnique)
        return result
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
        lastTxType: String? = null,
        isIndividual: Boolean = false
    ): List<Pair<String, String>> {
        val cleanSender = businessName.trim()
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

        if (isIndividual) {
            val fromLabelBn = if (cleanSender.isNotEmpty()) " — $cleanSender" else ""
            val fromLabelEn = if (cleanSender.isNotEmpty()) " — $cleanSender" else ""
            return if (!isCreditMode) {
                if (isBn) {
                    val friendly = when {
                        isReceivable ->
                            "আসসালামু আলাইকুম $customerName,\nআমাদের হিসাব অনুযায়ী আপনার কাছে আমার $currencySymbol $cleanBalance পাওনা রয়েছে। আপনার সুবিধামতো সময়ে দিলে ভালো হয়। ধন্যবাদ!$fromLabelBn$contactSuffix"
                        isPayable ->
                            "আসসালামু আলাইকুম $customerName,\nআমাদের হিসাব অনুযায়ী উল্টো আমার কাছেই আপনার $currencySymbol $cleanBalance জমা/পাওনা রয়েছে। প্রয়োজনমতো সমন্বয় করে নেব।$fromLabelBn$contactSuffix"
                        else ->
                            "আসসালামু আলাইকুম $customerName,\nআমাদের সব হিসাব এখন সমান/পরিশোধিত ($currencySymbol ০)। ধন্যবাদ!$fromLabelBn$contactSuffix"
                    }
                    val update = if (matchingTxAmount != null) {
                        "প্রিয় $customerName,\nআমাদের shared হিসাবে নতুন $currencySymbol $matchingTxAmount (দিয়েছি) যুক্ত হয়েছে। বর্তমান অবস্থা: ${if (isReceivable) "পাওনা $currencySymbol $cleanBalance" else if (isPayable) "আপনার পাওনা $currencySymbol $cleanBalance" else "পরিশোধিত"}।$fromLabelBn$contactSuffix"
                    } else {
                        "প্রিয় $customerName,\nআমাদের হিসাবটা হালনাগাদ করা হয়েছে। বর্তমান ব্যালেন্স: $currencySymbol $cleanBalance।$fromLabelBn$contactSuffix"
                    }
                    val summary = "হাই $customerName,\nআমাদের সর্বশেষ হিসাবের সারসংক্ষেপ: ${when {
                        isReceivable -> "আমার পাওনা $currencySymbol $cleanBalance"
                        isPayable -> "আপনার পাওনা $currencySymbol $cleanBalance"
                        else -> "সব হিসাব পরিশোধিত ($currencySymbol ০)"
                    }}।$fromLabelBn$contactSuffix"
                    listOf(
                        (if (isReceivable) "সৌজন্যমূলক মেসেজ" else if (isPayable) "জমার তথ্য" else "হিসাব সমান") to friendly,
                        "নতুন এন্ট্রি আপডেট" to update,
                        "হিসাবের সারসংক্ষেপ" to summary
                    )
                } else {
                    val friendly = when {
                        isReceivable ->
                            "Hi $customerName,\nJust a quick note from our shared tracker — the current balance you owe me is $currencySymbol $cleanBalance. No rush, whenever it's convenient. Thanks!$fromLabelEn$contactSuffix"
                        isPayable ->
                            "Hi $customerName,\nJust checking in — I currently owe you $currencySymbol $cleanBalance in our shared tracker. Let me know anytime you want to settle up.$fromLabelEn$contactSuffix"
                        else ->
                            "Hi $customerName,\nEverything in our shared tracker is all settled up ($currencySymbol 0). Thanks!$fromLabelEn$contactSuffix"
                    }
                    val update = if (matchingTxAmount != null) {
                        "Hi $customerName,\nI added a new entry of $currencySymbol $matchingTxAmount to our shared tracker. Current balance: ${if (isReceivable) "you owe $currencySymbol $cleanBalance" else if (isPayable) "I owe $currencySymbol $cleanBalance" else "settled"}.$fromLabelEn$contactSuffix"
                    } else {
                        "Hi $customerName,\nOur shared tracker has been updated. Current balance: $currencySymbol $cleanBalance.$fromLabelEn$contactSuffix"
                    }
                    val summary = "Hi $customerName,\nQuick summary of our shared tracker: ${when {
                        isReceivable -> "Balance due to me is $currencySymbol $cleanBalance"
                        isPayable -> "Balance due to you is $currencySymbol $cleanBalance"
                        else -> "All settled ($currencySymbol 0)"
                    }}.$fromLabelEn$contactSuffix"
                    listOf(
                        (if (isReceivable) "Friendly Note" else if (isPayable) "Balance Info" else "All Settled") to friendly,
                        "New Entry Update" to update,
                        "Quick Summary" to summary
                    )
                }
            } else {
                if (isBn) {
                    val gotMsg = if (matchingTxAmount != null) {
                        "প্রিয় $customerName,\nআপনার কাছ থেকে $currencySymbol $matchingTxAmount পেয়েছি। অনেক ধন্যবাদ! ${when {
                            isReceivable -> "এখন বাকি পাওনা: $currencySymbol $cleanBalance।"
                            isPayable -> "এখন আমার কাছে আপনার জমা: $currencySymbol $cleanBalance।"
                            else -> "আমাদের হিসাব সম্পূর্ণ পরিশোধিত!"
                        }}$fromLabelBn$contactSuffix"
                    } else {
                        "প্রিয় $customerName,\nআমাদের জমার হিসাব হালনাগাদ করা হয়েছে। বর্তমান অবস্থা: $currencySymbol $cleanBalance।$fromLabelBn$contactSuffix"
                    }
                    val statusMsg = when {
                        isPayable -> "প্রিয় $customerName,\nবর্তমানে আমার কাছে আপনার $currencySymbol $cleanBalance রয়েছে। সুবিধামতো সমন্বয় বা পরিশোধ করে দেব।$fromLabelBn$contactSuffix"
                        isReceivable -> "প্রিয় $customerName,\nসর্বশেষ পাওয়ার পর এখনও $currencySymbol $cleanBalance বাকি আছে। ধন্যবাদ!$fromLabelBn$contactSuffix"
                        else -> "প্রিয় $customerName,\nসব টাকা সমন্বয় হয়ে হিসাব পরিশোধিত ($currencySymbol ০)। ধন্যবাদ!$fromLabelBn$contactSuffix"
                    }
                    listOf(
                        "প্রাপ্তি নিশ্চিতকরণ" to gotMsg,
                        "বর্তমান অবস্থা" to statusMsg,
                        "হিসাবের সারসংক্ষেপ" to "প্রিয় $customerName,\nআমাদের সর্বশেষ হিসাব: $currencySymbol $cleanBalance (${if (isReceivable) "পাওনা" else if (isPayable) "দেনা" else "পরিশোধিত"})।$fromLabelBn$contactSuffix"
                    )
                } else {
                    val gotMsg = if (matchingTxAmount != null) {
                        "Hi $customerName,\nGot $currencySymbol $matchingTxAmount from you — thanks! ${when {
                            isReceivable -> "Remaining balance: $currencySymbol $cleanBalance."
                            isPayable -> "I now hold $currencySymbol $cleanBalance in your favor."
                            else -> "We're completely settled up!"
                        }}$fromLabelEn$contactSuffix"
                    } else {
                        "Hi $customerName,\nOur shared tracker has been updated with your payment. Current balance: $currencySymbol $cleanBalance.$fromLabelEn$contactSuffix"
                    }
                    val statusMsg = when {
                        isPayable -> "Hi $customerName,\nI currently owe you $currencySymbol $cleanBalance in our shared tracker. I'll adjust or pay it back soon.$fromLabelEn$contactSuffix"
                        isReceivable -> "Hi $customerName,\nAfter the latest update, $currencySymbol $cleanBalance remains. Thanks!$fromLabelEn$contactSuffix"
                        else -> "Hi $customerName,\nAll settled up ($currencySymbol 0). Thanks!$fromLabelEn$contactSuffix"
                    }
                    listOf(
                        "Payment Confirmed" to gotMsg,
                        "Updated Status" to statusMsg,
                        "Quick Summary" to "Hi $customerName,\nLatest shared balance: $currencySymbol $cleanBalance (${if (isReceivable) "to receive" else if (isPayable) "to pay" else "settled"}).$fromLabelEn$contactSuffix"
                    )
                }
            }
        }

        val bnShopAt = if (cleanSender.isNotEmpty()) "‘$cleanSender’" else "আমাদের হিসাবে"
        val bnShopFrom = if (cleanSender.isNotEmpty()) "‘$cleanSender’-এর পক্ষ থেকে" else "আমাদের পক্ষ থেকে"
        val enShopAt = if (cleanSender.isNotEmpty()) "at $cleanSender" else "with us"
        val enShopFrom = if (cleanSender.isNotEmpty()) "from $cleanSender" else "from us"
        val enShopRecords = if (cleanSender.isNotEmpty()) "$cleanSender records" else "our records"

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
