package com.example.app21try6.database.repositories

import android.app.Application
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.example.app21try6.Constants
import com.example.app21try6.Constants.TABLENAMES
import com.example.app21try6.database.VendibleDatabase
import com.example.app21try6.database.cloud.RealtimeDatabaseSync
import com.example.app21try6.database.cloud.UploadInventories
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
import com.example.app21try6.stock.brandstock.ExportModel
import com.example.app21try6.stock.brandstock.StockCategoryModel
import com.example.app21try6.utils.IdGenerator
import com.example.app21try6.utils.SyncRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.UUID

class StockRepositories(private val application: Application) {
    private val TAG = RealtimeDatabaseSync.TAG
    private val uploadInventory = UploadInventories()
    private val db = VendibleDatabase.getInstance(application)
    private val categoryDao = db.categoryDao
    private val brandDao = db.brandDao
    private val productDao = db.productDao
    private val subProductDao = db.subProductDao
    private val detailWarnaDao = db.detailWarnaDao

    // ------------------------------------------------------------------
    // Cloud push is always: local write (needsSyncs = 1) first, then this.
    // It never blocks and never throws; failures fall back to WorkManager.
    // ------------------------------------------------------------------
   // private fun pushToCloud() = SyncRunner.requestSync(application)

    // ------------------------------------------------------------------
    // Soft-delete helpers. Call them INSIDE db.withTransaction.
    // Children are marked deleted too, because the local ON DELETE CASCADE only
    // removes children locally; the cloud copies would stay behind.
    // ------------------------------------------------------------------
    private suspend fun markSubDeleted(sub: SubProduct) {
        subProductDao.update(sub.copy(isDeleted = true, needsSyncs = 1))
    }

    private suspend fun markProductTreeDeleted(product: Product) {
        subProductDao.getSubProductsByProductId(product.productCloudId)
            .forEach { markSubDeleted(it) }
        productDao.update(product.copy(isDeleted = true, needsSyncs = 1))
    }

    private suspend fun markBrandTreeDeleted(brand: Brand) {
        productDao.getProductsByBrandId(brand.brandCloudId).forEach { markProductTreeDeleted(it) }
        brandDao.update(brand.copy(isDeleted = true, needsSyncs = 1))
    }

