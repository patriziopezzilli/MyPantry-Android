package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.data.db.ProductEntity

object MoneyAtRisk {
    const val WINDOW_DAYS = 7

    fun total(products: List<ProductEntity>, now: Long = System.currentTimeMillis()): Double =
        products
            .filter { !it.isConsumed && ExpirationPolicy.daysUntil(it.expirationDate, now) <= WINDOW_DAYS }
            .mapNotNull { it.price }
            .sum()

    fun today(products: List<ProductEntity>, now: Long = System.currentTimeMillis()): Double =
        products
            .filter { !it.isConsumed && ExpirationPolicy.daysUntil(it.expirationDate, now) in 0..1 }
            .mapNotNull { it.price }
            .sum()
}
