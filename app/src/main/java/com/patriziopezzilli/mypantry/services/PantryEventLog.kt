package com.patriziopezzilli.mypantry.services

import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.data.db.PantryEventDao
import com.patriziopezzilli.mypantry.data.db.PantryEventEntity
import com.patriziopezzilli.mypantry.data.db.ProductDao
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class PantryEventLog(
    private val eventDao: PantryEventDao,
    private val productDao: ProductDao,
    private val prefs: AppPreferences,
    private val clock: AppClock = AppClock.system
) {
    suspend fun record(
        kind: PantryEventEntity.Kind,
        product: ProductEntity,
        origin: PantryEventEntity.Origin = PantryEventEntity.Origin.LOCAL,
        atMillis: Long? = null
    ): Boolean {
        val key = PantryEventEntity.dedupeKey(kind, product.id)
        if (eventDao.countByDedupeKey(key) > 0) return false
        val whenMillis = atMillis ?: clock.now()
        val measured = kind == PantryEventEntity.Kind.CONSUMED ||
            kind == PantryEventEntity.Kind.WASTED ||
            kind == PantryEventEntity.Kind.FROZEN
        val expiration = if (kind == PantryEventEntity.Kind.FROZEN) {
            product.expirationBeforeFreeze ?: product.expirationDate
        } else {
            product.expirationDate
        }
        val zone = ZoneId.systemDefault()
        val daysHeld = if (kind == PantryEventEntity.Kind.ADDED) 0 else maxOf(
            0,
            ChronoUnit.DAYS.between(
                Instant.ofEpochMilli(product.createdAt).atZone(zone).toLocalDate(),
                Instant.ofEpochMilli(whenMillis).atZone(zone).toLocalDate()
            ).toInt()
        )

        eventDao.insert(
            PantryEventEntity(
                kindRaw = kind.rawValue,
                date = whenMillis,
                productId = product.id,
                productName = product.name.lowercase().trim(),
                displayName = product.name,
                categoryId = product.categoryId,
                subcategoryId = product.subcategoryId,
                daysBeforeExpiration = if (measured) ExpirationPolicy.daysUntil(expiration, whenMillis, zone) else null,
                daysHeld = daysHeld,
                originRaw = origin.rawValue,
                dedupeKey = key,
                price = product.price,
                quantity = product.quantity
            )
        )
        return true
    }

    suspend fun remove(kind: PantryEventEntity.Kind, productId: String): Boolean {
        val key = PantryEventEntity.dedupeKey(kind, productId)
        return eventDao.deleteByDedupeKey(key) > 0
    }

    suspend fun recordRemoval(
        product: ProductEntity,
        origin: PantryEventEntity.Origin = PantryEventEntity.Origin.LOCAL
    ) {
        if (!product.isConsumed && ExpirationPolicy.daysUntil(product.expirationDate, clock.now()) < 0) {
            record(PantryEventEntity.Kind.WASTED, product, origin)
        } else if (!product.isConsumed) {
            record(PantryEventEntity.Kind.DELETED, product, origin)
        }
    }

    suspend fun backfillIfNeeded() {
        if (prefs.getBoolean(BACKFILL_KEY, false)) return
        val products = productDao.getAll()
        for (p in products) {
            record(PantryEventEntity.Kind.ADDED, p, PantryEventEntity.Origin.BACKFILL, p.createdAt)
            if (p.isConsumed) {
                record(PantryEventEntity.Kind.CONSUMED, p, PantryEventEntity.Origin.BACKFILL, p.consumedAt ?: p.createdAt)
            } else if (p.wasteRecordedAt != null) {
                record(PantryEventEntity.Kind.WASTED, p, PantryEventEntity.Origin.BACKFILL, p.wasteRecordedAt)
            }
        }
        prefs.setBoolean(BACKFILL_KEY, true)
    }

    suspend fun prune() {
        val cutoff = ExpirationPolicy.addDays(clock.now(), -RETENTION_DAYS)
        eventDao.deleteBefore(cutoff)
    }

    suspend fun events(since: Long? = null): List<PantryEventEntity> =
        if (since != null) eventDao.getSince(since) else eventDao.getAll()

    companion object {
        const val BACKFILL_KEY = "eventLogBackfilled"
        const val RETENTION_DAYS = 400
    }
}
