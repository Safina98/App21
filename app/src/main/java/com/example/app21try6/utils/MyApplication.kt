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
import com.example.app21try6.database.VendibleDatabase
import com.example.app21try6.database.cloud.RealtimeDatabaseSync
import com.example.app21try6.utils.worker.NewUpdateProductCapitalWorker
import com.example.app21try6.utils.worker.UpdateProductCapitalWorker
import com.example.app21try6.utils.worker.UpdateSummaryProductIdWorker
import java.util.concurrent.TimeUnit

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val tag = RealtimeDatabaseSync.TAG

//        // 1. init FIRST (sets persistence on the instance we actually use)
//        RealtimeDatabaseSync.init(this)
//
//        // 2. connection listener (schedules a sync whenever Firebase connects)
//        RealtimeDatabaseSync.startConnectionListener(this)
//
//        // 3. TEST WRITE: remove this line once "debug_test" shows up in the Firebase console
//        RealtimeDatabaseSync.debugTestWrite()
//
//        // 4. pull listeners (cloud -> local), off the main thread because it touches Room
//        Thread {
//            val db = VendibleDatabase.getInstance(this)
//            RealtimeDatabaseSync.startSyncAllTables(
//                brandDao = db.brandDao,
//                categoryDao = db.categoryDao,
//                suplierDao = db.suplierDao,
//                discountDao = db.discountDao,
//                productDao = db.productDao,
//                sPDao = db.subProductDao,
//                dWDao = db.detailWarnaDao,
//                tSDao = db.transSumDao,
//                tdDao = db.transDetailDao,
//                summaryDao = db.summaryDbDao
//            )
//        }.start()
//
//        // 5. push local -> cloud on app start (WorkManager waits until the device is online)
//        SyncScheduler.scheduleSync(this)

        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        val wmbPreference = PreferenceManager.getDefaultSharedPreferences(this)
        val isFirstRun = wmbPreference.getBoolean("FIRSTRUN", true)
        val mainActivity = MainActivity()  // Replace this with a valid reference to your main activity
        val observer = AppLifecycleObserver(mainActivity)

        ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
        //runUpdateTotalAfterDiscountWorker()
        //updateSummaryProductId()
        // removeDuplicatesTransSum()
        // if (isFirstRun) {
        //scheduleOneTimeMigrateDB()
        //scheduleOneTimeUpdateMerkWarna()
        // markFirstRunCompleted() // Set the flag after scheduling
        //}
        //runUpdateTotalAfterDiscountWorker()
        // scheduleUpdateProductCapitalWorker1()

        Log.d(tag, "MyApplication.onCreate finished")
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

    private fun updateSummaryProductId() {
        val workManager = WorkManager.getInstance(this)

        // Create a OneTimeWorkRequest for the worker
        val workRequest = OneTimeWorkRequestBuilder<UpdateSummaryProductIdWorker>()
            .setInitialDelay(1, TimeUnit.SECONDS) // Optional: Adjust delay if needed
            .build()

        // Enqueue unique work, ensuring it runs only once
        workManager.enqueueUniqueWork(
            "UpdateCustomerIdWorker",
            ExistingWorkPolicy.KEEP, // This ensures the worker runs only once
            workRequest
        )
    }
}