package com.patriziopezzilli.mypantry.services

import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.core.CloudCategory
import com.patriziopezzilli.mypantry.core.CloudEntityKind
import com.patriziopezzilli.mypantry.core.CloudPreferences
import com.patriziopezzilli.mypantry.core.CloudProduct
import com.patriziopezzilli.mypantry.core.CloudShoppingItem
import com.patriziopezzilli.mypantry.core.CloudShoppingList
import com.patriziopezzilli.mypantry.core.CloudStreak
import com.patriziopezzilli.mypantry.core.CloudSubcategory
import com.patriziopezzilli.mypantry.core.CloudSyncing
import com.patriziopezzilli.mypantry.core.CloudWrite
import com.patriziopezzilli.mypantry.core.NotificationSettings
import com.patriziopezzilli.mypantry.core.PantrySearch
import com.patriziopezzilli.mypantry.core.RemoteBatch
import com.patriziopezzilli.mypantry.core.RemoteChange
import com.patriziopezzilli.mypantry.core.RemoteRecord
import com.patriziopezzilli.mypantry.data.db.CategoryDao
import com.patriziopezzilli.mypantry.data.db.CategoryEntity
import com.patriziopezzilli.mypantry.data.db.ProductDao
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.db.ReminderDao
import com.patriziopezzilli.mypantry.data.db.ReminderEntity
import com.patriziopezzilli.mypantry.data.db.ShoppingItem
import com.patriziopezzilli.mypantry.data.db.ShoppingListDao
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.data.db.SubcategoryDao
import com.patriziopezzilli.mypantry.data.db.SubcategoryEntity
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SyncEngine(
    private val categoryDao: CategoryDao,
    private val subcategoryDao: SubcategoryDao,
    private val productDao: ProductDao,
    private val reminderDao: ReminderDao,
    private val shoppingListDao: ShoppingListDao,
    private val cloud: CloudSyncing,
    private val prefs: AppPreferences,
    private val clock: AppClock = AppClock.system,
    private val defaultReminderDays: () -> List<Int> = { NotificationSettings.DEFAULT_REMINDER_DAYS },
    private val otherCategoryName: String = "Altro"
) {
    sealed class State {
        data object Idle : State()
        data class Live(val code: String) : State()
    }

    enum class JoinMode { MERGE, REPLACE }

    enum class ProductTransition { ADDED, CONSUMED, REMOVED, FROZEN, UNFROZEN }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    var onRemoteChangesApplied: (() -> Unit)? = null
    var onRemoteProductTransition: (suspend (ProductEntity, ProductTransition) -> Unit)? = null
    var onRemoteStreak: (suspend (CloudStreak) -> Unit)? = null
    var onRemotePreferences: ((CloudPreferences) -> Unit)? = null

    var state: State = State.Idle
        private set
    private var oneShotCode: String? = null
    private val reconciledScopes = mutableSetOf<String>()
    private val productListeners = mutableSetOf<String>()
    private var pendingMergeByName = false

    val pantryCode: String? get() = prefs.pantryCode
    val isLive: Boolean get() = state is State.Live

    private val activeCode: String?
        get() = (state as? State.Live)?.code ?: oneShotCode

    fun start() {
        val code = pantryCode ?: return
        if (state == State.Live(code)) return
        resetListeners()
        state = State.Live(code)
        cloud.startListening(code) { batch ->
            scope.launch { apply(batch) }
        }
        cloud.listenToStreak(code) { streak ->
            scope.launch { onRemoteStreak?.invoke(streak) }
        }
        scope.launch {
            cloud.fetchPreferences(code)?.let { onRemotePreferences?.invoke(it) }
        }
    }

    fun stop() {
        resetListeners()
        state = State.Idle
    }

    suspend fun activate(code: String, mode: JoinMode = JoinMode.MERGE) {
        if (mode == JoinMode.REPLACE) deleteAllSyncedData()
        pendingMergeByName = mode == JoinMode.MERGE
        prefs.pantryCode = code
        stop()
        start()
    }

    suspend fun deactivate() {
        stop()
        prefs.pantryCode = null
        pendingMergeByName = false
        categoryDao.clearRemoteMarkers()
        subcategoryDao.clearRemoteMarkers()
        productDao.clearRemoteMarkers()
        shoppingListDao.clearRemoteMarkers()
    }

    private fun resetListeners() {
        cloud.stopListening()
        productListeners.clear()
        reconciledScopes.clear()
    }

    fun push(category: CategoryEntity) {
        val code = (state as? State.Live)?.code ?: return
        cloud.write(CloudWrite.UpsertCategory(record(category)), code)
        ensureProductListener(category.id)
    }

    fun push(subcategory: SubcategoryEntity) {
        val code = (state as? State.Live)?.code ?: return
        cloud.write(CloudWrite.UpsertSubcategory(record(subcategory)), code)
    }

    suspend fun push(product: ProductEntity) {
        val code = (state as? State.Live)?.code ?: return
        val days = reminderDao.getByProduct(product.id).filter { it.isEnabled }.map { it.daysBefore }.sorted()
        cloud.write(CloudWrite.UpsertProduct(record(product, days)), code)
    }

    fun push(list: ShoppingListEntity) {
        val code = (state as? State.Live)?.code ?: return
        cloud.write(CloudWrite.UpsertShoppingList(record(list)), code)
    }

    fun pushPreferences(preferences: CloudPreferences) {
        val code = (state as? State.Live)?.code ?: return
        cloud.write(CloudWrite.Preferences(preferences), code)
    }

    fun pushStreak(streak: CloudStreak) {
        val code = (state as? State.Live)?.code ?: return
        cloud.write(CloudWrite.Streak(streak), code)
    }

    fun deleteCategory(id: String, productIds: List<String>, subcategoryIds: List<String> = emptyList()) {
        val code = (state as? State.Live)?.code ?: return
        cloud.write(CloudWrite.DeleteCategory(id, productIds, subcategoryIds), code)
        cloud.stopListeningToCategoryContents(id)
        productListeners.remove(id)
    }

    fun deleteSubcategory(id: String, categoryId: String) {
        val code = (state as? State.Live)?.code ?: return
        cloud.write(CloudWrite.DeleteSubcategory(id, categoryId), code)
    }

    fun deleteProduct(id: String, categoryId: String) {
        val code = (state as? State.Live)?.code ?: return
        cloud.write(CloudWrite.DeleteProduct(id, categoryId), code)
    }

    fun deleteShoppingList(id: String) {
        val code = (state as? State.Live)?.code ?: return
        cloud.write(CloudWrite.DeleteShoppingList(id), code)
    }

    suspend fun refreshOnce(): Boolean {
        val code = pantryCode ?: return false
        return try {
            val batches = cloud.fetchSnapshot(code)
            oneShotCode = code
            try {
                for (batch in batches) {
                    apply(batch, alwaysReconcile = true)
                }
                cloud.fetchStreak(code)?.let { onRemoteStreak?.invoke(it) }
                true
            } finally {
                oneShotCode = null
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun apply(batch: RemoteBatch, alwaysReconcile: Boolean = false) = mutex.withLock {
        if (activeCode == null) return@withLock

        if (batch.kind == CloudEntityKind.Category && batch.isFromServer && pendingMergeByName) {
            mergeLocalCategoriesByName(batch)
            pendingMergeByName = false
        }

        for (change in batch.changes) {
            when (change) {
                is RemoteChange.Upsert -> {
                    if (!change.isLocalEcho) applyRecord(change.record)
                }
                is RemoteChange.Removed -> deleteLocal(change.kind, change.id)
            }
        }

        val scopeKey = scopeKey(batch.kind)
        if (batch.isFromServer && (alwaysReconcile || scopeKey !in reconciledScopes)) {
            reconcile(batch.kind, batch.allIds)
            if (isLive) reconciledScopes.add(scopeKey)
        }

        if (batch.kind == CloudEntityKind.Category) {
            for (cat in categoryDao.getAll()) {
                ensureProductListener(cat.id)
            }
        }
        onRemoteChangesApplied?.invoke()
    }

    private suspend fun applyRecord(record: RemoteRecord) {
        when (record) {
            is RemoteRecord.Category -> applyCategory(record.value)
            is RemoteRecord.Subcategory -> applySubcategory(record.value)
            is RemoteRecord.Product -> applyProduct(record.value)
            is RemoteRecord.ShoppingList -> applyShoppingList(record.value)
        }
    }

    private suspend fun applyCategory(remote: CloudCategory) {
        val local = categoryDao.getById(remote.id)
        if (remote.isDeleted) {
            if (local != null) deleteCategoryLocally(local.id)
            return
        }
        if (local != null) {
            if (!isNewer(remote.updatedAt, local.remoteUpdatedAt)) return
            categoryDao.upsert(
                local.copy(
                    name = remote.name,
                    emoji = remote.emoji,
                    order = remote.order ?: local.order,
                    updatedAt = remote.updatedAt ?: local.updatedAt,
                    remoteUpdatedAt = syncedMarker(remote.updatedAt)
                )
            )
        } else {
            categoryDao.upsert(
                CategoryEntity(
                    id = remote.id,
                    name = remote.name,
                    emoji = remote.emoji,
                    order = remote.order ?: nextCategoryOrder(),
                    createdAt = remote.createdAt ?: clock.now(),
                    updatedAt = remote.updatedAt ?: remote.createdAt ?: clock.now(),
                    remoteUpdatedAt = syncedMarker(remote.updatedAt)
                )
            )
        }
    }

    private suspend fun applySubcategory(remote: CloudSubcategory) {
        val local = subcategoryDao.getById(remote.id)
        if (remote.isDeleted) {
            if (local != null) deleteSubcategoryLocally(local.id)
            return
        }
        if (local != null) {
            if (!isNewer(remote.updatedAt, local.remoteUpdatedAt)) return
            subcategoryDao.upsert(
                local.copy(
                    name = remote.name,
                    emoji = remote.emoji,
                    order = remote.order ?: local.order,
                    updatedAt = remote.updatedAt ?: local.updatedAt,
                    remoteUpdatedAt = syncedMarker(remote.updatedAt)
                )
            )
        } else {
            ensureCategoryExists(remote.categoryId)
            val existingCount = subcategoryDao.getByCategory(remote.categoryId).size
            subcategoryDao.upsert(
                SubcategoryEntity(
                    id = remote.id,
                    categoryId = remote.categoryId,
                    name = remote.name,
                    emoji = remote.emoji,
                    order = remote.order ?: existingCount,
                    createdAt = remote.createdAt ?: clock.now(),
                    updatedAt = remote.updatedAt ?: remote.createdAt ?: clock.now(),
                    remoteUpdatedAt = syncedMarker(remote.updatedAt)
                )
            )
        }
    }

    private suspend fun deleteSubcategoryLocally(subcategoryId: String) {
        productDao.clearSubcategory(subcategoryId, clock.now())
        subcategoryDao.deleteById(subcategoryId)
    }

    private suspend fun applyProduct(remote: CloudProduct) {
        val local = productDao.getById(remote.id)
        if (remote.isDeleted) {
            if (local != null) {
                onRemoteProductTransition?.invoke(local, ProductTransition.REMOVED)
                productDao.deleteById(local.id)
            }
            return
        }
        val wasConsumed = local?.isConsumed ?: false
        val wasFrozen = local?.frozenAt != null
        if (local != null && !isNewer(remote.updatedAt, local.remoteUpdatedAt)) return

        ensureCategoryExists(remote.categoryId)
        val isNew = local == null
        val updated = ProductEntity(
            id = remote.id,
            categoryId = remote.categoryId,
            name = remote.name,
            expirationDate = remote.expirationDate,
            quantity = remote.quantity,
            notes = remote.notes,
            createdAt = remote.createdAt ?: local?.createdAt ?: clock.now(),
            isConsumed = remote.isConsumed,
            consumedAt = remote.consumedAt,
            updatedAt = remote.updatedAt ?: local?.updatedAt,
            remoteUpdatedAt = syncedMarker(remote.updatedAt),
            wasteRecordedAt = if (remote.hasWasteField) remote.wasteRecordedAt else local?.wasteRecordedAt,
            subcategoryId = if (remote.hasSubcategoryField) remote.subcategoryId else local?.subcategoryId,
            price = if (remote.hasPriceField) remote.price else local?.price,
            openedAt = if (remote.hasOpenedField) remote.openedAt else local?.openedAt,
            originalExpirationDate = if (remote.hasOpenedField) remote.originalExpirationDate else local?.originalExpirationDate,
            frozenAt = if (remote.hasFrozenField) remote.frozenAt else local?.frozenAt,
            thawedAt = if (remote.hasFrozenField) remote.thawedAt else local?.thawedAt,
            expirationBeforeFreeze = if (remote.hasFrozenField) remote.expirationBeforeFreeze else local?.expirationBeforeFreeze
        )
        productDao.upsert(updated)
        if (remote.hasReminderField) {
            setReminders(remote.reminderDays, updated.id)
        } else if (isNew) {
            setReminders(defaultReminderDays(), updated.id)
        }

        if (isNew) onRemoteProductTransition?.invoke(updated, ProductTransition.ADDED)
        if (!wasConsumed && remote.isConsumed) onRemoteProductTransition?.invoke(updated, ProductTransition.CONSUMED)
        if (remote.hasFrozenField && !wasFrozen && remote.frozenAt != null) onRemoteProductTransition?.invoke(updated, ProductTransition.FROZEN)
        if (remote.hasFrozenField && wasFrozen && remote.frozenAt == null) onRemoteProductTransition?.invoke(updated, ProductTransition.UNFROZEN)
    }

    private suspend fun applyShoppingList(remote: CloudShoppingList) {
        val local = shoppingListDao.getById(remote.id)
        if (remote.isDeleted) {
            if (local != null) shoppingListDao.deleteById(local.id)
            return
        }
        val items = remote.items.map { item ->
            ShoppingItem(
                id = item.id,
                name = item.name,
                quantity = item.quantity,
                category = item.category,
                isPurchased = item.isPurchased,
                priority = ShoppingItem.Priority.fromRaw(item.priority),
                addedToPantryAt = item.addedToPantryAt
            )
        }
        if (local != null) {
            if (!isNewer(remote.updatedAt, local.remoteUpdatedAt)) return
            shoppingListDao.upsert(
                local.copy(
                    name = remote.name,
                    items = items,
                    isPurchased = remote.isPurchased,
                    purchasedAt = remote.purchasedAt,
                    updatedAt = remote.updatedAt ?: local.updatedAt,
                    remoteUpdatedAt = syncedMarker(remote.updatedAt)
                )
            )
        } else {
            shoppingListDao.upsert(
                ShoppingListEntity(
                    id = remote.id,
                    name = remote.name,
                    items = items,
                    isPurchased = remote.isPurchased,
                    createdAt = remote.createdAt,
                    updatedAt = remote.updatedAt ?: remote.createdAt,
                    purchasedAt = remote.purchasedAt,
                    remoteUpdatedAt = syncedMarker(remote.updatedAt)
                )
            )
        }
    }

    private suspend fun deleteLocal(kind: CloudEntityKind, id: String) {
        when (kind) {
            CloudEntityKind.Category -> deleteCategoryLocally(id)
            is CloudEntityKind.Subcategory -> deleteSubcategoryLocally(id)
            is CloudEntityKind.Product -> {
                productDao.getById(id)?.let { onRemoteProductTransition?.invoke(it, ProductTransition.REMOVED) }
                productDao.deleteById(id)
            }
            CloudEntityKind.ShoppingList -> shoppingListDao.deleteById(id)
        }
    }

    private suspend fun deleteCategoryLocally(categoryId: String) {
        cloud.stopListeningToCategoryContents(categoryId)
        productListeners.remove(categoryId)
        categoryDao.deleteById(categoryId)
    }

    private suspend fun reconcile(kind: CloudEntityKind, remoteIds: Set<String>) {
        val code = activeCode ?: return
        when (kind) {
            CloudEntityKind.Category -> {
                for (cat in categoryDao.getAll()) {
                    if (cat.id in remoteIds) continue
                    if (cat.remoteUpdatedAt != null) deleteCategoryLocally(cat.id)
                    else cloud.write(CloudWrite.UpsertCategory(record(cat)), code)
                }
            }
            is CloudEntityKind.Subcategory -> {
                for (sub in subcategoryDao.getByCategory(kind.categoryId)) {
                    if (sub.id in remoteIds) continue
                    if (sub.remoteUpdatedAt != null) deleteSubcategoryLocally(sub.id)
                    else cloud.write(CloudWrite.UpsertSubcategory(record(sub)), code)
                }
            }
            is CloudEntityKind.Product -> {
                for (p in productDao.getByCategory(kind.categoryId)) {
                    if (p.id in remoteIds) continue
                    if (p.remoteUpdatedAt != null) productDao.deleteById(p.id)
                    else {
                        val days = reminderDao.getByProduct(p.id).filter { it.isEnabled }.map { it.daysBefore }.sorted()
                        cloud.write(CloudWrite.UpsertProduct(record(p, days)), code)
                    }
                }
            }
            CloudEntityKind.ShoppingList -> {
                for (list in shoppingListDao.getAll()) {
                    if (list.id in remoteIds) continue
                    if (list.remoteUpdatedAt != null) shoppingListDao.deleteById(list.id)
                    else cloud.write(CloudWrite.UpsertShoppingList(record(list)), code)
                }
            }
        }
    }

    private suspend fun mergeLocalCategoriesByName(batch: RemoteBatch) {
        val remoteCats = batch.changes.mapNotNull { change ->
            val upsert = change as? RemoteChange.Upsert ?: return@mapNotNull null
            val cat = (upsert.record as? RemoteRecord.Category)?.value ?: return@mapNotNull null
            if (cat.isDeleted) null else cat
        }
        val remoteIds = remoteCats.map { it.id }.toSet()
        for (local in categoryDao.getAll()) {
            if (local.remoteUpdatedAt != null || local.id in remoteIds) continue
            val match = remoteCats.firstOrNull {
                PantrySearch.normalize(it.name) == PantrySearch.normalize(local.name)
            } ?: continue
            applyCategory(match)
            productDao.reassignCategory(local.id, match.id)
            for (sub in subcategoryDao.getByCategory(local.id)) {
                subcategoryDao.upsert(sub.copy(categoryId = match.id))
            }
            categoryDao.deleteById(local.id)
        }
    }

    private suspend fun deleteAllSyncedData() {
        categoryDao.deleteAll()
        shoppingListDao.deleteAll()
    }

    private fun ensureProductListener(categoryId: String) {
        if (!isLive || categoryId in productListeners) return
        productListeners.add(categoryId)
        cloud.listenToCategoryContents(categoryId)
    }

    private suspend fun setReminders(days: List<Int>, productId: String) {
        reminderDao.deleteByProduct(productId)
        val entities = days.distinct().sorted().map { ReminderEntity(productId = productId, daysBefore = it) }
        if (entities.isNotEmpty()) reminderDao.upsertAll(entities)
    }

    private suspend fun ensureCategoryExists(categoryId: String) {
        if (categoryDao.getById(categoryId) == null) {
            categoryDao.upsert(
                CategoryEntity(
                    id = categoryId,
                    name = otherCategoryName,
                    order = nextCategoryOrder(),
                    createdAt = clock.now()
                )
            )
        }
    }

    private suspend fun nextCategoryOrder(): Int =
        (categoryDao.getAll().maxOfOrNull { it.order } ?: -1) + 1

    companion object {
        fun scopeKey(kind: CloudEntityKind): String = when (kind) {
            CloudEntityKind.Category -> "categories"
            is CloudEntityKind.Subcategory -> "subcategories-${kind.categoryId}"
            is CloudEntityKind.Product -> "products-${kind.categoryId}"
            CloudEntityKind.ShoppingList -> "shoppingLists"
        }

        fun isNewer(remote: Long?, local: Long?): Boolean {
            if (remote == null || local == null) return true
            return remote > local
        }

        fun syncedMarker(remoteUpdatedAt: Long?): Long = remoteUpdatedAt ?: 0L

        fun record(category: CategoryEntity): CloudCategory = CloudCategory(
            id = category.id,
            name = category.name,
            emoji = category.emoji,
            order = category.order,
            createdAt = category.createdAt,
            updatedAt = category.updatedAt
        )

        fun record(subcategory: SubcategoryEntity): CloudSubcategory = CloudSubcategory(
            id = subcategory.id,
            categoryId = subcategory.categoryId,
            name = subcategory.name,
            emoji = subcategory.emoji,
            order = subcategory.order,
            createdAt = subcategory.createdAt,
            updatedAt = subcategory.updatedAt
        )

        fun record(product: ProductEntity, reminderDays: List<Int>): CloudProduct = CloudProduct(
            id = product.id,
            categoryId = product.categoryId,
            name = product.name,
            expirationDate = product.expirationDate,
            quantity = product.quantity,
            notes = product.notes,
            reminderDays = reminderDays,
            isConsumed = product.isConsumed,
            consumedAt = product.consumedAt,
            createdAt = product.createdAt,
            updatedAt = product.updatedAt,
            subcategoryId = product.subcategoryId,
            price = product.price,
            openedAt = product.openedAt,
            originalExpirationDate = product.originalExpirationDate,
            wasteRecordedAt = product.wasteRecordedAt,
            frozenAt = product.frozenAt,
            thawedAt = product.thawedAt,
            expirationBeforeFreeze = product.expirationBeforeFreeze
        )

        fun record(list: ShoppingListEntity): CloudShoppingList = CloudShoppingList(
            id = list.id,
            name = list.name,
            items = list.items.map {
                CloudShoppingItem(
                    id = it.id,
                    name = it.name,
                    quantity = it.quantity,
                    category = it.category,
                    isPurchased = it.isPurchased,
                    priority = it.priority.rawValue,
                    addedToPantryAt = it.addedToPantryAt
                )
            },
            isPurchased = list.isPurchased,
            createdAt = list.createdAt,
            updatedAt = list.updatedAt,
            purchasedAt = list.purchasedAt
        )
    }
}
