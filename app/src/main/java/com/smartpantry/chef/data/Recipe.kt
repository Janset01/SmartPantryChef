package com.smartpantry.chef.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recipes")
data class Recipe(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val name: String,
    val category: String,
    val preparationTime: String,
    val servings: String,
    val ingredients: String,
    val instructions: String,
    val imageUri: String?,
    @androidx.room.ColumnInfo(defaultValue = "''")
    val equipment: String = "",
    val prepMinutes: Int? = null,
    val cookMinutes: Int? = null,
    @androidx.room.ColumnInfo(defaultValue = "''")
    val tips: String = "",
    @androidx.room.ColumnInfo(defaultValue = "''")
    val difficulty: String = "",
    val communitySourceId: String? = null,
    val communityAuthor: String? = null
)
