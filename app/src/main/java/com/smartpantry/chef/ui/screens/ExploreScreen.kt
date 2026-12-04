package com.smartpantry.chef.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.RoomService
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.rememberAsyncImagePainter
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.data.RecipeEngagement
import com.smartpantry.chef.data.SearchHistoryStore
import com.smartpantry.chef.data.DemoRecipeVisibility
import kotlinx.coroutines.delay
import kotlin.random.Random
import java.time.LocalDate
import kotlinx.coroutines.launch

private val exploreGreen = Color(0xFFD94A12)
private val exploreGradient = Brush.verticalGradient(
    listOf(Color(0xFFFF8C35), Color(0xFFF25B18), Color(0xFFD9410C))
)
private val exploreInk = Color(0xFF241712)
private val exploreCream = Color(0xFFFFF8F2)
private val exploreCard = Color(0xFFFFFDF9)
private val exploreMuted = Color(0xFF514039)

private fun displayRecipeTitle(name: String): String {
    val locale = java.util.Locale("tr", "TR")
    return name.trim().split(Regex("\\s+")).joinToString(" ") { word ->
        word.replaceFirstChar { char -> char.titlecase(locale) }
    }
}

@Composable
fun ExploreScreen(
    onRecipeClick: (Recipe) -> Unit,
    onExplorePantry: () -> Unit,
    onSeeAll: (Int) -> Unit,
    onOpenReadyMenus: (String) -> Unit
) {
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getDatabase(context) }
    val scope = rememberCoroutineScope()
    var recipes by remember { mutableStateOf<List<Recipe>>(emptyList()) }
    var engagements by remember { mutableStateOf<Map<Int, RecipeEngagement>>(emptyMap()) }
    var search by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }
    var category by remember { mutableStateOf("Tümü") }
    var showAllRecommendations by remember { mutableStateOf(false) }
    var showAllPopular by remember { mutableStateOf(false) }
    var ingredientMode by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(true) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    var favoriteOnly by remember { mutableStateOf(false) }
    var savedOnly by remember { mutableStateOf(false) }
    val exploreScroll = rememberScrollState()
    var searchHistory by remember { mutableStateOf(SearchHistoryStore.counts(context)) }
    val hasDemo = remember(context) { context.getSharedPreferences("smartpantry_demo_v1", android.content.Context.MODE_PRIVATE).getBoolean("installed",false) }
    LaunchedEffect(search,searchOpen) {
        if (searchOpen && search.trim().length >= 3) {
            delay(1100)
            SearchHistoryStore.record(context,search)
            searchHistory = SearchHistoryStore.counts(context)
        }
    }

    LaunchedEffect(Unit) {
        recipes = DemoRecipeVisibility.visibleOnDiscover(context, database.recipeDao().getAllRecipes())
        engagements = database.recipeEngagementDao().getAll().associateBy { it.recipeId }
    }

    val searched = recipes.filter {
        (it.name.contains(search, ignoreCase = true) ||
            it.category.contains(search, ignoreCase = true) ||
            it.ingredients.contains(search, ignoreCase = true)) &&
            (category == "Tümü" || it.category == category) &&
            (!(favoriteOnly || savedOnly) || engagements[it.id]?.isFavorite == true)
    }
    val shown = when (tab) {
        0 -> searched.sortedWith(
            compareByDescending<Recipe> { SearchHistoryStore.relevance(it, searchHistory) }
                .thenByDescending { engagements[it.id]?.isFavorite == true }
                .thenByDescending { engagements[it.id]?.myRating ?: 0 }
                .thenBy { (it.id * 17 + LocalDate.now().dayOfYear * 31) % 97 }
        )
        1 -> searched.sortedWith(
            compareByDescending<Recipe> { engagements[it.id]?.averageRating ?: 0.0 }
                .thenByDescending { engagements[it.id]?.ratingCount ?: 0 }
        )
        else -> searched.sortedByDescending { it.id }
    }
    val toggleFavorite: (Recipe) -> Unit = { recipe ->
        val current = engagements[recipe.id] ?: RecipeEngagement(recipeId = recipe.id)
        val updated = current.copy(isFavorite = !current.isFavorite)
        engagements = engagements + (recipe.id to updated)
        scope.launch { database.recipeEngagementDao().upsert(updated) }
    }
    val categories = listOf("Tümü", "Kahvaltı", "Öğle Yemeği", "Akşam Yemeği",
        "Tatlı", "Çorba", "Fit", "Atıştırmalık", "Ana Yemek", "Salata", "Fırın", "Brunch")
    fun coverFor(name: String): Recipe? = recipes.firstOrNull {
        it.name.equals(name, ignoreCase = true) && !it.imageUri.isNullOrBlank()
    }


    Column(
        Modifier.fillMaxSize().background(exploreCream)
            .verticalScroll(exploreScroll).padding(horizontal = 15.dp)
    ) {
        if (hasDemo) {
            Text("DEMO İÇERİK • Örnek puanlar ve yorumlar test amaçlıdır.",
                fontSize = 10.sp, color = exploreGreen, modifier = Modifier.padding(top = 5.dp))
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
            ExploreHeaderDecoration(Modifier.matchParentSize())
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExploreChefMark(Modifier.size(22.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SmartPantryChef", fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold, color = exploreInk)
                }
                Spacer(Modifier.height(7.dp))
                Text("Keşfet", fontSize = 24.sp, lineHeight = 26.sp,
                    fontWeight = FontWeight.ExtraBold, color = exploreInk)
                Text("İlham al, yeni tarifler keşfet, sofralarını zenginleştir.",
                    fontSize = 11.sp, lineHeight = 14.sp, color = exploreInk,
                    modifier = Modifier.fillMaxWidth(0.78f).padding(top = 1.dp))
                Spacer(Modifier.height(7.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    BasicTextField(
                        value = search, onValueChange = { search = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = exploreInk, fontSize = 12.sp, lineHeight = 16.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(exploreGreen),
                        decorationBox = { inner ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFFFFCF9))
                                    .border(1.dp, Color(0xFFE8D7C8), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null,
                                    tint = exploreInk, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(7.dp))
                                Box(Modifier.weight(1f)) {
                                    if (search.isEmpty()) Text("Tarif, menü veya malzeme ara...",
                                        fontSize = 12.sp, lineHeight = 16.sp, color = exploreMuted,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    inner()
                                }
                            }
                        }
                    )
                    Box {
                        Box(
                            Modifier.size(44.dp).clickable { filterMenuOpen = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp))
                                .background(Color(0xFFFFF3E7))
                                .border(1.dp, Color(0xFFF0DCC8), RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Tune, contentDescription = "Tarif filtreleri",
                                    tint = exploreInk, modifier = Modifier.size(19.dp))
                            }
                        }
                        DropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Tüm tarifler") },
                                onClick = { category = "Tümü"; favoriteOnly = false; savedOnly = false; filterMenuOpen = false }
                            )
                            categories.drop(1).forEach { option ->
                                DropdownMenuItem(text = { Text(option) }, onClick = {
                                    category = option
                                    filterMenuOpen = false
                                })
                            }
                        }
        
                    }
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val quickLinks = listOf(
                Triple(Icons.Outlined.Explore, "Keşfet", 0), Triple(Icons.Outlined.RoomService, "Tarifler", 1),
                Triple(Icons.Outlined.Restaurant, "Menüler", 2), Triple(Icons.Outlined.StarBorder, "Favoriler", 3),
                Triple(Icons.Outlined.BookmarkBorder, "Kaydedilenler", 4)
            )
            quickLinks.forEach { (shortcutIcon, label, id) ->
                val active = (id == 0 && !favoriteOnly && !savedOnly) ||
                    (id == 3 && favoriteOnly) || (id == 4 && savedOnly)
                Column(
                    modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (active) Brush.verticalGradient(listOf(Color(0xFFFF9819), Color(0xFFEF6905))) else Brush.verticalGradient(listOf(Color(0xFFFFEBDD), Color(0xFFFFEBDD))))
                        .clickable {
                            when (id) {
                                0 -> {
                                    favoriteOnly = false
                                    savedOnly = false
                                    showAllRecommendations = false
                                    category = "Tümü"
                                    search = ""
                                    tab = 0
                                    scope.launch { exploreScroll.animateScrollTo(0) }
                                }
                                1 -> onSeeAll(5)
                                2 -> onOpenReadyMenus("all")
                                3 -> {
                                    favoriteOnly = !favoriteOnly
                                    savedOnly = false
                                    showAllRecommendations = false
                                    category = "Tümü"
                                }
                                4 -> {
                                    savedOnly = !savedOnly
                                    favoriteOnly = false
                                    category = "Tümü"
                                    search = ""
                                    tab = 0
                                    showAllRecommendations = false
                                }
                            }
                        }.padding(horizontal = 1.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(shortcutIcon, contentDescription = null, modifier = Modifier.size(20.dp),
                        tint = if (active) Color.White else Color(0xFFE9540D))
                    Spacer(Modifier.height(2.dp))
                    Text(label, fontSize = if (label == "Kaydedilenler") 10.sp else 11.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else exploreInk)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            listOf("✨ Sana Özel", "🔥 Trendler", "🌿 Yeni Tarifler").forEachIndexed { index, label ->
                val selected = tab == index
                Box(
                    Modifier.weight(1f).height(32.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Brush.verticalGradient(listOf(Color(0xFFFF9D17), Color(0xFFEF7109))) else Brush.verticalGradient(listOf(Color(0xFFFFEBDD), Color(0xFFFFEBDD))))
                        .clickable { tab = index },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (selected) Color.White else exploreInk,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Spacer(Modifier.height(23.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (savedOnly) "Kaydedilen Tarifler" else when (tab) {
                    0 -> "Sana Özel Öneriler ✨"
                    1 -> "🔥 Trend Tarifler"
                    else -> "🌿 Yeni Tarifler"
                },
                modifier = Modifier.weight(1f),
                fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = exploreInk
            )
            Text(if (savedOnly && showAllRecommendations) "Daha Az ‹" else "Tümünü Gör ›",
                modifier = Modifier.clickable {
                    if (savedOnly) showAllRecommendations = !showAllRecommendations else onSeeAll(tab)
                }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = exploreGreen)
        }
        Spacer(Modifier.height(5.dp))
        Text(
            if (savedOnly) "Kaydettiğin tarifler burada." else when (tab) {
                0 -> "Arama alışkanlıkların, favorilerin ve günlük çeşitliliğe göre önerildi."
                1 -> "Tariflerin aldığı puanlara göre sıralandı."
                else -> "En son eklenen tariflere göz at."
            },
            fontSize = 13.sp, color = exploreMuted
        )
        Spacer(Modifier.height(15.dp))
        if (shown.isEmpty()) {
            ExploreEmpty(if (savedOnly) "Henüz kaydedilmiş tarifin yok." else "Henüz bu bölümde tarif bulunmuyor.")
        } else {
            ExploreRecommendationRow(
                recipes = if (showAllRecommendations) shown else shown.take(5),
                engagements = engagements,
                onFavoriteClick = toggleFavorite,
                onRecipeClick = onRecipeClick
            )
        }

        Spacer(Modifier.height(14.dp))
        ExplorePantryBanner(onExplorePantry)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically) {
            Text("▦  Özel Menü Seçenekleri", modifier = Modifier.weight(1f), fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold, color = exploreInk)
            Text("Tümünü Gör ›", modifier = Modifier.clickable { onOpenReadyMenus("all") },
                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = exploreGreen)
        }
        Spacer(Modifier.height(12.dp))
        val specialMenus = listOf(
            Triple("misafir", "Fırında Tavuk Kanat", Color(0xFFFFE6C9)),
            Triple("dogum", "Muzlu Puding", Color(0xFFFFE1EA)),
            Triple("cay", "Pırasalı Börek", Color(0xFFF0E2F3)),
            Triple("gun", "Zeytinyağlı Pırasa", Color(0xFFFFE7CB))
        )
        specialMenus.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                pair.forEach { (id, imageName, tint) ->
                    val menu = com.smartpantry.chef.data.CuratedMenus.collections
                        .firstOrNull { it.id == id }
                    if (menu != null) {
                        ExploreSpecialMenuCard(
                            title = menu.title,
                            subtitle = menu.shortDescription,
                            icon = menu.emoji,
                            photo = coverFor(imageName)?.imageUri,
                            background = tint,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenReadyMenus(id) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("🔥 Bu Hafta Popüler", modifier = Modifier.weight(1f),
                fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = exploreInk)
            Text("Tümünü Gör ›", modifier = Modifier.clickable {
                onSeeAll(1)
            }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = exploreGreen)
        }
        Spacer(Modifier.height(13.dp))
        val popular = searched.filter { (engagements[it.id]?.ratingCount ?: 0) > 0 }
            .sortedByDescending { engagements[it.id]?.averageRating ?: 0.0 }
        if (popular.isEmpty()) {
            ExploreEmpty("Puanlanan tarifler burada görünecek.")
        } else {
            ExploreRecommendationRow(
                recipes = if (showAllPopular) popular else popular.take(5),
                engagements = engagements,
                onFavoriteClick = toggleFavorite,
                onRecipeClick = onRecipeClick
            )
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun ExploreSpecialMenuCard(
    title: String,
    subtitle: String,
    icon: String,
    photo: String?,
    background: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.height(112.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = background),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(Modifier.fillMaxSize()) {
            if (!photo.isNullOrBlank()) {
                Image(
                    painter = rememberAsyncImagePainter(photo),
                    contentDescription = "$title için örnek yemek",
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.48f)
                        .clip(RoundedCornerShape(topStart = 44.dp, bottomStart = 44.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.54f)
                .padding(start = 10.dp)) {
                Text(icon, fontSize = 22.sp)
                Spacer(Modifier.height(2.dp))
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                    color = exploreInk, lineHeight = 17.sp, maxLines = 2)
                Spacer(Modifier.height(5.dp))
                Text(subtitle, fontSize = 9.sp, color = exploreInk,
                    lineHeight = 12.sp, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.align(Alignment.BottomEnd).padding(8.dp)
                .size(25.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center) {
                Text("›", fontSize = 24.sp, color = exploreGreen)
            }
        }
    }
}

@Composable
private fun ExploreCookingPot(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val orange = Color(0xFFF36B0A)
        val dark = Color(0xFFD94B06)
        val highlight = Color(0xFFFFA72B)
        // Steam curls, lid and two handles: a compact illustrated cooking pot.
        for (x in listOf(0.33f, 0.51f, 0.69f)) {
            val steam = Path().apply {
                moveTo(w * x, h * 0.06f)
                cubicTo(w * (x - 0.13f), h * 0.16f, w * (x + 0.11f), h * 0.19f, w * x, h * 0.32f)
            }
            drawPath(steam, Color(0xFFFFA318), style = Stroke(width = w * 0.035f))
        }
        drawRoundRect(dark, topLeft = Offset(w * 0.06f, h * 0.49f),
            size = Size(w * 0.88f, h * 0.16f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.07f))
        drawRoundRect(orange, topLeft = Offset(w * 0.17f, h * 0.43f),
            size = Size(w * 0.66f, h * 0.48f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f))
        drawRoundRect(highlight, topLeft = Offset(w * 0.22f, h * 0.48f),
            size = Size(w * 0.14f, h * 0.35f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
        drawRoundRect(Color(0xFFFF9B17), topLeft = Offset(w * 0.12f, h * 0.39f),
            size = Size(w * 0.76f, h * 0.13f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.07f))
        drawRoundRect(dark, topLeft = Offset(w * 0.41f, h * 0.32f),
            size = Size(w * 0.18f, h * 0.08f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
    }
}

@Composable
private fun ExplorePhotoCard(
    recipe: Recipe,
    engagement: RecipeEngagement?,
    isPopular: Boolean = false,
    onFavoriteClick: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        Modifier.width(if (isPopular) 112.dp else 116.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = exploreCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(if (isPopular) 100.dp else 108.dp)) {
                if (!recipe.imageUri.isNullOrBlank()) {
                    Image(
                        painter = rememberAsyncImagePainter(recipe.imageUri),
                        contentDescription = recipe.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(Color(0xFFF8E7D7)),
                        contentAlignment = Alignment.Center) {
                        Text("🍽️", fontSize = 36.sp)
                    }
                }
                if (!isPopular) Box(
                    Modifier.align(Alignment.BottomStart).padding(7.dp)
                        .clip(RoundedCornerShape(13.dp)).background(Color(0xFFFFE7B4))
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    val score = engagement?.averageRating ?: 0.0
                    Text(if ((engagement?.ratingCount ?: 0) > 0)
                        "⭐ " + String.format(java.util.Locale.getDefault(), "%.1f", score)
                    else "Yeni tarif", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF402A1D))
                }
                Box(
                    Modifier.align(Alignment.TopEnd).padding(5.dp)
                        .size(32.dp).clip(CircleShape)
                        .background(Color(0xFFFDFBF8))
                        .clickable(onClick = onFavoriteClick),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (engagement?.isFavorite == true) "🍲" else "🥣",
                        fontSize = 17.sp
                    )
                }
            }
            Column(Modifier.height(65.dp).padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(displayRecipeTitle(recipe.name), fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF2B1D16), maxLines = 2, minLines = 2,
                    overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                Spacer(Modifier.height(3.dp))
                if (isPopular) {
                    val count = engagement?.ratingCount ?: 0
                    val score = engagement?.averageRating ?: 0.0
                    Text(if (count > 0) "⭐ " +
                        String.format(java.util.Locale.getDefault(), "%.1f", score)
                        else "☆ Henüz puan yok",
                        fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF493026), maxLines = 1)
                } else {
                    Text("◷  " + recipe.preparationTime, fontSize = 12.sp,
                        color = Color(0xFF6B5547), maxLines = 1,
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private val exploreRecommendationWidth = 285.dp
private val exploreRecommendationHeight = 166.dp

@Composable
internal fun ExploreRecommendationRow(
    recipes: List<Recipe>,
    engagements: Map<Int, RecipeEngagement>,
    onFavoriteClick: (Recipe) -> Unit,
    onRecipeClick: (Recipe) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cardWidth = minOf(exploreRecommendationWidth, maxWidth)
        // The viewport and every item use the same explicit height, including
        // the final row of the vertically scrolling Explore screen.
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth().height(exploreRecommendationHeight),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            items(recipes.size, key = { recipes[it].id }) { index ->
                val recipe = recipes[index]
                ExploreFeaturedRecommendationCard(
                    recipe = recipe,
                    engagement = engagements[recipe.id],
                    cardWidth = cardWidth,
                    onFavoriteClick = { onFavoriteClick(recipe) },
                    onClick = { onRecipeClick(recipe) }
                )
            }
        }
    }
}

@Composable
private fun ExploreFeaturedRecommendationCard(
    recipe: Recipe,
    engagement: RecipeEngagement?,
    cardWidth: androidx.compose.ui.unit.Dp,
    onFavoriteClick: () -> Unit,
    onClick: () -> Unit
) {
    // Match the HomeScreen "İlham Veren Tarifler" card dimensions and styling.
    Box(
        Modifier.size(width = cardWidth, height = exploreRecommendationHeight)
            .testTag("explore-recipe-card-${recipe.id}")
            .clip(RoundedCornerShape(21.dp))
            .background(Color(0xFFDDAF91))
    ) {
        Box(Modifier.fillMaxSize().clickable(onClick = onClick)) {
            if (!recipe.imageUri.isNullOrBlank()) {
                Image(
                    painter = rememberAsyncImagePainter(recipe.imageUri),
                    contentDescription = recipe.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xD92A130A))
                    )
                )
            )
            Column(Modifier.align(Alignment.BottomStart).padding(13.dp)) {
                Text(
                    displayRecipeTitle(recipe.name),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                val rating = engagement?.averageRating ?: 0.0
                Text(
                    "⭐ " + String.format(java.util.Locale.US, "%.1f", rating) +
                        "   ◷ " + recipe.preparationTime,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(10.dp).size(37.dp)
                .clip(CircleShape).background(Color.White)
                .clickable(onClick = onFavoriteClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (engagement?.isFavorite == true) "🍲" else "🥣",
                fontSize = 20.sp
            )
        }
    }
}

@Composable
private fun ExploreEmpty(message: String) {
    Card(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = exploreCard)
    ) {
        Text(message, Modifier.padding(19.dp), color = exploreMuted, fontSize = 13.sp)
    }
}


@Composable
private fun ExploreChefMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val outline = Path().apply {
            moveTo(w*.26f,h*.68f)
            cubicTo(w*.03f,h*.65f,w*.02f,h*.32f,w*.24f,h*.29f)
            cubicTo(w*.28f,h*.03f,w*.68f,h*.03f,w*.73f,h*.29f)
            cubicTo(w*.98f,h*.27f,w*.99f,h*.65f,w*.76f,h*.68f)
            lineTo(w*.76f,h*.94f)
            lineTo(w*.26f,h*.94f)
            close()
        }
        drawPath(outline, Color(0xFFF37313), style = Stroke(width = 1.6.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

@Composable
private fun ExploreHeaderDecoration(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // Soft ribbons occupy the right edge; the left text area remains cream.
        val ribbonColors = listOf(Color(0xFFFFE8CB), Color(0xFFFFF0DC), Color(0xFFFFD8A9))
        ribbonColors.forEachIndexed { i, color ->
            val dy = i * h * .095f
            val ribbon = Path().apply {
                moveTo(w*.48f,h*.71f+dy)
                cubicTo(w*.65f,h*.03f+dy,w*.78f,h*.32f+dy,w*.91f,h*.28f+dy)
                cubicTo(w*.97f,h*.27f+dy,w*.99f,h*.20f+dy,w,h*.17f+dy)
                lineTo(w,h*.31f+dy)
                cubicTo(w*.91f,h*.49f+dy,w*.77f,h*.37f+dy,w*.67f,h*.51f+dy)
                cubicTo(w*.59f,h*.62f+dy,w*.55f,h*.75f+dy,w*.48f,h*.71f+dy)
                close()
            }
            drawPath(ribbon,color)
        }
        // Vector basil sprig: no emoji, network request, or low-resolution bitmap.
        val origin = Offset(w*.88f,h*.68f)
        val scale = minOf(w*.15f,h*.44f)
        val tip = Offset(origin.x+scale*.37f,origin.y-scale*.88f)
        drawLine(Color(0xFF52712E),origin,tip,strokeWidth=1.5.dp.toPx(),
            cap=androidx.compose.ui.graphics.StrokeCap.Round)
        fun leaf(x: Float,y: Float,dx: Float,dy: Float,bend: Float) {
            val base=Offset(origin.x+x*scale,origin.y+y*scale)
            val end=Offset(base.x+dx*scale,base.y+dy*scale)
            val nx=-dy*bend*scale
            val ny=dx*bend*scale
            val shape=Path().apply {
                moveTo(base.x,base.y)
                quadraticBezierTo((base.x+end.x)*.5f+nx,(base.y+end.y)*.5f+ny,end.x,end.y)
                quadraticBezierTo((base.x+end.x)*.5f-nx,(base.y+end.y)*.5f-ny,base.x,base.y)
                close()
            }
            drawPath(shape,Brush.linearGradient(listOf(Color(0xFF8DAE42),Color(0xFF386B27)),start=base,end=end))
            drawLine(Color(0xFFD2DE8B),base,end,strokeWidth=.65.dp.toPx())
        }
        leaf(.08f,-.18f,-.68f,-.23f,.35f)
        leaf(.12f,-.30f,.64f,-.12f,.34f)
        leaf(.20f,-.49f,-.42f,-.51f,.32f)
        leaf(.25f,-.56f,.45f,-.42f,.31f)
        leaf(.36f,-.79f,-.06f,-.34f,.31f)
    }
}

@Composable
private fun ExplorePantryBanner(onClick: () -> Unit) {
    val context = LocalContext.current
    val photo = remember(context) {
        runCatching {
            context.assets.open("explore/pantry_banner.webp").use {
                android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        }.getOrNull()
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1E0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val narrow = maxWidth < 340.dp
            val textFraction = if (narrow) .57f else .55f
            Box(Modifier.fillMaxWidth().heightIn(min = maxWidth / 2.45f)) {
                if (photo != null) {
                    Box(Modifier.matchParentSize()) {
                        Image(bitmap = photo, contentDescription = null,
                            modifier = Modifier.align(Alignment.CenterEnd)
                                .fillMaxHeight().fillMaxWidth(.49f),
                            contentScale = ContentScale.Crop)
                    }
                }
                // Blend only the narrow seam, not the food itself.
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                    0f to Color(0xFFFFF1E0), .49f to Color(0xFFFFF1E0),
                    .58f to Color.Transparent, 1f to Color.Transparent
                )))
                Canvas(Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    val bottom = Path().apply {
                        moveTo(0f, h*.82f)
                        cubicTo(w*.07f,h*.85f,w*.10f,h*.98f,w*.23f,h*.99f)
                        lineTo(w*.28f,h)
                        lineTo(0f,h)
                        close()
                    }
                    drawPath(bottom,Color(0xFFFFCF95))
                    val upper = Path().apply {
                        moveTo(w*.48f,h*.22f)
                        cubicTo(w*.54f,h*.15f,w*.59f,h*.23f,w*.67f,h*.07f)
                    }
                    drawPath(upper,Color(0xFFF5A044),style=Stroke(width=1.4.dp.toPx()))
                }
                Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(textFraction)
                    .padding(start=12.dp,end=7.dp,top=12.dp,bottom=12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExploreChefMark(Modifier.size(19.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Elindeki",fontSize=17.sp,lineHeight=19.sp,
                            fontWeight=FontWeight.ExtraBold,color=exploreInk)
                        Spacer(Modifier.width(4.dp))
                        Canvas(Modifier.size(14.dp)) {
                            val c=Color(0xFFF57312)
                            val sw=2.dp.toPx()
                            drawLine(c,Offset(size.width*.1f,size.height*.4f),Offset(size.width*.25f,0f),sw,cap=androidx.compose.ui.graphics.StrokeCap.Round)
                            drawLine(c,Offset(size.width*.4f,size.height*.55f),Offset(size.width*.8f,size.height*.15f),sw,cap=androidx.compose.ui.graphics.StrokeCap.Round)
                            drawLine(c,Offset(size.width*.55f,size.height*.85f),Offset(size.width*.98f,size.height*.67f),sw,cap=androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                    Text("Malzemelerle\nLezzetli Tarifler",fontSize=17.sp,lineHeight=19.sp,
                        fontWeight=FontWeight.ExtraBold,color=exploreInk)
                    Spacer(Modifier.height(5.dp))
                    Canvas(Modifier.fillMaxWidth(.86f).height(3.dp)) {
                        val line=Path().apply {
                            moveTo(0f,size.height*.75f)
                            quadraticBezierTo(size.width*.55f,size.height*1.2f,size.width,size.height*.1f)
                        }
                        drawPath(line,Color(0xFFF57B13),style=Stroke(width=1.3.dp.toPx()))
                    }
                    Spacer(Modifier.height(5.dp))
                    Text("Kilerindekileri değerlendir, lezzetli tarifler keşfet.",
                        fontSize=12.sp,lineHeight=14.sp,color=Color(0xFF473024))
                    Spacer(Modifier.height(7.dp))
                    Box(Modifier.clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFFFF9715),Color(0xFFF05A08))))
                        .padding(horizontal=10.dp,vertical=4.dp)) {
                        Text("Hemen Keşfet ›",fontSize=12.sp,lineHeight=15.sp,
                            fontWeight=FontWeight.Bold,color=Color.White)
                    }
                }
            }
        }
    }
}
