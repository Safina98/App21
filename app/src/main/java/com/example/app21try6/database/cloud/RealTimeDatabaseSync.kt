// RealtimeDatabaseSync.kt
package com.example.app21try6.database.cloud

import android.content.Context
import android.util.Log
import com.example.app21try6.Constants
import com.example.app21try6.database.daos.BrandDao
import com.example.app21try6.database.daos.CategoryDao
import com.example.app21try6.database.daos.DetailWarnaDao
import com.example.app21try6.database.daos.DiscountDao
import com.example.app21try6.database.daos.ProductDao
import com.example.app21try6.database.daos.SubProductDao
import com.example.app21try6.database.daos.SummaryDbDao
import com.example.app21try6.database.daos.SuplierDao
import com.example.app21try6.database.daos.TransDetailDao
import com.example.app21try6.database.daos.TransSumDao
import com.example.app21try6.database.tables.Brand
import com.example.app21try6.database.tables.Category
import com.example.app21try6.database.tables.DetailWarnaTable
import com.example.app21try6.database.tables.DiscountTable
import com.example.app21try6.database.tables.MerchandiseRetail
import com.example.app21try6.database.tables.Product
import com.example.app21try6.database.tables.SubProduct
import com.example.app21try6.database.tables.SuplierTable
import com.example.app21try6.database.tables.TransactionDetail
import com.example.app21try6.database.tables.TransactionSummary
import com.example.app21try6.utils.SyncScheduler
import com.google.android.gms.tasks.Tasks
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.util.Date
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

// todo
// in case of offline data altering, when the device is back online, there are options to choose
// to keep the offline data or the cloud data

object RealtimeDatabaseSync {

    const val TAG = "firebase_problem"
    private const val DB_URL =
        "https://onlineapp21-2679d-default-rtdb.asia-southeast1.firebasedatabase.app/"

    private lateinit var firebaseDb: FirebaseDatabase
    private lateinit var database: DatabaseReference
    @Volatile private var isInitialized = false

    // One shared thread for all Room writes coming from the cloud
    private val dbExecutor = Executors.newSingleThreadExecutor()

    private fun runDb(label: String, block: () -> Unit) {
        dbExecutor.execute {
            try {
                block()
            } catch (e: Exception) {
                Log.e(TAG, "$label failed: ${e.message}", e)
            }
        }
    }

    // --------------------------------------------------------------
    // 1. Initialize Firebase Realtime Database
    // --------------------------------------------------------------
    @Synchronized
    fun init(context: Context) {
        if (isInitialized) {
            Log.d(TAG, "init skipped, already initialized")
            return
        }
        try {
            // Persistence must be set on the SAME instance you use, before any other call on it
            firebaseDb = FirebaseDatabase.getInstance(DB_URL)
            firebaseDb.setPersistenceEnabled(true)
            database = firebaseDb.reference
            isInitialized = true
            Log.d(TAG, "init OK, url = $DB_URL")
        } catch (e: Exception) {
            Log.e(TAG, "init FAILED: ${e.message}", e)
        }
    }

    // --------------------------------------------------------------
    // 2. Upload data to Firebase (local -> cloud)
    // --------------------------------------------------------------
    fun <T> upload(tableName: String, cloudId: String, cloudObject: T) {
        if (!isInitialized) {
            Log.e(TAG, "upload ABORTED: not initialized ($tableName/$cloudId)")
            return
        }
        if (cloudId.isEmpty()) {
            Log.e(TAG, "upload ABORTED: empty cloudId for $tableName")
            return
        }
        Log.d(TAG, "upload START -> $tableName/$cloudId")
        database.child(tableName).child(cloudId).setValue(cloudObject)
            .addOnSuccessListener { Log.d(TAG, "upload SUCCESS -> $tableName/$cloudId") }
            .addOnFailureListener { e ->
                Log.e(TAG, "upload FAILED -> $tableName/$cloudId : ${e.message}", e)
            }
    }

