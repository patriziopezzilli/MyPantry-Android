package com.patriziopezzilli.mypantry.core.intake

import android.content.Context
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.PantrySearch
import com.patriziopezzilli.mypantry.data.db.CategoryEntity
import com.patriziopezzilli.mypantry.data.db.SubcategoryEntity
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences

data class PantryPlacement(
    val category: CategoryEntity,
    val subcategory: SubcategoryEntity? = null
)

class CategoryMatcher(private val prefs: AppPreferences?) {
    companion object {
        const val LEARNED_KEY = "intake.learnedPlacements"

        private val keywords: Map<FoodKind, List<String>> = mapOf(
            FoodKind.DAIRY to listOf("latticin", "dairy", "formagg", "cheese", "latte", "milk", "frigo", "fridge", "refrigerator", "🧀", "🥛", "🧊"),
            FoodKind.EGGS to listOf("uova", "egg", "latticin", "dairy", "frigo", "fridge", "🥚", "🧊"),
            FoodKind.MEAT to listOf("carne", "meat", "macelleria", "butcher", "frigo", "fridge", "🥩", "🍗", "🧊"),
            FoodKind.FISH to listOf("pesce", "fish", "seafood", "frigo", "fridge", "🐟", "🧊"),
            FoodKind.DELI to listOf("salum", "deli", "affettat", "cold cuts", "frigo", "fridge", "🥓", "🧊"),
            FoodKind.VEGETABLES to listOf("verdur", "vegetable", "ortaggi", "ortofrutta", "veg", "frigo", "fridge", "🥬", "🥦", "🥕", "🧊"),
            FoodKind.FRUIT to listOf("frutta", "fruit", "ortofrutta", "🍎", "🍌", "🍊"),
            FoodKind.BAKERY to listOf("pane", "bread", "forno", "bakery", "dispensa", "pantry", "cupboard", "🍞", "🥖", "🏠"),
            FoodKind.DRY_GOODS to listOf("pasta", "riso", "rice", "secco", "dry", "dispensa", "pantry", "cupboard", "credenza", "🍝", "🏠"),
            FoodKind.CANNED to listOf("conserv", "canned", "scatolame", "dispensa", "pantry", "cupboard", "credenza", "🥫", "🏠"),
            FoodKind.FROZEN to listOf("freezer", "congelatore", "surgelat", "frozen", "❄️", "🧊"),
            FoodKind.DRINKS to listOf("bevande", "drink", "bibite", "cantina", "cellar", "vino", "wine", "🍷", "🥤", "🍺"),
            FoodKind.SWEETS to listOf("dolci", "sweet", "snack", "merend", "dispensa", "pantry", "cupboard", "🍪", "🍫", "🏠"),
            FoodKind.NON_FOOD to listOf("casa", "home", "household", "pulizia", "cleaning", "bagno", "bathroom", "🧴", "🧽")
        )

        fun score(text: String, kind: FoodKind): Int {
            val haystack = " " + PantrySearch.normalize(text).lowercase()
            val words = keywords[kind].orEmpty()
            words.forEachIndexed { index, keyword ->
                val needle = PantrySearch.normalize(keyword).lowercase()
                val matches = if (needle.firstOrNull()?.isLetter() == true) {
                    haystack.contains(" $needle")
                } else {
                    haystack.contains(needle)
                }
                if (matches) return words.size - index
            }
            return 0
        }

        fun shoppingCategory(context: Context, kind: FoodKind?): String = when (kind) {
            FoodKind.DAIRY, FoodKind.EGGS -> context.getString(R.string.dairy_category)
            FoodKind.MEAT, FoodKind.FISH, FoodKind.DELI -> context.getString(R.string.proteins)
            FoodKind.BAKERY, FoodKind.DRY_GOODS -> context.getString(R.string.carbs)
            FoodKind.VEGETABLES, FoodKind.FROZEN -> context.getString(R.string.vegetables)
            FoodKind.FRUIT -> context.getString(R.string.fruit)
            FoodKind.CANNED, FoodKind.SWEETS -> context.getString(R.string.seasonings)
            FoodKind.DRINKS -> context.getString(R.string.beverages)
            FoodKind.NON_FOOD, null -> context.getString(R.string.other)
        }

        fun kindForShoppingCategory(context: Context, category: String): FoodKind? = when (category) {
            context.getString(R.string.dairy_category) -> FoodKind.DAIRY
            context.getString(R.string.proteins) -> FoodKind.MEAT
            context.getString(R.string.carbs) -> FoodKind.DRY_GOODS
            context.getString(R.string.vegetables) -> FoodKind.VEGETABLES
            context.getString(R.string.fruit) -> FoodKind.FRUIT
            context.getString(R.string.beverages) -> FoodKind.DRINKS
            else -> null
        }
    }

    fun placement(kind: FoodKind?, categories: List<CategoryWithContents>): PantryPlacement? {
        val ordered = categories.sortedBy { it.entity.order }
        val first = ordered.firstOrNull() ?: return null
        if (kind == null) return PantryPlacement(first.entity, null)
        learnedPlacement(kind, ordered)?.let { return it }

        var bestPlacement: PantryPlacement? = null
        var bestScore = 0
        for (cat in ordered) {
            val catScore = score("${cat.name} ${cat.emoji}", kind)
            if (catScore > 0 && catScore > bestScore) {
                bestScore = catScore
                bestPlacement = PantryPlacement(cat.entity, null)
            }
            for (sub in cat.subcategories.sortedBy { it.entity.order }) {
                val subScore = score("${sub.name} ${sub.emoji}", kind)
                if (subScore <= 0) continue
                val total = subScore * 2 + catScore
                if (total > bestScore) {
                    bestScore = total
                    bestPlacement = PantryPlacement(cat.entity, sub.entity)
                }
            }
        }
        return bestPlacement ?: PantryPlacement(first.entity, null)
    }

    fun learn(placement: PantryPlacement, kind: FoodKind) {
        val p = prefs ?: return
        val map = p.getStringMap(LEARNED_KEY)
        map[kind.name] = "${placement.category.id}|${placement.subcategory?.id.orEmpty()}"
        p.setStringMap(LEARNED_KEY, map)
    }

    private fun learnedPlacement(kind: FoodKind, categories: List<CategoryWithContents>): PantryPlacement? {
        val map = prefs?.getStringMap(LEARNED_KEY) ?: return null
        val value = map[kind.name] ?: return null
        val parts = value.split("|")
        val catId = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return null
        val category = categories.firstOrNull { it.id == catId } ?: return null
        val subId = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
        val sub = category.subcategory(subId)?.entity
        return PantryPlacement(category.entity, sub)
    }
}
