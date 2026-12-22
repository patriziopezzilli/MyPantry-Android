package com.patriziopezzilli.mypantry.core.intake

import com.patriziopezzilli.mypantry.core.PantrySearch

object FreezerShelfLife {
    private val table: List<Pair<List<String>, Int?>> = listOf(
        listOf("surgelat", "frozen", "gelato", "ice cream") to null,
        listOf("uova", "uovo", "eggs", "egg ") to null,
        listOf("insalata", "lattuga", "rucola", "salad", "lettuce", "cetriol", "cucumber") to null,
        listOf("macinat", "trita", "hamburger", "salsicc", "minced", "sausage") to 90,
        listOf("pollo", "tacchino", "chicken", "turkey") to 270,
        listOf("salmone", "sgombro", "salmon", "mackerel") to 60,
        listOf("burro", "butter") to 180,
        listOf("parmigiano", "grana", "pecorino", "parmesan") to 120,
        listOf("mozzarella", "burrata") to 30,
        listOf("yogurt", "yoghurt", "kefir") to 60,
        listOf("latte", "milk") to 90,
        listOf("sugo", "ragu", "passata", "sauce", "brodo", "broth") to 120,
        listOf("pane", "pizza", "bread", "focaccia", "piadin", "tortill") to 90,
        listOf("pasta fresca", "tortellin", "ravioli", "gnocchi", "fresh pasta") to 60,
        listOf("prosciutto", "salame", "mortadella", "affettat", "ham ", "salami", "bacon") to 60
    )

    fun days(name: String): Int? {
        val normalized = " " + PantrySearch.normalize(name).lowercase() + " "
        for ((kws, days) in table) {
            if (kws.any { normalized.contains(" " + PantrySearch.normalize(it).lowercase()) }) {
                return days
            }
        }
        return ProductClassifier.kind(name)?.let { days(it) }
    }

    fun days(kind: FoodKind): Int? = when (kind) {
        FoodKind.MEAT -> 120
        FoodKind.FISH -> 90
        FoodKind.DELI -> 60
        FoodKind.DAIRY -> 90
        FoodKind.VEGETABLES -> 270
        FoodKind.FRUIT -> 240
        FoodKind.BAKERY -> 90
        FoodKind.SWEETS -> 90
        FoodKind.EGGS, FoodKind.DRINKS, FoodKind.CANNED, FoodKind.DRY_GOODS, FoodKind.NON_FOOD, FoodKind.FROZEN -> null
    }

    fun thawDays(name: String): Int = when (ProductClassifier.kind(name)) {
        FoodKind.MEAT, FoodKind.FISH, FoodKind.DELI -> 1
        else -> 2
    }
}
