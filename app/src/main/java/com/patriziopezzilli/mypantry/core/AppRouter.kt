package com.patriziopezzilli.mypantry.core

import android.content.Intent
import android.net.Uri
import com.patriziopezzilli.mypantry.services.AnalyticsService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppRouter {
    enum class Tab { PANTRY, SHOPPING, INSIGHTS }

    enum class QuickAction(val shortcutAction: String, val analyticsName: String) {
        ADD_PRODUCT("com.mypantry.addproduct", "add_product"),
        EXPIRING("com.mypantry.expiring", "expiring"),
        SCAN("com.mypantry.scan", "scan"),
        RECEIPT("com.mypantry.receipt", "receipt");

        companion object {
            fun fromAction(action: String?): QuickAction? =
                entries.firstOrNull { it.shortcutAction == action }
        }
    }

    private val _selectedTab = MutableStateFlow(Tab.PANTRY)
    val selectedTab: StateFlow<Tab> = _selectedTab.asStateFlow()

    private val _pendingAction = MutableStateFlow<QuickAction?>(null)
    val pendingAction: StateFlow<QuickAction?> = _pendingAction.asStateFlow()

    private val _pendingProductId = MutableStateFlow<String?>(null)
    val pendingProductId: StateFlow<String?> = _pendingProductId.asStateFlow()

    private val _pendingShoppingListId = MutableStateFlow<String?>(null)
    val pendingShoppingListId: StateFlow<String?> = _pendingShoppingListId.asStateFlow()

    private val _pendingRecap = MutableStateFlow(false)
    val pendingRecap: StateFlow<Boolean> = _pendingRecap.asStateFlow()

    private val _pendingJoinCode = MutableStateFlow<String?>(null)
    val pendingJoinCode: StateFlow<String?> = _pendingJoinCode.asStateFlow()

    var onEntry: ((AnalyticsService.EntrySource, String) -> Unit)? = null

    fun selectTab(tab: Tab) {
        _selectedTab.value = tab
    }

    fun handleIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        QuickAction.fromAction(intent.action)?.let { qa ->
            onEntry?.invoke(AnalyticsService.EntrySource.QUICK_ACTION, qa.analyticsName)
            _selectedTab.value = Tab.PANTRY
            _pendingAction.value = qa
            return true
        }
        val uri = intent.data ?: return false
        return openUri(uri)
    }

    fun openUri(uri: Uri): Boolean {
        if (uri.scheme == DeepLink.SCHEME && uri.host == "recap") {
            onEntry?.invoke(AnalyticsService.EntrySource.NOTIFICATION, "weekly_recap")
            _selectedTab.value = Tab.INSIGHTS
            _pendingRecap.value = true
            return true
        }
        val link = DeepLink.parse(uri) ?: return false
        val src = AnalyticsService.EntrySource.fromLinkSource(DeepLink.source(uri))
        onEntry?.invoke(src, link.analyticsName)
        when (link) {
            is DeepLink.ShoppingList -> openShoppingList(link.id)
            is DeepLink.Product -> openProduct(link.id)
            DeepLink.Expiring -> {
                _selectedTab.value = Tab.PANTRY
                _pendingAction.value = QuickAction.EXPIRING
            }
            DeepLink.Scan -> {
                _selectedTab.value = Tab.PANTRY
                _pendingAction.value = QuickAction.SCAN
            }
            is DeepLink.Join -> {
                val normalized = PantryCode.normalize(link.code)
                if (PantryCode.isValid(normalized)) _pendingJoinCode.value = normalized
            }
        }
        return true
    }

    fun openProduct(id: String) {
        _selectedTab.value = Tab.PANTRY
        _pendingProductId.value = id
    }

    fun openShoppingList(id: String) {
        _selectedTab.value = Tab.SHOPPING
        _pendingShoppingListId.value = id
    }

    fun consumePendingAction(): QuickAction? {
        val current = _pendingAction.value
        _pendingAction.value = null
        return current
    }

    fun consumePendingProductId(): String? {
        val id = _pendingProductId.value
        _pendingProductId.value = null
        return id
    }

    fun consumePendingShoppingListId(): String? {
        val id = _pendingShoppingListId.value
        _pendingShoppingListId.value = null
        return id
    }

    fun consumePendingRecap(): Boolean {
        val v = _pendingRecap.value
        _pendingRecap.value = false
        return v
    }

    fun consumePendingJoinCode(): String? {
        val c = _pendingJoinCode.value
        _pendingJoinCode.value = null
        return c
    }
}
