package com.example.app21try6.database.repositories

import android.app.Application
import android.util.Log
import androidx.lifecycle.LiveData
import com.example.app21try6.database.VendibleDatabase

import com.example.app21try6.database.models.PaymentModel
import com.example.app21try6.database.tables.CustomerTable
import com.example.app21try6.database.tables.DiscountTable
import com.example.app21try6.database.tables.DiscountTransaction
import com.example.app21try6.database.tables.Payment
import com.example.app21try6.firebase.SyncManager
import com.example.app21try6.firebase.SyncNodes
import com.example.app21try6.statement.DiscountAdapterModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class DiscountRepository(
    private val application: Application
) {


    private val customerDao = VendibleDatabase.getInstance(application).customerDao
    private val discountTransDao = VendibleDatabase.getInstance(application).discountTransDao
    private val discountDao = VendibleDatabase.getInstance(application).discountDao
    private val paymentDao = VendibleDatabase.getInstance(application).paymentDao

    // Local write first (needsSyncs = 1), then this. Never blocks, never throws.


    //.................................Discount (synced)................................................
    suspend fun insertDiscount(discountTable: DiscountTable) {
        withContext(Dispatchers.IO) {
            try {
                discountTable.needsSyncs = 1
                discountTable.isDeleted = false
                discountTable.updatedAt = System.currentTimeMillis()
                discountDao.insert(discountTable)
            }catch (e: Exception){

            }

        }
        SyncManager.requestUpload(SyncNodes.DISCOUNT)

    }

    // Soft delete: the row is marked deleted, pushed, then removed locally once Firebase confirms.
    // Note: discountName is unique, so the same name can't be re-created until that sync completes.
    suspend fun deleteDiscountFromDB(id: Long) {
        withContext(Dispatchers.IO) {
            //discountDao.delete(id)
            discountDao.softDelete(id, System.currentTimeMillis())
        }
        SyncManager.requestUpload(SyncNodes.DISCOUNT)
    }

    suspend fun updateDiscountFromDB(discountTable: DiscountTable) {
        withContext(Dispatchers.IO) {
            discountTable.needsSyncs = 1
            discountTable.isDeleted = false
            discountTable.updatedAt = System.currentTimeMillis()
            discountDao.update(discountTable)
        }
        SyncManager.requestUpload(SyncNodes.DISCOUNT)

    }
    fun getAllDicountName(): LiveData<List<String>> {
        return discountDao.getAllDiscountName()
    }
    suspend fun getAllDicountNameList(): List<DiscountTable> {
        return withContext(Dispatchers.IO) { discountDao.getAllDiscountList() }
    }

    fun getAllDiscount(): LiveData<List<DiscountAdapterModel>> { return discountDao.getAllDiscount() }

    suspend fun getDiscountNameById(id: Long?): String? {
        return withContext(Dispatchers.IO) { discountDao.getDiscountNameById(id) }
    }
    suspend fun getDiscountIdByName(discName: String): Long? {
        return withContext(Dispatchers.IO) {
            discountDao.getDiscountIdByName(discName)
        }
    }


    //.................................DiscountTrans/................................................
    fun getTransactionTotalDiscounts(id: Long): LiveData<Double> {
        return discountTransDao.getTotalDiscountBySumId(id)
    }
    fun getTransactionDiscounts(id: Long): LiveData<List<PaymentModel>> {
        return discountTransDao.selectDiscAsPaymentModel(id)
    }
    suspend fun deleteTransactionDiscount(id: Long) {
        withContext(Dispatchers.IO) {
            discountTransDao.delete(id)
        }
    }
    suspend fun selectExistingDiscount(sumId: Long, discName: String): DiscountTransaction? {
        return withContext(Dispatchers.IO) { discountTransDao.selectDiscTransBySumIdAndDiscName(sumId, discName) }
    }
    suspend fun insertTransactionDiscount(discount: DiscountTransaction) {
        withContext(Dispatchers.IO) {
            discountTransDao.insert(discount)
        }
    }
    suspend fun updateTransactionDiscount(id: Long, ammount: Double) {
        withContext(Dispatchers.IO) {
            discountTransDao.updateById(id, ammount)
        }
    }

    suspend fun getDiscountTransactionList(id: Long): List<DiscountTransaction> {
        return withContext(Dispatchers.IO) { discountTransDao.getDiscountListBySumId(id) }
    }

    suspend fun assignCloudIdToDiscountTransactionTable(cloudId: Long, id: Int) {
        withContext(Dispatchers.IO) {
            discountTransDao.assignDiscountTransactionCloudID(cloudId, id)
        }
    }

    suspend fun getAllDiscountTransactionTable(): List<DiscountTransaction> {
        return withContext(Dispatchers.IO) {
            discountTransDao.selectAllDiscountTransactionTable()
        }
    }

    //..................................Payment....................................................../
    fun getTransactionPayments(id: Long): LiveData<List<PaymentModel>> {
        return paymentDao.selectPaymentModelBySumId(id)
    }
    suspend fun getTransactionTotalPayment(id: Long): Int {
        return withContext(Dispatchers.IO) {
            paymentDao.selectSumFragmentBySumId(id)
        }
    }

    suspend fun updatePayment(payment: Payment) {
        withContext(Dispatchers.IO) {
            paymentDao.update(payment)
        }
    }
    suspend fun deletePayment(id: Long) {
        withContext(Dispatchers.IO) {
            paymentDao.deletePayment(id)
        }
    }
    suspend fun insertPayment(payment: Payment) {
        withContext(Dispatchers.IO) {
            paymentDao.insert(payment)
        }
    }

    suspend fun assignCloudIdToPaymentTable(cloudId: Long, id: Int) {
        withContext(Dispatchers.IO) {
            paymentDao.assignPaymentCloudID(cloudId, id)
        }
    }

    suspend fun getAllPaymentTable(): List<Payment> {
        return withContext(Dispatchers.IO) {
            paymentDao.selectAllPaymentTable()
        }
    }

    //..................................CustomerDao.............................................../
    fun getAllCustomers(): LiveData<List<CustomerTable>> {
        return customerDao.allCustomer()
    }
    fun getAllCustomersFlow(): Flow<List<CustomerTable>> {
        return customerDao.allCustomerFlow()
    }

    suspend fun getCustomerByName(name: String): CustomerTable? {
        return withContext(Dispatchers.IO) { customerDao.getCustomerByName(name) }
    }
    suspend fun getCustomerId(name: String): Long? {
        return withContext(Dispatchers.IO) {
            customerDao.getIdByName(name)
        }
    }

    suspend fun assignCloudIdToCustomerTable(cloudId: Long, id: Int) {
        withContext(Dispatchers.IO) {
            customerDao.assignCustomerCloudID(cloudId, id)
        }
    }

    suspend fun getAllCustomerTable(): List<CustomerTable> {
        return withContext(Dispatchers.IO) {
            customerDao.selectAllCustomerTable()
        }
    }
    suspend fun getAllCustomerNameList(): List<String> {
        return withContext(Dispatchers.IO) {
            val list = customerDao.selectAllCustomerNameList()
            val modifiedList = listOf("ALL") + list // Create a new list with the added value
            modifiedList // Return the modified list
        }
    }
    suspend fun getCustomersWithDuplicateId(): List<CustomerTable> {
        return withContext(Dispatchers.IO) {
            customerDao.getCustomersWithDuplicateCloudId()
        }
    }

    suspend fun updateCustomerToDB(customerTable: CustomerTable) {
        withContext(Dispatchers.IO) {
            if (customerTable.custId != 0L) {
                customerTable.customerCloudId = System.currentTimeMillis()
                customerDao.update(customerTable)
            } else {
                Log.i("InsertProbs", "Insert")
                customerDao.insert(customerTable)
            }

        }
    }
    suspend fun deleteCustomerToDB(customerTable: CustomerTable) {
        withContext(Dispatchers.IO) {
            customerDao.delete(customerTable)
        }
    }
    suspend fun getCustomerPhoneNumber(id: Long?): String? {
        return withContext(Dispatchers.IO) {
            customerDao.getCustomerPhoneNumber(id)
        }
    }

}