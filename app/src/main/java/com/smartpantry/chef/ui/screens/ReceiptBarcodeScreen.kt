package com.smartpantry.chef.ui.screens

import androidx.room.withTransaction
import com.smartpantry.chef.data.IngredientCategoryClassifier
import com.smartpantry.chef.data.suggestedStorage
import com.smartpantry.chef.data.storageLocations
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Ingredient
import com.smartpantry.chef.data.ScannedFoodValidator
import com.smartpantry.chef.data.ScannedFoodStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

private val scanOrange = Color(0xFFEA681F)
private val scanCream = Color(0xFFFFF8F2)
private val scanInk = Color(0xFF38231B)

private data class BarcodeProduct(val name: String, val amount: String?, val unit: String?)

private suspend fun lookupProductByBarcode(code: String): BarcodeProduct? = withContext(Dispatchers.IO) {
    if (!code.matches(Regex("""\d{8,14}"""))) return@withContext null
    val url = "https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name,product_name_tr,quantity"
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        connection.setRequestProperty("User-Agent", "SmartPantryChef/1.0 (https://github.com/Janset01/SmartPantryChef)")
        if (connection.responseCode != 200) return@withContext null
        val data = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        if (data.optInt("status") != 1) return@withContext null
        val product = data.optJSONObject("product") ?: return@withContext null
        val name = product.optString("product_name_tr").takeIf { it.isNotBlank() }
            ?: product.optString("product_name").takeIf { it.isNotBlank() } ?: return@withContext null
        val weight = product.optString("quantity")
        val parsed = Regex("""(?i)(\d+(?:[.,]\d+)?)\s*(ml|l|lt|g|gr|kg)\b""").find(weight)
        val amount = parsed?.groupValues?.get(1)?.replace(",", ".")
        val unit = when(parsed?.groupValues?.get(2)?.lowercase(Locale.ROOT)) {
            "ml" -> "Mililitre"
            "l", "lt" -> "Litre"
            "g", "gr" -> "Gram"
            "kg" -> "Kilogram"
            else -> null
        }
        BarcodeProduct(name, amount, unit)
    } finally { connection.disconnect() }
}

private data class ReceiptRow(
    val id: Int, val name: String, val amount: String = "1",
    val unit: String = "Adet", val date: String = "", val selected: Boolean = false,
    val printed: String, val location: String, val key: String,
    val original: String, val learned: Boolean
)

private fun validCalendarDate(date: String): Boolean = runCatching {
    val parser = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).apply { isLenient = false }
    parser.parse(date)?.let { parser.format(it) == date } ?: false
}.getOrDefault(false)

// Receipt OCR is unstructured; NEVER silently interpret price lines as verified stock.
private fun receiptCandidates(raw: String, aliases: Map<String, *>) =
    com.smartpantry.chef.data.receiptFoods(raw, aliases, includeUnknown = true).map { food ->
    ReceiptRow(food.id, food.name, amount = food.amount?.quantity.orEmpty(), unit = food.amount?.unit ?: "Adet",
        selected = food.name.isNotBlank() && food.amount != null, printed = food.printed,
        location = suggestedStorage(food.name), key = food.key, original = food.name, learned = food.learned)
}

