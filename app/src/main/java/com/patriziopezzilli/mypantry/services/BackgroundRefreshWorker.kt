package com.patriziopezzilli.mypantry.services

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.patriziopezzilli.mypantry.MyPantryApplication
import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.data.prefs.AppPreferences
import java.util.concurrent.TimeUnit

class BackgroundRefreshWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val deps = (applicationContext as? MyPantryApplication)?.dependencies ?: return Result.failure()
        val start = System.currentTimeMillis()
        val synced = deps.sync.refreshOnce()
        deps.streak.evaluateDay()
        deps.notifications.resync()
        deps.leaderboard.uploadIfDue()
        deps.liveActivities.refreshExpiring(allowStart = false)
        deps.widgets.refresh()
        deps.prefs.setLong(LAST_RUN_KEY, deps.clock.now())
        val seconds = ((System.currentTimeMillis() - start) / 1000L).toInt()
        deps.analytics.trackBackgroundRefresh(completed = synced, seconds = seconds)
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "com.patriziopezzilli.lamiadispensa.refresh"
        const val LAST_RUN_KEY = "backgroundRefreshLastRun"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<BackgroundRefreshWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun isAvailable(context: Context): Boolean {
            return try {
                val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(WORK_NAME).get()
                infos.any { it.state != WorkInfo.State.CANCELLED }
            } catch (_: Exception) {
                true
            }
        }

        fun lastRunAt(prefs: AppPreferences): Long? =
            prefs.getLong(LAST_RUN_KEY, 0L).takeIf { it > 0L }
    }
}
