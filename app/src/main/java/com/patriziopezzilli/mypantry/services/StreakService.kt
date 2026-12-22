package com.patriziopezzilli.mypantry.services

import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.core.CloudStreak
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.data.db.FamilyStreakDao
import com.patriziopezzilli.mypantry.data.db.FamilyStreakEntity
import com.patriziopezzilli.mypantry.data.db.PantryEventEntity
import com.patriziopezzilli.mypantry.data.db.ProductDao
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class StreakService(
    private val streakDao: FamilyStreakDao,
    private val productDao: ProductDao,
    private val clock: AppClock = AppClock.system
) {
    private val _streak = MutableStateFlow<FamilyStreakEntity?>(null)
    val streakFlow: StateFlow<FamilyStreakEntity?> = _streak.asStateFlow()
    val streak: FamilyStreakEntity? get() = _streak.value

    fun observeStreak(): Flow<FamilyStreakEntity?> = streakDao.observe()

    var onChange: ((CloudStreak) -> Unit)? = null
    var eventLog: PantryEventLog? = null
    var onProductsWasted: ((List<ProductEntity>) -> Unit)? = null
    var onWaste: ((ProductEntity, Boolean) -> Unit)? = null
    var onStreakChange: ((Int, Int) -> Unit)? = null

    private var reportedStreak = 0

    suspend fun load(): FamilyStreakEntity {
        val existing = streakDao.get()
        if (existing != null) {
            val migrated = migrateIfNeeded(existing)
            streakDao.upsert(migrated)
            _streak.value = migrated
            reportedStreak = migrated.currentStreak
            return migrated
        }
        val created = FamilyStreakEntity(lastUpdatedDate = clock.now(), trackingStartedAt = clock.now())
        streakDao.upsert(created)
        _streak.value = created
        reportedStreak = 0
        return created
    }

    suspend fun recordConsumption() {
        val current = _streak.value ?: load()
        val updated = current.copy(ownConsumed = current.ownConsumed + 1).recomputeTotals()
        commit(updated)
    }

    suspend fun recordWaste(product: ProductEntity) {
        if (product.wasteRecordedAt != null) return
        val now = clock.now()
        val current = _streak.value ?: load()
        val updatedProduct = product.copy(wasteRecordedAt = now, updatedAt = now)
        productDao.upsert(updatedProduct)
        eventLog?.record(PantryEventEntity.Kind.WASTED, updatedProduct)
        val updatedStreak = current.recordWaste(now)
        onWaste?.invoke(updatedProduct, false)
        commit(updatedStreak)
    }

    suspend fun evaluateDay() {
        val current = _streak.value ?: load()
        val now = clock.now()
        val products = productDao.getAll()
        val newlyWasted = products.filter {
            !it.isConsumed && it.wasteRecordedAt == null && ExpirationPolicy.daysUntil(it.expirationDate, now) < 0
        }
        var workingStreak = current
        val updatedProducts = mutableListOf<ProductEntity>()
        for (p in newlyWasted) {
            val upd = p.copy(wasteRecordedAt = now, updatedAt = now)
            productDao.upsert(upd)
            updatedProducts.add(upd)
            eventLog?.record(PantryEventEntity.Kind.WASTED, upd)
            workingStreak = workingStreak.recordWaste(now)
            onWaste?.invoke(upd, true)
        }
        workingStreak = workingStreak.refresh(now)
        commit(workingStreak)
        if (updatedProducts.isNotEmpty()) {
            onProductsWasted?.invoke(updatedProducts)
        }
    }

    suspend fun merge(remote: CloudStreak) {
        val current = _streak.value ?: load()
        val merged = current.mergeRemote(remote, clock.now())
        streakDao.upsert(merged)
        _streak.value = merged
        reportStreakChange(merged.currentStreak)
    }

    fun cloudRecord(): CloudStreak? {
        val s = _streak.value ?: return null
        return CloudStreak(
            devices = mapOf(
                s.deviceId to CloudStreak.Device(
                    lastWasteAt = s.lastWasteAt,
                    trackingStartedAt = s.trackingStartedAt,
                    longestStreak = s.longestStreak,
                    consumed = s.ownConsumed,
                    wasted = s.ownWasted,
                    legacyConsumed = s.legacyConsumed,
                    legacyWasted = s.legacyWasted
                )
            ),
            currentStreak = s.currentStreak,
            longestStreak = s.longestStreak
        )
    }

    private suspend fun commit(updated: FamilyStreakEntity) {
        streakDao.upsert(updated)
        _streak.value = updated
        cloudRecord()?.let { onChange?.invoke(it) }
        reportStreakChange(updated.currentStreak)
    }

    private fun reportStreakChange(current: Int) {
        if (current != reportedStreak) {
            val old = reportedStreak
            reportedStreak = current
            onStreakChange?.invoke(old, current)
        }
    }

    private fun migrateIfNeeded(entity: FamilyStreakEntity): FamilyStreakEntity {
        if (entity.trackingStartedAt != null) return entity
        val lastUpdate = ExpirationPolicy.startOfDayMillis(entity.lastUpdatedDate)
        val start = ExpirationPolicy.addDays(lastUpdate, -entity.currentStreak)
        return entity.copy(
            trackingStartedAt = start,
            lastWasteAt = if (entity.totalProductsWasted > 0) start else null,
            legacyConsumed = entity.totalProductsConsumed,
            legacyWasted = entity.totalProductsWasted
        ).recomputeTotals()
    }

    private fun FamilyStreakEntity.recomputeTotals(): FamilyStreakEntity = copy(
        totalProductsConsumed = legacyConsumed + othersConsumed + ownConsumed,
        totalProductsWasted = legacyWasted + othersWasted + ownWasted
    )

    private fun FamilyStreakEntity.refresh(now: Long): FamilyStreakEntity {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val startMillis = listOfNotNull(lastWasteAt, trackingStartedAt).maxOrNull() ?: now
        val startDay = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate()
        val days = maxOf(0, ChronoUnit.DAYS.between(startDay, today).toInt())
        val lastDay = Instant.ofEpochMilli(lastUpdatedDate).atZone(zone).toLocalDate()
        val elapsed = maxOf(0, ChronoUnit.DAYS.between(lastDay, today).toInt())
        return copy(
            currentStreak = days,
            longestStreak = maxOf(longestStreak, days),
            totalDaysTracked = totalDaysTracked + elapsed,
            lastUpdatedDate = maxOf(lastUpdatedDate, now)
        )
    }

    private fun FamilyStreakEntity.recordWaste(now: Long): FamilyStreakEntity {
        val updatedWaste = maxOf(lastWasteAt ?: now, now)
        return copy(
            lastWasteAt = updatedWaste,
            ownWasted = ownWasted + 1
        ).recomputeTotals().refresh(now)
    }

    private fun FamilyStreakEntity.mergeRemote(remote: CloudStreak, now: Long): FamilyStreakEntity {
        val others = remote.devices.filterKeys { it != deviceId }.values
        val wastes = others.mapNotNull { it.lastWasteAt }.toMutableList()
        val starts = others.mapNotNull { it.trackingStartedAt }.toMutableList()
        remote.legacyStart()?.let { legacyStart ->
            starts.add(legacyStart)
            if (remote.legacyWasted > 0) wastes.add(legacyStart)
        }
        val mergedWaste = (wastes + listOfNotNull(lastWasteAt)).maxOrNull()
        val mergedStart = (starts + listOfNotNull(trackingStartedAt)).minOrNull()
        val mergedLongest = maxOf(longestStreak, remote.longestStreak, others.maxOfOrNull { it.longestStreak } ?: 0)
        val newOthersConsumed = others.sumOf { it.consumed }
        val newOthersWasted = others.sumOf { it.wasted }
        val newLegacyConsumed = maxOf(legacyConsumed, remote.legacyConsumed, others.maxOfOrNull { it.legacyConsumed } ?: 0)
        val newLegacyWasted = maxOf(legacyWasted, remote.legacyWasted, others.maxOfOrNull { it.legacyWasted } ?: 0)

        return copy(
            lastWasteAt = mergedWaste,
            trackingStartedAt = mergedStart,
            longestStreak = mergedLongest,
            othersConsumed = newOthersConsumed,
            othersWasted = newOthersWasted,
            legacyConsumed = newLegacyConsumed,
            legacyWasted = newLegacyWasted
        ).recomputeTotals().refresh(now)
    }
}
