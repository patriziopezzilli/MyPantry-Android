package com.patriziopezzilli.mypantry.services

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import java.security.MessageDigest

interface AnalyticsSink {
    fun log(name: String, parameters: Map<String, Any>)
    fun setCollectionEnabled(enabled: Boolean)
    fun setUserProperty(value: String?, name: String)
}

class FirebaseAnalyticsSink(private val context: Context) : AnalyticsSink {
    private val analytics: FirebaseAnalytics?
        get() = if (FirebaseBootstrap.isConfigured) {
            try {
                FirebaseAnalytics.getInstance(context)
            } catch (_: Exception) {
                null
            }
        } else null

    override fun log(name: String, parameters: Map<String, Any>) {
        val bundle = Bundle()
        for ((k, v) in parameters) {
            when (v) {
                is String -> bundle.putString(k, v)
                is Int -> bundle.putLong(k, v.toLong())
                is Long -> bundle.putLong(k, v)
                is Double -> bundle.putDouble(k, v)
                is Boolean -> bundle.putString(k, if (v) "yes" else "no")
                else -> bundle.putString(k, v.toString())
            }
        }
        analytics?.logEvent(name, bundle)
    }

    override fun setCollectionEnabled(enabled: Boolean) {
        val fa = analytics ?: return
        fa.setAnalyticsCollectionEnabled(enabled)
        fa.setConsent(
            mapOf(
                FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE to
                    if (enabled) FirebaseAnalytics.ConsentStatus.GRANTED else FirebaseAnalytics.ConsentStatus.DENIED,
                FirebaseAnalytics.ConsentType.AD_STORAGE to FirebaseAnalytics.ConsentStatus.DENIED,
                FirebaseAnalytics.ConsentType.AD_USER_DATA to FirebaseAnalytics.ConsentStatus.DENIED,
                FirebaseAnalytics.ConsentType.AD_PERSONALIZATION to FirebaseAnalytics.ConsentStatus.DENIED
            )
        )
    }

    override fun setUserProperty(value: String?, name: String) {
        analytics?.setUserProperty(name, value)
    }
}

class NoopAnalyticsSink : AnalyticsSink {
    override fun log(name: String, parameters: Map<String, Any>) {}
    override fun setCollectionEnabled(enabled: Boolean) {}
    override fun setUserProperty(value: String?, name: String) {}
}

enum class ProductSource(val rawValue: String) {
    MANUAL("manual"),
    BARCODE_SCAN("barcode_scan"),
    QUICK_ADD("quick_add"),
    RECEIPT_SCAN("receipt_scan"),
    SHOPPING_LIST("shopping_list")
}

