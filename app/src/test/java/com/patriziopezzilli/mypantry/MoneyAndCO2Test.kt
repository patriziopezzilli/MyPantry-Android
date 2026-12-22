package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.data.db.ProductEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyAndCO2Test {
    @Test
    fun moneyParseAcceptsCommaAndDotDecimals() {
        assertEquals(3.5, Money.parse("3,50")!!, 0.001)
        assertEquals(12.99, Money.parse("€ 12.99")!!, 0.001)
        assertNull(Money.parse("0"))
        assertNull(Money.parse("-5"))
        assertNull(Money.parse("120000"))
        assertNull(Money.parse("abc"))
    }

    @Test
    fun moneyAtRiskTotalsAndToday() {
        val base = 1_700_000_000_000L
        val items = listOf(
            ProductEntity(id = "1", categoryId = "c", name = "A", price = 5.0, expirationDate = base + 86_400_000L, isConsumed = false),
            ProductEntity(id = "2", categoryId = "c", name = "B", price = 10.0, expirationDate = base + 10 * 86_400_000L, isConsumed = false),
            ProductEntity(id = "3", categoryId = "c", name = "C", price = 7.0, expirationDate = base + 86_400_000L, isConsumed = true)
        )
        assertEquals(5.0, MoneyAtRisk.total(items, base), 0.001)
        assertEquals(5.0, MoneyAtRisk.today(items, base), 0.001)
    }

    @Test
    fun co2EstimateComputesPositiveAndCapsAtMax() {
        val beef = CO2Estimate.kilograms("Bistecca di manzo", "500 g")
        assertTrue(beef > 0.0)
        assertTrue(beef <= CO2Estimate.MAX_KILOGRAMS)

        val nonFood = CO2Estimate.kilograms("Detergente piatti", "1 L")
        assertEquals(0.0, nonFood, 0.0001)
    }
}
