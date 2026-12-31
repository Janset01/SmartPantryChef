package com.smartpantry.chef.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.smartpantry.chef.data.ProductStock
import com.smartpantry.chef.ui.screens.pantry.stockAmount
import kotlin.math.abs

private val measures = listOf("Adet", "Gram", "Kilogram", "Mililitre", "Litre", "Paket") + householdMl.keys

@Composable
internal fun StockAmountDialog(
    stock: ProductStock, discard: Boolean, busy: Boolean,
    onDismiss: () -> Unit, moveTo: String? = null, onConfirm: (Double, Boolean) -> Unit
) {
    val limit = if (discard) stock.total else stock.available
    var unit by rememberSaveable { mutableStateOf(stock.unit) }
    var input by rememberSaveable { mutableStateOf("") }
    var factor by rememberSaveable { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var replace by rememberSaveable { mutableStateOf(false) }
    val base = when {
        pantryConvertQuantity(1.0, stock.unit, "Gram") != null -> "Gram"
        pantryConvertQuantity(1.0, stock.unit, "Mililitre") != null -> "Mililitre"
        else -> stock.unit
    }
    val automatic = pantryConvertQuantity(1.0, unit, stock.unit)
    val suggested = householdAmount(stock.first.name, unit, base)
    var custom by rememberSaveable { mutableStateOf(false) }
    val equivalent = if (custom || suggested == null) parsePositivePantryQuantity(factor) else suggested
    val ratio = automatic ?: equivalent?.let { pantryConvertQuantity(it, base, stock.unit) }
    val amount = parsePositivePantryQuantity(input)?.let { value ->
        ratio?.let { value * it }
    }?.takeIf { it.isFinite() && it > 0 }
    val excess = amount != null && amount > limit + 1e-9
    val valid = amount != null && !excess
    val deduction = if (amount == null || excess) 0.0 else if (abs(limit - amount) <= 1e-9) limit else amount
    val remaining = limit - deduction
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(when (moveTo) {
            "Dondurucu" -> "Dondurucuya taşı"
            "Buzdolabı" -> "Çözdürmeye aldım"
            else -> if (discard) "Çöpe attım" else "Kullandım"
        }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${stock.first.name} · ${stock.first.storageLocation}", fontWeight = FontWeight.Bold)
                val label = if (discard) "Tarihi geçen" else "Kullanılabilir"
                Text("$label · ${stockAmount(limit)} ${stock.unit}")
                if (!discard) {
                    val first = stock.usable.first()
                    Text(if (first.expirationDate.isBlank()) "Önce en eski alıştan düşülür."
                        else "Önce ${first.dateType} ${first.expirationDate} tarihli alımdan düşülür.")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(input, { input = it }, Modifier.weight(1f), enabled = !busy,
                        label = { Text("Miktar") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Box(Modifier.weight(1f)) {
                        TextButton(enabled = !busy, onClick = { expanded = true }) { Text("$unit ▾") }
                        DropdownMenu(expanded, { expanded = false }) {
                            (measures + stock.unit).distinct().forEach { choice ->
                                DropdownMenuItem(text = { Text(choice) }, onClick = {
                                    if (choice != unit) {
                                        input = parsePositivePantryQuantity(input)?.let {
                                            pantryConvertQuantity(it, unit, choice)?.let(::stockAmount)
                                        }.orEmpty()
                                        unit = choice
                                        custom = false
                                        factor = ""
                                    }
                                    expanded = false
                                })
                            }
                        }
                    }
                }
                if (suggested != null && automatic == null) {
                    val sign = if (base == "Gram") "≈" else "="
                    Text("1 $unit (${householdMl[unit]} ml) $sign ${stockAmount(suggested)} $base")
                    TextButton(onClick = {
                        custom = !custom
                        factor = stockAmount(suggested)
                    }, enabled = !busy) { Text(if (custom) "Otomatik ölçüye dön" else "Ölçüyü değiştir") }
                }
                if (automatic == null && (suggested == null || custom)) {
                    Text("1 $unit bu ürün için kaç $base?")
                    OutlinedTextField(factor, { factor = it }, enabled = !busy, singleLine = true,
                        label = { Text("Ölçü karşılığı ($base)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                TextButton(enabled = !busy, onClick = {
                    custom = false
                    unit = stock.unit
                    factor = ""
                    input = stockAmount(limit)
                }) { Text("Tüm miktarı seç") }
                if (excess) Text("Stokta bu kadar yok.", color = MaterialTheme.colorScheme.error)
                if (input.isNotBlank() && parsePositivePantryQuantity(input) == null)
                    Text("Sıfırdan büyük bir miktar gir.", color = MaterialTheme.colorScheme.error)
                val result = if (discard) "Kalan tarihi geçmiş stok" else "Kalan kullanılabilir stok"
                if (moveTo != null) {
                    Text("Alış tarihi ve ambalaj tarihi korunur.")
                    if (valid) Text("$moveTo → ${stockAmount(deduction)} ${stock.unit}")
                } else if (valid && suggested != null) Text("Düşülecek · ${stockAmount(deduction)} ${stock.unit}")
                Text("$result · ${stockAmount(remaining)} ${stock.unit}", fontWeight = FontWeight.Bold)
                if (discard) {
                    Row(Modifier.clickable(enabled = !busy) { replace = !replace }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(replace, null, Modifier.padding(10.dp))
                        Text("Alışveriş listesine de ekle")
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = valid && !busy, onClick = { if (valid) onConfirm(deduction, replace) }) {
                Text(if (moveTo != null) "Taşı" else if (discard) "Onayla" else "Stoktan düş")
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("İptal") } }
    )
}
