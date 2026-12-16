package com.smartpantry.chef.ui.screens

import android.app.DatePickerDialog
import android.widget.Toast

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Ingredient
import com.smartpantry.chef.data.ShoppingItem
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@Composable
private fun shoppingPressScale(source: MutableInteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "shoppingPress")
    return scale
}

@Composable
fun ShoppingListScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val backPress = remember { MutableInteractionSource() }
    val backScale = shoppingPressScale(backPress)
    val clearPress = remember { MutableInteractionSource() }
    val clearScale = shoppingPressScale(clearPress)
    val scope = rememberCoroutineScope()

    val database = remember {
        AppDatabase.getDatabase(context)
    }

    val shoppingItemDao = database.shoppingItemDao()
    val ingredientDao = database.ingredientDao()

    var shoppingItems by remember {
        mutableStateOf<List<ShoppingItem>>(emptyList())
    }

    var adding by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var addName by remember { mutableStateOf("") }
    var addAmount by remember { mutableStateOf("1") }
    var addUnit by remember { mutableStateOf("Adet") }
    var refreshList by remember {
        mutableIntStateOf(0)
    }

    var showClearDialog by remember {
        mutableStateOf(false)
    }

    var itemToAddToPantry by remember {
        mutableStateOf<ShoppingItem?>(null)
    }

    LaunchedEffect(refreshList) {
        shoppingItems = shoppingItemDao.getAllShoppingItems()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFFF8F2))
            .padding(20.dp)
    ) {

        Button(
            onClick = onBack,
            interactionSource = backPress,
            modifier = Modifier.graphicsLayer { scaleX = backScale; scaleY = backScale },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF712B)),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text("← Buzdolabına Dön")
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "🛒 Alışveriş Listem",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF493028)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Eksik malzemelerini burada takip edebilirsin.",
            fontSize = 15.sp,
            color = Color.Gray
        )

        Spacer(modifier = Modifier.height(20.dp))

        TextButton(onClick = { showAdd = true }) { Text("+ Ürün ekle") }
        if (shoppingItems.isEmpty()) {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        text = "🛒 Listen şu anda boş.",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Bir tarifte eksik malzeme olduğunda " +
                                "\"Alışveriş Listeme Ekle\" butonunu kullanabilirsin.",
                        color = Color.Gray
                    )
                }
            }

        } else {

            val remainingCount =
                shoppingItems.count { !it.isPurchased }

            Text(
                text = "Alınacak $remainingCount ürün var",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFE66A26)
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                items(
                    items = shoppingItems.sortedWith(compareBy<ShoppingItem> { it.isPurchased }.thenBy { com.smartpantry.chef.data.IngredientCategoryClassifier.classify(it.name).mainCategory.order }.thenBy { it.name }),
                    key = { it.id }
                ) { item ->

                    ShoppingItemCard(
                        item = item,

                        onPurchasedChange = { checked ->
                            scope.launch {
                                shoppingItemDao.updateShoppingItem(
                                    item.copy(
                                        isPurchased = checked
                                    )
                                )

                                refreshList++
                            }
                        },

                        onAddToPantry = {
                            itemToAddToPantry = item
                        },

                        onDelete = {
                            scope.launch {
                                shoppingItemDao.deleteShoppingItem(item)
                                refreshList++
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    showClearDialog = true
                },
                interactionSource = clearPress,
                modifier = Modifier.fillMaxWidth().graphicsLayer { scaleX = clearScale; scaleY = clearScale },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFB3261E)
                )
            ) {
                Text(
                    text = "🗑️ Listeyi Temizle",
                    color = Color.White
                )
            }
        }
    }

    if (showAdd) AlertDialog(onDismissRequest = { showAdd = false }, title = { Text("Alışverişe ürün ekle") }, text = {
        Column {
            OutlinedTextField(addName, { addName = it }, label = { Text("Ürün adı") })
            OutlinedTextField(addAmount, { addAmount = it }, label = { Text("Miktar") })
            OutlinedTextField(addUnit, { addUnit = it }, label = { Text("Birim") })
        }
    }, confirmButton = { TextButton(enabled = !adding && addName.isNotBlank() && addUnit.isNotBlank() && parsePositivePantryQuantity(addAmount) != null, onClick = {
        val quantity = parsePositivePantryQuantity(addAmount)
        if (quantity != null && !adding) {
            val name = addName; val unit = addUnit
            adding = true
            scope.launch {
                try {
                    com.smartpantry.chef.data.PantryRepository(database).addShopping(name, quantity, unit)
                    showAdd = false; addName = ""; refreshList++
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { Toast.makeText(context, "Kaydedilemedi. Tekrar dene.", Toast.LENGTH_LONG).show() }
                finally { adding = false }
            }
        }
    }) { Text("Ekle") } }, dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Vazgeç") } })
    itemToAddToPantry?.let { item ->
        AddShoppingItemToPantryDialog(
            item = item,
            onDismiss = {
                itemToAddToPantry = null
            },
            onConfirm = { expirationDate, location, quantity, unit ->
                scope.launch {
                    try { com.smartpantry.chef.data.PantryRepository(database).transfer(item, expirationDate, location, quantity, unit) }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) {
                        itemToAddToPantry = null
                        Toast.makeText(context, "Aktarılamadı. Ürün listede korunuyor; tekrar deneyebilirsin.", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    val merged = false
                    itemToAddToPantry = null
                    refreshList++

                    Toast.makeText(
                        context,
                        if (merged) {
                            "${item.name} mevcut stokla birleştirildi 🧊➕✅"
                        } else {
                            "${item.name} buzdolabına eklendi 🧊✅"
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    if (showClearDialog) {

        AlertDialog(
            onDismissRequest = {
                showClearDialog = false
            },

            title = {
                Text("Alışveriş Listesini Temizle")
            },

            text = {
                Text(
                    "Listedeki tüm ürünleri silmek istediğine emin misin?"
                )
            },

            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            shoppingItemDao.deleteAllShoppingItems()
                            showClearDialog = false
                            refreshList++
                        }
                    }
                ) {
                    Text(
                        text = "Evet, Temizle",
                        color = Color(0xFFB3261E)
                    )
                }
            },

            dismissButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                    }
                ) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun ShoppingItemCard(
    item: ShoppingItem,
    onPurchasedChange: (Boolean) -> Unit,
    onAddToPantry: () -> Unit,
    onDelete: () -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor =
                if (item.isPurchased) {
                    Color(0xFFFFE8D4)
                } else {
                    Color.White
                }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(14.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth()
            ) {

                Checkbox(
                    checked = item.isPurchased,
                    onCheckedChange = onPurchasedChange,
                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFFEF712B))
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                ) {

                    Text(
                        text = item.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF493028)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text =
                            "${formatShoppingQuantity(item.quantity)} ${item.unit}",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )

                    if (item.isPurchased) {

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "✅ Alındı",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFDD6826)
                        )
                    }
                }

                TextButton(
                    onClick = onDelete
                ) {
                    Text(
                        text = "Sil",
                        color = Color(0xFFB3261E)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onAddToPantry,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("🧊 Buzdolabına Ekle")
            }
        }
    }
}