@Composable
fun ReceiptBarcodeScreen(
    barcodeMode: Boolean,
    onBack: () -> Unit,
    onBarcodeProduct: (ScannedPantryProduct) -> Unit
) {
    val context = LocalContext.current
    val aliases = remember(context) { context.getSharedPreferences("receipt_food_aliases", 0) }
    var unknown by remember { mutableStateOf<List<ReceiptRow>>(emptyList()) }
    var pickingLine by remember { mutableStateOf(false) }
    val receiptList = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = rememberCoroutineScope()
    var receiptOperation by remember { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var receiptPurchase by remember { mutableStateOf("") }
    val db = remember(context) { AppDatabase.getDatabase(context) }
    val textReader = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val barcodeReader = remember { BarcodeScanning.getClient() }
    DisposableEffect(Unit) {
        onDispose { textReader.close(); barcodeReader.close() }
    }
    var isReading by remember { mutableStateOf(false) }
    var showLiveCamera by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var scannedText by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf<List<ReceiptRow>>(emptyList()) }
    var barcode by remember { mutableStateOf("") }
    var productLookupStatus by remember { mutableStateOf("") }
    var lookingUp by remember { mutableStateOf(false) }
    var productName by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("Adet") }
    var expiration by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf("") }
    var barcodeFoodConfirmed by remember(barcode) { mutableStateOf(false) }
    LaunchedEffect(barcode, isReading) {
        if (isReading) return@LaunchedEffect
        if (barcode.isNotBlank() && barcodeMode) {
            lookingUp = true
            productLookupStatus = "Ürün bilgileri aranıyor..."
            val info = runCatching { lookupProductByBarcode(barcode) }.getOrNull()
            if (info != null) {
                productName = info.name
                info.amount?.let { amount = it }
                info.unit?.let { unit = it }
                productLookupStatus = "Open Food Facts ürün bilgileri bulundu. Kaydetmeden önce kontrol edin."
            } else productLookupStatus = "Barkod veritabanında bulunamadı. Alanları elle doldurun."
            lookingUp = false
        }
    }


    fun scan(uri: Uri) {
        isReading = true
        error = ""
        success = ""
        rows = emptyList()
        unknown = emptyList()
        scannedText = ""
        receiptPurchase = ""
        if (barcodeMode) {
            barcode = ""
            lookingUp = false
            productLookupStatus = ""
            productName = ""
            amount = "1"
            unit = "Adet"
            expiration = ""
            barcodeFoodConfirmed = false
        }
        try {
            val image = InputImage.fromFilePath(context, uri)
            if (barcodeMode) {
                barcodeReader.process(image).addOnSuccessListener { codes ->
                    barcode = codes.mapNotNull { it.rawValue }.firstOrNull { it.matches(Regex("[0-9]{8,14}")) }.orEmpty()
                    if (barcode.isEmpty()) error = "Barkod bulunamadı. Net bir fotoğraf seç veya tekrar dene."
                    isReading = false
                }.addOnFailureListener {
                    error = "Barkod okunamadı: ${it.localizedMessage ?: "Tekrar dene."}"
                    isReading = false
                }
            } else {
                textReader.process(image).addOnSuccessListener { result ->
                    scannedText = result.text
                    receiptPurchase = com.smartpantry.chef.data.parseReceiptPurchaseDate(result.text) ?: ""
                    receiptOperation = java.util.UUID.nameUUIDFromBytes(result.text.toByteArray()).toString()
                    val candidates = receiptCandidates(result.text, aliases.all)
                    rows = candidates.filter { it.name.isNotBlank() }
                    unknown = candidates.filter { it.name.isBlank() }
                    if (candidates.isEmpty()) error = "Ürün adları ayırt edilemedi. Fotoğrafı yeniden çekebilirsin."
                    isReading = false
                }.addOnFailureListener {
                    error = "Fiş okunamadı: ${it.localizedMessage ?: "Tekrar dene."}"
                    isReading = false
                }
            }
        } catch (e: Exception) {
            error = e.localizedMessage ?: "Görüntü açılamadı."
            isReading = false
        }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showLiveCamera = true
        else error = "Kamera izni verilmedi. Galeriden fotoğraf seçebilirsin."
    }
    fun openLiveCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
            showLiveCamera = true
        else cameraPermission.launch(Manifest.permission.CAMERA)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scan(uri)
    }
    // The Android camera app captures at full resolution using the same private FileProvider.
    var pictureUri by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) pictureUri?.let(::scan) else error = "Fotoğraf çekimi iptal edildi."
    }
    fun takePhoto() {
        runCatching {
            val dir = java.io.File(context.cacheDir, "scanner_photos").apply { mkdirs() }
            val photo = java.io.File.createTempFile("scan_", ".jpg", dir)
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context, "${context.packageName}.scannerprovider", photo)
            pictureUri = uri
            camera.launch(uri)
        }.onFailure { error = "Kamera açılamadı: ${it.localizedMessage ?: "Tekrar dene."}" }
    }
    if (showLiveCamera) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            PantryLiveCamera(Modifier.fillMaxSize(), receipt = !barcodeMode,
                onPhoto = { uri -> showLiveCamera = false; scan(uri) },
                onError = { error = it; showLiveCamera = false })
            TextButton(onClick = { showLiveCamera = false }, modifier = Modifier.align(Alignment.TopStart)) {
                Text("✕ Kapat", color = Color.White)
            }
            Text(if (barcodeMode) "Barkodu çerçeve içine yerleştir" else "Fişin tarihini ve tüm ürünleri kadraja al",
                color = Color.White, modifier = Modifier.align(Alignment.TopCenter).padding(top = 65.dp))
        }
    } else Column(Modifier.fillMaxSize().background(scanCream).padding(horizontal = 16.dp)) {
        TextButton(onClick = onBack) { Text("‹ Buzdolabıma dön", color = scanOrange) }
        Text(if (barcodeMode) "Barkod Okut" else "Fiş Tara",
            fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, color = scanInk)
        Text(if (barcodeMode)
            "Barkodu fotoğraflayarak numarasını oku. Ürün adı, miktar ve tarih bilgilerini doğrula."
        else "Fişin tamamını çek veya galeriden seç. Yalnızca katalogdaki gıdaları kontrol edip ekle.",
            color = Color(0xFF80695C), fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = ::openLiveCamera, enabled = !isReading && !saving, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = scanOrange)) { Text("📷 Fotoğraf çek") }
            OutlinedButton(onClick = { gallery.launch("image/*") }, enabled = !isReading && !saving,
                modifier = Modifier.weight(1f)) { Text("Galeriden seç") }
        }
        if (isReading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = scanOrange)
        if (error.isNotEmpty()) Text(error, color = Color(0xFFB74726), fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        if (barcodeMode) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (barcode.isNotBlank()) {
                    Text("Okunan barkod: $barcode", fontWeight = FontWeight.Bold)
                    Text("Barkod numarası tek başına ürün adını veya SKT'yi doğrulamaz.",
                        fontSize = 12.sp, color = Color(0xFF80695C))
                }
                if (barcode.isNotBlank()) {
                    Text(productLookupStatus, color = scanOrange, fontSize = 12.sp)
                    if (lookingUp) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                val barcodeFoodStatus = ScannedFoodValidator.classify(productName)
                if (barcodeFoodStatus == ScannedFoodStatus.NOT_FOOD) {
                    Text("Bu ürün gıda dışı olarak algılandı. Buzdolabım stoklarına eklenemez.",
                        color = Color(0xFFB3261E), fontSize = 12.sp)
                } else if (barcodeFoodStatus == ScannedFoodStatus.REVIEW && productName.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = barcodeFoodConfirmed, onCheckedChange = { barcodeFoodConfirmed = it })
                        Text("Bu ürünün yenilebilir bir gıda olduğunu ambalajından doğruladım.",
                            fontSize = 12.sp, modifier = Modifier.weight(1f))
                    }
                } else if (barcodeFoodStatus == ScannedFoodStatus.FOOD) {
                    Text("✓ Gıda ürünü olarak tanındı", color = Color(0xFF397F4B), fontSize = 12.sp)
                }
                OutlinedTextField(productName, { productName = it; barcodeFoodConfirmed = false },
                    label = { Text("Ürün adı") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amount, { amount = it }, label = { Text("Miktar") }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Adet", "Litre", "Mililitre", "Gram", "Kilogram").forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                        Spacer(Modifier.width(5.dp))
                    }
                }
                OutlinedTextField(expiration, { expiration = it }, label = { Text("Ambalajdaki SKT (GG.AA.YYYY)") },
                    modifier = Modifier.fillMaxWidth())
                Text("TETT ile SKT farklıdır. Tarihi ambalajdan doğrulayın.", fontSize = 12.sp)
                Button(onClick = { onBarcodeProduct(ScannedPantryProduct(productName.trim(), amount, unit, expiration)) },
                    enabled = barcode.isNotEmpty() && productName.isNotBlank() &&
                        (barcodeFoodStatus == ScannedFoodStatus.FOOD ||
                            (barcodeFoodStatus == ScannedFoodStatus.REVIEW && barcodeFoodConfirmed)) &&
                        parsePositivePantryQuantity(amount) != null && (expiration.isBlank() || validCalendarDate(expiration)),
                    modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = scanOrange)) {
                    Text("Bilgileri stok formuna aktar")
                }
            }
        } else {
            if (scannedText.isNotBlank()) {
                Text("${rows.size} satır • ${rows.count { it.selected }} seçili. Miktarı okunmayanları doldurup seç.",
                    fontSize = 12.sp, color = scanInk)
                if (unknown.isNotEmpty()) TextButton(enabled = !saving, onClick = { pickingLine = true }) {
                    Text("Tanınmayan satırları göster")
                }
                if (pickingLine) AlertDialog(
                    onDismissRequest = { pickingLine = false },
                    title = { Text("Gıdaya ait satırı seç") },
                    text = {
                        LazyColumn {
                            itemsIndexed(unknown) { _, line ->
                                TextButton(onClick = {
                                    rows = listOf(line) + rows
                                    unknown = unknown - line
                                    pickingLine = false
                                    scope.launch { receiptList.scrollToItem(0) }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(line.printed, Modifier.fillMaxWidth())
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { pickingLine = false }) { Text("Kapat") } }
                )
            }
            if (success.isNotBlank()) Text(success, color = Color(0xFF32804A))
            if (rows.isNotEmpty()) {
                OutlinedTextField(receiptPurchase, { receiptPurchase = it }, enabled = !saving,
                    label = { Text("Fiş tarihi · GG.AA.YYYY") }, modifier = Modifier.fillMaxWidth())
                if (!validCalendarDate(receiptPurchase)) Text("Alış tarihini fişten kontrol edip gir.", color = scanOrange)
            }
            LazyColumn(Modifier.weight(1f), state = receiptList, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(rows, key = { _, row -> row.id }) { index, row ->
                    val foodStatus = ScannedFoodValidator.classify(row.name)
                    val category = IngredientCategoryClassifier.classify(row.name).mainCategory
                    val canSelect = foodStatus == ScannedFoodStatus.FOOD &&
                        IngredientCategoryClassifier.catalogName(row.name)?.equals(row.name.trim(), true) == true
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(row.printed, fontSize = 12.sp, color = Color.DarkGray)
                            if (row.name != row.original && canSelect) {
                                Text("Stoka eklediğinde bu adı hatırlayacağım.", fontSize = 12.sp)
                            } else if (row.learned) {
                                Text("Önceki fişinden hatırladım", color = Color(0xFF397F4B), fontSize = 12.sp)
                            }
                            Row {
                                Checkbox(row.selected && canSelect, enabled = canSelect, onCheckedChange = { v ->
                                    rows = rows.map { if (it.id == row.id) it.copy(selected = v) else it }
                                })
                                OutlinedTextField(row.name, onValueChange = { v ->
                                    rows = rows.map {
                                        if (it.id == row.id) it.copy(
                                            name = v, selected = false, location = suggestedStorage(v)
                                        ) else it
                                    }
                                }, label = { Text("Ürün adı") }, modifier = Modifier.weight(1f))
                            }
                            Text(if (canSelect) "${category.emoji} ${category.title}" else "Katalogdaki tam ürün adını gir.",
                                color = if (canSelect) Color(0xFF397F4B) else scanOrange, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(row.amount, onValueChange = { v ->
                                    rows = rows.map { if (it.id == row.id) it.copy(amount = v) else it }
                                }, label = { Text("Miktar") }, modifier = Modifier.weight(1f))
                                var expanded by remember { mutableStateOf(false) }
                                Box(Modifier.weight(1f)) {
                                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(row.unit) }
                                    DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                                        listOf("Adet","Litre","Mililitre","Gram","Kilogram").forEach { u ->
                                            DropdownMenuItem(text = { Text(u) }, onClick = {
                                                rows = rows.map { if (it.id == row.id) it.copy(unit = u) else it }
                                                expanded = false
                                            })
                                        }
                                    }
                                }
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                storageLocations.forEach { place ->
                                    FilterChip(selected = row.location == place, onClick = {
                                        rows = rows.map { if (it.id == row.id) it.copy(location = place) else it }
                                    }, label = { Text(place) })
                                    Spacer(Modifier.width(4.dp))
                                }
                            }
                            OutlinedTextField(row.date, onValueChange = { v ->
                                rows = rows.map { if (it.id == row.id) it.copy(date = v) else it }
                            }, label = { Text("Ambalaj SKT'si • GG.AA.YYYY") },
                                modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                item {
                    if (rows.isNotEmpty()) {
                        Text("Fiş tarihi satın alma tarihidir. Ambalaj SKT’si bilinmiyorsa boş bırakabilirsin.",
                            fontSize = 12.sp, color = Color(0xFF916332))
                    }
                }
            }
            val chosen = rows.filter { it.selected }
            val allValid = chosen.isNotEmpty() && chosen.all {
                val decision = ScannedFoodValidator.classify(it.name)
                val foodApproved = decision == ScannedFoodStatus.FOOD &&
                    IngredientCategoryClassifier.catalogName(it.name)?.equals(it.name.trim(), true) == true
                foodApproved && it.name.isNotBlank() &&
                    parsePositivePantryQuantity(it.amount) != null &&
                    (it.date.isBlank() || validCalendarDate(it.date)) && it.location in storageLocations &&
                    validCalendarDate(receiptPurchase)
            }
            Button(onClick = {
                saving = true
                val purchase = receiptPurchase
                scope.launch {
                    try {
                        val saved = db.withTransaction {
                            chosen.count { row ->
                            val amountValue = row.amount.replace(",", ".").toDouble()
                            com.smartpantry.chef.data.PantryRepository(db).add(
                                Ingredient(name = row.name.trim(), initialQuantity = amountValue,
                                    remainingQuantity = amountValue, unit = row.unit,
                                    expirationDate = row.date, storageLocation = row.location, purchaseDate = purchase),
                                "receipt:$receiptOperation:${row.id}"
                            )
                            }
                        }
                        val editor = aliases.edit()
                        chosen.filter { it.name != it.original && it.key.isNotBlank() }.forEach { row ->
                            editor.putString(row.key, IngredientCategoryClassifier.catalogName(row.name))
                        }
                        editor.apply()
                        success = if (saved == 0) "Bu satırlar daha önce eklendi." else "$saved satır stoklara eklendi."
                        rows = rows.filterNot { it.id in chosen.map { row -> row.id } }
                    } catch (e: Exception) { error = "Kayıt hatası: ${e.localizedMessage}" }
                    saving = false
                }
            }, enabled = !saving && allValid, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = scanOrange)) {
                Text("Onaylanan ürünleri stoka ekle")
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
