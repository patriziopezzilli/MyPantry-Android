package com.patriziopezzilli.mypantry.core

import java.security.SecureRandom
import java.text.Normalizer

data class CloudCategory(
    val id: String,
    val name: String,
    val emoji: String,
    val order: Int? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val isDeleted: Boolean = false
)

data class CloudSubcategory(
    val id: String,
    val categoryId: String,
    val name: String,
    val emoji: String,
    val order: Int? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val isDeleted: Boolean = false
)

data class CloudProduct(
    val id: String,
    val categoryId: String,
    val name: String,
    val expirationDate: Long,
    val quantity: String? = null,
    val notes: String? = null,
    val reminderDays: List<Int> = emptyList(),
    val hasReminderField: Boolean = true,
    val isConsumed: Boolean = false,
    val consumedAt: Long? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val isDeleted: Boolean = false,
    val subcategoryId: String? = null,
    val hasSubcategoryField: Boolean = true,
    val price: Double? = null,
    val hasPriceField: Boolean = true,
    val openedAt: Long? = null,
    val originalExpirationDate: Long? = null,
    val hasOpenedField: Boolean = true,
    val wasteRecordedAt: Long? = null,
    val hasWasteField: Boolean = true,
    val frozenAt: Long? = null,
    val thawedAt: Long? = null,
    val expirationBeforeFreeze: Long? = null,
    val hasFrozenField: Boolean = true
)

data class CloudShoppingItem(
    val id: String,
    val name: String,
    val quantity: String,
    val category: String,
    val isPurchased: Boolean,
    val priority: String,
    val addedToPantryAt: Long? = null
)

data class CloudShoppingList(
    val id: String,
    val name: String,
    val items: List<CloudShoppingItem>,
    val isPurchased: Boolean,
    val createdAt: Long,
    val updatedAt: Long? = null,
    val purchasedAt: Long? = null,
    val isDeleted: Boolean = false
)

data class CloudStreak(
    val devices: Map<String, Device> = emptyMap(),
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val legacyConsumed: Int = 0,
    val legacyWasted: Int = 0,
    val updatedAt: Long? = null,
    val devicesUpdatedAt: Long? = null
) {
    data class Device(
        val lastWasteAt: Long? = null,
        val trackingStartedAt: Long? = null,
        val longestStreak: Int = 0,
        val consumed: Int = 0,
        val wasted: Int = 0,
        val legacyConsumed: Int = 0,
        val legacyWasted: Int = 0
    )

    fun legacyStart(): Long? {
        val upd = updatedAt ?: return null
        if (devicesUpdatedAt != null && devicesUpdatedAt >= upd) return null
        val day = ExpirationPolicy.startOfDayMillis(upd)
        return ExpirationPolicy.addDays(day, -currentStreak)
    }
}

data class CloudPreferences(
    val currencyCode: String? = null,
    val currencyChangedAt: Long? = null
)

sealed class CloudEntityKind {
    data object Category : CloudEntityKind()
    data class Subcategory(val categoryId: String) : CloudEntityKind()
    data class Product(val categoryId: String) : CloudEntityKind()
    data object ShoppingList : CloudEntityKind()
}

sealed class RemoteRecord {
    data class Category(val value: CloudCategory) : RemoteRecord()
    data class Subcategory(val value: CloudSubcategory) : RemoteRecord()
    data class Product(val value: CloudProduct) : RemoteRecord()
    data class ShoppingList(val value: CloudShoppingList) : RemoteRecord()
}

sealed class RemoteChange {
    data class Upsert(val record: RemoteRecord, val isLocalEcho: Boolean) : RemoteChange()
    data class Removed(val kind: CloudEntityKind, val id: String) : RemoteChange()
}

data class RemoteBatch(
    val kind: CloudEntityKind,
    val changes: List<RemoteChange>,
    val isFromServer: Boolean,
    val allIds: Set<String>
)

