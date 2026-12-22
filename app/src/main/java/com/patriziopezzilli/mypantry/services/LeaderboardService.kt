package com.patriziopezzilli.mypantry.services

import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.core.LeaderboardBackend
import com.patriziopezzilli.mypantry.core.LeaderboardError
import com.patriziopezzilli.mypantry.core.LeaderboardPeriod
import com.patriziopezzilli.mypantry.core.LeaderboardRow
import com.patriziopezzilli.mypantry.core.LeaderboardScore
import com.patriziopezzilli.mypantry.core.LeaderboardTeam
import com.patriziopezzilli.mypantry.core.NicknameValidator
import com.patriziopezzilli.mypantry.data.db.PantryEventEntity
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class LeaderboardService(
    private val backend: LeaderboardBackend,
    private val events: PantryEventLog,
    private val streak: StreakService,
    private val sync: SyncEngine,
    private val prefs: AppPreferences,
    private val clock: AppClock = AppClock.system,
    private val appVersion: String = "1.0.0"
) {
    object Key {
        const val TEAM_ID = "leaderboardTeamId"
        const val NICKNAME = "leaderboardNickname"
        const val OPTED_IN = "leaderboardOptedIn"
        const val LAST_UPLOAD = "leaderboardLastUpload"
        const val LAST_SCORES = "leaderboardLastScores"
    }

    enum class LoadState { IDLE, LOADING, LOADED, UNAVAILABLE, FAILED }

    private val _team = MutableStateFlow(loadInitialTeam())
    val teamFlow: StateFlow<LeaderboardTeam> = _team.asStateFlow()
    val team: LeaderboardTeam get() = _team.value

    private val _rows = MutableStateFlow<List<LeaderboardRow>>(emptyList())
    val rows: StateFlow<List<LeaderboardRow>> = _rows.asStateFlow()

    private val _ownRow = MutableStateFlow<LeaderboardRow?>(null)
    val ownRow: StateFlow<LeaderboardRow?> = _ownRow.asStateFlow()

    private val _ownRank = MutableStateFlow<Int?>(null)
    val ownRank: StateFlow<Int?> = _ownRank.asStateFlow()

    private val _state = MutableStateFlow(LoadState.IDLE)
    val state: StateFlow<LoadState> = _state.asStateFlow()

    private fun loadInitialTeam(): LeaderboardTeam {
        val teamId = prefs.getString(Key.TEAM_ID) ?: UUID.randomUUID().toString().also {
            prefs.setString(Key.TEAM_ID, it)
        }
        return LeaderboardTeam(
            teamId = teamId,
            nickname = prefs.getString(Key.NICKNAME) ?: "",
            optedIn = prefs.getBoolean(Key.OPTED_IN, false)
        )
    }

    suspend fun syncTeam() {
        val code = sync.pantryCode ?: return
        try {
            val shared = backend.fetchTeam(code)
            if (shared != null) {
                if (shared.teamId != team.teamId && team.optedIn) {
                    try {
                        backend.delete(team.teamId, periodIds())
                    } catch (_: Exception) {
                    }
                }
                store(shared)
            } else if (team.optedIn) {
                backend.saveTeam(team, code)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun optIn(nickname: String): NicknameValidator.Problem? {
        val name = NicknameValidator.clean(nickname)
        NicknameValidator.validate(name, sync.pantryCode)?.let { return it }
        store(LeaderboardTeam(team.teamId, name, true))
        sync.pantryCode?.let {
            try {
                backend.saveTeam(team, it)
            } catch (_: Exception) {
            }
        }
        uploadIfDue(force = true)
        return null
    }

    suspend fun optOut() {
        try {
            backend.delete(team.teamId, periodIds())
        } catch (_: Exception) {
        }
        store(LeaderboardTeam(team.teamId, team.nickname, false))
        sync.pantryCode?.let {
            try {
                backend.saveTeam(team, it)
            } catch (_: Exception) {
            }
        }
        prefs.remove(Key.LAST_SCORES)
        _ownRow.value = null
        _ownRank.value = null
    }

    private fun store(newTeam: LeaderboardTeam) {
        _team.value = newTeam
        prefs.setString(Key.TEAM_ID, newTeam.teamId)
        prefs.setString(Key.NICKNAME, newTeam.nickname)
        prefs.setBoolean(Key.OPTED_IN, newTeam.optedIn)
    }

    private fun periodIds(): List<String> {
        val now = clock.now()
        return LeaderboardPeriod.entries.map { it.identifier(now) }
    }

    suspend fun makeRow(period: LeaderboardPeriod, members: Int): LeaderboardRow? {
        val now = clock.now()
        val periodEvents = events.events(period.start(now))
        var saved = 0
        var late = 0
        var wasted = 0
        for (ev in periodEvents) {
            when (ev.kind) {
                PantryEventEntity.Kind.CONSUMED -> if ((ev.daysBeforeExpiration ?: 0) >= 0) saved++ else late++
                PantryEventEntity.Kind.WASTED -> wasted++
                else -> Unit
            }
        }
        saved = minOf(saved, period.countCap)
        late = minOf(late, period.countCap)
        wasted = minOf(wasted, period.countCap)
        if (!LeaderboardScore.isEligible(saved, wasted, late)) return null
        val clampedMembers = members.coerceIn(1, LeaderboardRow.MAX_MEMBERS)
        return LeaderboardRow(
            teamId = team.teamId,
            nickname = team.nickname,
            score = LeaderboardScore.score(saved, wasted, late, clampedMembers, period),
            saved = saved,
            wasted = wasted,
            late = late,
            members = clampedMembers,
            streak = streak.streak?.currentStreak ?: 0,
            appVersion = appVersion,
            updatedAt = now
        )
    }

    suspend fun uploadIfDue(force: Boolean = false) {
        if (!team.optedIn || !NicknameValidator.isValid(team.nickname)) return
        val now = clock.now()
        val members = sync.pantryCode?.let {
            try {
                backend.memberCount(it)
            } catch (_: Exception) {
                1
            }
        } ?: 1

        val rowsToUpload = LeaderboardPeriod.entries.mapNotNull { period ->
            makeRow(period, members)?.let { period to it }
        }
        val scores = rowsToUpload.joinToString(",") { "${it.first.identifier(now)}:${it.second.score}" }
        val lastUpload = prefs.getLong(Key.LAST_UPLOAD, 0L)
        val changed = scores != prefs.getString(Key.LAST_SCORES)
        val due = lastUpload == 0L || (now - lastUpload) >= UPLOAD_INTERVAL_MS
        if (!force && !changed && !due) return

        try {
            for ((period, row) in rowsToUpload) {
                backend.upsert(row, period.identifier(now))
            }
            prefs.setLong(Key.LAST_UPLOAD, now)
            prefs.setString(Key.LAST_SCORES, scores)
        } catch (_: LeaderboardError.Unavailable) {
            _state.value = LoadState.UNAVAILABLE
        } catch (_: Exception) {
        }
    }

    suspend fun load(period: LeaderboardPeriod) {
        _state.value = LoadState.LOADING
        val now = clock.now()
        val periodId = period.identifier(now)
        try {
            val fetched = backend.top(periodId, PAGE_SIZE)
            val plausible = fetched
                .filter { LeaderboardScore.isPlausible(it, period, now) }
                .map { row ->
                    if (!NicknameValidator.isValid(row.nickname)) {
                        row.copy(nickname = LeaderboardScore.fallbackName(row.teamId))
                    } else {
                        row
                    }
                }
                .sortedWith(compareByDescending<LeaderboardRow> { it.score }.thenByDescending { it.updatedAt })

            _rows.value = plausible.take(DISPLAYED)
            val ownMembers = plausible.firstOrNull { it.teamId == team.teamId }?.members ?: 1
            val own = if (team.optedIn) makeRow(period, ownMembers) else null
            _ownRow.value = own
            _ownRank.value = if (own != null) {
                val lowest = plausible.lastOrNull()
                if (lowest != null && (fetched.size < PAGE_SIZE || own.score >= lowest.score)) {
                    plausible.count { it.teamId != own.teamId && it.score > own.score } + 1
                } else {
                    try {
                        backend.countAbove(own.score, periodId) + 1
                    } catch (_: Exception) {
                        null
                    }
                }
            } else {
                null
            }
            _state.value = LoadState.LOADED
        } catch (_: LeaderboardError.Unavailable) {
            _rows.value = emptyList()
            _state.value = LoadState.UNAVAILABLE
        } catch (_: Exception) {
            _state.value = LoadState.FAILED
        }
    }

    companion object {
        const val PAGE_SIZE = 100
        const val DISPLAYED = 50
        const val UPLOAD_INTERVAL_MS = 6 * 3_600_000L
    }
}
