package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.data.db.PantryEventEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class InsightsAndLeaderboardTest {
    private val zone = ZoneOffset.UTC
    private val now = ZonedDateTime.of(2026, 6, 15, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun insightsCalculatorComputesKPIsAndMoney() {
        val events = listOf(
            InsightEvent(PantryEventEntity.Kind.ADDED, now - 86_400_000L, "Latte", "Latte", "c1", null, 2.0),
            InsightEvent(PantryEventEntity.Kind.CONSUMED, now - 43_200_000L, "Latte", "Latte", "c1", 2, 2.0),
            InsightEvent(PantryEventEntity.Kind.WASTED, now - 3_600_000L, "Pane", "Pane", "c2", -1, 1.5)
        )
        val insights = InsightsCalculator.compute(
            period = InsightsPeriod.WEEK,
            events = events,
            activeExpirations = listOf(now + 86_400_000L),
            categoryNames = mapOf("c1" to "Frigo", "c2" to "Dispensa"),
            consumptionPatterns = listOf("Latte" to 4.0),
            shoppingLists = listOf(true to 5),
            streak = 3 to 7,
            atRisk = 4.5,
            now = now,
            zone = zone
        )
        assertEquals(1, insights.added)
        assertEquals(1, insights.consumed)
        assertEquals(1, insights.saved)
        assertEquals(1, insights.wasted)
        assertEquals(0.5, insights.wasteRate!!, 0.01)
        assertEquals(2.0, insights.money.saved, 0.01)
        assertEquals(1.5, insights.money.wasted, 0.01)
        assertEquals(4.5, insights.money.atRisk, 0.01)
        assertEquals(3, insights.currentStreak)
    }

    @Test
    fun leaderboardPlausibilityAndScoring() {
        assertFalse(LeaderboardScore.isEligible(1, 1, 0))
        assertTrue(LeaderboardScore.isEligible(2, 1, 0))

        val sHigh = LeaderboardScore.score(saved = 10, wasted = 0, late = 0, members = 2, period = LeaderboardPeriod.WEEKLY)
        val sLow = LeaderboardScore.score(saved = 1, wasted = 5, late = 2, members = 2, period = LeaderboardPeriod.WEEKLY)
        assertTrue(sHigh > sLow)

        val valid = LeaderboardRow(
            teamId = "t1",
            nickname = "Rossi",
            score = sHigh,
            saved = 10,
            wasted = 0,
            late = 0,
            members = 2,
            streak = 5,
            updatedAt = now
        )
        assertTrue(LeaderboardScore.isPlausible(valid, LeaderboardPeriod.WEEKLY, now))
        assertFalse(LeaderboardScore.isPlausible(valid.copy(score = 1200), LeaderboardPeriod.WEEKLY, now))
    }
}