sealed class CloudWrite {
    data class UpsertCategory(val category: CloudCategory) : CloudWrite()
    data class UpsertSubcategory(val subcategory: CloudSubcategory) : CloudWrite()
    data class UpsertProduct(val product: CloudProduct) : CloudWrite()
    data class UpsertShoppingList(val list: CloudShoppingList) : CloudWrite()
    data class DeleteCategory(val id: String, val productIds: List<String>, val subcategoryIds: List<String>) : CloudWrite()
    data class DeleteSubcategory(val id: String, val categoryId: String) : CloudWrite()
    data class DeleteProduct(val id: String, val categoryId: String) : CloudWrite()
    data class DeleteShoppingList(val id: String) : CloudWrite()
    data class Streak(val streak: CloudStreak) : CloudWrite()
    data class Preferences(val preferences: CloudPreferences) : CloudWrite()
}

sealed class CloudError(message: String = "") : Exception(message) {
    data object NotSignedIn : CloudError("not_signed_in")
    data object PantryNotFound : CloudError("pantry_not_found")
    data object CodeGenerationFailed : CloudError("code_generation")
    data class Network(val detail: String) : CloudError(detail)
}

interface CloudSyncing {
    suspend fun createPantry(): String
    suspend fun joinPantry(code: String)
    suspend fun leavePantry(code: String)

    fun startListening(code: String, onBatch: (RemoteBatch) -> Unit)
    fun listenToCategoryContents(categoryId: String)
    fun stopListeningToCategoryContents(categoryId: String)
    fun stopListening()

    fun write(write: CloudWrite, code: String)
    suspend fun fetchStreak(code: String): CloudStreak?
    fun listenToStreak(code: String, onChange: (CloudStreak) -> Unit)
    suspend fun fetchPreferences(code: String): CloudPreferences?
    suspend fun fetchSnapshot(code: String): List<RemoteBatch>
}

object ServerTimestampSentinel

object CloudRecordMapper {
    fun document(category: CloudCategory): Map<String, Any?> = buildMap {
        put("name", category.name)
        put("emoji", category.emoji)
        put("updatedAt", ServerTimestampSentinel)
        category.order?.let { put("order", it) }
        category.createdAt?.let { put("createdAt", it) }
    }

    fun tombstone(): Map<String, Any?> = mapOf(
        "isDeleted" to true,
        "updatedAt" to ServerTimestampSentinel
    )

    fun category(id: String, data: Map<String, Any?>): CloudCategory? {
        val name = data["name"] as? String ?: return null
        return CloudCategory(
            id = id,
            name = name,
            emoji = data["emoji"] as? String ?: "📦",
            order = (data["order"] as? Number)?.toInt(),
            createdAt = data["createdAt"] as? Long,
            updatedAt = data["updatedAt"] as? Long,
            isDeleted = data["isDeleted"] as? Boolean ?: false
        )
    }

    fun document(subcategory: CloudSubcategory): Map<String, Any?> = buildMap {
        put("name", subcategory.name)
        put("emoji", subcategory.emoji)
        put("updatedAt", ServerTimestampSentinel)
        subcategory.order?.let { put("order", it) }
        subcategory.createdAt?.let { put("createdAt", it) }
    }

    fun subcategory(id: String, categoryId: String, data: Map<String, Any?>): CloudSubcategory? {
        val name = data["name"] as? String ?: return null
        return CloudSubcategory(
            id = id,
            categoryId = categoryId,
            name = name,
            emoji = data["emoji"] as? String ?: "📦",
            order = (data["order"] as? Number)?.toInt(),
            createdAt = data["createdAt"] as? Long,
            updatedAt = data["updatedAt"] as? Long,
            isDeleted = data["isDeleted"] as? Boolean ?: false
        )
    }

