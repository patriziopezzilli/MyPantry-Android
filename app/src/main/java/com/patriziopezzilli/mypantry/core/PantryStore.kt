package com.patriziopezzilli.mypantry.core

import android.content.Context
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.intake.CategoryMatcher
import com.patriziopezzilli.mypantry.core.intake.FreezerShelfLife
import com.patriziopezzilli.mypantry.core.intake.OpenedShelfLife
import com.patriziopezzilli.mypantry.core.intake.ProductClassifier
import com.patriziopezzilli.mypantry.core.intake.ProductDraft
import com.patriziopezzilli.mypantry.data.db.CategoryDao
import com.patriziopezzilli.mypantry.data.db.CategoryEntity
import com.patriziopezzilli.mypantry.data.db.PantryEventDao
import com.patriziopezzilli.mypantry.data.db.PantryEventEntity
import com.patriziopezzilli.mypantry.data.db.ProductDao
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.db.PurchasePatternDao
import com.patriziopezzilli.mypantry.data.db.PurchasePatternEntity
import com.patriziopezzilli.mypantry.data.db.ReminderDao
import com.patriziopezzilli.mypantry.data.db.ReminderEntity
import com.patriziopezzilli.mypantry.data.db.ShoppingItem
import com.patriziopezzilli.mypantry.data.db.ShoppingListDao
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.data.db.SubcategoryDao
import com.patriziopezzilli.mypantry.data.db.SubcategoryEntity
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.data.model.ProductItem
import com.patriziopezzilli.mypantry.data.model.SubcategoryWithProducts
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.services.PantryEventLog
import com.patriziopezzilli.mypantry.services.ProductSource
import com.patriziopezzilli.mypantry.services.SmartReminderService
import com.patriziopezzilli.mypantry.services.StreakService
import com.patriziopezzilli.mypantry.services.SyncEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.UUID

