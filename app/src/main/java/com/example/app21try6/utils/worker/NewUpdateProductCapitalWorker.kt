package com.example.app21try6.utils.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.app21try6.database.VendibleDatabase
import com.example.app21try6.database.models.WorkerModel
import com.example.app21try6.database.models.WorkerModelNew
import com.example.app21try6.Constants
import com.example.app21try6.Constants.DETAILED_DATE_FORMATTER
import com.example.app21try6.database.DateTypeConverter.Companion.fromDate

class NewUpdateProductCapitalWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            performUpdate()
            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure()
        }
    }
    private suspend fun performUpdate() {
        val database = VendibleDatabase.getInstance(applicationContext)
        val transactionDetailDao = database.transDetailDao
        val productDao = database.productDao

        try {

            var model: WorkerModelNew
            var id: Long

            val list = mutableListOf<WorkerModelNew>()



            id =productDao.getProductIdByProductName("ITALIANO")
            model = WorkerModelNew().apply {
                productId = id
                productCapital = 63000
                fromDate = DETAILED_DATE_FORMATTER.parse("01-04-2026 00:00")
                endDateDate = DETAILED_DATE_FORMATTER.parse("03-07-2026 00:00")
            }
            list.add(model)
            id =productDao.getProductIdByProductName("RES")
            model = WorkerModelNew().apply {
                productId = id
                productCapital = 220000
                fromDate = DETAILED_DATE_FORMATTER.parse("01-04-2026 00:00")
                endDateDate = DETAILED_DATE_FORMATTER.parse("03-07-2026 00:00")
            }
            list.add(model)
            id =productDao.getProductIdByProductName("EUROLEDER")
            model = WorkerModelNew().apply {
                productId = id
                productCapital = 230000
                fromDate = DETAILED_DATE_FORMATTER.parse("01-04-2026 00:00")
                endDateDate = DETAILED_DATE_FORMATTER.parse("03-07-2026 00:00")
            }
            list.add(model)

            id =productDao.getProductIdByProductName("MB SUPERIOR")
            model = WorkerModelNew().apply {
                productId = id
                productCapital = 145000
                fromDate = DETAILED_DATE_FORMATTER.parse("01-04-2026 00:00")
                endDateDate = DETAILED_DATE_FORMATTER.parse("03-07-2026 00:00")
            }
            list.add(model)

            id =productDao.getProductIdByProductName("MINYAK MESIN")
            model = WorkerModelNew().apply {
                productId = id
                productCapital = 40000
                fromDate = DETAILED_DATE_FORMATTER.parse("01-04-2026 00:00")
                endDateDate = DETAILED_DATE_FORMATTER.parse("03-07-2026 00:00")
            }
            list.add(model)

            id =productDao.getProductIdByProductName("MB PICASSO")
            model = WorkerModelNew().apply {
                productId = id
                productCapital = 124000
                fromDate = DETAILED_DATE_FORMATTER.parse("01-04-2026 00:00")
                endDateDate = DETAILED_DATE_FORMATTER.parse("03-07-2026 00:00")
            }
            list.add(model)

            id =productDao.getProductIdByProductName("EXCELENT CATUR")
            model = WorkerModelNew().apply {
                productId = id
                productCapital = 50000
                fromDate = DETAILED_DATE_FORMATTER.parse("01-04-2026 00:00")
                endDateDate = DETAILED_DATE_FORMATTER.parse("03-07-2026 00:00")
            }
            list.add(model)




//            model = WorkerModelNew().apply {
//                productId = id
//                productCapital = 83000
//                fromDate = DETAILED_DATE_FORMATTER.parse("01-04-2026 00:00")
//                endDateDate = DETAILED_DATE_FORMATTER.parse("08-04-2026 00:00")
//            }
//            list.add(model)



            list.forEach {

                Log.i("UpdateProfitWorker","$it")
               var  rows = transactionDetailDao.updateProductCapital(
                    it.productCapital,
                    it.productId,
                    it.fromDate,
                    it.endDateDate
                )
                Log.i("UpdateProfitWorker","$rows")
            }
        }
        catch (e: Exception){

        }

            }

}



