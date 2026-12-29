package com.smartpantry.chef.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import com.smartpantry.chef.data.isUsableForCooking
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.RecipeViewEvent
import androidx.compose.ui.platform.LocalContext
import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.ui.screens.AddRecipeScreen
import com.smartpantry.chef.ui.screens.EditRecipeScreen
import com.smartpantry.chef.ui.screens.ExploreScreen
import com.smartpantry.chef.ui.screens.ExploreAllRecipesScreen
import com.smartpantry.chef.ui.screens.ReadyMenusScreen
import com.smartpantry.chef.ui.screens.CategoryRecipesScreen
import com.smartpantry.chef.ui.screens.ProfessionalKitchenScreen
import com.smartpantry.chef.ui.screens.WeeklyMealPlannerScreen
import com.smartpantry.chef.ui.screens.HomeScreen
import com.smartpantry.chef.ui.screens.PantryRecipeSuggestionsScreen
import com.smartpantry.chef.ui.screens.ReceiptBarcodeScreen
import com.smartpantry.chef.ui.screens.PackageDateScannerScreen
import com.smartpantry.chef.ui.screens.ScannedPantryProduct
import com.smartpantry.chef.ui.screens.PantryScreen
import com.smartpantry.chef.ui.screens.ProfileScreen
import com.smartpantry.chef.ui.screens.RecipeDetailScreen
import com.smartpantry.chef.ui.screens.ShoppingListScreen

