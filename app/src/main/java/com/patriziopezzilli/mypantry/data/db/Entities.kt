package com.patriziopezzilli.mypantry.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.util.UUID

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val emoji: String = "📦",
    val order: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long? = createdAt,
    val remoteUpdatedAt: Long? = null
) {
    companion object {
        fun suggestedEmoji(name: String): String {
            val lower = name.lowercase()
            return when {
                lower.contains("frig") || lower.contains("fridge") -> "🧊"
                lower.contains("freez") || lower.contains("congel") -> "❄️"
                lower.contains("dispensa") || lower.contains("pantry") -> "🏠"
                lower.contains("frutta") || lower.contains("verdur") || lower.contains("fruit") || lower.contains("veget") -> "🥬"
                lower.contains("carne") || lower.contains("meat") -> "🥩"
                lower.contains("latti") || lower.contains("dairy") -> "🧀"
                lower.contains("bevand") || lower.contains("drink") || lower.contains("beverage") -> "🥤"
                lower.contains("snack") || lower.contains("dolc") -> "🍪"
                lower.contains("cantin") -> "🍷"
                else -> "📦"
            }
        }
    }
}

@Entity(
    tableName = "subcategories",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId")]
)
data class SubcategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val categoryId: String,
    val name: String,
    val emoji: String = "📦",
    val order: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long? = createdAt,
    val remoteUpdatedAt: Long? = null
)

@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("subcategoryId")]
)
data class ProductEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val categoryId: String,
    val name: String,
    val expirationDate: Long,
    val quantity: String? = null,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isConsumed: Boolean = false,
    val consumedAt: Long? = null,
    val updatedAt: Long? = createdAt,
    val remoteUpdatedAt: Long? = null,
    val wasteRecordedAt: Long? = null,
    val subcategoryId: String? = null,
    val price: Double? = null,
    val openedAt: Long? = null,
    val originalExpirationDate: Long? = null,
    val frozenAt: Long? = null,
    val thawedAt: Long? = null,
    val expirationBeforeFreeze: Long? = null
) {
    val isOpened: Boolean get() = openedAt != null
    val isFrozen: Boolean get() = frozenAt != null && thawedAt == null
    val wasThawed: Boolean get() = thawedAt != null
}

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("productId")]
)
data class ReminderEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val productId: String,
    val daysBefore: Int,
    val isEnabled: Boolean = true
)

@Serializable
data class ShoppingItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: String = "",
    val category: String = "",
    val isPurchased: Boolean = false,
    val priority: Priority = Priority.MEDIUM,
    val addedToPantryAt: Long? = null
) {
    @Serializable
    enum class Priority(val rawValue: String) {
        HIGH("Alta"),
        MEDIUM("Media"),
        LOW("Bassa");

        companion object {
            fun fromRaw(raw: String): Priority {
                entries.firstOrNull { it.rawValue == raw }?.let { return it }
                return when (raw.lowercase()) {
                    "high" -> HIGH
                    "low" -> LOW
                    else -> MEDIUM
                }
            }
        }
    }
}

@Entity(tableName = "shopping_lists")
data class ShoppingListEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val items: List<ShoppingItem> = emptyList(),
    val isPurchased: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val purchasedAt: Long? = null,
    val remoteUpdatedAt: Long? = null
) {
    val completedItemsCount: Int get() = items.count { it.isPurchased }
    val allItemsPurchased: Boolean get() = items.isNotEmpty() && items.all { it.isPurchased }
    val progress: Float get() = if (items.isEmpty()) 0f else completedItemsCount.toFloat() / items.size.toFloat()
    val itemsToStore: List<ShoppingItem> get() = items.filter { it.isPurchased && it.addedToPantryAt == null }
}

@Entity(tableName = "family_streak")
data class FamilyStreakEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastUpdatedDate: Long = System.currentTimeMillis(),
    val totalDaysTracked: Int = 0,
    val totalProductsConsumed: Int = 0,
    val totalProductsWasted: Int = 0,
    val lastWasteAt: Long? = null,
    val trackingStartedAt: Long? = System.currentTimeMillis(),
    val ownConsumed: Int = 0,
    val ownWasted: Int = 0,
    val othersConsumed: Int = 0,
    val othersWasted: Int = 0,
    val legacyConsumed: Int = 0,
    val legacyWasted: Int = 0
) {
    val deviceId: String get() = id
}

@Entity(tableName = "purchase_patterns", indices = [Index("productName", unique = true)])
data class PurchasePatternEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val productName: String,
    val averageDays: Double = 0.0,
    val consumptionCount: Int = 0,
    val lastConsumedAt: Long? = null,
    val lastPurchasedAt: Long? = null,
    val purchaseIntervalDays: Double? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val suggestedExpirationDays: Int
        get() = if (consumptionCount >= 2) kotlin.math.ceil(averageDays).toInt() else 0
}

@Entity(tableName = "pantry_events", indices = [Index("dedupeKey", unique = true), Index("date")])
data class PantryEventEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val kindRaw: String,
    val date: Long,
    val productId: String,
    val productName: String,
    val displayName: String,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val daysBeforeExpiration: Int? = null,
    val daysHeld: Int? = null,
    val originRaw: String,
    val dedupeKey: String,
    val price: Double? = null,
    val quantity: String? = null
) {
    enum class Kind(val rawValue: String) {
        ADDED("added"),
        CONSUMED("consumed"),
        WASTED("wasted"),
        DELETED("deleted"),
        FROZEN("frozen");

        companion object {
            fun fromRaw(raw: String): Kind = entries.firstOrNull { it.rawValue == raw } ?: ADDED
        }
    }

    enum class Origin(val rawValue: String) {
        LOCAL("local"),
        REMOTE("remote"),
        BACKFILL("backfill");

        companion object {
            fun fromRaw(raw: String): Origin = entries.firstOrNull { it.rawValue == raw } ?: LOCAL
        }
    }

    val kind: Kind get() = Kind.fromRaw(kindRaw)
    val origin: Origin get() = Origin.fromRaw(originRaw)

    companion object {
        fun dedupeKey(kind: Kind, productId: String): String = "${kind.rawValue}-$productId"
    }
}