    private suspend fun markCategoryTreeDeleted(category: Category) {
        brandDao.getBrandsByCategoryId(category.categoryCloudId)
            .forEach { markBrandTreeDeleted(it) }
        categoryDao.update(category.copy(isDeleted = true, needsSyncs = 1))
    }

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
            if (category.categoryCloudId == 0L) category.categoryCloudId = IdGenerator.next()
            category.needsSyncs = 1
            category.isDeleted = false
            categoryDao.insert(category)
        }
        //pushToCloud()
    }

    suspend fun updateCategory(category: Category) {
        withContext(Dispatchers.IO) {
            category.needsSyncs = 1
            categoryDao.update(category)
        }
        //pushToCloud()
    }

    //delete category by id (soft delete, children included)
    suspend fun deleteCategory(id: Long) {
        withContext(Dispatchers.IO) {
            val category = categoryDao.getById(id)
            if (category == null) {
                Log.w(TAG, "deleteCategory: $id not found")
                return@withContext
            }
            db.withTransaction { markCategoryTreeDeleted(category) }
        }
        //pushToCloud()
    }

    suspend fun deleteCategory(category: Category) {
        withContext(Dispatchers.IO) {
            db.withTransaction { markCategoryTreeDeleted(category) }
        }
        //pushToCloud()
    }

    ////////////////////////////////////////Brand////////////////////////////////////////////////////////

    suspend fun insertBrand(brand: Brand) {
        withContext(Dispatchers.IO) {
            if (brand.brandCloudId == 0L) brand.brandCloudId = IdGenerator.next()
            brand.needsSyncs = 1
            brand.isDeleted = false
            brandDao.insert(brand)
        }
        //pushToCloud()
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
        withContext(Dispatchers.IO) {
            val brand = brandDao.getBrandById(id)
            if (brand == null) {
                Log.w(TAG, "deleteBrand: $id not found")
                return@withContext
            }
            db.withTransaction { markBrandTreeDeleted(brand) }
        }
        //pushToCloud()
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
            Log.d(TAG, "update product repo")
            product.needsSyncs = 1
            productDao.update(product)
        }
        //pushToCloud()
    }

    //delete product (soft delete, sub products included)
    suspend fun deleteProduct(id: Long) {
        withContext(Dispatchers.IO) {
            val product = productDao.getProductById(id)
            if (product == null) {
                Log.w(TAG, "deleteProduct: $id not found")
                return@withContext
            }
            db.withTransaction { markProductTreeDeleted(product) }
        }
        //pushToCloud()
    }

    suspend fun insertProduct(product: Product) {
        withContext(Dispatchers.IO) {
            if (product.productCloudId == 0L) product.productCloudId = IdGenerator.next()
            product.needsSyncs = 1
            product.isDeleted = false
            productDao.insert(product)
        }
        //pushToCloud()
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
        withContext(Dispatchers.IO) {
            markSubDeleted(subProduct)
        }
        //pushToCloud()
    }

    suspend fun insertSubProduct(subProduct: SubProduct) {
        withContext(Dispatchers.IO) {
            if (subProduct.sPCloudId == 0L) subProduct.sPCloudId = IdGenerator.next()
            subProduct.needsSyncs = 1
            subProduct.isDeleted = false
            subProductDao.insert(subProduct)
        }
        //pushToCloud()
    }

    suspend fun updateSubName(subProduct: SubProduct) {
        withContext(Dispatchers.IO) {
            subProduct.needsSyncs = 1
            subProductDao.updateSubProductAndTransDetail(subProduct)
        }
        //pushToCloud()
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
            val dWCloud = UploadInventories().convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
            RealtimeDatabaseSync.upload(TABLENAMES.DETAIL_WARNA, dWCloud.cloudId, dWCloud)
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

            try {
                val dWCloud =
                    UploadInventories().convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
//                RealtimeDatabaseSync.uploadSuspended(
//                    tableName = Constants.TABLENAMES.DETAIL_WARNA,
//                    cloudId = detailWarnaTable.dWCloudId.toString(),
//                    cloudObject = dWCloud
//                )
                detailWarnaDao.markDetailWarnaAsSynced(detailWarnaTable.dWCloudId)
                val mRCLoud = UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(
                    merchandiseRetail!!
                )
//                RealtimeDatabaseSync.upload(
//                    tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
//                    cloudId = merchandiseRetail.mRCloudId.toString(),
//                    cloudObject = mRCLoud
//                )

                detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)

            } catch (e: Exception) {
                Log.w(
                    TAG,
                    "Upload failed for detailwarna ${detailWarnaTable.dWCloudId}: ${e.message}"
                )
                Log.w(
                    TAG,
                    "Upload failed for merchadise reteil ${merchandiseRetail?.mRCloudId}: ${e.message}"
                )
            }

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

            try {
                val dWCloud =
                    UploadInventories().convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
//                RealtimeDatabaseSync.uploadSuspended(
//                    tableName = Constants.TABLENAMES.DETAIL_WARNA,
//                    cloudId = detailWarnaTable.dWCloudId.toString(),
//                    cloudObject = dWCloud
//                )
                detailWarnaDao.markDetailWarnaAsSynced(detailWarnaTable.dWCloudId)

                merchandiseRetailList.forEach { merchandiseRetail ->
                    merchandiseRetail?.mRCloudId = IdGenerator.next()

                    val mRCLoud =
                        UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(
                            merchandiseRetail!!
                        )
//                    RealtimeDatabaseSync.upload(
//                        tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
//                        cloudId = merchandiseRetail.mRCloudId.toString(),
//                        cloudObject = mRCLoud
//                    )
                    Log.i(TAG, "MerchandiseRetail $mRCLoud")
                    delay(1)

                    detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)
                }

            } catch (e: Exception) {
                Log.w(
                    TAG,
                    "Upload failed for detailwarna ${detailWarnaTable.dWCloudId}: ${e.message}"
                )
                Log.w(
                    TAG,
                    "Upload failed for merchadise reteil ${merchandiseRetailList}: ${e.message}"
                )
            }

        }
    }

    suspend fun deleteDetailWarna(
        detailWarnaTable: DetailWarnaTable,
        inventoryLog: InventoryLog,
        merchandiseRetail: MerchandiseRetail?
    ) {
        withContext(Dispatchers.IO) {
            val softDeleteddW = detailWarnaTable.copy(isDeleted = true, needsSyncs = 1)
            detailWarnaDao.deleteDetailWarnaAndInsertLog(
                softDeleteddW,
                inventoryLog,
                merchandiseRetail
            )
            val cloudObject = uploadInventory.convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
            cloudObject.isDeleted = true

//            RealtimeDatabaseSync.uploadSuspended(
//                tableName = Constants.TABLENAMES.DETAIL_WARNA,
//                cloudId = detailWarnaTable.dWCloudId.toString(),
//                cloudObject = cloudObject
//            )
//            val mRCLoud =
//                uploadInventory.convertMerchandiseRetailToMerchandiseRetailCloud(merchandiseRetail!!)
//            RealtimeDatabaseSync.upload(
//                tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
//                cloudId = merchandiseRetail.mRCloudId.toString(),
//                cloudObject = mRCLoud
//            )
//            detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)
        }
    }

    suspend fun deleteDetailWarna(
        detailWarnaTable: DetailWarnaTable,
        inventoryLog: InventoryLog,
        merchandiseRetailList: List<MerchandiseRetail?>
    ) {
        withContext(Dispatchers.IO) {
            val softDeleteddW = detailWarnaTable.copy(isDeleted = true, needsSyncs = 1)
            detailWarnaDao.deleteDetailWarnaAndInsertLog(
                softDeleteddW,
                inventoryLog,
                merchandiseRetailList
            )
            val cloudObject = uploadInventory.convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
            cloudObject.isDeleted = true

//            RealtimeDatabaseSync.uploadSuspended(
//                tableName = Constants.TABLENAMES.DETAIL_WARNA,
//                cloudId = detailWarnaTable.dWCloudId.toString(),
//                cloudObject = cloudObject
//            )
//            merchandiseRetailList.forEach { merchandiseRetail ->
//                merchandiseRetail?.mRCloudId = IdGenerator.next()
//                val mRCLoud = UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(
//                    merchandiseRetail!!
//                )
//                RealtimeDatabaseSync.upload(
//                    tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
//                    cloudId = merchandiseRetail.mRCloudId.toString(),
//                    cloudObject = mRCLoud
//                )
//                detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)
//                delay(1)
//
//            }
        }
    }
    suspend fun insertDetailWarnaFromPurchase(
        inventoryPurchases: List<InventoryPurchase>?,
        date: Date,
        expenseId: Int
    ) = runCatching {
        withContext(Dispatchers.IO) {
            val logList = mutableListOf<InventoryLog>()
            val subDetailList = mutableListOf<DetailWarnaTable>()
            inventoryPurchases?.forEach { purchase ->
                if (purchase.status != "DISCOUNT") {
                    val subDetail = DetailWarnaTable()
                    subDetail.sPCloudId = purchase.sPCloudId!!
                    subDetail.batchCount = purchase.batchCount
                    subDetail.net = purchase.net
                    subDetail.ref = UUID.randomUUID().toString()
                    subDetail.dWCloudId = IdGenerator.next()
                    subDetail.needsSyncs = 1
                    subDetail.date = date
                    subDetail.expenseId = expenseId
                    subDetailList.add(subDetail)

                    val inventoryLog = InventoryLog()
                    inventoryLog.detailWarnaRef = subDetail.ref
                    inventoryLog.sPCloudId = purchase.sPCloudId
                    inventoryLog.productCloudId = getProdutIdBySubId(purchase.sPCloudId!!)
                    inventoryLog.brandId = getBrandIdByProductId(inventoryLog.productCloudId)
                    inventoryLog.barangLogDate = date
                    inventoryLog.barangLogRef = UUID.randomUUID().toString()
                    inventoryLog.isi = purchase.net
                    inventoryLog.pcs = purchase.batchCount.toInt()
                    inventoryLog.barangLogKet = "MASUK"
                    inventoryLog.iLCloudId = IdGenerator.next()
                    inventoryLog.needsSyncs = 1
                    inventoryLog.expenseId = expenseId
                    logList.add(inventoryLog)
                }
            }
            detailWarnaDao.insertDetailWarnaAndLogList(subDetailList, logList, expenseId)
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

            val cloudObject =
                uploadInventory.convertMerchandiseRetailToMerchandiseRetailCloud(mRTable)
            cloudObject.isDeleted = true
            detailWarnaDao.deleteMerchandise(id)

//            RealtimeDatabaseSync.uploadSuspended(
//                tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
//                cloudId = mRTable.mRCloudId.toString(),
//                cloudObject = cloudObject
//            )

        }
    }

    suspend fun updateDetailRetail(merchandiseRetail: MerchandiseRetail) {
        withContext(Dispatchers.IO) {
            merchandiseRetail.needsSyncs = 1
            detailWarnaDao.updateRetail(merchandiseRetail)
            val mRCLoud = UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(
                merchandiseRetail
            )
//            RealtimeDatabaseSync.uploadSuspended(
//                tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
//                cloudId = merchandiseRetail.mRCloudId.toString(),
//                cloudObject = mRCLoud
//            )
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
            val dTCloud = UploadInventories().convertTransactionDetailToTransactionDetailCloud(
                transactionDetail
            )
//            RealtimeDatabaseSync.uploadSuspended(
//                tableName = Constants.TABLENAMES.TRANSACTION_DETAIL,
//                cloudId = transactionDetail.tDCloudId.toString(),
//                cloudObject = dTCloud
//            )
            detailWarnaDao.markTransactionDetailAsSynced(transactionDetail.tDCloudId)
            val mRCLoud = UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(
                merchandiseRetail
            )
//            RealtimeDatabaseSync.uploadSuspended(
//                tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
//                cloudId = merchandiseRetail.mRCloudId.toString(),
//                cloudObject = mRCLoud
//            )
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
          //  brandDao.markIsDeleted0()
           // productDao.markIsDeleted0()
            //subProductDao.markIsDeleted0()
            //brandDao.markAllNeedsSync()
            //productDao.markAllNeedsSync()
            //subProductDao.markAllNeedsSync()
            //val sub_table = subProductDao.getAllNeedsSync().size
            //val product_table = productDao.getAllNeedsSync().size
            //val brandDao = brandDao.getAllNeedsSync().size

            //Log.i(TAG, "needsyncs subtable $sub_table, product: $product_table, brand:$brandDao")

            //val list = productDao.getBrandName(null)
//            list.forEach {
//                Log.i(TAG, "ProductTable  ${it.name} brand id ${it.parentId}")
//            }
        }
    }

}