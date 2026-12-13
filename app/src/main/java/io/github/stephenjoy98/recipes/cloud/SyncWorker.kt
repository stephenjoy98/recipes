package io.github.stephenjoy98.recipes.cloud

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.auth.FirebaseAuth
import io.github.stephenjoy98.recipes.data.Prefs
import java.util.concurrent.TimeUnit

/**
 * Automatic backup: in the background on the schedule chosen on the Backup page, and when the app opens (unless a
 * backup ran in the last few minutes). Only changed recipes and new files are sent.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!FirebaseGate.isConfigured(applicationContext)) return Result.success()
        Account.init(applicationContext)
        if (FirebaseAuth.getInstance().currentUser == null || !Prefs.autoBackup.value) return Result.success()
        return try {
            val dueAfter = inputData.getLong(KEY_DUE_AFTER, Prefs.backupEveryHours.value * 3_600_000L * 9 / 10)
            if (System.currentTimeMillis() - Prefs.lastBackup.value >= dueAfter) Backup.backUp(applicationContext)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val KEY_DUE_AFTER = "due_after"
        private const val APP_OPEN_GAP_MS = 5 * 60_000L
        private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** (Re)schedules the periodic backup at the chosen frequency; call again after changing it. */
        fun schedule(context: Context) {
            val hours = Prefs.backupEveryHours.value.toLong()
            val request = PeriodicWorkRequestBuilder<SyncWorker>(hours, TimeUnit.HOURS).setConstraints(constraints).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("backup", ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        /** Backs up once there's a connection: on opening the app ([changed] false) or soon after a recipe changed. */
        fun runNow(context: Context, changed: Boolean = false) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(KEY_DUE_AFTER to if (changed) 0L else APP_OPEN_GAP_MS))
                .apply { if (changed) setInitialDelay(20, TimeUnit.SECONDS) }
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("backup-now", ExistingWorkPolicy.REPLACE, request)
        }
    }
}
