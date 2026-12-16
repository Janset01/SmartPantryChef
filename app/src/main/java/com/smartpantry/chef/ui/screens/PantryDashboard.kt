package com.smartpantry.chef.ui.screens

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
import java.time.temporal.ChronoUnit

private val accent = Color(0xFFEF681F)
private val ink = Color(0xFF38231B)
private val cream = Color(0xFFFFF8F2)

@Composable
fun PantryScreen(onShowRecipeSuggestions: () -> Unit, onShowShoppingList: () -> Unit,
    onOpenPackageScanner: () -> Unit, onOpenReceiptScanner: () -> Unit, onOpenBarcodeScanner: () -> Unit,
    importedProduct: ScannedPantryProduct? = null, onImportedProductConsumed: () -> Unit = {},
    onFilteredSuggestions: (String) -> Unit = { onShowRecipeSuggestions() }) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getDatabase(context) }
    val pantry by db.ingredientDao().observeIngredients().collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var location by rememberSaveable { mutableStateOf("Tümü") }
    var manual by rememberSaveable { mutableStateOf(false) }
    var kitchen by remember { mutableStateOf(false) }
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
    val warnings = pantry.filter { it.remainingQuantity > 0 && pantryDate(it.expirationDate)?.let { d -> ChronoUnit.DAYS.between(LocalDate.now(), d) <= 5 } == true }
    Column(Modifier.fillMaxSize().background(cream)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Kitchen, null, tint = ink)
            Text("Buzdolabım", Modifier.weight(1f).padding(start = 8.dp), fontSize = 23.sp, fontWeight = FontWeight.Bold, color = ink)
            TextButton(onClick = { kitchen = true }) { Text("Kişisel mutfak ⌄", color = ink, fontSize = 12.sp) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("Özet", "Stoklar", "Haftalık Plan", "Alışveriş").forEachIndexed { index, label ->
                Column(Modifier.weight(1f).clickable { tab = index; manual = false; location = "Tümü" }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, Modifier.padding(vertical = 12.dp), color = if (tab == index) accent else ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(thickness = if (tab == index) 3.dp else 1.dp, color = if (tab == index) accent else Color(0xFFEADACD))
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when(tab) {
                1 -> key(location, manual) { PantryStockScreen(onShowRecipeSuggestions, { tab = 3 }, onOpenPackageScanner, onOpenReceiptScanner, onOpenBarcodeScanner, importedProduct, onImportedProductConsumed, location, manual) }
                2 -> WeeklyMealPlannerScreen({ tab = 0 }, { tab = 3 })
                3 -> ShoppingListScreen { tab = 0 }
                else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFFFFDF9), border = BorderStroke(1.dp, Color(0xFFEEDACB))) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Sync, null, tint = accent)
                            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                Text("Son güncelleme", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(latest, fontSize = 11.sp, lineHeight = 14.sp, color = ink)
                            }
                            TextButton(onClick = { urgent = true }) { Text("Önce tüket: ${warnings.size}", fontSize = 11.sp, color = accent) }
                        }
                    }
                    Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFFFFEADB), border = BorderStroke(1.dp, Color(0xFFF0BA95))) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Restaurant, null, tint = accent, modifier = Modifier.size(36.dp))
                                Text("Elimdekilerle ne yapabilirim?", Modifier.padding(start = 10.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ink)
                            }
                            Text("Tariflerinden, mevcut stoklarına göre hazırlayabileceğin öneriler.", fontSize = 13.sp, lineHeight = 17.sp, color = ink)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmallDashboardCard("Hemen yapılabilir", "$ready tarif", Icons.Outlined.CheckCircle, Modifier.weight(1f)) { onFilteredSuggestions("READY") }
                                SmallDashboardCard("1–2 eksikle yapılır", "$almost tarif", Icons.Outlined.RestaurantMenu, Modifier.weight(1f)) { onFilteredSuggestions("ALMOST") }
                            }
                            Button(onClick = onShowRecipeSuggestions, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = accent)) { Text("Tarifleri Gör  →") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallDashboardCard("Bugünkü Planım", todayPlan, Icons.Outlined.DateRange, Modifier.weight(1f)) { tab = 2 }
                        SmallDashboardCard("Alışveriş Listem", "$shopping ürün", Icons.Outlined.ShoppingCart, Modifier.weight(1f)) { tab = 3 }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Stok Özeti", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 21.sp, color = ink)
                        TextButton(onClick = { location = "Tümü"; tab = 1 }) { Text("Tümünü gör →", color = accent) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val icons = listOf(Icons.Outlined.Kitchen, Icons.Outlined.AcUnit, Icons.Outlined.Inventory2, Icons.Outlined.LocalDining)
                        storageLocations.forEachIndexed { index, place ->
                            DashboardTile(place, "${pantry.count { it.storageLocation == place && it.remainingQuantity > 0 }} ürün", icons[index], Modifier.weight(1f)) { location = place; manual = false; tab = 1 }
                        }
                    }
                    Text("⊕ Ürün Ekle", fontWeight = FontWeight.Bold, fontSize = 21.sp, color = ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DashboardTile("Fiş tara", "", Icons.Outlined.DocumentScanner, Modifier.weight(1f), onOpenReceiptScanner)
                        DashboardTile("Barkod okut", "", Icons.Outlined.QrCodeScanner, Modifier.weight(1f), onOpenBarcodeScanner)
                        DashboardTile("Ambalaj tara", "", Icons.Outlined.Inventory2, Modifier.weight(1f), onOpenPackageScanner)
                        DashboardTile("Elle ekle", "", Icons.Outlined.Edit, Modifier.weight(1f)) { manual = true; tab = 1 }
                    }
                    Text("ⓘ Planladığın yemekler stoktan düşmez. “Yaptım” dediğinde miktarları onayladıktan sonra stok güncellenir.", color = ink, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                }
            }
        }
    }
    if (kitchen) AlertDialog(onDismissRequest = { kitchen = false }, title = { Text("Kişisel mutfağın") }, text = { Text("Stokların bu cihazda saklanıyor. Ortak mutfak davetleri ve cihazlar arası paylaşım henüz kullanıma açık değil.") }, confirmButton = { TextButton(onClick = { kitchen = false }) { Text("Tamam") } })
    if (urgent) AlertDialog(onDismissRequest = { urgent = false }, title = { Text("Önce tüket") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (warnings.isEmpty()) Text("Yaklaşan tarihli ürün yok.")
            warnings.sortedBy { pantryDate(it.expirationDate) }.forEach { item ->
                TextButton(onClick = { location = item.storageLocation; tab = 1; urgent = false }) { Text("${item.name} · ${item.dateType} ${item.expirationDate}\n${item.storageLocation}") }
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

@Composable private fun DashboardTile(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(17.dp), color = Color(0xFFFFFCF7), border = BorderStroke(1.dp, Color(0xFFEEDACB)), shadowElevation = 1.dp) {
        Column(Modifier.padding(vertical = 12.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(28.dp))
            Text(title, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, color = ink)
            if (subtitle.isNotBlank()) Text(subtitle, fontSize = 11.sp, color = ink)
        }
    }
}
