package com.patriziopezzilli.mypantry.core

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.round

object Money {
    @Volatile
    var chosenCode: String? = null

    val regionCode: String
        get() = try {
            Currency.getInstance(Locale.getDefault())?.currencyCode ?: "EUR"
        } catch (_: Exception) {
            "EUR"
        }

    val currencyCode: String
        get() = chosenCode ?: regionCode

    val symbol: String
        get() = symbol(currencyCode)

    fun symbol(code: String): String = try {
        Currency.getInstance(code).getSymbol(Locale.getDefault())
    } catch (_: Exception) {
        code
    }

    fun parse(text: String): Double? {
        if (text.trim().startsWith("-")) return null
        val cleaned = text.replace(',', '.').filter { it.isDigit() || it == '.' }
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value <= 0.0 || value >= 100_000.0) return null
        return round(value * 100.0) / 100.0
    }

    fun editable(value: Double?): String {
        if (value == null) return ""
        val nf = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
            isGroupingUsed = false
        }
        return nf.format(value)
    }

    fun format(value: Double, code: String = currencyCode): String {
        val nf = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
            try {
                currency = Currency.getInstance(code)
            } catch (_: Exception) {
            }
        }
        return nf.format(value)
    }

    fun formatShort(value: Double, code: String = currencyCode): String {
        if (value >= 10.0) {
            val nf = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
                try {
                    currency = Currency.getInstance(code)
                } catch (_: Exception) {
                }
                maximumFractionDigits = 0
                minimumFractionDigits = 0
            }
            return nf.format(value)
        }
        return format(value, code)
    }
}
