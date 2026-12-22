package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.data.db.PurchasePatternEntity
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class RestockSuggestion(
    val name: String,
    val dueInDays: Int
) {
    val id: String get() = name
}

object RestockAdvisor {
    data class Habit(
        val name: String,
        val consumptionCount: Int,
        val lastConsumedAt: Long?,
        val lastPurchasedAt: Long?,
        val purchaseIntervalDays: Double?,
        val averageDays: Double
    ) {
        constructor(pattern: PurchasePatternEntity) : this(
            name = pattern.productName,
            consumptionCount = pattern.consumptionCount,
            lastConsumedAt = pattern.lastConsumedAt,
            lastPurchasedAt = pattern.lastPurchasedAt,
            purchaseIntervalDays = pattern.purchaseIntervalDays,
            averageDays = pattern.averageDays
        )
    }

    const val RECENT_WINDOW_DAYS = 30
    const val LIMIT = 8

    fun suggestions(
        habits: List<Habit>,
        inPantry: List<String>,
        onLists: List<String>,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<RestockSuggestion> {
        val excluded = (inPantry + onLists).map { key(it) }.toSet()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val windowStart = today.minusDays(RECENT_WINDOW_DAYS.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()

        return habits.mapNotNull { habit ->
            if (habit.consumptionCount < 2) return@mapNotNull null
            val consumed = habit.lastConsumedAt ?: return@mapNotNull null
            if (consumed < windowStart) return@mapNotNull null
            if (excluded.contains(key(habit.name))) return@mapNotNull null

            val anchor = habit.lastPurchasedAt ?: consumed
            val interval = habit.purchaseIntervalDays ?: maxOf(habit.averageDays, 1.0)
            val dueMillis = anchor + (interval * 86_400_000.0).toLong()
            val dueDate = Instant.ofEpochMilli(dueMillis).atZone(zone).toLocalDate()
            val days = ChronoUnit.DAYS.between(today, dueDate).toInt()
            RestockSuggestion(name = displayName(habit.name), dueInDays = days)
        }
            .sortedWith(compareBy<RestockSuggestion> { it.dueInDays }.thenBy { it.name })
            .take(LIMIT)
    }

    fun key(name: String): String = PantrySearch.normalize(name).lowercase()

    fun displayName(name: String): String =
        name.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}
