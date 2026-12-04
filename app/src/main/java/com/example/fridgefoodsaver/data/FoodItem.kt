package com.example.fridgefoodsaver.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "food_items")
data class FoodItem(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val ownerKey: String = "",

    val name: String,

    val category: String,

    val quantity: String,

    val expiryDate: String,

    val notes: String = ""
)
