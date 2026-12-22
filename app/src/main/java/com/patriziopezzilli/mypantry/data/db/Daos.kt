package com.patriziopezzilli.mypantry.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY `order` ASC, createdAt ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY `order` ASC, createdAt ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    @Query("UPDATE categories SET remoteUpdatedAt = NULL")
    suspend fun clearRemoteMarkers()
}

@Dao
interface SubcategoryDao {
    @Query("SELECT * FROM subcategories ORDER BY `order` ASC, createdAt ASC")
    fun observeAll(): Flow<List<SubcategoryEntity>>

    @Query("SELECT * FROM subcategories ORDER BY `order` ASC, createdAt ASC")
    suspend fun getAll(): List<SubcategoryEntity>

    @Query("SELECT * FROM subcategories WHERE categoryId = :categoryId ORDER BY `order` ASC, createdAt ASC")
    suspend fun getByCategory(categoryId: String): List<SubcategoryEntity>

    @Query("SELECT * FROM subcategories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SubcategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(subcategory: SubcategoryEntity)

    @Query("DELETE FROM subcategories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE subcategories SET remoteUpdatedAt = NULL")
    suspend fun clearRemoteMarkers()
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY expirationDate ASC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY expirationDate ASC")
    suspend fun getAll(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE isConsumed = 0 ORDER BY expirationDate ASC")
    suspend fun getActive(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE categoryId = :categoryId")
    suspend fun getByCategory(categoryId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE subcategoryId = :subcategoryId")
    suspend fun getBySubcategory(subcategoryId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProductEntity?

    @Query("SELECT COUNT(*) FROM products WHERE isConsumed = 0")
    suspend fun countActive(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(products: List<ProductEntity>)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE products SET subcategoryId = NULL, updatedAt = :updatedAt WHERE subcategoryId = :subcategoryId")
    suspend fun clearSubcategory(subcategoryId: String, updatedAt: Long)

    @Query("UPDATE products SET categoryId = :targetCategoryId WHERE categoryId = :sourceCategoryId")
    suspend fun reassignCategory(sourceCategoryId: String, targetCategoryId: String)

    @Query("UPDATE products SET remoteUpdatedAt = NULL")
    suspend fun clearRemoteMarkers()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE productId = :productId ORDER BY daysBefore ASC")
    suspend fun getByProduct(productId: String): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reminders: List<ReminderEntity>)

    @Query("DELETE FROM reminders WHERE productId = :productId")
    suspend fun deleteByProduct(productId: String)
}

@Dao
interface ShoppingListDao {
    @Query("SELECT * FROM shopping_lists ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists ORDER BY createdAt DESC")
    suspend fun getAll(): List<ShoppingListEntity>

    @Query("SELECT * FROM shopping_lists WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ShoppingListEntity?

    @Query("SELECT COUNT(*) FROM shopping_lists")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(list: ShoppingListEntity)

    @Query("DELETE FROM shopping_lists WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM shopping_lists")
    suspend fun deleteAll()

    @Query("UPDATE shopping_lists SET remoteUpdatedAt = NULL")
    suspend fun clearRemoteMarkers()
}

@Dao
interface FamilyStreakDao {
    @Query("SELECT * FROM family_streak LIMIT 1")
    fun observe(): Flow<FamilyStreakEntity?>

    @Query("SELECT * FROM family_streak LIMIT 1")
    suspend fun get(): FamilyStreakEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(streak: FamilyStreakEntity)
}

@Dao
interface PurchasePatternDao {
    @Query("SELECT * FROM purchase_patterns")
    fun observeAll(): Flow<List<PurchasePatternEntity>>

    @Query("SELECT * FROM purchase_patterns")
    suspend fun getAll(): List<PurchasePatternEntity>

    @Query("SELECT * FROM purchase_patterns WHERE productName = :name LIMIT 1")
    suspend fun getByName(name: String): PurchasePatternEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pattern: PurchasePatternEntity)
}

@Dao
interface PantryEventDao {
    @Query("SELECT * FROM pantry_events ORDER BY date ASC")
    fun observeAll(): Flow<List<PantryEventEntity>>

    @Query("SELECT * FROM pantry_events ORDER BY date ASC")
    suspend fun getAll(): List<PantryEventEntity>

    @Query("SELECT * FROM pantry_events WHERE date >= :since ORDER BY date ASC")
    suspend fun getSince(since: Long): List<PantryEventEntity>

    @Query("SELECT COUNT(*) FROM pantry_events WHERE dedupeKey = :key")
    suspend fun countByDedupeKey(key: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: PantryEventEntity)

    @Query("DELETE FROM pantry_events WHERE dedupeKey = :key")
    suspend fun deleteByDedupeKey(key: String): Int

    @Query("DELETE FROM pantry_events WHERE date < :cutoff")
    suspend fun deleteBefore(cutoff: Long): Int
}
