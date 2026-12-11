package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import com.example.data.MoneyMath

object IntentHelpers {

    fun normalizeBdWhatsAppDigits(rawPhone: String): String {
        val digitsOnly = MoneyMath.normalizeBengaliDigitsToAscii(rawPhone).filter { it.isDigit() }
        return when {
            digitsOnly.startsWith("00") -> digitsOnly.drop(2)
            digitsOnly.startsWith("880") -> digitsOnly
            digitsOnly.startsWith("01") && digitsOnly.length == 11 -> "88$digitsOnly"
            digitsOnly.startsWith("1") && digitsOnly.length == 10 -> "880$digitsOnly"
            else -> digitsOnly
        }
    }

    fun safeLaunchDialer(
        context: Context,
        rawPhone: String,
        onUnavailable: () -> Unit = {}
    ) {
        val cleanPhone = rawPhone.trim()
        if (cleanPhone.isEmpty()) {
            onUnavailable()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleanPhone)}"))
            context.startActivity(intent)
        } catch (_: Exception) {
            onUnavailable()
        }
    }

    fun safeLaunchUrl(
        context: Context,
        url: String,
        onUnavailable: () -> Unit = {}
    ) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (_: Exception) {
            onUnavailable()
        }
    }

    fun safeLaunchShareText(
        context: Context,
        text: String,
        chooserTitle: String,
        onUnavailable: () -> Unit = {}
    ) {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
        } catch (_: Exception) {
            onUnavailable()
        }
    }

    fun safeLaunchWhatsApp(
        context: Context,
        rawPhone: String,
        message: String,
        chooserTitle: String,
        onUnavailable: () -> Unit = {}
    ) {
        val normalized = normalizeBdWhatsAppDigits(rawPhone)
        val encodedText = Uri.encode(message)
        val uri = if (normalized.length >= 8) {
            Uri.parse("https://wa.me/$normalized?text=$encodedText")
        } else {
            Uri.parse("https://wa.me/?text=$encodedText")
        }

        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                val pkgIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(pkg)
                }
                context.startActivity(pkgIntent)
                return
            } catch (_: Exception) {
            }
        }

        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            return
        } catch (_: Exception) {
        }

        safeLaunchShareText(context, message, chooserTitle, onUnavailable)
    }

    fun <I> ActivityResultLauncher<I>.safeLaunch(
        input: I,
        onBeforeLaunch: () -> Unit = {},
        onUnavailable: () -> Unit = {}
    ) {
        onBeforeLaunch()
        try {
            launch(input)
        } catch (_: Exception) {
            onUnavailable()
        }
    }
}