    fun document(product: CloudProduct): Map<String, Any?> = buildMap {
        put("name", product.name)
        put("expirationDate", product.expirationDate)
        put("reminders", product.reminderDays)
        put("isConsumed", product.isConsumed)
        put("updatedAt", ServerTimestampSentinel)
        put("quantity", product.quantity)
        put("notes", product.notes)
        put("consumedAt", product.consumedAt)
        put("subcategoryId", product.subcategoryId)
        put("price", product.price)
        put("openedAt", product.openedAt)
        put("originalExpirationDate", product.originalExpirationDate)
        put("wasteRecordedAt", product.wasteRecordedAt)
        put("frozenAt", product.frozenAt)
        put("thawedAt", product.thawedAt)
        put("expirationBeforeFreeze", product.expirationBeforeFreeze)
        product.createdAt?.let { put("createdAt", it) }
    }

    fun product(id: String, categoryId: String, data: Map<String, Any?>): CloudProduct? {
        val name = data["name"] as? String ?: return null
        val expirationDate = data["expirationDate"] as? Long ?: return null
        val rawReminders = (data["reminders"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }
        return CloudProduct(
            id = id,
            categoryId = categoryId,
            name = name,
            expirationDate = expirationDate,
            quantity = data["quantity"] as? String,
            notes = data["notes"] as? String,
            reminderDays = rawReminders ?: emptyList(),
            hasReminderField = data["reminders"] is List<*>,
            isConsumed = data["isConsumed"] as? Boolean ?: false,
            consumedAt = data["consumedAt"] as? Long,
            createdAt = data["createdAt"] as? Long,
            updatedAt = data["updatedAt"] as? Long,
            isDeleted = data["isDeleted"] as? Boolean ?: false,
            subcategoryId = data["subcategoryId"] as? String,
            hasSubcategoryField = data.containsKey("subcategoryId"),
            price = (data["price"] as? Number)?.toDouble(),
            hasPriceField = data.containsKey("price"),
            openedAt = data["openedAt"] as? Long,
            originalExpirationDate = data["originalExpirationDate"] as? Long,
            hasOpenedField = data.containsKey("openedAt"),
            wasteRecordedAt = data["wasteRecordedAt"] as? Long,
            hasWasteField = data.containsKey("wasteRecordedAt"),
            frozenAt = data["frozenAt"] as? Long,
            thawedAt = data["thawedAt"] as? Long,
            expirationBeforeFreeze = data["expirationBeforeFreeze"] as? Long,
            hasFrozenField = data.containsKey("frozenAt")
        )
    }

    fun document(list: CloudShoppingList): Map<String, Any?> = buildMap {
        put("name", list.name)
        put("items", list.items.map { item ->
            buildMap<String, Any?> {
                put("id", item.id)
                put("name", item.name)
                put("quantity", item.quantity)
                put("category", item.category)
                put("isPurchased", item.isPurchased)
                put("priority", item.priority)
                item.addedToPantryAt?.let { put("addedToPantryAt", it) }
            }
        })
        put("isPurchased", list.isPurchased)
        put("createdAt", list.createdAt)
        put("updatedAt", ServerTimestampSentinel)
        put("purchasedAt", list.purchasedAt)
    }

    @Suppress("UNCHECKED_CAST")
    fun shoppingList(id: String, data: Map<String, Any?>): CloudShoppingList? {
        val name = data["name"] as? String ?: return null
        val rawItems = (data["items"] as? List<Map<String, Any?>>).orEmpty()
        val items = rawItems.mapNotNull { shoppingItem(it) }
        val createdAt = data["createdAt"] as? Long ?: 0L
        return CloudShoppingList(
            id = id,
            name = name,
            items = items,
            isPurchased = data["isPurchased"] as? Boolean ?: false,
            createdAt = createdAt,
            updatedAt = data["updatedAt"] as? Long,
            purchasedAt = data["purchasedAt"] as? Long,
            isDeleted = data["isDeleted"] as? Boolean ?: false
        )
    }

    fun shoppingItem(data: Map<String, Any?>): CloudShoppingItem? {
        val name = data["name"] as? String ?: return null
        val category = data["category"] as? String ?: ""
        val id = (data["id"] as? String)?.takeIf { it.isNotBlank() } ?: stableId(name + category)
        return CloudShoppingItem(
            id = id,
            name = name,
            quantity = data["quantity"] as? String ?: "",
            category = category,
            isPurchased = data["isPurchased"] as? Boolean ?: false,
            priority = data["priority"] as? String ?: "Media",
            addedToPantryAt = data["addedToPantryAt"] as? Long
        )
    }

    fun document(streak: CloudStreak): Map<String, Any?> = mapOf(
        "devices" to streak.devices.mapValues { (_, device) ->
            buildMap<String, Any?> {
                put("longestStreak", device.longestStreak)
                put("consumed", device.consumed)
                put("wasted", device.wasted)
                put("legacyConsumed", device.legacyConsumed)
                put("legacyWasted", device.legacyWasted)
                device.lastWasteAt?.let { put("lastWasteAt", it) }
                device.trackingStartedAt?.let { put("trackingStartedAt", it) }
            }
        },
        "currentStreak" to streak.currentStreak,
        "longestStreak" to streak.longestStreak,
        "updatedAt" to ServerTimestampSentinel,
        "devicesUpdatedAt" to ServerTimestampSentinel
    )

    @Suppress("UNCHECKED_CAST")
    fun streak(data: Map<String, Any?>): CloudStreak {
        val rawDevices = data["devices"] as? Map<String, Any?> ?: emptyMap()
        val devices = rawDevices.mapNotNull { (k, v) ->
            val fields = v as? Map<String, Any?> ?: return@mapNotNull null
            k to CloudStreak.Device(
                lastWasteAt = fields["lastWasteAt"] as? Long,
                trackingStartedAt = fields["trackingStartedAt"] as? Long,
                longestStreak = (fields["longestStreak"] as? Number)?.toInt() ?: 0,
                consumed = (fields["consumed"] as? Number)?.toInt() ?: 0,
                wasted = (fields["wasted"] as? Number)?.toInt() ?: 0,
                legacyConsumed = (fields["legacyConsumed"] as? Number)?.toInt() ?: 0,
                legacyWasted = (fields["legacyWasted"] as? Number)?.toInt() ?: 0
            )
        }.toMap()
        return CloudStreak(
            devices = devices,
            currentStreak = (data["currentStreak"] as? Number)?.toInt() ?: 0,
            longestStreak = (data["longestStreak"] as? Number)?.toInt() ?: 0,
            legacyConsumed = (data["totalProductsConsumed"] as? Number)?.toInt() ?: 0,
            legacyWasted = (data["totalProductsWasted"] as? Number)?.toInt() ?: 0,
            updatedAt = data["updatedAt"] as? Long,
            devicesUpdatedAt = data["devicesUpdatedAt"] as? Long
        )
    }

    fun document(preferences: CloudPreferences): Map<String, Any?> = mapOf(
        "currencyCode" to preferences.currencyCode,
        "currencyChangedAt" to preferences.currencyChangedAt,
        "updatedAt" to ServerTimestampSentinel
    )

    fun preferences(data: Map<String, Any?>): CloudPreferences = CloudPreferences(
        currencyCode = (data["currencyCode"] as? String)?.takeIf { it.length == 3 }?.uppercase(),
        currencyChangedAt = data["currencyChangedAt"] as? Long
    )

    fun stableId(text: String): String {
        val bytes = ByteArray(16)
        text.toByteArray(Charsets.UTF_8).forEachIndexed { index, b ->
            bytes[index % 16] = (bytes[index % 16].toInt() * 31 + b.toInt()).toByte()
        }
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x40).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        val hex = bytes.joinToString("") { "%02x".format(it) }
        return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20, 32)}"
    }
}

object PantryCode {
    const val LENGTH = 6
    private val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray()
    private val random = SecureRandom()

    fun generate(): String = buildString(LENGTH) {
        repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.size)]) }
    }

    fun normalize(input: String): String =
        input.uppercase().filter { it in ALPHABET }.take(LENGTH)

    fun isValid(code: String): Boolean =
        code.length == LENGTH && code.all { it in ALPHABET }
}
