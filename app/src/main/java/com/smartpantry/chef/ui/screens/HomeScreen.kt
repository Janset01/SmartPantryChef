package com.smartpantry.chef.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.rememberAsyncImagePainter
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.data.RecipeEngagement
import com.smartpantry.chef.data.DemoRecipeVisibility
import com.smartpantry.chef.data.SearchHistoryStore
import kotlinx.coroutines.launch
import kotlin.math.sin

private val homeInk = Color(0xFF201612)
private val homeOrange = Color(0xFFE94D10)
private val homeCream = Color(0xFFFFF8F2)
private val homeMuted = Color(0xFF51453D)
private val homeGradient = Brush.horizontalGradient(listOf(Color(0xFFFF8D34), Color(0xFFF05A15), Color(0xFFD83D0A)))

@Composable
fun HomeScreen(
    onRecipeClick: (Recipe) -> Unit = {},
    homeReturnSignal: Int = 0,
    onExplore: () -> Unit = {},
    onFeaturedRecipesClick: () -> Unit = {},
    onCategoryClick: (String) -> Unit = {},
    onPantryClick: () -> Unit = {},
    onMyRecipesClick: () -> Unit = {},
    onAddRecipeClick: () -> Unit = {},
    onFavoritesClick: () -> Unit = {},
    onWeeklyPlannerClick: () -> Unit = {},
    onProfessionalCollectionClick: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getDatabase(context) }
    val scope = rememberCoroutineScope()
    var recipes by remember { mutableStateOf<List<Recipe>>(emptyList()) }
    var engagements by remember { mutableStateOf<Map<Int, RecipeEngagement>>(emptyMap()) }
    var search by remember { mutableStateOf("") }
    LaunchedEffect(search) {
        if (search.trim().length >= 3) {
            kotlinx.coroutines.delay(1300)
            SearchHistoryStore.record(context, search)
        }
    }
    var searchOpen by remember { mutableStateOf(false) }
    var filtersOpen by remember { mutableStateOf(false) }
    var searchCategory by remember { mutableStateOf("Tümü") }
    var searchMaxMinutes by remember { mutableIntStateOf(0) }
    var searchMinRating by remember { mutableStateOf(false) }
    var searchSort by remember { mutableStateOf("En yeni") }
    // The Home tab remains selected during inline search. Explicit Home taps
    // must close the result overlay even when selectedIndex is already zero.
    LaunchedEffect(homeReturnSignal) {
        if (homeReturnSignal > 0) {
            searchOpen = false
            filtersOpen = false
            search = ""
            searchCategory = "Tümü"
            searchMaxMinutes = 0
            searchMinRating = false
            searchSort = "En yeni"
        }
    }
    val searchCategories = listOf("Tümü", "Ana Yemek", "Salata", "Tatlı", "Çorba",
        "Fırın", "Kahvaltı", "Atıştırmalık", "Öğle Yemeği", "Brunch", "Akşam Yemeği", "Fit")
    val filteredHomeRecipes = remember(recipes, engagements, search, searchCategory, searchMaxMinutes, searchMinRating, searchSort) {
        val query = search.trim()
        val matched = recipes.filter { recipe ->
            (query.isEmpty() || recipe.name.contains(query, ignoreCase = true) ||
                recipe.category.contains(query, ignoreCase = true) ||
                recipe.ingredients.contains(query, ignoreCase = true)) &&
                (searchCategory == "Tümü" || recipe.category == searchCategory) &&
                (searchMaxMinutes == 0 || (Regex("\\d+").find(recipe.preparationTime)?.value?.toIntOrNull()
                    ?: Int.MAX_VALUE) <= searchMaxMinutes) &&
                (!searchMinRating || (engagements[recipe.id]?.averageRating ?: 0.0) >= 4.0)
        }
        if (searchSort == "En yüksek puan") matched.sortedWith(
            compareByDescending<Recipe> { engagements[it.id]?.averageRating ?: 0.0 }
                .thenByDescending { it.id }
        ) else matched.sortedByDescending { it.id }
    }
    var selectedDay by remember { mutableIntStateOf(0) }
    var showPlanner by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var featuredIndex by remember { mutableIntStateOf(0) }
    var weeklyViewCounts by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    LaunchedEffect(Unit) {
        recipes = DemoRecipeVisibility.visibleOnDiscover(context, db.recipeDao().getAllRecipes())
        engagements = db.recipeEngagementDao().getAll().associateBy { it.recipeId }
        val sevenDaysAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        weeklyViewCounts = db.recipeViewEventDao().topSince(sevenDaysAgo)
            .associate { it.recipeId to it.viewCount }
        db.recipeViewEventDao().deleteBefore(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000)
    }
    val featured = remember(recipes, weeklyViewCounts) {
        recipes.sortedWith(
            compareByDescending<Recipe> { weeklyViewCounts[it.id] ?: 0 }
                .thenByDescending { it.id }
        ).take(3)
    }
    LaunchedEffect(featured.map { it.id }) {
        featuredIndex = 0
        if (featured.size > 1) {
            while (true) {
                delay(5000)
                featuredIndex = (featuredIndex + 1) % featured.size
            }
        }
    }
    val toggleFavorite: (Recipe) -> Unit = { recipe ->
        val current = engagements[recipe.id] ?: RecipeEngagement(recipeId = recipe.id)
        val updated = current.copy(isFavorite = !current.isFavorite)
        engagements = engagements + (recipe.id to updated)
        scope.launch { db.recipeEngagementDao().upsert(updated) }
    }
    val homeScrollState = rememberScrollState()
    val defaultFling = ScrollableDefaults.flingBehavior()
    val gentleFling = remember(defaultFling) {
        object : FlingBehavior {
            override suspend fun androidx.compose.foundation.gestures.ScrollScope.performFling(initialVelocity: Float): Float {
                return with(defaultFling) { performFling(initialVelocity * 0.72f) }
            }
        }
    }
    // Animate the wave in time, not only when the scroll position changes.
    val waveTransition = rememberInfiniteTransition(label = "homeWave")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val waveStrength by animateFloatAsState(
        targetValue = if (homeScrollState.isScrollInProgress) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "waveStrength"
    )
    val darkness by animateFloatAsState(
        targetValue = (homeScrollState.value / 560f).coerceIn(0f, 0.50f),
        animationSpec = tween(durationMillis = 180),
        label = "heroDarkness"
    )
    Box(Modifier.fillMaxSize().background(homeCream)) {
        // Hero stays fixed behind the scrolling foreground sheet.
        Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(124.dp))
        if (featured.isNotEmpty()) {
            val recipe = featured[featuredIndex.coerceIn(0, featured.lastIndex)]
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 2.dp)
                    .height(344.dp).clip(RoundedCornerShape(25.dp))
                    .clickable { onFeaturedRecipesClick() }
            ) {
                if (!recipe.imageUri.isNullOrBlank()) {
                    Image(rememberAsyncImagePainter(recipe.imageUri), recipe.name,
                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Box(Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(listOf(Color(0xFF452114), Color(0xFFB75A26)))))
                }
                Box(Modifier.fillMaxSize()
                    .background(Brush.horizontalGradient(
                    listOf(Color(0xF0220F09), Color(0xA12A1209), Color(0x082A1209)))))
                Column(
                    Modifier.align(Alignment.CenterStart)
                        .fillMaxWidth(0.78f).padding(start = 21.dp, end = 6.dp, bottom = 20.dp)
                ) {
                    Text("HAFTANIN ÖNE ÇIKANI", fontSize = 11.sp, letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold, color = Color(0xFFFFE9D9))
                    Spacer(Modifier.height(18.dp))
                    Text(recipe.name.replaceFirstChar { it.uppercase() },
                        fontSize = 34.sp, lineHeight = 36.sp,
                        maxLines = 3, overflow = TextOverflow.Ellipsis,
                        fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(13.dp))
                    Text("Az malzemeyle\nlezzetli sofralar",
                        fontSize = 15.sp, lineHeight = 19.sp, color = Color.White)
                    Spacer(Modifier.height(21.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(28.dp))
                            .background(homeGradient)
                            .clickable { onFeaturedRecipesClick() }
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text("Tariflere Göz At  →", fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }


            }
        } else {
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                    .height(310.dp).clip(RoundedCornerShape(27.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF432117), Color(0xFFB85A29))))
                    .clickable { onExplore() }
            ) {
                Column(Modifier.align(Alignment.CenterStart).padding(24.dp)) {
                    Text("HAFTANIN ÖNE ÇIKANI", fontSize = 12.sp,
                        color = Color(0xFFFFE9D9), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(20.dp))
                    Text("Pratik\nLezzetler", fontSize = 37.sp, lineHeight = 40.sp,
                        fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(18.dp))
                    Text("Tarif ekleyerek mutfağını keşfet", color = Color.White)
                    Spacer(Modifier.height(18.dp))
                    Text("Tariflere Göz At  →",
                        Modifier.clip(RoundedCornerShape(28.dp)).background(homeGradient)
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
        }
        Box(
            Modifier.fillMaxWidth().padding(top = 124.dp).height(344.dp)
                .background(Color.Black.copy(alpha = darkness))
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(homeScrollState, flingBehavior = gentleFling)
        ) {
            // The scroll layer sits above the hero. Put its interactions here so
            // taps, swipes and dots are not blocked by the transparent scroll spacer.
            Box(Modifier.fillMaxWidth().height(455.dp)) {
                if (featured.isNotEmpty()) {
                    val activeRecipe = featured[featuredIndex.coerceIn(0, featured.lastIndex)]
                    Box(
                        Modifier.fillMaxWidth().padding(top = 124.dp, start = 2.dp, end = 2.dp)
                            .height(344.dp)
                            .pointerInput(featured.size) {
                                var dragDistance = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { dragDistance = 0f },
                                    onHorizontalDrag = { change, amount ->
                                        change.consume()
                                        dragDistance += amount
                                    },
                                    onDragEnd = {
                                        if (featured.size > 1 && kotlin.math.abs(dragDistance) > 55f) {
                                            featuredIndex = if (dragDistance < 0)
                                                (featuredIndex + 1) % featured.size
                                            else (featuredIndex - 1 + featured.size) % featured.size
                                        }
                                        dragDistance = 0f
                                    },
                                    onDragCancel = { dragDistance = 0f }
                                )
                            }
                            .clickable { onFeaturedRecipesClick() }
                    ) {
                        Row(
                            Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 62.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            featured.forEachIndexed { index, _ ->
                                Box(
                                    Modifier.padding(horizontal = 4.dp)
                                        .size(width = if (index == featuredIndex) 16.dp else 7.dp, height = 7.dp)
                                        .clip(CircleShape)
                                        .background(if (index == featuredIndex) homeOrange else Color(0xFFDAB09A))
                                        .clickable { featuredIndex = index }
                                )
                            }
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().background(homeCream)
            ) {
                // One continuous wave is the leading edge of the scrolling content.
                // It covers the hero as the user scrolls, without a second sheet or handle.
                Box(
                    Modifier.fillMaxWidth().height(28.dp)
                        .background(homeCream)
                ) {
                    Canvas(
                        Modifier.fillMaxWidth().height(30.dp)
                            .align(Alignment.TopCenter)
                            .offset(y = (-24).dp)
                    ) {
                        // A traveling wave that grows while scrolling and settles afterward.
                        val left = sin(wavePhase) * 0.22f * waveStrength
                        val middle = sin(wavePhase + 1.8f) * 0.22f * waveStrength
                        val right = sin(wavePhase + 3.6f) * 0.22f * waveStrength
                        val wavePath = Path().apply {
                            moveTo(0f, size.height * (0.60f + left))
                            cubicTo(size.width * 0.13f, size.height * (-0.10f + middle),
                                size.width * 0.34f, size.height * (0.92f - left),
                                size.width * 0.50f, size.height * (0.42f + middle))
                            cubicTo(size.width * 0.68f, size.height * (-0.06f + right),
                                size.width * 0.87f, size.height * (0.90f - middle),
                                size.width, size.height * (0.60f + right))
                            lineTo(size.width, size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(wavePath, homeCream)
                    }
                    Box(
                        Modifier.align(Alignment.TopCenter)
                            .padding(top = 1.dp)
                            .size(width = 38.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE7C4B2))
                    )
                }
                Spacer(Modifier.height(7.dp))
        HomeSectionTitle("▦", "Kategorilere Göz At", "Tüm Kategoriler ›") { onCategoryClick("Tümü") }
        Spacer(Modifier.height(7.dp))
        val categoryItems = listOf(
            "Kahvaltı" to "🥐", "Öğle Yemeği" to "🍛", "Akşam Yemeği" to "🍽️",
            "Tatlı" to "🍰", "Çorba" to "🥣", "Fit" to "🥑",
            "Ana Yemek" to "🍲", "Salata" to "🥗", "Fırın" to "♨️",
            "Atıştırmalık" to "🍪", "Brunch" to "🥞"
        )
        val categoryCovers = remember {
            val bytes = android.util.Base64.decode(homeCategoryAtlas, android.util.Base64.DEFAULT)
            val atlas = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (atlas == null) emptyList() else (0 until 6).map { index ->
                android.graphics.Bitmap.createBitmap(atlas, index * 48, 0, 48, 40).asImageBitmap()
            }
        }
        val categoryColors = listOf(
            Color(0xFFFFEACF), Color(0xFFFCE2DB), Color(0xFFFFDFC8),
            Color(0xFFFBDCE3), Color(0xFFFFE0B9), Color(0xFFE3E7C7)
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            categoryItems.forEachIndexed { index, (category, emoji) ->
                Column(
                    Modifier.width(60.dp).height(86.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(categoryColors.getOrElse(index) { Color(0xFFFFEDE2) })
                        .clickable { onCategoryClick(category) }
                        .padding(horizontal = 3.dp, vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                        val cover = categoryCovers.getOrNull(index)
                        if (cover != null) {
                            Image(cover, "$category görseli",
                                Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit)
                        } else {
                            Text(emoji, fontSize = 28.sp)
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(category, fontSize = 10.sp, maxLines = 2, lineHeight = 11.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontWeight = FontWeight.ExtraBold, color = homeInk,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(23.dp))
        HomeSectionTitle("▣", "Günün Menüsü", "Menüyü Değiştir ↻") {
            selectedDay += 1
        }
        Spacer(Modifier.height(9.dp))
        val dailyMenu = recipes.getOrNull(
            if (recipes.isEmpty()) 0 else selectedDay % recipes.size
        )
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                .clickable {
                    if (dailyMenu != null) onRecipeClick(dailyMenu)
                    else onExplore()
                },
            shape = RoundedCornerShape(17.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFCF9)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().height(88.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.width(108.dp).fillMaxHeight()
                        .background(Color(0xFFFFD9C2)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!dailyMenu?.imageUri.isNullOrBlank()) {
                        Image(
                            rememberAsyncImagePainter(dailyMenu?.imageUri),
                            dailyMenu?.name,
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text("🍽️", fontSize = 34.sp)
                    }
                }
                Column(
                    Modifier.weight(1f).padding(horizontal = 11.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        dailyMenu?.name?.replaceFirstChar { it.uppercase() }
                            ?: "Bugün ne pişirsek?",
                        color = homeInk, fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        if (dailyMenu == null) "Tarif ekleyerek menünü oluştur"
                        else "◷ ${dailyMenu.preparationTime}   🍴 ${dailyMenu.servings}",
                        fontSize = 11.sp, color = homeMuted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    Modifier.padding(end = 12.dp).size(30.dp)
                        .clip(CircleShape).background(homeGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ArrowForward, null, tint = Color.White,
                        modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        HomeSectionTitle("🍂", "İlham Veren Tarifler", "Tümünü Gör ›") { onExplore() }
        Spacer(Modifier.height(11.dp))
        val inspiration = recipes.sortedWith(
            compareByDescending<Recipe> { engagements[it.id]?.averageRating ?: 0.0 }
                .thenByDescending { it.id }
        ).take(8)
        if (inspiration.isEmpty()) {
            Text("Tarif ekledikçe ilham veren lezzetler burada görünecek.",
                Modifier.padding(horizontal = 18.dp), fontSize = 13.sp, color = homeMuted)
        } else {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 15.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                inspiration.forEach { recipe ->
                    Box(
                        Modifier.width(285.dp).height(166.dp)
                            .clip(RoundedCornerShape(21.dp))
                            .background(Color(0xFFDDAF91))
                            .clickable { onRecipeClick(recipe) }
                    ) {
                        if (!recipe.imageUri.isNullOrBlank()) {
                            Image(rememberAsyncImagePainter(recipe.imageUri), recipe.name,
                                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xD92A130A)))))
                        Column(Modifier.align(Alignment.BottomStart).padding(13.dp)) {
                            Text(recipe.name.replaceFirstChar { it.uppercase() },
                                fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                                maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color.White)
                            Spacer(Modifier.height(6.dp))
                            val rating = engagements[recipe.id]?.averageRating ?: 0.0
                            Text(
                                "⭐ " + String.format(java.util.Locale.US, "%.1f", rating) +
                                    "   ◷ " + recipe.preparationTime,
                                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(10.dp).size(37.dp)
                                .clip(CircleShape).background(Color.White)
                                .clickable { toggleFavorite(recipe) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (engagements[recipe.id]?.isFavorite == true) "🍲" else "🥣",
                                fontSize = 20.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        HomeSectionTitle("👨‍🍳", "Profesyonel Mutfaktan", "Tümünü Gör", { onProfessionalCollectionClick(0) })
        Spacer(Modifier.height(10.dp))
        val professionalCollections = listOf(
            Triple("🍽️", "Usta İşi Tarifler", "Özgün özel tarifler"),
            Triple("✨", "Şef Dokunuşları", "Kısa mutfak ipuçları"),
            Triple("🥘", "Gurme Seçkisi", "Özenli sunumlar")
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            professionalCollections.forEachIndexed { index, (emoji, name, description) ->
                Card(
                    Modifier.width(145.dp).clickable { onProfessionalCollectionClick(index) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE9DC)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column {
                        Box(
                            Modifier.fillMaxWidth().height(82.dp)
                                .background(Brush.verticalGradient(
                                    listOf(Color(0xFFFFD6B9), Color(0xFFB65C36))
                                )),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(emoji, fontSize = 39.sp)
                        }
                        Column(Modifier.padding(9.dp)) {
                            Text(name, color = homeInk, fontWeight = FontWeight.Bold,
                                fontSize = 12.sp, maxLines = 2)
                            Spacer(Modifier.height(4.dp))
                            Text(description, color = homeMuted, fontSize = 10.sp,
                                maxLines = 2)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Özgün tarifler, mutfak ipuçları ve özel menüler için kartlara dokun.",
            Modifier.padding(horizontal = 14.dp),
            fontSize = 10.sp, color = homeMuted
        )
        Spacer(Modifier.height(21.dp))
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 15.dp)
                .clickable { onWeeklyPlannerClick() },
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE5D5)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🗓️", fontSize = 30.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Haftalık Yemek Planı", fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold, color = homeInk)
                    Text("Daha düzenli ve kolay bir mutfak.",
                        fontSize = 12.sp, color = homeMuted)
                }
                Box(
                    Modifier.size(39.dp).clip(CircleShape).background(homeGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ArrowForward, null, tint = Color.White)
                }
            }
        }
        Spacer(Modifier.height(28.dp))
            }
        }
        // Fixed header masks the scrolling sheet: it cannot cover the brand or search.
        Column(
            Modifier.align(Alignment.TopCenter)
                .fillMaxWidth().background(homeCream)
                .padding(top = 8.dp, bottom = 10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("♨", fontSize = 30.sp, color = homeOrange)
                Spacer(Modifier.width(7.dp))
                Text("SmartPantryChef", Modifier.weight(1f), fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold, color = homeInk)
                IconButton(onClick = { showNotifications = true }) {
                    Icon(Icons.Default.NotificationsNone, "Bildirimler", tint = homeInk)
                }
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it; searchOpen = true },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp)
                    .height(52.dp),
                placeholder = { Text("Tarif, malzeme veya kategori ara...", fontSize = 13.sp) },
                leadingIcon = {
                    IconButton(onClick = { searchOpen = true }) {
                        Icon(Icons.Default.Search, "Tarif ara", tint = homeMuted)
                    }
                },
                trailingIcon = {
                    IconButton(onClick = { filtersOpen = true }) {
                        Icon(Icons.Default.Tune, "Filtreler", tint = homeOrange)
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = homeOrange,
                    unfocusedBorderColor = Color(0xFFECD5C7)
                )
            )
        }
        if (searchOpen || search.isNotBlank() || searchCategory != "Tümü" ||
            searchMaxMinutes != 0 || searchMinRating) {
            Column(
                Modifier.fillMaxSize().padding(top = 124.dp)
                    .background(homeCream).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tarif Ara", Modifier.weight(1f), fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold, color = homeInk)
                    IconButton(onClick = {
                        searchOpen = false
                        search = ""
                        searchCategory = "Tümü"
                        searchMaxMinutes = 0
                        searchMinRating = false
                        searchSort = "En yeni"
                        filtersOpen = false
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Aramayı kapat",
                            tint = homeOrange)
                    }
                }
                Text("${filteredHomeRecipes.size} tarif bulundu", color = homeMuted, fontSize = 12.sp)
                if (searchCategory != "Tümü" || searchMaxMinutes != 0 || searchMinRating) {
                    TextButton(onClick = { filtersOpen = true }) {
                        Text("Aktif filtreler · Düzenle", color = homeOrange)
                    }
                }
                Spacer(Modifier.height(12.dp))
                filteredHomeRecipes.forEach { recipe ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                            .clickable { searchOpen = false; onRecipeClick(recipe) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(width = 104.dp, height = 96.dp)
                                    .background(Color(0xFFFFE2CE)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!recipe.imageUri.isNullOrBlank()) {
                                    Image(rememberAsyncImagePainter(recipe.imageUri), recipe.name,
                                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                } else Text("🍲", fontSize = 34.sp)
                            }
                            Column(Modifier.weight(1f).padding(12.dp)) {
                                Text(recipe.name, color = homeInk, fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis)
                                Text(recipe.category + " · " + recipe.preparationTime,
                                    color = homeMuted, fontSize = 12.sp)
                                Text("★ " + String.format(java.util.Locale.US, "%.1f",
                                    engagements[recipe.id]?.averageRating ?: 0.0),
                                    color = homeOrange, fontSize = 12.sp)
                            }
                            Icon(Icons.Default.ArrowForward, null, tint = homeOrange,
                                modifier = Modifier.padding(end = 12.dp))
                        }
                    }
                }
                if (filteredHomeRecipes.isEmpty()) {
                    Text("Bu arama ve filtrelerle eşleşen tarif bulunamadı.",
                        color = homeMuted, modifier = Modifier.padding(top = 24.dp))
                }
            }
        }
    }
    if (filtersOpen) {
        AlertDialog(
            onDismissRequest = { filtersOpen = false },
            title = {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Tarif Filtreleri", Modifier.weight(1f), color = homeInk,
                        fontWeight = FontWeight.Bold)
                    IconButton(onClick = { filtersOpen = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Filtreleri kapat",
                            tint = homeOrange)
                    }
                }
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Kategori", fontWeight = FontWeight.Bold, color = homeInk)
                    Column {
                        searchCategories.chunked(3).forEach { group ->
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                group.forEach { category ->
                                    FilterChip(
                                        selected = searchCategory == category,
                                        onClick = { searchCategory = category },
                                        label = { Text(category, fontSize = 10.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFFFD4B8),
                                            selectedLabelColor = homeInk
                                        )
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Hazırlama süresi", fontWeight = FontWeight.Bold, color = homeInk)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 15, 30, 60).forEach { minutes ->
                            FilterChip(
                                selected = searchMaxMinutes == minutes,
                                onClick = { searchMaxMinutes = minutes },
                                label = { Text(if (minutes == 0) "Tümü" else "≤ ${minutes} dk",
                                    fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = searchMinRating,
                            onCheckedChange = { searchMinRating = it },
                            colors = CheckboxDefaults.colors(checkedColor = homeOrange))
                        Text("4.0 ve üzeri puan", color = homeInk)
                    }
                    Text("Sıralama", fontWeight = FontWeight.Bold, color = homeInk)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("En yeni", "En yüksek puan").forEach { option ->
                            FilterChip(
                                selected = searchSort == option,
                                onClick = { searchSort = option },
                                label = { Text(option, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { filtersOpen = false; searchOpen = true },
                    colors = ButtonDefaults.buttonColors(containerColor = homeOrange)
                ) { Text("Sonuçları Göster") }
            },
            dismissButton = {
                TextButton(onClick = {
                    searchCategory = "Tümü"
                    searchMaxMinutes = 0
                    searchMinRating = false
                    searchSort = "En yeni"
                }) { Text("Sıfırla", color = homeOrange) }
            },
            containerColor = homeCream
        )
    }
    if (showNotifications) {
        AlertDialog(onDismissRequest = { showNotifications = false },
            title = { Text("Bildirimler") },
            text = { Text("Şu anda yeni bildirimin yok.") },
            confirmButton = { TextButton(onClick = { showNotifications = false }) { Text("Tamam") } })
    }
    if (showPlanner) {
        AlertDialog(onDismissRequest = { showPlanner = false },
            title = { Text("Haftalık Yemek Planı") },
            text = { Text("Haftalık plan oluşturma özelliği hazırlanıyor. Tariflerin ve mevcut kayıtların değişmeyecek.") },
            confirmButton = { TextButton(onClick = { showPlanner = false }) { Text("Tamam") } })
    }
}

@Composable
private fun HomeSectionTitle(icon: String, title: String, action: String, onAction: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 23.sp, color = homeOrange)
        Spacer(Modifier.width(8.dp))
        Text(title, Modifier.weight(1f), fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold, color = homeInk)
        Text(action, if (onAction != null) Modifier.clickable { onAction() } else Modifier, fontSize = 13.sp,
            fontWeight = FontWeight.Bold, color = homeOrange)
    }
}

// Six category illustrations cropped from the approved visual reference; offline asset.
private const val homeCategoryAtlas = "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"
