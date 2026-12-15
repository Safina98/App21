package com.example.app21try6.database.daos

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.example.app21try6.database.models.BrandProductModel
import com.example.app21try6.database.models.BrandProductModelNew
import com.example.app21try6.database.models.ExportStockPriceModel
import com.example.app21try6.database.models.SelectableItem
import com.example.app21try6.database.tables.Product
import com.example.app21try6.database.tables.TransactionDetail

@Dao
interface ProductDao {
    @Upsert
    fun insert(product: Product)
    @Update
    fun update(product: Product)
    @Query("SELECT productCloudId as id,product_name as name,brand_code as parentId from product_table WHERE (:brandCloudId_ IS NULL OR brand_code = :brandCloudId_)")
    fun getAll(brandCloudId_:Long?): List<BrandProductModel>

    @Query("SELECT " +
            "p.productCloudId as id," +
            "p.product_name as name," +
            "p.brand_code as parentId, " +
            "b.brand_name as parentName "+
            "from product_table p JOIN brand_table b ON p.brand_code = b.brandCloudId " +
            "WHERE (:brandCloudId_ IS NULL OR brand_code = :brandCloudId_)")
    fun getBrandName(brandCloudId_:Long?): List<BrandProductModelNew>

    @Query("SELECT " +
            "productCloudId as id," +
            "product_name as productName," +
            "product_price as productPrice, " +
            "alternate_price as productAlternatePrice, " +
            "default_net as productNet," +
            "0 as isChecked, " +
            "0 as isRollChecked, " +
            "0 as isEnceranChecked " +
            "from product_table")
    fun selectESPModel(): List<ExportStockPriceModel>

    @Query("UPDATE product_table SET needs_syncs = 0 WHERE productCloudId = :cloudId")
    suspend fun markAsSynced(cloudId: Long)
// todo delete later


    @Transaction
    fun updateSubForeignKeysFromProduct() {
       // updateSubCathCodeFromProduct()
        //updateSubBrandCodeFromProduct()
    }
    //@Query("SELECT year as year_n,month as month_n,month_number as month_nbr, month as nama,day as day_n,day_name as day_name,SUM(total_income) as total FROM SUMMARY_TABLE  WHERE year = :year_  GROUP BY month ORDER BY month_nbr ASC")

    @Query("SELECT * FROM product_table WHERE productCloudId =:id")
    fun getProductById(id:Long):Product?


    @Query("SELECT brand_code FROM product_table WHERE productCloudId =:id")
    fun getBrandIdByProductId(id:Long?):Long?

    @Query("SELECT * FROM product_table p join brand_table b on p.brand_code = b.brandCloudId WHERE b.cath_code = :c_id_")
    fun getCategoriedProduct(c_id_:Long): LiveData<List<Product>>

    //@Query("SELECT * FROM product_table WHERE cath_code = :c_id_")
    @Query("SELECT * FROM product_table p join brand_table b on p.brand_code = b.brandCloudId WHERE :c_id_ IS NULL OR b.cath_code = :c_id_")
    fun getProductByCategory(c_id_: Long?): List<Product>

    @Query("""
        SELECT p.product_name FROM product_table p 
        join brand_table b on p.brand_code = b.brandCloudId
        JOIN category_table c ON b.cath_code = c.categoryCloudId
        WHERE c.category_name = :name
    """)
    fun getProductNameByCategoryName(name:String):List<String>


    @Query("SELECT * FROM product_table")
    fun getAllProduct(): LiveData<List<Product>>

    @Query("DELETE FROM product_table WHERE productCloudId= :id_")
    fun delete(id_:Long)

    @Query("INSERT INTO product_table (product_name,product_price,checkBoxBoolean,best_selling,product_capital,default_net,alternate_capital,alternate_price,brand_code) SELECT :product_name_ as product_name,:product_price_ as product_price, 0 as checkBoxBoolean,:best_selling_ as best_selling,:product_capital as product_capital,:defaultNet as default_net,:alternate_capital as alternate_capital,:alternate_price as alternate_price,(SELECT brandCloudId FROM brand_table WHERE brand_name = :brand_code_ limit 1) as brand_code WHERE NOT EXISTS (SELECT 1 FROM product_table WHERE product_name = :product_name_)")
    fun insertIfNotExist(product_name_:String,product_price_:Int, product_capital:Int,defaultNet:Double,alternate_capital:Double,alternate_price:Double,best_selling_:Boolean,brand_code_:String)



    @Query("SELECT productCloudId FROM product_table WHERE product_name=:name")
    fun getProductIdByProductName(name:String):Long


    @Query("""
    SELECT DISTINCT p.product_name AS name, 0 AS isChecked
    FROM product_table p
    INNER JOIN suplier_table s ON s.id = p.suplier_id
    WHERE s.suplierName = :suplierName
      AND p.is_deleted = 0
    ORDER BY p.product_name
""")
    fun getProductBySuplierName(suplierName: String): List<SelectableItem>?
    @Query("SELECT * FROM product_table WHERE needs_syncs = 1")
    suspend fun getAllNeedsSync(): List<Product>

    @Query("SELECT * FROM product_table WHERE brand_code = :brandId AND is_deleted = 0")
    suspend fun getProductsByBrandId(brandId: Long): List<Product>

    @Query("UPDATE product_table SET needs_syncs = 1")
    suspend fun markAllNeedsSync()
    @Query("UPDATE product_table SET is_deleted = 0")
    suspend fun markIsDeleted0()

}