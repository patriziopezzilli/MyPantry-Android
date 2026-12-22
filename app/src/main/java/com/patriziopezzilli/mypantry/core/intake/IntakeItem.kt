package com.patriziopezzilli.mypantry.core.intake

import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import java.util.UUID

data class ProductDraft(
    val name: String,
    val expirationDate: Long,
    val quantity: String? = null,
    val notes: String? = null,
    val reminderDays: List<Int> = listOf(1),
    val subcategoryId: String? = null,
    val price: Double? = null
) {
    val trimmedName: String get() = name.trim()
}

data class IntakeItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: String? = null,
    val price: Double? = null,
    val kind: FoodKind? = null,
    val isIncluded: Boolean = true,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val expirationDate: Long,
    val estimate: ShelfLifeEstimate,
    val shoppingItemId: String? = null,
    val placementChanged: Boolean = false
)

class IntakeBuilder(
    private val categories: List<CategoryWithContents>,
    private val matcher: CategoryMatcher,
    private val habitDays: (String) -> Int,
    private val now: Long = System.currentTimeMillis()
) {
    data class Source(
        val name: String,
        val quantity: String? = null,
        val count: Int = 1,
        val price: Double? = null,
        val shoppingItemId: String? = null,
        val fallbackKind: FoodKind? = null
    )

    fun items(sources: List<Source>): List<IntakeItem> = sources.map { source ->
        val estimate = ShelfLifeEstimator.estimate(source.name, habitDays(source.name))
        val kind = estimate.kind ?: ProductClassifier.kind(source.name) ?: source.fallbackKind
        val placement = matcher.placement(kind, categories)
        IntakeItem(
            name = source.name,
            quantity = quantity(source.quantity, source.count),
            price = source.price,
            kind = kind,
            isIncluded = kind != FoodKind.NON_FOOD,
            categoryId = placement?.category?.id,
            subcategoryId = placement?.subcategory?.id,
            expirationDate = estimate.dateMillis(now),
            estimate = estimate,
            shoppingItemId = source.shoppingItemId
        )
    }

    fun drafts(items: List<IntakeItem>, reminderDays: List<Int>): List<Pair<ProductDraft, CategoryWithContents>> {
        return items.filter { it.isIncluded }.mapNotNull { item ->
            val category = categories.firstOrNull { it.id == item.categoryId } ?: return@mapNotNull null
            val draft = ProductDraft(
                name = item.name,
                expirationDate = item.expirationDate,
                quantity = item.quantity,
                reminderDays = reminderDays,
                subcategoryId = item.subcategoryId,
                price = item.price
            )
            draft to category
        }
    }

    fun learnCorrections(items: List<IntakeItem>) {
        for (item in items) {
            if (!item.isIncluded || !item.placementChanged) continue
            val kind = item.kind ?: continue
            val cat = categories.firstOrNull { it.id == item.categoryId } ?: continue
            val sub = cat.subcategory(item.subcategoryId)?.entity
            matcher.learn(PantryPlacement(cat.entity, sub), kind)
        }
    }

    companion object {
        fun quantity(quantity: String?, count: Int): String? {
            val trimmed = quantity?.trim()?.takeIf { it.isNotEmpty() }
            if (count <= 1) return trimmed
            return trimmed?.let { "$count × $it" } ?: "$count"
        }
    }
}
