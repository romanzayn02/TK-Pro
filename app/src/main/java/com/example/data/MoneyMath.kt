package com.example.data

import java.math.BigDecimal
import java.math.RoundingMode

object MoneyMath {
    const val MAX_AMOUNT: Double = 1_000_000_000_000.0
    const val BALANCE_EPSILON: Double = 0.01

    fun isValidPositiveAmount(amount: Double): Boolean {
        if (!amount.isFinite() || amount <= 0.0 || amount > MAX_AMOUNT) return false
        return roundCurrency(amount) > 0.0
    }

    fun roundCurrency(value: Double): Double {
        if (!value.isFinite()) return 0.0
        return BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun sumExact(values: Iterable<Double>): Double {
        var total = BigDecimal.ZERO
        for (value in values) {
            if (value.isFinite()) {
                total = total.add(BigDecimal.valueOf(value))
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun subtractExact(a: Double, b: Double): Double {
        val bdA = if (a.isFinite()) BigDecimal.valueOf(a) else BigDecimal.ZERO
        val bdB = if (b.isFinite()) BigDecimal.valueOf(b) else BigDecimal.ZERO
        return bdA.subtract(bdB).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun addExact(a: Double, b: Double): Double {
        val bdA = if (a.isFinite()) BigDecimal.valueOf(a) else BigDecimal.ZERO
        val bdB = if (b.isFinite()) BigDecimal.valueOf(b) else BigDecimal.ZERO
        return bdA.add(bdB).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun normalizeTxType(raw: String?): String? {
        return when (raw?.trim()?.uppercase()) {
            "DEBIT" -> "DEBIT"
            "CREDIT" -> "CREDIT"
            else -> null
        }
    }

    fun normalizeBengaliDigitsToAscii(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '০'..'৯') {
                sb.append(('0'.code + (ch.code - '০'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun sanitizeDecimalInput(input: String, maxIntegerDigits: Int = 11): String {
        val normalized = normalizeBengaliDigitsToAscii(input)
        val sb = StringBuilder(normalized.length)
        var hasDot = false
        var integerCount = 0
        var decimalCount = 0
        for (ch in normalized) {
            when {
                ch in '0'..'9' -> {
                    if (hasDot) {
                        if (decimalCount < 2) {
                            sb.append(ch)
                            decimalCount++
                        }
                    } else if (integerCount < maxIntegerDigits) {
                        sb.append(ch)
                        integerCount++
                    }
                }
                ch == '.' && !hasDot -> {
                    if (sb.isEmpty()) {
                        sb.append('0')
                        integerCount = 1
                    }
                    sb.append('.')
                    hasDot = true
                }
            }
        }
        return sb.toString()
    }

    fun parsePositiveDecimalOrNull(input: String): Double? {
        val trimmed = normalizeBengaliDigitsToAscii(input).trim()
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.toBigDecimalOrNull() ?: return null
        val doubleVal = parsed.setScale(2, RoundingMode.HALF_UP).toDouble()
        return doubleVal.takeIf { isValidPositiveAmount(it) }
    }

    fun formatPlainAmountInput(value: Double): String {
        if (!value.isFinite() || value <= 0.0) return ""
        val rounded = BigDecimal.valueOf(roundCurrency(value))
        val stripped = rounded.stripTrailingZeros()
        return if (stripped.scale() < 0) {
            stripped.setScale(0).toPlainString()
        } else {
            stripped.toPlainString()
        }
    }
}
