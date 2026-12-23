package com.example.app21try6.database.daos

import android.hardware.camera2.CameraExtensionSession.StillCaptureLatency
import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.example.app21try6.database.tables.Category
import com.example.app21try6.stock.brandstock.CategoryModel
import com.example.app21try6.stock.brandstock.StockCategoryModel

@Dao
interface CategoryDao {
    @Upsert
    fun insert(category: Category):Long
    @Update
    fun update(category: Category)
    @Query("DELETE FROM category_table WHERE categoryCloudId=:id")
    fun delete(id:Long)

    @Query("UPDATE category_table SET is_deleted = 1, needs_syncs = 1, updatedAt = :now WHERE categoryCloudId = :id")
    suspend fun softDelete(id: Long, now: Long)
    @Query("SELECT * FROM category_table WHERE categoryCloudId = :id AND is_deleted = 0 LIMIT 1")
    suspend fun getById(id: Long): Category?

    @Query("UPDATE category_table SET needs_syncs = 0 WHERE categoryCloudId = :cloudId")
    suspend fun markAsSynced(cloudId: Long)

    @Query("DELETE FROM category_table WHERE is_deleted = 1")
    fun deteleTheIsDeleted()

    @Query("SELECT categoryCloudId AS id, category_name AS categoryName FROM category_table WHERE is_deleted = 0")
    fun getCategoryModelList():LiveData<List<StockCategoryModel>>

    @Query("SELECT category_name FROM category_table WHERE is_deleted = 0")
    fun getName():LiveData<List<String>>


    @Query("SELECT category_name FROM category_table WHERE is_deleted = 0")
    fun getAllCategoryName():List<String>
    @Query("SELECT categoryCloudId FROM category_table WHERE category_name = :name")
    fun getCategoryId(name:String):Long

    @Query("INSERT INTO category_table(category_name) SELECT :cath_name_ WHERE NOT EXISTS (SELECT 1 FROM category_table WHERE category_name = :cath_name_)")
    fun insertIfNotExist(cath_name_:String)

    @Query("SELECT * FROM category_table WHERE needs_syncs = 1")
    suspend fun getAllNeedsSync(): List<Category>

    @Query("UPDATE category_table SET needs_syncs = 0 WHERE categoryCloudId = :id AND updatedAt = :updatedAt")
    suspend fun markAsSynced(id: Long, updatedAt: Long)

    @Query("SELECT updatedAt FROM category_table WHERE categoryCloudId = :id")
    suspend fun getUpdatedAt(id: Long): Long?

    @Upsert
    suspend fun upsertFromCloud(category: Category)


    @Transaction
    suspend fun performTransaction(block: suspend () -> Unit) {
        // Begin transaction
        try {
            block()
        } catch (e: Exception) {
            // Handle exceptions
            throw e
        }
    }
}