package com.smartpantry.chef.data

import androidx.room.*
import com.smartpantry.chef.ui.screens.pantryConvertQuantity
import com.smartpantry.chef.ui.screens.pantryIngredientNamesMatch
import com.smartpantry.chef.ui.screens.recipeStockFactor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

val storageLocations = listOf("Buzdolabı", "Dondurucu", "Kiler", "Baharatlık")
fun pantryDate(value: String): LocalDate? = runCatching {
    LocalDate.parse(value, DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT))
}.getOrNull()

fun Ingredient.isUsableForCooking(today: LocalDate = LocalDate.now()): Boolean =
    remainingQuantity > 0 && (expirationDate.isBlank() || pantryDate(expirationDate)?.let { !it.isBefore(today) } == true)

@Entity(tableName = "pantry_operations")
data class PantryOperation(@PrimaryKey val operationId: String, val description: String, val createdAt: Long)

@Dao
interface PantryOperationDao {
    @Query("SELECT * FROM pantry_operations WHERE operationId = :id")
    suspend fun find(id: String): PantryOperation?
    @Insert suspend fun insert(operation: PantryOperation)
    @Query("SELECT * FROM pantry_operations ORDER BY createdAt DESC LIMIT 1")
    suspend fun latest(): PantryOperation?
}

/** Build the entire deduction first: insufficient stock never produces partial writes. */
fun planConsumption(required: List<RecipeIngredient>, pantry: List<Ingredient>): List<Ingredient>? {
    if (required.isEmpty()) return null
    val available = pantry.associateBy { it.id }.toMutableMap()
    val changed = mutableSetOf<Int>()
    for (item in required) {
        if (!item.quantity.isFinite() || item.quantity < 0) return null
        var needed = item.quantity
        val batches = available.values.filter { it.isUsableForCooking() && pantryIngredientNamesMatch(it.name, item.name) }
            .sortedWith(consumptionOrder)
        for (batch in batches) {
            val factor = recipeStockFactor(item.name, item.unit, batch.unit) ?: continue
            val amount = batch.remainingQuantity / factor
            val used = minOf(needed, amount)
            if (used <= 0) continue
            val remaining = if (used == amount) 0.0 else batch.remainingQuantity - used * factor
            available[batch.id] = batch.copy(remainingQuantity = remaining.coerceAtLeast(0.0))
            changed += batch.id
            needed -= used
        }
        if (needed > 0.000001) return null
    }
    return changed.map { available.getValue(it) }
}

private fun Ingredient.relocated(target: String, today: LocalDate): Ingredient {
    val stamp = today.format(DateTimeFormatter.ofPattern("dd.MM.uuuu", java.util.Locale.ROOT))
    return when {
        target == storageLocation -> this
        target == "Dondurucu" -> copy(storageLocation = target, frozenOn = stamp, thawStartedOn = null)
        storageLocation == "Dondurucu" -> copy(storageLocation = target, thawStartedOn = stamp)
        else -> copy(storageLocation = target)
    }
}

class PantryRepository(private val db: AppDatabase) {
    suspend fun moveStock(stock: ProductStock, amount: Double): Boolean = db.withTransaction {
        val source = stock.first.storageLocation
        val target = if (source == "Dondurucu") "Buzdolabı" else "Dondurucu"
        val today = LocalDate.now()
        val dao = db.ingredientDao()
        val current = dao.getAllIngredients().associateBy { it.id }
        if (!amount.isFinite() || amount <= 0 || amount > stock.available ||
            stock.batches.any { it.storageLocation != source || current[it.id] != it } ||
            stock.batches.filter { it.isUsableForCooking(today) } != stock.usable
        ) return@withTransaction false

        var left = amount
        val changes = mutableListOf<Pair<Ingredient, Double>>()
        for (item in stock.usable.sortedWith(consumptionOrder)) {
            if (left <= 0) break
            val available = pantryConvertQuantity(item.remainingQuantity, item.unit, stock.unit)
                ?: return@withTransaction false
            val part = if (left >= available || amount == stock.available) item.remainingQuantity
                else pantryConvertQuantity(left, stock.unit, item.unit) ?: return@withTransaction false
            changes += item to part
            left -= available
        }
        if (changes.isEmpty() || left > 1e-9) return@withTransaction false
        for ((item, part) in changes) {
            val moved = item.relocated(target, today)
            if (part >= item.remainingQuantity) dao.updateIngredient(moved)
            else {
                dao.updateIngredient(item.copy(remainingQuantity = item.remainingQuantity - part,
                    initialQuantity = item.initialQuantity - part))
                dao.insertIngredient(moved.copy(id = 0, initialQuantity = part, remainingQuantity = part))
            }
        }
        record("${stock.first.name} • $source → $target")
        true
    }