@Composable
private fun AddShoppingItemToPantryDialog(
    item: ShoppingItem,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double, String) -> Unit
) {
    val context = LocalContext.current

    var location by remember(item.id) { mutableStateOf("Buzdolabı") }
    var actualAmount by remember(item.id) { mutableStateOf(item.quantity.toString()) }
    var actualUnit by remember(item.id) { mutableStateOf(item.unit) }
    var submitted by remember(item.id) { mutableStateOf(false) }
    var expirationDate by remember(item.id) {
        mutableStateOf("")
    }

    val calendar = Calendar.getInstance()

    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            expirationDate = "%02d.%02d.%04d".format(
                dayOfMonth,
                month + 1,
                year
            )
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("🧊 Buzdolabına Ekle")
        },
        text = {
            Column {
                Text(
                    text = item.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(actualAmount, { actualAmount = it }, label = { Text("Alınan miktar") })
                OutlinedTextField(actualUnit, { actualUnit = it }, label = { Text("Birim") })
                OutlinedTextField(location, { location = it }, label = { Text("Saklama konumu") })
                Text(
                    text = "Miktar: ${formatShoppingQuantity(item.quantity)} ${item.unit}",
                    color = Color.Gray
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = if (expirationDate.isBlank()) {
                        "Son kullanma tarihi seçilmedi."
                    } else {
                        "📅 Son kullanma tarihi: $expirationDate"
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { datePickerDialog.show() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("📅 Son Kullanma Tarihi Seç")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val quantity = parsePositivePantryQuantity(actualAmount)
                    if (!submitted && quantity != null && location.isNotBlank() && actualUnit.isNotBlank()) {
                        submitted = true
                        onConfirm(expirationDate, location, quantity, actualUnit)
                    }

                }
            ) {
                Text("Buzdolabına Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        }
    )
}

private fun formatShoppingQuantity(
    quantity: Double
): String {

    return if (quantity % 1.0 == 0.0) {
        quantity.toInt().toString()
    } else {
        String.format("%.2f", quantity)
            .trimEnd('0')
            .trimEnd(',')
            .trimEnd('.')
    }
}