package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.core.intake.FoodKind
import com.patriziopezzilli.mypantry.core.intake.ProductClassifier
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.min

object CO2Estimate {
    const val MAX_KILOGRAMS = 5.0
    const val MINIMUM_SHOWN = 0.1

    private val keywords: List<Pair<List<String>, Double>> = listOf(
        listOf("manzo", "vitello", "bovino", "hamburger", "beef", "veal", "bistecca", "steak") to 60.0,
        listOf("agnello", "lamb") to 39.7,
        listOf("maiale", "pork", "salsiccia", "sausage", "prosciutto", "ham ", "bacon", "pancetta") to 12.3,
        listOf("pollo", "tacchino", "chicken", "turkey") to 9.9,
        listOf("burro", "butter") to 12.0,
        listOf("formagg", "cheese", "parmigiano", "grana", "pecorino", "mozzarella", "parmesan") to 23.9,
        listOf("cioccolat", "chocolate") to 19.0,
        listOf("caffe", "coffee") to 28.5,
        listOf("riso", "rice") to 4.5
    )

    private fun defaults(kind: FoodKind?): Pair<Double, Double> = when (kind) {
        FoodKind.MEAT -> 20.0 to 0.4
        FoodKind.FISH -> 13.6 to 0.3
        FoodKind.DELI -> 12.0 to 0.15
        FoodKind.DAIRY -> 3.2 to 0.5
        FoodKind.EGGS -> 4.7 to 0.36
        FoodKind.VEGETABLES -> 0.5 to 0.5
        FoodKind.FRUIT -> 1.0 to 0.7
        FoodKind.BAKERY -> 1.6 to 0.4
        FoodKind.DRY_GOODS -> 2.0 to 0.5
        FoodKind.CANNED -> 2.0 to 0.4
        FoodKind.FROZEN -> 3.0 to 0.45
        FoodKind.DRINKS -> 1.0 to 1.0
        FoodKind.SWEETS -> 4.0 to 0.2
        FoodKind.NON_FOOD -> 0.0 to 0.0
        null -> 2.0 to 0.4
    }

    fun text(kilograms: Double, locale: Locale = Locale.getDefault()): String {
        val nf = NumberFormat.getNumberInstance(locale).apply {
            val digits = if (kilograms < 10.0) 1 else 0
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }
        return nf.format(kilograms)
    }

    fun kilograms(name: String, quantity: String?): Double {
        val kind = ProductClassifier.kind(name)
        if (kind == FoodKind.NON_FOOD) return 0.0
        val defaults = defaults(kind)
        val weight = weightKg(quantity) ?: defaults.second
        return min(factor(name) * weight, MAX_KILOGRAMS)
    }

    fun factor(name: String): Double {
        val normalized = " " + PantrySearch.normalize(name).lowercase() + " "
        for ((kws, perKg) in keywords) {
            if (kws.any { normalized.contains(" " + PantrySearch.normalize(it).lowercase()) }) {
                return perKg
            }
        }
        return defaults(ProductClassifier.kind(name)).first
    }

    private val weightRegex = Regex("""(?:(\d+)\s*[x×]\s*)?(\d+(?:\.\d+)?)\s*(kg|g|gr|ml|cl|l|lt)\b""")

    fun weightKg(quantity: String?): Double? {
        if (quantity.isNullOrBlank()) return null
        val text = quantity.lowercase().replace(',', '.')
        val match = weightRegex.find(text) ?: return null
        val count = match.groupValues[1].toDoubleOrNull() ?: 1.0
        val amount = match.groupValues[2].toDoubleOrNull() ?: return null
        val perUnit = when (match.groupValues[3]) {
            "kg", "l", "lt" -> amount
            "cl" -> amount / 100.0
            else -> amount / 1000.0
        }
        val total = count * perUnit
        return if (total > 0.0) total else null
    }
}