class PantryStore(
    private val context: Context,
    private val categoryDao: CategoryDao,
    private val subcategoryDao: SubcategoryDao,
    private val productDao: ProductDao,
    private val reminderDao: ReminderDao,
    private val shoppingListDao: ShoppingListDao,
    private val patternDao: PurchasePatternDao,
    private val eventDao: PantryEventDao,
    private val sync: SyncEngine,
    private val notifications: NotificationScheduler,
    private val streak: StreakService,
    private val patterns: SmartReminderService,
    private val analytics: AnalyticsService,
    private val events: PantryEventLog,
    private val clock: AppClock = AppClock.system
) {
    enum class SubcategoryDeletion { MOVE_TO_PARENT, DELETE_PRODUCTS }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    var onShoppingListChanged: ((ShoppingListEntity) -> Unit)? = null
    var onProductsChanged: (() -> Unit)? = null

    val categoriesFlow: StateFlow<List<CategoryWithContents>> = combine(
        categoryDao.observeAll(),
        subcategoryDao.observeAll(),
        productDao.observeAll(),
        reminderDao.observeAll()
    ) { cats, subs, prods, rems ->
        val remsByProduct = rems.groupBy { it.productId }
        val catsById = cats.associateBy { it.id }
        val subsById = subs.associateBy { it.id }
        val subsByCat = subs.groupBy { it.categoryId }
        val prodsByCat = prods.groupBy { it.categoryId }

        cats.map { cat ->
            val catProds = prodsByCat[cat.id].orEmpty().map { p ->
                ProductItem(
                    entity = p,
                    reminders = remsByProduct[p.id].orEmpty().sortedBy { it.daysBefore },
                    category = catsById[p.categoryId],
                    subcategory = p.subcategoryId?.let { subsById[it] }
                )
            }
            val catSubs = subsByCat[cat.id].orEmpty().map { sub ->
                SubcategoryWithProducts(
                    entity = sub,
                    products = catProds.filter { it.entity.subcategoryId == sub.id }
                )
            }
            CategoryWithContents(entity = cat, subcategories = catSubs, products = catProds)
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val shoppingListsFlow: StateFlow<List<ShoppingListEntity>> =
        shoppingListDao.observeAll().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val patternsFlow: StateFlow<List<PurchasePatternEntity>> =
        patternDao.observeAll().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val eventsFlow: StateFlow<List<PantryEventEntity>> =
        eventDao.observeAll().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val streakFlow: Flow<com.patriziopezzilli.mypantry.data.db.FamilyStreakEntity?> = streak.observeStreak()

    fun clearError() {
        _lastError.value = null
    }

    // MARK: - Categories

    suspend fun addCategory(name: String, emoji: String): CategoryEntity? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val order = (categoryDao.getAll().maxOfOrNull { it.order } ?: -1) + 1
            val now = clock.now()
            val cat = CategoryEntity(name = trimmed, emoji = emoji, order = order, createdAt = now, updatedAt = now)
            categoryDao.upsert(cat)
            sync.push(cat)
            analytics.trackCategoryCreated()
            cat
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
            null
        }
    }

    suspend fun updateCategory(category: CategoryEntity, name: String, emoji: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        try {
            val updated = category.copy(name = trimmed, emoji = emoji, updatedAt = clock.now())
            categoryDao.upsert(updated)
            sync.push(updated)
            analytics.trackCategoryUpdated()
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    suspend fun deleteCategory(category: CategoryWithContents) {
        try {
            val productIds = category.products.map { it.id }
            val subIds = category.subcategories.map { it.id }
            val activeCount = category.activeProducts.size
            for (p in category.products) {
                events.recordRemoval(p.entity)
            }
            categoryDao.deleteById(category.id)
            sync.deleteCategory(category.id, productIds, subIds)
            productsChanged()
            analytics.trackCategoryDeleted(activeCount)
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    // MARK: - Subcategories

    suspend fun addSubcategory(name: String, emoji: String, categoryId: String): SubcategoryEntity? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val order = (subcategoryDao.getByCategory(categoryId).maxOfOrNull { it.order } ?: -1) + 1
            val now = clock.now()
            val sub = SubcategoryEntity(
                categoryId = categoryId,
                name = trimmed,
                emoji = emoji,
                order = order,
                createdAt = now,
                updatedAt = now
            )
            subcategoryDao.upsert(sub)
            sync.push(sub)
            analytics.trackSubcategoryCreated()
            sub
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
            null
        }
    }

    suspend fun updateSubcategory(subcategory: SubcategoryEntity, name: String, emoji: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        try {
            val updated = subcategory.copy(name = trimmed, emoji = emoji, updatedAt = clock.now())
            subcategoryDao.upsert(updated)
            sync.push(updated)
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    suspend fun deleteSubcategory(subcategory: SubcategoryWithProducts, disposition: SubcategoryDeletion) {
        try {
            val now = clock.now()
            val moved = mutableListOf<ProductEntity>()
            val deletedIds = mutableListOf<String>()
            for (p in subcategory.products) {
                when (disposition) {
                    SubcategoryDeletion.MOVE_TO_PARENT -> {
                        val upd = p.entity.copy(subcategoryId = null, updatedAt = now)
                        productDao.upsert(upd)
                        moved.add(upd)
                    }
                    SubcategoryDeletion.DELETE_PRODUCTS -> {
                        if (p.isExpired(now) && !p.isConsumed) streak.recordWaste(p.entity)
                        events.recordRemoval(p.entity)
                        deletedIds.add(p.id)
                        productDao.deleteById(p.id)
                    }
                }
            }
            subcategoryDao.deleteById(subcategory.id)
            moved.forEach { sync.push(it) }
            deletedIds.forEach { sync.deleteProduct(it, subcategory.entity.categoryId) }
            sync.deleteSubcategory(subcategory.id, subcategory.entity.categoryId)
            productsChanged()
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    suspend fun moveProduct(product: ProductEntity, toSubcategoryId: String?) {
        if (toSubcategoryId != null) {
            val sub = subcategoryDao.getById(toSubcategoryId)
            if (sub == null || sub.categoryId != product.categoryId) return
        }
        try {
            val upd = product.copy(subcategoryId = toSubcategoryId, updatedAt = clock.now())
            productDao.upsert(upd)
            sync.push(upd)
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    // MARK: - Products

    suspend fun addProduct(draft: ProductDraft, category: CategoryEntity, source: ProductSource): ProductEntity? =
        addProducts(listOf(draft to category), source).firstOrNull()

    suspend fun addProducts(
        items: List<Pair<ProductDraft, CategoryEntity>>,
        source: ProductSource
    ): List<ProductEntity> {
        val added = mutableListOf<ProductEntity>()
        val now = clock.now()
        try {
            for ((draft, category) in items) {
                if (draft.trimmedName.isEmpty()) continue
                val subId = draft.subcategoryId?.takeIf { id ->
                    subcategoryDao.getById(id)?.categoryId == category.id
                }
                val product = ProductEntity(
                    categoryId = category.id,
                    name = draft.trimmedName,
                    expirationDate = draft.expirationDate,
                    quantity = draft.quantity?.trim()?.takeIf { it.isNotEmpty() },
                    notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = now,
                    updatedAt = now,
                    subcategoryId = subId,
                    price = draft.price
                )
                productDao.upsert(product)
                val remEntities = draft.reminderDays.distinct().sorted()
                    .map { ReminderEntity(productId = product.id, daysBefore = it) }
                if (remEntities.isNotEmpty()) reminderDao.upsertAll(remEntities)
                patterns.recordPurchase(product.name)
                events.record(PantryEventEntity.Kind.ADDED, product)
                added.add(product)
                analytics.trackProductAdded(
                    source = source,
                    reminderCount = remEntities.size,
                    price = draft.price,
                    categoryEmoji = category.emoji
                )
            }
            if (added.isNotEmpty()) {
                added.forEach { sync.push(it) }
                productsChanged()
            }
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
        return added
    }

    suspend fun updateProduct(product: ProductEntity, draft: ProductDraft) {
        if (draft.trimmedName.isEmpty()) return
        try {
            val now = clock.now()
            val subId = draft.subcategoryId?.takeIf { id ->
                subcategoryDao.getById(id)?.categoryId == product.categoryId
            }
            val stillValid = ExpirationPolicy.daysUntil(draft.expirationDate, now) >= 0
            val updated = product.copy(
                name = draft.trimmedName,
                expirationDate = draft.expirationDate,
                quantity = draft.quantity?.trim()?.takeIf { it.isNotEmpty() },
                notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                subcategoryId = subId,
                price = draft.price,
                wasteRecordedAt = if (stillValid) null else product.wasteRecordedAt,
                updatedAt = now
            )
            productDao.upsert(updated)
            reminderDao.deleteByProduct(updated.id)
            val remEntities = draft.reminderDays.distinct().sorted()
                .map { ReminderEntity(productId = updated.id, daysBefore = it) }
            if (remEntities.isNotEmpty()) reminderDao.upsertAll(remEntities)
            sync.push(updated)
            productsChanged()
            analytics.trackProductUpdated()
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    suspend fun consume(product: ProductEntity) {
        if (product.isConsumed) return
        try {
            val now = clock.now()
            val updated = product.copy(isConsumed = true, consumedAt = now, updatedAt = now)
            productDao.upsert(updated)
            patterns.recordConsumption(updated)
            events.record(PantryEventEntity.Kind.CONSUMED, updated)
            streak.recordConsumption()
            sync.push(updated)
            productsChanged()
            val daysInPantry = maxOf(0, ((now - product.createdAt) / 86_400_000L).toInt())
            val catEmoji = categoryDao.getById(product.categoryId)?.emoji
            analytics.trackProductConsumed(
                daysBeforeExpiration = ExpirationPolicy.daysUntil(product.expirationDate, now),
                daysInPantry = daysInPantry,
                wasOpened = product.isOpened,
                price = product.price,
                categoryEmoji = catEmoji
            )
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    suspend fun markOpened(product: ProductEntity, shelfDays: Int? = null): ProductEntity {
        if (product.isOpened || product.isConsumed) return product
        val now = clock.now()
        val days = shelfDays ?: OpenedShelfLife.days(product.name)
        val openedLimit = ExpirationPolicy.addDays(ExpirationPolicy.startOfDayMillis(now), days)
        val updated = product.copy(
            openedAt = now,
            originalExpirationDate = product.expirationDate,
            expirationDate = minOf(product.expirationDate, openedLimit),
            updatedAt = now
        )
        productDao.upsert(updated)
        sync.push(updated)
        productsChanged()
        analytics.trackProductOpened(days)
        return updated
    }

    suspend fun markUnopened(product: ProductEntity): ProductEntity {
        if (!product.isOpened) return product
        val updated = product.copy(
            expirationDate = product.originalExpirationDate ?: product.expirationDate,
            openedAt = null,
            originalExpirationDate = null,
            updatedAt = clock.now()
        )
        productDao.upsert(updated)
        sync.push(updated)
        productsChanged()
        return updated
    }

    fun canFreeze(product: ProductEntity): Boolean {
        return !product.isConsumed && !product.isFrozen && !product.wasThawed &&
            ExpirationPolicy.daysUntil(product.expirationDate, clock.now()) >= 0 &&
            FreezerShelfLife.days(product.name) != null
    }

    suspend fun freeze(product: ProductEntity, daysOverride: Int? = null): ProductEntity {
        val days = daysOverride ?: FreezerShelfLife.days(product.name)
        if (!canFreeze(product) || days == null) return product
        val now = clock.now()
        val daysLeft = ExpirationPolicy.daysUntil(product.expirationDate, now)
        events.record(PantryEventEntity.Kind.FROZEN, product)
        val frozenLimit = ExpirationPolicy.addDays(ExpirationPolicy.startOfDayMillis(now), days)
        val updated = product.copy(
            frozenAt = now,
            expirationBeforeFreeze = product.expirationDate,
            expirationDate = maxOf(product.expirationDate, frozenLimit),
            updatedAt = now
        )
        productDao.upsert(updated)
        sync.push(updated)
        productsChanged()
        analytics.trackProductFrozen(days, daysLeft)
        return updated
    }

    suspend fun unfreeze(product: ProductEntity): ProductEntity {
        if (!product.isFrozen) return product
        val updated = product.copy(
            expirationDate = product.expirationBeforeFreeze ?: product.expirationDate,
            frozenAt = null,
            expirationBeforeFreeze = null,
            updatedAt = clock.now()
        )
        productDao.upsert(updated)
        events.remove(PantryEventEntity.Kind.FROZEN, updated.id)
        sync.push(updated)
        productsChanged()
        analytics.trackProductUnfrozen()
        return updated
    }

    suspend fun thaw(product: ProductEntity): ProductEntity {
        if (!product.isFrozen || product.isConsumed) return product
        val now = clock.now()
        val daysFrozen = product.frozenAt?.let { maxOf(0, ((now - it) / 86_400_000L).toInt()) } ?: 0
        val thawLimit = ExpirationPolicy.addDays(
            ExpirationPolicy.startOfDayMillis(now),
            FreezerShelfLife.thawDays(product.name)
        )
        val updated = product.copy(
            thawedAt = now,
            expirationDate = minOf(product.expirationDate, thawLimit),
            updatedAt = now
        )
        productDao.upsert(updated)
        sync.push(updated)
        productsChanged()
        analytics.trackProductThawed(daysFrozen)
        return updated
    }

    suspend fun undoThaw(product: ProductEntity, previousExpiration: Long): ProductEntity {
        if (!product.wasThawed || product.isConsumed) return product
        val updated = product.copy(
            thawedAt = null,
            expirationDate = previousExpiration,
            updatedAt = clock.now()
        )
        productDao.upsert(updated)
        sync.push(updated)
        productsChanged()
        return updated
    }

    suspend fun delete(product: ProductEntity) {
        try {
            val wasExpired = ExpirationPolicy.daysUntil(product.expirationDate, clock.now()) < 0
            if (wasExpired && !product.isConsumed) streak.recordWaste(product)
            events.recordRemoval(product)
            productDao.deleteById(product.id)
            sync.deleteProduct(product.id, product.categoryId)
            productsChanged()
            analytics.trackProductDeleted(wasExpired)
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    suspend fun deleteExpired(products: List<ProductEntity>) {
        val now = clock.now()
        val expired = products.filter { !it.isConsumed && ExpirationPolicy.daysUntil(it.expirationDate, now) < 0 }
        if (expired.isEmpty()) return
        try {
            for (p in expired) {
                streak.recordWaste(p)
                events.recordRemoval(p)
                productDao.deleteById(p.id)
                sync.deleteProduct(p.id, p.categoryId)
                analytics.trackProductDeleted(true)
            }
            productsChanged()
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    // MARK: - Shopping Lists

    suspend fun addShoppingList(name: String, items: List<ShoppingItem> = emptyList()): ShoppingListEntity? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val now = clock.now()
            val list = ShoppingListEntity(
                id = UUID.randomUUID().toString(),
                name = trimmed,
                items = items,
                isPurchased = false,
                createdAt = now,
                updatedAt = now
            )
            shoppingListDao.upsert(list)
            sync.push(list)
            analytics.trackShoppingListCreated(items.size)
            list
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
            null
        }
    }

    suspend fun addItem(item: ShoppingItem, toList: ShoppingListEntity): ShoppingListEntity {
        if (item.name.trim().isEmpty()) return toList
        val updated = toList.copy(
            items = toList.items + item,
            isPurchased = false,
            purchasedAt = null
        )
        return commit(updated)
    }

    suspend fun toggleItem(itemId: String, inList: ShoppingListEntity): ShoppingListEntity {
        val idx = inList.items.indexOfFirst { it.id == itemId }
        if (idx < 0) return inList
        val mutable = inList.items.toMutableList()
        val newChecked = !mutable[idx].isPurchased
        mutable[idx] = mutable[idx].copy(isPurchased = newChecked)
        val allDone = mutable.isNotEmpty() && mutable.all { it.isPurchased }
        val updated = inList.copy(
            items = mutable,
            isPurchased = allDone,
            purchasedAt = if (allDone) clock.now() else null
        )
        val saved = commit(updated)
        if (newChecked) analytics.trackShoppingItemCompleted()
        return saved
    }

    suspend fun deleteItem(itemId: String, fromList: ShoppingListEntity): ShoppingListEntity {
        val remaining = fromList.items.filterNot { it.id == itemId }
        val updated = fromList.copy(
            items = remaining,
            isPurchased = if (remaining.isEmpty()) false else fromList.isPurchased,
            purchasedAt = if (remaining.isEmpty()) null else fromList.purchasedAt
        )
        return commit(updated)
    }

    suspend fun markCompleted(list: ShoppingListEntity): ShoppingListEntity {
        val updated = list.copy(
            items = list.items.map { it.copy(isPurchased = true) },
            isPurchased = true,
            purchasedAt = clock.now()
        )
        return commit(updated)
    }

    suspend fun markAddedToPantry(itemIds: Set<String>, inList: ShoppingListEntity): ShoppingListEntity {
        if (itemIds.isEmpty()) return inList
        val now = clock.now()
        val updated = inList.copy(
            items = inList.items.map { if (it.id in itemIds) it.copy(addedToPantryAt = now) else it }
        )
        return commit(updated)
    }

    suspend fun activeShoppingLists(): List<ShoppingListEntity> =
        shoppingListDao.getAll().filter { !it.isPurchased }

    suspend fun addProductToList(
        name: String,
        quantity: String? = null,
        list: ShoppingListEntity? = null,
        countsAsAddedBack: Boolean = true
    ): ShoppingListEntity? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val target = list ?: activeShoppingLists().firstOrNull()
            ?: addShoppingList(context.getString(R.string.default_list_name))
            ?: return null
        val key = PantrySearch.normalize(trimmed)
        if (target.items.any { !it.isPurchased && PantrySearch.normalize(it.name) == key }) {
            return target
        }
        val section = CategoryMatcher.shoppingCategory(context, ProductClassifier.kind(trimmed))
        addItem(ShoppingItem(name = trimmed, quantity = quantity.orEmpty(), category = section), target)
        if (countsAsAddedBack) analytics.trackAddedBackToList()
        return target
    }

    suspend fun deleteShoppingList(list: ShoppingListEntity) {
        try {
            shoppingListDao.deleteById(list.id)
            sync.deleteShoppingList(list.id)
        } catch (_: Exception) {
            _lastError.value = context.getString(R.string.save_error)
        }
    }

    private suspend fun commit(list: ShoppingListEntity): ShoppingListEntity {
        val updated = list.copy(updatedAt = clock.now())
        shoppingListDao.upsert(updated)
        sync.push(updated)
        onShoppingListChanged?.invoke(updated)
        return updated
    }

    private fun productsChanged() {
        notifications.scheduleResync()
        onProductsChanged?.invoke()
    }
}
