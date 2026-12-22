package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Currency
import java.util.Locale

class CurrencySettings(
    private val prefs: AppPreferences,
    private val clock: AppClock = AppClock.system
) {
    object Key {
        const val CODE = "currency.code"
        const val CHANGED_AT = "currency.changedAt"
    }

    private val _chosenCode = MutableStateFlow(prefs.getString(Key.CODE))
    val chosenCodeFlow: StateFlow<String?> = _chosenCode.asStateFlow()

    val chosenCode: String? get() = _chosenCode.value
    val effectiveCode: String get() = chosenCode ?: Money.regionCode

    var onChange: ((CloudPreferences) -> Unit)? = null

    init {
        Money.chosenCode = _chosenCode.value
    }

    fun choose(code: String?) {
        if (code == _chosenCode.value) return
        val now = clock.now()
        apply(code, changedAt = now)
        onChange?.invoke(CloudPreferences(currencyCode = code, currencyChangedAt = now))
    }

    fun merge(remote: CloudPreferences) {
        val localChange = prefs.getLong(Key.CHANGED_AT, Long.MIN_VALUE)
        val remoteChange = remote.currencyChangedAt ?: return
        if (remoteChange > localChange) {
            apply(remote.currencyCode, changedAt = remoteChange)
        }
    }

    private fun apply(code: String?, changedAt: Long) {
        _chosenCode.value = code
        Money.chosenCode = code
        prefs.setString(Key.CODE, code)
        prefs.setLong(Key.CHANGED_AT, changedAt)
    }

    companion object {
        private val common = listOf(
            "EUR", "USD", "GBP", "CHF", "SEK", "NOK", "DKK", "PLN",
            "CZK", "HUF", "RON", "CAD", "AUD", "JPY", "BRL", "MXN"
        )

        val offeredCodes: List<String> by lazy {
            val allIso = Currency.getAvailableCurrencies()
                .map { it.currencyCode }
                .filter { it.length == 3 }
                .distinct()
            val rest = allIso.filter { it !in common }.sortedBy { displayName(it) }
            common + rest
        }

        fun displayName(code: String): String {
            return try {
                val name = Currency.getInstance(code).getDisplayName(Locale.getDefault())
                name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            } catch (_: Exception) {
                code
            }
        }
    }
}
