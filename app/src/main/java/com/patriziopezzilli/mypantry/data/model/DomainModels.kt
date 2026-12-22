package com.patriziopezzilli.mypantry.data.model

import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.ExpirationStatus
import com.patriziopezzilli.mypantry.data.db.CategoryEntity
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.db.ReminderEntity
import com.patriziopezzilli.mypantry.data.db.SubcategoryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class ProductItem(
    val entity: ProductEntity,
    val reminders: List<ReminderEntity> = emptyList(),
    val category: CategoryEntity? = null,
    val subcategory: SubcategoryEntity? = null
) {
    val id: String get() = entity.id
    val name: String get() = entity.name
    val expirationDate: Long get() = entity.expirationDate
    val quantity: String? get() = entity.quantity
    val notes: String? get() = entity.notes
    val isConsumed: Boolean get() = entity.isConsumed
    val price: Double? get() = entity.price
    val isOpened: Boolean get() = entity.isOpened
    val isFrozen: Boolean get() = entity.isFrozen
    val wasThawed: Boolean get() = entity.wasThawed

    fun daysUntilExpiration(now: Long = System.currentTimeMillis()): Int =
        ExpirationPolicy.daysUntil(entity.expirationDate, now)

    fun expirationStatus(now: Long = System.currentTimeMillis()): ExpirationStatus =
        ExpirationPolicy.status(daysUntilExpiration(now))

    fun isExpired(now: Long = System.currentTimeMillis()): Boolean =
        daysUntilExpiration(now) < 0

    fun needsAttention(now: Long = System.currentTimeMillis()): Boolean =
        !entity.isConsumed && ExpirationPolicy.needsAttention(daysUntilExpiration(now))

    fun daysInFreezer(now: Long = System.currentTimeMillis()): Int? {
        val frozenAt = entity.frozenAt ?: return null
        if (!entity.isFrozen) return null
        return wholeDaysBetween(frozenAt, now)
    }

    fun daysSinceOpened(now: Long = System.currentTimeMillis()): Int? {
        val openedAt = entity.openedAt ?: return null
        return wholeDaysBetween(openedAt, now)
    }

    val enabledReminderDays: List<Int>
        get() = reminders.filter { it.isEnabled }.map { it.daysBefore }.sorted()

    private fun wholeDaysBetween(startMillis: Long, endMillis: Long): Int {
        val zone = ZoneId.systemDefault()
        val d1 = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate()
        val d2 = Instant.ofEpochMilli(endMillis).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(d1, d2).toInt()
    }
}

data class SubcategoryWithProducts(
    val entity: SubcategoryEntity,
    val products: List<ProductItem>
) {
    val id: String get() = entity.id
    val name: String get() = entity.name
    val emoji: String get() = entity.emoji
    val activeProducts: List<ProductItem> get() = products.filter { !it.isConsumed }
    val allProducts: List<ProductItem> get() = products
    fun expiringCount(now: Long = System.currentTimeMillis()): Int = products.count { it.needsAttention(now) }
}

data class CategoryWithContents(
    val entity: CategoryEntity,
    val subcategories: List<SubcategoryWithProducts>,
    val products: List<ProductItem>
) {
    val id: String get() = entity.id
    val name: String get() = entity.name
    val emoji: String get() = entity.emoji
    val activeProducts: List<ProductItem> get() = products.filter { !it.isConsumed }
    val allProducts: List<ProductItem> get() = products
    val productCount: Int get() = activeProducts.size
    fun expiringCount(now: Long = System.currentTimeMillis()): Int = products.count { it.needsAttention(now) }

    fun subcategory(id: String?): SubcategoryWithProducts? =
        if (id == null) null else subcategories.firstOrNull { it.id == id }
}
