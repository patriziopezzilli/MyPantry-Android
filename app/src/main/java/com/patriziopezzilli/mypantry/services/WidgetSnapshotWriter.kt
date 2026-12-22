package com.patriziopezzilli.mypantry.services

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.core.MoneyAtRisk
import com.patriziopezzilli.mypantry.data.db.CategoryDao
import com.patriziopezzilli.mypantry.data.db.ProductDao
import com.patriziopezzilli.mypantry.widget.ExpiringGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class WidgetSnapshot(
    val items: List<Item> = emptyList(),
    val expiringCount: Int = 0,
    val streak: Int = 0,
    val atRisk: String? = null
) {
    @Serializable
    data class Item(
        val id: String,
        val name: String,
        val emoji: String,
        val expirationDate: Long,
        val isOpened: Boolean
    ) {
        fun daysLeft(nowMillis: Long = System.currentTimeMillis()): Int =
            ExpirationPolicy.daysUntil(expirationDate, nowMillis)
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun file(context: Context): File = File(context.filesDir, "widget-snapshot.json")

        fun load(context: Context): WidgetSnapshot {
            val f = file(context)
            if (!f.exists()) return WidgetSnapshot()
            return try {
                json.decodeFromString(f.readText())
            } catch (_: Exception) {
                WidgetSnapshot()
            }
        }

        fun save(context: Context, snapshot: WidgetSnapshot) {
            try {
                file(context).writeText(json.encodeToString(snapshot))
            } catch (_: Exception) {
            }
        }
    }
}

class WidgetSnapshotWriter(
    private val context: Context,
    private val productDao: ProductDao,
    private val categoryDao: CategoryDao,
    private val streakService: StreakService,
    private val clock: AppClock = AppClock.system
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var last: WidgetSnapshot? = WidgetSnapshot.load(context)

    fun refreshAsync() {
        scope.launch { refresh() }
    }

    suspend fun refresh() {
        val snapshot = makeSnapshot()
        if (snapshot == last) return
        WidgetSnapshot.save(context, snapshot)
        last = snapshot
        try {
            ExpiringGlanceWidget().updateAll(context)
        } catch (_: Exception) {
        }
    }

    suspend fun makeSnapshot(): WidgetSnapshot {
        val now = clock.now()
        val active = productDao.getActive()
        val cats = categoryDao.getAll().associateBy { it.id }
        val expiring = active
            .map { it to ExpirationPolicy.daysUntil(it.expirationDate, now) }
            .filter { it.second <= ExpirationPolicy.WARNING_DAYS }
            .sortedWith(compareBy<Pair<com.patriziopezzilli.mypantry.data.db.ProductEntity, Int>> { it.second }.thenBy { it.first.name })

        val items = expiring.take(MAX_ITEMS).map { (p, _) ->
            WidgetSnapshot.Item(
                id = p.id,
                name = p.name,
                emoji = cats[p.categoryId]?.emoji ?: "🥫",
                expirationDate = p.expirationDate,
                isOpened = p.isOpened
            )
        }
        val atRisk = MoneyAtRisk.total(active, now)
        return WidgetSnapshot(
            items = items,
            expiringCount = expiring.size,
            streak = streakService.streak?.currentStreak ?: 0,
            atRisk = if (atRisk > 0) Money.formatShort(atRisk) else null
        )
    }

    companion object {
        const val MAX_ITEMS = 8
    }
}
