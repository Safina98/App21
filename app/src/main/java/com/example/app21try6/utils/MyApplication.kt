package com.example.app21try6.utils

import android.app.Application
import android.preference.PreferenceManager
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.app21try6.MainActivity
import com.example.app21try6.firebase.FirebaseConnection
import com.example.app21try6.firebase.SuplierSync
import com.example.app21try6.firebase.SyncManager
import com.example.app21try6.utils.worker.NewUpdateProductCapitalWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseConnection.start()
        //SuplierSync.init(this)
        SyncManager.init(this)

        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        val wmbPreference = PreferenceManager.getDefaultSharedPreferences(this)
        val isFirstRun = wmbPreference.getBoolean("FIRSTRUN", true)
        val mainActivity = MainActivity()  // Replace this with a valid reference to your main activity
        val observer = AppLifecycleObserver(mainActivity)

        ProcessLifecycleOwner.get().lifecycle.addObserver(observer)

        // scheduleUpdateProductCapitalWorker1()

    }

    private fun scheduleUpdateProductCapitalWorker1() {
        val updateData = Data.Builder()

            .build()

        val updateRequest = OneTimeWorkRequestBuilder<NewUpdateProductCapitalWorker>()
            .setInputData(updateData)
            .build()

        WorkManager.getInstance(this).enqueueUniqueWork(
            "update_product_capital_1",
            ExistingWorkPolicy.KEEP,
            updateRequest
        )
    }

    private fun markFirstRunCompleted() {
        val wmbPreference = PreferenceManager.getDefaultSharedPreferences(this)
        wmbPreference.edit().putBoolean("FIRSTRUN", false).apply()
    }


}