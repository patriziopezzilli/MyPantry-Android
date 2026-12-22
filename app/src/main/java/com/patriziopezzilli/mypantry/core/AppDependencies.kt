package com.patriziopezzilli.mypantry.core

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.export.PantryExporter
import com.patriziopezzilli.mypantry.core.intake.CategoryMatcher
import com.patriziopezzilli.mypantry.core.recipes.FileWeeklyMenuStore
import com.patriziopezzilli.mypantry.core.recipes.MenuSuggesting
import com.patriziopezzilli.mypantry.core.recipes.RecipeSuggesting
import com.patriziopezzilli.mypantry.core.recipes.WeeklyMenuStoring
import com.patriziopezzilli.mypantry.data.db.PantryDatabase
import com.patriziopezzilli.mypantry.data.db.PantryEventEntity
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.services.BackgroundRefreshWorker
import com.patriziopezzilli.mypantry.services.FirebaseAnalyticsSink
import com.patriziopezzilli.mypantry.services.FirebaseBootstrap
import com.patriziopezzilli.mypantry.services.FirestoreCloudSync
import com.patriziopezzilli.mypantry.services.FirestoreLeaderboard
import com.patriziopezzilli.mypantry.services.LeaderboardService
import com.patriziopezzilli.mypantry.services.LiveActivityController
import com.patriziopezzilli.mypantry.services.MLKitTextRecognizer
import com.patriziopezzilli.mypantry.services.GeminiNanoRecipeService
import com.patriziopezzilli.mypantry.services.OpenFoodFactsService
import com.patriziopezzilli.mypantry.services.PantryEventLog
import com.patriziopezzilli.mypantry.services.PantrySharingModel
import com.patriziopezzilli.mypantry.services.ProductLookup
import com.patriziopezzilli.mypantry.services.ReviewPolicy
import com.patriziopezzilli.mypantry.services.SmartReminderService
import com.patriziopezzilli.mypantry.services.StreakService
import com.patriziopezzilli.mypantry.services.SyncEngine
import com.patriziopezzilli.mypantry.services.TextRecognizing
import com.patriziopezzilli.mypantry.services.WidgetSnapshotWriter
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppDependencies(val context: Context) {
    val clock: AppClock = AppClock.system
    val prefs: AppPreferences = AppPreferences.create(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val dbPair = PantryDatabase.create(context)
    val db: PantryDatabase = dbPair.first
    val storeRecoveredInitial: Boolean = dbPair.second

    private val _storeRecovered = MutableStateFlow(storeRecoveredInitial)
    val storeRecovered: StateFlow<Boolean> = _storeRecovered.asStateFlow()

    val appVersion: String
    val buildNumber: String

    init {
        FirebaseBootstrap.configure(context)
        Haptics.init(context, context.getSharedPreferences("mypantry_prefs", Context.MODE_PRIVATE))
        val pkgInfo = try {
            if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        } catch (_: Exception) {
            null
        }
        appVersion = pkgInfo?.versionName ?: "1.0.0"
        buildNumber = if (pkgInfo != null) {
            if (Build.VERSION.SDK_INT >= 28) pkgInfo.longVersionCode.toString() else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toString()
            }
        } else "1"
    }

    val review = ReviewPolicy(prefs, clock, appVersion)
    val analytics = AnalyticsService(FirebaseAnalyticsSink(context), prefs, review, clock)
    val notificationSettings = NotificationSettings(prefs)
    val notifications = NotificationScheduler(
        context = context,
        backend = AndroidNotificationBackend(context),
        settings = notificationSettings,
        fetchProducts = { db.productDao().getAll() },
        reminderDao = db.reminderDao(),
        prefs = prefs,
        clock = clock
    )

    val cloud: CloudSyncing = FirestoreCloudSync()
    val sync = SyncEngine(
        categoryDao = db.categoryDao(),
        subcategoryDao = db.subcategoryDao(),
        productDao = db.productDao(),
        reminderDao = db.reminderDao(),
        shoppingListDao = db.shoppingListDao(),
        cloud = cloud,
        prefs = prefs,
        clock = clock,
        defaultReminderDays = { notificationSettings.defaultReminderDays },
        otherCategoryName = context.getString(R.string.other)
    )

    val streak = StreakService(db.familyStreakDao(), db.productDao(), clock)
    val events = PantryEventLog(db.pantryEventDao(), db.productDao(), prefs, clock)
    val patterns = SmartReminderService(db.purchasePatternDao(), clock)
    val sharing = PantrySharingModel(context, cloud, sync, db.categoryDao(), db.shoppingListDao(), analytics)
    val router = AppRouter()
    val categoryMatcher = CategoryMatcher(prefs)
    val currency = CurrencySettings(prefs, clock)

    val store = PantryStore(
        context = context,
        categoryDao = db.categoryDao(),
        subcategoryDao = db.subcategoryDao(),
        productDao = db.productDao(),
        reminderDao = db.reminderDao(),
        shoppingListDao = db.shoppingListDao(),
        patternDao = db.purchasePatternDao(),
        eventDao = db.pantryEventDao(),
        sync = sync,
        notifications = notifications,
        streak = streak,
        patterns = patterns,
        analytics = analytics,
        events = events,
        clock = clock
    )

    val liveActivities = LiveActivityController(
        context = context,
        productDao = db.productDao(),
        categoryDao = db.categoryDao(),
        shoppingListDao = db.shoppingListDao(),
        store = store,
        settings = notificationSettings,
        analytics = analytics,
        prefs = prefs,
        clock = clock
    )

    val leaderboard = LeaderboardService(
        backend = FirestoreLeaderboard(),
        events = events,
        streak = streak,
        sync = sync,
        prefs = prefs,
        clock = clock,
        appVersion = appVersion
    )

    val widgets = WidgetSnapshotWriter(
        context = context,
        productDao = db.productDao(),
        categoryDao = db.categoryDao(),
        streakService = streak,
        clock = clock
    )

    val productLookup: ProductLookup = OpenFoodFactsService()
    val textRecognizer: TextRecognizing = MLKitTextRecognizer()
    private val recipeEngine = GeminiNanoRecipeService(context)
    val recipes: RecipeSuggesting = recipeEngine
    val menus: MenuSuggesting = recipeEngine
    val aiAvailable: StateFlow<Boolean> get() = recipeEngine.availabilityFlow
    val weeklyMenuStore: WeeklyMenuStoring = FileWeeklyMenuStore(context)

    init {
        store.onShoppingListChanged = { liveActivities.shoppingListChanged(it) }
        store.onProductsChanged = {
            scope.launch {
                liveActivities.refreshExpiring(allowStart = false)
                widgets.refresh()
            }
        }
        streak.eventLog = events
        sync.onRemoteProductTransition = { product, transition ->
            when (transition) {
                SyncEngine.ProductTransition.ADDED -> events.record(PantryEventEntity.Kind.ADDED, product, PantryEventEntity.Origin.REMOTE)
                SyncEngine.ProductTransition.CONSUMED -> events.record(PantryEventEntity.Kind.CONSUMED, product, PantryEventEntity.Origin.REMOTE)
                SyncEngine.ProductTransition.REMOVED -> events.recordRemoval(product, PantryEventEntity.Origin.REMOTE)
                SyncEngine.ProductTransition.FROZEN -> events.record(PantryEventEntity.Kind.FROZEN, product, PantryEventEntity.Origin.REMOTE)
                SyncEngine.ProductTransition.UNFROZEN -> events.remove(PantryEventEntity.Kind.FROZEN, product.id)
            }
        }
        sync.onRemoteChangesApplied = {
            notifications.scheduleResync()
            scope.launch {
                liveActivities.refreshAfterRemoteChanges()
                widgets.refresh()
            }
        }
        sync.onRemoteStreak = { streak.merge(it) }
        sync.onRemotePreferences = { currency.merge(it) }
        currency.onChange = { sync.pushPreferences(it) }
        streak.onChange = { sync.pushStreak(it) }
        streak.onProductsWasted = { list ->
            scope.launch { list.forEach { sync.push(it) } }
        }
        streak.onWaste = { product, foundExpired ->
            scope.launch {
                val catEmoji = db.categoryDao().getById(product.categoryId)?.emoji
                analytics.trackProductWasted(
                    trigger = if (foundExpired) AnalyticsService.WasteTrigger.EXPIRED else AnalyticsService.WasteTrigger.DELETED,
                    daysExpired = maxOf(0, -ExpirationPolicy.daysUntil(product.expirationDate, clock.now())),
                    price = product.price,
                    categoryEmoji = catEmoji
                )
            }
        }
        streak.onStreakChange = { old, new ->
            analytics.trackStreakChange(old, new)
            widgets.refreshAsync()
        }
        router.onEntry = { src, target -> analytics.trackEntry(src, target) }
    }

    fun dismissStoreRecovered() {
        _storeRecovered.value = false
    }

    suspend fun onLaunch() {
        PantryExporter.cleanUp(context)
        recipeEngine.refreshAvailability()
        streak.load()
        events.backfillIfNeeded()
        events.prune()
        sync.start()
        streak.evaluateDay()
        notifications.resync()
        if (storeRecoveredInitial) analytics.trackStoreRecovered()
        widgets.refresh()
        BackgroundRefreshWorker.schedule(context)
        updateAnalyticsUserProperties()
    }

    suspend fun onForeground() {
        analytics.trackAppOpened()
        recipeEngine.refreshAvailability()
        streak.evaluateDay()
        notifications.resync()
        leaderboard.syncTeam()
        leaderboard.uploadIfDue()
        liveActivities.endStaleExpiring()
        liveActivities.refreshExpiring(allowStart = true)
        widgets.refresh()
        updateAnalyticsUserProperties()
    }

    suspend fun updateAnalyticsUserProperties() {
        if (!analytics.isEnabled) return
        val products = db.productDao().countActive()
        val categories = db.categoryDao().count()
        analytics.updateUserProperties(
            AnalyticsService.UserProperties(
                productCount = products,
                categoryCount = categories,
                pantryCode = sync.pantryCode,
                notificationsAuthorized = notifications.isAuthorized(),
                streak = streak.streak?.currentStreak ?: 0,
                currencyCode = currency.chosenCode,
                leaderboardOptedIn = prefs.getBoolean(LeaderboardService.Key.OPTED_IN, false),
                hapticsEnabled = Haptics.isEnabled
            )
        )
    }
}
