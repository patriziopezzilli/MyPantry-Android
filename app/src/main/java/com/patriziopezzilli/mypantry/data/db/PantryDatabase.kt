package com.patriziopezzilli.mypantry.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        CategoryEntity::class,
        SubcategoryEntity::class,
        ProductEntity::class,
        ReminderEntity::class,
        ShoppingListEntity::class,
        FamilyStreakEntity::class,
        PurchasePatternEntity::class,
        PantryEventEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class PantryDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun subcategoryDao(): SubcategoryDao
    abstract fun productDao(): ProductDao
    abstract fun reminderDao(): ReminderDao
    abstract fun shoppingListDao(): ShoppingListDao
    abstract fun familyStreakDao(): FamilyStreakDao
    abstract fun purchasePatternDao(): PurchasePatternDao
    abstract fun pantryEventDao(): PantryEventDao

    companion object {
        fun create(context: Context): Pair<PantryDatabase, Boolean> {
            return try {
                val db = Room.databaseBuilder(
                    context.applicationContext,
                    PantryDatabase::class.java,
                    "mypantry.db"
                ).build()
                db to false
            } catch (_: Exception) {
                context.deleteDatabase("mypantry.db")
                val recovered = Room.databaseBuilder(
                    context.applicationContext,
                    PantryDatabase::class.java,
                    "mypantry.db"
                ).build()
                recovered to true
            }
        }
    }
}
