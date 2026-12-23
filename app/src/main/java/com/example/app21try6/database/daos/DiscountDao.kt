package com.example.app21try6.database.daos

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.app21try6.database.tables.CustomerTable
import com.example.app21try6.database.tables.DiscountTable
import com.example.app21try6.statement.DiscountAdapterModel

@Dao
interface DiscountDao {
    @Insert
    fun insert(discountTable: DiscountTable)
    @Update
    fun update(discountTable: DiscountTable)

    @Query("SELECT " +
            "discountId as id," +
            "discountName as discountName, " +
            "discountType as discountType, " +
            "minimumQty as minimumQty, " +
            "discountValue as discountValue, " +
            "custLocation as custLocation " +
            "FROM discount_table " +
            "WHERE is_deleted = 0"
            )
    fun getAllDiscount():LiveData<List<DiscountAdapterModel>>

    @Query("""
        UPDATE discount_table
        SET discountCloudId =:cloudId
        WHERE discountId=:id
    """)
    fun assignDiscountCloudID(cloudId:Long,id:Int)
    
    @Query("SELECT * FROM discount_table WHERE is_deleted = 0")
    fun selectAllDiscountTable(): List<DiscountTable>


    @Query("SELECT * FROM discount_table WHERE is_deleted = 0")
    fun getAllDiscountList():List<DiscountTable>
    @Query("SELECT discountName FROM discount_table WHERE is_deleted = 0")
    fun getAllDiscountName():LiveData<List<String>>
    @Query("SELECT discountName FROM discount_table WHERE discountId =:id AND is_deleted = 0")
    fun getDiscountNameById(id: Long?):String?
    @Query("SELECT discountId FROM discount_table WHERE discountName =:name AND is_deleted = 0")
    fun getDiscountIdByName(name:String):Long?
    @Query("DELETE  FROM discount_table WHERE discountId =:id ")
    fun delete(id:Long)

    @Query("SELECT * FROM discount_table WHERE needs_syncs = 1")
    suspend fun getAllNeedsSync(): List<DiscountTable>

    @Query("UPDATE discount_table SET needs_syncs = 0 WHERE discountId = :id AND updatedAt = :updatedAt")
    suspend fun markAsSynced(id: Long, updatedAt: Long)

    @Query("SELECT updatedAt FROM discount_table WHERE discountId = :id")
    suspend fun getUpdatedAt(id: Long): Long?

    @Query("UPDATE discount_table SET is_deleted = 1, needs_syncs = 1, updatedAt = :now WHERE discountId = :id")
    suspend fun softDelete(id: Long, now: Long)

    @Upsert
    suspend fun upsertFromCloud(category: DiscountTable)
    @Query("SELECT * FROM discount_table WHERE discountId = :id LIMIT 1")
    suspend fun getById(id: Long): DiscountTable?
}