package com.smartpantry.chef.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.smartpantry.chef.data.Ingredient
import com.smartpantry.chef.data.ProductStock
import com.smartpantry.chef.data.pantryDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val purchaseFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu")

@Composable
internal fun NewPurchaseDialog(
    stock: ProductStock,
    onDismiss: () -> Unit,
    onSave: suspend (Ingredient, String) -> Unit
) {
    val template = stock.batches.maxBy { it.id }
    val scope = rememberCoroutineScope()
    val operationId = rememberSaveable { UUID.randomUUID().toString() }
    var purchase by rememberSaveable { mutableStateOf(LocalDate.now().format(purchaseFormat)) }
    var expiry by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Yeni alış ekle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${template.name} · ${template.storageLocation}", style = MaterialTheme.typography.titleMedium)
                PurchaseDateField("Alış tarihi", purchase, !saving) { purchase = it }
                PurchaseDateField(if (template.dateType == "TETT") "Tavsiye edilen tüketim tarihi" else "Son kullanma tarihi",
                    expiry, !saving) { expiry = it }
                OutlinedTextField(quantity, { quantity = it }, label = { Text("Miktar") },
                    suffix = { Text(stock.unit) }, singleLine = true, enabled = !saving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("İptal") } },
        confirmButton = {
            Button(enabled = !saving, onClick = {
                if (saving) return@Button
                val bought = pantryDate(purchase)
                val expires = pantryDate(expiry)
                val amount = parsePositivePantryQuantity(quantity)
                error = when {
                    bought == null || bought.isAfter(LocalDate.now()) -> "Geçerli bir alış tarihi gir."
                    expiry.isNotBlank() && expires == null -> "Tarihi GG.AA.YYYY biçiminde gir."
                    expires != null && expires < bought -> "Ürün tarihi alıştan önce olamaz."
                    amount == null -> "Sıfırdan büyük bir miktar gir."
                    else -> null
                }
                if (error != null || amount == null) return@Button
                saving = true
                scope.launch {
                    try {
                        onSave(template.copy(id = 0, frozenOn = null, thawStartedOn = null, purchaseDate = purchase, expirationDate = expiry.trim(),
                            initialQuantity = amount, remainingQuantity = amount, unit = stock.unit), operationId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        error = "Alış kaydedilemedi. Tekrar dene."
                    } finally {
                        saving = false
                    }
                }
            }) { Text("Kaydet") }
        }
    )
}

@Composable
private fun PurchaseDateField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    val context = LocalContext.current
    OutlinedTextField(value, onChange, label = { Text(label) }, placeholder = { Text("GG.AA.YYYY") },
        singleLine = true, enabled = enabled, trailingIcon = {
            IconButton(enabled = enabled, onClick = {
                val date = pantryDate(value) ?: LocalDate.now()
                DatePickerDialog(context, { _, year, month, day ->
                    onChange(LocalDate.of(year, month + 1, day).format(purchaseFormat))
                }, date.year, date.monthValue - 1, date.dayOfMonth).show()
            }) { Icon(Icons.Outlined.DateRange, "$label için takvimi aç") }
        })
}
