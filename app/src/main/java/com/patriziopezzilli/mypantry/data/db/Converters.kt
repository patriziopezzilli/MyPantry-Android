package com.patriziopezzilli.mypantry.data.db

import androidx.room.TypeConverter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromShoppingItems(items: List<ShoppingItem>): String = json.encodeToString(items)

    @TypeConverter
    fun toShoppingItems(raw: String): List<ShoppingItem> =
        if (raw.isBlank()) emptyList() else try {
            json.decodeFromString(raw)
        } catch (_: Exception) {
            emptyList()
        }
}
