package app.mido.google

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters

/** Runs a Google Tasks sync in the background, waiting for a network connection and retrying if it fails. */
class GoogleTasksWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (GoogleTasksSync.run(applicationContext)) {
        is GoogleTasksSync.Outcome.Failed -> Result.retry()
        else -> Result.success()
    }

    companion object {
        /** Sync as soon as there's a connection (used right after you finish a task that came from Google). */
        fun syncSoon(context: Context) {
            val request = OneTimeWorkRequestBuilder<GoogleTasksWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("google-tasks-sync", ExistingWorkPolicy.REPLACE, request)
        }
    }
}
