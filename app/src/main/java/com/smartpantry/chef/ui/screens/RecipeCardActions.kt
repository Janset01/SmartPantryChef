package com.smartpantry.chef.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.room.withTransaction
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Recipe
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartpantry.chef.data.RecipeEngagement
import com.smartpantry.chef.data.RecipeRatingCalculator

internal data class RecipeActions(
    val engagements: Map<Int, RecipeEngagement>,
    val toggleSaved: (Recipe) -> Unit
)

@Composable
internal fun rememberRecipeActions(db: AppDatabase): RecipeActions {
    val dao = db.recipeEngagementDao()
    val scope = rememberCoroutineScope()
    val engagements by remember(db) { dao.observeAll() }.collectAsState(initial = emptyList())
    return RecipeActions(remember(engagements) { engagements.associateBy { it.recipeId } }) { recipe ->
        scope.launch {
            db.withTransaction {
                val current = dao.getForRecipe(recipe.id) ?: RecipeEngagement(recipeId = recipe.id)
                dao.upsert(current.copy(isFavorite = !current.isFavorite))
            }
        }
    }
}

@Composable
internal fun RecipeBookmark(saved: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconToggleButton(checked = saved, onCheckedChange = { onClick() }, modifier = modifier.size(48.dp)) {
        Icon(
            if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            if (saved) "Kaydedilenlerden çıkar" else "Tarifi kaydet",
            Modifier.size(34.dp).background(Color.White, CircleShape).padding(6.dp),
            tint = if (saved) Color(0xFFBD410C) else Color(0xFF493028)
        )
    }
}

@Composable
internal fun RecipeScore(engagement: RecipeEngagement?, modifier: Modifier = Modifier) {
    val rating = engagement?.averageRating ?: 0.0
    Row(modifier.background(Color(0xF5FFFFFF), CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text("★ ", color = Color(0xFFC86A00), fontSize = 14.sp, lineHeight = 17.sp)
        Text(if (rating > 0) RecipeRatingCalculator.displayAverage(rating) else "Puansız",
            color = Color(0xFF41291D), fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
    }
}
