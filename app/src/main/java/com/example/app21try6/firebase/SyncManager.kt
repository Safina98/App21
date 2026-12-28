package com.example.app21try6.firebase

import android.app.Application
import com.example.app21try6.database.VendibleDatabase
import com.example.app21try6.database.tables.Category
import com.example.app21try6.database.tables.CustomerTable
import com.example.app21try6.database.tables.DiscountTable
import com.example.app21try6.database.tables.ExpenseCategory
import com.example.app21try6.database.tables.SuplierTable
import com.google.firebase.database.DataSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Date

object SyncManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tables = mutableListOf<SyncTable<*>>()
    private var started = false
    private lateinit var appContext: Application

    private fun DataSnapshot.long(name:String) = child(name).getValue(Long::class.java)
    private fun DataSnapshot.str(name:String) = child(name).getValue(String::class.java)
    private fun DataSnapshot.bool(name:String) = child(name).getValue(Boolean::class.java)
    private fun DataSnapshot.dbl(name:String) = child(name).getValue(Double::class.java)

    fun init(application: Application){
        if (started) return
        started= true
        appContext=application

        val db = VendibleDatabase.getInstance(application)
        val suplierDao = db.suplierDao
        val categoryDao = db.categoryDao
        val ecDao = db.expenseCategoryDao
        val discountDao = db.discountDao
        val customerDao=db.customerDao

        // Keep the table order parent Chlid

        //---suplier
        tables+= SyncTable<SuplierTable>(
            node = SyncNodes.SUPLIER, scope=scope,
            getPending = {suplierDao.getAllNeedsSync()},
            idOf = {it.id}, updatedAtOf = {it.updatedAt},
            toMap = {
                mapOf("id" to it.id, "suplierName" to it.suplierName,
                    "suplierLocation" to it.suplierLocation,
                    "isDeleted" to it.isDeleted, "updatedAt" to it.updatedAt)
            },
            markSynced = {id, at -> suplierDao.markAsSynced(id,at)},
            getLocalUpdatedAt = {suplierDao.getById(it)?.updatedAt},
            fromSnapshot = {s ->
                val id = s.long("id") ?: s.key?.toLongOrNull()
                if (id==null) null else SuplierTable(
                    id = id,
                    suplierName = s.str("suplierName") ?: "",
                    suplierLocation = s.str("suplierLocation") ?: "",
                    isDeleted = s.bool("isDeleted") ?: false,
                    needsSyncs = 0,
                    updatedAt = s.long("updatedAt") ?: 0L
                )
            },
            saveFromCloud = {suplierDao.upsertFromCloud(it)}
        )

        //Category
        tables += SyncTable<Category>(
            node = SyncNodes.CATEGORY, scope = scope,
            getPending = { categoryDao.getAllNeedsSync() },
            idOf = { it.categoryCloudId }, updatedAtOf = { it.updatedAt },
            toMap = {
                mapOf("id" to it.categoryCloudId, "categoryName" to it.category_name,
                    "isDeleted" to it.isDeleted, "updatedAt" to it.updatedAt)
            },
            markSynced = { id, at -> categoryDao.markAsSynced(id, at) },
            getLocalUpdatedAt = { categoryDao.getUpdatedAt(it) },
            fromSnapshot = { s ->
                val id = s.long("id") ?: s.key?.toLongOrNull()
                if (id == null) null else Category(
                    categoryCloudId = id,
                    category_name = s.str("categoryName") ?: "",
                    needsSyncs = 0,
                    isDeleted = s.bool("isDeleted") ?: false,
                    updatedAt = s.long("updatedAt") ?: 0L
                )
            },
            saveFromCloud = { categoryDao.upsertFromCloud(it) }
        )

        // ---------- expense category ----------
        tables += SyncTable<ExpenseCategory>(
            node = SyncNodes.EXPENSE_CATEGORY, scope = scope,
            getPending = { ecDao.getAllNeedsSync() },
            idOf = { it.id }, updatedAtOf = { it.updatedAt },
            toMap = {
                mapOf("id" to it.id,
                    "name" to it.expense_category_name,
                    "categoryType" to it.categoryType,
                    "isPeriodic" to it.is_periodic,
                    "repeatPeriod" to it.repeat_period,
                    "repeatDate" to it.repeat_date?.time,
                    "isDeleted" to it.isDeleted,
                    "updatedAt" to it.updatedAt)
            },
            markSynced = { id, at -> ecDao.markAsSynced(id, at) },
            getLocalUpdatedAt = { ecDao.getUpdatedAt(it) },
            fromSnapshot = { s ->
                val id = s.long("id") ?: s.key?.toLongOrNull()
                if (id == null) null else ExpenseCategory(
                    id = id,
                    expense_category_name = s.str("name") ?: "",
                    categoryType = s.str("categoryType") ?: ExpenseCategory().categoryType,
                    is_periodic = s.bool("isPeriodic") ?: false,
                    repeat_period = s.str("repeatPeriod"),
                    repeat_date = s.long("repeatDate")?.let { Date(it) },
                    isDeleted = s.bool("isDeleted") ?: false,
                    needsSyncs = 0,
                    updatedAt = s.long("updatedAt") ?: 0L
                )
            },
            saveFromCloud = { ecDao.upsertFromCloud(it) }
        )

        // ---------- discount ----------
        tables += SyncTable<DiscountTable>(
            node = SyncNodes.DISCOUNT, scope = scope,
            getPending = { discountDao.getAllNeedsSync() },
            idOf = { it.discountId }, updatedAtOf = { it.updatedAt },
            toMap = {
                mapOf("id" to it.discountId,
                    "discountName" to it.discountName,
                    "discountValue" to it.discountValue,
                    "discountType" to it.discountType,
                    "minimumQty" to it.minimumQty,
                    "minimumTranscation" to it.minimumTranscation,
                    "vendibleLevel" to it.vendibleLevel,
                    "custLevel" to it.custLevel,
                    "custTag1" to it.custTag1,
                    "custTag2" to it.custTag2,
                    "discountDuration" to it.discountDuration?.time,
                    "custLocation" to it.custLocation,
                    "isDeleted" to it.isDeleted,
                    "updatedAt" to it.updatedAt)
            },
            markSynced = { id, at -> discountDao.markAsSynced(id, at) },
            getLocalUpdatedAt = { discountDao.getUpdatedAt(it) },
            fromSnapshot = { s ->
                val id = s.long("id") ?: s.key?.toLongOrNull()
                if (id == null) null else DiscountTable(
                    discountId = id,
                    discountName = s.str("discountName") ?: "",
                    discountValue = s.dbl("discountValue") ?: 0.0,
                    discountType = s.str("discountType") ?: "",
                    minimumQty = s.dbl("minimumQty"),
                    minimumTranscation = s.dbl("minimumTranscation"),
                    vendibleLevel = s.str("vendibleLevel"),
                    custLevel = s.str("custLevel"),
                    custTag1 = s.str("custTag1"),
                    custTag2 = s.str("custTag2"),
                    discountDuration = s.long("discountDuration")?.let { Date(it) },
                    custLocation = s.str("custLocation"),
                    isDeleted = s.bool("isDeleted") ?: false,
                    needsSyncs = 0,
                    updatedAt = s.long("updatedAt") ?: 0L
                )
            },
            saveFromCloud = { discountDao.upsertFromCloud(it) }
        )
        // ---------- customer ----------
        tables += SyncTable<CustomerTable>(
            node = SyncNodes.CUSTOMER, scope = scope,
            getPending = { customerDao.getAllNeedsSync() },
            idOf = { it.custId }, updatedAtOf = { it.updatedAt },
            toMap = {
                mapOf("id" to it.custId,
                    "customerName" to it.customerName,
                    "customerBussinessName" to it.customerBussinessName,
                    "customerLocation" to it.customerLocation,
                    "customerAddress" to it.customerAddress,
                    "customerPhoneNumber" to it.customerPhoneNumber,
                    "customerLevel" to it.customerLevel,
                    "customerTag1" to it.customerTag1,
                    "customerTag2" to it.customerTag2,
                    "customerPoint" to it.customerPoint,
                    "isDeleted" to it.isDeleted,
                    "updatedAt" to it.updatedAt)
            },
            markSynced = { id, at -> customerDao.markAsSynced(id, at) },
            getLocalUpdatedAt = { customerDao.getUpdatedAt(it) },
            fromSnapshot = { s ->
                val id = s.long("id") ?: s.key?.toLongOrNull()
                if (id == null) null else CustomerTable(
                    custId = id,
                    customerName = s.str("customerName") ?: "",
                    customerBussinessName = s.str("customerBussinessName") ?: "",
                    customerLocation = s.str("customerLocation"),
                    customerAddress = s.str("customerAddress") ?: "",
                    customerPhoneNumber = s.str("customerPhoneNumber") ?: "",
                    customerLevel = s.str("customerLevel"),
                    customerTag1 = s.str("customerTag1"),
                    customerTag2 = s.str("customerTag2"),
                    customerPoint = s.dbl("customerPoint") ?: 0.0,
                    isDeleted = s.bool("isDeleted") ?: false,
                    needsSyncs = 0,
                    updatedAt = s.long("updatedAt") ?: 0L
                )
            },
            saveFromCloud = { customerDao.upsertFromCloud(it) }
        )

        scope.launch {
            FirebaseConnection.isConnected.collect { connected->
                if (connected) uploadAll()
            }
        }
        tables.forEach { it.startListening()}
    }

    fun requestUpload(node:String){
        val table = tables.firstOrNull { it.node == node }
        if (table==null){
            SyncLog.e("requestUpload: unknown node $node")
            return
        }
        SyncLog.e("requestUpload: node $node")
        SyncWorker.enqueue(appContext)
        scope.launch { table.upload() }

    }

    suspend fun uploadAllAndCheck(): Boolean{
        tables.forEach { it.upload() }
        return tables.none { it.hasPending() }
    }

    private suspend fun uploadAll(){
        tables.forEach { it.upload() }
    }
}