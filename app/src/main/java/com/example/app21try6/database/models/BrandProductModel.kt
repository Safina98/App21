package com.example.app21try6.database.models

data class BrandProductModel (
    var id: Long,
    var parentId:Long?,
    var name:String
)
//todo delete later
data class BrandProductModelNew (
    var id: Long,
    var parentId:Long?,
    var name:String,
    var parentName: String?
)