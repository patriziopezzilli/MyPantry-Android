package com.patriziopezzilli.mypantry.core

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class ExpirationStatus {
    EXPIRED,   // < 0 days
    CRITICAL,  // 0-3 days
    WARNING,   // 4-7 days
    FRESH      // 8+ days
}

object ExpirationPolicy {
    const val CRITICAL_DAYS = 3
    const val WARNING_DAYS = 7

    fun daysUntil(dateMillis: Long, nowMillis: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Int {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val expiry = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(today, expiry).toInt()
    }

    fun startOfDayMillis(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

    fun addDays(millis: Long, days: Int, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().plusDays(days.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()

    fun status(forDays: Int): ExpirationStatus = when {
        forDays < 0 -> ExpirationStatus.EXPIRED
        forDays <= CRITICAL_DAYS -> ExpirationStatus.CRITICAL
        forDays <= WARNING_DAYS -> ExpirationStatus.WARNING
        else -> ExpirationStatus.FRESH
    }

    fun needsAttention(days: Int): Boolean = days <= WARNING_DAYS
}
