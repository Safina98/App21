package com.example.app21try6.database.repositories

import android.app.Application
import android.util.Log
import androidx.lifecycle.LiveData
import com.example.app21try6.Constants
import com.example.app21try6.Constants.TABLENAMES
import com.example.app21try6.database.VendibleDatabase
import com.example.app21try6.database.cloud.CategoryCloud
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.UUID

class StockRepositories (
   application: Application
                            ){

    private val uploadInventory= UploadInventories()
    private val categoryDao= VendibleDatabase.getInstance(application).categoryDao
    private val brandDao=VendibleDatabase.getInstance(application).brandDao
    private val productDao=VendibleDatabase.getInstance(application).productDao
    private val subProductDao=VendibleDatabase.getInstance(application).subProductDao
    private val detailWarnaDao=VendibleDatabase.getInstance(application).detailWarnaDao




    //category rv data
    fun getCategoryModelLiveData(): LiveData<List<StockCategoryModel>> {
        return categoryDao.getCategoryModelList()
    }
    //spinner catogory entires
    fun getCategoryNameLiveData(): LiveData<List<String>> {
        return categoryDao.getName()
    }

    fun getCategoryNameList(): List<Category> {
        return categoryDao.getCategoryNameByProductId()
    }
    suspend fun getCategoryNameById(id:Long):String{
        return withContext(Dispatchers.IO){
            categoryDao.getCategoryNameById(id)
        }
    }
    suspend fun getCategoryById(id:Long):Category?{
        return withContext(Dispatchers.IO){
            categoryDao.getById(id)
        }
    }
    //get exported data
    fun getExportedStockData(): LiveData<List<ExportModel>> {
        return brandDao.getExportedData()
    }
    suspend fun getCategoryNameListWithAll():List<String>{
        return withContext(Dispatchers.IO) {
            val list = categoryDao.getAllCategoryName()
            val modifiedList = listOf("ALL","Semua kecuali barang kecil") + list // Create a new list with the added value
            modifiedList // Return the modified list
        }
    }
    // get category id by category name
    suspend fun getCategoryIdByName(id: String): Long{
        return withContext(Dispatchers.IO){
            categoryDao.getCategoryId(id)
        }
    }
    suspend fun getCategoryIdByBrandId(brandId: Long?):Long?{
        return withContext(Dispatchers.IO){
            brandDao.getCtgIdByBrandId(brandId)
        }
    }
    suspend fun insertCategory(category: Category){
        withContext(Dispatchers.IO){
            val newId= categoryDao.insert(category).toInt()
            uploadInventory.uploadCategory(category)

        }
    }
    suspend fun updateCategory(category: Category){
        withContext(Dispatchers.IO){
            categoryDao.update(category)
            try {
                val cloudObject = CategoryCloud(
                    categoryName = category.category_name)

                // 1. CALL THE SUSPENDING FUNCTION
                RealtimeDatabaseSync.uploadSuspended( // <-- Using the new function
                    tableName = "category_table",
                    cloudId = category.categoryCloudId.toString(),
                    cloudObject = cloudObject
                )

                // 2. ONLY MARK AS SYNCED IF THE UPLOAD SUCCEEDED
                categoryDao.markAsSynced(category.categoryCloudId)

            } catch (e: Exception) {
                // If the upload failed (e.g., no internet), the exception is caught here.
                // We just log it and move to the next item. The Worker will catch this failure
                // and return Result.retry() to re-schedule the entire job.
                Log.w("SyncManager", "Upload failed for category ${category.categoryCloudId}: ${e.message}")
            }

        }
    }
    //delete category by id
    suspend fun deleteCategory(id: Long){
        withContext(Dispatchers.IO){
            categoryDao.delete(id)
           // RealtimeDatabaseSync.deleteById("category_table", id)
        }
    }
    suspend fun deleteCategory(category: Category){
        withContext(Dispatchers.IO){
            val softDeletedCategory = category.copy(isDeleted = true, needsSyncs = 1)
            categoryDao.update(softDeletedCategory)
            val cloudObject = CategoryCloud(
                categoryName = category.category_name,
                lastUpdated = System.currentTimeMillis(),
                isDeleted = true // <--- THIS IS THE KEY CHANGE
            )
            // Use your uploadSuspended method
            RealtimeDatabaseSync.uploadSuspended(
                tableName = Constants.TABLENAMES.CATEGORY,
                cloudId = category.categoryCloudId.toString(), // Assuming localId is used as cloudId
                cloudObject = cloudObject
            )
        }
    }


    ////////////////////////////////////////Brand////////////////////////////////////////////////////////

    suspend fun insertBrand(brand: Brand){
        withContext(Dispatchers.IO){
           val newId= brandDao.insert(brand).toInt()
            uploadInventory.uploadBrand(brand)
        }
    }
    // get brand recycler view data by categoryId
    suspend fun getBrandByCategoryId(id:Long):List<BrandProductModel>{ return withContext(Dispatchers.IO){ brandDao.getBrandModelByCatId(null) } }
    suspend fun getAllBrand():List<Brand>{ return withContext(Dispatchers.IO){ brandDao.getAllBrand() } }
    fun getBrandNameListByCategoryName(): LiveData<List<String>>{ return  brandDao.getBrandNameListByCatName()  }

    //todo delete later
    suspend fun getBrandNameListBySuplierName(suplierName:String): List<SelectableItem>?{ return withContext(
        Dispatchers.IO){ brandDao.getBrandsBySuplierName(suplierName)  }}
    //update brand
    suspend fun updateBrand(brand: Brand){ withContext(Dispatchers.IO){
        brandDao.update(brand)
        try {
            val brandCloud= uploadInventory.convertBrandtoBrandCloud(brand)
            RealtimeDatabaseSync.uploadSuspended( // <-- Using the new function
                tableName = Constants.TABLENAMES.BRAND,
                cloudId = brand.brandCloudId.toString(),
                cloudObject = brandCloud
            )
            brandDao.markAsSynced(brand.brandCloudId)

        } catch (e: Exception) {
            Log.w("SyncManager", "Upload failed for category ${brand.brandCloudId}: ${e.message}")
        }


    }
    }
    //delete brand
    suspend fun deleteBrand(id:Long){ withContext(Dispatchers.IO){ brandDao.deleteBrand(id) } }
    //get brand id by product id
    suspend fun getBrandIdByProductId(productId: Long?):Long?{ return withContext(Dispatchers.IO){ productDao.getBrandIdByProductId(productId) } }
    suspend fun getBrandIdByName(name:String):Long?{return withContext(Dispatchers.IO){brandDao.getBrandIdbyName(name)} }
    suspend fun getBrandNameyId(id:Long):String{return withContext(Dispatchers.IO){brandDao.getBrandNameById(id)} }

    //////////////////////////////////////Product///////////////////////////////////////
    //get product recyclerview data
    suspend fun getProductModel(brandId:Long?):List<BrandProductModel>{
        return withContext(Dispatchers.IO){
            productDao.getAll(brandId)
        }
    }

    suspend fun assignCloudIdToProductTable(cloudId: Long, id: Long){
        withContext(Dispatchers.IO){
            productDao.assignProductCloudID(cloudId, id)
        }
    }

    suspend fun getAllProductTable(): List<Product> {
        return withContext(Dispatchers.IO) {
            productDao.selectAllProductTable()
        }
    }

    suspend fun assignCloudIdToDetailWarnaTable(cloudId: Long, id: Long){
        withContext(Dispatchers.IO){
            detailWarnaDao.assignDetailWarnaCloudID(cloudId, id)
        }
    }

    suspend fun getAllDetailWarnaTable(): List<DetailWarnaTable> {
        return withContext(Dispatchers.IO) {
            detailWarnaDao.selectAllDetailWarnaTable()
        }
    }

    suspend fun assignCloudIdToSubProductTable(cloudId: Long, id: Long){
        withContext(Dispatchers.IO){
            subProductDao.assignSubProductCloudID(cloudId, id)
        }
    }

    suspend fun getAllDSubProductTable(): List<SubProduct> {
        return withContext(Dispatchers.IO) {
            subProductDao.selectAllSubProductTable()
        }
    }

    suspend fun assignCloudIdToMerchandiseRetailTable(cloudId: Long, id: Long){
        withContext(Dispatchers.IO){
            detailWarnaDao.assignMerchandiseRetailCloudID(cloudId, id)
        }
    }
    suspend fun getProductsWithDuplicateCloudIds(): List<Product> {
        return withContext(Dispatchers.IO) {
            productDao.getPriductsWithDuplicateCloudIds()
        }
    }
    suspend fun getSubProductWithDuplicateId(): List<SubProduct> {
        return withContext(Dispatchers.IO) {
            subProductDao.getSubProductsWithDuplicateCloudIds()
        }
    }
    suspend fun getAllMerchandiseRetailTable(): List<MerchandiseRetail> {
        return withContext(Dispatchers.IO) {
            detailWarnaDao.selectAllMerchandiseRetailTable()
        }
    }

    suspend fun getProductById(id:Long):Product?{
        return withContext(Dispatchers.IO){productDao.getProductById(id)}
    }

    suspend fun getProductBySubId(subId: Long): Product?{
        return withContext(Dispatchers.IO){
            subProductDao.getProduct(subId)
        }
    }
    fun getProductLiveDataByCategoryId(id: Long):LiveData<List<Product>>{
        return productDao.getCategoriedProduct(id)
    }
    suspend fun getProductListByCategoryId(categoryCloudId:Long?):List<Product>{
        return withContext(Dispatchers.IO){
            productDao.getProductByCategory(categoryCloudId)
        }
    }
    suspend fun getESPModel():List<ExportStockPriceModel>{
        return withContext(Dispatchers.IO){
            productDao.selectESPModel()
        }
    }
    suspend fun getProductNameListByCategoryName(name:String):List<String>{
        return withContext(Dispatchers.IO) {
            val list = productDao.getProductNameByCategoryName(name)
            val modifiedList = listOf("ALL","Sub Product") + list // Create a new list with the added value
            modifiedList // Return the modified list
        }
    }
    suspend fun getSPNameListByProductName(name:String):List<String>{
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
    suspend fun getProdutIdBySubId(subId:Long):Long?{ return withContext(Dispatchers.IO){ subProductDao.getProductIdBySubId(subId) } }
    suspend fun updateProduct(product: Product){
        withContext(Dispatchers.IO){
            productDao.update(product)
            try {
                val productCloud= uploadInventory.convertProductToProcuctClout(product)
                RealtimeDatabaseSync.uploadSuspended( // <-- Using the new function
                    tableName = Constants.TABLENAMES.PRODUCT,
                    cloudId = product.productCloudId.toString(),
                    cloudObject = productCloud
                )
                productDao.markAsSynced(product.productCloudId)

            } catch (e: Exception) {
                Log.w("SyncManager", "Upload failed for category ${product.productCloudId}: ${e.message}")
            }
        } }
    suspend fun deleteProduct(id:Long){ withContext(Dispatchers.IO){ productDao.delete(id) } }
    suspend fun insertProduct(product: Product){
        withContext(Dispatchers.IO){
            product.productCloudId=System.currentTimeMillis()
            productDao.insert(product)
            uploadInventory.uploadProduct(product)
        }
    }

    suspend fun getBProductNameListBySuplierName(suplierName:String): List<SelectableItem>?{ return withContext(
        Dispatchers.IO){ productDao.getProductBySuplierName(suplierName)  }}
////////////////////////////////////////////////SubProduct//////////////////////////////////////////
    fun getSubProductLiveData(id:Long?,brandId: Long?): LiveData<List<SubProduct>> {
        return  subProductDao.getAll(id,brandId)
    }
    fun getSubProductWithPrice(query:String): LiveData<List<SubWithPriceModel>?> {
        return  subProductDao.getSubProductWithPrice(query)
    }


    suspend fun updateSubProduct(subProduct: SubProduct){
        withContext(Dispatchers.IO){
            subProductDao.update(subProduct)
            try {
                val sPCloud= uploadInventory.convertSubProductToSubProductCloud(subProduct)
                RealtimeDatabaseSync.uploadSuspended( // <-- Using the new function
                    tableName = Constants.TABLENAMES.SUB_PRODUCT,
                    cloudId = subProduct.sPCloudId.toString(),
                    cloudObject = sPCloud
                )
                productDao.markAsSynced(subProduct.sPCloudId)

            } catch (e: Exception) {
                Log.w("SyncManager", "Upload failed for sub product ${subProduct.sPCloudId}: ${e.message}")
            }
        }
    }
    suspend fun deleteSubProduct(subProduct: SubProduct){
        withContext(Dispatchers.IO){
            subProductDao.delete(subProduct.sPCloudId)
        }
    }
    suspend fun insertSubProduct(subProduct: SubProduct){
        withContext(Dispatchers.IO){
            subProduct.sPCloudId= System.currentTimeMillis()
            val sPCloud=UploadInventories().convertSubProductToSubProductCloud(subProduct)
            RealtimeDatabaseSync.upload(TABLENAMES.SUB_PRODUCT, sPCloud.cloudId, sPCloud)
            subProductDao.insert(subProduct)
        }
    }
    suspend fun updateSubName(subProduct: SubProduct){
        withContext(Dispatchers.IO){
            subProductDao.updateSubProductAndTransDetail(subProduct)
        }
    }
   suspend fun checkedSub(name:String,bool:Int){
        withContext(Dispatchers.IO){
            subProductDao.update_checkbox(name,bool)
        }
    }
    suspend fun uncheckedAllSubs(){
        withContext(Dispatchers.IO){
            subProductDao.unchecked_allCheckbox()
        }
    }
    suspend fun getsubProductById(spId: Long): SubProduct{
        return withContext(Dispatchers.IO){
            subProductDao.getSubProductBySubId(spId)
        }
    }
    //////////////////////////////////////Detail Warna////////////////////////////////////////////////

    suspend fun getDetailWarnaList(id: Long):List<DetailMerchandiseModel>{
        return withContext(Dispatchers.IO){
            detailWarnaDao.getDetailWarnaBySubId(id)
        }
    }
    suspend fun insertDetailWarna(detailWarnaTable: DetailWarnaTable, inventoryLog: InventoryLog){
        withContext(Dispatchers.IO){
            detailWarnaDao.insertDetailWarnaAndLog(detailWarnaTable,inventoryLog)
            val dWCloud=UploadInventories().convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
            RealtimeDatabaseSync.upload(TABLENAMES.DETAIL_WARNA, dWCloud.cloudId, dWCloud)
        }
    }
    suspend fun updateDetailWarna(detailWarnaTable: DetailWarnaTable, inventoryLog: InventoryLog,merchandiseRetail: MerchandiseRetail?){
        withContext(Dispatchers.IO){
            detailWarnaTable.needsSyncs=1
            detailWarnaDao.updateDetailWarnaAndInsertLog(detailWarnaTable,inventoryLog,merchandiseRetail)

            try {
                val  dWCloud=UploadInventories().convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
                RealtimeDatabaseSync.uploadSuspended( // <-- Using the new function
                    tableName = Constants.TABLENAMES.DETAIL_WARNA,
                    cloudId = detailWarnaTable.dWCloudId.toString(),
                    cloudObject = dWCloud
                )
                detailWarnaDao.markDetailWarnaAsSynced(detailWarnaTable.dWCloudId)
                val mRCLoud=UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(merchandiseRetail!!)
                RealtimeDatabaseSync.upload( // <-- Using the new function
                    tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
                    cloudId = merchandiseRetail.mRCloudId.toString(),
                    cloudObject = mRCLoud
                )

                detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)

            } catch (e: Exception) {
                Log.w("SyncManager", "Upload failed for detailwarna ${detailWarnaTable.dWCloudId}: ${e.message}")
                Log.w("SyncManager", "Upload failed for merchadise reteil ${merchandiseRetail?.mRCloudId}: ${e.message}")
            }

        }
    }
    suspend fun updateDetailWarna(detailWarnaTable: DetailWarnaTable, inventoryLog: InventoryLog,merchandiseRetailList: List<MerchandiseRetail?>){
        withContext(Dispatchers.IO){
            detailWarnaDao.updateDetailWarnaAndInsertLog(detailWarnaTable,inventoryLog,merchandiseRetailList)

            try {
                val  dWCloud=UploadInventories().convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
                RealtimeDatabaseSync.uploadSuspended( // <-- Using the new function
                    tableName = Constants.TABLENAMES.DETAIL_WARNA,
                    cloudId = detailWarnaTable.dWCloudId.toString(),
                    cloudObject = dWCloud
                )
                detailWarnaDao.markDetailWarnaAsSynced(detailWarnaTable.dWCloudId)

                merchandiseRetailList.forEach {merchandiseRetail ->
                    merchandiseRetail?.mRCloudId= System.currentTimeMillis()

                    val mRCLoud=UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(merchandiseRetail!!)
                    RealtimeDatabaseSync.upload( // <-- Using the new function
                        tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
                        cloudId = merchandiseRetail.mRCloudId.toString(),
                        cloudObject = mRCLoud
                    )
                    Log.i("MerchandiseRetail","$mRCLoud")
                    delay(1)

                    detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)
                }


            } catch (e: Exception) {
                Log.w("SyncManager", "Upload failed for detailwarna ${detailWarnaTable.dWCloudId}: ${e.message}")
                Log.w("SyncManager", "Upload failed for merchadise reteil ${merchandiseRetailList}: ${e.message}")
            }

        }
    }
    suspend fun deleteDetailWarna(detailWarnaTable: DetailWarnaTable,inventoryLog: InventoryLog,merchandiseRetail: MerchandiseRetail?){
        withContext(Dispatchers.IO){
            val softDeleteddW = detailWarnaTable.copy(isDeleted = true, needsSyncs = 1)
            detailWarnaDao.deleteDetailWarnaAndInsertLog(softDeleteddW,inventoryLog,merchandiseRetail)
            val cloudObject = uploadInventory.convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
            cloudObject.isDeleted=true

                    // Use your uploadSuspended method
            RealtimeDatabaseSync.uploadSuspended(
                tableName = Constants.TABLENAMES.DETAIL_WARNA,
                cloudId = detailWarnaTable.dWCloudId.toString(), // Assuming localId is used as cloudId
                cloudObject = cloudObject
                    )
            val mRCLoud=uploadInventory.convertMerchandiseRetailToMerchandiseRetailCloud(merchandiseRetail!!)
            RealtimeDatabaseSync.upload( // <-- Using the new function
                tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
                cloudId = merchandiseRetail.mRCloudId.toString(),
                cloudObject = mRCLoud
            )

            detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)

        }
    }
    suspend fun deleteDetailWarna(detailWarnaTable: DetailWarnaTable,inventoryLog: InventoryLog,merchandiseRetailList: List<MerchandiseRetail?>){
        withContext(Dispatchers.IO){
            val softDeleteddW = detailWarnaTable.copy(isDeleted = true, needsSyncs = 1)
            detailWarnaDao.deleteDetailWarnaAndInsertLog(softDeleteddW,inventoryLog,merchandiseRetailList)
            val cloudObject = uploadInventory.convertDetailWarnaToDetailWarnaCloud(detailWarnaTable)
            cloudObject.isDeleted=true

            // Use your uploadSuspended method
            RealtimeDatabaseSync.uploadSuspended(
                tableName = Constants.TABLENAMES.DETAIL_WARNA,
                cloudId = detailWarnaTable.dWCloudId.toString(), // Assuming localId is used as cloudId
                cloudObject = cloudObject
            )
            merchandiseRetailList.forEach {merchandiseRetail->
                merchandiseRetail?.mRCloudId= System.currentTimeMillis()
                val mRCLoud=UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(merchandiseRetail!!)
                RealtimeDatabaseSync.upload( // <-- Using the new function
                    tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
                    cloudId = merchandiseRetail.mRCloudId.toString(),
                    cloudObject = mRCLoud
                )
                detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)
                delay(1)

            }


        }
    }

    suspend fun insertDetailWarnaFromPurchase(inventoryPurchases:List<InventoryPurchase>?,date: Date,expenseId:Int)=runCatching{
        withContext(Dispatchers.IO){
            val logList= mutableListOf<InventoryLog>()
            val subDetailList= mutableListOf<DetailWarnaTable>()
            inventoryPurchases?.forEach {purchase->
                if (purchase.status!="DISCOUNT"){
                    val subDetail= DetailWarnaTable()
                    subDetail.sPCloudId =purchase.sPCloudId!!
                    subDetail.batchCount=purchase.batchCount
                    subDetail.net=purchase.net
                    subDetail.ref=UUID.randomUUID().toString()
                    subDetail.dWCloudId= System.currentTimeMillis()
                    subDetail.needsSyncs=1
                    subDetail.date=date
                    subDetail.expenseId=expenseId
                    subDetailList.add(subDetail)

                    val inventoryLog=InventoryLog()
                    inventoryLog.detailWarnaRef=subDetail.ref
                    inventoryLog.sPCloudId =purchase.sPCloudId
                    inventoryLog.productCloudId =getProdutIdBySubId(purchase.sPCloudId!!)//getProductId(i.sPCloudId!!)
                    inventoryLog.brandId=getBrandIdByProductId(inventoryLog.productCloudId)//getBrandId(inventoryLog.productCloudId ?:0)
                    inventoryLog.barangLogDate=date
                    inventoryLog.barangLogRef=UUID.randomUUID().toString()
                    inventoryLog.isi=purchase.net
                    inventoryLog.pcs=purchase.batchCount.toInt()
                    inventoryLog.barangLogKet="MASUK"
                    inventoryLog.iLCloudId=System.currentTimeMillis()
                    inventoryLog.needsSyncs=1
                    inventoryLog.expenseId=expenseId
                    logList.add(inventoryLog)
                }
            }
            detailWarnaDao.insertDetailWarnaAndLogList(subDetailList,logList,expenseId)
        }
    }

    suspend fun deleteDetailWarnaBySubId(subId: Long){
        withContext(Dispatchers.IO){
            detailWarnaDao.deleteDetailWarnaBySubId(subId)
        }
    }

    suspend fun selectRetailBySumId(subId: Long):List<DetailMerchandiseModel>?{
        return withContext(Dispatchers.IO){
             detailWarnaDao.getRetaiBySubId(subId)
        }
    }

    suspend fun deleteRetail(id:Long){
        withContext(Dispatchers.IO){
            val mRTable=detailWarnaDao.selectMerchandiseById(id)
            val softDeletedmR = mRTable.copy(isDeleted = true, needsSyncs = 1)

            val cloudObject = uploadInventory.convertMerchandiseRetailToMerchandiseRetailCloud(mRTable)
            cloudObject.isDeleted=true
            detailWarnaDao.deleteMerchandise(id)
            //detailWarnaDao.updateRetail(softDeletedmR)

            // Use your uploadSuspended method
            RealtimeDatabaseSync.uploadSuspended(
                tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
                cloudId = mRTable.mRCloudId.toString(), // Assuming localId is used as cloudId
                cloudObject = cloudObject
            )

        }
    }
    suspend fun updateDetailRetail(merchandiseRetail: MerchandiseRetail){
        withContext(Dispatchers.IO){
            merchandiseRetail.needsSyncs=1
            detailWarnaDao.updateRetail(merchandiseRetail)

            val  mRCLoud=UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(merchandiseRetail)
            RealtimeDatabaseSync.uploadSuspended( // <-- Using the new function
                tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
                cloudId = merchandiseRetail.mRCloudId.toString(),
                cloudObject = mRCLoud
            )

            detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)



        }
    }
    suspend fun updateDetaiAndlRetail(merchandiseRetail: MerchandiseRetail,transactionDetail: TransactionDetail){
        withContext(Dispatchers.IO){
            merchandiseRetail.needsSyncs=1
            transactionDetail.needsSyncs=1
            detailWarnaDao.updateTransDetailAndRetail(merchandiseRetail,transactionDetail)

            val  dTCloud=UploadInventories().convertTransactionDetailToTransactionDetailCloud(transactionDetail)
            RealtimeDatabaseSync.uploadSuspended( // <-- Using the new function
                tableName = Constants.TABLENAMES.TRANSACTION_DETAIL,
                cloudId = transactionDetail.tDCloudId.toString(),
                cloudObject = dTCloud
            )
            //detailWarnaDao.markDetailWarnaAsSynced(detailWarnaTable.dWCloudId)
            detailWarnaDao.markTransactionDetailAsSynced(transactionDetail.tDCloudId)
            val  mRCLoud=UploadInventories().convertMerchandiseRetailToMerchandiseRetailCloud(merchandiseRetail)
            RealtimeDatabaseSync.uploadSuspended( // <-- Using the new function
                tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
                cloudId = merchandiseRetail.mRCloudId.toString(),
                cloudObject = mRCLoud
            )
            detailWarnaDao.markMerhcandiseRetailAsSynced(merchandiseRetail.mRCloudId)
        }
    }



    suspend fun isDetailWarnaExist(subId: Long, net:Double):DetailWarnaTable?{
        return withContext(Dispatchers.IO){
            detailWarnaDao.getDetailBySubIdAndNet(subId,net)
        }
    }
    suspend fun insertIfNotExist(brandName:String,categoryName:String){
        withContext(Dispatchers.IO){
            brandDao.insertIfNotExist(brandName,categoryName)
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
    }

    private suspend fun insertBatch(batch: List<List<String>>) {
        batch.forEach { tokens ->
            insertCSVN(tokens)
        }
    }

    private suspend fun insertCSVN(token: List<String>) {
      //  Log.i("Import Csv", "brand token: $token")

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

}