    suspend fun <T> uploadSuspended(tableName: String, cloudId: String, cloudObject: T) {
        if (!isInitialized) {
            Log.e(TAG, "uploadSuspended ABORTED: not initialized ($tableName/$cloudId)")
            throw IllegalStateException("RealtimeDatabaseSync not initialized")
        }
        if (cloudId.isEmpty()) {
            Log.e(TAG, "uploadSuspended ABORTED: empty cloudId for $tableName")
            return
        }
        try {
            Log.d(TAG, "uploadSuspended START -> $tableName/$cloudId")
            // Timeout so the worker doesn't hang forever when offline
            Tasks.await(
                database.child(tableName).child(cloudId).setValue(cloudObject),
                30,
                TimeUnit.SECONDS
            )
            Log.d(TAG, "uploadSuspended CONFIRMED -> $tableName/$cloudId")
        } catch (e: Exception) {
            Log.e(TAG, "uploadSuspended FAILED -> $tableName/$cloudId : ${e.message}", e)
            throw e
        }
    }

    /** Writes one test node so you can see it in the console. Remove after testing. */
    fun debugTestWrite() {
        Log.d(TAG, "debugTestWrite called, initialized = $isInitialized")
        upload("debug_test", "1", mapOf("hello" to "world", "time" to System.currentTimeMillis()))
    }

    // Delete record in Firebase
    fun deleteById(tableName: String, localId: Long) {
        if (!isInitialized || localId <= 0) return
        database.child(tableName).child(localId.toString()).removeValue()
    }

    // --------------------------------------------------------------
    // 3. Start syncing all cloud -> local tables
    // --------------------------------------------------------------
    fun startSyncAllTables(
        brandDao: BrandDao,
        categoryDao: CategoryDao,
        suplierDao: SuplierDao,
        discountDao: DiscountDao,
        productDao: ProductDao,
        sPDao: SubProductDao,
        dWDao: DetailWarnaDao,
        tSDao: TransSumDao,
        tdDao: TransDetailDao,
        summaryDao: SummaryDbDao
    ) {
        if (!isInitialized) {
            Log.e(TAG, "startSyncAllTables ABORTED: not initialized")
            return
        }
        Log.d(TAG, "startSyncAllTables: attaching listeners")
        // parents first (listeners still run in parallel, but this is the best-effort order)
        syncCategory(categoryDao)
        syncBrand(brandDao)
        syncSuplier(suplierDao)
        syncDiscount(discountDao)
        syncProduct(productDao)
        syncSubProduct(sPDao)
        syncDetailWarna(dWDao)
        syncMerchandiseRetail(dWDao)
        syncTransactionDetail(tdDao)
        syncTransactionSummary(tSDao)
    }

