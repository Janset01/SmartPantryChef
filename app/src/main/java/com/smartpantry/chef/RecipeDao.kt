package com.smartpantry.chef.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface RecipeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: Recipe): Long

    @Delete
    suspend fun deleteRecipe(recipe: Recipe)

    @Query("SELECT * FROM recipes ORDER BY id DESC")
    suspend fun getAllRecipes(): List<Recipe>

    @Query("SELECT * FROM recipes ORDER BY id DESC")
    fun observeRecipes(): kotlinx.coroutines.flow.Flow<List<Recipe>>

    @Update
    suspend fun updateRecipe(recipe: Recipe)
}