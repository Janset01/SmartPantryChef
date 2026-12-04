package com.smartpantry.chef.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.rememberAsyncImagePainter
import com.smartpantry.chef.data.*

@Composable
fun ExploreAllRecipesScreen(
    mode: Int,
    onBack: () -> Unit,
    onRecipeClick: (Recipe) -> Unit
) {
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getDatabase(context) }
    var recipes by remember { mutableStateOf<List<Recipe>>(emptyList()) }
    var engagements by remember { mutableStateOf<Map<Int, RecipeEngagement>>(emptyMap()) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        recipes = DemoRecipeVisibility.visibleOnDiscover(context, database.recipeDao().getAllRecipes())
        engagements = database.recipeEngagementDao().getAll().associateBy { it.recipeId }
    }
    val title = when(mode) {
        1 -> "Bu Hafta Popüler"
        2 -> "Yeni Tarifler"
        3 -> "Haftanın Öne Çıkan 3 Tarifi"
        4 -> "Kaydedilen Favori Tarifler"
        5 -> "Tüm Tarifler"
        else -> "Sana Özel Öneriler"
    }
    val searchCounts = remember(context) { SearchHistoryStore.counts(context) }
    var weeklyViews by remember { mutableStateOf<Map<Int,Int>>(emptyMap()) }
    LaunchedEffect(Unit) {
        val since = System.currentTimeMillis() - 7L*24*60*60*1000
        weeklyViews = database.recipeViewEventDao().topSince(since)
            .associate { it.recipeId to it.viewCount }
    }
    val sorted = remember(recipes, engagements, mode, searchCounts, query, weeklyViews) {
        recipes.filter {
            (mode != 4 || engagements[it.id]?.isFavorite == true) &&
            (query.isBlank() || it.name.contains(query, true) ||
                it.category.contains(query, true) || it.ingredients.contains(query, true))
        }.let { filtered ->
            when (mode) {
                5, 4 -> filtered.sortedByDescending { it.id }
                3 -> filtered.sortedWith(compareByDescending<Recipe> { weeklyViews[it.id] ?: 0 }
                    .thenByDescending { it.id }).take(3)
                1 -> filtered.sortedWith(compareByDescending<Recipe> {
                    engagements[it.id]?.averageRating ?: 0.0
                }.thenByDescending { engagements[it.id]?.ratingCount ?: 0 })
                2 -> filtered.sortedByDescending { it.id }
                else -> filtered.sortedWith(compareByDescending<Recipe> {
                    SearchHistoryStore.relevance(it, searchCounts)
                }.thenByDescending { engagements[it.id]?.isFavorite == true }
                    .thenByDescending { it.id })
            }
        }
    }
    if (mode == 5) {
        AllRecipesCatalog(
            recipes = sorted, allCategories = recipes.map { it.category },
            engagements = engagements, query = query, onQueryChange = { query = it },
            onBack = onBack, onRecipeClick = onRecipeClick
        )
        return
    }
    Column(Modifier.fillMaxSize().background(Color(0xFFFFF8F2))) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Geri", color = Color(0xFFEC651D)) }
            Text(title, fontWeight = FontWeight.Bold, fontSize = 21.sp, color = Color(0xFF38231B))
        }
        OutlinedTextField(value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp),
            label = { Text("Bu tariflerde ara") }, singleLine = true)
        Text(sorted.size.toString() + " tarif", color = Color(0xFF86665A),
            fontSize = 12.sp, modifier = Modifier.padding(16.dp))
        LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(sorted, key = { it.id }) { recipe ->
                Card(modifier = Modifier.fillMaxWidth().clickable { onRecipeClick(recipe) },
                    shape = RoundedCornerShape(17.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!recipe.imageUri.isNullOrBlank()) {
                            Image(painter = rememberAsyncImagePainter(recipe.imageUri),
                                contentDescription = recipe.name,
                                modifier = Modifier.size(95.dp).clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop)
                        } else {
                            Box(Modifier.size(95.dp).background(Color(0xFFFFE5D1)),
                                contentAlignment = Alignment.Center) { Text("🍽️",fontSize=35.sp) }
                        }
                        Column(Modifier.weight(1f).padding(12.dp)) {
                            Text(recipe.name, fontWeight = FontWeight.Bold, color = Color(0xFF38231B))
                            Spacer(Modifier.height(5.dp))
                            Text(recipe.category + "  •  " + recipe.preparationTime,
                                color = Color(0xFF947366), fontSize = 12.sp)
                            Text("★ " + RecipeRatingCalculator.displayAverage(engagements[recipe.id]?.averageRating ?: 0.0),
                                color = Color(0xFFED6A23), fontSize = 12.sp)
                        }
                        Text("›", fontSize = 27.sp, color = Color(0xFFED6A23),
                            modifier = Modifier.padding(end = 14.dp))
                    }
                }
            }
        }
    }
}

private val catalogCream = Color(0xFFFFF4E7)
private val catalogInk = Color(0xFF412016)
private val catalogMuted = Color(0xFF79513D)
private val catalogOrange = Color(0xFFDA5008)
private val catalogBorder = Color(0xFFEACCB3)
private val catalogLocale = java.util.Locale.forLanguageTag("tr-TR")

