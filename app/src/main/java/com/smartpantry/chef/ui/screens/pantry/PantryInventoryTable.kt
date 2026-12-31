package com.smartpantry.chef.ui.screens.pantry

import androidx.compose.foundation.background
import com.smartpantry.chef.ui.screens.isUpcoming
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
import androidx.compose.foundation.clickable
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

private enum class DateAlert(val title: String) {
    UPCOMING("Tarihi yaklaşan"), EXPIRED("Tarihi geçen");

    fun matches(item: Ingredient, today: LocalDate) = when (this) {
        UPCOMING -> item.isUpcoming(today)
        EXPIRED -> item.remainingQuantity > 0 && pantryDate(item.expirationDate)?.isBefore(today) == true
    }
}

@Composable
private fun AlertBadge(alert: DateAlert, count: Int, onClick: () -> Unit) {
    val expired = alert == DateAlert.EXPIRED
    Surface(onClick = onClick, shape = RoundedCornerShape(9.dp),
        modifier = Modifier.semantics { stateDescription = "${alert.title} $count ürün" },
        color = if (expired) Color(0xFFFFE1DF) else Color(0xFFFFE8CA)) {
        Text(if (expired) "!  $count" else "⏰ $count",
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            color = if (expired) Color(0xFFAE1515) else Color(0xFF933900),
            fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

private enum class PantryTableFilter {
    ALL,
    LOW_STOCK,
    EXPIRING
}

private data class PantryTableItem(
    val ingredient: Ingredient,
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
    onMove: (ProductStock) -> Unit = {},
    onNewPurchase: (ProductStock) -> Unit,
    onUseClick: (ProductStock) -> Unit,
    onEditClick: (Ingredient) -> Unit,
    onExpired: (ProductStock, Boolean) -> Unit,
    onDeleteClick: (Ingredient) -> Unit
) {

    var selectedFilter by remember {
        mutableStateOf(PantryTableFilter.ALL)
    }

    var alert by remember(location, selectedFilter) { mutableStateOf<DateAlert?>(null) }
    var selected by remember(location, selectedFilter) { mutableStateOf<PantryMainCategory?>(null) }
    val classifiedItems =
        remember(ingredients) {
            ingredients.map { ingredient ->

                PantryTableItem(
                    ingredient = ingredient,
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
            selectedFilter
        ) {
            classifiedItems.filter { item ->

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

        Spacer(Modifier.height(10.dp))
        val browsing = showEmptyCategories && selectedFilter == PantryTableFilter.ALL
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

        val today = LocalDate.now()
        val active = groupedItems.filterValues { products -> products.any { it.total > 0 } }.keys
        stockCategories(location, groupedItems.keys, browsing, active).chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { category ->
                    val entries = groupedItems[category].orEmpty()
                    val count = entries.size
                    val alerts = DateAlert.entries.associateWith { type -> entries.count { p -> p.batches.any { type.matches(it, today) } } }.filterValues { it > 0 }
                    Surface(
                        onClick = { alert = null; if (count == 0) onAddCategory(category) else selected = category },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFF0DFD1))
                    ) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${category.emoji} ${category.title}", color = Color(0xFF38231B),
                                fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text(if (count == 0) "0 ürün  + Ekle" else "$count ürün  ›",
                                fontSize = 14.sp, color = if (count == 0) Color(0xFF765F53) else Color(0xFFAE400E))
                            if (alerts.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                alerts.forEach { (type, number) ->
                                    AlertBadge(type, number) { alert = type; selected = category }
                                }
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }
        selected?.let { category ->
            val filter = alert
            val products = groupedItems[category].orEmpty().mapNotNull { stock ->
                val matching = stock.batches.filter { filter == null || filter.matches(it, today) }
                if (matching.isEmpty()) null else stock to if (filter == null) stock else ProductStock(matching)
            }
            Dialog(onDismissRequest = { selected = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxWidth().padding(16.dp).heightIn(max = 570.dp),
                    shape = RoundedCornerShape(22.dp), color = Color(0xFFFFF8F2)) {
                    Column {
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(category.title, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                color = Color(0xFF38231B))
                            TextButton(onClick = { selected = null }) { Text("Kapat") }
                        }
                        Text(listOfNotNull(location, filter?.title, "${products.size} ürün").joinToString(" · "), Modifier.padding(start = 16.dp, bottom = 8.dp),
                            color = Color(0xFF765F53))
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            products.forEach { (original, stock) ->
                                key(stock.first.id) {
                                    Surface(shape = RoundedCornerShape(14.dp), color = Color.White) {
                                        ProductRow(stock, { onNewPurchase(original) }, { onUseClick(original) }, onEditClick, onDeleteClick, onExpired, onMove, location == "Tümü")
                                    }
                                }
                            }
                        }
                        if (filter == null) TextButton(onClick = { selected = null; onAddCategory(category) }, modifier = Modifier.fillMaxWidth()) {
                            Text("+ Ürün ekle", color = Color(0xFFAE400E), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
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
internal fun ProductRow(
    stock: ProductStock,
    onNewPurchase: (ProductStock) -> Unit,
    onUse: (ProductStock) -> Unit,
    onEdit: (Ingredient) -> Unit,
    onDelete: (Ingredient) -> Unit,
    onExpired: (ProductStock, Boolean) -> Unit,
    onMove: (ProductStock) -> Unit,
    showLocation: Boolean = false
) {
    val ink = Color(0xFF38231B)
    val accent = Color(0xFFAE400E)
    var open by remember(stock.first.id) { mutableStateOf(false) }
    val today = LocalDate.now()
    val expired = stock.batches.filter { DateAlert.EXPIRED.matches(it, today) }
    val expiredOnly = expired.isNotEmpty() && stock.available == 0.0
    val nearest = stock.batches.firstOrNull { it.remainingQuantity > 0 } ?: stock.first
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth().semantics {
            stateDescription = if (open) "Alışlar açık" else "Alışlar kapalı"
        }.clickable(onClickLabel = if (open) "Alışları gizle" else "Alışları göster") { open = !open }
            .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                if (showLocation) Text(stock.first.storageLocation, color = Color(0xFF725D51), fontSize = 12.sp, lineHeight = 15.sp)
                Text(stock.first.name.replaceFirstChar { it.titlecase(java.util.Locale.forLanguageTag("tr")) },
                    fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp, color = Color(0xFF186048))
                Text("Toplam ${stockAmount(stock.total)} ${stock.unit}",
                    fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = accent)
            }
            StockDeadline(nearest)
            Text(if (open) "▲" else "▼", fontSize = 12.sp, color = ink)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (expiredOnly) {
                DiscardButton { onExpired(ProductStock(expired), true) }
            } else Surface(onClick = { onUse(stock) }, enabled = stock.available > 0,
                shape = RoundedCornerShape(10.dp), color = if (stock.available > 0) accent else Color.Gray) {
                Text("Kullandım", Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            Surface(onClick = { onNewPurchase(stock) }, shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFFEFE3)) {
                Text("+ Yeni alış ekle", Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = accent)
            }
        }
        val moveLabel = if (stock.first.storageLocation == "Dondurucu") "Çözdürmeye aldım" else "Dondurucuya taşı"
        if (stock.available > 0) {
            TextButton(onClick = { onMove(stock) }) { Text(moveLabel, color = Color(0xFF22658A)) }
        }
        if (expiredOnly) ShoppingButton { onExpired(ProductStock(expired), false) }
        if (!open) return@Column
        Text("${stock.first.storageLocation} · ${stock.batches.size} alış", color = ink, fontWeight = FontWeight.SemiBold)
        if (stock.available < stock.total) Text("Kullanılabilir ${stockAmount(stock.available)} ${stock.unit}", color = accent)
        stock.batches.forEach { item ->
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().background(Color(0xFFFFFAF5), RoundedCornerShape(12.dp)).padding(12.dp)) {
                StockDeadline(item)
                PurchaseDetail("Alış tarihi", item.purchaseDate.ifBlank { "Belirtilmedi" })
                item.frozenOn?.let { PurchaseDetail("Dondurucuya giriş", it) }
                item.thawStartedOn?.let { PurchaseDetail("Çözdürmeye başlama", it) }
                if (stock.batches.size > 1 && item in stock.usable) {
                    TextButton(onClick = { onMove(ProductStock(listOf(item))) }) {
                        Text("Bu alış • $moveLabel", color = Color(0xFF22658A))
                    }
                }
                PurchaseDetail(item.dateType, item.expirationDate.ifBlank { "Belirtilmedi" })
                PurchaseDetail("Kalan", "${stockAmount(item.remainingQuantity)} / ${stockAmount(item.initialQuantity)} ${item.unit}")
                LinearProgressIndicator(progress = { stockPercent(item) / 100f },
                    modifier = Modifier.fillMaxWidth().padding(top = 9.dp), color = accent, trackColor = Color(0xFFEDE4DC))
                if (item in expired && (!expiredOnly || expired.size > 1)) {
                    DiscardButton { onExpired(ProductStock(listOf(item)), true) }
                    ShoppingButton { onExpired(ProductStock(listOf(item)), false) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onEdit(item) }) { Text("Düzenle", color = ink) }
                    TextButton(onClick = { onDelete(item) }) { Text("Sil", color = Color(0xFFAD241D)) }
                }
            }
        }
    }
}

@Composable
private fun DiscardButton(onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(10.dp), color = Color(0xFFAB2721)) {
        Text("Çöpe attım", Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
private fun ShoppingButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text("Alışveriş listesine ekle", color = Color(0xFF186048)) }
}

@Composable
private fun StockDeadline(item: Ingredient) {
    val days = expirationDaysLeft(item.expirationDate)
    val (status, tint) = when {
        item.remainingQuantity <= 0 -> "Tükendi" to Color.DarkGray
        days == null -> "Tarih yok" to Color.DarkGray
        days < 0 -> "${-days} gün geçti" to Color(0xFFAD241D)
        days == 0L -> "Bugün" to Color(0xFFAD241D)
        days <= 5 -> "$days gün kaldı" to Color(0xFF995000)
        else -> "$days gün kaldı" to Color(0xFF38651E)
    }
    Surface(shape = RoundedCornerShape(8.dp), color = tint.copy(alpha = 0.10f)) {
        Text(status, Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            color = tint, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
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
