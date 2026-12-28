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
    var selectedItem by remember { mutableStateOf<Ingredient?>(null) }
    var urgent by remember { mutableStateOf(false) }
    var ready by remember { mutableIntStateOf(0) }
    var almost by remember { mutableIntStateOf(0) }
    var shopping by remember { mutableIntStateOf(0) }
    var latest by remember { mutableStateOf("Henüz stok hareketi yok") }
    var todayPlan by remember { mutableStateOf("Bugün için yemek ekle") }
    LaunchedEffect(importedProduct) { if (importedProduct != null) { tab = 1; manual = true } }
    LaunchedEffect(pantry, tab) {
        val rows = db.recipeIngredientDao().getAllRecipeIngredients()
        val matches = db.recipeDao().getAllRecipes().map { RecipeMatcher.matchRecipe(it, rows.filter { row -> row.recipeId == it.id }, pantry) }
        ready = matches.count { it.totalIngredients > 0 && it.status == MatchStatus.CAN_MAKE }
        almost = matches.count { it.totalIngredients > 0 && it.status == MatchStatus.ALMOST_READY }
        shopping = db.shoppingItemDao().getAllShoppingItems().count { !it.isPurchased }
        latest = db.pantryOperationDao().latest()?.description ?: "Henüz stok hareketi yok"
        todayPlan = readPlan(context).filter { it.date == LocalDate.now().toString() }.joinToString { it.name + " · " + if (it.done) "Yaptım" else if (it.cooking) "Yapıyorum" else "Planlandı" }.ifBlank { "Bugün için yemek ekle" }
    }
    val today = LocalDate.now()
    val warnings = pantry.filter { it.isUpcoming(today) }
    val expired = pantry.filter { it.remainingQuantity > 0 && pantryDate(it.expirationDate)?.isBefore(today) == true }
    Column(Modifier.fillMaxSize().background(cream)) {
        if (tab == 0) {
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.SoupKitchen, null, tint = orange, modifier = Modifier.size(28.dp))
                Text("SmartPantry", Modifier.padding(start = 5.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink)
                Text("Chef", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = accent)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { urgent = true }) {
                    BadgedBox(badge = { if (warnings.isNotEmpty() || expired.isNotEmpty()) Badge(containerColor = orange) }) {
                        Icon(Icons.Outlined.Notifications, "Tarih uyarıları", tint = ink)
                    }
                }
                if (onProfile != null) IconButton(onClick = onProfile) {
                    Icon(Icons.Outlined.AccountCircle, "Profil", tint = accent, modifier = Modifier.size(32.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Kitchen, null, tint = ink, modifier = Modifier.size(28.dp))
            Text("Buzdolabım", Modifier.weight(1f).padding(start = 6.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
            TextButton(onClick = { kitchen = true }, colors = ButtonDefaults.textButtonColors(containerColor = Color(0xFFFFE6C9))) {
                Icon(Icons.Outlined.Group, null, tint = accent, modifier = Modifier.size(19.dp))
                Text(" Ortak Mutfak ›", color = ink, fontSize = 13.sp)
            }
        }
        val labels = listOf("Özet", "Stoklar", "Haftalık Plan", "Alışveriş")
        val tabs = listOf(Icons.Outlined.GridView, Icons.Outlined.Inventory2, Icons.Outlined.DateRange, Icons.Outlined.ShoppingCart)
        Row(Modifier.fillMaxWidth().selectableGroup()) {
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
                else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFFFFDF9), border = BorderStroke(1.dp, Color(0xFFEEDACB))) {
                        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Sync, null, tint = accent)
                            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                Text("Son güncelleme", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(latest, fontSize = 11.sp, lineHeight = 14.sp, color = ink)
                            }
                            TextButton(onClick = { urgent = true },
                                colors = ButtonDefaults.textButtonColors(containerColor = Color(0xFFFFEAD6))) {
                                Text("Önce tüket: ${warnings.size} ürün ›", fontSize = 12.sp, color = Color(0xFF9B360C))
                            }
                        }
                    }
                    Surface(shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, Color(0xFFFFCBAC)), shadowElevation = 3.dp) {
                        Column(
                            Modifier.background(Brush.linearGradient(listOf(Color(0xFFFFF5E9), Color(0xFFFFDFD1)))).padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Elimdekilerle ne yapabilirim?", fontSize = 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = ink)
                                    Text("Stokundaki malzemelere uygun tarifleri keşfet.", Modifier.padding(top = 4.dp),
                                        fontSize = 13.sp, lineHeight = 17.sp, color = ink)
                                }
                                Image(painterResource(R.drawable.pantry_pot), null, Modifier.fillMaxWidth(0.28f))
                            }
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                RecipeShortcut("Hemen yapılabilir ($ready)", Icons.Outlined.CheckCircle, Color(0xFF528020), Modifier.weight(1f)) {
                                    onFilteredSuggestions("READY")
                                }
                                RecipeShortcut("1–2 eksikle yapılır ($almost)", Icons.Outlined.RestaurantMenu, accent, Modifier.weight(1f)) {
                                    onFilteredSuggestions("ALMOST")
                                }
                            }
                            Button(onClick = onShowRecipeSuggestions, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD94A00))) {
                                Text("Tarifleri Gör  →", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Stok Özeti", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 21.sp, color = ink)
                        TextButton(onClick = { location = "Tümü"; tab = 1 }) { Text("Tümünü gör →", color = accent) }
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
                        colors = ButtonDefaults.buttonColors(containerColor = orange), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Outlined.AddCircle, null)
                        Text("Ürün Ekle", Modifier.padding(start = 8.dp), fontSize = 17.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallDashboardCard("Bugünkü Planım", todayPlan, Icons.Outlined.DateRange, Modifier.weight(1f)) { tab = 2 }
                        SmallDashboardCard("Alışveriş Listem", "$shopping ürün", Icons.Outlined.ShoppingCart, Modifier.weight(1f)) { tab = 3 }
                    }
                    Text("ⓘ Planladığın yemekler stoktan düşmez. “Yaptım” dediğinde miktarları onayladıktan sonra stok güncellenir.", color = ink, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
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

@Composable private fun SmallDashboardCard(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(17.dp), color = Color(0xFFFFFCF7), border = BorderStroke(1.dp, Color(0xFFEEDACB)), shadowElevation = 1.dp) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(25.dp))
            Column(Modifier.weight(1f).padding(start = 7.dp)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp, color = ink)
                Text(subtitle, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = ink)
            }
        }
    }
}

@Composable
private fun RecipeShortcut(label: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier.fillMaxHeight(), shape = RoundedCornerShape(14.dp),
        color = Color(0xFFFFFCF7), shadowElevation = 1.dp) {
        Row(Modifier.heightIn(min = 48.dp).padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, Modifier.padding(start = 5.dp), fontSize = 12.sp, lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold, color = ink)
        }
    }
}

@Composable
private fun DashboardGrid(tile: @Composable (Int, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth.value >= 340 * LocalDensity.current.fontScale) 4 else 2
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
        color = Color(0xFFFFFBF5), border = BorderStroke(1.dp, Color(0xFFFFE7D5)), shadowElevation = 2.dp) {
        Column(Modifier.padding(vertical = 9.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(25.dp))
            Text(title, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium,
                color = ink, textAlign = TextAlign.Center)
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF776014))
            }
        }
    }
}
