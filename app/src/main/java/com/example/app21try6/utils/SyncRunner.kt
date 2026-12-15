package com.example.app21try6.utils

import android.content.Context
import android.util.Log
import com.example.app21try6.database.VendibleDatabase
import com.example.app21try6.database.cloud.RealtimeDatabaseSync
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single entry point for pushing local changes to Firebase.
 *
 * - Repositories call requestSync() after every local write. It never blocks and never throws.
 * - If the push fails, the job is handed to WorkManager (SyncScheduler), which retries when online.
 * - Only one sync runs at a time. A request that arrives mid-sync makes it run again.
 */
object SyncRunner {
    private val TAG = RealtimeDatabaseSync.TAG
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val dirty = AtomicBoolean(false)

    private fun buildManager(context: Context): SyncManager {
        RealtimeDatabaseSync.init(context)
        val db = VendibleDatabase.getInstance(context)
        return SyncManager(
            categoryDao = db.categoryDao,
            brandDao = db.brandDao,
            suplierDao = db.suplierDao,
            discountDao = db.discountDao,
            productDao = db.productDao,
            subProductDao = db.subProductDao,
            rdbSync = RealtimeDatabaseSync
        )
    }

    /** Fire and forget. Safe to call from anywhere, any thread. */
    fun requestSync(context: Context) {
        val app = context.applicationContext
        dirty.set(true)
        scope.launch { drain(app) }
    }

    private suspend fun drain(app: Context) {
        if (!mutex.tryLock()) {
            // another sync is running, it will see the dirty flag and loop again
            return
        }
        var failed = false
        try {
            while (dirty.getAndSet(false)) {
                Log.d(TAG, "SyncRunner: pushing local changes")
                buildManager(app).syncAllUnsyncedData()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
            dirty.set(false)
            Log.e(TAG, "SyncRunner: push failed, handing over to WorkManager: ${e.message}", e)
            SyncScheduler.scheduleSync(app)
        } finally {
            mutex.unlock()
        }
        // a request may have arrived between the last loop check and the unlock
        if (!failed && dirty.get()) scope.launch { drain(app) }
    }

    /** Used by MasterSyncWorker. Throws on failure so the worker can return Result.retry(). */
    suspend fun syncOnce(context: Context) {
        mutex.withLock {
            buildManager(context.applicationContext).syncAllUnsyncedData()
        }
    }
}