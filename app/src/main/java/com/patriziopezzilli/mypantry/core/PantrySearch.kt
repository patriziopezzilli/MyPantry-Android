package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.data.db.CategoryEntity
import com.patriziopezzilli.mypantry.data.db.ShoppingItem
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.data.db.SubcategoryEntity
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.data.model.ProductItem
import com.patriziopezzilli.mypantry.data.model.SubcategoryWithProducts
import java.text.Normalizer

sealed class SearchScope {
    data object All : SearchScope()
    data class Category(val category: CategoryWithContents) : SearchScope()
    data class Subcategory(val subcategory: SubcategoryWithProducts) : SearchScope()
}

data class ShoppingItemMatch(
    val list: ShoppingListEntity,
    val item: ShoppingItem
) {
    val id: String get() = item.id
}

data class SubcategoryMatch(
    val category: CategoryEntity,
    val subcategory: SubcategoryEntity
)

data class SearchResults(
    val products: List<ProductItem> = emptyList(),
    val consumedProducts: List<ProductItem> = emptyList(),
    val categories: List<CategoryWithContents> = emptyList(),
    val subcategories: List<SubcategoryMatch> = emptyList(),
    val shoppingItems: List<ShoppingItemMatch> = emptyList()
) {
    val isEmpty: Boolean
        get() = products.isEmpty() && consumedProducts.isEmpty() &&
            categories.isEmpty() && subcategories.isEmpty() && shoppingItems.isEmpty()

    val count: Int
        get() = products.size + consumedProducts.size + categories.size + subcategories.size + shoppingItems.size
}

object PantrySearch {
    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFKD)
        return diacriticsRegex.replace(decomposed, "").lowercase().trim()
    }

    fun tokens(query: String): List<String> =
        normalize(query).split(Regex("\\s+")).filter { it.isNotEmpty() }

    fun matches(tokens: List<String>, fields: List<String?>): Boolean {
        if (tokens.isEmpty()) return false
        val haystack = fields.filterNotNull().map { normalize(it) }
        return tokens.all { token -> haystack.any { it.contains(token) } }
    }

    fun rank(name: String, tokens: List<String>): Int {
        val normalized = normalize(name)
        val query = tokens.joinToString(" ")
        if (normalized.startsWith(query)) return 0
        val words = normalized.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        if (tokens.all { token -> words.any { it.startsWith(token) } }) return 1
        if (normalized.contains(query)) return 2
        return 3
    }

    fun search(
        query: String,
        categories: List<CategoryWithContents>,
        shoppingLists: List<ShoppingListEntity> = emptyList(),
        scope: SearchScope = SearchScope.All
    ): SearchResults {
        val toks = tokens(query)
        if (toks.isEmpty()) return SearchResults()

        val sourceProducts = when (scope) {
            is SearchScope.All -> categories.flatMap { it.products }
            is SearchScope.Category -> scope.category.products
            is SearchScope.Subcategory -> scope.subcategory.products
        }

        val matching = sourceProducts.filter { p ->
            matches(toks, listOf(p.name, p.notes, p.quantity, p.category?.name, p.subcategory?.name))
        }
        val sorted = matching.sortedWith(
            compareBy<ProductItem> { rank(it.name, toks) }.thenBy { it.expirationDate }
        )
        val active = sorted.filter { !it.isConsumed }
        val consumed = sorted.filter { it.isConsumed }

        return when (scope) {
            is SearchScope.All -> {
                val catMatches = categories.filter { matches(toks, listOf(it.name)) }
                val subMatches = categories.flatMap { cat ->
                    cat.subcategories
                        .filter { matches(toks, listOf(it.name)) }
                        .map { SubcategoryMatch(cat.entity, it.entity) }
                }
                val itemMatches = shoppingLists.flatMap { list ->
                    list.items
                        .filter { matches(toks, listOf(it.name, it.category)) }
                        .map { ShoppingItemMatch(list, it) }
                }
                SearchResults(active, consumed, catMatches, subMatches, itemMatches)
            }
            is SearchScope.Category -> {
                val subMatches = scope.category.subcategories
                    .filter { matches(toks, listOf(it.name)) }
                    .map { SubcategoryMatch(scope.category.entity, it.entity) }
                SearchResults(active, consumed, emptyList(), subMatches, emptyList())
            }
            is SearchScope.Subcategory -> {
                SearchResults(active, consumed, emptyList(), emptyList(), emptyList())
            }
        }
    }
}
