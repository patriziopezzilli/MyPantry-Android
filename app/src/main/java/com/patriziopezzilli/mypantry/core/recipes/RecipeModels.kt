package com.patriziopezzilli.mypantry.core.recipes

import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.PantrySearch
import com.patriziopezzilli.mypantry.core.intake.FoodKind
import com.patriziopezzilli.mypantry.core.intake.ProductClassifier
import com.patriziopezzilli.mypantry.data.db.ProductEntity

data class RecipeIngredient(
    val productId: String,
    val name: String,
    val daysLeft: Int,
    val isOpened: Boolean
)

data class RecipeIdea(
    val title: String,
    val minutes: Int,
    val uses: List<String>,
    val missing: List<String>,
    val steps: List<String>
) {
    val id: String get() = title

    fun usedIngredients(from: List<RecipeIngredient>): List<RecipeIngredient> =
        from.filter { ing -> uses.any { matches(it, ing.name) } }

    companion object {
        fun matches(lhs: String, rhs: String): Boolean {
            val left = words(lhs)
            val right = words(rhs)
            return left.isNotEmpty() && right.isNotEmpty() && (right.containsAll(left) || left.containsAll(right))
        }

        private fun words(text: String): Set<String> =
            PantrySearch.normalize(text).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()
    }
}

sealed class RecipeError : Exception() {
    data object Unavailable : RecipeError()
    data object NoIngredients : RecipeError()
    data class Failed(val reason: String) : RecipeError()
}

interface RecipeSuggesting {
    val isAvailable: Boolean
    suspend fun suggest(from: List<RecipeIngredient>): List<RecipeIdea>
}

object RecipeIngredients {
    const val MAX_COUNT = 8

    fun pick(products: List<ProductEntity>, now: Long = System.currentTimeMillis()): List<RecipeIngredient> {
        return products
            .filter { !it.isConsumed && ProductClassifier.kind(it.name) != FoodKind.NON_FOOD }
            .map {
                RecipeIngredient(
                    productId = it.id,
                    name = it.name,
                    daysLeft = ExpirationPolicy.daysUntil(it.expirationDate, now),
                    isOpened = it.isOpened
                )
            }
            .filter { it.daysLeft in 0..ExpirationPolicy.WARNING_DAYS }
            .sortedWith(compareBy<RecipeIngredient> { it.daysLeft }.thenBy { it.name })
            .take(MAX_COUNT)
    }
}
