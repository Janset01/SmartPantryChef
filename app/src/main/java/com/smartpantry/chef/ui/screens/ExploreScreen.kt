package com.smartpantry.chef.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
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
private val exploreInk = Color(0xFF38231B)
private val exploreCream = Color(0xFFFFF8F2)
private val exploreCard = Color(0xFFFFFDF9)
private val exploreMuted = Color(0xFF766A62)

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
    var showAllThemes by remember { mutableStateOf(false) }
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
    val themePhotoNames = mapOf(
        "Kahvaltı" to "Menemen", "Öğle Yemeği" to "Ton Balıklı Salata",
        "Akşam Yemeği" to "Fırında Sebzeli Köfte", "Tatlı" to "Muzlu Puding",
        "Çorba" to "Mercimek Çorbası", "Fit" to "Izgara Tavuklu Salata",
        "Atıştırmalık" to "Peynirli Mini Sandviç", "Ana Yemek" to "İzmir Köfte",
        "Salata" to "Çoban Salatası", "Fırın" to "Fırında Tavuk Kanat",
        "Brunch" to "Avokadolu Yumurta Tostu"
    )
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
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("♨", color = Color(0xFFEC671B), fontSize = 27.sp)
            Spacer(Modifier.width(5.dp))
            Text("SmartPantryChef", fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold, color = exploreInk)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))
                .background(Brush.horizontalGradient(
                    listOf(Color(0xFFFFF8F2), Color(0xFFFFE7CC), Color(0xFFFFF3E5))))
                .padding(horizontal = 13.dp, vertical = 12.dp)
        ) {
            Text("🌿", modifier = Modifier.align(Alignment.TopEnd),
                fontSize = 32.sp)
            Column {
                Text("Keşfet", fontSize = 27.sp,
                    fontWeight = FontWeight.ExtraBold, color = exploreInk)
                Text("İlham al, yeni tarifler keşfet, sofralarını zenginleştir.",
                    fontSize = 12.sp, color = exploreMuted, lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 3.dp, end = 28.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlinedTextField(
                value = search, onValueChange = { search = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Tarif, menü veya malzeme ara...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true, shape = RoundedCornerShape(25.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = exploreGreen,
                    unfocusedBorderColor = Color(0xFFE9DCD2))
            )
            Box {
                Box(
                    Modifier.size(50.dp).clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFFFE7D3))
                        .clickable { filterMenuOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Tarif filtreleri",
                        tint = exploreGreen, modifier = Modifier.size(24.dp))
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
        Spacer(Modifier.height(14.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            val quickLinks = listOf(
                Triple("🧭", "Keşfet", 0), Triple("🍽️", "Tarifler", 1),
                Triple("▤", "Menüler", 2), Triple("♡", "Favoriler", 3),
                Triple("♧", "Kaydedilenler", 4)
            )
            quickLinks.forEach { (emoji, label, id) ->
                val active = (id == 0 && !favoriteOnly) || (id == 3 && favoriteOnly)
                Column(
                    modifier = Modifier.width(89.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (active) Color(0xFFFF8E20) else Color(0xFFFFEBDD))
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
                        }.padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(emoji, fontSize = 23.sp,
                        color = if (active) Color.White else exploreGreen)
                    Spacer(Modifier.height(3.dp))
                    Text(label, fontSize = if (label == "Kaydedilenler") 10.sp else 11.sp,
                        maxLines = 1, fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else exploreInk)
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("🌿 Temalara Göre Keşfet", modifier = Modifier.weight(1f),
                fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = exploreInk)
            Text(if (showAllThemes) "Daha Az ‹" else "Tüm Temalar ›", fontSize = 11.sp, color = exploreGreen,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { showAllThemes = !showAllThemes })
        }
        Spacer(Modifier.height(11.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            (if (showAllThemes) categories.drop(1) else categories.drop(1).take(6)).forEach { name ->
                val photo = coverFor(themePhotoNames[name].orEmpty())
                    ?: recipes.firstOrNull { it.category == name && !it.imageUri.isNullOrBlank() }
                ExploreThemePhotoCard(
                    name = name,
                    photo = photo?.imageUri,
                    selected = category == name,
                    onClick = {
                        category = if (category == name) "Tümü" else name
                        favoriteOnly = false
                    }
                )
            }
        }
        Spacer(Modifier.height(23.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            listOf("✨ Sana Özel", "🔥 Trendler", "🌿 Yeni Tarifler").forEachIndexed { index, label ->
                val selected = tab == index
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.035f else 1f,
                    label = "exploreTabScale"
                )
                val backgroundColor by animateColorAsState(
                    targetValue = if (selected) Color(0xFFF16A20) else Color(0xFFFFE9D8),
                    label = "exploreTabColor"
                )
                Box(
                    Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(RoundedCornerShape(24.dp))
                        .background(backgroundColor)
                        .clickable { tab = index }
                        .padding(horizontal = 17.dp, vertical = 13.dp)
                ) {
                    Text(label, color = if (selected) Color.White else Color(0xFFB94C17),
                        fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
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
        Spacer(Modifier.height(23.dp))
        Card(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onExplorePantry),
            shape = RoundedCornerShape(21.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE9D8)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(158.dp)) {
                val hero = coverFor("Domates Soslu Makarna")
                    ?: recipes.firstOrNull { !it.imageUri.isNullOrBlank() }
                if (hero != null && !hero.imageUri.isNullOrBlank()) {
                    Image(
                        painter = rememberAsyncImagePainter(hero.imageUri),
                        contentDescription = "Evdeki malzemelerle hazırlayabileceğin yemek",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Box(Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFFFEBDD), Color(0xFFFFEBDD),
                            Color(0xE6FFEBDD), Color(0x10FFEBDD))
                    )
                ))
                Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.67f)
                    .padding(start = 16.dp)) {
                    Text("Elindeki Malzemelerle", fontSize = 17.sp,
                        lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold,
                        color = exploreInk)
                    Text("Lezzetli Tarifler", fontSize = 19.sp,
                        lineHeight = 21.sp, fontWeight = FontWeight.ExtraBold,
                        color = exploreInk)
                    Spacer(Modifier.height(5.dp))
                    Text("Kilerindeki ürünlerle neler yapabileceğini keşfet.",
                        fontSize = 11.sp, lineHeight = 14.sp,
                        maxLines = 2, color = exploreMuted)
                    Spacer(Modifier.height(9.dp))
                    Box(Modifier.clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFFF66A16))
                        .padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text("Hemen Keşfet ›", fontSize = 12.sp,
                            fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
        Spacer(Modifier.height(23.dp))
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
        Spacer(Modifier.height(26.dp))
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
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun ExploreThemePhotoCard(
    name: String,
    photo: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        Modifier.width(112.dp).clip(RoundedCornerShape(19.dp))
            .background(if (selected) Color(0xFFFFD0AF) else Color(0xFFFFE9D5))
            .clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().height(82.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xFFFFDFBF)),
            contentAlignment = Alignment.Center
        ) {
            if (!photo.isNullOrBlank()) {
                Image(
                    painter = rememberAsyncImagePainter(photo),
                    contentDescription = "$name kategorisi",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else Text("🍽️", fontSize = 30.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            color = exploreInk, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2, minLines = 2,
            lineHeight = 14.sp, overflow = TextOverflow.Ellipsis)
        if (selected) Text("✓ Seçili", fontSize = 10.sp, color = exploreGreen)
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
        modifier = modifier.height(136.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = background),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(Modifier.fillMaxSize()) {
            if (!photo.isNullOrBlank()) {
                Image(
                    painter = rememberAsyncImagePainter(photo),
                    contentDescription = "$title için örnek yemek",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Box(Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    listOf(background, background, background.copy(alpha = 0.88f),
                        background.copy(alpha = if (photo == null) 1f else 0.13f))
                )
            ))
            Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.74f)
                .padding(start = 10.dp)) {
                Text(icon, fontSize = 22.sp)
                Spacer(Modifier.height(2.dp))
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                    color = exploreInk, lineHeight = 17.sp, maxLines = 2)
                Spacer(Modifier.height(5.dp))
                Text(subtitle, fontSize = 10.sp, color = exploreInk,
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
