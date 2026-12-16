package com.smartpantry.chef.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface IngredientDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredient(ingredient: Ingredient)

    @Update
    suspend fun updateIngredient(ingredient: Ingredient)

    @Delete
    suspend fun deleteIngredient(ingredient: Ingredient)

    @Query("SELECT * FROM ingredients ORDER BY id DESC")
    fun observeIngredients(): kotlinx.coroutines.flow.Flow<List<Ingredient>>

    @Query("SELECT * FROM ingredients ORDER BY id DESC")
    suspend fun getAllIngredients(): List<Ingredient>
}