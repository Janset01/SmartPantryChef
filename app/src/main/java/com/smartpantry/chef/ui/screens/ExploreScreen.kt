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
    val exploreScroll = rememberScrollState()
    val menusRequester = remember { BringIntoViewRequester() }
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
            (!favoriteOnly || engagements[it.id]?.isFavorite == true)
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
                                onClick = { category = "Tümü"; favoriteOnly = false; filterMenuOpen = false }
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
                val active = (id == 0 && !favoriteOnly) || (id == 3 && favoriteOnly)
                Column(
                    modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (active) Brush.verticalGradient(listOf(Color(0xFFFF9819), Color(0xFFEF6905))) else Brush.verticalGradient(listOf(Color(0xFFFFEBDD), Color(0xFFFFEBDD))))
                        .clickable {
                            when (id) {
                                0 -> {
                                    favoriteOnly = false
                                    category = "Tümü"
                                    search = ""
                                    tab = 0
                                    scope.launch { exploreScroll.animateScrollTo(0) }
                                }
                                1 -> onSeeAll(5)
                                2 -> scope.launch { menusRequester.bringIntoView() }
                                3 -> { favoriteOnly = !favoriteOnly; category = "Tümü" }
                                4 -> onSeeAll(4)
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
                when (tab) {
                    0 -> "Sana Özel Öneriler ✨"
                    1 -> "🔥 Trend Tarifler"
                    else -> "🌿 Yeni Tarifler"
                },
                modifier = Modifier.weight(1f),
                fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = exploreInk
            )
            Text("Tümünü Gör ›", modifier = Modifier.clickable {
                onSeeAll(tab)
            }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = exploreGreen)
        }
        Spacer(Modifier.height(5.dp))
        Text(
            when (tab) {
                0 -> "Arama alışkanlıkların, favorilerin ve günlük çeşitliliğe göre önerildi."
                1 -> "Tariflerin aldığı puanlara göre sıralandı."
                else -> "En son eklenen tariflere göz at."
            },
            fontSize = 13.sp, color = exploreMuted
        )
        Spacer(Modifier.height(15.dp))
        if (shown.isEmpty()) {
            ExploreEmpty("Henüz bu bölümde tarif bulunmuyor.")
        } else {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                (if (showAllRecommendations) shown else shown.take(5)).forEach { recipe ->
                    ExploreFeaturedRecommendationCard(recipe, engagements[recipe.id],
                        onFavoriteClick = { toggleFavorite(recipe) },
                        onClick = { onRecipeClick(recipe) })
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Card(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onExplorePantry),
            shape = RoundedCornerShape(13.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBD9)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            val bannerPhoto = remember {
                val bytes = android.util.Base64.decode(explorePantryBannerPhoto, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 340.dp
                val minCardHeight = maxWidth / 3.2f
                Box(Modifier.fillMaxWidth().heightIn(min = minCardHeight)) {
                if (bannerPhoto != null) {
                    Box(Modifier.matchParentSize()) {
                        Image(bitmap = bannerPhoto, contentDescription = "Domates soslu makarna",
                            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.55f),
                            contentScale = ContentScale.Crop)
                    }
                }
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                    0f to Color(0xFFFFEBD9), 0.45f to Color(0xFFFFEBD9),
                    0.49f to Color(0x55FFEBD9), 0.54f to Color.Transparent,
                    1f to Color.Transparent
                )))
                Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(if (compact) 0.54f else 0.52f)
                    .padding(start = 12.dp, end = 3.dp, top = 7.dp, bottom = 7.dp)) {
                    Box(Modifier.fillMaxWidth()) {
                        Text("Elindeki\nMalzemelerle\nLezzetli Tarifler", fontSize = if (compact) 15.sp else 17.sp,
                            lineHeight = if (compact) 16.sp else 18.sp, fontWeight = FontWeight.ExtraBold, color = exploreInk)
                        Canvas(Modifier.align(Alignment.TopEnd).size(18.dp).padding(1.dp)) {
                            val accent = Color(0xFFF56B08)
                            val stroke = 2.5.dp.toPx()
                            drawLine(accent, Offset(size.width * .12f, size.height * .42f), Offset(size.width * .23f, size.height * .06f), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            drawLine(accent, Offset(size.width * .43f, size.height * .48f), Offset(size.width * .78f, size.height * .17f), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            drawLine(accent, Offset(size.width * .57f, size.height * .78f), Offset(size.width * .95f, size.height * .65f), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Kilerindekileri değerlendir, lezzetli tarifler keşfet.",
                        fontSize = 12.sp, lineHeight = 14.sp, color = Color(0xFF241712))
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFFFF9D17), Color(0xFFEF7109))))
                        .padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("Hemen Keşfet ›", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().bringIntoViewRequester(menusRequester),
            verticalAlignment = Alignment.CenterVertically) {
            Text("▦  Özel Menü Seçenekleri", fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold, color = exploreInk)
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
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (if (showAllPopular) popular else popular.take(5)).forEach { recipe ->
                    ExploreFeaturedRecommendationCard(recipe, engagements[recipe.id],
                        onFavoriteClick = { toggleFavorite(recipe) },
                        onClick = { onRecipeClick(recipe) })
                }
            }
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

@Composable
private fun ExploreFeaturedRecommendationCard(
    recipe: Recipe,
    engagement: RecipeEngagement?,
    onFavoriteClick: () -> Unit,
    onClick: () -> Unit
) {
    // Match the HomeScreen "İlham Veren Tarifler" card dimensions and styling.
    Box(
        Modifier.width(285.dp).height(166.dp)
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

// Offline illustration cropped from the approved pantry banner reference.
private const val explorePantryBannerPhoto = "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"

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