class AnalyticsService(
    private val sink: AnalyticsSink,
    private val prefs: AppPreferences,
    private val review: ReviewPolicy? = null,
    private val clock: AppClock = AppClock.system
) {
    enum class Screen(val rawValue: String) {
        ONBOARDING("Onboarding"),
        HOME("Home"),
        CATEGORY_DETAIL("CategoryDetail"),
        CATEGORY_FORM("CategoryForm"),
        PRODUCT_FORM("ProductForm"),
        QUICK_ADD("QuickAdd"),
        SCANNER("BarcodeScanner"),
        SHOPPING_LISTS("ShoppingLists"),
        SHOPPING_LIST_DETAIL("ShoppingListDetail"),
        SETTINGS("Settings"),
        INSIGHTS("Insights"),
        LEADERBOARD("Leaderboard"),
        NOTIFICATION_DIAGNOSTICS("NotificationDiagnostics"),
        RECEIPT_SCAN("ReceiptScan"),
        PANTRY_INTAKE("PantryIntake")
    }

    enum class Consent(val rawValue: String) {
        UNKNOWN("unknown"),
        GRANTED("granted"),
        DENIED("denied");

        companion object {
            fun fromRaw(raw: String?): Consent = entries.firstOrNull { it.rawValue == raw } ?: UNKNOWN
        }
    }

    enum class WasteTrigger(val rawValue: String) {
        EXPIRED("expired"),
        DELETED("deleted")
    }

    enum class EntrySource(val rawValue: String) {
        NOTIFICATION("notification"),
        DEEP_LINK("deep_link"),
        QUICK_ACTION("quick_action"),
        WIDGET("widget"),
        CONTROL("control"),
        QR("qr");

        companion object {
            fun fromLinkSource(raw: String?): EntrySource =
                entries.firstOrNull { it.rawValue == raw } ?: DEEP_LINK
        }
    }

    data class UserProperties(
        val productCount: Int,
        val categoryCount: Int,
        val pantryCode: String?,
        val notificationsAuthorized: Boolean,
        val streak: Int,
        val currencyCode: String?,
        val leaderboardOptedIn: Boolean,
        val hapticsEnabled: Boolean
    )

    init {
        if (!prefs.hasKey(INSTALL_DATE_KEY)) {
            prefs.setLong(INSTALL_DATE_KEY, clock.now())
        }
        sink.setCollectionEnabled(isEnabled)
    }

    var consent: Consent
        get() {
            prefs.getString(CONSENT_KEY)?.let { return Consent.fromRaw(it) }
            if (prefs.hasKey(ENABLED_KEY) && !prefs.getBoolean(ENABLED_KEY, true)) return Consent.DENIED
            return Consent.UNKNOWN
        }
        set(value) {
            val wasEnabled = isEnabled
            prefs.setString(CONSENT_KEY, value.rawValue)
            sink.setCollectionEnabled(value == Consent.GRANTED)
            if (value == Consent.GRANTED && !wasEnabled) log("consent_given")
        }

    val needsConsent: Boolean get() = consent == Consent.UNKNOWN

    var isEnabled: Boolean
        get() = consent == Consent.GRANTED
        set(value) {
            consent = if (value) Consent.GRANTED else Consent.DENIED
        }

    private fun log(name: String, parameters: Map<String, Any> = emptyMap()) {
        if (!isEnabled) return
        sink.log(name, sanitized(parameters))
    }

    fun updateUserProperties(properties: UserProperties) {
        if (!isEnabled) return
        val values = sortedMapOf(
            "pantry_size" to bucket(properties.productCount),
            "category_count" to bucket(properties.categoryCount),
            "shared_pantry" to if (properties.pantryCode == null) "no" else "yes",
            "family_id" to properties.pantryCode?.let { familyId(it) },
            "notifications" to if (properties.notificationsAuthorized) "yes" else "no",
            "streak_bucket" to bucket(properties.streak),
            "currency" to (properties.currencyCode ?: "auto"),
            "leaderboard" to if (properties.leaderboardOptedIn) "yes" else "no",
            "haptics" to if (properties.hapticsEnabled) "on" else "off",
            "onboarding_version" to ONBOARDING_VERSION
        )
        for ((name, value) in values) {
            sink.setUserProperty(value, name)
        }
    }

    fun trackScreen(screen: Screen) {
        log("screen_view", mapOf("screen_name" to screen.rawValue, "screen_class" to screen.rawValue))
    }

    fun trackProductAdded(source: ProductSource, reminderCount: Int, price: Double? = null, categoryEmoji: String? = null) {
        log(
            "product_added",
            mapOf(
                "source" to source.rawValue,
                "reminders" to reminderCount,
                "price_bucket" to priceBucket(price),
                "category_emoji" to (categoryEmoji ?: "")
            )
        )
        review?.recordInteraction()
        if (isEnabled && !prefs.getBoolean(FIRST_PRODUCT_KEY, false)) {
            prefs.setBoolean(FIRST_PRODUCT_KEY, true)
            log("first_product_added", mapOf("source" to source.rawValue, "hours_since_install" to hoursSinceInstall()))
        }
    }

    fun trackProductConsumed(
        daysBeforeExpiration: Int,
        daysInPantry: Int? = null,
        wasOpened: Boolean = false,
        price: Double? = null,
        categoryEmoji: String? = null
    ) {
        log(
            "product_consumed",
            mapOf(
                "days_before_expiration" to daysBeforeExpiration,
                "consumed_in_time" to if (daysBeforeExpiration >= 0) "yes" else "no",
                "days_in_pantry" to (daysInPantry ?: -1),
                "was_opened" to if (wasOpened) "yes" else "no",
                "price_bucket" to priceBucket(price),
                "category_emoji" to (categoryEmoji ?: "")
            )
        )
        review?.recordInteraction()
        review?.recordPositiveAction()
    }

    fun trackProductOpened(shelfDays: Int) = log("product_opened", mapOf("shelf_days" to shelfDays))
    fun trackProductFrozen(freezerDays: Int, daysLeft: Int) = log("product_frozen", mapOf("freezer_days" to freezerDays, "days_left" to daysLeft))
    fun trackProductThawed(daysFrozen: Int) = log("product_thawed", mapOf("days_frozen" to daysFrozen))
    fun trackProductUnfrozen() = log("product_unfrozen")
    fun trackLabelDateRead(success: Boolean) = log("label_date_read", mapOf("success" to success))
    fun trackReceiptScanned(lines: Int, added: Int) = log("receipt_scanned", mapOf("lines" to lines, "added" to added))
    fun trackPantryIntake(source: ProductSource, count: Int) = log("pantry_intake", mapOf("source" to source.rawValue, "count" to count))
    fun trackRestockSuggestionUsed() = log("restock_suggestion_used")
    fun trackAddedBackToList() = log("added_back_to_list")
    fun trackLiveActivityStarted(kind: String) = log("live_activity_started", mapOf("kind" to kind))
    fun trackProductUpdated() = log("product_updated")
    fun trackProductDeleted(wasExpired: Boolean) = log("product_deleted", mapOf("was_expired" to if (wasExpired) "yes" else "no"))
    fun trackCategoryCreated() = log("category_created")
    fun trackCategoryUpdated() = log("category_updated")
    fun trackSubcategoryCreated() = log("subcategory_created")
    fun trackCategoryDeleted(productsCount: Int) = log("category_deleted", mapOf("products_count" to productsCount))
    fun trackExport() = log("export_xlsx")
    fun trackSearch(global: Boolean, resultCount: Int) = log("search", mapOf("scope" to if (global) "global" else "category", "results" to resultCount))
    fun trackShoppingListCreated(itemsCount: Int) = log("shopping_list_created", mapOf("items_count" to itemsCount))
    fun trackShoppingItemCompleted() = log("shopping_item_completed")

    fun trackBarcodeScan(productFound: Boolean, barcode: String? = null, categories: List<String> = emptyList()) {
        val params = mutableMapOf<String, Any>("product_found" to if (productFound) "yes" else "no")
        barcode?.let { ean(it) }?.let { params["ean"] = it }
        offCategory(categories)?.let { params["off_category"] = it }
        log("barcode_scanned", params)
    }

    fun trackBarcodeLookupFailed() = log("barcode_lookup_failed")
    fun trackPantryCreated() = log("pantry_created")
    fun trackPantryJoined(merged: Boolean, via: String = "code") = log("pantry_joined", mapOf("mode" to if (merged) "merge" else "replace", "via" to via))
    fun trackPantryLeft() = log("pantry_left")
    fun trackOnboardingStarted() = log("onboarding_started")
    fun trackOnboardingCompleted() {
        log("onboarding_completed")
        review?.recordInteraction()
    }
    fun trackNotificationsToggled(enabled: Boolean) = log("notifications_toggled", mapOf("enabled" to if (enabled) "yes" else "no"))
    fun trackAppOpened() {
        log("app_open")
        review?.recordAppOpen()
    }

    fun trackProductWasted(trigger: WasteTrigger, daysExpired: Int, price: Double?, categoryEmoji: String?) {
        log(
            "product_wasted",
            mapOf(
                "trigger" to trigger.rawValue,
                "days_expired" to daysExpired,
                "price_bucket" to priceBucket(price),
                "category_emoji" to (categoryEmoji ?: "")
            )
        )
    }

    fun trackProductFormFinished(saved: Boolean, isEditing: Boolean, seconds: Int, fieldsFilled: Int) {
        log(
            if (saved) "product_form_saved" else "product_form_abandoned",
            mapOf("mode" to if (isEditing) "edit" else "new", "seconds" to seconds, "fields_filled" to fieldsFilled)
        )
    }

    fun trackQuickConsume(origin: String) = log("quick_consume", mapOf("origin" to origin))
    fun trackEntry(source: EntrySource, target: String) = log("app_entry", mapOf("source" to source.rawValue, "target" to target))
    fun trackOnboardingStep(index: Int) = log("onboarding_step", mapOf("step" to index))

    fun trackStreakChange(from: Int, to: Int) {
        if (to == 0 && from > 0) {
            log("streak_reset", mapOf("previous" to from))
        } else if (to > from && to in setOf(3, 7, 14, 30, 60, 100, 180, 365)) {
            log("streak_milestone", mapOf("days" to to))
            if (to >= ReviewPolicy.MIN_STREAK_FOR_REVIEW) review?.recordHappyMoment(ReviewPolicy.HappyMoment.STREAK_MILESTONE)
        }
    }

    fun trackRecipesRequested(products: Int) = log("recipes_requested", mapOf("products" to products))
    fun trackRecipesGenerated(count: Int, seconds: Int) = log("recipes_generated", mapOf("count" to count, "seconds" to seconds))
    fun trackRecipesFailed(reason: String) = log("recipes_failed", mapOf("reason" to reason))
    fun trackRecipeMissingAdded(count: Int) = log("recipe_missing_added", mapOf("count" to count))
    fun trackRecipeCooked(consumed: Int) {
        log("recipe_cooked", mapOf("consumed" to consumed))
        if (consumed > 0) review?.recordHappyMoment(ReviewPolicy.HappyMoment.RECIPE_COOKED)
    }

    fun trackMenuGenerated(days: Int, ingredients: Int, seconds: Int) = log("menu_generated", mapOf("days" to days, "ingredients" to ingredients, "seconds" to seconds))
    fun trackMenuFailed(reason: String) = log("menu_failed", mapOf("reason" to reason))
    fun trackMenuDaySwapped() = log("menu_day_swapped")
    fun trackMenuDayCooked(consumed: Int) {
        log("menu_day_cooked", mapOf("consumed" to consumed))
        if (consumed > 0) review?.recordHappyMoment(ReviewPolicy.HappyMoment.RECIPE_COOKED)
    }
    fun trackMenuListCreated(items: Int) = log("menu_list_created", mapOf("items" to items))
    fun trackRecapOpened(source: String) = log("recap_opened", mapOf("source" to source))
    fun trackRecapShared() = log("recap_shared")
    fun trackCelebrationShown() = log("celebration_shown")
    fun trackReviewRequested(trigger: String) = log("review_requested", mapOf("trigger" to trigger))
    fun trackPickerChanged(picker: String, value: String) = log("picker_changed", mapOf("picker" to picker, "value" to value))
    fun trackPantryCodeShared(channel: String) = log("pantry_code_shared", mapOf("channel" to channel))
    fun trackJoinFailed(reason: String) = log("pantry_join_failed", mapOf("reason" to reason))
    fun trackSettingChanged(setting: String, value: String) = log("setting_changed", mapOf("setting" to setting, "value" to value))
    fun trackStoreRecovered() = log("store_recovered")
    fun trackBackgroundRefresh(completed: Boolean, seconds: Int) = log("background_refresh", mapOf("completed" to if (completed) "yes" else "no", "seconds" to seconds))

    private fun hoursSinceInstall(): Int {
        val installed = prefs.getLong(INSTALL_DATE_KEY, clock.now())
        return maxOf(0, ((clock.now() - installed) / 3_600_000L).toInt())
    }

    companion object {
        const val ENABLED_KEY = "analyticsEnabled"
        const val CONSENT_KEY = "analyticsConsent"
        const val INSTALL_DATE_KEY = "analyticsInstallDate"
        const val FIRST_PRODUCT_KEY = "analyticsFirstProductTracked"
        const val ONBOARDING_VERSION = "2"
        const val MAX_VALUE_LENGTH = 100

        fun sanitized(parameters: Map<String, Any>): Map<String, Any> =
            parameters.mapValues { (_, v) ->
                if (v is String && v.length > MAX_VALUE_LENGTH) v.take(MAX_VALUE_LENGTH) else v
            }

        fun bucket(count: Int): String = when {
            count < 1 -> "0"
            count <= 5 -> "1-5"
            count <= 20 -> "6-20"
            count <= 50 -> "21-50"
            count <= 100 -> "51-100"
            else -> "100+"
        }

        fun familyId(code: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(code.uppercase().toByteArray(Charsets.UTF_8))
            return digest.take(8).joinToString("") { "%02x".format(it) }
        }

        fun priceBucket(price: Double?): String {
            if (price == null || price <= 0) return "none"
            return when {
                price < 2 -> "<2"
                price < 5 -> "2-5"
                price < 10 -> "5-10"
                price < 20 -> "10-20"
                else -> "20+"
            }
        }

        fun ean(barcode: String): String? {
            val trimmed = barcode.trim()
            return if (trimmed.length in 8..14 && trimmed.all { it in '0'..'9' }) trimmed else null
        }

        fun offCategory(tags: List<String>): String? {
            val last = tags.lastOrNull()?.takeIf { it.isNotEmpty() } ?: return null
            val name = last.substringAfter(':', last)
            return name.take(MAX_VALUE_LENGTH)
        }
    }
}
