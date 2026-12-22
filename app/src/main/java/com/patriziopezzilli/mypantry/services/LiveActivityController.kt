package com.patriziopezzilli.mypantry.services

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.patriziopezzilli.mypantry.MainActivity
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AndroidNotificationBackend
import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.core.DeepLink
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.core.NotificationSettings
import com.patriziopezzilli.mypantry.core.PantryStore
import com.patriziopezzilli.mypantry.data.db.CategoryDao
import com.patriziopezzilli.mypantry.data.db.ProductDao
import com.patriziopezzilli.mypantry.data.db.ShoppingListDao
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId

/**
 * Android counterpart of iOS Live Activities: persistent interactive lock-screen / shade
 * notifications for "Modalità spesa" (shopping progress + check-off next item button) and
 * "Da consumare oggi" (expiring today/tomorrow + quick "Consumato" action).
 */
class LiveActivityController(
    private val context: Context,
    private val productDao: ProductDao,
    private val categoryDao: CategoryDao,
    private val shoppingListDao: ShoppingListDao,
    private val store: PantryStore,
    private val settings: NotificationSettings,
    private val analytics: AnalyticsService,
    private val prefs: AppPreferences,
    private val clock: AppClock = AppClock.system
) {
    object Key {
        const val SHOPPING_ENABLED = "liveActivity.shoppingEnabled"
        const val EXPIRING_ENABLED = "liveActivity.expiringEnabled"
        const val EXPIRING_STARTED_DAY = "liveActivity.expiringStartedDay"
        const val ACTIVE_SHOPPING_IDS = "liveActivity.activeShoppingIds"
    }

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    var isShoppingEnabled: Boolean
        get() = if (prefs.hasKey(Key.SHOPPING_ENABLED)) prefs.getBoolean(Key.SHOPPING_ENABLED, true) else true
        set(value) {
            prefs.setBoolean(Key.SHOPPING_ENABLED, value)
            if (!value) {
                activeShoppingListIds.toList().forEach { endShoppingNotification(it) }
            }
            bump()
        }

    var isExpiringEnabled: Boolean
        get() = if (prefs.hasKey(Key.EXPIRING_ENABLED)) prefs.getBoolean(Key.EXPIRING_ENABLED, true) else true
        set(value) {
            prefs.setBoolean(Key.EXPIRING_ENABLED, value)
            if (!value) endExpiringNotification()
            bump()
        }

    val isSystemEnabled: Boolean
        get() = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    private var activeShoppingListIds: Set<String>
        get() = prefs.getString(Key.ACTIVE_SHOPPING_IDS)?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        set(value) = prefs.setString(Key.ACTIVE_SHOPPING_IDS, value.joinToString(","))

    fun canStartShopping(list: ShoppingListEntity): Boolean =
        isShoppingEnabled && isSystemEnabled && !list.isPurchased && list.items.isNotEmpty()

    fun isShopping(listId: String): Boolean = listId in activeShoppingListIds

    fun startShopping(list: ShoppingListEntity) {
        if (!canStartShopping(list) || isShopping(list.id)) return
        activeShoppingListIds = activeShoppingListIds + list.id
        showShoppingNotification(list)
        analytics.trackLiveActivityStarted("shopping")
        bump()
    }

    fun stopShopping(listId: String) {
        endShoppingNotification(listId)
        bump()
    }

    fun shoppingListChanged(list: ShoppingListEntity) {
        if (list.id !in activeShoppingListIds) return
        if (list.allItemsPurchased) {
            showShoppingNotification(list, finished = true)
            activeShoppingListIds = activeShoppingListIds - list.id
        } else {
            showShoppingNotification(list, finished = false)
        }
        bump()
    }

    suspend fun refreshAfterRemoteChanges() {
        val ids = activeShoppingListIds
        if (ids.isNotEmpty()) {
            val lists = shoppingListDao.getAll()
            lists.filter { it.id in ids }.forEach { shoppingListChanged(it) }
        }
        refreshExpiring(allowStart = false)
    }

    suspend fun refreshExpiring(allowStart: Boolean) {
        val now = clock.now()
        val zone = ZoneId.systemDefault()
        val products = productDao.getActive()
        val categories = categoryDao.getAll().associateBy { it.id }
        val due = products
            .map { it to ExpirationPolicy.daysUntil(it.expirationDate, now, zone) }
            .filter { it.second in 0..1 }
            .sortedWith(compareBy<Pair<com.patriziopezzilli.mypantry.data.db.ProductEntity, Int>> { it.second }.thenBy { it.first.name })

        val startedDay = prefs.getLong(Key.EXPIRING_STARTED_DAY, 0L)
        val today = ExpirationPolicy.startOfDayMillis(now, zone)
        val hasActiveToday = startedDay == today

        if (due.isEmpty()) {
            if (hasActiveToday) endExpiringNotification()
            return
        }

        if (hasActiveToday) {
            showExpiringNotification(due, categories)
            return
        }

        if (!allowStart || !isExpiringEnabled || !isSystemEnabled) return
        if (now < settings.reminderTimeMillis(now, zone)) return

        prefs.setLong(Key.EXPIRING_STARTED_DAY, today)
        showExpiringNotification(due, categories)
        analytics.trackLiveActivityStarted("expiring")
    }

    fun endStaleExpiring() {
        val startedDay = prefs.getLong(Key.EXPIRING_STARTED_DAY, 0L)
        if (startedDay == 0L) return
        val today = ExpirationPolicy.startOfDayMillis(clock.now())
        if (startedDay != today) {
            endExpiringNotification()
        }
    }

    suspend fun toggleShoppingItem(listId: String, itemId: String) {
        val list = shoppingListDao.getById(listId) ?: return
        val item = list.items.firstOrNull { it.id == itemId && !it.isPurchased } ?: return
        store.toggleItem(item.id, list)
    }

    suspend fun consumeProduct(id: String, origin: String) {
        val product = productDao.getById(id) ?: return
        if (product.isConsumed) return
        store.consume(product)
        analytics.trackQuickConsume(origin)
        refreshExpiring(allowStart = false)
    }

    private fun showShoppingNotification(list: ShoppingListEntity, finished: Boolean = false) {
        if (!isSystemEnabled) return
        AndroidNotificationBackend.createChannels(context)
        val done = list.completedItemsCount
        val total = list.items.size
        val toBuy = list.items.filter { !it.isPurchased }
        val next = toBuy.firstOrNull()

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse(DeepLink.ShoppingList(list.id).urlString("live_activity"))
        }
        val contentPi = PendingIntent.getActivity(
            context,
            list.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, AndroidNotificationBackend.CHANNEL_LIVE_SHOPPING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(list.name)
            .setContentText(
                if (finished) context.getString(R.string.live_shopping_done)
                else if (next != null) context.getString(R.string.live_shopping_next, next.name)
                else context.getString(R.string.live_shopping_progress, done, total)
            )
            .setProgress(total, done, false)
            .setOngoing(!finished)
            .setAutoCancel(finished)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPi)

        if (!finished && next != null) {
            val checkIntent = Intent(context, NotificationReceiver::class.java).apply {
                action = NotificationReceiver.ACTION_TOGGLE_SHOPPING_ITEM
                putExtra(NotificationReceiver.EXTRA_LIST_ID, list.id)
                putExtra(NotificationReceiver.EXTRA_ITEM_ID, next.id)
            }
            val checkPi = PendingIntent.getBroadcast(
                context,
                (list.id + next.id).hashCode(),
                checkIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "✓ ${next.name}", checkPi)
        }

        NotificationManagerCompat.from(context).notify(shoppingNotifId(list.id), builder.build())
    }

    private fun endShoppingNotification(listId: String) {
        activeShoppingListIds = activeShoppingListIds - listId
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(shoppingNotifId(listId))
    }

    private fun showExpiringNotification(
        due: List<Pair<com.patriziopezzilli.mypantry.data.db.ProductEntity, Int>>,
        categories: Map<String, com.patriziopezzilli.mypantry.data.db.CategoryEntity>
    ) {
        if (!isSystemEnabled) return
        AndroidNotificationBackend.createChannels(context)
        val first = due.first()
        val atRisk = due.mapNotNull { it.first.price }.sum()
        val emoji = categories[first.first.categoryId]?.emoji ?: "🥫"
        val summary = due.take(3).joinToString(" · ") { "${categories[it.first.categoryId]?.emoji ?: "🥫"} ${it.first.name}" }
        val title = if (atRisk > 0) {
            "${context.getString(R.string.live_expiring_title, due.size)} · ${Money.formatShort(atRisk)}"
        } else {
            context.getString(R.string.live_expiring_title, due.size)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse(DeepLink.Expiring.urlString("live_activity"))
        }
        val contentPi = PendingIntent.getActivity(
            context,
            EXPIRING_NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val consumeIntent = Intent(context, NotificationReceiver::class.java).apply {
            action = NotificationReceiver.ACTION_CONSUME_PRODUCT
            putExtra(NotificationReceiver.EXTRA_PRODUCT_ID, first.first.id)
            putExtra(NotificationReceiver.EXTRA_ORIGIN, "live_activity")
        }
        val consumePi = PendingIntent.getBroadcast(
            context,
            first.first.id.hashCode(),
            consumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, AndroidNotificationBackend.CHANNEL_LIVE_EXPIRING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(summary)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPi)
            .addAction(0, "${context.getString(R.string.consume_action)} $emoji ${first.first.name}", consumePi)

        NotificationManagerCompat.from(context).notify(EXPIRING_NOTIF_ID, builder.build())
    }

    private fun endExpiringNotification() {
        prefs.remove(Key.EXPIRING_STARTED_DAY)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(EXPIRING_NOTIF_ID)
    }

    private fun shoppingNotifId(listId: String): Int = 40_000 + (listId.hashCode() and 0x0FFF)
    private fun bump() { _revision.value += 1 }

    companion object {
        private const val EXPIRING_NOTIF_ID = 49_001
    }
}
