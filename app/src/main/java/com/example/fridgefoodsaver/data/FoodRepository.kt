package com.example.fridgefoodsaver.data

import kotlinx.coroutines.flow.Flow as CoroutineFlow

class FoodRepository(
    private val foodDao: FoodDao,
    private val sessionOwnerManager: SessionOwnerManager
) {

    fun observeFoodForCurrentUser(): CoroutineFlow<List<FoodItem>> {
        val ownerKey = sessionOwnerManager.getCurrentOwnerKey()
        return foodDao.getFoodByOwner(ownerKey)
    }

    suspend fun getFoodDetail(foodId: Int): FoodItem? {
        return foodDao.getFoodById(foodId)
    }

    suspend fun addFood(
        name: String,
        category: String,
        quantity: String,
        expiryDate: String,
        notes: String = ""
    ) {
        val ownerKey = sessionOwnerManager.getCurrentOwnerKey()
        val item = FoodItem(
            ownerKey = ownerKey,
            name = name.trim(),
            category = category.trim(),
            quantity = quantity.trim(),
            expiryDate = expiryDate.trim(),
            notes = notes.trim()
        )
        foodDao.insertFood(item)
    }

    suspend fun updateFood(food: FoodItem) {
        val currentOwner = sessionOwnerManager.getCurrentOwnerKey()
        val safeOwner = if (food.ownerKey.isNotBlank()) food.ownerKey else currentOwner
        foodDao.updateFood(food.copy(ownerKey = safeOwner))
    }

    suspend fun deleteFood(food: FoodItem) {
        foodDao.deleteFood(food)
    }
}