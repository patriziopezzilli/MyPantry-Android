package com.patriziopezzilli.mypantry.services

import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.db.PurchasePatternDao
import com.patriziopezzilli.mypantry.data.db.PurchasePatternEntity
import kotlin.math.min

class SmartReminderService(
    private val patternDao: PurchasePatternDao,
    private val clock: AppClock = AppClock.system
) {
    suspend fun recordConsumption(product: ProductEntity) {
        val name = normalize(product.name)
        val now = clock.now()
        val days = maxOf(1, ((now - product.createdAt) / 86_400_000L).toInt())
        val existing = patternDao.getByName(name)
        if (existing != null) {
            val newDays = days.toDouble()
            val updatedAvg = if (existing.consumptionCount == 0) {
                newDays
            } else {
                val weight = min(0.4, 1.0 / (existing.consumptionCount + 1).toDouble())
                (existing.averageDays * (1.0 - weight)) + (newDays * weight)
            }
            patternDao.upsert(
                existing.copy(
                    averageDays = updatedAvg,
                    consumptionCount = existing.consumptionCount + 1,
                    lastConsumedAt = now,
                    updatedAt = now
                )
            )
        } else {
            patternDao.upsert(
                PurchasePatternEntity(
                    productName = name,
                    averageDays = days.toDouble(),
                    consumptionCount = 1,
                    lastConsumedAt = now,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun recordPurchase(productName: String) {
        val name = normalize(productName)
        if (name.isEmpty()) return
        val now = clock.now()
        val existing = patternDao.getByName(name)
        if (existing != null) {
            var newInterval = existing.purchaseIntervalDays
            val last = existing.lastPurchasedAt
            if (last != null) {
                val gap = (now - last).toDouble() / 86_400_000.0
                if (gap >= 1.0) {
                    newInterval = if (newInterval != null) newInterval * 0.6 + gap * 0.4 else gap
                }
            }
            patternDao.upsert(
                existing.copy(
                    lastPurchasedAt = now,
                    purchaseIntervalDays = newInterval,
                    updatedAt = now
                )
            )
        } else {
            patternDao.upsert(
                PurchasePatternEntity(
                    productName = name,
                    lastPurchasedAt = now,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun getPattern(productName: String): PurchasePatternEntity? =
        patternDao.getByName(normalize(productName))

    companion object {
        fun normalize(name: String): String = name.lowercase().trim()
    }
}
