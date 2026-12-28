package com.example.app21try6.database.repositories

import android.app.Application
import androidx.lifecycle.LiveData
import androidx.work.impl.utils.IdGenerator
import com.example.app21try6.database.VendibleDatabase
import com.example.app21try6.database.models.BrandProductModel
import com.example.app21try6.database.models.DetailMerchandiseModel
import com.example.app21try6.database.models.ExportStockPriceModel
import com.example.app21try6.database.models.SelectableItem
import com.example.app21try6.database.models.SubWithPriceModel
import com.example.app21try6.database.tables.Brand
import com.example.app21try6.database.tables.Category
import com.example.app21try6.database.tables.DetailWarnaTable
import com.example.app21try6.database.tables.InventoryLog
import com.example.app21try6.database.tables.InventoryPurchase
import com.example.app21try6.database.tables.MerchandiseRetail
import com.example.app21try6.database.tables.Product
import com.example.app21try6.database.tables.SubProduct
import com.example.app21try6.database.tables.TransactionDetail
import com.example.app21try6.firebase.SyncManager
import com.example.app21try6.firebase.SyncNodes
import com.example.app21try6.stock.brandstock.ExportModel
import com.example.app21try6.stock.brandstock.StockCategoryModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.UUID

class StockRepositories(private val application: Application) {


    private val db = VendibleDatabase.getInstance(application)
    private val categoryDao = db.categoryDao
    private val brandDao = db.brandDao
    private val productDao = db.productDao
    private val subProductDao = db.subProductDao
    private val detailWarnaDao = db.detailWarnaDao









    //category rv data
    fun getCategoryModelLiveData(): LiveData<List<StockCategoryModel>> {
        return categoryDao.getCategoryModelList()
    }

    //spinner catogory entires
    fun getCategoryNameLiveData(): LiveData<List<String>> {
        return categoryDao.getName()
    }

    suspend fun getCategoryById(id: Long): Category? {
        return withContext(Dispatchers.IO) {
            categoryDao.getById(id)
        }
    }

    //get exported data
    fun getExportedStockData(): LiveData<List<ExportModel>> {
        return brandDao.getExportedData()
    }

    suspend fun getCategoryNameListWithAll(): List<String> {
        return withContext(Dispatchers.IO) {
            val list = categoryDao.getAllCategoryName()
            val modifiedList = listOf(
                "ALL",
                "Semua kecuali barang kecil"
            ) + list // Create a new list with the added value
            modifiedList // Return the modified list
        }
    }

    // get category id by category name
    suspend fun getCategoryIdByName(id: String): Long {
        return withContext(Dispatchers.IO) {
            categoryDao.getCategoryId(id)
        }
    }

    suspend fun getCategoryIdByBrandId(brandId: Long?): Long? {
        return withContext(Dispatchers.IO) {
            brandDao.getCtgIdByBrandId(brandId)
        }
    }

    // ------------------------------ Category ------------------------------
    suspend fun insertCategory(category: Category) {
        withContext(Dispatchers.IO) {
            category.needsSyncs = 1
            category.isDeleted = false
            category.updatedAt= System.currentTimeMillis()
            categoryDao.insert(category)
        }
        SyncManager.requestUpload(SyncNodes.CATEGORY)
    }

    suspend fun updateCategory(category: Category) {
        withContext(Dispatchers.IO) {
            category.needsSyncs =1
            category.updatedAt= System.currentTimeMillis()
            categoryDao.update(category)
        }
        SyncManager.requestUpload(SyncNodes.CATEGORY)
    }

    //delete category by id (soft delete, children included)
    suspend fun deleteCategory(id: Long) {
        withContext(Dispatchers.IO) {
            //categoryDao.delete(id)
            categoryDao.softDelete(id,System.currentTimeMillis())
        }
        SyncManager.requestUpload(SyncNodes.CATEGORY)

    }


    ////////////////////////////////////////Brand////////////////////////////////////////////////////////

    suspend fun insertBrand(brand: Brand) {
        withContext(Dispatchers.IO) {
            brandDao.insert(brand)
        }
    }

    // get brand recycler view data by categoryId
    suspend fun getBrandByCategoryId(id: Long): List<BrandProductModel> {
        return withContext(Dispatchers.IO) { brandDao.getBrandModelByCatId(null) }
    }

    suspend fun getAllBrand(): List<Brand> {
        return withContext(Dispatchers.IO) { brandDao.getAllBrand() }
    }