    suspend fun update(item: Ingredient) = db.withTransaction {
        val old = db.ingredientDao().getAllIngredients().firstOrNull { it.id == item.id } ?: return@withTransaction
        db.ingredientDao().updateIngredient(item.copy(storageLocation = old.storageLocation)
            .relocated(item.storageLocation, LocalDate.now()))
        record("${item.name} düzenlendi • ${item.storageLocation}")
    }

    suspend fun remove(item: Ingredient) = db.withTransaction {
        db.ingredientDao().deleteIngredient(item)
        record("${item.name} silindi")
    }

    private suspend fun record(description: String) {
        db.pantryOperationDao().insert(PantryOperation(java.util.UUID.randomUUID().toString(), description, System.currentTimeMillis()))
    }

    suspend fun useStock(stock: ProductStock, amount: Double, operationId: String): Boolean = db.withTransaction {
        if (db.pantryOperationDao().find(operationId) != null) return@withTransaction true
        if (!amount.isFinite() || amount <= 0 || amount > stock.available + 1e-9) return@withTransaction false
        val category = IngredientCategoryClassifier.classify(stock.first).mainCategory
        val current = db.ingredientDao().getAllIngredients().filter {
            it.storageLocation == stock.first.storageLocation &&
                pantryIngredientNamesMatch(it.name, stock.first.name) &&
                pantryConvertQuantity(1.0, it.unit, stock.unit) != null &&
                IngredientCategoryClassifier.classify(it).mainCategory == category
        }.sortedWith(consumptionOrder)
        if (current != stock.batches || current.filter { it.isUsableForCooking() } != stock.usable) {
            return@withTransaction false
        }
        val request = RecipeIngredient(recipeId = 0, name = stock.first.name, quantity = amount, unit = stock.unit)
        val changes = planConsumption(listOf(request), stock.batches) ?: return@withTransaction false
        if (changes.isEmpty()) return@withTransaction false
        changes.forEach { db.ingredientDao().updateIngredient(it) }
        db.pantryOperationDao().insert(PantryOperation(operationId, "${stock.first.name} kullanıldı • ${stock.first.storageLocation}", System.currentTimeMillis()))
        true
    }

    suspend fun add(incoming: Ingredient, operationId: String, separatePurchase: Boolean = false): Boolean = db.withTransaction {
        if (db.pantryOperationDao().find(operationId) != null) return@withTransaction false
        require(incoming.name.isNotBlank() && incoming.remainingQuantity.isFinite() && incoming.remainingQuantity > 0)
        require(incoming.expirationDate.isBlank() || pantryDate(incoming.expirationDate) != null)
        val entry = if (incoming.storageLocation == "Dondurucu" && incoming.frozenOn == null)
            incoming.copy(storageLocation = "Buzdolabı").relocated("Dondurucu", LocalDate.now()) else incoming
        val old = if (separatePurchase) null else db.ingredientDao().getAllIngredients().firstOrNull {
            it.frozenOn == entry.frozenOn && it.thawStartedOn == entry.thawStartedOn &&
            pantryIngredientNamesMatch(it.name, incoming.name) && it.storageLocation == incoming.storageLocation &&
                it.expirationDate == incoming.expirationDate && it.dateType == incoming.dateType &&
                it.purchaseDate == incoming.purchaseDate && pantryConvertQuantity(incoming.remainingQuantity, incoming.unit, it.unit) != null
        }
        if (old == null) db.ingredientDao().insertIngredient(entry)
        else {
            val amount = pantryConvertQuantity(incoming.remainingQuantity, incoming.unit, old.unit)!!
            db.ingredientDao().updateIngredient(old.copy(initialQuantity = old.initialQuantity + amount, remainingQuantity = old.remainingQuantity + amount))
        }
        db.pantryOperationDao().insert(PantryOperation(operationId, "${incoming.name} eklendi • ${incoming.storageLocation}", System.currentTimeMillis()))
        true
    }

