package com.patriziopezzilli.mypantry.core.recipes

import com.patriziopezzilli.mypantry.core.PantryStore
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.services.AnalyticsService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RecipesModel(
    private val service: RecipeSuggesting,
    private val store: PantryStore,
    private val analytics: AnalyticsService,
    allProducts: List<ProductEntity>,
    now: Long = System.currentTimeMillis()
) {
    sealed class State {
        data object Idle : State()
        data object Loading : State()
        data class Loaded(val ideas: List<RecipeIdea>) : State()
        data object Failed : State()
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    val ingredients: List<RecipeIngredient> = RecipeIngredients.pick(allProducts, now)
    private val productsById: Map<String, ProductEntity> = allProducts.associateBy { it.id }

    suspend fun load() {
        if (_state.value == State.Loading) return
        _state.value = State.Loading
        analytics.trackRecipesRequested(ingredients.size)
        val start = System.currentTimeMillis()
        try {
            val ideas = service.suggest(ingredients)
            if (ideas.isEmpty()) {
                _state.value = State.Failed
                analytics.trackRecipesFailed("empty")
            } else {
                _state.value = State.Loaded(ideas)
                analytics.trackRecipesGenerated(ideas.size, ((System.currentTimeMillis() - start) / 1000L).toInt())
            }
        } catch (e: RecipeError) {
            _state.value = State.Failed
            val reason = when (e) {
                is RecipeError.Failed -> e.reason
                RecipeError.Unavailable -> "unavailable"
                RecipeError.NoIngredients -> "no_ingredients"
            }
            analytics.trackRecipesFailed(reason)
        } catch (_: Exception) {
            _state.value = State.Failed
            analytics.trackRecipesFailed("other")
        }
    }

    suspend fun addMissing(idea: RecipeIdea): String? {
        var target: ShoppingListEntity? = null
        for (name in idea.missing) {
            target = store.addProductToList(name, list = target, countsAsAddedBack = false) ?: target
        }
        if (target != null) analytics.trackRecipeMissingAdded(idea.missing.size)
        return target?.name
    }

    fun usedProducts(idea: RecipeIdea): List<ProductEntity> =
        idea.usedIngredients(ingredients).mapNotNull { productsById[it.productId] }.filter { !it.isConsumed }

    suspend fun cook(idea: RecipeIdea): Int {
        val remaining = usedProducts(idea)
        remaining.forEach { store.consume(it) }
        analytics.trackRecipeCooked(remaining.size)
        return remaining.size
    }
}
