package com.example.app21try6.database.tables

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey


@Entity(tableName = "customer_table")
data class CustomerTable(
    @PrimaryKey
    var custId: Long=0L,
    @ColumnInfo(name = "customerName")
    var customerName:String="",
    @ColumnInfo(name = "customerBussinessName")
    var customerBussinessName:String="",//unique
    @ColumnInfo(name = "customerLocation")
    var customerLocation:String?=null,
    @ColumnInfo(name = "customerAddress")
    var customerAddress:String="",
    @ColumnInfo(name = "customerPhoneNumber")//new column
    var customerPhoneNumber:String="",//new column
    @ColumnInfo(name = "customerLevel")
    var customerLevel:String?=null,
    @ColumnInfo(name = "customerTag1")
    var customerTag1:String?=null,
    @ColumnInfo(name = "customerTag2")
    var customerTag2:String?=null,
    @ColumnInfo(name = "customerPoint")
    var customerPoint:Double=0.0,
    @ColumnInfo(name="is_deleted")
    var isDeleted: Boolean = false,
    @ColumnInfo(name = "customerCloudId")
    var customerCloudId: Long = 0L,
    @ColumnInfo(name="needs_syncs")
    var needsSyncs:Int=1,
    @ColumnInfo(name = "updatedAt", defaultValue = "0")
    var updatedAt: Long = 0L
)