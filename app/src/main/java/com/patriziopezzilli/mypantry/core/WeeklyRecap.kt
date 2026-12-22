package com.patriziopezzilli.mypantry.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WeeklyRecap(
    val start: Long,
    val end: Long,
    val consumed: Int,
    val saved: Int,
    val wasted: Int,
    val moneySaved: Double,
    val moneyWasted: Double,
    val streak: Int,
    val topConsumed: List<String>,
    val co2Saved: Double,
    val frozen: Int
) {
    val hasActivity: Boolean get() = consumed + wasted > 0
    val isWasteFree: Boolean get() = consumed > 0 && wasted == 0

    fun periodText(locale: Locale = Locale.getDefault(), zone: ZoneId = ZoneId.systemDefault()): String {
        val startDate = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val endDate = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        val dayFmt = DateTimeFormatter.ofPattern("d", locale)
        val dayMonthFmt = DateTimeFormatter.ofPattern("d MMM", locale)
        return if (startDate.month == endDate.month) {
            "${startDate.format(dayFmt)}–${endDate.format(dayMonthFmt)}"
        } else {
            "${startDate.format(dayMonthFmt)} – ${endDate.format(dayMonthFmt)}"
        }
    }

    companion object {
        fun from(insights: Insights, now: Long, zone: ZoneId = ZoneId.systemDefault()): WeeklyRecap {
            val end = ExpirationPolicy.startOfDayMillis(now, zone)
            val start = ExpirationPolicy.addDays(end, -(InsightsPeriod.WEEK.days - 1), zone)
            return WeeklyRecap(
                start = start,
                end = end,
                consumed = insights.consumed,
                saved = insights.saved,
                wasted = insights.wasted,
                moneySaved = insights.money.saved,
                moneyWasted = insights.money.wasted,
                streak = insights.currentStreak,
                topConsumed = insights.topConsumed.take(3).map { it.name },
                co2Saved = insights.co2Saved,
                frozen = insights.frozen
            )
        }
    }
}