    fun syncBrand(brandDao: BrandDao) {
        syncTable(
            tableName = Constants.TABLENAMES.BRAND,
            clazz = BrandCloud::class.java,
            convertAndSave = { cloud, key ->
                if (!cloud.isDeleted) {
                    val brand = Brand(
                        brandCloudId = key.toLong(),
                        brand_name = cloud.brandName,
                        cath_code = cloud.cathCode.toLong(),
                        needsSyncs = 0 // came from the cloud, so it is already synced
                    )
                    runDb("insert brand ${brand.brandCloudId}") { brandDao.insert(brand) }
                } else {
                    runDb("delete brand $key") { brandDao.deleteBrand(key.toLong()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete brand $key") { brandDao.deleteBrand(key.toLong()) }
            }
        )
    }

    fun syncCategory(categoryDao: CategoryDao) {
        syncTable(
            tableName = Constants.TABLENAMES.CATEGORY,
            clazz = CategoryCloud::class.java,
            convertAndSave = { cloud, key ->
                Log.d(TAG, "category from cloud: ${cloud.categoryName} deleted=${cloud.isDeleted} key=$key")
                if (!cloud.isDeleted) {
                    val category = Category(
                        categoryCloudId = key.toLong(),
                        category_name = cloud.categoryName,
                        needsSyncs = 0, // came from the cloud, so it is already synced
                        isDeleted = cloud.isDeleted
                    )
                    runDb("insert category $key") { categoryDao.insert(category) }
                } else {
                    runDb("delete category $key") { categoryDao.delete(key.toLong()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete category $key") { categoryDao.delete(key.toLong()) }
            }
        )
    }

    // NEW ---------------------------------------------------------
    fun syncSuplier(suplierDao: SuplierDao) {
        syncTable(
            tableName = Constants.TABLENAMES.SUPLIER,
            clazz = SuplierCloud::class.java,
            convertAndSave = { cloud, key ->
                if (!cloud.isDeleted) {
                    val suplier = SuplierTable(
                        id = key.toLong(),
                        suplierName = cloud.suplierName,
                        suplierLocation = cloud.suplierLocation,
                        isDeleted = cloud.isDeleted,
                        needsSyncs = 0 // came from the cloud, so it is already synced
                    )
                    runDb("upsert suplier $key") { suplierDao.upsertFromCloud(suplier) }
                } else {
                    runDb("delete suplier $key") { suplierDao.deleteById(key.toLong()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete suplier $key") { suplierDao.deleteById(key.toLong()) }
            }
        )
    }

    // NEW ---------------------------------------------------------
    fun syncDiscount(discountDao: DiscountDao) {
        syncTable(
            tableName = Constants.TABLENAMES.DISCOUNT,
            clazz = DiscountCloud::class.java,
            convertAndSave = { cloud, key ->
                if (!cloud.isDeleted) {
                    val discount = DiscountTable(
                        discountId = key.toInt(), // the cloud key IS the local discountId
                        discountName = cloud.discountName,
                        discountValue = cloud.discountValue,
                        discountType = cloud.discountType,
                        minimumQty = cloud.minimumQty,
                        minimumTranscation = cloud.minimumTranscation,
                        vendibleLevel = cloud.vendibleLevel,
                        custLevel = cloud.custLevel,
                        custTag1 = cloud.custTag1,
                        custTag2 = cloud.custTag2,
                        discountDuration = cloud.discountDuration?.let { Date(it) },
                        custLocation = cloud.custLocation,
                        isDeleted = cloud.isDeleted,
                        discountCloudId = cloud.discountCloudId,
                        needsSyncs = 0 // came from the cloud, so it is already synced
                    )
                    runDb("upsert discount $key") { discountDao.upsertFromCloud(discount) }
                } else {
                    runDb("delete discount $key") { discountDao.deleteById(key.toInt()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete discount $key") { discountDao.deleteById(key.toInt()) }
            }
        )
    }

    fun syncProduct(productDao: ProductDao) {
        syncTable(
            tableName = Constants.TABLENAMES.PRODUCT,
            clazz = ProductCloud::class.java,
            convertAndSave = { cloud, key ->
                if (!cloud.isDeleted) {
                    val product = Product(
                        productCloudId = key.toLong(),
                        product_name = cloud.productName,
                        product_price = cloud.productPrice,
                        product_capital = cloud.productCapital,
                        checkBoxBoolean = cloud.checkBoxBoolean,
                        bestSelling = cloud.bestSelling,
                        default_net = cloud.defaultNet,
                        alternate_price = cloud.alternatePrice,
                        brand_code = cloud.brandCode,
                        //cath_code = cloud.cathCode,
                        discountId = cloud.discountId,
                        purchasePrice = cloud.purchasePrice,
                        puchaseUnit = cloud.puchaseUnit,
                        alternate_capital = cloud.alternateCapital,
                        isDeleted = cloud.isDeleted,
                        needsSyncs = 0, // came from the cloud, so it is already synced
                        suplierId = cloud.suplierId
                    )
                    runDb("insert product ${product.productCloudId}") { productDao.insert(product) }
                } else {
                    runDb("delete product $key") { productDao.delete(key.toLong()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete product $key") { productDao.delete(key.toLong()) }
            }
        )
    }

    fun syncSubProduct(subProductDao: SubProductDao) {
        syncTable(
            tableName = Constants.TABLENAMES.SUB_PRODUCT,
            clazz = SubProductCloud::class.java,
            convertAndSave = { cloud, key ->
                if (!cloud.isDeleted) {
                    val subProduct = SubProduct(
                        sPCloudId = key.toLong(),
                        sub_name = cloud.subName,
                        roll_u = cloud.rollU,
                        warna = cloud.warna,
                        ket = cloud.ket,
                        productCloudId = cloud.productCloudId,
                        //brand_code = cloud.brandCode,
                        //cath_code = cloud.cathCode,
                        is_checked = cloud.isChecked,
                        discountId = cloud.discountId,
                        isDeleted = cloud.isDeleted,
                        needsSyncs = 0 // came from the cloud, so it is already synced
                    )
                    runDb("insert subProduct ${subProduct.sPCloudId}") { subProductDao.insert(subProduct) }
                } else {
                    runDb("delete subProduct $key") { subProductDao.delete(key.toLong()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete subProduct $key") { subProductDao.delete(key.toLong()) }
            }
        )
    }

    fun syncDetailWarna(detailWarnaDao: DetailWarnaDao) {
        syncTable(
            tableName = Constants.TABLENAMES.DETAIL_WARNA,
            clazz = DetailWarnaCloud::class.java,
            convertAndSave = { cloud, key ->
                if (!cloud.isDeleted) {
                    val detailWarna = DetailWarnaTable(
                        dWCloudId = key.toLong(),
                        sPCloudId = cloud.sPCloudId,
                        batchCount = cloud.batchCount,
                        net = cloud.net,
                        ket = cloud.ket,
                        ref = cloud.ref,
                        isDeleted = cloud.isDeleted,
                        needsSyncs = 0 // came from the cloud, so it is already synced
                    )
                    runDb("insert detailWarna ${detailWarna.dWCloudId}") { detailWarnaDao.insert(detailWarna) }
                } else {
                    runDb("delete detailWarna $key") { detailWarnaDao.delete(key.toLong()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete detailWarna $key") { detailWarnaDao.delete(key.toLong()) }
            }
        )
    }

    fun syncMerchandiseRetail(detailWarnaDao: DetailWarnaDao) {
        syncTable(
            tableName = Constants.TABLENAMES.MERCHANDISE_RETAIL,
            clazz = MerchandiseRetailCloud::class.java,
            convertAndSave = { cloud, key ->
                if (!cloud.isDeleted) {
                    val merchandiseRetail = MerchandiseRetail(
                        mRCloudId = key.toLong(),
                        sPCloudId = cloud.sPCloudId,
                        net = cloud.net,
                        ref = cloud.ref,
                        date = Date(cloud.date),
                        isDeleted = cloud.isDeleted,
                        needsSyncs = 0 // came from the cloud, so it is already synced
                    )
                    runDb("insert merchandiseRetail ${merchandiseRetail.mRCloudId}") {
                        detailWarnaDao.insert(merchandiseRetail)
                    }
                } else {
                    runDb("delete merchandiseRetail $key") { detailWarnaDao.deleteMerchandise(key.toLong()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete merchandiseRetail $key") { detailWarnaDao.deleteMerchandise(key.toLong()) }
            }
        )
    }

    fun syncTransactionDetail(transDetailDao: TransDetailDao) {
        syncTable(
            tableName = Constants.TABLENAMES.TRANSACTION_DETAIL,
            clazz = TransactionDetailCloud::class.java,
            convertAndSave = { cloud, key ->
                if (!cloud.isDeleted) {
                    val transactionDetail = TransactionDetail(
                        tDCloudId = key.toLong(),
                        tSCloudId = cloud.tSCloudId,
                        trans_item_name = cloud.transItemName,
                        qty = cloud.qty,
                        trans_price = cloud.transPrice,
                        total_price = cloud.totalPrice,
                        is_prepared = cloud.isPrepared,
                        is_cutted = cloud.isCutted,
                        trans_detail_date = cloud.transDetailDate?.let { Date(it) },
                        unit = cloud.unit,
                        unit_qty = cloud.unitQty,
                        item_position = cloud.itemPosition,
                        sPCloudId = cloud.sPCloudId,
                        product_capital = cloud.productCapital,
                        isDeleted = cloud.isDeleted,
                        needsSyncs = 0 // came from the cloud, so it is already synced
                    )
                    runDb("insert transactionDetail ${transactionDetail.tDCloudId}") {
                        transDetailDao.insert(transactionDetail)
                    }
                } else {
                    runDb("delete transactionDetail $key") { transDetailDao.deleteAnItemTransDetail(key.toLong()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete transactionDetail $key") { transDetailDao.deleteAnItemTransDetail(key.toLong()) }
            }
        )
    }

    fun syncTransactionSummary(transSumDao: TransSumDao) {
        syncTable(
            tableName = Constants.TABLENAMES.TRANSACTION_SUMMARY,
            clazz = TransactionSummaryCloud::class.java,
            convertAndSave = { cloud, key ->
                if (!cloud.isDeleted) {
                    val transactionSummary = TransactionSummary(
                        tSCloudId = key.toLong(),
                        cust_name = cloud.custName,
                        total_trans = cloud.totalTrans,
                        total_after_discount = cloud.totalAfterDiscount,
                        paid = cloud.paid,
                        trans_date = cloud.transDate?.let { Date(it) },
                        is_taken_ = cloud.isTaken,
                        is_paid_off = cloud.isPaidOff,
                        is_keeped = cloud.isKeeped,
                        is_logged = cloud.isLogged,
                        ref = cloud.ref,
                        sum_note = cloud.sumNote,
                        custId = cloud.custId,
                        isDeleted = cloud.isDeleted,
                        needsSyncs = 0 // came from the cloud, so it is already synced
                    )
                    runDb("insert transactionSummary ${transactionSummary.tSCloudId}") {
                        transSumDao.insertNew(transactionSummary)
                    }
                } else {
                    runDb("delete transactionSummary $key") { transSumDao.deleteById(key.toLong()) }
                }
            },
            deleteLocal = { key ->
                runDb("delete transactionSummary $key") {
                    val summaryToDelete = TransactionSummary(tSCloudId = key.toLong())
                    transSumDao.delete_(summaryToDelete)
                }
            }
        )
    }

    // --------------------------------------------------------------
    // 4. Generic table listener (cloud -> local)
    // --------------------------------------------------------------
    private fun <T> syncTable(
        tableName: String,
        clazz: Class<T>,
        convertAndSave: (T, String) -> Unit,
        deleteLocal: (String) -> Unit
    ) {
        Log.d(TAG, "attaching listener to $tableName")
        database.child(tableName).addChildEventListener(object : ChildEventListener {

            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                handle(snapshot, "added")
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                handle(snapshot, "changed")
            }

            override fun onChildRemoved(snapshot: DataSnapshot) {
                Log.d(TAG, "removed from cloud: $tableName -> ${snapshot.key}")
                snapshot.key?.let {
                    try {
                        deleteLocal(it)
                    } catch (e: Exception) {
                        Log.e(TAG, "deleteLocal failed for $tableName/$it: ${e.message}", e)
                    }
                }
            }

            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {
                // not used
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(
                    TAG,
                    "listener CANCELLED for $tableName: code=${error.code} msg=${error.message}"
                )
            }

            // Shared by added/changed. Errors are caught so one bad row can't crash the app.
            private fun handle(snapshot: DataSnapshot, event: String) {
                val key = snapshot.key ?: return
                try {
                    Log.d(TAG, "child $event: $tableName/$key")
                    snapshot.getValue(clazz)?.let { data -> convertAndSave(data, key) }
                } catch (e: Exception) {
                    Log.e(TAG, "child $event FAILED for $tableName/$key: ${e.message}", e)
                }
            }
        })
    }

    // --------------------------------------------------------------
    // 5. Firebase connection status listener
    // --------------------------------------------------------------
    fun startConnectionListener(context: Context) {
        if (!isInitialized) {
            Log.e(TAG, "startConnectionListener ABORTED: not initialized")
            return
        }
        val appContext = context.applicationContext
        firebaseDb.getReference(".info/connected")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val connected = snapshot.getValue(Boolean::class.java) ?: false
                    Log.d(TAG, "connection state changed: connected = $connected")
                    if (connected) SyncScheduler.scheduleSync(appContext)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e(TAG, "connection listener cancelled: ${error.message}", error.toException())
                }
            })
    }
}