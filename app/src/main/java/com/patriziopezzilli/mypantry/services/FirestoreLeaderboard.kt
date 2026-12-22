package com.patriziopezzilli.mypantry.services

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.patriziopezzilli.mypantry.core.LeaderboardBackend
import com.patriziopezzilli.mypantry.core.LeaderboardError
import com.patriziopezzilli.mypantry.core.LeaderboardRow
import com.patriziopezzilli.mypantry.core.LeaderboardTeam
import kotlinx.coroutines.tasks.await
import java.util.Date

class FirestoreLeaderboard : LeaderboardBackend {
    private val db: FirebaseFirestore?
        get() = if (FirebaseBootstrap.isConfigured) {
            try {
                FirebaseFirestore.getInstance()
            } catch (_: Exception) {
                null
            }
        } else null

    private val auth: FirebaseAuth?
        get() = if (FirebaseBootstrap.isConfigured) {
            try {
                FirebaseAuth.getInstance()
            } catch (_: Exception) {
                null
            }
        } else null

    private fun teams(firestore: FirebaseFirestore, periodId: String) =
        firestore.collection("leaderboards").document(periodId).collection("teams")

    private suspend fun ensureSignedIn() {
        val a = auth ?: throw LeaderboardError.Unavailable
        if (a.currentUser == null) {
            a.signInAnonymously().await()
        }
    }

    private suspend fun <T> mapped(block: suspend (FirebaseFirestore) -> T): T {
        val firestore = db ?: throw LeaderboardError.Unavailable
        return try {
            ensureSignedIn()
            block(firestore)
        } catch (e: LeaderboardError) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                throw LeaderboardError.Unavailable
            }
            throw LeaderboardError.Network
        } catch (_: Exception) {
            throw LeaderboardError.Network
        }
    }

    override suspend fun upsert(row: LeaderboardRow, periodId: String) {
        mapped { firestore ->
            teams(firestore, periodId).document(row.teamId).set(
                mapOf(
                    "nickname" to row.nickname,
                    "score" to row.score,
                    "saved" to row.saved,
                    "wasted" to row.wasted,
                    "late" to row.late,
                    "members" to row.members,
                    "streak" to row.streak,
                    "schema" to row.schema,
                    "appVersion" to row.appVersion,
                    "updatedAt" to Timestamp(Date(row.updatedAt))
                )
            ).await()
        }
    }

    override suspend fun delete(teamId: String, periodIds: List<String>) {
        mapped { firestore ->
            for (periodId in periodIds) {
                teams(firestore, periodId).document(teamId).delete().await()
            }
        }
    }

    override suspend fun top(periodId: String, limit: Int): List<LeaderboardRow> {
        return mapped { firestore ->
            val snap = teams(firestore, periodId)
                .orderBy("score", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                val nickname = data["nickname"] as? String ?: return@mapNotNull null
                val score = (data["score"] as? Number)?.toInt() ?: return@mapNotNull null
                val updatedAt = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: return@mapNotNull null
                LeaderboardRow(
                    teamId = doc.id,
                    nickname = nickname,
                    score = score,
                    saved = (data["saved"] as? Number)?.toInt() ?: -1,
                    wasted = (data["wasted"] as? Number)?.toInt() ?: -1,
                    late = (data["late"] as? Number)?.toInt() ?: -1,
                    members = (data["members"] as? Number)?.toInt() ?: 0,
                    streak = (data["streak"] as? Number)?.toInt() ?: 0,
                    schema = (data["schema"] as? Number)?.toInt() ?: 0,
                    appVersion = data["appVersion"] as? String ?: "",
                    updatedAt = updatedAt
                )
            }
        }
    }

    override suspend fun countAbove(score: Int, periodId: String): Int {
        return mapped { firestore ->
            val snap = teams(firestore, periodId)
                .whereGreaterThan("score", score)
                .count()
                .get(AggregateSource.SERVER)
                .await()
            snap.count.toInt()
        }
    }

    override suspend fun fetchTeam(pantryCode: String): LeaderboardTeam? {
        return mapped { firestore ->
            val snap = firestore.collection("pantries").document(pantryCode)
                .collection("stats").document("leaderboard").get().await()
            val data = snap.data ?: return@mapped null
            val teamId = data["teamId"] as? String ?: return@mapped null
            LeaderboardTeam(
                teamId = teamId,
                nickname = data["nickname"] as? String ?: "",
                optedIn = data["optedIn"] as? Boolean ?: false
            )
        }
    }

    override suspend fun saveTeam(team: LeaderboardTeam, pantryCode: String) {
        mapped { firestore ->
            firestore.collection("pantries").document(pantryCode)
                .collection("stats").document("leaderboard")
                .set(
                    mapOf(
                        "teamId" to team.teamId,
                        "nickname" to team.nickname,
                        "optedIn" to team.optedIn,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
    }

    override suspend fun memberCount(pantryCode: String): Int {
        return mapped { firestore ->
            val snap = firestore.collection("pantries").document(pantryCode).get().await()
            (snap.data?.get("members") as? List<*>)?.size ?: 1
        }
    }
}