private fun catalogMinutes(value: String): Int? {
    val text = value.lowercase(catalogLocale)
    val hours = Regex("(\\d+)\\s*(?:saat|sa\\b|h\\b)").find(text)?.groupValues?.get(1)?.toIntOrNull()
    val minutes = Regex("(\\d+)\\s*(?:dakika|dk|min|m\\b)").find(text)?.groupValues?.get(1)?.toIntOrNull()
    return if (hours != null || minutes != null) (hours ?: 0) * 60 + (minutes ?: 0)
        else Regex("\\d+").find(text)?.value?.toIntOrNull()
}

@Composable
private fun AllRecipesCatalog(
    recipes: List<Recipe>,
    allCategories: List<String>,
    engagements: Map<Int, RecipeEngagement>,
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onRecipeClick: (Recipe) -> Unit
) {
    var category by rememberSaveable { mutableStateOf("Tümü") }
    var maxMinutes by rememberSaveable { mutableStateOf(0) }
    var minRating by rememberSaveable { mutableStateOf(0) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf("Varsayılan") }
    val categories = (listOf("Tümü", "Ana Yemek", "Çorba", "Tatlı", "Kahvaltı") +
        allCategories.filter { it.isNotBlank() }).distinctBy { it.lowercase(catalogLocale) }
    val active = category != "Tümü" || maxMinutes > 0 || minRating > 0 || favoritesOnly || sort != "Varsayılan"
    val visible = remember(recipes, engagements, category, maxMinutes, minRating, favoritesOnly, sort) {
        val selected = recipes.filter { recipe ->
            val engagement = engagements[recipe.id]
            (category == "Tümü" || recipe.category.equals(category, ignoreCase = true)) &&
                (maxMinutes == 0 || (catalogMinutes(recipe.preparationTime) ?: Int.MAX_VALUE) <= maxMinutes) &&
                (minRating == 0 || ((engagement?.ratingCount ?: 0) > 0 &&
                    (engagement?.averageRating ?: 0.0) >= minRating)) &&
                (!favoritesOnly || engagement?.isFavorite == true)
        }
        when (sort) {
            "En yüksek puan" -> selected.sortedWith(compareByDescending<Recipe> { engagements[it.id]?.averageRating ?: 0.0 }
                .thenByDescending { engagements[it.id]?.ratingCount ?: 0 })
            "En kısa süre" -> selected.sortedBy { catalogMinutes(it.preparationTime) ?: Int.MAX_VALUE }
            "A–Z" -> selected.sortedWith(Comparator { a, b ->
                java.text.Collator.getInstance(catalogLocale).compare(a.name, b.name)
            })
            "En yeni" -> selected.sortedByDescending { it.id }
            else -> selected
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(catalogCream, Color(0xFFFFF8F2)))),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        item {
            Column {
                Box(Modifier.fillMaxWidth()) {
                    CatalogHeaderArt(Modifier.matchParentSize())
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
                            Text("← Geri", color = catalogOrange, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        Text("Tüm Tarifler", fontFamily = FontFamily.Serif,
                            fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold,
                            color = catalogInk, modifier = Modifier.fillMaxWidth(.77f))
                        Spacer(Modifier.height(13.dp))
                        BasicTextField(
                            value = query, onValueChange = onQueryChange, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(color = catalogInk, fontSize = 14.sp),
                            cursorBrush = SolidColor(catalogOrange),
                            decorationBox = { inner ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 46.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(Color(0xFFFFFCF8))
                                        .border(1.dp, catalogBorder, RoundedCornerShape(24.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Search, null, tint = catalogMuted, modifier = Modifier.size(21.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Box(Modifier.weight(1f)) {
                                        if (query.isEmpty()) Text("Bu tariflerde ara", color = catalogMuted, fontSize = 14.sp)
                                        inner()
                                    }
                                    if (query.isNotEmpty()) {
                                        Text("×", color = catalogOrange, fontSize = 22.sp,
                                            modifier = Modifier.clickable { onQueryChange("") }.padding(horizontal = 5.dp))
                                    }
                                }
                            }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    CatalogFilter("Kategori", Icons.Outlined.GridView, category != "Tümü", categories, category) { category = it }
                    val durations = listOf("Tümü", "15 dk", "30 dk", "45 dk", "60 dk")
                    CatalogFilter("Süre", Icons.Outlined.AccessTime, maxMinutes > 0, durations,
                        if (maxMinutes == 0) "Tümü" else "$maxMinutes dk") {
                        maxMinutes = it.substringBefore(" ").toIntOrNull() ?: 0
                    }
                    CatalogFilter("Puan", Icons.Outlined.StarBorder, minRating > 0,
                        listOf("Tümü", "3 ve üzeri", "4 ve üzeri", "5 yıldız"),
                        when (minRating) { 3 -> "3 ve üzeri"; 4 -> "4 ve üzeri"; 5 -> "5 yıldız"; else -> "Tümü" }) {
                        minRating = it.substringBefore(" ").toIntOrNull() ?: 0
                    }
                    CatalogPill("Favoriler", Icons.Outlined.FavoriteBorder, favoritesOnly, false) {
                        favoritesOnly = !favoritesOnly
                    }
                    CatalogFilter("Sırala", Icons.Outlined.SwapVert, sort != "Varsayılan",
                        listOf("Varsayılan", "En yüksek puan", "En kısa süre", "A–Z", "En yeni"), sort) { sort = it }
                }
                Spacer(Modifier.height(11.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    categories.forEach { option ->
                        CatalogPill(option, null, category == option, false) { category = option }
                    }
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${visible.size} tarif", color = catalogMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    if (active || query.isNotBlank()) TextButton(onClick = {
                        category = "Tümü"; maxMinutes = 0; minRating = 0
                        favoritesOnly = false; sort = "Varsayılan"; onQueryChange("")
                    }) { Text("Filtreleri temizle", color = catalogOrange, fontSize = 12.sp) }
                }
            }
        }
        if (visible.isEmpty()) item {
            Text("Bu filtrelere uygun tarif bulunamadı. Filtreleri değiştirerek tekrar dene.",
                color = catalogMuted, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
        }
        items(visible, key = { it.id }) { recipe ->
            CatalogRecipeCard(recipe, engagements[recipe.id], onClick = { onRecipeClick(recipe) })
        }
    }
}

@Composable
private fun CatalogPill(label: String, icon: ImageVector?, selected: Boolean, dropdown: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.clip(shape)
            .background(if (selected) Brush.verticalGradient(listOf(Color(0xFFFF871C), Color(0xFFE75B0A)))
                else Brush.verticalGradient(listOf(Color(0xFFFFFCF8), Color(0xFFFFF1E3))))
            .border(1.dp, if (selected) Color(0xFFE75B0A) else catalogBorder, shape)
            .clickable(onClick = onClick).heightIn(min = 42.dp)
            .padding(horizontal = if (icon == null) 14.dp else 7.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tint = if (selected) Color.White else catalogInk
        if (icon != null) {
            Icon(icon, null, tint = if (selected) Color.White else catalogOrange, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, fontSize = 12.sp, lineHeight = 15.sp, color = tint, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (dropdown) Icon(Icons.Outlined.KeyboardArrowDown, null, tint = tint, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun CatalogFilter(label: String, icon: ImageVector, active: Boolean, options: List<String>,
                          selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        CatalogPill(label, icon, active, true) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(if (option == selected) "✓  $option" else option, color = catalogInk) },
                    onClick = { onSelect(option); expanded = false })
            }
        }
    }
}

@Composable
private fun CatalogRecipeCard(recipe: Recipe, engagement: RecipeEngagement?, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFCF9)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(100.dp).height(88.dp).clip(RoundedCornerShape(13.dp))
                .background(Color(0xFFFFE6D0)), contentAlignment = Alignment.Center) {
                if (!recipe.imageUri.isNullOrBlank()) {
                    Image(painter = rememberAsyncImagePainter(recipe.imageUri), contentDescription = recipe.name,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Outlined.Restaurant, null, tint = catalogOrange, modifier = Modifier.size(32.dp))
                }
            }
            Column(Modifier.weight(1f).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
                Text(recipe.name.replaceFirstChar { it.titlecase(catalogLocale) },
                    fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold,
                    color = catalogInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFFFE6CE))
                    .padding(horizontal = 7.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Restaurant, null, tint = catalogOrange, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(recipe.category, color = catalogInk, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AccessTime, null, tint = catalogMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(recipe.preparationTime, color = catalogMuted, fontSize = 12.sp, modifier = Modifier.weight(1f, fill = false))
                    Text("  |  ", color = catalogBorder, fontSize = 12.sp)
                    Text("★", color = catalogOrange, fontSize = 15.sp)
                    Spacer(Modifier.width(3.dp))
                    Text(RecipeRatingCalculator.displayAverage(engagement?.averageRating ?: 0.0),
                        color = catalogOrange, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Icon(Icons.Outlined.KeyboardArrowRight, "Tarifi aç", tint = catalogOrange, modifier = Modifier.size(23.dp))
        }
    }
}

@Composable
private fun CatalogHeaderArt(modifier: Modifier) {
    val art = remember {
        val bytes = android.util.Base64.decode(catalogApprovedHeaderImage, android.util.Base64.DEFAULT)
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }
    Box(modifier) {
        if (art != null) {
            Box(Modifier.align(Alignment.TopEnd).fillMaxWidth(.55f).aspectRatio(380f / 146f)) {
                Image(bitmap = art, contentDescription = null,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                // Only soften the outer left seam; preserve the original pot, fabric and leaves.
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                    0f to catalogCream, .15f to Color.Transparent, 1f to Color.Transparent
                )))
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    0f to Color.Transparent, .94f to Color.Transparent, 1f to catalogCream
                )))
            }
        }
    }
}

// Cropped directly from the approved full-resolution catalog mockup.
private const val catalogApprovedHeaderImage = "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"
