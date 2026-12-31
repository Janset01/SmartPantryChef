package com.smartpantry.chef

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.smartpantry.chef.data.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PantryStorageTest {
    @Test fun freezeAndThawPreserveBatches() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repo = PantryRepository(db)
            val dao = db.ingredientDao()
            val meat = Ingredient(name = "Kıyma", initialQuantity = 1.0, remainingQuantity = 1.0,
                unit = "Kilogram", expirationDate = "20.12.2099", purchaseDate = "01.01.2025")
            repo.add(meat, "first")
            repo.add(meat.copy(initialQuantity = 1000.0, remainingQuantity = 1000.0,
                unit = "Gram", expirationDate = "21.12.2099"), "second")
            val before = groupStock(dao.getAllIngredients()).single()
            assertFalse(repo.moveStock(before, 2.1))
            assertTrue(repo.moveStock(before, 1.5))
            assertFalse(repo.moveStock(before, 1.5))
            val frozen = groupStock(dao.getAllIngredients().filter { it.storageLocation == "Dondurucu" }).single()
            assertEquals(1.5, frozen.total, 1e-8)
            assertEquals(1.0, frozen.first.remainingQuantity, 1e-8)
            assertEquals(meat.expirationDate, frozen.first.expirationDate)
            assertTrue(frozen.batches.all { it.frozenOn != null && it.thawStartedOn == null })
            assertTrue(repo.moveStock(frozen, frozen.total))
            val after = groupStock(dao.getAllIngredients()).single()
            assertEquals(2.0, after.total, 1e-8)
            assertTrue(after.batches.all { it.storageLocation == "Buzdolabı" && it.purchaseDate == meat.purchaseDate })
            assertEquals(2, after.batches.count { it.thawStartedOn != null })
        } finally { db.close() }
    }

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun inventoryAndOperationIdsSurviveDatabaseReopen() = runBlocking {
        val name = "pantry-reopen-test.db"
        context.deleteDatabase(name)
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        val stock = Ingredient(name = "Süt", initialQuantity = 1.0, remainingQuantity = 1.0, unit = "Litre", expirationDate = "", purchaseDate = "16.12.2026", dateType = "TETT")
        try {
            open().let { db -> try { PantryRepository(db).add(stock, "persistent-import") } finally { db.close() } }
            open().let { db -> try {
                assertFalse(PantryRepository(db).add(stock, "persistent-import"))
                val restored = db.ingredientDao().getAllIngredients().single()
                assertEquals(1.0, restored.remainingQuantity, 0.0)
                assertEquals("16.12.2026", restored.purchaseDate)
                assertEquals("TETT", restored.dateType)
            } finally { db.close() } }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun partialDiscardAcrossUnitsOnlyReplacesDiscardedAmount() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repo = PantryRepository(db)
            val item = Ingredient(name = "Peynir", initialQuantity = 1.0, remainingQuantity = 1.0,
                unit = "Kilogram", expirationDate = "02.01.2000")
            repo.add(item, "kg")
            repo.add(item.copy(unit = "Gram", initialQuantity = 100.0, remainingQuantity = 100.0,
                expirationDate = "01.01.2000"), "grams")
            val stock = groupStock(db.ingredientDao().getAllIngredients()).single()
            assertFalse(repo.handleExpired(stock, true, true, 2.0))
            assertTrue(repo.handleExpired(stock, true, true, 0.3))
            val rows = db.ingredientDao().getAllIngredients()
            assertEquals(0.0, rows.single { it.unit == "Gram" }.remainingQuantity, 0.0)
            assertEquals(0.8, rows.single { it.unit == "Kilogram" }.remainingQuantity, 0.00001)
            assertEquals(0.3, db.shoppingItemDao().getAllShoppingItems().single().quantity, 0.00001)
        } finally { db.close() }
    }

    @Test fun expiredReplacementAndDiscardLeaveFreshStockIntact() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repo = PantryRepository(db)
            val old = Ingredient(name = "Süt", initialQuantity = 2.0, remainingQuantity = 1.5,
                unit = "Litre", expirationDate = "01.01.2000")
            repo.add(old, "old")
            repo.add(old.copy(expirationDate = "01.01.2099"), "fresh")
            val items = db.ingredientDao().getAllIngredients()
            val expired = ProductStock(items.filter { it.expirationDate == old.expirationDate })
            assertTrue(repo.handleExpired(expired, false, true))
            assertEquals(items, db.ingredientDao().getAllIngredients())
            assertFalse(repo.handleExpired(groupStock(items).single(), true, true))
            assertTrue(repo.handleExpired(expired, true, true))
            assertFalse(repo.handleExpired(expired, true, true))
            assertEquals(1.5, db.shoppingItemDao().getAllShoppingItems().single().quantity, 0.0)
            assertEquals(1.5, db.ingredientDao().getAllIngredients().single { it.remainingQuantity > 0 }.remainingQuantity, 0.0)
        } finally { db.close() }
    }

    @Test fun repeatPurchaseKeepsIdenticalDatesSeparate() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repo = PantryRepository(db)
            val item = Ingredient(name = "Bezelye", initialQuantity = 500.0, remainingQuantity = 200.0,
                unit = "Gram", storageLocation = "Dondurucu", purchaseDate = "01.01.2026", expirationDate = "")
            repo.add(item, "first")
            val next = item.copy(remainingQuantity = 500.0)
            assertTrue(repo.add(next, "repeat", separatePurchase = true))
            assertFalse(repo.add(next, "repeat", separatePurchase = true))
            val stock = groupStock(db.ingredientDao().getAllIngredients()).single()
            assertEquals(listOf(200.0, 500.0), stock.batches.map { it.remainingQuantity })
            assertEquals(700.0, stock.total, 0.0)
        } finally { db.close() }
    }

    @Test fun multiplePurchasesConsumeNearestFirstAcrossUnits() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repo = PantryRepository(db)
            val milk = Ingredient(name = "Süt", initialQuantity = 1.0, remainingQuantity = 1.0,
                unit = "Litre", expirationDate = "10.01.2099", purchaseDate = "01.01.2026")
            repo.add(milk, "later")
            repo.add(milk.copy(purchaseDate = "02.01.2026", expirationDate = "03.01.2099",
                initialQuantity = 500.0, remainingQuantity = 500.0, unit = "Mililitre"), "soon")
            repo.add(milk.copy(purchaseDate = "03.01.2026"), "same-expiry")
            repo.add(milk.copy(expirationDate = "01.01.2000"), "expired")
            repo.add(milk.copy(storageLocation = "Dondurucu", expirationDate = "01.01.2099"), "other")
            val stock = groupStock(db.ingredientDao().getAllIngredients()).single { it.first.storageLocation == "Buzdolabı" }
            assertEquals(4, stock.batches.size)
            assertEquals(3.5, stock.total, 0.00001)
            assertEquals(2.5, stock.available, 0.00001)
            assertFalse(repo.useStock(stock, 3.0, "excess"))
            assertTrue(repo.useStock(stock, 0.75, "used"))
            assertTrue(repo.useStock(stock, 0.75, "used"))
            val rows = db.ingredientDao().getAllIngredients()
            assertEquals(0.0, rows.single { it.unit == "Mililitre" }.remainingQuantity, 0.0)
            assertEquals(0.75, rows.single { it.expirationDate == milk.expirationDate &&
                it.purchaseDate == milk.purchaseDate }.remainingQuantity, 0.00001)
            assertEquals(3, rows.count { it.remainingQuantity == 1.0 })
        } finally { db.close() }
    }

    @Test fun sameVegetableCanBeStoredInEveryLocation() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repo = PantryRepository(db)
            storageLocations.forEach { location ->
                val item = Ingredient(name = "Bezelye", initialQuantity = 250.0, remainingQuantity = 250.0,
                    unit = "Gram", expirationDate = "", storageLocation = location)
                assertTrue(repo.add(item, "peas-$location"))
            }
            val items = db.ingredientDao().getAllIngredients()
            assertEquals(storageLocations.sorted(), items.map { it.storageLocation }.sorted())
            assertTrue(items.all { it.remainingQuantity == 250.0 })
        } finally { db.close() }
    }

    @Test fun transactionsKeepLocationsSeparateAndDeduplicateConcurrentConsumption() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repo = PantryRepository(db)
            val item = Ingredient(name = "Çilek", initialQuantity = 500.0, remainingQuantity = 500.0, unit = "Gram", expirationDate = "")
            repo.add(item, "first")
            repo.add(item, "first")
            repo.add(item.copy(storageLocation = "Dondurucu"), "second")
            assertEquals(2, db.ingredientDao().getAllIngredients().size)
            val required = listOf(RecipeIngredient(recipeId = 1, name = "Çilek", quantity = 0.6, unit = "Kilogram"))
            coroutineScope { (1..2).map { async { repo.consume(required, "one-meal", "Tatlı") } }.awaitAll() }
            assertEquals(400.0, db.ingredientDao().getAllIngredients().sumOf { it.remainingQuantity }, 0.001)
            assertFalse(repo.consume(required, "another-meal", "Tatlı"))
            assertEquals(400.0, db.ingredientDao().getAllIngredients().sumOf { it.remainingQuantity }, 0.001)
            repo.addShopping("Süt", 1.0, "Litre")
            repo.addShopping("Süt", 500.0, "Mililitre")
            val shopping = db.shoppingItemDao().getAllShoppingItems().single()
            assertEquals(1.5, shopping.quantity, 0.001)
            repo.transfer(shopping, "", "Buzdolabı", 2.0, "Litre")
            repo.transfer(shopping, "", "Buzdolabı", 2.0, "Litre")
            assertTrue(db.shoppingItemDao().getAllShoppingItems().isEmpty())
            assertEquals(2.0, db.ingredientDao().getAllIngredients().first { it.name == "Süt" }.remainingQuantity, 0.001)
        } finally { db.close() }
    }

    @Test fun migrationPreservesOldStockAndAddsIndependentLocation() {
        val name = "pantry-v17-migration-test.db"
        context.deleteDatabase(name)
        fun helper(version: Int) = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE ingredients (id INTEGER PRIMARY KEY NOT NULL, name TEXT NOT NULL, remainingQuantity REAL NOT NULL)")
                    db.execSQL("INSERT INTO ingredients VALUES (7, 'Eski stok', 2.5)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) { AppDatabase.MIGRATION_16_17.migrate(db) }
            }).build())
        try {
            helper(16).use { it.writableDatabase }
            helper(17).use { upgraded -> upgraded.writableDatabase.query("SELECT id, remainingQuantity, storageLocation, purchaseDate, dateType FROM ingredients").use {
                assertTrue(it.moveToFirst()); assertEquals(7, it.getInt(0)); assertEquals(2.5, it.getDouble(1), 0.0)
                assertEquals("Buzdolabı", it.getString(2)); assertEquals("", it.getString(3)); assertEquals("SKT", it.getString(4))
            } }
        } finally { context.deleteDatabase(name) }
    }
}
