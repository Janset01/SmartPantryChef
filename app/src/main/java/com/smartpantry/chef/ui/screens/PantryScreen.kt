package com.smartpantry.chef.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import coil3.compose.rememberAsyncImagePainter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Ingredient
import com.smartpantry.chef.data.PantryMainCategory
import com.smartpantry.chef.data.processIngredientExpirations
import com.smartpantry.chef.data.scheduleExpirationChecks
import com.smartpantry.chef.ui.screens.pantry.DeleteIngredientDialog
import com.smartpantry.chef.ui.screens.pantry.EditIngredientDialog
import com.smartpantry.chef.ui.screens.pantry.PantryInventoryTable
import com.smartpantry.chef.ui.screens.pantry.stockAmount
import com.smartpantry.chef.data.ProductStock
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

private val pantryOrange = Color(0xFFEA681F)
private val pantryButtonGradient = androidx.compose.ui.graphics.Brush.horizontalGradient(
    listOf(Color(0xFFFF943B), Color(0xFFE85A16))
)
private val pantryInk = Color(0xFF38231B)
private val pantryCream = Color(0xFFFFF8F2)

@Composable
private fun pantryPressScale(source: MutableInteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        label = "pantryPress"
    )
    return scale
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryStockScreen(
    onShowRecipeSuggestions: () -> Unit,
    onShowShoppingList: () -> Unit,
    onOpenPackageScanner: () -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onOpenBarcodeScanner: () -> Unit,
    importedProduct: ScannedPantryProduct? = null,
    onImportedProductConsumed: () -> Unit = {},
    initialLocation: String = "Tümü",
    startManual: Boolean = false,
    selectedItem: Ingredient? = null,
    onSelectionConsumed: () -> Unit = {}
) {

    val datePress = remember { MutableInteractionSource() }
    val dateScale = pantryPressScale(datePress)
    val addPress = remember { MutableInteractionSource() }
    val addScale = pantryPressScale(addPress)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val database = remember {
        AppDatabase.getDatabase(context)
    }

    val ingredientDao = database.ingredientDao()

    var ingredients by remember {
        mutableStateOf<List<Ingredient>>(emptyList())
    }

    // Yeni malzeme formu
    var name by remember {
        mutableStateOf("")
    }

    var quantity by remember {
        mutableStateOf("")
    }

    var selectedUnit by remember {
        mutableStateOf("Adet")
    }

    var unitExpanded by remember {
        mutableStateOf(false)
    }

    var expirationDate by remember {
        mutableStateOf("")
    }
    val stockScroll = rememberScrollState()
    var fullCatalog by remember { mutableStateOf(false) }
    var categoryToAdd by remember { mutableStateOf<PantryMainCategory?>(null) }
    var showManualForm by remember { mutableStateOf(startManual) }
    var dateFilter by remember { mutableStateOf("Tümü") }
    var locationFilter by remember { mutableStateOf(initialLocation) }
    var storage by remember { mutableStateOf(initialLocation.takeUnless { it == "Tümü" } ?: "Buzdolabı") }
    var purchase by remember { mutableStateOf("") }
    var dateKind by remember { mutableStateOf("SKT") }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(importedProduct) {
        importedProduct?.let { scanned ->
            name = scanned.name
            quantity = scanned.quantity
            selectedUnit = scanned.unit
            expirationDate = scanned.expirationDate
            showManualForm = true
            onImportedProductConsumed()
        }
    }

    // Dialoglarda kullanılacak malzemeler
    var repeatPurchase by remember { mutableStateOf<ProductStock?>(null) }
    var ingredientToUse by remember {
        mutableStateOf<ProductStock?>(null)
    }

    var ingredientToEdit by remember {
        mutableStateOf<Ingredient?>(null)
    }

    LaunchedEffect(selectedItem) {
        if (selectedItem != null) {
            ingredientToEdit = selectedItem
            onSelectionConsumed()
        }
    }

    var ingredientToDelete by remember {
        mutableStateOf<Ingredient?>(null)
    }

    val units = listOf(
        "Adet",
        "Gram",
        "Kilogram",
        "Mililitre",
        "Litre"
    )
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                scope.launch {
                    processIngredientExpirations(context)
                    ingredients = ingredientDao.getAllIngredients()
                }
            }
        }

    // Room'dan malzemeleri getir + son kullanma kontrolünü başlat
    LaunchedEffect(Unit) {

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }

        val removedNames =
            processIngredientExpirations(context)

        scheduleExpirationChecks(context)

        ingredients =
            ingredientDao.getAllIngredients()

        if (removedNames.isNotEmpty()) {

            val message =
                if (removedNames.size == 1) {
                    "${removedNames.first()} süresi dolmuştur ve buzdolabından çıkarılmıştır."
                } else {
                    "${removedNames.joinToString(", ")} süresi dolduğu için buzdolabından çıkarıldı."
                }

            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                Toast.makeText(
                    context,
                    message,
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // ------------------------------------------------
    // TARİH
    // ------------------------------------------------

    val calendar = Calendar.getInstance()

    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->

            expirationDate =
                "%02d.%02d.%04d".format(
                    dayOfMonth,
                    month + 1,
                    year
                )
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    // ------------------------------------------------
    // ANA EKRAN
    // ------------------------------------------------

    var discardStock by remember { mutableStateOf<ProductStock?>(null) }
    var processingExpired by remember { mutableStateOf(false) }
    fun processExpired(stock: ProductStock, discard: Boolean, replace: Boolean) {
        if (processingExpired) return
        processingExpired = true
        scope.launch {
            try {
                val updated = com.smartpantry.chef.data.PantryRepository(database).handleExpired(stock, discard, replace)
                ingredients = ingredientDao.getAllIngredients()
                discardStock = null
                val message = when {
                    !updated -> "Stok değişti. Miktarı kontrol et."
                    discard && replace -> "Çöpe atıldı ve alışveriş listesine eklendi"
                    discard -> "Çöpe atıldı"
                    else -> "Alışveriş listesine eklendi"
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                Toast.makeText(context, "İşlem tamamlanamadı. Tekrar dene.", Toast.LENGTH_SHORT).show()
            } finally {
                processingExpired = false
            }
        }
    }
    val onExpired: (ProductStock, Boolean) -> Unit = { stock, discard ->
        if (discard) discardStock = stock else processExpired(stock, false, true)
    }
    discardStock?.let { stock ->
        var replace by remember(stock) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!processingExpired) discardStock = null },
            title = { Text("Çöpe attığını onayla") },
            text = {
                Column {
                    Text("${stock.first.name} · ${stock.first.storageLocation}", fontWeight = FontWeight.Bold)
                    Text("Tarihi geçen ${stock.batches.size} alıştan toplam ${stockAmount(stock.total)} ${stock.unit} stoktan düşülecek.")
                    Row(Modifier.clickable(enabled = !processingExpired) { replace = !replace },
                        verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = replace, onCheckedChange = null,
                            modifier = Modifier.padding(12.dp))
                        Text("Alışveriş listesine de ekle")
                    }
                }
            },
            confirmButton = { Button(enabled = !processingExpired, onClick = { processExpired(stock, true, replace) }) {
                Text("Onayla")
            } },
            dismissButton = { TextButton(enabled = !processingExpired, onClick = { discardStock = null }) { Text("İptal") } }
        )
    }

    com.smartpantry.chef.ui.screens.pantry.StockSearch(
        ingredients, enabled = !showManualForm, onExpired = onExpired, onNewPurchase = { repeatPurchase = it },
        onUse = { ingredientToUse = it }, onEdit = { ingredientToEdit = it }, onDelete = { ingredientToDelete = it }
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pantryCream)
            .verticalScroll(stockScroll)
            .padding(20.dp)
    ) {

        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (listOf("Tümü") + com.smartpantry.chef.data.storageLocations + ingredients.map { it.storageLocation }.distinct()).distinct().forEach { location ->
                FilterChip(selected = locationFilter == location, onClick = { locationFilter = location }, label = { Text(location) })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Tümü", "Yaklaşan", "Tarihi geçen", "Azalan", "Tükenen").forEach { filter ->
                FilterChip(selected = dateFilter == filter, onClick = { dateFilter = filter }, label = { Text(filter) })
            }
        }
        TextButton(onClick = {
            scope.launch {
                ingredients.filter { it.isLow() && (locationFilter == "Tümü" || it.storageLocation == locationFilter) }.forEach { item ->
                    com.smartpantry.chef.data.PantryRepository(database).addShopping(item.name, (item.initialQuantity - item.remainingQuantity).coerceAtLeast(0.001), item.unit, minimum = true)
                }
                Toast.makeText(context, "Azalan ürünler alışveriş listesine eklendi", Toast.LENGTH_SHORT).show()
            }
        }) { Text("Azalanları alışverişe ekle") }
        if (!showManualForm) TextButton(onClick = {
            storage = locationFilter.takeUnless { it == "Tümü" } ?: "Buzdolabı"
            showManualForm = true
        }) { Text("Elle ürün ekle") }
        if (showManualForm) {
        // ------------------------------------------------
        // YENİ MALZEME KARTI
        // ------------------------------------------------

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFFFFFDF9)
            ),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 3.dp
            )
        ) {

            Column(
                modifier = Modifier.padding(18.dp)
            ) {

                Text(
                    text = "🥕 Yeni Malzeme",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = pantryInk
                )

                Spacer(
                    modifier = Modifier.height(16.dp)
                )

                // ------------------------------------------------
                // MALZEME ADI
                // ------------------------------------------------

                var typing by remember { mutableStateOf(false) }
                var catalogOpen by remember { mutableStateOf(false) }
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        typing = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Malzeme Adı")
                    },
                    singleLine = true
                )
                if (typing && name.trim().length >= 2) {
                    val matches = remember(name) {
                        com.smartpantry.chef.data.IngredientCategoryClassifier.searchFoods(name).take(5)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        matches.forEach { food ->
                            TextButton(onClick = { name = food; typing = false }) { Text(food) }
                        }
                    }
                }
                TextButton(onClick = { catalogOpen = true }) { Text("Gıda kataloğundan seç") }
                if (catalogOpen) {
                    FoodCatalogDialog(onDismiss = { catalogOpen = false }) { food ->
                        name = food
                        typing = false
                        catalogOpen = false
                    }
                }

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                // ------------------------------------------------
                // MİKTAR + BİRİM
                // ------------------------------------------------

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {

                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { newValue ->

                            quantity =
                                newValue.filter {

                                    it.isDigit() ||
                                            it == ',' ||
                                            it == '.'
                                }
                        },
                        modifier = Modifier.weight(1f),
                        label = {
                            Text("Miktar")
                        },
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType =
                                    KeyboardType.Text
                            ),
                        singleLine = true
                    )

                    ExposedDropdownMenuBox(
                        expanded = unitExpanded,
                        onExpandedChange = {
                            unitExpanded =
                                !unitExpanded
                        },
                        modifier = Modifier.weight(1f)
                    ) {

                        OutlinedTextField(
                            value = selectedUnit,
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(),
                            label = {
                                Text("Birim")
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults
                                    .TrailingIcon(
                                        expanded =
                                            unitExpanded
                                    )
                            },
                            singleLine = true
                        )

                        ExposedDropdownMenu(
                            expanded = unitExpanded,
                            onDismissRequest = {
                                unitExpanded = false
                            }
                        ) {

                            units.forEach { unit ->

                                DropdownMenuItem(
                                    text = {
                                        Text(unit)
                                    },
                                    onClick = {

                                        selectedUnit =
                                            unit

                                        unitExpanded =
                                            false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                // ------------------------------------------------
                // SON KULLANMA TARİHİ
                // ------------------------------------------------

                Text("Kategori: ${com.smartpantry.chef.data.IngredientCategoryClassifier.classify(name).mainCategory.title}")
                TextButton(onClick = { storage = com.smartpantry.chef.data.suggestedStorage(name) }) { Text("Önerilen konum: ${com.smartpantry.chef.data.suggestedStorage(name)}") }
                OutlinedTextField(storage, { storage = it }, label = { Text("Saklama konumu") }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    com.smartpantry.chef.data.storageLocations.forEach { place ->
                        TextButton(onClick = { storage = place }) { Text(place) }
                    }
                }
                OutlinedTextField(purchase, { purchase = it }, label = { Text("Satın alma tarihi (isteğe bağlı, GG.AA.YYYY)") }, modifier = Modifier.fillMaxWidth())
                Row {
                    listOf("SKT", "TETT").forEach { kind -> FilterChip(selected = dateKind == kind, onClick = { dateKind = kind }, label = { Text(kind) }) }
                    TextButton(onClick = { expirationDate = "" }) { Text("Tarihi kaldır") }
                }
                OutlinedTextField(
                    value = expirationDate,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Son Kullanma Tarihi")
                    },
                    placeholder = {
                        Text("Tarih seç")
                    },
                    singleLine = true
                )

                Spacer(
                    modifier = Modifier.height(10.dp)
                )

                OutlinedButton(
                    onClick = {
                        datePickerDialog.show()
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                        .graphicsLayer { scaleX = dateScale; scaleY = dateScale },
                    interactionSource = datePress,
                    shape = RoundedCornerShape(16.dp)
                ) {

                    Text(
                        text = "📅 Tarih Seç", color = pantryOrange
                    )
                }

                Spacer(
                    modifier = Modifier.height(16.dp)
                )

                // ------------------------------------------------
                // BUZDOLABINA EKLE
                // ------------------------------------------------

                Button(
                    onClick = {

                        if (
                            name.isBlank() ||
                            quantity.isBlank()
                        ) {

                            Toast.makeText(
                                context,
                                "Lütfen gerekli alanları doldur",
                                Toast.LENGTH_SHORT
                            ).show()

                            return@Button
                        }

                        val parsedQuantity =
                            quantity
                                .replace(",", ".")
                                .toDoubleOrNull()

                        if (
                            parsedQuantity == null ||
                            !parsedQuantity.isFinite() || parsedQuantity <= 0
                        ) {

                            Toast.makeText(
                                context,
                                "Geçerli bir miktar gir",
                                Toast.LENGTH_SHORT
                            ).show()

                            return@Button
                        }

                        if (saving) return@Button
                        if (storage.isBlank() || (purchase.isNotBlank() && com.smartpantry.chef.data.pantryDate(purchase) == null)) {
                            Toast.makeText(context, "Konum ve satın alma tarihini kontrol et", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        saving = true
                        scope.launch {
                            try {
                                com.smartpantry.chef.data.PantryRepository(database).add(
                                    Ingredient(name = name.trim(), initialQuantity = parsedQuantity, remainingQuantity = parsedQuantity,
                                        unit = selectedUnit, expirationDate = expirationDate, storageLocation = storage.trim(), purchaseDate = purchase, dateType = dateKind),
                                    java.util.UUID.randomUUID().toString())
                                ingredients = ingredientDao.getAllIngredients()
                                locationFilter = storage.trim()
                                dateFilter = "Tümü"
                                name = ""; quantity = ""; expirationDate = ""; purchase = ""
                                showManualForm = false
                                Toast.makeText(context, "Malzeme kaydedildi", Toast.LENGTH_SHORT).show()
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (_: Exception) { Toast.makeText(context, "Kaydedilemedi. Tekrar dene.", Toast.LENGTH_LONG).show() }
                            finally { saving = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                        .graphicsLayer { scaleX = addScale; scaleY = addScale }
                        .clip(RoundedCornerShape(17.dp))
                        .background(pantryButtonGradient),
                    interactionSource = addPress,
                    shape = RoundedCornerShape(17.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                ) {

                    Text(
                        text = "➕ Buzdolabına Ekle", fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        } // Manuel form
        Spacer(
            modifier = Modifier.height(22.dp)
        )

        // ------------------------------------------------
        // PANTRY UI V2 — KATEGORİLİ MODERN STOK TABLOSU
        // ------------------------------------------------

        Text(
            text = "📦 Malzemelerim",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = pantryInk
        )

        Spacer(
            modifier = Modifier.height(14.dp)
        )

        if (!showManualForm) {
            TextButton(onClick = { fullCatalog = true }) { Text("+ Tüm katalogdan ekle") }
        }
        if (fullCatalog || categoryToAdd != null) {
            FoodCatalogDialog(initialCategory = categoryToAdd, onDismiss = {
                fullCatalog = false
                categoryToAdd = null
            }) { food ->
                fullCatalog = false
                name = food
                storage = locationFilter.takeUnless { it == "Tümü" }
                    ?: com.smartpantry.chef.data.suggestedStorage(food)
                showManualForm = true
                categoryToAdd = null
                scope.launch { stockScroll.scrollTo(0) }
            }
        }

        PantryInventoryTable(
            onExpired = onExpired,
            allBatches = ingredients,
            location = locationFilter,
            showEmptyCategories = dateFilter == "Tümü" && !showManualForm,
            onAddCategory = { categoryToAdd = it },
            ingredients = ingredients.filter { locationFilter == "Tümü" || it.storageLocation == locationFilter }.filter {
                val date = com.smartpantry.chef.data.pantryDate(it.expirationDate)
                when (dateFilter) {
                    "Yaklaşan" -> it.isUpcoming(java.time.LocalDate.now())
                    "Tarihi geçen" -> date != null && date < java.time.LocalDate.now()
                    "Azalan" -> it.isLow()
                    "Tükenen" -> it.remainingQuantity <= 0
                    else -> true
                }
            },

            onNewPurchase = { repeatPurchase = it },
            onUseClick = { ingredient ->
                ingredientToUse =
                    ingredient
            },

            onEditClick = { ingredient ->
                ingredientToEdit =
                    ingredient
            },

            onDeleteClick = { ingredient ->
                ingredientToDelete =
                    ingredient
            }
        )

        Spacer(
            modifier = Modifier.height(30.dp)
        )
    }

    }

    // ------------------------------------------------
    // KULLANDIM DIALOG
    // ------------------------------------------------

    repeatPurchase?.let { stock ->
        NewPurchaseDialog(stock, onDismiss = { repeatPurchase = null }) { item, operationId ->
            com.smartpantry.chef.data.PantryRepository(database).add(item, operationId, separatePurchase = true)
            ingredients = ingredientDao.getAllIngredients()
            dateFilter = "Tümü"
            repeatPurchase = null
            Toast.makeText(context, "Yeni alış eklendi", Toast.LENGTH_SHORT).show()
        }
    }

    ingredientToUse?.let { stock ->
        val operationId = remember(stock) { java.util.UUID.randomUUID().toString() }

        UseIngredientDialog(
            stock = stock,

            onDismiss = {
                ingredientToUse = null
            },

            onConfirm = { amountUsed ->

                if (!amountUsed.isFinite() || amountUsed <= 0) {

                    Toast.makeText(
                        context,
                        "Geçerli bir miktar gir",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@UseIngredientDialog
                }

                if (
                    amountUsed > stock.available + 1e-9
                ) {

                    Toast.makeText(
                        context,
                        "Bu kadar stok yok",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@UseIngredientDialog
                }

                scope.launch {
                    if (!com.smartpantry.chef.data.PantryRepository(database).useStock(stock, amountUsed, operationId)) {
                        ingredients = ingredientDao.getAllIngredients()
                        ingredientToUse = null
                        Toast.makeText(context, "Stok değişti. Miktarı kontrol et.", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    ingredients =
                        ingredientDao
                            .getAllIngredients()

                    ingredientToUse = null

                    Toast.makeText(
                        context,
                        "Stok güncellendi ✅",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    // ------------------------------------------------
    // DÜZENLE DIALOG
    // ------------------------------------------------

    ingredientToEdit?.let { ingredient ->

        EditIngredientDialog(
            ingredient = ingredient,

            onDismiss = {
                ingredientToEdit = null
            },

            onSave = { updatedIngredient ->

                scope.launch {

                    com.smartpantry.chef.data.PantryRepository(database).update(updatedIngredient)

                    ingredients =
                        ingredientDao
                            .getAllIngredients()

                    ingredientToEdit = null

                    Toast.makeText(
                        context,
                        "Malzeme güncellendi ✅",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    // ------------------------------------------------
    // SİL DIALOG
    // ------------------------------------------------

    ingredientToDelete?.let { ingredient ->

        DeleteIngredientDialog(
            ingredient = ingredient,

            onDismiss = {
                ingredientToDelete = null
            },

            onConfirm = {

                scope.launch {

                    com.smartpantry.chef.data.PantryRepository(database).remove(ingredient)

                    ingredients =
                        ingredientDao
                            .getAllIngredients()

                    ingredientToDelete = null

                    if (
                        ingredientToUse?.batches?.any { it.id == ingredient.id } == true
                    ) {
                        ingredientToUse = null
                    }

                    if (
                        ingredientToEdit?.id ==
                        ingredient.id
                    ) {
                        ingredientToEdit = null
                    }

                    Toast.makeText(
                        context,
                        "Malzeme silindi 🗑️",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }
}

// ------------------------------------------------
// KULLANILAN MİKTAR DIALOG
// ------------------------------------------------

@Composable
private fun UseIngredientDialog(
    stock: ProductStock,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {

    var amount by remember(stock) {
        mutableStateOf("")
    }

    AlertDialog(
        onDismissRequest = onDismiss,

        title = {

            Text(
                text = "🍴 ${stock.first.name}"
            )
        },

        text = {

            Column {

                Text("${stock.first.storageLocation} · Kullanılabilir ${stockAmount(stock.available)} ${stock.unit}")
                val first = stock.usable.first()
                Text(if (first.expirationDate.isBlank()) "Önce en eski alıştan düşülür."
                    else "Önce ${first.dateType} ${first.expirationDate} tarihli alımdan düşülür.")
                if (stock.usable.size > 1) Text("Yetmezse sıradaki alımdan devam edilir.")
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = amount,

                    onValueChange = { newValue ->

                        amount =
                            newValue.filter {

                                it.isDigit() ||
                                        it == ',' ||
                                        it == '.'
                            }
                    },

                    modifier =
                        Modifier.fillMaxWidth(),

                    label = {

                        Text(
                            "Ne kadar kullandın?"
                        )
                    },

                    suffix = {

                        Text(
                            stock.unit
                        )
                    },

                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType =
                                KeyboardType.Text
                        ),

                    singleLine = true
                )
            }
        },

        confirmButton = {

            Button(
                onClick = {

                    val amountValue =
                        amount
                            .replace(",", ".")
                            .toDoubleOrNull()

                    if (amountValue != null) {

                        onConfirm(
                            amountValue
                        )
                    }
                }
            ) {

                Text(
                    "Stoktan Düş"
                )
            }
        },

        dismissButton = {

            TextButton(
                onClick = onDismiss
            ) {

                Text(
                    "İptal"
                )
            }
        }
    )
}
