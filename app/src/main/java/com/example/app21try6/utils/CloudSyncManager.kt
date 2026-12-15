package com.example.app21try6.utils

import android.content.Context
import android.util.Log
import com.example.app21try6.database.cloud.RealtimeDatabaseSync

object CloudSyncManager {
    fun startCloudSync(context: Context) {
        Log.d(RealtimeDatabaseSync.TAG, "startCloudSync called -> delegating to SyncScheduler")
        SyncScheduler.scheduleSync(context)
    }
}