@Composable
fun MainScreen(checkStock: Boolean = false, onStockChecked: () -> Unit = {}) {
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getDatabase(context) }

    var selectedIndex by remember {
        mutableIntStateOf(0)
    }
    var homeReturnSignal by remember { mutableIntStateOf(0) }

    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showCategoryScreen by remember { mutableStateOf(false) }

    var selectedRecipe by remember {
        mutableStateOf<Recipe?>(null)
    }

    var isEditingRecipe by remember {
        mutableStateOf(false)
    }

    var pantrySuggestionFilter by remember { mutableStateOf("BEST") }
    var showPantrySuggestions by remember {
        mutableStateOf(false)
    }

    var showProfessionalKitchen by remember { mutableStateOf(false) }
    var professionalSection by remember { mutableIntStateOf(0) }
    var showWeeklyPlanner by remember { mutableStateOf(false) }
    var exploreAllMode by remember { mutableIntStateOf(-1) }
    var selectedMenuCollection by remember { mutableStateOf<String?>(null) }
    val menuStateHolder = rememberSaveableStateHolder()
    val rootStateHolder = rememberSaveableStateHolder()
    var showReceiptScanner by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showPackageScanner by remember { mutableStateOf(false) }
    var scannedPantryProduct by remember { mutableStateOf<ScannedPantryProduct?>(null) }
    var showShoppingList by remember {
        mutableStateOf(false)
    }

    fun selectRoot(index: Int) {
        if (index == 0) homeReturnSignal++
        selectedIndex = index
        selectedRecipe = null
        isEditingRecipe = false
        showCategoryScreen = false
        showPantrySuggestions = false
        showShoppingList = false
        showWeeklyPlanner = false
        exploreAllMode = -1
        selectedMenuCollection = null
        showProfessionalKitchen = false
        showReceiptScanner = false
        showBarcodeScanner = false
        showPackageScanner = false
    }

    var openStocks by remember { mutableStateOf(false) }
    var openAdd by remember { mutableStateOf(false) }
    var suggestionServings by remember(showPantrySuggestions) { mutableStateOf<Int?>(null) }
    val suggestionState = if (showPantrySuggestions) rememberSaveableStateHolder() else null
    val atHome = selectedIndex == 0 && selectedRecipe == null && selectedMenuCollection == null &&
        !showCategoryScreen && !showProfessionalKitchen && !showPantrySuggestions &&
        !showShoppingList && !showWeeklyPlanner && !showReceiptScanner && !showBarcodeScanner && !showPackageScanner
    if (checkStock && atHome) {
        var showReminder by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            if (database.ingredientDao().getAllIngredients().any { it.isUsableForCooking() }) {
                showReminder = true
            } else onStockChecked()
        }
        if (showReminder) AlertDialog(
            onDismissRequest = onStockChecked,
            icon = { Icon(Icons.Default.Kitchen, contentDescription = null) },
            title = { Text("Stoklarından bir ürün kullandın mı?") },
            text = { Text("Evde kullandığın ürünleri henüz kaydetmediysen önce stoklarını güncelle. Her ürün için “Kullandım”a dokunup miktarı gir. “Yaptım” ile kaydettiğin malzemeleri tekrar düşmene gerek yok.") },
            confirmButton = {
                Button(onClick = {
                    onStockChecked()
                    openStocks = true
                    selectRoot(3)
                }) { Text("Stokları güncelle") }
            },
            dismissButton = { TextButton(onClick = onStockChecked) { Text("Şimdi değil") } }
        )
    }

    BackHandler(enabled = selectedIndex != 0 || selectedRecipe != null || selectedMenuCollection != null ||
        exploreAllMode >= 0 || showProfessionalKitchen || showReceiptScanner || showBarcodeScanner ||
        showPackageScanner || showWeeklyPlanner || showCategoryScreen || showShoppingList || showPantrySuggestions) {
        when {
            isEditingRecipe -> isEditingRecipe = false
            selectedRecipe != null -> selectedRecipe = null
            selectedMenuCollection != null -> {
                menuStateHolder.removeState(selectedMenuCollection!!)
                selectedMenuCollection = null
            }
            exploreAllMode >= 0 -> exploreAllMode = -1
            showReceiptScanner || showBarcodeScanner -> { showReceiptScanner = false; showBarcodeScanner = false }
            showPackageScanner -> showPackageScanner = false
            showShoppingList -> showShoppingList = false
            showWeeklyPlanner -> showWeeklyPlanner = false
            showProfessionalKitchen -> showProfessionalKitchen = false
            showCategoryScreen -> showCategoryScreen = false
            showPantrySuggestions -> showPantrySuggestions = false
            else -> selectRoot(0)
        }
    }

    LaunchedEffect(selectedRecipe?.id, isEditingRecipe) {
        val recipe = selectedRecipe
        if (recipe != null && !isEditingRecipe) {
            database.recipeViewEventDao().record(RecipeViewEvent(recipeId = recipe.id))
        }
    }

    Scaffold(
        bottomBar = {

            NavigationBar {

                NavigationBarItem(
                    selected = selectedIndex == 0,
                    onClick = { selectRoot(0) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = "Ana Sayfa"
                        )
                    },
                    label = {
                        Text("Ana Sayfa")
                    }
                )

                NavigationBarItem(
                    selected = selectedIndex == 1,
                    onClick = { selectRoot(1) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Keşfet"
                        )
                    },
                    label = {
                        Text("Keşfet")
                    }
                )

                NavigationBarItem(
                    selected = selectedIndex == 2,
                    onClick = { selectRoot(2) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Tarif Ekle"
                        )
                    },
                    label = {
                        Text("Tarif Ekle")
                    }
                )

                NavigationBarItem(
                    selected = selectedIndex == 3,
                    onClick = { selectRoot(3) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Kitchen,
                            contentDescription = "Buzdolabım"
                        )
                    },
                    label = {
                        Text("Buzdolabım")
                    }
                )

                NavigationBarItem(
                    selected = selectedIndex == 4,
                    onClick = { selectRoot(4) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Profil"
                        )
                    },
                    label = {
                        Text("Profil")
                    }
                )
            }
        }
    ) { innerPadding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {

            when {

                selectedRecipe != null -> {

                    if (isEditingRecipe) {

                        EditRecipeScreen(
                            recipe = selectedRecipe!!,

                            onBack = {
                                isEditingRecipe = false
                            },

                            onRecipeUpdated = { updatedRecipe ->
                                selectedRecipe = updatedRecipe
                                isEditingRecipe = false
                            }
                        )

                    } else {

                        RecipeDetailScreen(
                            recipe = selectedRecipe!!,
                            initialServings = suggestionServings,

                            onBack = {
                                selectedRecipe = null
                            },

                            onEdit = {
                                isEditingRecipe = true
                            }
                        )
                    }
                }

                selectedMenuCollection != null -> {
                    val collectionId = selectedMenuCollection!!
                    menuStateHolder.SaveableStateProvider(collectionId) {
                        ReadyMenusScreen(
                            initialCollectionId = collectionId,
                            onBack = { selectedMenuCollection = null; menuStateHolder.removeState(collectionId) },
                            onRecipeClick = { selectedRecipe = it }
                        )
                    }
                }

                exploreAllMode >= 0 -> {
                    ExploreAllRecipesScreen(mode = exploreAllMode,
                        onBack = { exploreAllMode = -1 },
                        onRecipeClick = { selectedRecipe = it })
                }

                showProfessionalKitchen && !showWeeklyPlanner && !showShoppingList -> {
                    menuStateHolder.SaveableStateProvider("professional") {
                    ProfessionalKitchenScreen(
                        initialSection = professionalSection,
                        onBack = { showProfessionalKitchen = false },
                        onOpenPlanner = { showWeeklyPlanner = true }
                    )
                    }
                }

                showReceiptScanner || showBarcodeScanner -> {
                    ReceiptBarcodeScreen(
                        barcodeMode = showBarcodeScanner,
                        onBack = { showReceiptScanner = false; showBarcodeScanner = false },
                        onBarcodeProduct = { product ->
                            scannedPantryProduct = product
                            showBarcodeScanner = false
                            selectedIndex = 3
                        }
                    )
                }

                showPackageScanner -> {
                    PackageDateScannerScreen(
                        onBack = { showPackageScanner = false },
                        onApplyToPantry = { product ->
                            scannedPantryProduct = product
                            showPackageScanner = false
                            selectedIndex = 3
                        }
                    )
                }

                showWeeklyPlanner && !showShoppingList -> {
                    WeeklyMealPlannerScreen(
                        onBack = { showWeeklyPlanner = false },
                        onOpenShoppingList = { showShoppingList = true }
                    )
                }

                showCategoryScreen -> {
                    CategoryRecipesScreen(
                        category = selectedCategory,
                        onBack = { showCategoryScreen = false },
                        onRecipeClick = { recipe -> selectedRecipe = recipe }
                    )
                }

                showShoppingList -> {

                    ShoppingListScreen(
                        onBack = {
                            showShoppingList = false
                        }
                    )
                }

                suggestionState != null -> suggestionState.SaveableStateProvider("suggestions") {
                    PantryRecipeSuggestionsScreen(
                        initialFilter = pantrySuggestionFilter,
                        onAddStock = {
                            selectRoot(3)
                            openAdd = true
                        },
                        onBack = {
                            showPantrySuggestions = false
                        },

                        onRecipeClick = { recipe, portions ->
                            suggestionServings = portions
                            selectedRecipe = recipe
                        }
                    )
                }

                else -> {

                    rootStateHolder.SaveableStateProvider(selectedIndex) {
                    when (selectedIndex) {

                        0 -> HomeScreen(
                            onRecipeClick = { recipe -> selectedRecipe = recipe },
                            homeReturnSignal = homeReturnSignal,
                            onExplore = { selectedIndex = 1 },
                            onFeaturedRecipesClick = { exploreAllMode = 3 },
                            onCategoryClick = { category ->
                                selectedCategory = category.takeUnless { it == "Tümü" }
                                showCategoryScreen = true
                            },
                            onPantryClick = { selectedIndex = 3 },
                            onMyRecipesClick = { selectedIndex = 4 },
                            onAddRecipeClick = { selectedIndex = 2 },
                            onFavoritesClick = { selectedIndex = 4 },
                            onWeeklyPlannerClick = { showWeeklyPlanner = true },
                            onProfessionalCollectionClick = { section ->
                                menuStateHolder.removeState("professional")
                                professionalSection = section
                                showProfessionalKitchen = true
                            }
                        )

                        1 -> ExploreScreen(
                            onRecipeClick = { recipe ->
                                selectedRecipe = recipe
                            },
                            onExplorePantry = {
                                pantrySuggestionFilter = "BEST"
                                showPantrySuggestions = true
                            },
                            onSeeAll = { mode -> exploreAllMode = mode },
                            onOpenReadyMenus = { collectionId ->
                                menuStateHolder.removeState(collectionId)
                                selectedMenuCollection = collectionId
                            }
                        )

                        2 -> AddRecipeScreen()

                        3 -> PantryScreen(
                            openAdd = openAdd,
                            onAddOpened = { openAdd = false },
                            openStocks = openStocks,
                            onStocksOpened = { openStocks = false },
                            onProfile = { selectRoot(4) },
                            onShowRecipeSuggestions = {
                                pantrySuggestionFilter = "BEST"
                                showPantrySuggestions = true
                            },
                            onShowShoppingList = {
                                showShoppingList = true
                            },
                            onOpenPackageScanner = { showPackageScanner = true },
                            onOpenReceiptScanner = { showReceiptScanner = true },
                            onOpenBarcodeScanner = { showBarcodeScanner = true },
                            importedProduct = scannedPantryProduct,
                            onImportedProductConsumed = { scannedPantryProduct = null },
                            onFilteredSuggestions = { pantrySuggestionFilter = it; showPantrySuggestions = true }
                        )

                        4 -> ProfileScreen(
                            onRecipeClick = { recipe ->
                                selectedRecipe = recipe
                            }
                        )
                    }
                    }
                }
            }
        }
    }
}
