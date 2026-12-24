package com.example.app21try6.firebase

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit


class SyncWorker(context: Context, params: WorkerParameters): CoroutineWorker(context,params) {
    override suspend fun doWork(): Result {
        SyncLog.d("Worker started")
// Network is available, but Firebase needs a moment to open its socket.
        val connected = withTimeoutOrNull(30_000){
            FirebaseConnection.isConnected.first { it }
        } != null

        if (!connected){
            SyncLog.d("Worker: Firebase not connected after 30s, will retry")
            return Result.retry()
        }
        val allDone = SyncManager.uploadAllAndCheck()
        SyncLog.d("Worker finnished: allDone=$allDone")
        return if (allDone) Result.success() else Result.retry()
    }

    companion object{
        private const val WORK_NAME = "sync_upload"
        fun enqueue(context: Context){
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE,request)
        }
    }

}