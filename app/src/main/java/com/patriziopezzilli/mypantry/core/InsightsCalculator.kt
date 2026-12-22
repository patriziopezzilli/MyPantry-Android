package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.data.db.PantryEventEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

enum class InsightsPeriod(val days: Int, val titleRes: Int) {
    WEEK(7, R.string.period_7_days),
    MONTH(30, R.string.period_30_days),
    QUARTER(90, R.string.period_90_days),
    YEAR(365, R.string.period_12_months);

    enum class BucketUnit { DAY, WEEK, MONTH }

    val bucketUnit: BucketUnit
        get() = when (this) {
            WEEK -> BucketUnit.DAY
            MONTH, QUARTER -> BucketUnit.WEEK
            YEAR -> BucketUnit.MONTH
        }
}

data class InsightEvent(
    val kind: PantryEventEntity.Kind,
    val date: Long,
    val displayName: String,
    val productName: String,
    val categoryId: String?,
    val daysBeforeExpiration: Int?,
    val price: Double? = null,
    val quantity: String? = null
) {
    constructor(entity: PantryEventEntity) : this(
        kind = entity.kind,
        date = entity.date,
        displayName = entity.displayName,
        productName = entity.productName,
        categoryId = entity.categoryId,
        daysBeforeExpiration = entity.daysBeforeExpiration,
        price = entity.price,
        quantity = entity.quantity
    )
}

data class InsightBucket(
    val start: Long,
    val consumed: Int = 0,
    val wasted: Int = 0
) {
    val wasteRate: Double?
        get() = if (consumed + wasted > 0) wasted.toDouble() / (consumed + wasted).toDouble() else null
}

data class CategoryInsight(
    val name: String,
    val consumed: Int,
    val wasted: Int
)

data class ProductCount(
    val name: String,
    val count: Int
)

data class UpcomingDay(
    val date: Long,
    val count: Int
)

data class ShoppingInsight(
    val total: Int = 0,
    val completed: Int = 0,
    val averageItems: Double = 0.0
) {
    val completionRate: Double?
        get() = if (total > 0) completed.toDouble() / total.toDouble() else null
}

data class MoneyInsight(
    val spent: Double = 0.0,
    val wasted: Double = 0.0,
    val saved: Double = 0.0,
    val previousWasted: Double = 0.0,
    val atRisk: Double = 0.0,
    val pricedEvents: Int = 0
) {
    val hasData: Boolean get() = pricedEvents > 0 || atRisk > 0
    val wastedChange: Double get() = wasted - previousWasted
}

data class Insights(
    val period: InsightsPeriod,
    val added: Int = 0,
    val consumed: Int = 0,
    val saved: Int = 0,
    val late: Int = 0,
    val wasted: Int = 0,
    val frozen: Int = 0,
    val co2Saved: Double = 0.0,
    val buckets: List<InsightBucket> = emptyList(),
    val categories: List<CategoryInsight> = emptyList(),
    val upcoming: List<UpcomingDay> = emptyList(),
    val topConsumed: List<ProductCount> = emptyList(),
    val topWasted: List<ProductCount> = emptyList(),
    val averageDaysToConsume: Double? = null,
    val fastestProducts: List<ProductCount> = emptyList(),
    val shopping: ShoppingInsight = ShoppingInsight(),
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val money: MoneyInsight = MoneyInsight()
) {
    val handled: Int get() = consumed + wasted
    val wasteRate: Double? get() = if (handled > 0) wasted.toDouble() / handled.toDouble() else null
    val hasActivity: Boolean get() = added + handled > 0
}

object InsightsCalculator {
    const val TOP_COUNT = 5
    const val UPCOMING_DAYS = 14

