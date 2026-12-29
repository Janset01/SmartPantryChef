package com.smartpantry.chef.ui.screens

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.smartpantry.chef.R
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartpantry.chef.data.*
import java.time.LocalDate


private val accent = Color(0xFFD94C08)
private val orange = Color(0xFFFF720F)
private val ink = Color(0xFF38231B)
private val cream = Color(0xFFFFF8F2)

internal fun Ingredient.isUpcoming(today: LocalDate) =
    remainingQuantity > 0 && pantryDate(expirationDate)?.let { it in today..today.plusDays(5) } == true

internal fun Ingredient.isLow() = remainingQuantity > 0 && remainingQuantity <= initialQuantity * 0.2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryScreen(onShowRecipeSuggestions: () -> Unit, onShowShoppingList: () -> Unit,
    onOpenPackageScanner: () -> Unit, onOpenReceiptScanner: () -> Unit, onOpenBarcodeScanner: () -> Unit,
    importedProduct: ScannedPantryProduct? = null, onImportedProductConsumed: () -> Unit = {},
    onProfile: (() -> Unit)? = null,
    openStocks: Boolean = false, onStocksOpened: () -> Unit = {},
    openAdd: Boolean = false, onAddOpened: () -> Unit = {},
    onFilteredSuggestions: (String) -> Unit = { onShowRecipeSuggestions() }) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getDatabase(context) }
    val pantry by db.ingredientDao().observeIngredients().collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var location by rememberSaveable { mutableStateOf("Tümü") }
    var manual by rememberSaveable { mutableStateOf(false) }
    var kitchen by remember { mutableStateOf(false) }
    if (kitchen) {
        CloudHubScreen(initialTab = 1, onBack = { kitchen = false })
        return
    }
    var adding by remember { mutableStateOf(false) }
    LaunchedEffect(openAdd) {
        if (openAdd) {
            adding = true
            onAddOpened()
        }
    }
    var selectedItem by remember { mutableStateOf<Ingredient?>(null) }
    LaunchedEffect(openStocks) {
        if (openStocks) {
            tab = 1
            location = "Tümü"
            manual = false
            selectedItem = null
            onStocksOpened()
        }
    }
    var urgent by remember { mutableStateOf(false) }
    var ready by remember { mutableIntStateOf(0) }
    var almost by remember { mutableIntStateOf(0) }
    var shopping by remember { mutableIntStateOf(0) }
    var todayPlan by remember { mutableStateOf("Bugün için yemek ekle") }
    LaunchedEffect(importedProduct) { if (importedProduct != null) { tab = 1; manual = true } }
    LaunchedEffect(pantry, tab) {
        val rows = db.recipeIngredientDao().getAllRecipeIngredients()
        val matches = db.recipeDao().getAllRecipes().map { RecipeMatcher.matchRecipe(it, rows.filter { row -> row.recipeId == it.id }, pantry) }
        ready = matches.count { it.totalIngredients > 0 && it.status == MatchStatus.CAN_MAKE }
        almost = matches.count { it.totalIngredients > 0 && it.status == MatchStatus.ALMOST_READY }
        shopping = db.shoppingItemDao().getAllShoppingItems().count { !it.isPurchased }
        todayPlan = readPlan(context).filter { it.date == LocalDate.now().toString() }.joinToString { it.name + " · " + if (it.done) "Yaptım" else if (it.cooking) "Yapıyorum" else "Planlandı" }.ifBlank { "Bugün için yemek ekle" }
    }
    val today = LocalDate.now()
    val warnings = pantry.filter { it.isUpcoming(today) }
    val expired = pantry.filter { it.remainingQuantity > 0 && pantryDate(it.expirationDate)?.isBefore(today) == true }
    Column(Modifier.fillMaxSize().background(cream)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Buzdolabım", Modifier.weight(1f), fontSize = 25.sp, fontWeight = FontWeight.Bold, color = ink)
            if (tab == 0) {
                IconButton(onClick = { urgent = true }) {
                    BadgedBox(badge = { if (warnings.isNotEmpty() || expired.isNotEmpty()) Badge(containerColor = accent) }) {
                        Icon(Icons.Outlined.Notifications, "Tarih uyarıları", tint = ink)
                    }
                }
                if (onProfile != null) IconButton(onClick = onProfile) {
                    Icon(Icons.Outlined.AccountCircle, "Profil", tint = accent, modifier = Modifier.size(30.dp))
                }
            } else {
                IconButton(onClick = { kitchen = true }) { Icon(Icons.Outlined.Group, "Ortak Mutfak", tint = accent) }
            }
        }
        val labels = listOf("Özet", "Stoklar", "Haftalık Plan", "Alışveriş")
        val tabs = listOf(Icons.Outlined.GridView, Icons.Outlined.Inventory2, Icons.Outlined.DateRange, Icons.Outlined.ShoppingCart)
        if (tab != 0) Row(Modifier.fillMaxWidth().selectableGroup()) {
            labels.forEachIndexed { index, label ->
                val selected = tab == index
                val color = if (selected) accent else ink
                Column(
                    Modifier.weight(if (index == 2) 1.35f else 1f).selectable(selected, role = Role.Tab) {
                        tab = index
                        manual = false
                        location = "Tümü"
                    }.padding(top = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(tabs[index], null, tint = color, modifier = Modifier.size(20.dp))
                    Text(label, Modifier.padding(vertical = 4.dp), color = color, fontSize = 12.sp,
                        lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    HorizontalDivider(thickness = if (selected) 3.dp else 1.dp,
                        color = if (selected) orange else Color(0xFFEADACD))
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when(tab) {
                1 -> key(location, manual) { PantryStockScreen(onShowRecipeSuggestions, { tab = 3 }, onOpenPackageScanner, onOpenReceiptScanner, onOpenBarcodeScanner, importedProduct, onImportedProductConsumed, location, manual, selectedItem) { selectedItem = null } }
                2 -> WeeklyMealPlannerScreen({ tab = 0 }, { tab = 3 })
                3 -> ShoppingListScreen { tab = 0 }
                else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (expired.isNotEmpty() || warnings.isNotEmpty()) {
                        Surface(onClick = { urgent = true }, shape = RoundedCornerShape(14.dp), color = Color(0xFFFFEBCF)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.WarningAmber, null, tint = Color(0xFFA64A08))
                                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                    if (expired.isNotEmpty()) Text("${expired.size} ürünün tarihi geçti", color = Color(0xFF962B17))
                                    if (warnings.isNotEmpty()) Text("${warnings.size} ürünün tarihi yaklaşıyor", color = ink)
                                }
                                Icon(Icons.Outlined.ChevronRight, null, tint = ink)
                            }
                        }
                    }
                    Surface(onClick = onShowRecipeSuggestions, shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.background(Brush.linearGradient(listOf(Color(0xFFFFEFDC), Color(0xFFFFDDC6)))).padding(15.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Bugün ne pişirsem?", fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = ink)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("$ready hazır tarif", Modifier.clickable { onFilteredSuggestions("READY") }.padding(vertical = 12.dp),
                                            fontSize = 14.sp, color = Color(0xFF41651C), fontWeight = FontWeight.SemiBold)
                                        Text("  ·  ", color = ink)
                                        Text("$almost tarifte 1–2 eksik", Modifier.clickable { onFilteredSuggestions("ALMOST") }.padding(vertical = 12.dp),
                                            fontSize = 14.sp, color = Color(0xFF913707))
                                    }
                                }
                                Image(painterResource(R.drawable.pantry_pot), null, Modifier.fillMaxWidth(0.24f))
                            }
                            Button(onClick = onShowRecipeSuggestions, modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = ink)) {
                                Text("Tarifleri Gör", color = Color.White)
                                Icon(Icons.Outlined.ArrowForward, null, Modifier.padding(start = 8.dp).size(18.dp), tint = Color.White)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Stoklarım", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 21.sp, color = ink)
                        TextButton(onClick = { location = "Tümü"; manual = false; tab = 1 }) { Text("Tümü ›", color = accent) }
                    }
                    val icons = listOf(Icons.Outlined.Kitchen, Icons.Outlined.AcUnit, Icons.Outlined.Inventory2, Icons.Outlined.Eco)
                    val tints = listOf(Color(0xFF598314), Color(0xFF0088CA), Color(0xFFA76416), Color(0xFF719318))
                    DashboardGrid { index, modifier ->
                        val place = storageLocations[index]
                        val count = pantry.count { it.storageLocation == place && it.remainingQuantity > 0 }
                        DashboardTile(place, "$count ürün", icons[index], modifier, tints[index]) {
                            location = place
                            manual = false
                            tab = 1
                        }
                    }
                    Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC74709)), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Outlined.AddCircle, null)
                        Text("Ürün Ekle", Modifier.padding(start = 8.dp), fontSize = 17.sp)
                    }
                    DashboardLink("Alışveriş Listem", "$shopping ürün", Icons.Outlined.ShoppingCart) { tab = 3 }
                    DashboardLink("Ortak Mutfak", "", Icons.Outlined.Group) { kitchen = true }
                    DashboardLink("Haftalık Plan", todayPlan, Icons.Outlined.DateRange) { tab = 2 }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
    if (adding) ModalBottomSheet(onDismissRequest = { adding = false }, containerColor = cream) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Ürün Ekle", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ink)
            listOf(
                Triple("Fiş tara", Icons.Outlined.DocumentScanner, onOpenReceiptScanner),
                Triple("Barkod okut", Icons.Outlined.QrCodeScanner, onOpenBarcodeScanner),
                Triple("Ambalaj tara", Icons.Outlined.Inventory2, onOpenPackageScanner),
                Triple("Elle ekle", Icons.Outlined.Edit, { location = "Tümü"; manual = true; tab = 1 })
            ).forEach { (label, icon, action) ->
                Row(Modifier.fillMaxWidth().clickable { adding = false; action() }.padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = accent)
                    Text(label, Modifier.padding(start = 16.dp), color = ink)
                }
            }
        }
    }
    if (urgent) AlertDialog(onDismissRequest = { urgent = false }, title = { Text("Tarih uyarıları") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (warnings.isEmpty() && expired.isEmpty()) Text("Tarih uyarısı yok.")
            listOf("Tarihi geçen" to expired, "Önce tüket" to warnings).forEach { (label, items) ->
                if (items.isNotEmpty()) Text(label, fontWeight = FontWeight.Bold)
                items.sortedBy { pantryDate(it.expirationDate) }.forEach { item ->
                    TextButton(onClick = {
                        selectedItem = item
                        location = item.storageLocation
                        manual = false
                        tab = 1
                        urgent = false
                    }) { Text("${item.name} · ${item.dateType} ${item.expirationDate}\n${item.storageLocation}") }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = { urgent = false }) { Text("Kapat") } })
}

@Composable
private fun DashboardLink(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = accent)
        Text(title, Modifier.padding(horizontal = 10.dp), color = ink, fontWeight = FontWeight.SemiBold)
        Text(subtitle, Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            color = Color(0xFF765F53), fontSize = 13.sp, textAlign = TextAlign.End)
        Icon(Icons.Outlined.ChevronRight, null, tint = ink)
    }
}

@Composable
private fun DashboardGrid(tile: @Composable (Int, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth.value >= 300 * LocalDensity.current.fontScale) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            repeat(4 / columns) { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(columns) { column ->
                        tile(row * columns + column, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTile(
    title: String, subtitle: String, icon: ImageVector, modifier: Modifier, tint: Color, onClick: () -> Unit
) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(15.dp),
        color = Color.White, border = BorderStroke(1.dp, Color(0xFFF1E5DA))) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).background(tint.copy(alpha = 0.11f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(23.dp))
            }
            Column(Modifier.padding(start = 10.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ink)
                Text(subtitle, fontSize = 13.sp, color = Color(0xFF765F53))
            }
        }
    }
}
