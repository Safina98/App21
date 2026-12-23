package com.example.app21try6.database.daos

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.app21try6.database.tables.ExpenseCategory
import com.example.app21try6.stock.brandstock.CategoryModel

@Dao
interface ExpenseCategoryDao {
    @Insert
    fun insert(expenseCategory: ExpenseCategory)
    @Update
    fun update(expenseCategory: ExpenseCategory)
    @Query("DELETE FROM expense_category_table WHERE id=:id")
    fun delete(id: Long)
    @Query("SELECT expense_category_name FROM expense_category_table WHERE is_deleted = 0")
    fun getAllExpenseCategoryName():List<String>
    @Query("SELECT id AS id, expense_category_name AS categoryName FROM expense_category_table WHERE is_deleted = 0")
    fun getAllExpenseCategoryModel():LiveData<List<CategoryModel>>

    @Query("SELECT id FROM expense_category_table WHERE expense_category_name=:name")
    fun getECIdByName(name:String):Long?

    @Query("SELECT * FROM expense_category_table WHERE needs_syncs = 1")
    suspend fun getAllNeedsSync(): List<ExpenseCategory>

    @Query("UPDATE expense_category_table SET needs_syncs = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markAsSynced(id: Long, updatedAt: Long)

    @Query("SELECT updatedAt FROM expense_category_table WHERE id = :id")
    suspend fun getUpdatedAt(id: Long): Long?
    @Query("UPDATE expense_category_table SET is_deleted = 1, needs_syncs = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)

    @Upsert
    suspend fun upsertFromCloud(category: ExpenseCategory)
    
    @Query("SELECT * FROM expense_category_table ")
    fun selectAllExpenseCategoryTable(): List<ExpenseCategory>


}