    fun compute(
        period: InsightsPeriod,
        events: List<InsightEvent>,
        activeExpirations: List<Long>,
        categoryNames: Map<String, String>,
        otherCategoryName: String = "Altro",
        consumptionPatterns: List<Pair<String, Double>>,
        shoppingLists: List<Pair<Boolean, Int>>,
        streak: Pair<Int, Int>,
        atRisk: Double = 0.0,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Insights {
        val today = ExpirationPolicy.startOfDayMillis(now, zone)
        val start = ExpirationPolicy.addDays(today, -(period.days - 1), zone)
        val inPeriod = events.filter { it.date in start..now }

        var added = 0
        var consumed = 0
        var saved = 0
        var late = 0
        var wasted = 0
        var frozen = 0
        var co2Saved = 0.0

        for (event in inPeriod) {
            when (event.kind) {
                PantryEventEntity.Kind.ADDED -> added++
                PantryEventEntity.Kind.CONSUMED -> {
                    consumed++
                    if ((event.daysBeforeExpiration ?: 0) >= 0) {
                        saved++
                        co2Saved += CO2Estimate.kilograms(event.displayName, event.quantity)
                    } else {
                        late++
                    }
                }
                PantryEventEntity.Kind.WASTED -> wasted++
                PantryEventEntity.Kind.FROZEN -> frozen++
                PantryEventEntity.Kind.DELETED -> Unit
            }
        }

        val patterns = consumptionPatterns.filter { it.second > 0 }
        val avgDays = if (patterns.isNotEmpty()) patterns.sumOf { it.second } / patterns.size else null
        val fastest = if (patterns.isNotEmpty()) {
            patterns.sortedBy { it.second }.take(TOP_COUNT).map {
                ProductCount(it.first, kotlin.math.round(it.second).toInt())
            }
        } else {
            emptyList()
        }

        val shopping = ShoppingInsight(
            total = shoppingLists.size,
            completed = shoppingLists.count { it.first },
            averageItems = if (shoppingLists.isEmpty()) 0.0 else shoppingLists.sumOf { it.second }.toDouble() / shoppingLists.size
        )

        val money = computeMoney(events, inPeriod, period, start, zone).copy(atRisk = atRisk)

        return Insights(
            period = period,
            added = added,
            consumed = consumed,
            saved = saved,
            late = late,
            wasted = wasted,
            frozen = frozen,
            co2Saved = co2Saved,
            buckets = buckets(inPeriod, period, start, now, zone),
            categories = categoryBreakdown(inPeriod, categoryNames, otherCategoryName),
            upcoming = upcoming(activeExpirations, today, zone),
            topConsumed = top(inPeriod.filter { it.kind == PantryEventEntity.Kind.CONSUMED }),
            topWasted = top(inPeriod.filter { it.kind == PantryEventEntity.Kind.WASTED }),
            averageDaysToConsume = avgDays,
            fastestProducts = fastest,
            shopping = shopping,
            currentStreak = streak.first,
            longestStreak = maxOf(streak.second, streak.first),
            money = money
        )
    }

    fun buckets(
        events: List<InsightEvent>,
        period: InsightsPeriod,
        start: Long,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<InsightBucket> {
        val starts = mutableListOf<Long>()
        var cursor = bucketStart(start, period, zone)
        while (cursor <= now) {
            starts.add(cursor)
            val date = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
            val nextDate = when (period.bucketUnit) {
                InsightsPeriod.BucketUnit.DAY -> date.plusDays(1)
                InsightsPeriod.BucketUnit.WEEK -> date.plusWeeks(1)
                InsightsPeriod.BucketUnit.MONTH -> date.plusMonths(1)
            }
            cursor = nextDate.atStartOfDay(zone).toInstant().toEpochMilli()
        }

        val map = starts.associateWith { InsightBucket(it) }.toMutableMap()
        for (event in events) {
            if (event.kind != PantryEventEntity.Kind.CONSUMED && event.kind != PantryEventEntity.Kind.WASTED) continue
            val key = bucketStart(event.date, period, zone)
            val current = map[key] ?: continue
            map[key] = if (event.kind == PantryEventEntity.Kind.CONSUMED) {
                current.copy(consumed = current.consumed + 1)
            } else {
                current.copy(wasted = current.wasted + 1)
            }
        }
        return starts.mapNotNull { map[it] }
    }

    fun computeMoney(
        events: List<InsightEvent>,
        inPeriod: List<InsightEvent>,
        period: InsightsPeriod,
        start: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): MoneyInsight {
        var spent = 0.0
        var wasted = 0.0
        var saved = 0.0
        var pricedEvents = 0

        for (event in inPeriod) {
            val price = event.price ?: continue
            pricedEvents++
            when (event.kind) {
                PantryEventEntity.Kind.ADDED -> spent += price
                PantryEventEntity.Kind.WASTED -> wasted += price
                PantryEventEntity.Kind.CONSUMED -> if ((event.daysBeforeExpiration ?: 0) >= 0) saved += price
                else -> Unit
            }
        }
        val previousStart = ExpirationPolicy.addDays(start, -period.days, zone)
        val previousWasted = events
            .filter { it.kind == PantryEventEntity.Kind.WASTED && it.date >= previousStart && it.date < start }
            .mapNotNull { it.price }
            .sum()

        return MoneyInsight(
            spent = spent,
            wasted = wasted,
            saved = saved,
            previousWasted = previousWasted,
            pricedEvents = pricedEvents
        )
    }

    fun bucketStart(dateMillis: Long, period: InsightsPeriod, zone: ZoneId = ZoneId.systemDefault()): Long {
        val date = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate()
        val adjusted = when (period.bucketUnit) {
            InsightsPeriod.BucketUnit.DAY -> date
            InsightsPeriod.BucketUnit.WEEK -> {
                val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
                date.with(TemporalAdjusters.previousOrSame(firstDay))
            }
            InsightsPeriod.BucketUnit.MONTH -> date.withDayOfMonth(1)
        }
        return adjusted.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun categoryBreakdown(
        events: List<InsightEvent>,
        names: Map<String, String>,
        otherName: String
    ): List<CategoryInsight> {
        val totals = mutableMapOf<String, Pair<Int, Int>>()
        for (event in events) {
            if (event.kind != PantryEventEntity.Kind.CONSUMED && event.kind != PantryEventEntity.Kind.WASTED) continue
            val name = event.categoryId?.let { names[it] } ?: otherName
            val prev = totals[name] ?: (0 to 0)
            totals[name] = if (event.kind == PantryEventEntity.Kind.CONSUMED) {
                (prev.first + 1) to prev.second
            } else {
                prev.first to (prev.second + 1)
            }
        }
        return totals.map { CategoryInsight(it.key, it.value.first, it.value.second) }
            .sortedWith(compareByDescending<CategoryInsight> { it.consumed + it.wasted }.thenBy { it.name })
    }

    fun top(events: List<InsightEvent>): List<ProductCount> {
        return events.groupBy { it.productName }
            .map { (key, list) -> ProductCount(list.lastOrNull()?.displayName ?: key, list.size) }
            .sortedWith(compareByDescending<ProductCount> { it.count }.thenBy { it.name })
            .take(TOP_COUNT)
    }

    fun upcoming(expirations: List<Long>, today: Long, zone: ZoneId = ZoneId.systemDefault()): List<UpcomingDay> {
        val todayLocal = Instant.ofEpochMilli(today).atZone(zone).toLocalDate()
        val expDates = expirations.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        return (0 until UPCOMING_DAYS).map { offset ->
            val day = todayLocal.plusDays(offset.toLong())
            val count = expDates.count { it == day }
            UpcomingDay(day.atStartOfDay(zone).toInstant().toEpochMilli(), count)
        }
    }
}
