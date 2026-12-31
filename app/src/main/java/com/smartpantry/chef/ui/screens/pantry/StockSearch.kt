package com.smartpantry.chef.ui.screens.pantry

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartpantry.chef.data.*
import com.smartpantry.chef.ui.screens.normalizePantryIngredientName

internal fun searchStock(stock: List<Ingredient>, query: String): List<ProductStock> {
    val term = normalizePantryIngredientName(query)
    if (term.isBlank()) return emptyList()
    return stock.groupBy { IngredientCategoryClassifier.classify(it).mainCategory }
        .flatMap { (category, entries) ->
            groupStock(entries).filter { product ->
                product.batches.any { item ->
                    listOf(item.name, item.storageLocation, category.title, IngredientCategoryClassifier.classify(item).subCategory)
                        .any { normalizePantryIngredientName(it).contains(term) }
                }
            }
        }.sortedBy { !normalizePantryIngredientName(it.first.name).startsWith(term) }
}

@Composable
internal fun StockSearch(
    ingredients: List<Ingredient>,
    enabled: Boolean,
    onNewPurchase: (ProductStock) -> Unit,
    onMove: (ProductStock) -> Unit,
    onUse: (ProductStock) -> Unit,
    onEdit: (Ingredient) -> Unit,
    onDelete: (Ingredient) -> Unit,
    onExpired: (ProductStock, Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize()) {
        if (enabled) {
            OutlinedTextField(query, { query = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                placeholder = { Text("Tüm stoklarda ara") },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = ""; focus.clearFocus() }) {
                        Icon(Icons.Outlined.Close, "Aramayı temizle")
                    }
                })
        }
        if (!enabled || query.isBlank()) {
            content()
        } else {
            val results = remember(ingredients, query) { searchStock(ingredients, query) }
            val state = rememberLazyListState()
            LaunchedEffect(query) { state.scrollToItem(0) }
            Text(if (results.isEmpty()) "Stoklarda eşleşme bulunamadı." else "${results.size} sonuç",
                Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
            LazyColumn(Modifier.fillMaxWidth(), state = state, contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.first.id }) { stock ->
                    Surface(shape = MaterialTheme.shapes.medium, color = Color.White) {
                        Column {
                            Text(stock.first.storageLocation, Modifier.padding(start = 12.dp, top = 8.dp),
                                color = Color(0xFF725D51), fontSize = 13.sp)
                            ProductRow(stock, onNewPurchase, onUse, onEdit, onDelete, onExpired, onMove)
                        }
                    }
                }
            }
        }
    }
}
