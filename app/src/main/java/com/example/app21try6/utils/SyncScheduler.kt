package com.example.app21try6.utils

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.app21try6.database.cloud.RealtimeDatabaseSync
import com.example.app21try6.utils.worker.MasterSyncWorker

import java.util.concurrent.TimeUnit

object SyncScheduler {
    private const val UNIQUE_NAME = "master_sync"

    fun scheduleSync(context: Context) {
        Log.d(RealtimeDatabaseSync.TAG, "scheduleSync called")

        val request = OneTimeWorkRequestBuilder<MasterSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        // KEEP: if a sync is already queued or running, this call does nothing
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, request)
    }
}