    fun getBrandNameListByCategoryName(): LiveData<List<String>> {
        return brandDao.getBrandNameListByCatName()
    }

    //update brand
    suspend fun updateBrand(brand: Brand) {
        withContext(Dispatchers.IO) {
            brand.needsSyncs = 1
            brandDao.update(brand)
        }
        //pushToCloud()
    }

    //delete brand (soft delete, products and sub products included)
    suspend fun deleteBrand(id: Long) {
      brandDao.deleteBrand(id)
    }

    //get brand id by product id
    suspend fun getBrandIdByProductId(productId: Long?): Long? {
        return withContext(Dispatchers.IO) { productDao.getBrandIdByProductId(productId) }
    }

    suspend fun getBrandIdByName(name: String): Long? {
        return withContext(Dispatchers.IO) { brandDao.getBrandIdbyName(name) }
    }

    suspend fun getBrandNameyId(id: Long): String {
        return withContext(Dispatchers.IO) { brandDao.getBrandNameById(id) }
    }

    //////////////////////////////////////Product///////////////////////////////////////
    //get product recyclerview data
    suspend fun getProductModel(brandId: Long?): List<BrandProductModel> {
        return withContext(Dispatchers.IO) {
            productDao.getAll(brandId)
        }
    }

    suspend fun getProductById(id: Long): Product? {
        return withContext(Dispatchers.IO) { productDao.getProductById(id) }
    }

    suspend fun getProductBySubId(subId: Long): Product? {
        return withContext(Dispatchers.IO) {
            subProductDao.getProduct(subId)
        }
    }

    fun getProductLiveDataByCategoryId(id: Long): LiveData<List<Product>> {
        return productDao.getCategoriedProduct(id)
    }

    suspend fun getProductListByCategoryId(categoryCloudId: Long?): List<Product> {
        return withContext(Dispatchers.IO) {
            productDao.getProductByCategory(categoryCloudId)
        }
    }

    suspend fun getESPModel(): List<ExportStockPriceModel> {
        return withContext(Dispatchers.IO) {
            productDao.selectESPModel()
        }
    }

    suspend fun getProductNameListByCategoryName(name: String): List<String> {
        return withContext(Dispatchers.IO) {
            val list = productDao.getProductNameByCategoryName(name)
            val modifiedList =
                listOf("ALL", "Sub Product") + list // Create a new list with the added value
            modifiedList // Return the modified list
        }
    }

    suspend fun getSPNameListByProductName(name: String): List<String> {
        return withContext(Dispatchers.IO) {
            val list = subProductDao.getSpNameListByProductName(name)
            val modifiedList = listOf("ALL") + list // Create a new list with the added value
            modifiedList // Return the modified list
        }
    }

    fun getAllProduct(): LiveData<List<Product>> {
        return productDao.getAllProduct()
    }

    //get product id by sub  id
    suspend fun getProdutIdBySubId(subId: Long): Long? {
        return withContext(Dispatchers.IO) { subProductDao.getProductIdBySubId(subId) }
    }

    suspend fun updateProduct(product: Product) {
        withContext(Dispatchers.IO) {
            productDao.update(product)
        }

    }


    suspend fun deleteProduct(id: Long) {
        withContext(Dispatchers.IO) {
            productDao.delete(id)
        }

    }

    suspend fun insertProduct(product: Product) {
        withContext(Dispatchers.IO) {
            productDao.insert(product)
        }
    }

    suspend fun getBProductNameListBySuplierName(suplierName: String): List<SelectableItem>? {
        return withContext(Dispatchers.IO) { productDao.getProductBySuplierName(suplierName) }
    }

    ////////////////////////////////////////////////SubProduct//////////////////////////////////////////
    fun getSubProductLiveData(id: Long?, brandId: Long?): LiveData<List<SubProduct>> {
        return subProductDao.getAll(id, brandId)
    }

    fun getSubProductWithPrice(query: String): LiveData<List<SubWithPriceModel>?> {
        return subProductDao.getSubProductWithPrice(query)
    }

    suspend fun updateSubProduct(subProduct: SubProduct) {
        withContext(Dispatchers.IO) {
            subProduct.needsSyncs = 1
            subProductDao.update(subProduct)
        }
        //pushToCloud()
    }

    suspend fun deleteSubProduct(subProduct: SubProduct) {
        withContext(Dispatchers.IO){
            subProductDao.delete(subProduct.sPCloudId)
        }
    }

    suspend fun insertSubProduct(subProduct: SubProduct) {
        withContext(Dispatchers.IO) {
            subProductDao.insert(subProduct)
        }
    }

