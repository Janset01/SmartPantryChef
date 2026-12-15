package com.smartpantry.chef.ui.screens

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.rememberAsyncImagePainter
import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.data.RecipeCategories
import com.smartpantry.chef.data.RecipeEngagement

private val searchInk = Color(0xFF201612)
private val searchOrange = Color(0xFFE94D10)
private val searchCream = Color(0xFFFFF8F2)
private val searchMuted = Color(0xFF51453D)

@Composable
internal fun RecipeFilterDialog(filters: RecipeSearchFilters, onChange: (RecipeSearchFilters) -> Unit, onDismiss: () -> Unit, onApply: () -> Unit) {
    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Tarif Filtreleri", Modifier.weight(1f), color = searchInk,
                    fontWeight = FontWeight.Bold)
                IconButton(onClick = { onDismiss() }) {
                    Icon(Icons.Default.Close, contentDescription = "Filtreleri kapat",
                        tint = searchOrange)
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Kategori", fontWeight = FontWeight.Bold, color = searchInk)
                Column {
                    RecipeCategories.filters.chunked(3).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            group.forEach { category ->
                                FilterChip(
                                    selected = filters.category == category,
                                    onClick = { onChange(filters.copy(category = category)) },
                                    label = { Text(category, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFFFD4B8),
                                        selectedLabelColor = searchInk
                                    )
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Hazırlama süresi", fontWeight = FontWeight.Bold, color = searchInk)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 15, 30, 60).forEach { minutes ->
                        FilterChip(
                            selected = filters.maxMinutes == minutes,
                            onClick = { onChange(filters.copy(maxMinutes = minutes)) },
                            label = { Text(if (minutes == 0) "Tümü" else "≤ ${minutes} dk",
                                fontSize = 11.sp) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = filters.highRatedOnly,
                        onCheckedChange = { onChange(filters.copy(highRatedOnly = it)) },
                        colors = CheckboxDefaults.colors(checkedColor = searchOrange))
                    Text("4.0 ve üzeri puan", color = searchInk)
                }
                Text("Sıralama", fontWeight = FontWeight.Bold, color = searchInk)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("En yeni", "En yüksek puan").forEach { option ->
                        FilterChip(
                            selected = filters.sort == option,
                            onClick = { onChange(filters.copy(sort = option)) },
                            label = { Text(option, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply() },
                colors = ButtonDefaults.buttonColors(containerColor = searchOrange)
            ) { Text("Sonuçları Göster") }
        },
        dismissButton = {
            TextButton(onClick = {
                onChange(RecipeSearchFilters())
            }) { Text("Sıfırla", color = searchOrange) }
        },
        containerColor = searchCream
    )

}

@Composable
internal fun RecipeSearchResults(recipes: List<Recipe>, engagements: Map<Int, RecipeEngagement>, filters: RecipeSearchFilters, onClose: () -> Unit, onEditFilters: () -> Unit, onRecipeClick: (Recipe) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tarif Ara", Modifier.weight(1f), fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold, color = searchInk)
            IconButton(onClick = {
                onClose()
            }) {
                Icon(Icons.Default.Close, contentDescription = "Aramayı kapat",
                    tint = searchOrange)
            }
        }
        Text("${recipes.size} tarif bulundu", color = searchMuted, fontSize = 12.sp)
        if (filters.isActive) {
            TextButton(onClick = { onEditFilters() }) {
                Text("Aktif filtreler · Düzenle", color = searchOrange)
            }
        }
        Spacer(Modifier.height(12.dp))
        // Rows share the parent's scroll container; an odd final card keeps half width.
        recipes.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { recipe ->
                    RecipeSearchCard(recipe, engagements[recipe.id],
                        onClick = { onRecipeClick(recipe) }, modifier = Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (recipes.isEmpty()) {
            Text("Bu arama ve filtrelerle eşleşen tarif bulunamadı.",
                color = searchMuted, modifier = Modifier.padding(top = 24.dp))
        }
    }
}

@Composable
private fun RecipeSearchCard(recipe: Recipe, engagement: RecipeEngagement?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFFECD5C7)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFCF9)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.45f)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFDABC), Color(0xFFFFEBDD)))),
            contentAlignment = Alignment.Center) {
            if (!recipe.imageUri.isNullOrBlank()) {
                Image(rememberAsyncImagePainter(recipe.imageUri), contentDescription = null,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RecipeCookingPot(Modifier.size(64.dp))
                    Text("Fotoğraf yok", color = searchMuted, fontSize = 10.sp,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = .55f))
                            .padding(horizontal = 10.dp, vertical = 2.dp))
                }
            }
        }
        Column(Modifier.padding(10.dp)) {
            Text(recipe.name, color = searchInk, fontSize = 15.sp, lineHeight = 19.sp,
                fontWeight = FontWeight.Bold, minLines = 2, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AccessTime, contentDescription = null,
                    tint = searchMuted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(recipe.preparationTime, color = searchMuted, fontSize = 12.sp,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                Box(Modifier.width(1.dp).height(14.dp).background(Color(0xFFECD5C7)))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Default.Star, contentDescription = "Puan",
                    tint = searchOrange, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(3.dp))
                Text(String.format(java.util.Locale.US, "%.1f", engagement?.averageRating ?: 0.0),
                    color = searchInk, fontSize = 12.sp)
            }
        }
    }
}

@Composable
internal fun RecipeFilterButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp))
            .background(Color(0xFFFFF3E7))
            .border(1.dp, Color(0xFFF0DCC8), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Tune, contentDescription = "Tarif filtreleri",
                tint = searchInk, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
internal fun RecipeSearchBar(query: String, onQueryChange: (String) -> Unit, onSearch: () -> Unit, onFilter: () -> Unit, modifier: Modifier = Modifier) {
                Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    BasicTextField(
                        value = query, onValueChange = onQueryChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = Color(0xFF241712), fontSize = 12.sp, lineHeight = 16.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFFD94A12)),
                        decorationBox = { inner ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFFFFCF9))
                                    .border(1.dp, Color(0xFFE8D7C8), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Tarif ara",
                                    tint = Color(0xFF241712), modifier = Modifier.size(18.dp).clickable { onSearch() })
                                Spacer(Modifier.width(7.dp))
                                Box(Modifier.weight(1f)) {
                                    if (query.isEmpty()) Text("Tarif, malzeme veya kategori ara...",
                                        fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFF514039),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    inner()
                                }
                            }
                        }
                    )
                    RecipeFilterButton(onClick = onFilter)
                }
}

internal val recipeSearchFiltersSaver = androidx.compose.runtime.saveable.listSaver<RecipeSearchFilters, Any>(
    save = { listOf(it.category, it.maxMinutes, it.highRatedOnly, it.sort) },
    restore = { RecipeSearchFilters(it[0] as String, it[1] as Int, it[2] as Boolean, it[3] as String) }
)
