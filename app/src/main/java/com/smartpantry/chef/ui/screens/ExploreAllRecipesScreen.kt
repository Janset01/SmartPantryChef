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
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val wave = Path().apply {
            moveTo(w*.55f,h*.32f); cubicTo(w*.7f,-h*.14f,w*.83f,h*.13f,w,h*.03f)
            lineTo(w,h*.55f); cubicTo(w*.85f,h*.4f,w*.74f,h*.22f,w*.55f,h*.32f); close()
        }
        drawPath(wave, Color(0xFFFFE4C6))
        val x = w*.79f
        val y = h*.29f
        val p = minOf(w*.20f,h*.43f)
        val orange = Color(0xFFE87922)
        val deep = Color(0xFFB94E13)
        // Pot, lid, handles and steam, drawn as scalable decoration.
        drawRoundRect(deep, Offset(x-p*.10f,y+p*.12f), Size(p*.16f,p*.14f), CornerRadius(p*.05f))
        drawRoundRect(deep, Offset(x+p*.84f,y+p*.12f), Size(p*.16f,p*.14f), CornerRadius(p*.05f))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFB56B),orange),startY=y,endY=y+p*.50f),
            Offset(x,y), Size(p*.90f,p*.54f), CornerRadius(p*.16f))
        drawOval(deep, Offset(x-p*.035f,y-p*.06f), Size(p*.97f,p*.12f))
        drawOval(Color(0xFFFFAE61), Offset(x,y-p*.09f), Size(p*.90f,p*.14f))
        drawRoundRect(deep, Offset(x+p*.36f,y-p*.18f), Size(p*.20f,p*.11f), CornerRadius(p*.04f))
        for (i in 0..1) {
            val sx = x+p*(.28f+i*.30f)
            val steam=Path().apply {
                moveTo(sx,y-p*.23f); cubicTo(sx-p*.12f,y-p*.34f,sx+p*.13f,y-p*.38f,sx,y-p*.55f)
            }
            drawPath(steam,Color(0xFFEFC099),style=Stroke(width=2.dp.toPx()))
        }
        val stem=Offset(x-p*.15f,y+p*.46f)
        val end=Offset(x-p*.51f,y-p*.13f)
        drawLine(Color(0xFF718744),stem,end,strokeWidth=1.5.dp.toPx())
        for(i in 0..2) {
            val t=(i+1)*.22f
            val base=Offset(stem.x+(end.x-stem.x)*t,stem.y+(end.y-stem.y)*t)
            for(sign in listOf(-1f,1f)) {
                val tip=Offset(base.x+p*.23f*sign,base.y-p*.19f)
                val leaf=Path().apply {
                    moveTo(base.x,base.y)
                    quadraticBezierTo(base.x+p*.18f*sign,base.y+p*.015f,tip.x,tip.y)
                    quadraticBezierTo(base.x+p*.035f*sign,base.y-p*.17f,base.x,base.y)
                    close()
                }
                drawPath(leaf,if(i%2==0) Color(0xFF849C51) else Color(0xFF627E3F))
            }
        }
    }
}
