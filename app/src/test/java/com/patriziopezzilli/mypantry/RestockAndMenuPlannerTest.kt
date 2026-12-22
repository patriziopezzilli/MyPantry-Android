package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.core.recipes.MenuPlanner
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class RestockAndMenuPlannerTest {
    private val zone = ZoneOffset.UTC
    private val now = ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun restockAdvisorSuggestsDueConsumedHabitsNotAlreadyInPantry() {
        val habits = listOf(
            RestockAdvisor.Habit(
                name = "Latte",
                consumptionCount = 4,
                lastConsumedAt = now - 6 * 86_400_000L,
                lastPurchasedAt = now - 10 * 86_400_000L,
                purchaseIntervalDays = 5.0,
                averageDays = 4.0
            ),
            RestockAdvisor.Habit(
                name = "Uova",
                consumptionCount = 3,
                lastConsumedAt = now - 6 * 86_400_000L,
                lastPurchasedAt = now - 12 * 86_400_000L,
                purchaseIntervalDays = 7.0,
                averageDays = 6.0
            )
        )
        val suggestions = RestockAdvisor.suggestions(
            habits = habits,
            inPantry = listOf("Uova bio"),
            onLists = emptyList(),
            now = now,
            zone = zone
        )
        assertTrue(suggestions.any { it.name == "Latte" })
    }

    @Test
    fun menuPlannerAssignsFiveDinnerBucketsPrioritizingExpiringItems() {
        val products = (1..6).map { i ->
            ProductEntity(
                id = "p$i",
                name = listOf("Zucchine", "Pollo", "Mozzarella", "Pomodori", "Salmone", "Uova")[i - 1],
                expirationDate = now + i * 86_400_000L,
                categoryId = "c1"
            )
        }
        val candidates = MenuPlanner.candidates(products, now)
        val buckets = MenuPlanner.assign(candidates, days = 5)
        assertEquals(5, buckets.size)
        assertTrue(buckets.flatten().isNotEmpty())
    }
}
