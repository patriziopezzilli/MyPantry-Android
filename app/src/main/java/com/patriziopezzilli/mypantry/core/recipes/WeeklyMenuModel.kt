package com.patriziopezzilli.mypantry.core.recipes

import android.content.Context
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.PantryStore
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.services.AnalyticsService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WeeklyMenuModel(
    private val context: Context,
    private val service: MenuSuggesting,
    private val store: PantryStore,
    private val menuStore: WeeklyMenuStoring,
    private val analytics: AnalyticsService,
    private val productsProvider: () -> List<ProductEntity>,
    private val clock: AppClock = AppClock.system
) {
    sealed class State {
        data object Idle : State()
        data class Generating(val done: Int, val total: Int) : State()
        data object Ready : State()
        data object Failed : State()
    }

    private val _menu = MutableStateFlow(menuStore.load())
    val menu: StateFlow<WeeklyMenu?> = _menu.asStateFlow()

    private val _state = MutableStateFlow<State>(if (_menu.value == null) State.Idle else State.Ready)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _loadingStepsId = MutableStateFlow<String?>(null)
    val loadingStepsId: StateFlow<String?> = _loadingStepsId.asStateFlow()

    val isOver: Boolean
        get() = _menu.value?.isOver(clock.now()) ?: false

    suspend fun generate(days: Int = MenuPlanner.DEFAULT_DAYS) {
        if (_state.value is State.Generating) return
        val now = clock.now()
        val start = ExpirationPolicy.startOfDayMillis(now)
        val candidates = MenuPlanner.candidates(productsProvider(), now)
        val buckets = MenuPlanner.assign(candidates, days)
        var draft = WeeklyMenu(createdAt = now, start = start, days = emptyList())
        _menu.value = draft
        _state.value = State.Generating(0, days)
        val began = System.currentTimeMillis()

        for ((index, ingredients) in buckets.withIndex()) {
            try {
                val dinner = service.dinner(ingredients, draft.days.map { it.title })
                val date = ExpirationPolicy.addDays(start, index)
                val newDay = MenuPlanner.day(dinner, ingredients, date)
                draft = draft.copy(days = draft.days + newDay)
                _menu.value = draft
                menuStore.save(draft)
                _state.value = State.Generating(index + 1, days)
            } catch (e: Exception) {
                val reason = if (e is RecipeError.Failed) e.reason else "other"
                analytics.trackMenuFailed(reason)
                if (draft.days.isEmpty()) {
                    _menu.value = null
                    menuStore.clear()
                    _state.value = State.Failed
                } else {
                    _state.value = State.Ready
                }
                return
            }
        }
        _state.value = State.Ready
        analytics.trackMenuGenerated(draft.days.size, candidates.size, ((System.currentTimeMillis() - began) / 1000L).toInt())
    }

    suspend fun regenerate(day: MenuDay) {
        val current = _menu.value ?: return
        val idx = current.days.indexOfFirst { it.id == day.id }
        if (idx < 0) return
        val now = clock.now()
        val byId = productsProvider().associateBy { it.id }
        val ingredients = day.uses.mapNotNull { byId[it.productId] }
            .filter { !it.isConsumed }
            .map {
                RecipeIngredient(
                    productId = it.id,
                    name = it.name,
                    daysLeft = ExpirationPolicy.daysUntil(it.expirationDate, now),
                    isOpened = it.isOpened
                )
            }
        try {
            val dinner = service.dinner(ingredients, current.days.map { it.title })
            val updatedDay = MenuPlanner.day(dinner, ingredients, day.date).copy(id = day.id)
            val newDays = current.days.toMutableList().apply { set(idx, updatedDay) }
            val updated = current.copy(days = newDays)
            _menu.value = updated
            menuStore.save(updated)
            analytics.trackMenuDaySwapped()
        } catch (e: Exception) {
            analytics.trackMenuFailed(if (e is RecipeError.Failed) e.reason else "other")
        }
    }

    suspend fun loadSteps(day: MenuDay) {
        if (day.steps != null || _loadingStepsId.value != null) return
        _loadingStepsId.value = day.id
        try {
            val steps = service.steps(day.title, day.uses.map { it.name })
            val current = _menu.value ?: return
            val idx = current.days.indexOfFirst { it.id == day.id }
            if (idx < 0) return
            val newDays = current.days.toMutableList().apply { set(idx, day.copy(steps = steps)) }
            val updated = current.copy(days = newDays)
            _menu.value = updated
            menuStore.save(updated)
        } catch (e: Exception) {
            analytics.trackMenuFailed(if (e is RecipeError.Failed) e.reason else "other")
        } finally {
            _loadingStepsId.value = null
        }
    }

    fun usedProducts(day: MenuDay): List<ProductEntity> {
        val byId = productsProvider().associateBy { it.id }
        return day.uses.mapNotNull { byId[it.productId] }.filter { !it.isConsumed }
    }

    fun availability(day: MenuDay): Map<String, Boolean> =
        MenuPlanner.availability(day, productsProvider().associateBy { it.id })

    suspend fun cook(day: MenuDay): Int {
        val current = _menu.value ?: return 0
        val idx = current.days.indexOfFirst { it.id == day.id }
        if (idx < 0) return 0
        val used = usedProducts(day)
        used.forEach { store.consume(it) }
        val newDays = current.days.toMutableList().apply { set(idx, day.copy(cookedAt = clock.now())) }
        val updated = current.copy(days = newDays)
        _menu.value = updated
        menuStore.save(updated)
        analytics.trackMenuDayCooked(used.size)
        return used.size
    }

    suspend fun createShoppingList(): String? {
        val current = _menu.value ?: return null
        val items = MenuPlanner.shoppingItems(context, current, productsProvider())
        if (items.isEmpty()) return null
        val name = context.getString(R.string.menu_list_name, current.periodText())
        val list = store.addShoppingList(name, items) ?: return null
        analytics.trackMenuListCreated(items.size)
        return list.name
    }

    fun discard() {
        menuStore.clear()
        _menu.value = null
        _state.value = State.Idle
    }
}
