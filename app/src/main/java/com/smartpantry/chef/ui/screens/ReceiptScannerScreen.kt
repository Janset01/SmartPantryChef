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
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Ingredient
import com.smartpantry.chef.data.ScannedFoodValidator
import com.smartpantry.chef.data.ScannedFoodStatus
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private val scanOrange = Color(0xFFEA681F)
private val scanCream = Color(0xFFFFF8F2)
private val scanInk = Color(0xFF38231B)

private data class ReceiptRow(
    val id: Int, val name: String, val amount: String = "1",
    val unit: String = "Adet", val selected: Boolean = false,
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
    ReceiptRow(food.id, food.name, amount = food.amount?.quantity.orEmpty(), unit = food.amount?.unit ?: "Gram",
        selected = food.name.isNotBlank() && food.amount != null, printed = food.printed,
        location = suggestedStorage(food.name), key = food.key, original = food.name, learned = food.learned)
}

@Composable
fun ReceiptScannerScreen(
    exitRequested: Boolean,
    requestExit: () -> Unit,
    cancelExit: () -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val aliases = remember(context) { context.getSharedPreferences("receipt_food_aliases", 0) }
    var unknown by remember { mutableStateOf<List<ReceiptRow>>(emptyList()) }
    var pickingLine by remember { mutableStateOf(false) }
    val receiptList = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = rememberCoroutineScope()
    var receiptOperation by remember { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var receiptPurchase by remember { mutableStateOf("") }
    var assumedDate by remember { mutableStateOf(false) }
    val db = remember(context) { AppDatabase.getDatabase(context) }
    val textReader = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    DisposableEffect(Unit) {
        onDispose { textReader.close() }
    }
    var isReading by remember { mutableStateOf(false) }
    var showLiveCamera by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var scannedText by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf<List<ReceiptRow>>(emptyList()) }
    var saving by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf("") }
    var savedCount by remember { mutableIntStateOf(0) }
    var duplicateCount by remember { mutableIntStateOf(0) }
    val hasReceipt = rows.isNotEmpty() || unknown.isNotEmpty() || success.isNotEmpty()
    androidx.activity.compose.BackHandler(enabled = showLiveCamera) { showLiveCamera = false }
    LaunchedEffect(exitRequested, isReading, saving) {
        if (exitRequested && !isReading && !saving) {
            showLiveCamera = false
            if (!hasReceipt) onExit()
        }
    }
    fun scan(uri: Uri) {
        isReading = true
        error = ""
        success = ""
        savedCount = 0
        duplicateCount = 0
        rows = emptyList()
        unknown = emptyList()
        scannedText = ""
        receiptPurchase = ""
        try {
            val image = InputImage.fromFilePath(context, uri)
            textReader.process(image).addOnSuccessListener { result ->
                scannedText = result.text
                val printedDate = com.smartpantry.chef.data.parseReceiptPurchaseDate(result.text)
                assumedDate = printedDate == null
                receiptPurchase = printedDate ?: SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(java.util.Date())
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
            ReceiptCamera(Modifier.fillMaxSize(),
                onPhoto = { uri -> showLiveCamera = false; scan(uri) },
                onError = { error = it; showLiveCamera = false })
            TextButton(onClick = { showLiveCamera = false }, modifier = Modifier.align(Alignment.TopStart)) {
                Text("✕ Kapat", color = Color.White)
            }
            Text("Fişin tarihini ve tüm ürünleri kadraja al",
                color = Color.White, modifier = Modifier.align(Alignment.TopCenter).padding(top = 65.dp))
        }
    } else Column(Modifier.fillMaxSize().background(scanCream).padding(horizontal = 16.dp)) {
        TextButton(onClick = requestExit) { Text("‹ Buzdolabıma dön", color = scanOrange) }
        Text("Fiş Tara",
            fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, color = scanInk)
        Text("Fişin tamamını çek veya galeriden seç. Yalnızca katalogdaki gıdaları kontrol edip ekle.",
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
        if (scannedText.isNotBlank()) {
            Text("${rows.size} satır • ${rows.count { it.selected }} seçili",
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
            OutlinedTextField(receiptPurchase, { receiptPurchase = it; assumedDate = false }, enabled = !saving,
                label = { Text("Fiş tarihi · GG.AA.YYYY") }, modifier = Modifier.fillMaxWidth())
            if (assumedDate) Text("Fiş tarihi okunamadı, bugün seçildi.", color = scanOrange)
            else if (!validCalendarDate(receiptPurchase)) Text("Alış tarihini fişten kontrol edip gir.", color = scanOrange)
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
                        if (row.amount.isBlank()) Text("Fişte miktar bulunamadı. Stoka eklenmeyecek.",
                            fontSize = 12.sp, color = Color(0xFF916332))
                        if (row.name != row.original && canSelect) {
                            Text("Stoka eklediğinde bu adı hatırlayacağım.", fontSize = 12.sp)
                        } else if (row.learned) {
                            Text("Önceki fişinden hatırladım", color = Color(0xFF397F4B), fontSize = 12.sp)
                        }
                        Row {
                            Checkbox(row.selected && canSelect, enabled = canSelect && parsePositivePantryQuantity(row.amount) != null, onCheckedChange = { v ->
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
                                rows = rows.map { if (it.id == row.id) it.copy(amount = v,
                                    selected = canSelect && parsePositivePantryQuantity(v) != null) else it }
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
                    }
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
                it.location in storageLocations &&
                validCalendarDate(receiptPurchase)
        }
        fun saveRows(exitAfterSave: Boolean) {
            if (saving || !allValid) return
            saving = true
            error = ""
            val purchase = receiptPurchase
            scope.launch {
                try {
                    val saved = db.withTransaction {
                        chosen.count { row ->
                        val amountValue = row.amount.replace(",", ".").toDouble()
                        com.smartpantry.chef.data.PantryRepository(db).add(
                            Ingredient(name = row.name.trim(), initialQuantity = amountValue,
                                remainingQuantity = amountValue, unit = row.unit,
                                expirationDate = "", storageLocation = row.location, purchaseDate = purchase),
                            "receipt:$receiptOperation:${row.id}"
                        )
                        }
                    }
                    val editor = aliases.edit()
                    chosen.filter { it.name != it.original && it.key.isNotBlank() }.forEach { row ->
                        editor.putString(row.key, IngredientCategoryClassifier.catalogName(row.name))
                    }
                    editor.apply()
                    savedCount += saved
                    duplicateCount += chosen.size - saved
                    success = listOfNotNull(
                        if (savedCount > 0) "$savedCount satır stoka eklendi." else null,
                        if (duplicateCount > 0) "$duplicateCount satır zaten kayıtlıydı." else null
                    ).joinToString(" ")
                    rows = rows.filterNot { it.id in chosen.map { row -> row.id } }
                    if (exitAfterSave) {
                        android.widget.Toast.makeText(context, success, android.widget.Toast.LENGTH_LONG).show()
                        onExit()
                    }
                } catch (e: Exception) {
                    cancelExit()
                    error = "Kayıt hatası: ${e.localizedMessage}"
                }
                saving = false
            }
        }
        if (exitRequested && hasReceipt && !isReading && !saving) {
            val remaining = rows.size - chosen.size
            AlertDialog(
                onDismissRequest = cancelExit,
                title = { Text(if (rows.isEmpty()) "Kayıt durumu" else "Fişten çıkılsın mı?") },
                text = {
                    Text(buildString {
                        append(success.ifBlank { "Bu taramada stoka ürün eklenmedi." })
                        if (chosen.isNotEmpty()) append("\n${chosen.size} seçili satır henüz kaydedilmedi.")
                        if (remaining > 0) append("\n$remaining seçilmemiş satır stoka eklenmeyecek.")
                        if (unknown.isNotEmpty()) append("\nTanınmayan satırlar stoka eklenmedi.")
                        if (chosen.isNotEmpty() && !allValid) append("\nKaydetmek için tarih ve miktarları kontrol et.")
                    })
                },
                confirmButton = {
                    if (allValid) Button(onClick = { saveRows(true) }) { Text("Seçilenleri kaydet ve çık") }
                    else TextButton(onClick = onExit) { Text(if (rows.isEmpty()) "Çık" else "Kaydetmeden çık") }
                },
                dismissButton = {
                    Column {
                        if (allValid) TextButton(onClick = onExit) { Text("Kaydetmeden çık") }
                        TextButton(onClick = cancelExit) { Text("Fişe dön") }
                    }
                }
            )
        }
        if (saving) Text("Stoka kaydediliyor…", color = scanInk)
        Button(onClick = { saveRows(false) }, enabled = !saving && allValid, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = scanOrange)) {
            Text("Onaylanan ürünleri stoka ekle")
        }
        Spacer(Modifier.height(12.dp))
    }
}
