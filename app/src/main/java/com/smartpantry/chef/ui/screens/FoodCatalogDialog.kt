package com.smartpantry.chef.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartpantry.chef.data.IngredientCategoryClassifier
import com.smartpantry.chef.data.PantryMainCategory

@Composable
internal fun FoodCatalogDialog(initialCategory: PantryMainCategory? = null, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var choosing by remember { mutableStateOf(false) }
    val categories = remember { IngredientCategoryClassifier.groupedCategoryOrder() - PantryMainCategory.OTHER }
    val foods = remember(query, category) { IngredientCategoryClassifier.searchFoods(query, category) }
    val state = rememberLazyListState()
    LaunchedEffect(query, category) { state.scrollToItem(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(category?.title ?: "Gıda kataloğu") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text("Yiyecek ara") }, singleLine = true)
                if (initialCategory == null) {
                    Box {
                        TextButton(onClick = { choosing = true }) { Text("Kategori seç ▾") }
                        DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                            DropdownMenuItem(text = { Text("Tüm yiyecekler") },
                                onClick = { category = null; choosing = false })
                            categories.forEach { group ->
                                DropdownMenuItem(text = { Text("${group.emoji} ${group.title}") },
                                    onClick = { category = group; choosing = false })
                            }
                        }
                    }
                }
                if (foods.isEmpty()) Text("Sonuç bulunamadı. Formda kendi ürün adını yazabilirsin.")
                LazyColumn(Modifier.heightIn(max = 350.dp), state = state) {
                    items(foods, key = { it }) { name ->
                        val food = IngredientCategoryClassifier.classify(name)
                        ListItem(
                            headlineContent = { Text(name) },
                            supportingContent = if (category == null) ({ Text(food.mainCategory.title) }) else null,
                            leadingContent = { Text(food.mainCategory.emoji) },
                            modifier = Modifier.clickable { onSelect(name) }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}
