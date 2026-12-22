package com.patriziopezzilli.mypantry.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.db.ReminderDao
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import com.patriziopezzilli.mypantry.services.NotificationReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

sealed class NotificationTrigger {
    data class AtDate(val millis: Long) : NotificationTrigger()
    data class Interval(val delayMillis: Long) : NotificationTrigger()
}

data class NotificationRequestSpec(
    val id: String,
    val title: String,
    val body: String,
    val trigger: NotificationTrigger,
    val threadId: String = NotificationScheduler.CATEGORY_ID,
    val routeDeepLink: String? = null
) {
    val fireMillis: Long?
        get() = (trigger as? NotificationTrigger.AtDate)?.millis
}

data class NotificationDiagnostics(
    val isAuthorized: Boolean,
    val isEnabled: Boolean,
    val scheduledCount: Int,
    val nextFireDate: Long?,
    val nextBody: String?,
    val lastResync: Long?
)

interface NotificationBackend {
    fun isAuthorized(): Boolean
    fun schedule(spec: NotificationRequestSpec)
    fun cancel(ids: List<String>)
}

class AndroidNotificationBackend(private val context: Context) : NotificationBackend {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    init {
        createChannels(context)
    }

    override fun isAuthorized(): Boolean {
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!enabled) return false
        return if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    override fun schedule(spec: NotificationRequestSpec) {
        val triggerAt = when (spec.trigger) {
            is NotificationTrigger.AtDate -> spec.trigger.millis
            is NotificationTrigger.Interval -> System.currentTimeMillis() + maxOf(1000L, spec.trigger.delayMillis)
        }
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            action = NotificationReceiver.ACTION_REMINDER
            putExtra(NotificationReceiver.EXTRA_ID, spec.id)
            putExtra(NotificationReceiver.EXTRA_TITLE, spec.title)
            putExtra(NotificationReceiver.EXTRA_BODY, spec.body)
            putExtra(NotificationReceiver.EXTRA_THREAD, spec.threadId)
            putExtra(NotificationReceiver.EXTRA_DEEPLINK, spec.routeDeepLink)
        }
        val reqCode = spec.id.hashCode()
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= 31 && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    override fun cancel(ids: List<String>) {
        for (id in ids) {
            val intent = Intent(context, NotificationReceiver::class.java).apply {
                action = NotificationReceiver.ACTION_REMINDER
            }
            val pi = PendingIntent.getBroadcast(
                context,
                id.hashCode(),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    companion object {
        const val CHANNEL_REMINDERS = "expiration_reminders"
        const val CHANNEL_LIVE_SHOPPING = "live_shopping"
        const val CHANNEL_LIVE_EXPIRING = "live_expiring"

        fun createChannels(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_REMINDERS,
                    context.getString(R.string.notifications),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notifications_subtitle)
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_LIVE_SHOPPING,
                    context.getString(R.string.live_shopping_channel),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_LIVE_EXPIRING,
                    context.getString(R.string.live_expiring_channel),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }
}

class NotificationScheduler(
    private val context: Context,
    private val backend: NotificationBackend,
    val settings: NotificationSettings,
    private val fetchProducts: suspend () -> List<ProductEntity>,
    private val reminderDao: ReminderDao,
    private val prefs: AppPreferences,
    private val clock: AppClock = AppClock.system
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private var pendingJob: Job? = null

    val isEnabled: Boolean
        get() = if (prefs.hasKey(ENABLED_KEY)) prefs.getBoolean(ENABLED_KEY, true) else true

    fun isAuthorized(): Boolean = backend.isAuthorized()

    suspend fun setEnabled(enabled: Boolean): Boolean {
        prefs.setBoolean(ENABLED_KEY, enabled)
        resync()
        return enabled && isAuthorized()
    }

    fun scheduleResync(delayMs: Long = 300L) {
        pendingJob?.cancel()
        pendingJob = scope.launch {
            delay(delayMs)
            resync()
        }
    }

    suspend fun resync() = mutex.withLock {
        val scheduledIds = loadScheduledIds()
        if (!isEnabled || !isAuthorized()) {
            if (scheduledIds.isNotEmpty()) {
                backend.cancel(scheduledIds)
                saveScheduledIds(emptyList())
            }
            prefs.setLong(LAST_RESYNC_KEY, clock.now())
            return@withLock
        }

        val wanted = desiredRequests()
        val wantedIds = wanted.map { it.id }.toSet()
        val stale = scheduledIds.filter { it !in wantedIds }
        if (stale.isNotEmpty()) backend.cancel(stale)

        val now = clock.now()
        val activeIds = mutableListOf<String>()
        for (spec in wanted) {
            if (spec.trigger is NotificationTrigger.Interval && hasCaughtUp(spec.id, now)) continue
            backend.schedule(spec)
            activeIds.add(spec.id)
            if (spec.trigger is NotificationTrigger.Interval) recordCatchUp(spec.id)
        }
        saveScheduledIds(activeIds)
        saveNextSnapshot(wanted)
        prefs.setLong(LAST_RESYNC_KEY, now)
    }

    suspend fun desiredRequests(): List<NotificationRequestSpec> {
        val now = clock.now()
        val zone = ZoneId.systemDefault()
        val products = fetchProducts().filter { !it.isConsumed }
        val allReminders = reminderDao.getAll().groupBy { it.productId }

        val digests = if (settings.digestEnabled) digestRequests(products, now, zone) else emptyList()
        val digestDays = digests.mapNotNull { it.fireMillis }
            .map { ExpirationPolicy.startOfDayMillis(it, zone) }
            .toSet()

        val productSpecs = mutableListOf<NotificationRequestSpec>()
        for (product in products) {
            val days = allReminders[product.id]?.filter { it.isEnabled }?.map { it.daysBefore }?.sorted().orEmpty()
            productSpecs.addAll(reminderRequests(product, days, now, zone))
        }

        val byDay = productSpecs.filter { it.fireMillis != null }
            .groupBy { ExpirationPolicy.startOfDayMillis(it.fireMillis!!, zone) }
        val crowdedDays = byDay.filter { it.value.size > COLLAPSE_THRESHOLD && it.key in digestDays }.keys
        productSpecs.removeAll { spec ->
            val fire = spec.fireMillis ?: return@removeAll false
            ExpirationPolicy.startOfDayMillis(fire, zone) in crowdedDays
        }

        productSpecs.sortBy { spec ->
            when (val t = spec.trigger) {
                is NotificationTrigger.AtDate -> t.millis
                is NotificationTrigger.Interval -> now + t.delayMillis
            }
        }
        val weekly = if (settings.weeklyRecapEnabled) listOfNotNull(weeklyRecapRequest(now, zone)) else emptyList()
        val budget = maxOf(0, MAX_PENDING - digests.size - weekly.size)
        return digests + weekly + productSpecs.take(budget)
    }

    private fun weeklyRecapRequest(now: Long, zone: ZoneId): NotificationRequestSpec? {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val fireMillis = (0..7).asSequence()
            .map { today.plusDays(it.toLong()) }
            .filter { it.dayOfWeek == DayOfWeek.SUNDAY }
            .map { d ->
                d.atTime(settings.reminderHour, settings.reminderMinute, 0).atZone(zone).toInstant().toEpochMilli()
            }
            .firstOrNull { it > now } ?: return null

        return NotificationRequestSpec(
            id = weeklyIdentifier(fireMillis, zone),
            title = context.getString(R.string.recap_notification_title),
            body = context.getString(R.string.recap_notification_body),
            trigger = NotificationTrigger.AtDate(fireMillis),
            threadId = "weekly",
            routeDeepLink = "mypantry://recap"
        )
    }

    private fun reminderRequests(
        product: ProductEntity,
        reminderDays: List<Int>,
        now: Long,
        zone: ZoneId
    ): List<NotificationRequestSpec> {
        val expDay = ExpirationPolicy.startOfDayMillis(product.expirationDate, zone)
        val today = ExpirationPolicy.startOfDayMillis(now, zone)
        if (expDay < today) return emptyList()
        val lastChange = maxOf(product.updatedAt ?: product.createdAt, product.createdAt)

        return reminderDays.mapNotNull { days ->
            val targetDay = ExpirationPolicy.addDays(expDay, -days, zone)
            val fireMillis = settings.reminderTimeMillis(targetDay, zone)
            val id = identifier(product.id, days)
            val body = (if (product.wasThawed) thawedBody(product.name, days) else null)
                ?: product.openedAt?.let { openedAt ->
                    val openedDaysAgo = ChronoUnit.DAYS.between(
                        Instant.ofEpochMilli(openedAt).atZone(zone).toLocalDate(),
                        Instant.ofEpochMilli(fireMillis).atZone(zone).toLocalDate()
                    ).toInt()
                    openedBody(product.name, openedDaysAgo, days)
                }
                ?: body(product.name, days)

            val deepLink = DeepLink.Product(product.id).urlString("notification")
            if (fireMillis > now) {
                NotificationRequestSpec(
                    id = id,
                    title = context.getString(R.string.notification_title_expiring),
                    body = body,
                    trigger = NotificationTrigger.AtDate(fireMillis),
                    routeDeepLink = deepLink
                )
            } else {
                val fireDate = Instant.ofEpochMilli(fireMillis).atZone(zone).toLocalDate()
                val nowDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                if (fireDate == nowDate && lastChange > fireMillis) {
                    NotificationRequestSpec(
                        id = id,
                        title = context.getString(R.string.notification_title_expiring),
                        body = body,
                        trigger = NotificationTrigger.Interval(CATCH_UP_DELAY_MS),
                        routeDeepLink = deepLink
                    )
                } else null
            }
        }
    }

    private fun digestRequests(products: List<ProductEntity>, now: Long, zone: ZoneId): List<NotificationRequestSpec> {
        val today = ExpirationPolicy.startOfDayMillis(now, zone)
        return (0 until DIGEST_DAYS).mapNotNull { offset ->
            val day = ExpirationPolicy.addDays(today, offset, zone)
            val fireMillis = settings.reminderTimeMillis(day, zone)
            if (fireMillis <= now) return@mapNotNull null
            val relevant = products
                .filter { ExpirationPolicy.daysUntil(it.expirationDate, day, zone) <= DIGEST_WINDOW_DAYS }
                .sortedBy { it.expirationDate }
            if (relevant.isEmpty()) return@mapNotNull null
            NotificationRequestSpec(
                id = digestIdentifier(day, zone),
                title = context.getString(R.string.digest_title),
                body = digestBody(relevant.map { it.name }),
                trigger = NotificationTrigger.AtDate(fireMillis),
                threadId = "digest",
                routeDeepLink = DeepLink.Expiring.urlString("notification")
            )
        }
    }

    fun body(productName: String, daysBefore: Int): String = when (daysBefore) {
        0 -> context.getString(R.string.notification_expires_today, productName)
        1 -> context.getString(R.string.notification_expires_tomorrow, productName)
        else -> context.getString(R.string.notification_expires_in_days, productName, daysBefore)
    }

    fun thawedBody(productName: String, daysBefore: Int): String? = when (daysBefore) {
        0 -> context.getString(R.string.notification_thawed_today, productName)
        1 -> context.getString(R.string.notification_thawed_tomorrow, productName)
        else -> null
    }

    fun openedBody(productName: String, openedDaysAgo: Int, daysBefore: Int): String? {
        if (openedDaysAgo <= 0) return null
        return when (daysBefore) {
            0 -> context.getString(R.string.notification_opened_today, productName, openedDaysAgo)
            1 -> context.getString(R.string.notification_opened_tomorrow, productName, openedDaysAgo)
            else -> context.getString(R.string.notification_opened_in_days, productName, openedDaysAgo, daysBefore)
        }
    }

    fun digestBody(names: List<String>): String {
        val shown = names.take(3).joinToString(", ")
        val others = names.size - minOf(names.size, 3)
        return if (others > 0) {
            context.getString(R.string.digest_body_more, names.size, shown, others)
        } else {
            context.getString(R.string.digest_body, names.size, shown)
        }
    }

    fun diagnostics(): NotificationDiagnostics {
        val scheduled = loadScheduledIds()
        val nextFire = prefs.getLong(NEXT_FIRE_KEY, 0L).takeIf { it > 0L }
        val nextBody = prefs.getString(NEXT_BODY_KEY)
        val lastResync = prefs.getLong(LAST_RESYNC_KEY, 0L).takeIf { it > 0L }
        return NotificationDiagnostics(
            isAuthorized = isAuthorized(),
            isEnabled = isEnabled,
            scheduledCount = scheduled.size,
            nextFireDate = nextFire,
            nextBody = nextBody,
            lastResync = lastResync
        )
    }

    fun sendTestNotification(delayMs: Long = 5_000L): Boolean {
        if (!isAuthorized()) return false
        backend.schedule(
            NotificationRequestSpec(
                id = "$TEST_PREFIX${UUID.randomUUID()}",
                title = context.getString(R.string.test_notification_title),
                body = context.getString(R.string.test_notification_body),
                trigger = NotificationTrigger.Interval(delayMs),
                threadId = "test"
            )
        )
        return true
    }

    private fun ledgerKey(id: String, dayMillis: Long): String {
        val date = Instant.ofEpochMilli(dayMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        return "$id@${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}"
    }

    private fun hasCaughtUp(id: String, dayMillis: Long): Boolean {
        val map = prefs.getStringMap(CATCH_UP_LEDGER_KEY)
        return map.containsKey(ledgerKey(id, dayMillis))
    }

    private fun recordCatchUp(id: String) {
        val now = clock.now()
        val map = prefs.getStringMap(CATCH_UP_LEDGER_KEY)
            .filterValues { (it.toLongOrNull() ?: 0L) > now - 7 * 86_400_000L }
            .toMutableMap()
        map[ledgerKey(id, now)] = now.toString()
        prefs.setStringMap(CATCH_UP_LEDGER_KEY, map)
    }

    private fun loadScheduledIds(): List<String> {
        val raw = prefs.getString(SCHEDULED_IDS_KEY) ?: return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    private fun saveScheduledIds(ids: List<String>) {
        prefs.setString(SCHEDULED_IDS_KEY, ids.joinToString(","))
    }

    private fun saveNextSnapshot(specs: List<NotificationRequestSpec>) {
        val next = specs.filter { it.fireMillis != null }.minByOrNull { it.fireMillis!! }
        prefs.setLong(NEXT_FIRE_KEY, next?.fireMillis ?: 0L)
        prefs.setString(NEXT_BODY_KEY, next?.body)
    }

    companion object {
        const val CATEGORY_ID = "EXPIRATION_REMINDER"
        const val PRODUCT_PREFIX = "product-"
        const val DIGEST_PREFIX = "digest-"
        const val WEEKLY_PREFIX = "weekly-"
        const val TEST_PREFIX = "test-"
        const val MAX_PENDING = 60
        const val DIGEST_DAYS = 7
        const val DIGEST_WINDOW_DAYS = 2
        const val COLLAPSE_THRESHOLD = 3
        const val CATCH_UP_DELAY_MS = 60_000L

        const val ENABLED_KEY = "notificationsEnabled"
        const val CATCH_UP_LEDGER_KEY = "notificationCatchUpLedger"
        const val LAST_RESYNC_KEY = "notificationLastResync"
        const val SCHEDULED_IDS_KEY = "notificationScheduledIds"
        const val NEXT_FIRE_KEY = "notificationNextFire"
        const val NEXT_BODY_KEY = "notificationNextBody"

        fun identifier(productId: String, daysBefore: Int): String = "$PRODUCT_PREFIX$productId-$daysBefore"

        fun digestIdentifier(dayMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
            val d = Instant.ofEpochMilli(dayMillis).atZone(zone).toLocalDate()
            return "$DIGEST_PREFIX${d.format(DateTimeFormatter.ISO_LOCAL_DATE)}"
        }

        fun weeklyIdentifier(dayMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
            WEEKLY_PREFIX + digestIdentifier(dayMillis, zone).removePrefix(DIGEST_PREFIX)
    }
}
