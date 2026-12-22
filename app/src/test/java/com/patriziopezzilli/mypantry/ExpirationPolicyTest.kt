package com.patriziopezzilli.mypantry.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ExpirationPolicyTest {
    private val zone = ZoneOffset.UTC
    private val now = ZonedDateTime.of(2026, 6, 15, 14, 30, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun daysUntilRespectsCalendarDays() {
        val today = ExpirationPolicy.startOfDayMillis(now, zone)
        assertEquals(0, ExpirationPolicy.daysUntil(today, now, zone))
        assertEquals(3, ExpirationPolicy.daysUntil(ExpirationPolicy.addDays(today, 3, zone), now, zone))
        assertEquals(-2, ExpirationPolicy.daysUntil(ExpirationPolicy.addDays(today, -2, zone), now, zone))
    }

    @Test
    fun statusThresholdsMatchPolicy() {
        assertEquals(ExpirationStatus.EXPIRED, ExpirationPolicy.status(-1))
        assertEquals(ExpirationStatus.CRITICAL, ExpirationPolicy.status(0))
        assertEquals(ExpirationStatus.CRITICAL, ExpirationPolicy.status(3))
        assertEquals(ExpirationStatus.WARNING, ExpirationPolicy.status(4))
        assertEquals(ExpirationStatus.WARNING, ExpirationPolicy.status(7))
        assertEquals(ExpirationStatus.FRESH, ExpirationPolicy.status(8))
    }

    @Test
    fun needsAttentionCoversUpToWarningDays() {
        assertTrue(ExpirationPolicy.needsAttention(-1))
        assertTrue(ExpirationPolicy.needsAttention(0))
        assertTrue(ExpirationPolicy.needsAttention(7))
        assertFalse(ExpirationPolicy.needsAttention(8))
    }
}
