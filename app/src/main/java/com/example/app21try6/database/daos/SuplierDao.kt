package com.example.app21try6.database.daos

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.app21try6.database.models.BrandProductModel
import com.example.app21try6.database.models.PurchaseExpenseRow
import com.example.app21try6.database.models.PurchaseOrderRaw
import com.example.app21try6.database.tables.DiscountTable
import com.example.app21try6.database.tables.SuplierTable
import com.example.app21try6.stock.brandstock.StockCategoryModel

@Dao
interface SuplierDao {
    @Insert
    suspend fun insert(list: List<SuplierTable>)

    @Insert
    suspend fun insert(suplierTable: SuplierTable)

    @Update
    suspend fun update(suplierTable: SuplierTable)

    @Query("DELETE  FROM suplier_table WHERE id=:id ")
    suspend fun delete(id:Long)

    @Query("UPDATE suplier_table SET is_deleted = 1, needs_syncs = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)



    @Query("SELECT suplierName FROM suplier_table WHERE is_deleted = 0")
    fun getAllSuplier():LiveData<List<String>>

    @Query("SELECT id  FROM suplier_table WHERE suplierName =:name AND is_deleted = 0")
    suspend fun getSuplierIdByName(name:String?):Long

    @Query("SELECT suplierName FROM suplier_table WHERE id =:id AND is_deleted = 0")
    suspend fun getSuplierNameById(id:Long?):String?

    @Query("SELECT id FROM suplier_table WHERE suplierName =:name AND is_deleted = 0")
    suspend fun getSuplierIdbyName(name:String):Long?


    
    @Query("SELECT * FROM suplier_table WHERE is_deleted = 0 ")
    fun selectAllSuplierTable(): List<SuplierTable>

    @Query("SELECT " +
            "suplierName as categoryName, " +
            "id as id " +
            "FROM suplier_table WHERE is_deleted=0 ")
    fun selectAllSuplierTableAsModel(): LiveData<List<StockCategoryModel>>

    @Query(
        """
        SELECT
            s.sPCloudId AS subId,
            s.productCloudId AS productId,
            s.sub_name AS subName,
            p.product_name as productName,
            c.category_name as categoryName,
            (
                COALESCE((SELECT SUM(d.batchCount * d.net)
                          FROM detail_warna_table d
                          WHERE d.sPCloudId = s.sPCloudId AND d.is_deleted = 0), 0)
                +
                COALESCE((SELECT SUM(m.net)
                          FROM merchandise_table m
                          WHERE m.sPCloudId = s.sPCloudId), 0)
            ) AS totalNet,
            p.default_net AS defaultNet,
            COALESCE((SELECT SUM(t.qty * t.unit_qty)
                      FROM trans_detail_table t
                      WHERE t.sPCloudId = s.sPCloudId
                        AND t.trans_detail_date >= :since30), 0) AS totalSells30Days,
            COALESCE((SELECT SUM(t.qty * t.unit_qty)
                      FROM trans_detail_table t
                      WHERE t.sPCloudId = s.sPCloudId
                        AND t.trans_detail_date >= :since90), 0) AS totalSells90Days,
                        b.brand_name AS brandName,
                        c.category_name AS categoryName
        FROM product_table p
        INNER JOIN sub_table s ON s.productCloudId = p.productCloudId
        LEFT JOIN brand_table b ON b.brandCloudId = p.brand_code
        LEFT JOIN category_table c ON c.categoryCloudId = b.cath_code
        WHERE p.suplier_id = :suplierId
        ORDER BY p.product_name, s.sub_name
        """
    )
    suspend fun getPurchaseOrderRaw(
        suplierId: Long,
        since30: String,
        since90: String
    ): List<PurchaseOrderRaw>




    @Query("SELECT * FROM suplier_table WHERE is_deleted = 0")
    suspend fun getAllSuppliers(): List<SuplierTable>




    @Query("SELECT * FROM suplier_table WHERE needs_syncs = 1")
    suspend fun getAllNeedsSync(): List<SuplierTable>

    @Query("UPDATE suplier_table SET needs_syncs = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markAsSynced(id: Long, updatedAt: Long)



    @Upsert
    fun upsertFromCloud(suplier: SuplierTable)

    @Query("SELECT * FROM suplier_table WHERE id = :id  AND is_deleted = 0 LIMIT 1")
    suspend fun getById(id: Long): SuplierTable?

}