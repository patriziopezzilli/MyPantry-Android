package com.patriziopezzilli.mypantry.core.intake

import com.patriziopezzilli.mypantry.core.PantrySearch

object OpenedShelfLife {
    const val FALLBACK_DAYS = 5

    private val table: List<Pair<List<String>, Int>> = listOf(
        listOf("latte vegetale", "latte di soia", "latte di mandorla", "bevanda di", "oat milk", "soy milk", "almond milk") to 5,
        listOf("latte", "milk") to 3,
        listOf("panna", "cream") to 3,
        listOf("yogurt", "yoghurt", "kefir") to 3,
        listOf("mozzarella", "burrata", "stracciatella") to 1,
        listOf("ricotta", "mascarpone", "stracchino", "crescenza", "squacquerone") to 3,
        listOf("parmigiano", "grana", "pecorino", "provolone", "emmental", "cheddar", "gouda", "parmesan") to 21,
        listOf("formagg", "cheese", "philadelphia", "gorgonzola", "scamorza", "feta") to 7,
        listOf("burro", "butter") to 30,
        listOf("prosciutto", "salame", "mortadella", "bresaola", "speck", "affettat", "ham ", "salami", "bacon", "wurstel", "würstel") to 3,
        listOf("passata", "pelati", "polpa", "sugo", "ragu", "tomato sauce", "sauce") to 4,
        listOf("pesto") to 5,
        listOf("maionese", "ketchup", "senape", "mayonnaise", "mustard") to 60,
        listOf("tonno", "sgombro", "tuna") to 2,
        listOf("ceci", "fagioli", "lenticchie", "mais", "legumi", "chickpea", "beans", "lentil", "sweetcorn") to 3,
        listOf("hummus", "guacamole") to 4,
        listOf("succo", "juice", "spremuta") to 4,
        listOf("vino", "wine") to 3,
        listOf("spumante", "prosecco", "birra", "beer") to 1,
        listOf("pan carre", "pancarre", "pane in cassetta", "sandwich bread", "piadin", "tortill") to 5,
        listOf("biscott", "cookie", "biscuit", "cracker", "grissin", "fette biscottate") to 30,
        listOf("cereali", "cereal", "muesli", "granola") to 60,
        listOf("caffe", "coffee") to 30,
        listOf("marmellat", "jam", "confettur", "nutella", "crema spalmabile") to 60,
        listOf("olio", "oil", "aceto", "vinegar") to 180,
        listOf("pasta fresca", "tortellin", "ravioli", "gnocchi", "fresh pasta") to 2
    )

    fun days(name: String): Int {
        val normalized = " " + PantrySearch.normalize(name).lowercase() + " "
        for ((kws, days) in table) {
            if (kws.any { normalized.contains(" " + PantrySearch.normalize(it).lowercase()) }) {
                return days
            }
        }
        return ProductClassifier.kind(name)?.let { days(it) } ?: FALLBACK_DAYS
    }

    fun days(kind: FoodKind): Int = when (kind) {
        FoodKind.DAIRY -> 4
        FoodKind.EGGS -> 2
        FoodKind.MEAT, FoodKind.FISH, FoodKind.FROZEN -> 1
        FoodKind.DELI -> 3
        FoodKind.VEGETABLES, FoodKind.FRUIT -> 3
        FoodKind.BAKERY -> 4
        FoodKind.CANNED -> 4
        FoodKind.DRINKS -> 5
        FoodKind.SWEETS -> 30
        FoodKind.DRY_GOODS -> 60
        FoodKind.NON_FOOD -> 365
    }
}