    suspend fun updateSubName(subProduct: SubProduct) {
        withContext(Dispatchers.IO) {

            subProductDao.updateSubProductAndTransDetail(subProduct)
        }

    }

    // is_checked is UI state; this bulk update intentionally does not trigger a sync
    suspend fun uncheckedAllSubs() {
        withContext(Dispatchers.IO) {
            subProductDao.unchecked_allCheckbox()
        }
    }

    suspend fun getsubProductById(spId: Long): SubProduct {
        return withContext(Dispatchers.IO) {
            subProductDao.getSubProductBySubId(spId)
        }
    }

    //////////////////////////////////////Detail Warna////////////////////////////////////////////////
    // NOT changed in this step: detail_warna and merchandise are not part of SyncManager yet.

    suspend fun getDetailWarnaList(id: Long): List<DetailMerchandiseModel> {
        return withContext(Dispatchers.IO) {
            detailWarnaDao.getDetailWarnaBySubId(id)
        }
    }

    suspend fun insertDetailWarna(detailWarnaTable: DetailWarnaTable, inventoryLog: InventoryLog) {
        withContext(Dispatchers.IO) {
            detailWarnaDao.insertDetailWarnaAndLog(detailWarnaTable, inventoryLog)

        }
    }

    suspend fun updateDetailWarna(
        detailWarnaTable: DetailWarnaTable,
        inventoryLog: InventoryLog,
        merchandiseRetail: MerchandiseRetail?
    ) {
        withContext(Dispatchers.IO) {
            detailWarnaTable.needsSyncs = 1
            detailWarnaDao.updateDetailWarnaAndInsertLog(
                detailWarnaTable,
                inventoryLog,
                merchandiseRetail
            )
        }
    }

    suspend fun updateDetailWarna(
        detailWarnaTable: DetailWarnaTable,
        inventoryLog: InventoryLog,
        merchandiseRetailList: List<MerchandiseRetail?>
    ) {
        withContext(Dispatchers.IO) {
            detailWarnaDao.updateDetailWarnaAndInsertLog(
                detailWarnaTable,
                inventoryLog,
                merchandiseRetailList
            )

        }
    }

    suspend fun deleteDetailWarna(
        detailWarnaTable: DetailWarnaTable,
        inventoryLog: InventoryLog,
        merchandiseRetail: MerchandiseRetail?
    ) {
        withContext(Dispatchers.IO) {

            detailWarnaDao.deleteDetailWarnaAndInsertLog(
                detailWarnaTable,
                inventoryLog,
                merchandiseRetail
            )

        }
    }

    suspend fun deleteDetailWarna(
        detailWarnaTable: DetailWarnaTable,
        inventoryLog: InventoryLog,
        merchandiseRetailList: List<MerchandiseRetail?>
    ) {
        withContext(Dispatchers.IO) {

            detailWarnaDao.deleteDetailWarnaAndInsertLog(
                detailWarnaTable,
                inventoryLog,
                merchandiseRetailList
            )

        }
    }
    suspend fun insertDetailWarnaFromPurchase(
        inventoryPurchases: List<InventoryPurchase>?,
        date: Date,
        expenseId: Long
    ) = runCatching {
        withContext(Dispatchers.IO) {
            val logList = mutableListOf<InventoryLog>()
            val detailWarnaList = mutableListOf<DetailWarnaTable>()
            inventoryPurchases?.forEach { purchase ->
                if (purchase.status != "DISCOUNT") {
                    val detailWarnaTable = DetailWarnaTable()
                    detailWarnaTable.sPCloudId = purchase.sPCloudId!!
                    detailWarnaTable.batchCount = purchase.batchCount
                    detailWarnaTable.net = purchase.net
                    detailWarnaTable.ref = UUID.randomUUID().toString()
                    detailWarnaTable.dWCloudId = com.example.app21try6.utils.IdGenerator.next()
                    detailWarnaTable.needsSyncs = 1
                    detailWarnaTable.date = date
                    detailWarnaTable.expenseId = expenseId
                    detailWarnaList.add(detailWarnaTable)

                    val inventoryLog = InventoryLog()
                    inventoryLog.id = com.example.app21try6.utils.IdGenerator.next()
                    inventoryLog.detailWarnaRef = detailWarnaTable.ref
                    inventoryLog.sPCloudId = purchase.sPCloudId
                    inventoryLog.productCloudId = getProdutIdBySubId(purchase.sPCloudId!!)
                    inventoryLog.brandId = getBrandIdByProductId(inventoryLog.productCloudId)
                    inventoryLog.barangLogDate = date
                    inventoryLog.barangLogRef = UUID.randomUUID().toString()
                    inventoryLog.isi = purchase.net
                    inventoryLog.pcs = purchase.batchCount.toInt()
                    inventoryLog.barangLogKet = "MASUK"
                    inventoryLog.iLCloudId = com.example.app21try6.utils.IdGenerator.next()
                    inventoryLog.needsSyncs = 1
                    inventoryLog.expenseId = expenseId

                    logList.add(inventoryLog)
                }
            }
            detailWarnaDao.insertDetailWarnaAndLogList(detailWarnaList, logList, expenseId)
        }
    }

