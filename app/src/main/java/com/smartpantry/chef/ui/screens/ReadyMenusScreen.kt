package com.smartpantry.chef.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.rememberAsyncImagePainter
import com.smartpantry.chef.data.*
import java.util.Locale

private val readyLocale = Locale.forLanguageTag("tr-TR")
private val permanentMenuIds = listOf("misafir", "dogum", "cay", "gun")

@Composable
fun ReadyMenusScreen(
    initialCollectionId: String,
    onBack: () -> Unit,
    onRecipeClick: (Recipe) -> Unit
) {
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getDatabase(context) }
    var recipes by remember { mutableStateOf<List<Recipe>>(emptyList()) }
    var engagements by remember { mutableStateOf<Map<Int, RecipeEngagement>>(emptyMap()) }
    var collectionId by rememberSaveable(initialCollectionId) { mutableStateOf(initialCollectionId) }
    var selectedTitle by rememberSaveable(initialCollectionId) { mutableStateOf<String?>(null) }
    var selectedOwner by rememberSaveable(initialCollectionId) { mutableStateOf<String?>(null) }
    var search by rememberSaveable(initialCollectionId) { mutableStateOf("") }
    var dishSearch by rememberSaveable(initialCollectionId) { mutableStateOf("") }
    LaunchedEffect(context) {
        recipes = DemoRecipeVisibility.visibleOnDiscover(context, db.recipeDao().getAllRecipes())
        engagements = db.recipeEngagementDao().getAll().associateBy { it.recipeId }
    }
    val collections = remember {
        permanentMenuIds.mapNotNull { id -> CuratedMenus.collections.firstOrNull { it.id == id } }
    }
    val byName = remember(recipes) { recipes.associateBy { it.name.trim().lowercase(readyLocale) } }
    fun matched(name: String): Recipe? = byName[name.trim().lowercase(readyLocale)]
    val selectedMenu = collections.firstOrNull { it.id == selectedOwner }?.menus?.firstOrNull { it.title == selectedTitle }
    val back: () -> Unit = {
        if (selectedTitle != null) {
            selectedTitle = null; selectedOwner = null; dishSearch = ""
        } else onBack()
    }
    BackHandler(onBack = back)
    if (selectedMenu != null) {
        val matchedRecipes = selectedMenu.dishes.mapNotNull { matched(it.recipeName) }.distinctBy { it.id }
        val filtered = matchedRecipes.filter {
            dishSearch.isBlank() || it.name.contains(dishSearch, true) ||
                it.ingredients.contains(dishSearch, true) || it.category.contains(dishSearch, true)
        }
        key(selectedOwner, selectedTitle) {
            AllRecipesCatalog(
                title = selectedMenu.title, recipes = filtered,
                allCategories = matchedRecipes.map { it.category }, engagements = engagements,
                query = dishSearch, onQueryChange = { dishSearch = it },
                onBack = back, onRecipeClick = onRecipeClick,
                missingRecipes = selectedMenu.dishes.filter { matched(it.recipeName) == null }.map { it.recipeName }
            )
        }
        return
    }
    val visible = collections.filter { collectionId == "all" || it.id == collectionId }
        .flatMap { collection -> collection.menus.map { collection to it } }
        .filter { (_, menu) -> search.isBlank() || menu.title.contains(search, true) ||
            menu.dishes.any { it.recipeName.contains(search, true) } }
    val title = collections.firstOrNull { it.id == collectionId }?.title ?: "Menüler"
    LazyColumn(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(catalogCream, Color(0xFFFFF8F2)))),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        item {
            Column {
                Box(Modifier.fillMaxWidth()) {
                    CatalogHeaderArt(Modifier.matchParentSize())
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        TextButton(onClick = back, contentPadding = PaddingValues(0.dp)) {
                            Text("← Geri", color = catalogOrange, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        Text(title, fontFamily = FontFamily.Serif, fontSize = 30.sp, lineHeight = 34.sp,
                            fontWeight = FontWeight.Bold, color = catalogInk, modifier = Modifier.fillMaxWidth(.77f))
                        Spacer(Modifier.height(13.dp))
                        BasicTextField(value = search, onValueChange = { search = it }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(color = catalogInk, fontSize = 14.sp),
                            cursorBrush = SolidColor(catalogOrange),
                            decorationBox = { inner ->
                                Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(24.dp))
                                    .background(Color(0xFFFFFCF8)).border(1.dp, catalogBorder, RoundedCornerShape(24.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Search, null, tint = catalogMuted, modifier = Modifier.size(21.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Box(Modifier.weight(1f)) {
                                        if (search.isEmpty()) Text("Menü veya yemek ara...", color = catalogMuted, fontSize = 14.sp)
                                        inner()
                                    }
                                    if (search.isNotEmpty()) Text("×", color = catalogOrange, fontSize = 22.sp,
                                        modifier = Modifier.clickable { search = "" }.padding(horizontal = 5.dp))
                                }
                            })
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    CatalogPill("Tümü", null, collectionId == "all", false) { collectionId = "all" }
                    collections.forEach { collection ->
                        CatalogPill(collection.title, null, collectionId == collection.id, false) { collectionId = collection.id }
                    }
                }
                Text("${visible.size} menü", color = catalogMuted, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
        if (visible.isEmpty()) item {
            Text("Aramana uygun menü bulunamadı.", color = catalogMuted, modifier = Modifier.padding(20.dp))
        }
        items(visible, key = { it.first.id + ":" + it.second.title }) { (collection, menu) ->
            val matchedDishes = menu.dishes.mapNotNull { matched(it.recipeName) }
            val photo = matchedDishes.firstOrNull { !it.imageUri.isNullOrBlank() &&
                it.category.equals("Ana Yemek", true) }?.imageUri
                ?: matchedDishes.firstOrNull { !it.imageUri.isNullOrBlank() }?.imageUri
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable {
                    selectedOwner = collection.id; selectedTitle = menu.title; dishSearch = ""
                },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFCF9)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(100.dp).height(88.dp).clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFFFFE6D0)), contentAlignment = Alignment.Center) {
                        if (!photo.isNullOrBlank()) Image(rememberAsyncImagePainter(photo), menu.title,
                            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Icon(Icons.Outlined.Restaurant, null, tint = catalogOrange, modifier = Modifier.size(32.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
                        Text(menu.title, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold,
                            color = catalogInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFFFE6CE))
                            .padding(horizontal = 7.dp, vertical = 3.dp)) {
                            Text(collection.title, fontSize = 11.sp, color = catalogInk)
                        }
                        Spacer(Modifier.height(5.dp))
                        Text("${menu.dishes.size} yemek • ${matchedDishes.size} tarif mevcut",
                            color = catalogMuted, fontSize = 12.sp)
                    }
                    Icon(Icons.Outlined.KeyboardArrowRight, "Menüyü aç", tint = catalogOrange, modifier = Modifier.size(23.dp))
                }
            }
        }
    }
}
