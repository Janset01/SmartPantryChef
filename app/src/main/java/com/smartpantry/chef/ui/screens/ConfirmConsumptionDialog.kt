package com.smartpantry.chef.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartpantry.chef.data.*
import kotlinx.coroutines.launch
import com.smartpantry.chef.ui.screens.pantry.stockAmount

@Composable
fun ConfirmConsumptionDialog(db: AppDatabase, title: String, required: List<RecipeIngredient>, operationId: String, onDismiss: () -> Unit, onSuccess: () -> Unit) {
    val scope = rememberCoroutineScope()
    var requirements by remember { mutableStateOf(required) }
    var choices by remember { mutableStateOf<List<Ingredient>>(emptyList()) }
    var amounts by remember { mutableStateOf(required.map { it.quantity.toString() }) }
    LaunchedEffect(Unit) {
        choices = db.ingredientDao().getAllIngredients().filter { it.isUsableForCooking() }
            .sortedWith(consumptionOrder).distinctBy { it.name to it.unit }
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { Text("Yaptım • $title") }, text = {
        Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
            Text("Gerçekte kullandığın miktarları kontrol et. Onaydan sonra stoktan düşülür.")
            if (required.isEmpty()) {
                Text("Bu yemek bir tarife bağlı değil. Kullandığın stokları seçip miktarlarını gir.")
                choices.filter { stock -> requirements.none { it.name == stock.name && it.unit == stock.unit } }.forEach { stock ->
                    TextButton(onClick = {
                        requirements = requirements + RecipeIngredient(recipeId = 0, name = stock.name, quantity = 1.0, unit = stock.unit)
                        amounts = amounts + "1"
                    }) { Text("+ "+stock.name+" ("+stock.unit+")") }
                }
            }
            requirements.forEachIndexed { index, item ->
                OutlinedTextField(amounts[index], { value -> amounts = amounts.toMutableList().also { it[index] = value } }, label = { Text("${item.name} (${item.unit})") }, singleLine = true)
                val measure = householdUnit(item.unit)
                val quantity = parsePositivePantryQuantity(amounts[index])
                if (measure != null && quantity != null) {
                    val stock = choices.firstOrNull {
                        pantryIngredientNamesMatch(it.name, item.name) && recipeStockFactor(item.name, measure, it.unit) != null
                    }
                    val liquid = stock != null && pantryConvertQuantity(1.0, stock.unit, "Mililitre") != null
                    val grams = householdAmount(item.name, measure, "Gram")
                    val ml = householdMl.getValue(measure) * quantity
                    val weight = grams?.times(quantity)
                    val preview = if (!liquid && weight != null && weight.isFinite()) "≈ ${stockAmount(weight)} g"
                        else if (ml.isFinite()) "${stockAmount(ml)} ml" else null
                    if (preview != null) Text("Ölçü karşılığı $preview", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = {
        TextButton(enabled = !busy && requirements.isNotEmpty(), onClick = {
            val parsed = amounts.map { it.replace(',', '.').toDoubleOrNull() }
            if (parsed.any { it == null || !it.isFinite() || it < 0 } || parsed.all { it == 0.0 }) error = "Geçerli kullanım miktarlarını gir."
            else {
                busy = true
                scope.launch {
                    try {
                        if (PantryRepository(db).consume(requirements.mapIndexed { i, item -> item.copy(quantity = parsed[i]!!) }, operationId, title)) onSuccess()
                        else error = "Stok yetersiz veya ürünün tarihi geçmiş. Miktarı ve ölçü birimini kontrol et."
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { error = "Kaydedilemedi. Tekrar deneyebilirsin." }
                    finally { busy = false }
                }
            }
        }) { Text(if (busy) "Kaydediliyor…" else "Onayla ve stoktan düş") }
    }, dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Vazgeç") } })
}
