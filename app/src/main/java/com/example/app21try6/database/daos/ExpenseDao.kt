package com.example.app21try6.database.daos

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.app21try6.database.models.BarChartModel
import com.example.app21try6.database.tables.Expenses
import com.example.app21try6.database.tables.TransactionSummary
import com.example.app21try6.statement.DiscountAdapterModel
import com.github.mikephil.charting.charts.BarChart
import java.util.Date

@Dao
interface ExpenseDao {
    @Insert
    fun insert(expenses: Expenses):Long

    @Query("SELECT * FROM expenses_table WHERE id=:id")
    fun getExpenseById(id:Long):Expenses
    @Update
    fun update(expenses: Expenses)

    @Query("UPDATE expenses_table SET expense_name=:newName WHERE id=:id")
    fun updateExpenseName(id:Long,newName:String)



    @Query(
        "SELECT " +
                "ec.expense_category_name AS label, " +
                "SUM(e.expense_ammount) AS value " +
                "FROM expenses_table e " +
                "JOIN expense_category_table ec ON e.expense_category_id = ec.id " +
                "WHERE ec.categoryType =:tipe " +
                " AND (:startDate IS NULL OR e.expense_date >= :startDate)" +
                "AND (:endDate IS NULL OR e.expense_date <= :endDate) "+
                "GROUP BY ec.id"
    )
    fun getHPPExpense(tipe:String,startDate:Date?,endDate:Date?): List<BarChartModel>

    @Query(
        "SELECT " +
                "SUM(e.expense_ammount) "+
                "FROM expenses_table e " +
                "JOIN expense_category_table ec ON e.expense_category_id = ec.id " +
                "WHERE ec.categoryType =:tipe " +
                "AND (:startDate IS NULL OR e.expense_date >= :startDate)" +
                "AND (:endDate IS NULL OR e.expense_date <= :endDate) "
    )
    fun getTotalHPP(tipe:String,startDate:Date?,endDate:Date?): Double?


    @Query("""
        SELECT e.id as id,  
            e.expense_name as expense_name,  
            e.expense_ammount as expense_ammount, 
            e.expense_date as date,  
            e.expense_ref as expense_ref,  
            ec.expense_category_name as expense_category_name
        FROM expenses_table e
          LEFT JOIN expense_category_table ec ON e.expense_category_id = ec.id
        WHERE (:ceId IS NULL OR e.expense_category_id = :ceId)
            AND(:selectedYear IS NULL OR strftime('%Y', e.expense_date) = :selectedYear)
          AND (:selectedMonth IS NULL OR strftime('%m', e.expense_date) = :selectedMonth)
          ORDER BY expense_date DESC
          LIMIT :limit OFFSET :offset
    """
    )
    suspend fun getAllExpense(selectedMonth: String?, selectedYear: String?, ceId:Int?,limit:Int,offset: Int): List<DiscountAdapterModel>

    @Query("""
    SELECT
        e.id AS id,
        e.expense_name AS expense_name,
        e.expense_ammount AS expense_ammount,
        e.expense_date AS date,
        e.expense_ref AS expense_ref,
        ec.expense_category_name AS expense_category_name
    FROM expenses_table e
    LEFT JOIN expense_category_table ec ON e.expense_category_id = ec.id
    WHERE (:ceId IS NULL OR e.expense_category_id = :ceId)
      AND (
            :name IS NULL
            OR e.expense_name LIKE '%' || :name || '%'
            OR EXISTS (
                SELECT 1 FROM inventory_purchase_table ip
                WHERE ip.expensesId = e.id
                  AND ip.subProductName LIKE '%' || :name || '%'
            )
      )
      AND (:selectedYear IS NULL OR strftime('%Y', e.expense_date) = :selectedYear)
      AND (:selectedMonth IS NULL OR strftime('%m', e.expense_date) = :selectedMonth)
    ORDER BY e.expense_date DESC, e.id DESC
    LIMIT :limit OFFSET :offset
""")
    fun getExpenseByQuery(name: String?, selectedMonth: String?,selectedYear: String?,ceId:Long?,limit:Int,offset: Int): List<DiscountAdapterModel>


    @Query("""
    SELECT SUM(e.expense_ammount)
    FROM expenses_table e
    WHERE (:ceId IS NULL OR e.expense_category_id = :ceId)
      AND (
            :name IS NULL
            OR e.expense_name LIKE '%' || :name || '%'
            OR EXISTS (
                SELECT 1 FROM inventory_purchase_table ip
                WHERE ip.expensesId = e.id
                  AND ip.subProductName LIKE '%' || :name || '%'
            )
      )
      AND (:selectedYear IS NULL OR strftime('%Y', e.expense_date) = :selectedYear)
      AND (:selectedMonth IS NULL OR strftime('%m', e.expense_date) = :selectedMonth)
""")
    fun getExpenseSum(name: String?, selectedMonth: String?, selectedYear: String?, ceId: Long?): Long?
    @Query("SELECT is_keeped FROM expenses_table WHERE id=:eId")
    fun getExpenseIsKeeped(eId:Long): LiveData<Boolean>
    @Query("DELETE FROM expenses_table WHERE id=:id")
    fun delete(id:Int)

    @Query("""
        UPDATE expenses_table
        SET expenseCloudId =:cloudId
        WHERE id=:id
    """)
    fun assignExpenseCloudID(cloudId:Long,id:Int)
    
    @Query("SELECT * FROM expenses_table")
    fun selectAllExpenseTable(): List<Expenses>
}