package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

enum class LeaderboardPeriod(
    val id: String,
    val titleRes: Int,
    val activityTarget: Double,
    val countCap: Int
) {
    WEEKLY("weekly", R.string.leaderboard_weekly, 5.0, 300),
    MONTHLY("monthly", R.string.leaderboard_monthly, 20.0, 1200),
    ALL_TIME("allTime", R.string.leaderboard_all_time, 150.0, 50_000);

    fun identifier(dateMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val local = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate()
        return when (this) {
            WEEKLY -> {
                val week = local.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                val year = local.get(IsoFields.WEEK_BASED_YEAR)
                String.format("w-%04d-%02d", year, week)
            }
            MONTHLY -> String.format("m-%04d-%02d", local.year, local.monthValue)
            ALL_TIME -> "all"
        }
    }

    fun start(dateMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val local = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate()
        return when (this) {
            WEEKLY -> local.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .atStartOfDay(zone).toInstant().toEpochMilli()
            MONTHLY -> local.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
            ALL_TIME -> null
        }
    }
}

data class LeaderboardRow(
    val teamId: String,
    val nickname: String,
    val score: Int,
    val saved: Int,
    val wasted: Int,
    val late: Int,
    val members: Int,
    val streak: Int,
    val schema: Int = SCHEMA,
    val appVersion: String = "",
    val updatedAt: Long
) {
    val id: String get() = teamId

    companion object {
        const val SCHEMA = 1
        const val MAX_MEMBERS = 10
    }
}

object LeaderboardScore {
    const val MINIMUM_HANDLED = 3

    fun score(saved: Int, wasted: Int, late: Int, members: Int, period: LeaderboardPeriod): Int {
        val handled = (saved + late + wasted).toDouble()
        val rate = (saved + 1).toDouble() / (handled + 2.0)
        val clampedMembers = members.coerceIn(1, LeaderboardRow.MAX_MEMBERS).toDouble()
        val activity = min(1.0, (saved.toDouble() / clampedMembers) / period.activityTarget)
        return (1000.0 * rate * (0.5 + 0.5 * activity)).roundToInt()
    }

    fun isEligible(saved: Int, wasted: Int, late: Int): Boolean =
        saved + wasted + late >= MINIMUM_HANDLED

    fun isPlausible(row: LeaderboardRow, period: LeaderboardPeriod, nowMillis: Long): Boolean {
        if (row.schema != LeaderboardRow.SCHEMA) return false
        if (row.score !in 0..1000) return false
        if (row.members !in 1..LeaderboardRow.MAX_MEMBERS) return false
        if (row.saved !in 0..period.countCap) return false
        if (row.wasted !in 0..period.countCap) return false
        if (row.late !in 0..period.countCap) return false
        if (row.streak < 0) return false
        if (row.updatedAt > nowMillis + 3_600_000L) return false
        val start = period.start(nowMillis)
        if (start != null && row.updatedAt < start) return false
        val expected = score(row.saved, row.wasted, row.late, row.members, period)
        return abs(expected - row.score) <= 1
    }

    fun fallbackName(teamId: String): String =
        "Squadra ${teamId.take(4).uppercase()}"
}

data class LeaderboardTeam(
    val teamId: String,
    val nickname: String,
    val optedIn: Boolean
)

sealed class LeaderboardError : Exception() {
    data object Unavailable : LeaderboardError()
    data object Network : LeaderboardError()
}

interface LeaderboardBackend {
    suspend fun upsert(row: LeaderboardRow, periodId: String)
    suspend fun delete(teamId: String, periodIds: List<String>)
    suspend fun top(periodId: String, limit: Int): List<LeaderboardRow>
    suspend fun countAbove(score: Int, periodId: String): Int
    suspend fun fetchTeam(pantryCode: String): LeaderboardTeam?
    suspend fun saveTeam(team: LeaderboardTeam, pantryCode: String)
    suspend fun memberCount(pantryCode: String): Int
}
