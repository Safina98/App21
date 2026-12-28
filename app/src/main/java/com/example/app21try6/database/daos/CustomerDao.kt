package com.example.app21try6.database.daos

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.app21try6.database.tables.CustomerTable
import com.example.app21try6.database.tables.Product
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    @Insert
    fun insert(customerTable: CustomerTable)

    @Update
    fun update(customerTable: CustomerTable)

    @Delete
    fun delete(customerTable: CustomerTable)

    @Query("""
        UPDATE customer_table
        SET customerCloudId =:cloudId
        WHERE custId=:id
    """)
    fun assignCustomerCloudID(cloudId:Long,id:Int)
    
    @Query("SELECT * FROM customer_table WHERE is_deleted = 0")
    fun selectAllCustomerTable(): List<CustomerTable>

    @Query("SELECT customerBussinessName FROM customer_table WHERE is_deleted = 0")
    fun selectAllCustomerNameList(): List<String>

    @Query("SELECT customerPhoneNumber FROM customer_table WHERE custId = :id AND is_deleted = 0")
    fun getCustomerPhoneNumber(id:Long?):String


    @Query("SELECT custId FROM customer_table WHERE customerBussinessName=:name AND is_deleted = 0")
    fun getIdByName(name:String):Long?

    @Query("SELECT * FROM customer_table WHERE customerBussinessName=:id AND is_deleted = 0")
    fun getCustomerByName(id:String): CustomerTable?

    @Query("SELECT * FROM customer_table WHERE is_deleted = 0")
    fun allCustomer():LiveData<List<CustomerTable>>

    @Query("SELECT * FROM customer_table WHERE is_deleted = 0")
    fun allCustomerFlow(): Flow<List<CustomerTable>>



    @Query("SELECT * FROM customer_table WHERE needs_syncs = 1")
    suspend fun getAllNeedsSync(): List<CustomerTable>

    @Query("UPDATE customer_table SET needs_syncs = 0 WHERE custId = :id AND updatedAt = :updatedAt")
    suspend fun markAsSynced(id: Long, updatedAt: Long)

    @Query("SELECT updatedAt FROM customer_table WHERE custId = :id")
    suspend fun getUpdatedAt(id: Long): Long?

    @Upsert
    suspend fun upsertFromCloud(customer: CustomerTable)

    @Query("UPDATE customer_table SET is_deleted = 1, needs_syncs = 1, updatedAt = :now WHERE custId = :id")
    suspend fun softDelete(id: Long, now: Long)
}