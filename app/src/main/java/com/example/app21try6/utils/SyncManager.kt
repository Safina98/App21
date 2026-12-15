package com.example.app21try6.utils

import android.util.Log
import com.example.app21try6.Constants
import com.example.app21try6.database.cloud.CategoryCloud
import com.example.app21try6.database.cloud.RealtimeDatabaseSync
import com.example.app21try6.database.cloud.UploadInventories
import com.example.app21try6.database.cloud.toCloud
import com.example.app21try6.database.daos.BrandDao
import com.example.app21try6.database.daos.CategoryDao
import com.example.app21try6.database.daos.DiscountDao
import com.example.app21try6.database.daos.ProductDao
import com.example.app21try6.database.daos.SubProductDao
import com.example.app21try6.database.daos.SuplierDao

class SyncManager(
    private val categoryDao: CategoryDao,
    private val brandDao: BrandDao,
    private val suplierDao: SuplierDao,
    private val discountDao: DiscountDao,
    private val productDao: ProductDao,
    private val subProductDao: SubProductDao,
    private val rdbSync: RealtimeDatabaseSync
) {
    private val TAG = RealtimeDatabaseSync.TAG
    private val uploader = UploadInventories()

    private class TableSync(val name: String, val push: suspend (deletePhase: Boolean) -> Unit)

    // ORDER MATTERS: parents first, children after.
    // category, brand, suplier, discount have no parents.
    // product needs brand + suplier + discount. sub_table needs product + discount.
    private val tables = listOf(
        TableSync("category") { syncCategories(it) },
        TableSync("brand") { syncBrands(it) },
        TableSync("suplier") { syncSupliers(it) },
        TableSync("discount") { syncDiscounts(it) },
        TableSync("product") { syncProducts(it) },
        TableSync("sub") { syncSubProducts(it) },
    )

    suspend fun syncAllUnsyncedData() {
        Log.d(TAG, "syncAllUnsyncedData START")
        // Phase 1: inserts and updates, parents first
        tables.forEach { it.push(false) }
        // Phase 2: deletes, children first (so a parent is never hard-deleted
        // locally before its children have been pushed as deleted)
        tables.asReversed().forEach { it.push(true) }
        Log.d(TAG, "syncAllUnsyncedData END")
    }

    // ------------------------------------------------------------------
    // Generic push. In the normal phase it handles non-deleted rows, in the
    // delete phase it handles soft-deleted rows. Failures are re-thrown so the
    // caller can fall back to WorkManager.
    // ------------------------------------------------------------------
    private suspend fun <T> pushRows(
        label: String,
        tableName: String,
        rows: List<T>,
        deletePhase: Boolean,
        idOf: (T) -> Long,
        isDeleted: (T) -> Boolean,
        toCloud: (T) -> Any,
        markSynced: suspend (Long) -> Unit,
        deleteLocal: suspend (Long) -> Unit
    ) {
        val pending = rows.filter { isDeleted(it) == deletePhase }
        if (pending.isEmpty()) return
        Log.d(TAG, "$label (${if (deletePhase) "delete" else "upsert"}): ${pending.size} rows need sync")

        for (row in pending) {
            val id = idOf(row)
            try {
                // Suspends until Firebase confirms the write (or fails / times out)
                rdbSync.uploadSuspended(
                    tableName = tableName,
                    cloudId = id.toString(),
                    cloudObject = toCloud(row)
                )
                if (deletePhase) {
                    // the cloud now has isDeleted = true, so it is safe to remove locally
                    Log.d(TAG, "$label: removing soft-deleted $id locally")
                    deleteLocal(id)
                } else {
                    markSynced(id)
                }
            } catch (e: Exception) {
                Log.e(TAG, "$label failed for $id: ${e.message}")
                throw e
            }
        }
    }

    private suspend fun syncCategories(deletePhase: Boolean) {
        pushRows(
            label = "syncCategories",
            tableName = Constants.TABLENAMES.CATEGORY,
            rows = categoryDao.getAllNeedsSync(),
            deletePhase = deletePhase,
            idOf = { it.categoryCloudId },
            isDeleted = { it.isDeleted },
            toCloud = { CategoryCloud(categoryName = it.category_name, isDeleted = it.isDeleted) },
            markSynced = { categoryDao.markAsSynced(it) },
            deleteLocal = { categoryDao.delete(it) }
        )
    }

    private suspend fun syncBrands(deletePhase: Boolean) {
        pushRows(
            label = "syncBrands",
            tableName = Constants.TABLENAMES.BRAND,
            rows = brandDao.getAllNeedsSync(),
            deletePhase = deletePhase,
            idOf = { it.brandCloudId },
            isDeleted = { it.isDeleted },
            toCloud = { uploader.convertBrandtoBrandCloud(it) },
            markSynced = { brandDao.markAsSynced(it) },
            deleteLocal = { brandDao.deleteBrand(it) }
        )
    }

    private suspend fun syncSupliers(deletePhase: Boolean) {
        pushRows(
            label = "syncSupliers",
            tableName = Constants.TABLENAMES.SUPLIER,
            rows = suplierDao.getAllNeedsSync(),
            deletePhase = deletePhase,
            idOf = { it.id },
            isDeleted = { it.isDeleted },
            toCloud = { it.toCloud() },
            markSynced = { suplierDao.markAsSynced(it) },
            deleteLocal = { suplierDao.deleteById(it) }
        )
    }

    // discountId is an Int, converted to Long here
    private suspend fun syncDiscounts(deletePhase: Boolean) {
        pushRows(
            label = "syncDiscounts",
            tableName = Constants.TABLENAMES.DISCOUNT,
            rows = discountDao.getAllNeedsSync(),
            deletePhase = deletePhase,
            idOf = { it.discountId.toLong() },
            isDeleted = { it.isDeleted },
            toCloud = { it.toCloud() },
            markSynced = { discountDao.markAsSynced(it.toInt()) },
            deleteLocal = { discountDao.deleteById(it.toInt()) }
        )
    }

    private suspend fun syncProducts(deletePhase: Boolean) {
        Log.d(TAG, "sync  product")
        pushRows(
            label = "syncProducts",
            tableName = Constants.TABLENAMES.PRODUCT,
            rows = productDao.getAllNeedsSync(),
            deletePhase = deletePhase,
            idOf = { it.productCloudId },
            isDeleted = { it.isDeleted },
            toCloud = { uploader.convertProductToProcuctClout(it) },
            markSynced = { productDao.markAsSynced(it) },
            deleteLocal = { productDao.delete(it) }
        )
    }

    private suspend fun syncSubProducts(deletePhase: Boolean) {
        pushRows(
            label = "syncSubProducts",
            tableName = Constants.TABLENAMES.SUB_PRODUCT,
            rows = subProductDao.getAllNeedsSync(),
            deletePhase = deletePhase,
            idOf = { it.sPCloudId },
            isDeleted = { it.isDeleted },
            toCloud = { uploader.convertSubProductToSubProductCloud(it) },
            markSynced = { subProductDao.markAsSynced(it) },
            deleteLocal = { subProductDao.delete(it) }
        )
    }

}