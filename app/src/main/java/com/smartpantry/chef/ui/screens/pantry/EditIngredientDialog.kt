package com.smartpantry.chef.ui.screens.pantry

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.smartpantry.chef.data.Ingredient
import com.smartpantry.chef.data.IngredientCategoryClassifier
import com.smartpantry.chef.data.PantryMainCategory
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditIngredientDialog(
    ingredient: Ingredient,
    onDismiss: () -> Unit,
    onSave: (Ingredient) -> Unit
) {
    var location by remember(ingredient.id) { mutableStateOf(ingredient.storageLocation) }
    var purchase by remember(ingredient.id) { mutableStateOf(ingredient.purchaseDate) }
    var dateKind by remember(ingredient.id) { mutableStateOf(ingredient.dateType) }
    var name by remember(ingredient.id) {
        mutableStateOf(ingredient.name)
    }

    var remainingQuantity by remember(ingredient.id) {
        mutableStateOf(
            formatIngredientQuantity(
                ingredient.remainingQuantity
            )
        )
    }

    var quantityError by remember(ingredient.id) {
        mutableStateOf<String?>(null)
    }

    var nameError by remember(ingredient.id) {
        mutableStateOf<String?>(null)
    }

    var dateError by remember(ingredient.id) {
        mutableStateOf<String?>(null)
    }

    var selectedUnit by remember(ingredient.id) {
        mutableStateOf(ingredient.unit)
    }

    var expirationDate by remember(ingredient.id) {
        mutableStateOf(ingredient.expirationDate)
    }

    var unitExpanded by remember {
        mutableStateOf(false)
    }

    var mainCategoryExpanded by remember {
        mutableStateOf(false)
    }

    var subCategoryExpanded by remember {
        mutableStateOf(false)
    }

    var manualCategoryEnabled by remember(ingredient.id) {
        mutableStateOf(
            !ingredient.manualMainCategory.isNullOrBlank()
        )
    }

    val initialCategory = remember(ingredient.id) {
        IngredientCategoryClassifier.classify(ingredient)
    }

    var selectedMainCategory by remember(ingredient.id) {
        mutableStateOf(initialCategory.mainCategory)
    }

    var selectedSubCategory by remember(ingredient.id) {
        mutableStateOf(initialCategory.subCategory)
    }

    val units = listOf(
        "Adet",
        "Gram",
        "Kilogram",
        "Mililitre",
        "Litre"
    )

    val mainCategories =
        IngredientCategoryClassifier.groupedCategoryOrder()

    val subCategories =
        IngredientCategoryClassifier
            .subCategoriesFor(selectedMainCategory)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("✏️ Malzemeyi Düzenle")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(location, { location = it }, label = { Text("Saklama konumu / taşı") })
                OutlinedTextField(purchase, { purchase = it }, label = { Text("Satın alma tarihi (isteğe bağlı)") })
                TextButton(onClick = { dateKind = if (dateKind == "SKT") "TETT" else "SKT" }) { Text("Tarih türü: $dateKind") }
                OutlinedTextField(
                    value = name,
                    onValueChange = { newName ->
                        name = newName
                        nameError = null

                        if (!manualCategoryEnabled) {
                            val autoCategory =
                                IngredientCategoryClassifier
                                    .classify(newName)

                            selectedMainCategory =
                                autoCategory.mainCategory

                            selectedSubCategory =
                                autoCategory.subCategory
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Malzeme Adı")
                    },
                    isError = nameError != null,
                    supportingText = {
                        nameError?.let { message ->
                            Text(message)
                        }
                    },
                    singleLine = true
                )

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                OutlinedTextField(
                    value = remainingQuantity,
                    onValueChange = { newValue ->
                        remainingQuantity =
                            newValue.filter {
                                it.isDigit() ||
                                        it == ',' ||
                                        it == '.'
                            }

                        quantityError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Kalan Miktar")
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    isError = quantityError != null,
                    supportingText = {
                        quantityError?.let { message ->
                            Text(message)
                        }
                    },
                    singleLine = true
                )

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                ExposedDropdownMenuBox(
                    expanded = unitExpanded,
                    onExpandedChange = {
                        unitExpanded = !unitExpanded
                    }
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
                                    expanded = unitExpanded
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
                                    val currentQuantity =
                                        remainingQuantity
                                            .replace(",", ".")
                                            .toDoubleOrNull()

                                    if (currentQuantity != null) {
                                        editPantryConvertQuantity(
                                            quantity = currentQuantity,
                                            fromUnit = selectedUnit,
                                            toUnit = unit
                                        )?.let { converted ->
                                            remainingQuantity =
                                                formatIngredientQuantity(
                                                    converted
                                                )
                                        }
                                    }

                                    selectedUnit = unit
                                    quantityError = null
                                    unitExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                OutlinedTextField(
                    value = expirationDate,
                    onValueChange = {
                        expirationDate = it
                        dateError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Son Kullanma Tarihi")
                    },
                    placeholder = {
                        Text("GG.AA.YYYY")
                    },
                    isError = dateError != null,
                    supportingText = {
                        dateError?.let { message ->
                            Text(message)
                        }
                    },
                    singleLine = true
                )

                Spacer(
                    modifier = Modifier.height(18.dp)
                )

                Text(
                    text =
                        if (manualCategoryEnabled) {
                            "📌 Manuel kategori seçimi"
                        } else {
                            "✨ Otomatik kategori"
                        }
                )

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                ExposedDropdownMenuBox(
                    expanded = mainCategoryExpanded,
                    onExpandedChange = {
                        mainCategoryExpanded =
                            !mainCategoryExpanded
                    }
                ) {
                    OutlinedTextField(
                        value =
                            "${selectedMainCategory.emoji} " +
                                    selectedMainCategory.title,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        label = {
                            Text("Kategori")
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults
                                .TrailingIcon(
                                    expanded =
                                        mainCategoryExpanded
                                )
                        },
                        singleLine = true
                    )

                    ExposedDropdownMenu(
                        expanded = mainCategoryExpanded,
                        onDismissRequest = {
                            mainCategoryExpanded = false
                        }
                    ) {
                        mainCategories.forEach { category ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "${category.emoji} " +
                                                category.title
                                    )
                                },
                                onClick = {
                                    manualCategoryEnabled = true
                                    selectedMainCategory = category

                                    selectedSubCategory =
                                        IngredientCategoryClassifier
                                            .subCategoriesFor(category)
                                            .firstOrNull()
                                            ?: "Diğer"

                                    mainCategoryExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                ExposedDropdownMenuBox(
                    expanded = subCategoryExpanded,
                    onExpandedChange = {
                        subCategoryExpanded =
                            !subCategoryExpanded
                    }
                ) {
                    OutlinedTextField(
                        value = selectedSubCategory,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        label = {
                            Text("Alt Kategori")
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults
                                .TrailingIcon(
                                    expanded =
                                        subCategoryExpanded
                                )
                        },
                        singleLine = true
                    )

                    ExposedDropdownMenu(
                        expanded = subCategoryExpanded,
                        onDismissRequest = {
                            subCategoryExpanded = false
                        }
                    ) {
                        subCategories.forEach { subCategory ->
                            DropdownMenuItem(
                                text = {
                                    Text(subCategory)
                                },
                                onClick = {
                                    manualCategoryEnabled = true
                                    selectedSubCategory =
                                        subCategory

                                    subCategoryExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(6.dp)
                )

                TextButton(
                    onClick = {
                        manualCategoryEnabled = false

                        val autoCategory =
                            IngredientCategoryClassifier
                                .classify(name)

                        selectedMainCategory =
                            autoCategory.mainCategory

                        selectedSubCategory =
                            autoCategory.subCategory
                    }
                ) {
                    Text("↻ Otomatik kategoriye dön")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedQuantity =
                        remainingQuantity
                            .replace(",", ".")
                            .toDoubleOrNull()

                    if (parsedQuantity == null || !parsedQuantity.isFinite()) {
                        quantityError = "Geçerli bir miktar gir"
                        return@Button
                    }

                    if (parsedQuantity <= 0) {
                        quantityError = "Miktar 0'dan büyük olmalı"
                        return@Button
                    }

                    if (name.isBlank()) {
                        nameError = "Malzeme adı boş bırakılamaz"
                        return@Button
                    }

                    if (location.isBlank() || (purchase.isNotBlank() && !isValidPantryExpirationDate(purchase)) || (expirationDate.isNotBlank() && !isValidPantryExpirationDate(expirationDate))) {
                        dateError = "Geçerli bir tarih gir (GG.AA.YYYY)"
                        return@Button
                    }

                    val convertedInitialQuantity =
                        editPantryConvertQuantity(
                            quantity = ingredient.initialQuantity,
                            fromUnit = ingredient.unit,
                            toUnit = selectedUnit
                        ) ?: ingredient.initialQuantity

                    val newInitialQuantity =
                        maxOf(
                            parsedQuantity,
                            convertedInitialQuantity
                        )

                    val updatedIngredient =
                            ingredient.copy(
                                name = name.trim(),
                                storageLocation = location.trim(), purchaseDate = purchase, dateType = dateKind,
                                initialQuantity =
                                    newInitialQuantity,
                                remainingQuantity =
                                    parsedQuantity,
                                unit = selectedUnit,
                                expirationDate =
                                    expirationDate.trim(),
                                manualMainCategory =
                                    if (manualCategoryEnabled) {
                                        selectedMainCategory.name
                                    } else {
                                        null
                                    },
                                manualSubCategory =
                                    if (manualCategoryEnabled) {
                                        selectedSubCategory
                                    } else {
                                        null
                                    }
                            )

                    onSave(updatedIngredient)
                }
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("İptal")
            }
        }
    )
}

private fun isValidPantryExpirationDate(
    value: String
): Boolean {
    if (!Regex("""\d{2}\.\d{2}\.\d{4}""").matches(value.trim())) {
        return false
    }

    return try {
        SimpleDateFormat(
            "dd.MM.yyyy",
            Locale.getDefault()
        ).apply {
            isLenient = false
        }.parse(value.trim()) != null
    } catch (_: Exception) {
        false
    }
}

private fun editPantryConvertQuantity(
    quantity: Double,
    fromUnit: String,
    toUnit: String
): Double? {
    val from = normalizeEditPantryUnit(fromUnit)
    val to = normalizeEditPantryUnit(toUnit)

    if (from == to) {
        return quantity
    }

    val fromFamily = editPantryUnitFamily(from)
    val toFamily = editPantryUnitFamily(to)

    if (
        fromFamily == EditPantryUnitFamily.UNKNOWN ||
        fromFamily != toFamily
    ) {
        return null
    }

    val baseQuantity =
        when (from) {
            "kilogram" -> quantity * 1000.0
            "litre" -> quantity * 1000.0
            else -> quantity
        }

    return when (to) {
        "kilogram" -> baseQuantity / 1000.0
        "litre" -> baseQuantity / 1000.0
        else -> baseQuantity
    }
}

private enum class EditPantryUnitFamily {
    COUNT,
    MASS,
    VOLUME,
    UNKNOWN
}

private fun editPantryUnitFamily(
    normalizedUnit: String
): EditPantryUnitFamily {
    return when (normalizedUnit) {
        "adet" ->
            EditPantryUnitFamily.COUNT

        "gram",
        "kilogram" ->
            EditPantryUnitFamily.MASS

        "mililitre",
        "litre" ->
            EditPantryUnitFamily.VOLUME

        else ->
            EditPantryUnitFamily.UNKNOWN
    }
}

private fun normalizeEditPantryUnit(
    unit: String
): String {
    return unit
        .trim()
        .lowercase(Locale.forLanguageTag("tr-TR"))
        .replace("ı", "i")
        .replace("ş", "s")
        .replace("ğ", "g")
        .replace("ü", "u")
        .replace("ö", "o")
        .replace("ç", "c")
        .replace(Regex("[^a-z0-9]"), "")
}
