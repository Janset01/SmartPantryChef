package com.smartpantry.chef.ui.screens.pantry

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import com.smartpantry.chef.data.ProductStock
import com.smartpantry.chef.data.groupStock
import com.smartpantry.chef.data.pantryDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartpantry.chef.data.Ingredient
import com.smartpantry.chef.data.IngredientCategoryClassifier
import com.smartpantry.chef.data.PantryMainCategory

private enum class PantryTableFilter {
    ALL,
    LOW_STOCK,
    EXPIRING
}

private data class PantryTableItem(
    val ingredient: Ingredient,
    val mainCategory: PantryMainCategory,
    val subCategory: String,
    val stockPercent: Int,
    val daysLeft: Long?
)

@Composable
fun PantryInventoryTable(
    ingredients: List<Ingredient>,
    allBatches: List<Ingredient> = ingredients,
    location: String,
    showEmptyCategories: Boolean,
    onAddCategory: (PantryMainCategory) -> Unit,
    onNewPurchase: (ProductStock) -> Unit,
    onUseClick: (ProductStock) -> Unit,
    onEditClick: (Ingredient) -> Unit,
    onDeleteClick: (Ingredient) -> Unit
) {

    var searchText by remember {
        mutableStateOf("")
    }

    var selectedFilter by remember {
        mutableStateOf(PantryTableFilter.ALL)
    }

    val expandedCategories =
        remember {
            mutableStateMapOf<PantryMainCategory, Boolean>()
        }

    val showAllItemsByCategory =
        remember {
            mutableStateMapOf<PantryMainCategory, Boolean>()
        }

    val classifiedItems =
        remember(ingredients) {
            ingredients.map { ingredient ->

                val category =
                    IngredientCategoryClassifier
                        .classify(
                            ingredient
                        )

                PantryTableItem(
                    ingredient = ingredient,
                    mainCategory = category.mainCategory,
                    subCategory = category.subCategory,
                    stockPercent = stockPercent(ingredient),
                    daysLeft = expirationDaysLeft(
                        ingredient.expirationDate
                    )
                )
            }
        }

    val filteredItems =
        remember(
            classifiedItems,
            searchText,
            selectedFilter
        ) {
            classifiedItems.filter { item ->

            val matchesSearch =
                searchText.isBlank() ||
                        item.ingredient.name
                            .contains(
                                searchText,
                                ignoreCase = true
                            ) ||
                        item.subCategory
                            .contains(
                                searchText,
                                ignoreCase = true
                            ) ||
                        item.mainCategory.title
                            .contains(
                                searchText,
                                ignoreCase = true
                            )

            val matchesFilter =
                when (selectedFilter) {

                    PantryTableFilter.ALL ->
                        true

                    PantryTableFilter.LOW_STOCK ->
                        item.stockPercent <= 35

                    PantryTableFilter.EXPIRING ->
                        item.daysLeft != null &&
                                item.daysLeft in 0L..5L
                }

            matchesSearch &&
                    matchesFilter
            }
        }

    // Filters select products. Keep all purchases in the selected product's total and consumption order.
    val groupedItems = remember(filteredItems, allBatches) {
        val matches = filteredItems.map { it.ingredient.id }.toSet()
        allBatches.groupBy { IngredientCategoryClassifier.classify(it).mainCategory }
            .mapValues { (_, entries) -> groupStock(entries).filter { stock -> stock.batches.any { it.id in matches } } }
            .filterValues { it.isNotEmpty() }
    }

    val lowStockCount =
        remember(classifiedItems) {
            classifiedItems.count {
                it.stockPercent <= 35
            }
        }

    val expiringCount =
        remember(classifiedItems) {
            classifiedItems.count {
                it.daysLeft != null &&
                        it.daysLeft in 0L..5L
            }
        }

    Column(
        modifier =
            Modifier.fillMaxWidth().animateContentSize()
    ) {

        // -------------------------------------------------------------
        // ÖZET
        // -------------------------------------------------------------

        Card(
            modifier =
                Modifier.fillMaxWidth(),
            shape =
                RoundedCornerShape(18.dp),
            colors =
                CardDefaults.cardColors(
                    containerColor =
                        Color(0xFFFFE9D9)
                )
        ) {

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                horizontalArrangement =
                    Arrangement.SpaceBetween
            ) {

                PantrySummaryValue(
                    title = "Kayıt",
                    value = "${ingredients.size}",
                    emoji = "📦"
                )

                PantrySummaryValue(
                    title = "Stok Az",
                    value = "$lowStockCount",
                    emoji = "⚠️"
                )

                PantrySummaryValue(
                    title = "SKT Yakın",
                    value = "$expiringCount",
                    emoji = "⏰"
                )
            }
        }

        Spacer(
            modifier =
                Modifier.height(12.dp)
        )

        // -------------------------------------------------------------
        // ARAMA
        // -------------------------------------------------------------

        OutlinedTextField(
            value = searchText,
            onValueChange = {
                searchText = it
            },
            modifier =
                Modifier.fillMaxWidth(),
            label = {
                Text(
                    "🔎 Malzeme ara"
                )
            },
            placeholder = {
                Text(
                    "Örn. sarımsak, süt, kahve..."
                )
            },
            singleLine = true
        )

        Spacer(
            modifier =
                Modifier.height(10.dp)
        )

        // -------------------------------------------------------------
        // HIZLI FİLTRELER
        // -------------------------------------------------------------

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(
                        rememberScrollState()
                    ),
            horizontalArrangement =
                Arrangement.spacedBy(8.dp)
        ) {

            FilterChip(
                selected =
                    selectedFilter ==
                            PantryTableFilter.ALL,
                onClick = {
                    selectedFilter =
                        PantryTableFilter.ALL
                },
                label = {
                    Text("Tümü")
                }
            )

            FilterChip(
                selected =
                    selectedFilter ==
                            PantryTableFilter.LOW_STOCK,
                onClick = {
                    selectedFilter =
                        PantryTableFilter.LOW_STOCK
                },
                label = {
                    Text("⚠️ Stok Az")
                }
            )

            FilterChip(
                selected =
                    selectedFilter ==
                            PantryTableFilter.EXPIRING,
                onClick = {
                    selectedFilter =
                        PantryTableFilter.EXPIRING
                },
                label = {
                    Text("⏰ SKT Yakın")
                }
            )
        }

        Row(
            modifier =
                Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.End
        ) {
            TextButton(
                onClick = {
                    groupedItems.keys.forEach {
                            category ->
                        expandedCategories[
                            category
                        ] = true
                    }
                }
            ) {
                Text("Tümünü Aç")
            }

            TextButton(
                onClick = {
                    groupedItems.keys.forEach {
                            category ->
                        expandedCategories[
                            category
                        ] = false
                        showAllItemsByCategory[
                            category
                        ] = false
                    }
                }
            ) {
                Text("Tümünü Kapat")
            }
        }

        Spacer(
            modifier =
                Modifier.height(8.dp)
        )

        val browsing = showEmptyCategories && selectedFilter == PantryTableFilter.ALL && searchText.isBlank()
        if (!browsing && filteredItems.isEmpty()) {

            Card(
                modifier =
                    Modifier.fillMaxWidth(),
                shape =
                    RoundedCornerShape(18.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor =
                            Color.White
                    )
            ) {

                Text(
                    text = "Bu arama/filtre için ürün bulunamadı.",
                    modifier =
                        Modifier.padding(18.dp),
                    color =
                        Color(0xFF796459)
                )
            }

            return@Column
        }

        // -------------------------------------------------------------
        // KATEGORİLER
        // -------------------------------------------------------------

        stockCategories(location, groupedItems.keys, browsing).forEach { category ->
            val categoryItems = groupedItems[category].orEmpty()
            val autoExpand = searchText.isNotBlank() || selectedFilter != PantryTableFilter.ALL
            val expanded = expandedCategories[category] ?: autoExpand
            val showAllItems = showAllItemsByCategory[category] ?: false

            PantryCategoryTable(
                category = category,
                products = categoryItems,
                expanded = expanded && categoryItems.isNotEmpty(),
                showAllItems = showAllItems,
                onToggleExpanded = {
                    if (categoryItems.isEmpty()) {
                        onAddCategory(category)
                    } else {
                        expandedCategories[category] = !expanded
                        if (expanded) showAllItemsByCategory[category] = false
                    }
                },
                onToggleShowAll = { showAllItemsByCategory[category] = !showAllItems },
                onNewPurchase = onNewPurchase,
                onUseClick = onUseClick,
                onEditClick = onEditClick,
                onDeleteClick = onDeleteClick
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PantrySummaryValue(
    title: String,
    value: String,
    emoji: String
) {

    Column(
        horizontalAlignment =
            Alignment.CenterHorizontally
    ) {

        Text(
            text = "$emoji $value",
            fontSize = 18.sp,
            fontWeight =
                FontWeight.Bold,
            color =
                Color(0xFF38231B)
        )

        Spacer(
            modifier =
                Modifier.height(2.dp)
        )

        Text(
            text = title,
            fontSize = 12.sp,
            color =
                Color(0xFF8A7568)
        )
    }
}

@Composable
private fun PantryCategoryTable(
    category: PantryMainCategory,
    products: List<ProductStock>,
    expanded: Boolean,
    showAllItems: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleShowAll: () -> Unit,
    onNewPurchase: (ProductStock) -> Unit,
    onUseClick: (ProductStock) -> Unit,
    onEditClick: (Ingredient) -> Unit,
    onDeleteClick: (Ingredient) -> Unit
) {

    Card(
        modifier =
            Modifier.fillMaxWidth(),
        shape =
            RoundedCornerShape(18.dp),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    Color.White
            ),
        elevation =
            CardDefaults
                .cardElevation(
                    defaultElevation =
                        2.dp
                )
    ) {

        Column(
            modifier =
                Modifier.fillMaxWidth()
        ) {

            TextButton(
                onClick =
                    onToggleExpanded,
                modifier =
                    Modifier.fillMaxWidth()
            ) {

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 6.dp,
                                vertical = 2.dp
                            ),
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Text(
                        text =
                            "${category.emoji} " +
                                    category.title,
                        modifier =
                            Modifier.weight(1f),
                        fontSize = 18.sp,
                        fontWeight =
                            FontWeight.Bold,
                        color =
                            Color(0xFF38231B)
                    )

                    Text(
                        text =
                            if (products.isEmpty()) "0 ürün  + Ekle" else "${products.size} ürün  " +
                                    if (expanded) {
                                        "▲"
                                    } else {
                                        "▼"
                                    },
                        fontSize = 13.sp,
                        color =
                            Color(0xFF8A7568)
                    )
                }
            }

            if (expanded) {

                HorizontalDivider(
                    color =
                        Color(0xFFF1DED1)
                )

                val visible = if (showAllItems) products else products.take(3)
                visible.forEach { stock ->
                    ProductRow(stock, onNewPurchase, onUseClick, onEditClick, onDeleteClick)
                    HorizontalDivider(color = Color(0xFFF1DED1))
                }
                if (products.size > 3) {
                    TextButton(onClick = onToggleShowAll, modifier = Modifier.fillMaxWidth()) {
                        Text(if (showAllItems) "Daralt" else "Devamını gör (${products.size - 3})")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductRow(
    stock: ProductStock,
    onNewPurchase: (ProductStock) -> Unit,
    onUse: (ProductStock) -> Unit,
    onEdit: (Ingredient) -> Unit,
    onDelete: (Ingredient) -> Unit
) {
    val ink = Color(0xFF38231B)
    val accent = Color(0xFFAE400E)
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth().background(Color(0xFFFFEAD6), RoundedCornerShape(14.dp)).padding(14.dp)) {
            Text(stock.first.name.replaceFirstChar { it.titlecase(java.util.Locale.forLanguageTag("tr")) },
                fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 27.sp, color = ink)
            Text("${stock.first.storageLocation} · ${stock.batches.size} alış", color = Color(0xFF725D51), fontSize = 14.sp)
            Text("Toplam ${stockAmount(stock.total)} ${stock.unit}", Modifier.padding(top = 6.dp),
                fontSize = 17.sp, fontWeight = FontWeight.Bold, color = accent)
            if (stock.available < stock.total) {
                Text("Kullanılabilir ${stockAmount(stock.available)} ${stock.unit}", color = ink)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onUse(stock) }, enabled = stock.available > 0, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(6.dp, 12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                Text("Kullandım", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { onNewPurchase(stock) }, modifier = Modifier.weight(1.3f),
                shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(6.dp, 12.dp)) {
                Text("+ Yeni alış ekle", fontWeight = FontWeight.Bold, color = accent)
            }
        }
        stock.batches.forEach { item ->
            val days = expirationDaysLeft(item.expirationDate)
            val status = when {
                item.remainingQuantity <= 0 -> "Tükendi"
                days == null -> "Tarih belirtilmedi"
                days < 0 -> "${-days} gün geçti"
                days == 0L -> "Bugün"
                else -> "$days gün kaldı"
            }
            val tint = when {
                item.remainingQuantity <= 0 || days == null -> Color.Gray
                days <= 0 -> Color(0xFFAD241D)
                days <= 2 -> accent
                days <= 5 -> Color(0xFF856100)
                else -> Color(0xFF38651E)
            }
            Column(Modifier.fillMaxWidth().background(Color(0xFFFFFAF5), RoundedCornerShape(12.dp)).padding(12.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = tint.copy(alpha = 0.10f)) {
                    Text(status, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        color = tint, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                PurchaseDetail("Alış tarihi", item.purchaseDate.ifBlank { "Belirtilmedi" })
                PurchaseDetail(item.dateType, item.expirationDate.ifBlank { "Belirtilmedi" })
                PurchaseDetail("Kalan", "${stockAmount(item.remainingQuantity)} / ${stockAmount(item.initialQuantity)} ${item.unit}")
                LinearProgressIndicator(progress = { stockPercent(item) / 100f },
                    modifier = Modifier.fillMaxWidth().padding(top = 9.dp), color = tint, trackColor = Color(0xFFEDE4DC))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onEdit(item) }) { Text("Düzenle", color = ink) }
                    TextButton(onClick = { onDelete(item) }) { Text("Sil", color = Color(0xFFAD241D)) }
                }
            }
        }
    }
}

@Composable
private fun PurchaseDetail(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), color = Color(0xFF71594B), fontSize = 15.sp)
        Text(value, Modifier.weight(1.5f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.End, color = Color(0xFF38231B))
    }
}

internal fun stockAmount(value: Double): String =
    java.math.BigDecimal.valueOf(value).setScale(6, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString().replace('.', ',')

private fun stockPercent(item: Ingredient): Int =
    if (item.initialQuantity <= 0) 0 else (100 * item.remainingQuantity / item.initialQuantity).toInt().coerceIn(0, 100)

private fun expirationDaysLeft(value: String): Long? =
    pantryDate(value)?.let { ChronoUnit.DAYS.between(LocalDate.now(), it) }
