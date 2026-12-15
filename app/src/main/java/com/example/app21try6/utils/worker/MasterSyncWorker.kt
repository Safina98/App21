package com.example.app21try6.utils.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.app21try6.database.cloud.RealtimeDatabaseSync
import com.example.app21try6.utils.SyncRunner

class MasterSyncWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val tag = RealtimeDatabaseSync.TAG
        Log.d(tag, "MasterSyncWorker START (attempt $runAttemptCount)")
        return try {
            SyncRunner.syncOnce(applicationContext)
            Log.d(tag, "MasterSyncWorker DONE")
            Result.success()
        } catch (e: Exception) {
            Log.e(tag, "MasterSyncWorker FAILED: ${e.message}", e)
            Result.retry()
        }
    }
}