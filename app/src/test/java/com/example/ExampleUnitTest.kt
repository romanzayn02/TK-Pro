package com.example

import com.example.data.GoogleDocsSyncService
import com.example.data.MoneyMath
import com.example.ui.LocalizationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class ExampleUnitTest {

    @Test
    fun `money math validates finite positive amounts within cap`() {
        assertTrue(MoneyMath.isValidPositiveAmount(0.01))
        assertTrue(MoneyMath.isValidPositiveAmount(5000.0))
        assertTrue(MoneyMath.isValidPositiveAmount(MoneyMath.MAX_AMOUNT))

        assertFalse(MoneyMath.isValidPositiveAmount(0.0))
        assertFalse(MoneyMath.isValidPositiveAmount(-10.0))
        assertFalse(MoneyMath.isValidPositiveAmount(Double.NaN))
        assertFalse(MoneyMath.isValidPositiveAmount(Double.POSITIVE_INFINITY))
        assertFalse(MoneyMath.isValidPositiveAmount(Double.NEGATIVE_INFINITY))
        assertFalse(MoneyMath.isValidPositiveAmount(MoneyMath.MAX_AMOUNT + 1.0))
    }

    @Test
    fun `money math preserves exact decimal currency precision`() {
        assertEquals(0.3, MoneyMath.addExact(0.1, 0.2), 0.0)
        assertEquals(99.99, MoneyMath.subtractExact(100.0, 0.01), 0.0)
        assertEquals(0.3, MoneyMath.sumExact(listOf(0.1, 0.2)), 0.0)
        assertEquals(12.35, MoneyMath.roundCurrency(12.345), 0.0)
        assertEquals(0.0, MoneyMath.roundCurrency(Double.NaN), 0.0)
    }

    @Test
    fun `money math normalizes tx types and sanitizes decimal input`() {
        assertEquals("DEBIT", MoneyMath.normalizeTxType(" debit "))
        assertEquals("CREDIT", MoneyMath.normalizeTxType("CREDIT"))
        assertEquals("CREDIT", MoneyMath.normalizeTxType("credit"))
        assertNull(MoneyMath.normalizeTxType("UNKNOWN"))
        assertNull(MoneyMath.normalizeTxType(null))

        assertEquals("1234.56", MoneyMath.sanitizeDecimalInput("১২৩৪.৫৬৭"))
        assertEquals("0012.34", MoneyMath.sanitizeDecimalInput("00a1b2.3.4"))
        assertEquals("12345678901", MoneyMath.sanitizeDecimalInput("123456789012345"))

        assertEquals(1234.56, MoneyMath.parsePositiveDecimalOrNull("১২৩৪.৫৬") ?: 0.0, 0.0)
        assertNull(MoneyMath.parsePositiveDecimalOrNull("0"))
        assertNull(MoneyMath.parsePositiveDecimalOrNull("abc"))

        assertEquals("500", MoneyMath.formatPlainAmountInput(500.0))
        assertEquals("123.45", MoneyMath.formatPlainAmountInput(123.45))
        assertEquals("", MoneyMath.formatPlainAmountInput(Double.NaN))
        assertEquals("", MoneyMath.formatPlainAmountInput(0.0))
    }

    @Test
    fun `localization provider formats South Asian lakh grouping and is thread safe`() {
        assertEquals("0", LocalizationProvider.formatIndianNumber(0.0))
        assertEquals("999", LocalizationProvider.formatIndianNumber(999.0))
        assertEquals("1,000", LocalizationProvider.formatIndianNumber(1000.0))
        assertEquals("1,00,000", LocalizationProvider.formatIndianNumber(100000.0))
        assertEquals("1,23,45,678.5", LocalizationProvider.formatIndianNumber(12345678.5))
        assertEquals("৳ ১,০০,০০০", LocalizationProvider.formatAmount(100000.0, "৳", useBengaliDigits = true))

        val executor = Executors.newFixedThreadPool(8)
        try {
            val tasks = (1..200).map { i ->
                Callable {
                    val value = i * 1000.25
                    LocalizationProvider.formatIndianNumber(value)
                }
            }
            val futures = executor.invokeAll(tasks)
            futures.forEachIndexed { index, future ->
                val expected = LocalizationProvider.formatIndianNumber((index + 1) * 1000.25)
                assertEquals(expected, future.get())
            }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `localization handles case insensitive EN and has zero Bengali chars in all English strings`() {
        val bengaliRegex = Regex("[\\u0980-\\u09FF]")
        val modes = listOf("BUSINESS", "INDIVIDUAL")
        val langs = listOf("en", "EN", "En")

        for (lang in langs) {
            for (mode in modes) {
                val strings = LocalizationProvider.getStrings(lang, mode)
                assertFalse(strings.isBn)
                for (field in strings.javaClass.declaredFields) {
                    if (field.type == String::class.java) {
                        field.isAccessible = true
                        val value = field.get(strings) as String
                        assertFalse(
                            "Unexpected Bengali char in ${field.name} ($lang/$mode): $value",
                            bengaliRegex.containsMatchIn(value)
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `bengali SMS templates localize owner phone digits`() {
        val templates = LocalizationProvider.generateBengaliSmsTemplates(
            customerName = "করিম",
            balanceAmount = 2500.0,
            currencySymbol = "৳",
            businessName = "ভাই ভাই স্টোর",
            ownerPhone = "01712345678",
            isBn = true
        )
        assertTrue(templates.isNotEmpty())
        assertTrue(templates.all { it.second.contains("০১৭১২৩৪৫৬৭৮") })
        assertTrue(templates.none { it.second.contains("01712345678") })
    }

    @Test
    fun `drive ID extractors accept valid IDs and URLs and reject path traversal`() {
        val sampleId = "1AbCdEfGhIjKlMnOpQrStUvWxYz012345"
        assertEquals(
            sampleId,
            GoogleDocsSyncService.extractDocIdFromInput("https://docs.google.com/document/d/$sampleId/edit")
        )
        assertEquals(
            sampleId,
            GoogleDocsSyncService.extractSheetIdFromInput("https://docs.google.com/spreadsheets/d/$sampleId/edit#gid=0")
        )
        assertEquals(
            sampleId,
            GoogleDocsSyncService.extractDriveFileIdFromInput("https://drive.google.com/open?id=$sampleId")
        )
        assertEquals(sampleId, GoogleDocsSyncService.extractDocIdFromInput(sampleId))

        // Path traversal, query tampering, spaces, or too-short IDs must be rejected
        assertEquals("", GoogleDocsSyncService.extractDocIdFromInput("../etc/passwd"))
        assertEquals("", GoogleDocsSyncService.extractDocIdFromInput("$sampleId?fields=hack"))
        assertEquals("", GoogleDocsSyncService.extractSheetIdFromInput("../../1AbCdEfGhIj"))
        assertEquals("", GoogleDocsSyncService.extractDriveFileIdFromInput("short"))
    }

    @Test
    fun `normalizeDocJsonText preserves Bengali ZWNJ and ZWJ while stripping BOM and smart quotes`() {
        val input = "\uFEFF\u201Cর\u200D্য\u200Cাব\u201D\\u200B"
        val normalized = GoogleDocsSyncService.normalizeDocJsonText(input)
        assertEquals("\"র\u200D্য\u200Cাব\"", normalized)
        assertTrue(normalized.contains('\u200D'))
        assertTrue(normalized.contains('\u200C'))
        assertFalse(normalized.contains('\uFEFF'))
    }
}
