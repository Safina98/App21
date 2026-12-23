package com.example.app21try6.transaction.transactiondetail

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.example.app21try6.database.tables.TransactionDetail

data class TransactionDetailWithProduct(
    @Embedded val transactionDetail: TransactionDetail,
    @ColumnInfo(name = "productCloudId") val productCloudId: Long,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "discount_id") val discountId: Long?,
    @ColumnInfo(name = "product_price") val productPrice:Int?
)