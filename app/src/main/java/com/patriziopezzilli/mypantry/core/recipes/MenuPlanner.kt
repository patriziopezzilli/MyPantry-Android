package com.patriziopezzilli.mypantry.core.recipes

import android.content.Context
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.PantrySearch
import com.patriziopezzilli.mypantry.core.intake.CategoryMatcher
import com.patriziopezzilli.mypantry.core.intake.FoodKind
import com.patriziopezzilli.mypantry.core.intake.ProductClassifier
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.db.ShoppingItem
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

@Serializable
data class MenuIngredient(
    val productId: String,
    val name: String
)

@Serializable
data class MenuDay(
    val id: String = UUID.randomUUID().toString(),
    val date: Long,
    val title: String,
    val minutes: Int,
    val uses: List<MenuIngredient>,
    val missing: List<String>,
    val steps: List<String>? = null,
    val cookedAt: Long? = null
)

@Serializable
data class WeeklyMenu(
    val id: String = UUID.randomUUID().toString(),
    val createdAt: Long,
    val start: Long,
    val days: List<MenuDay>
) {
    val end: Long get() = days.lastOrNull()?.date ?: start

    fun periodText(locale: Locale = Locale.getDefault(), zone: ZoneId = ZoneId.systemDefault()): String {
        val s = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val e = Instant.ofEpochMilli(maxOf(start, end)).atZone(zone).toLocalDate()
        val dayFmt = DateTimeFormatter.ofPattern("d", locale)
        val dayMonthFmt = DateTimeFormatter.ofPattern("d MMM", locale)
        return if (s.month == e.month) "${s.format(dayFmt)}–${e.format(dayMonthFmt)}"
        else "${s.format(dayMonthFmt)} – ${e.format(dayMonthFmt)}"
    }

    fun isOver(now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val nowDay = ExpirationPolicy.startOfDayMillis(now, zone)
        val endDay = ExpirationPolicy.startOfDayMillis(end, zone)
        return nowDay > endDay
    }

    fun tonight(now: Long, zone: ZoneId = ZoneId.systemDefault()): MenuDay? {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return days.firstOrNull {
            val d = Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate()
            d == today && it.cookedAt == null
        }
    }
}

data class PlannedDinner(
    val title: String,
    val minutes: Int,
    val uses: List<String>,
    val missing: List<String>
)

interface MenuSuggesting {
    val isAvailable: Boolean
    suspend fun dinner(using: List<RecipeIngredient>, avoiding: List<String>): PlannedDinner
    suspend fun steps(title: String, uses: List<String>): List<String>
}

object MenuPlanner {
    const val DEFAULT_DAYS = 5
    const val MAX_INGREDIENTS = 15
    const val HORIZON_DAYS = 10

    fun candidates(products: List<ProductEntity>, now: Long): List<RecipeIngredient> {
        return products
            .filter { !it.isConsumed && !it.isFrozen && ProductClassifier.kind(it.name) != FoodKind.NON_FOOD }
            .map {
                RecipeIngredient(
                    productId = it.id,
                    name = it.name,
                    daysLeft = ExpirationPolicy.daysUntil(it.expirationDate, now),
                    isOpened = it.isOpened
                )
            }
            .filter { it.daysLeft in 0..HORIZON_DAYS }
            .sortedWith(compareBy<RecipeIngredient> { it.daysLeft }.thenBy { it.name })
            .take(MAX_INGREDIENTS)
    }

    fun assign(ingredients: List<RecipeIngredient>, days: Int = DEFAULT_DAYS): List<List<RecipeIngredient>> {
        if (days <= 0) return emptyList()
        val buckets = MutableList(days) { mutableListOf<RecipeIngredient>() }
        val capacity = maxOf(1, ceil(ingredients.size.toDouble() / days.toDouble()).toInt())
        val ordered = ingredients.sortedBy { it.daysLeft }
        for (ingredient in ordered) {
            val latest = ingredient.daysLeft.coerceIn(0, days - 1)
            val evenings = 0..latest
            val index = evenings.firstOrNull { buckets[it].size < capacity }
                ?: evenings.minByOrNull { buckets[it].size }
                ?: 0
            buckets[index].add(ingredient)
        }
        return buckets
    }

    fun day(dinner: PlannedDinner, ingredients: List<RecipeIngredient>, date: Long): MenuDay {
        val used = ingredients.filter { ing -> dinner.uses.any { RecipeIdea.matches(it, ing.name) } }
        return MenuDay(
            date = date,
            title = dinner.title,
            minutes = dinner.minutes,
            uses = used.map { MenuIngredient(it.productId, it.name) },
            missing = dinner.missing
        )
    }

    fun shoppingItems(context: Context, menu: WeeklyMenu, pantry: List<ProductEntity>): List<ShoppingItem> {
        val pantryNames = pantry.filter { !it.isConsumed }.map { it.name }
        val seen = mutableSetOf<String>()
        val items = mutableListOf<ShoppingItem>()
        for (day in menu.days) {
            if (day.cookedAt != null) continue
            for (name in day.missing) {
                val trimmed = name.trim()
                val key = PantrySearch.normalize(trimmed).lowercase()
                if (trimmed.isEmpty() || !seen.add(key)) continue
                if (pantryNames.any { RecipeIdea.matches(it, trimmed) }) continue
                val section = CategoryMatcher.shoppingCategory(context, ProductClassifier.kind(trimmed))
                items.add(ShoppingItem(name = trimmed, quantity = "", category = section))
            }
        }
        return items
    }

    fun availability(day: MenuDay, products: Map<String, ProductEntity>): Map<String, Boolean> =
        day.uses.associate { it.productId to (products[it.productId]?.let { p -> !p.isConsumed } ?: false) }
}