    suspend fun consume(required: List<RecipeIngredient>, operationId: String, title: String): Boolean = db.withTransaction {
        if (db.pantryOperationDao().find(operationId) != null) return@withTransaction true
        val changes = planConsumption(required, db.ingredientDao().getAllIngredients()) ?: return@withTransaction false
        changes.forEach { db.ingredientDao().updateIngredient(it) }
        db.pantryOperationDao().insert(PantryOperation(operationId, "$title • Yaptım", System.currentTimeMillis()))
        true
    }

    suspend fun handleExpired(stock: ProductStock, discard: Boolean, replace: Boolean, amount: Double = stock.total): Boolean = db.withTransaction {
        require(discard || replace)
        val rows = db.ingredientDao().getAllIngredients().associateBy { it.id }
        val today = LocalDate.now()
        if (stock.batches.any { rows[it.id] != it || it.remainingQuantity <= 0 ||
                pantryDate(it.expirationDate)?.isBefore(today) != true }) return@withTransaction false
        if (!amount.isFinite() || amount <= 0 || amount > stock.total + 1e-9) return@withTransaction false
        val quantity = minOf(amount, stock.total)
        if (replace) addShopping(stock.first.name, quantity, stock.unit, minimum = true)
        if (discard) {
            var left = quantity
            for (item in stock.batches.sortedWith(consumptionOrder)) {
                if (left <= 0) break
                val available = checkNotNull(pantryConvertQuantity(item.remainingQuantity, item.unit, stock.unit))
                val used = minOf(left, available)
                val remaining = if (quantity == stock.total || used == available) 0.0 else
                    item.remainingQuantity - checkNotNull(pantryConvertQuantity(used, stock.unit, item.unit))
                db.ingredientDao().updateIngredient(item.copy(remainingQuantity = remaining.coerceAtLeast(0.0)))
                left -= used
            }
            record("${stock.first.name} çöpe atıldı • $quantity ${stock.unit} • ${stock.first.storageLocation}")
        }
        true
    }

    suspend fun addShopping(name: String, quantity: Double, unit: String, minimum: Boolean = false) = db.withTransaction {
        require(quantity.isFinite() && quantity > 0 && name.isNotBlank())
        val old = db.shoppingItemDao().getAllShoppingItems().firstOrNull {
            !it.isPurchased && pantryIngredientNamesMatch(it.name, name) && pantryConvertQuantity(quantity, unit, it.unit) != null
        }
        if (old == null) db.shoppingItemDao().insertShoppingItem(ShoppingItem(name = name.trim(), quantity = quantity, unit = unit))
        else db.shoppingItemDao().updateShoppingItem(old.copy(quantity = if (minimum) maxOf(old.quantity, pantryConvertQuantity(quantity, unit, old.unit)!!) else old.quantity + pantryConvertQuantity(quantity, unit, old.unit)!!))
    }

    suspend fun transfer(item: ShoppingItem, date: String, location: String, quantity: Double, unit: String) = db.withTransaction {
        val current = db.shoppingItemDao().getAllShoppingItems().firstOrNull { it.id == item.id } ?: return@withTransaction
        add(Ingredient(name = current.name, initialQuantity = quantity, remainingQuantity = quantity, unit = unit,
            expirationDate = date, storageLocation = location), "shopping:${item.id}")
        db.shoppingItemDao().deleteShoppingItem(current)
    }
}