    suspend fun deleteDetailWarnaBySubId(subId: Long) {
        withContext(Dispatchers.IO) {
            detailWarnaDao.deleteDetailWarnaBySubId(subId)
        }
    }
    suspend fun selectRetailBySumId(subId: Long): List<DetailMerchandiseModel>? {
        return withContext(Dispatchers.IO) {
            detailWarnaDao.getRetaiBySubId(subId)
        }
    }
    suspend fun deleteRetail(id: Long) {
        withContext(Dispatchers.IO) {
            val mRTable = detailWarnaDao.selectMerchandiseById(id)


            detailWarnaDao.deleteMerchandise(id)

//

        }
    }

    suspend fun updateDetailRetail(merchandiseRetail: MerchandiseRetail) {
        withContext(Dispatchers.IO) {
            merchandiseRetail.needsSyncs = 1
            detailWarnaDao.updateRetail(merchandiseRetail)

            detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)

        }
    }

    suspend fun updateDetaiAndlRetail(
        merchandiseRetail: MerchandiseRetail,
        transactionDetail: TransactionDetail
    ) {
        withContext(Dispatchers.IO) {
            merchandiseRetail.needsSyncs = 1
            transactionDetail.needsSyncs = 1
            detailWarnaDao.updateTransDetailAndRetail(merchandiseRetail, transactionDetail)
            detailWarnaDao.markTransactionDetailAsSynced(transactionDetail.tDCloudId)

            detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)
        }
    }

    suspend fun isDetailWarnaExist(subId: Long, net: Double): DetailWarnaTable? {
        return withContext(Dispatchers.IO) {
            detailWarnaDao.getDetailBySubIdAndNet(subId, net)
        }
    }

    ////////////////////////////CSV///////////////////////////////////////////////////
    suspend fun insertCSVBatch(tokensList: List<List<String>>) {
        categoryDao.performTransaction {
            val batchSize = 100 // Define your batch size here
            for (i in 0 until tokensList.size step batchSize) {
                val batch = tokensList.subList(i, minOf(i + batchSize, tokensList.size))
                insertBatch(batch)
            }
        }
        // push whatever the import created (see the note about CSV IDs below)
        //pushToCloud()
    }

    private suspend fun insertBatch(batch: List<List<String>>) {
        batch.forEach { tokens ->
            insertCSVN(tokens)
        }
    }

    private suspend fun insertCSVN(token: List<String>) {
        val product = Product(
            product_name = token[2].uppercase().trim(),
            product_price = token[3].toInt(),
            bestSelling = token[4] == "TRUE",
            product_capital = token[13].toInt(),
            default_net = token.getOrNull(14)?.toDoubleOrNull() ?: 0.0,
            alternate_capital = token.getOrNull(15)?.toDoubleOrNull() ?: 0.0,
            alternate_price = token.getOrNull(16)?.toDoubleOrNull() ?: 0.0,
            suplierId = null
        )

        val subProduct = SubProduct(
            sub_name = token[5].uppercase().trim(),
            roll_u = token[6].toInt()
        )

        val brandName = token[1].uppercase().trim()
        val categoryName = token[0].uppercase().trim()

        categoryDao.insertIfNotExist(categoryName)
        brandDao.insertIfNotExist(brandName, categoryName)
        productDao.insertIfNotExist(
            product.product_name, product.product_price, product.product_capital,
            product.default_net, product.alternate_capital, product.alternate_price,
            product.bestSelling, brandName
        )
        subProductDao.insertIfNotExist(
            subProduct.sub_name, subProduct.warna, subProduct.ket, subProduct.roll_u,
            product.product_name
        )
    }

    suspend fun markUnsycned() {
        withContext(Dispatchers.IO) {

        }
    }

}