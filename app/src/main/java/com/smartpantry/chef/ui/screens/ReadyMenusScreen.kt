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
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

private val readyLocale = Locale.forLanguageTag("tr-TR")
private val permanentMenuIds = listOf("misafir", "dogum", "cay", "gun", "kahvalti", "aksam")

@Composable
fun ReadyMenusScreen(
    initialCollectionId: String,
    onBack: () -> Unit,
    onRecipeClick: (Recipe) -> Unit,
    personalOnly: Boolean = false,
    savedOnly: Boolean = false
) {
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getDatabase(context) }
    var recipes by remember { mutableStateOf<List<Recipe>>(emptyList()) }
    var engagements by remember { mutableStateOf<Map<Int, RecipeEngagement>>(emptyMap()) }
    val scope = rememberCoroutineScope()
    val toggleSaved: (Recipe) -> Unit = { recipe ->
        val old = engagements[recipe.id] ?: RecipeEngagement(recipeId = recipe.id)
        val next = old.copy(isFavorite = !old.isFavorite)
        engagements = engagements + (recipe.id to next)
        scope.launch { db.recipeEngagementDao().upsert(next) }
    }
    var collectionId by rememberSaveable(initialCollectionId) { mutableStateOf(initialCollectionId) }
    var selectedTitle by rememberSaveable(initialCollectionId) { mutableStateOf<String?>(null) }
    var selectedOwner by rememberSaveable(initialCollectionId) { mutableStateOf<String?>(null) }
    var search by rememberSaveable(initialCollectionId) { mutableStateOf("") }
    var dishSearch by rememberSaveable(initialCollectionId) { mutableStateOf("") }
    LaunchedEffect(context) {
        recipes = DemoRecipeVisibility.visibleOnDiscover(context, db.recipeDao().getAllRecipes())
        engagements = db.recipeEngagementDao().getAll().associateBy { it.recipeId }
    }
    val saved = rememberSavedMenus(context)
    LaunchedEffect(db) { db.recipeDao().observeRecipes().collect { recipes = if (personalOnly) it else DemoRecipeVisibility.visibleOnDiscover(context, it) } }
    val collections = permanentMenuIds.mapNotNull { id -> CuratedMenus.collections.firstOrNull { it.id == id } }.map { collection ->
        val own = saved.filter { it.collectionId == collection.id }.map { it.menu }
        collection.copy(menus = own + if (personalOnly) emptyList() else collection.menus)
    }
    val byName = remember(recipes) { recipes.associateBy { it.name.trim().lowercase(readyLocale) } }
    fun matched(dish: MenuDish): Recipe? = if(dish.recipeId != null) recipes.firstOrNull { it.id == dish.recipeId } else byName[dish.recipeName.trim().lowercase(readyLocale)]
    fun identity(collection: MenuCollection, menu: ReadyMenu) = menu.stableId ?: collection.id + ":" + menu.title
    val engagementPrefs = remember(context) { context.getSharedPreferences("menu_engagement", android.content.Context.MODE_PRIVATE) }
    var savedKeys by remember { mutableStateOf(engagementPrefs.all.filter { it.key.startsWith("saved:") && it.value == true }.keys) }
    DisposableEffect(engagementPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> savedKeys = engagementPrefs.all.filter { it.key.startsWith("saved:") && it.value == true }.keys }
        engagementPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { engagementPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val selectedMenu = collections.firstOrNull { it.id == selectedOwner }?.menus?.firstOrNull { (it.stableId ?: selectedOwner + ":" + it.title) == selectedTitle }
    val back: () -> Unit = {
        if (selectedTitle != null) {
            selectedTitle = null; selectedOwner = null; dishSearch = ""
        } else onBack()
    }
    BackHandler(onBack = back)
    if (selectedMenu != null) {
        val matchedRecipes = selectedMenu.dishes.mapNotNull { matched(it) }.distinctBy { it.id }
        val filtered = matchedRecipes.filter {
            dishSearch.isBlank() || it.name.contains(dishSearch, true) ||
                it.ingredients.contains(dishSearch, true) || it.category.contains(dishSearch, true)
        }
        key(selectedOwner, selectedTitle) {
            AllRecipesCatalog(
                title = selectedMenu.title, recipes = filtered,
                allCategories = matchedRecipes.map { it.category }, engagements = engagements,
                query = dishSearch, onQueryChange = { dishSearch = it },
                onBack = back, onRecipeClick = onRecipeClick, onToggleSaved = toggleSaved,
                missingRecipes = selectedMenu.dishes.filter { matched(it) == null }.map { it.recipeName }
            )
        }
        return
    }
    val visible = collections.filter { collectionId == "all" || it.id == collectionId }
        .flatMap { collection -> collection.menus.map { collection to it } }
        .filter { (collection, menu) -> !savedOnly || "saved:"+identity(collection,menu) in savedKeys || "saved:"+collection.id+":"+menu.title in savedKeys }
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
                        Text("Her sofraya uygun, birbirinden lezzetli menüler.",
                            color = catalogMuted, fontSize = 12.sp, lineHeight = 15.sp,
                            modifier = Modifier.padding(top = 4.dp))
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
        items(visible, key = { identity(it.first,it.second) }) { (collection, menu) ->
            val matchedDishes = menu.dishes.mapNotNull { matched(it) }
            val covers = listOfNotNull(saved.firstOrNull { it.collectionId == collection.id && it.menu.stableId == menu.stableId }?.cover).ifEmpty { matchedDishes.sortedBy { if (it.category.equals("Ana Yemek", true)) 0 else 1 }
                .mapNotNull { it.imageUri?.takeIf { uri -> uri.isNotBlank() } }.distinct().take(4) }
            val menuPrefs = remember(context) { context.getSharedPreferences("menu_engagement", android.content.Context.MODE_PRIVATE) }
            val menuKey = identity(collection,menu)
            var savedMenu by remember(menuKey) { mutableStateOf(menuPrefs.getBoolean("saved:"+menuKey,menuPrefs.getBoolean("saved:"+collection.id+":"+menu.title,false))) }
            var rating by remember(menuKey) { mutableStateOf(menuPrefs.getInt("rating:"+menuKey,menuPrefs.getInt("rating:"+collection.id+":"+menu.title,0))) }
            var rateOpen by remember(menuKey) { mutableStateOf(false) }
            var deleteOpen by remember(menuKey) { mutableStateOf(false) }
            if(deleteOpen) AlertDialog(onDismissRequest={deleteOpen=false},title={Text("Menüyü sil")},text={Text("Bu menüyü silmek istediğinizden emin misiniz? İçindeki bağımsız tarifler korunacak.")},confirmButton={TextButton(onClick={menu.stableId?.let { id -> context.getSharedPreferences("user_created_menus",android.content.Context.MODE_PRIVATE).edit().remove(id).apply(); menuPrefs.edit().remove("saved:"+id).remove("rating:"+id).apply() };deleteOpen=false}){Text("Evet, sil")}},dismissButton={TextButton(onClick={deleteOpen=false}){Text("Vazgeç")}})
            val durations = menu.dishes.map { dish -> matched(dish)?.preparationTime?.let(::menuMinutes) }
            val total = durations.filterNotNull().sum()
            val durationLabel = if (durations.any { it == null }) "Süre eksik" else if(total >= 60) "${total/60} sa" + if(total%60>0) " ${total%60} dk" else "" else "$total dk"
            if(rateOpen) AlertDialog(onDismissRequest={rateOpen=false},title={Text("Menüyü puanla")},text={Row { (1..5).forEach { n -> TextButton(onClick={rating=n;menuPrefs.edit().putInt("rating:"+menuKey,n).apply();rateOpen=false},contentPadding=PaddingValues(2.dp),modifier=Modifier.weight(1f)){Text("$n ★",color=catalogOrange)} } }},confirmButton={TextButton(onClick={rateOpen=false}){Text("Kapat")}})
            val openMenu: () -> Unit = {
                selectedOwner = collection.id; selectedTitle = identity(collection,menu); dishSearch = ""
            }
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable(onClick = openMenu),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFCF9)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column {
                    // Wide cover uses real photographs of dishes in this menu, not an unrelated stock photo.
                    Box(Modifier.fillMaxWidth().aspectRatio(1.8f)
                        .clip(RoundedCornerShape(16.dp)).background(Color(0xFFFFE6D0))) {
                        if (covers.isEmpty()) {
                            Icon(Icons.Outlined.Restaurant, null, tint = catalogOrange,
                                modifier = Modifier.align(Alignment.Center).size(48.dp))
                        } else if (covers.size == 1) {
                            Image(rememberAsyncImagePainter(covers.first()), menu.title,
                                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Image(rememberAsyncImagePainter(covers.first()), menu.title,
                                    Modifier.weight(.56f).fillMaxHeight(), contentScale = ContentScale.Crop)
                                Column(Modifier.weight(.44f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    covers.drop(1).take(2).forEach { uri ->
                                        Image(rememberAsyncImagePainter(uri), null,
                                            Modifier.weight(1f).fillMaxWidth(), contentScale = ContentScale.Crop)
                                    }
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(36.dp).clickable(onClickLabel = if(savedMenu) "Kaydedilenlerden çıkar" else "Menüyü kaydet") {
                                savedMenu = !savedMenu
                                menuPrefs.edit().putBoolean("saved:"+menuKey,savedMenu).apply()
                            },
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = Color.White,
                            shadowElevation = 2.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) { Text(if(savedMenu) "🍲" else "🥣", fontSize = 16.sp) }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp)) {
                        if(personalOnly && menu.stableId != null) TextButton(onClick={deleteOpen=true}) { Text("Menüyü sil",color=Color(0xFFB3261E)) }
                        Text(menu.title, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                            color = catalogInk)
                        Spacer(Modifier.height(5.dp))
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            TextButton(onClick={rateOpen=true},contentPadding=PaddingValues(0.dp)){Text(if(rating>0) "★ $rating.0" else "☆ Puanla",color=catalogOrange,fontSize=12.sp)}
                            Spacer(Modifier.width(8.dp))
                            Text("◷ $durationLabel",color=catalogMuted,fontSize=12.sp)
                            Spacer(Modifier.weight(1f))

                        }
                        Text("${menu.dishes.size} tarif • ${collection.title}", color = catalogMuted, fontSize = 12.sp)
                        Spacer(Modifier.height(5.dp))
                        Text(menu.dishes.joinToString(", ") { it.recipeName }, color = catalogInk,
                            fontSize = 12.sp, lineHeight = 17.sp)
                        if (matchedDishes.size < menu.dishes.size) {
                            Text("${matchedDishes.size} tarif mevcut", color = catalogMuted, fontSize = 11.sp)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = openMenu) {
                                Text("Menüyü İncele →", color = catalogOrange,
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun menuMinutes(raw:String):Int? {
 val value=raw.trim().lowercase(java.util.Locale.forLanguageTag("tr"))
 val hours=Regex("(\\d+)\\s*(?:saat|sa\\b)").find(value)?.groupValues?.get(1)?.toIntOrNull()
 val minutes=Regex("(\\d+)\\s*(?:dakika|dk|min)").find(value)?.groupValues?.get(1)?.toIntOrNull()
 return if(hours!=null || minutes!=null) (hours?:0)*60+(minutes?:0) else value.toIntOrNull()
}
