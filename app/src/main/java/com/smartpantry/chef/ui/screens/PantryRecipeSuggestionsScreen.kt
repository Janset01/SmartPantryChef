package com.smartpantry.chef.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import com.smartpantry.chef.data.isUsableForCooking
import androidx.compose.runtime.key
import kotlinx.coroutines.delay
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.BorderStroke
import android.os.Build
import coil3.ImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextOverflow
import com.smartpantry.chef.data.RecipeEngagement
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import com.smartpantry.chef.R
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.MatchStatus
import com.smartpantry.chef.data.RecipeMatch
import com.smartpantry.chef.data.RecipeMatcher
import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.data.pantryDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

private val peach = Color(0xFFFFE9D5)
private val sage = Color(0xFFEFEDD6)
private val honey = Color(0xFFFFEFCC)

private data class MealCategory(
    val databaseValue: String,
    val title: String,
    val emoji: String,
    val image: Int? = null,
    val tint: Color = peach
)

internal data class ExpiringRecipeRecommendation(
    val recipes: List<RecipeMatch>,
    val ingredientName: String,
    val daysLeft: Long
)

private enum class SuggestionFilter {
    BEST,
    READY,
    ALMOST
}

private val mealCategories = listOf(
    MealCategory("Kahvaltı", "Kahvaltı", "☀️", R.drawable.meal_breakfast, peach),
    MealCategory("Öğle Yemeği", "Öğle", "🍲", R.drawable.meal_lunch, sage),
    MealCategory("Akşam Yemeği", "Akşam", "🌙", R.drawable.meal_dinner, sage),
    MealCategory("Ana Yemek", "Ana Yemek", "🍽️", R.drawable.meal_main, honey),
    MealCategory("Çorba", "Çorba", "🥣", R.drawable.meal_soup, peach),
    MealCategory("Salata", "Salata", "🥗", R.drawable.meal_salad, sage),
    MealCategory("Fırın", "Fırın", "♨️", R.drawable.meal_bake, honey),
    MealCategory("Brunch", "Brunch", "🥞", R.drawable.meal_brunch, peach),
    MealCategory("Atıştırmalık", "Atıştırmalık", "🍿", R.drawable.meal_snack, sage),
    MealCategory("Fit", "Fit", "🌿", R.drawable.meal_fit, honey),
    MealCategory("Tatlı", "Tatlı", "🍰", R.drawable.meal_dessert, peach)
)

private fun availableMealCategories(matches: List<RecipeMatch>): List<MealCategory> {
    val known = mealCategories.map { it.databaseValue.trim().lowercase(Locale.forLanguageTag("tr-TR")) }.toSet()
    val additional = matches.map { it.recipe.category.trim() }
        .filter { it.isNotBlank() && it.lowercase(Locale.forLanguageTag("tr-TR")) !in known }
        .distinct()
        .sorted()
        .map { MealCategory(it, it, "🍴") }
    return mealCategories + additional
}

private fun categoryMatchesRecipe(recipe: Recipe, category: MealCategory): Boolean =
    category.databaseValue == "*" || recipe.category.trim().equals(category.databaseValue.trim(), ignoreCase = true)

@Composable
private fun suggestionPressScale(source: MutableInteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "suggestionPress")
    return scale
}

@Composable
fun PantryRecipeSuggestionsScreen(
    onBack: () -> Unit,
    onRecipeClick: (Recipe, Int?) -> Unit,
    onAddStock: () -> Unit,
    initialFilter: String = "BEST",
    database: AppDatabase = AppDatabase.getDatabase(LocalContext.current)
) {
    val backPress = remember { MutableInteractionSource() }
    val backScale = suggestionPressScale(backPress)
    val (engagements, toggleSaved) = rememberRecipeActions(database)
    val recipeDao = database.recipeDao()
    val ingredientDao = database.ingredientDao()
    val recipeIngredientDao = database.recipeIngredientDao()

    var matches by remember {
        mutableStateOf<List<RecipeMatch>>(emptyList())
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var categoryKey by rememberSaveable {
        mutableStateOf<String?>(if (initialFilter != "BEST") "*" else null)
    }
    val selectedCategory = categoryKey?.let { value ->
        if (value == "*") MealCategory("*", "Tüm tarifler", "🍽️")
        else mealCategories.find { it.databaseValue == value } ?: MealCategory(value, value, "🍴")
    }
    var hasStock by remember { mutableStateOf(false) }
    var hasUsableStock by remember { mutableStateOf(false) }
    var selectedFilter by rememberSaveable {
        mutableStateOf(runCatching { SuggestionFilter.valueOf(initialFilter) }.getOrDefault(SuggestionFilter.BEST))
    }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    var targetPortions by rememberSaveable { mutableStateOf("") }
    var categorySearch by rememberSaveable { mutableStateOf("") }
    val portions = targetPortions.toIntOrNull()?.takeIf { it > 0 }
    val openRecipe: (Recipe) -> Unit = { onRecipeClick(it, portions) }
    var expiringRecommendations by remember {
        mutableStateOf<List<ExpiringRecipeRecommendation>>(emptyList())
    }

    LaunchedEffect(targetPortions, retry) {
        isLoading = true
        loadError = null
        try {
        val recipes = recipeDao.getAllRecipes()
        val pantryIngredients = ingredientDao.getAllIngredients()
        hasStock = pantryIngredients.any { it.remainingQuantity > 0 }
        hasUsableStock = pantryIngredients.any { it.isUsableForCooking() }
        val allRecipeIngredients =
            recipeIngredientDao.getAllRecipeIngredients()

        val calculatedMatches =
            recipes.map { recipe ->
                val ingredientsForRecipe =
                    allRecipeIngredients.filter {
                        it.recipeId == recipe.id
                    }

                RecipeMatcher.matchRecipe(
                    recipe = recipe,
                    recipeIngredients = portions?.let {
                        portionIngredients(ingredientsForRecipe, recipeServingCount(recipe.servings), it)
                    } ?: ingredientsForRecipe,
                    pantryIngredients = pantryIngredients
                )
            }
                .filter {
                    it.totalIngredients > 0
                }

        expiringRecommendations =
            buildExpiringRecommendations(
                matches = calculatedMatches,
                pantryIngredients = pantryIngredients,
                allRecipeIngredients = allRecipeIngredients
            )

        matches =
            calculatedMatches.sortedWith(
                compareBy<RecipeMatch> {
                    when (it.status) {
                        MatchStatus.CAN_MAKE -> 0
                        MatchStatus.ALMOST_READY -> 1
                        MatchStatus.MISSING -> 2
                    }
                }.thenByDescending {
                    it.compatibilityPercent
                }
            )

        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { loadError = "Tarifler yüklenemedi. Yeniden deneyebilirsin." }
        finally { isLoading = false }
    }

    fun backToCategories() {
        categoryKey = null
        selectedFilter = SuggestionFilter.BEST
        categorySearch = ""
    }
    BackHandler(enabled = selectedCategory != null) { backToCategories() }
    if (isLoading && matches.isEmpty()) {
        Text("Tarifler kontrol ediliyor…", Modifier.padding(16.dp))
        return
    }
    val categoriesScroll = rememberScrollState()
    val recipesScroll = key(categoryKey) { rememberScrollState() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFFF8F2))
            .verticalScroll(if (selectedCategory == null) categoriesScroll else recipesScroll)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {

        TextButton(
            onClick = { if (selectedCategory == null) onBack() else backToCategories() },
            interactionSource = backPress,
            modifier = Modifier.graphicsLayer { scaleX = backScale; scaleY = backScale },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFA53C17))
        ) {
            Text(
                if (selectedCategory == null) {
                    "← Buzdolabıma Dön"
                } else {
                    "← Kategoriler"
                }
            )
        }

        if (selectedCategory == null) {
            Text("Bugün ne pişirsem?", Modifier.semantics { heading() },
                fontFamily = FontFamily.Serif, fontSize = 27.sp, lineHeight = 32.sp,
                fontWeight = FontWeight.Bold, color = Color(0xFF493028))
        }
        var editPortions by rememberSaveable { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (selectedCategory == null) {
                Text("Stoklarına göre öneriler",
                    Modifier.weight(1f, fill = false).background(Color(0xFFEAF0D9), RoundedCornerShape(18.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF465820))
            }
            TextButton(onClick = { editPortions = !editPortions },
                colors = ButtonDefaults.textButtonColors(containerColor = Color(0xFFFFEADB), contentColor = Color(0xFF923808))) {
                Text(if (targetPortions.isBlank()) "Porsiyon seç" else "$targetPortions kişilik")
                Text(if (editPortions) "  ▴" else "  ▾")
            }
        }
        if (editPortions) {
            OutlinedTextField(targetPortions, { targetPortions = it.filter { c -> c in '0'..'9' }.trimStart('0').take(3) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("Kişi sayısı") }, placeholder = { Text("Tarifteki miktar") },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(12.dp))
        }
        when {
            loadError != null -> { Text(loadError!!); Button(onClick = { retry++ }) { Text("Tekrar dene") } }
            !hasUsableStock -> {
                SmallInfoCard(if (hasStock) "Stoklarında kullanılabilir ürün kalmadı. Yeni alışlarını ekle."
                    else "Stokların boş. Evindeki ürünleri ekle, sana uygun tarifleri bulalım.")
                Button(onClick = onAddStock) { Text("Ürün ekle") }
            }
            matches.isEmpty() && expiringRecommendations.isEmpty() -> {
                SmallInfoCard(
                    text = "Henüz karşılaştırabileceğim miktarlı bir tarif yok. Önce bir tarif ekleyebilirsin. 🍳"
                )
            }

            selectedCategory == null -> {
                CategorySelectionContent(
                    matches = matches, engagements = engagements, toggleSaved = toggleSaved,
                    expiringRecommendations = expiringRecommendations,
                    onRecipeClick = openRecipe,
                    onCategoryClick = {
                        categoryKey = it.databaseValue
                        selectedFilter = SuggestionFilter.BEST
                        categorySearch = ""
                    }
                )
            }

            else -> {
                CategoryRecipesContent(
                    category = selectedCategory, engagements = engagements, toggleSaved = toggleSaved,
                    matches = matches,
                    expiringRecommendations = expiringRecommendations,
                    selectedFilter = selectedFilter,
                    search = categorySearch,
                    onSearchChange = { categorySearch = it },
                    onFilterChange = {
                        selectedFilter = it
                    },
                    onRecipeClick = openRecipe
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
private fun CategorySelectionContent(
    matches: List<RecipeMatch>,
    engagements: Map<Int, RecipeEngagement>,
    toggleSaved: (Recipe) -> Unit,
    expiringRecommendations: List<ExpiringRecipeRecommendation>,
    onRecipeClick: (Recipe) -> Unit,
    onCategoryClick: (MealCategory) -> Unit
) {

    if (matches.isNotEmpty() || expiringRecommendations.isNotEmpty()) {
        val urgent = expiringRecommendations.isNotEmpty()
        val panel = if (urgent) Modifier.background(
            Brush.verticalGradient(listOf(Color(0xFFFFDFBC), Color(0xFFFFEDD7))),
            RoundedCornerShape(22.dp)
        ).padding(10.dp) else Modifier
        BoxWithConstraints(Modifier.fillMaxWidth().then(panel)) {
            val cardWidth = if (maxWidth < 300.dp || LocalDensity.current.fontScale > 1.2f)
                maxWidth * 0.84f else (maxWidth - 10.dp) / 2
            val count = expiringRecommendations.size
            var activeFood by rememberSaveable { mutableStateOf<String?>(null) }
            var paused by rememberSaveable { mutableStateOf(false) }
            val index = expiringRecommendations.indexOfFirst { it.ingredientName == activeFood }.coerceAtLeast(0)
            val current = expiringRecommendations.getOrNull(index)
            val list = key(current?.ingredientName) { rememberLazyListState() }
            fun nextFood() {
                activeFood = expiringRecommendations[(index + 1) % count].ingredientName
            }
            LaunchedEffect(current, paused, list.isScrollInProgress, count) {
                if (count > 1 && !paused && !list.isScrollInProgress) {
                    delay(8_000L)
                    nextFood()
                }
            }
            Column {
                if (current != null) {
                    ExpiryTip(current)
                    if (count > 1) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { paused = !paused }) {
                                Text(if (paused) "▶ Devam et" else "Ⅱ Duraklat", color = Color(0xFF873309))
                            }
                            Text("${index + 1} / $count", fontSize = 13.sp, color = Color(0xFF583820))
                            TextButton(onClick = { nextFood() }) {
                                Text("Sonraki ürün →", color = Color(0xFF873309))
                            }
                        }
                    }
                    if (current.recipes.isEmpty()) {
                        Text("Bu ürünle eşleşen kayıtlı tarif yok.", Modifier.padding(8.dp),
                            fontSize = 14.sp, color = Color(0xFF583820))
                    }
                } else Text("Stoklarına en uygun tarifler", fontSize = 19.sp,
                    fontWeight = FontWeight.Bold, color = Color(0xFF493028))
                Spacer(Modifier.height(8.dp))
                val scope = rememberCoroutineScope()
                LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.pointerInput(count) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (count > 1) paused = true
                        }
                    }) {
                    items(current?.recipes ?: matches.take(6), key = { it.recipe.id }) { match ->
                        val recipe = match.recipe
                        SuggestionCard(match, engagements[recipe.id], { toggleSaved(recipe) },
                            { onRecipeClick(recipe) }, Modifier.width(cardWidth),
                            current?.let { "${it.ingredientName} · ${expiryBadgeText(it.daysLeft)}" })
                    }
                }
                if (list.canScrollBackward || list.canScrollForward) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center) {
                        for (forward in listOf(false, true)) {
                            val enabled = if (forward) list.canScrollForward else list.canScrollBackward
                            IconButton(enabled = enabled, onClick = {
                                if (count > 1) paused = true
                                scope.launch {
                                    val target = list.firstVisibleItemIndex + if (forward) 1 else -1
                                    list.animateScrollToItem(target.coerceAtLeast(0))
                                }
                            }) {
                                Icon(if (forward) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
                                    if (forward) "Diğer tarifler" else "Önceki tarifler",
                                    Modifier.size(32.dp).background(if (enabled) Color(0xFFA43E12) else Color.White, CircleShape)
                                        .padding(4.dp),
                                    tint = if (enabled) Color.White else Color(0xFFAA9180))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Kategoriler", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFF493028))
        Spacer(Modifier.height(10.dp))
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth.value >= 350 * LocalDensity.current.fontScale) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            availableMealCategories(matches).chunked(columns).forEach { categories ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { category ->
                        val recipes = matches.filter { categoryMatchesRecipe(it.recipe, category) }
                        MealCategoryCard(
                            category = category,
                            suitableCount = recipes.count {
                                it.status == MatchStatus.CAN_MAKE || it.status == MatchStatus.ALMOST_READY
                            },
                            totalCount = recipes.size,
                            modifier = Modifier.weight(1f),
                            onClick = { onCategoryClick(category) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpiryTip(item: ExpiringRecipeRecommendation) {
    val context = LocalContext.current
    val gifLoader = remember(context) {
        ImageLoader.Builder(context).components {
            if (Build.VERSION.SDK_INT >= 28) add(AnimatedImageDecoder.Factory())
            else add(GifDecoder.Factory())
        }.build()
    }
    DisposableEffect(gifLoader) { onDispose { gifLoader.shutdown() } }
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(Modifier.weight(1f).drawBehind {
            val y = size.height * 0.58f
            drawPath(Path().apply {
                moveTo(size.width - 2.dp.toPx(), y - 10.dp.toPx())
                lineTo(size.width + 13.dp.toPx(), y + 4.dp.toPx())
                lineTo(size.width - 2.dp.toPx(), y + 6.dp.toPx())
                close()
            }, Color.White)
        }.background(Color.White, RoundedCornerShape(20.dp)).padding(14.dp)) {
            Text(expiryTipTitle(item.daysLeft), fontSize = 17.sp, lineHeight = 21.sp,
                fontWeight = FontWeight.Bold, color = Color(0xFF873309))
            Text(expiryTipQuestion(item.ingredientName),
                Modifier.padding(top = 4.dp), fontSize = 13.sp, lineHeight = 17.sp, color = Color(0xFF583820))
        }
        AsyncImage(model = R.raw.hop_hop_tencere, imageLoader = gifLoader,
            contentDescription = null, modifier = Modifier.size(116.dp), contentScale = ContentScale.Fit)
    }
}

@Composable
private fun MealCategoryCard(
    category: MealCategory,
    suitableCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (category.tint == sage) Color(0xFFC6C49B) else Color(0xFFF5BA87)),
        colors = CardDefaults.cardColors(containerColor = category.tint)
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 92.dp).padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                Text(
                    category.title,
                    fontFamily = FontFamily.Serif,
                    fontSize = if (category.title.length > 9) 15.sp else 18.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF303313)
                )
                Text(
                    when {
                        totalCount == 0 -> "Henüz tarif yok"
                        suitableCount == 0 -> "$totalCount tarif var"
                        else -> "$suitableCount uygun tarif"
                    },
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = Color(0xFF565234)
                )
            }
            if (category.image != null) {
                Image(
                    painterResource(category.image),
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(0.42f).height(86.dp)
                )
            } else {
                Text(category.emoji, fontSize = 28.sp)
            }
        }
    }
}

@Composable
private fun CategoryRecipesContent(
    category: MealCategory,
    engagements: Map<Int, RecipeEngagement>,
    toggleSaved: (Recipe) -> Unit,
    matches: List<RecipeMatch>,
    expiringRecommendations: List<ExpiringRecipeRecommendation>,
    selectedFilter: SuggestionFilter,
    search: String,
    onSearchChange: (String) -> Unit,
    onFilterChange: (SuggestionFilter) -> Unit,
    onRecipeClick: (Recipe) -> Unit
) {

    val urgentDaysByRecipeId = remember(expiringRecommendations) {
        buildMap<Int, Long> {
            for (group in expiringRecommendations) {
                for (match in group.recipes) putIfAbsent(match.recipe.id, group.daysLeft)
            }
        }
    }

    val categoryMatches =
        matches
            .filter {
                categoryMatchesRecipe(it.recipe, category)
            }
            .filter { recipeMatch ->
                val q = search.trim()
                q.isBlank() || recipeMatch.recipe.name.contains(q, ignoreCase = true) ||
                    recipeMatch.recipe.ingredients.contains(q, ignoreCase = true)
            }
            .sortedWith(
                compareBy<RecipeMatch> {
                    when (it.status) {
                        MatchStatus.CAN_MAKE -> 0
                        MatchStatus.ALMOST_READY -> 1
                        MatchStatus.MISSING -> 2
                    }
                }.thenBy {
                    urgentDaysByRecipeId[it.recipe.id] ?: Long.MAX_VALUE
                }.thenByDescending {
                    it.compatibilityPercent
                }
            )

    val filteredMatches =
        when (selectedFilter) {
            SuggestionFilter.BEST ->
                categoryMatches

            SuggestionFilter.READY ->
                categoryMatches.filter {
                    it.status == MatchStatus.CAN_MAKE
                }

            SuggestionFilter.ALMOST ->
                categoryMatches.filter {
                    it.status == MatchStatus.ALMOST_READY
                }
        }

    Text(
        text = "${category.emoji} ${category.title}",
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF493028)
    )

    Text("Stoklarına ve son kullanma tarihlerine göre sıralandı.",
        Modifier.padding(top = 4.dp, bottom = 10.dp), fontSize = 13.sp, lineHeight = 18.sp, color = Color(0xFF52612C))

    OutlinedTextField(
        value = search,
        onValueChange = onSearchChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Bu kategoride tarif ara") },
        placeholder = { Text("Tarif adı veya malzeme yaz...") },
        singleLine = true,
        shape = RoundedCornerShape(17.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedBorderColor = Color(0xFFEF712B),
            unfocusedBorderColor = Color(0xFFE6D6CB)
        )
    )

    Spacer(modifier = Modifier.height(18.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {

        FilterChip(
            selected = selectedFilter == SuggestionFilter.BEST,
            onClick = {
                onFilterChange(SuggestionFilter.BEST)
            },
            label = {
                Text("⭐ En Uygun")
            },
            modifier = Modifier.weight(1f),
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFFFD5B6), selectedLabelColor = Color(0xFFAD491C))
        )

        FilterChip(
            selected = selectedFilter == SuggestionFilter.READY,
            onClick = {
                onFilterChange(SuggestionFilter.READY)
            },
            label = {
                Text("✅ Hazır")
            },
            modifier = Modifier.weight(1f),
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFFFD5B6), selectedLabelColor = Color(0xFFAD491C))
        )

        FilterChip(
            selected = selectedFilter == SuggestionFilter.ALMOST,
            onClick = {
                onFilterChange(SuggestionFilter.ALMOST)
            },
            label = {
                Text("🛒 Az Eksik")
            },
            modifier = Modifier.weight(1f),
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFFFD5B6), selectedLabelColor = Color(0xFFAD491C))
        )
    }

    Spacer(modifier = Modifier.height(18.dp))

    if (categoryMatches.isEmpty()) {

        SmallInfoCard(
            text = if (search.isNotBlank()) "Aramana uygun tarif bulunamadı."
                else "Bu kategoride henüz tarif yok."
        )

    } else if (filteredMatches.isEmpty()) {

        SmallInfoCard(
            text =
                if (search.isNotBlank()) "Bu aramaya ve seçili filtreye uygun tarif bulunamadı."
                else when (selectedFilter) {
                    SuggestionFilter.READY ->
                        "Şu anda bu kategoride tamamen hazır bir tarif yok."

                    SuggestionFilter.ALMOST ->
                        "Bu kategoride 1–2 malzemesi eksik tarif yok."

                    SuggestionFilter.BEST ->
                        "Bu kategoride öneri bulunamadı."
                }
        )

    } else {

        val columns = if (LocalDensity.current.fontScale > 1.3f) 1 else 2
        filteredMatches.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { match ->
                    val recipe = match.recipe
                    SuggestionCard(match, engagements[recipe.id], { toggleSaved(recipe) },
                        { onRecipeClick(recipe) }, Modifier.weight(1f),
                        urgentDaysByRecipeId[recipe.id]?.let { "Öncelikli · ${expiryBadgeText(it)}" })
                }
                if (row.size < columns) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SuggestionCard(
    match: RecipeMatch, engagement: RecipeEngagement?, onSave: () -> Unit,
    onClick: () -> Unit, modifier: Modifier, urgency: String?
) {
    val recipe = match.recipe
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFF1E3D9))) {
        Box(Modifier.fillMaxWidth().height(116.dp).background(Color(0xFFFFE9D8))) {
            val plate = painterResource(R.drawable.ic_recipe_plate)
            AsyncImage(model = recipe.imageUri, contentDescription = null,
                placeholder = plate, fallback = plate, error = plate,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            RecipeScore(engagement, Modifier.align(Alignment.TopStart).padding(10.dp))
            RecipeBookmark(engagement?.isFavorite == true, onSave, Modifier.align(Alignment.TopEnd))
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(recipe.name, fontWeight = FontWeight.Bold, color = Color(0xFF493028),
                fontSize = 16.sp, lineHeight = 20.sp, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (urgency != null) Text(urgency,
                Modifier.background(Color(0xFFFFEDE0), RoundedCornerShape(12.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
                fontSize = 12.sp, lineHeight = 16.sp,
                color = Color(0xFFA53C17), fontWeight = FontWeight.SemiBold)
            val ready = match.status == MatchStatus.CAN_MAKE
            Text(if (ready) "Tüm malzemeler evde var" else "Stok uyumu %${match.compatibilityPercent} · ${match.missingIngredients.size} eksik",
                color = if (ready) Color(0xFF436227) else Color(0xFF69594D), fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

internal fun buildExpiringRecommendations(
    matches: List<RecipeMatch>,
    pantryIngredients: List<com.smartpantry.chef.data.Ingredient>,
    allRecipeIngredients: List<com.smartpantry.chef.data.RecipeIngredient>,
    today: LocalDate = LocalDate.now()
): List<ExpiringRecipeRecommendation> {
    val expiringPantry = pantryIngredients.mapNotNull { pantry ->
        if (pantry.remainingQuantity <= 0.0) return@mapNotNull null
        val expiration = pantryDate(pantry.expirationDate) ?: return@mapNotNull null
        val daysLeft = ChronoUnit.DAYS.between(today, expiration)
        if (daysLeft in 0L..5L) pantry to daysLeft else null
    }

    // One entry per food, even when multiple purchases or recipes share it.
    val recipesByFood = allRecipeIngredients.groupBy { normalizePantryIngredientName(it.name) }
        .mapValues { (_, rows) -> rows.mapTo(mutableSetOf()) { it.recipeId } }
    val ranked = matches.sortedWith(compareBy<RecipeMatch> {
        when (it.status) {
            MatchStatus.CAN_MAKE -> 0
            MatchStatus.ALMOST_READY -> 1
            MatchStatus.MISSING -> 2
        }
    }.thenByDescending { it.compatibilityPercent })

    return expiringPantry.sortedBy { it.second }
        .distinctBy { normalizePantryIngredientName(it.first.name) }
        .map { (pantry, days) ->
            val ids = recipesByFood[normalizePantryIngredientName(pantry.name)].orEmpty()
            ExpiringRecipeRecommendation(ranked.filter { it.recipe.id in ids }, pantry.name, days)
        }.sortedWith(compareBy<ExpiringRecipeRecommendation> { it.daysLeft }
            .thenBy { it.recipes.isEmpty() })
}
internal fun expiryTipTitle(daysLeft: Long): String = when (daysLeft) {
    0L -> "Son gün!"
    1L -> "Yarın son gün!"
    else -> "$daysLeft gün kaldı"
}

internal fun expiryTipQuestion(ingredient: String): String {
    val name = ingredient.trim().lowercase(Locale.forLanguageTag("tr-TR"))
    // Use a suffix-free question for custom names and compounds with unknown inflection.
    val food = when (name) {
        "tavuk göğsü", "hindi göğsü" -> name + "nü"
        "süt" -> "sütü"
        "yoğurt" -> "yoğurdu"
        "yumurta", "kıyma" -> name + "yı"
        "domates", "peynir", "beyaz peynir", "zeytin" -> name + "i"
        else -> return "Bugün $name ile ne pişirelim?"
    }
    return "Bugün $food değerlendirelim mi?"
}



private fun expiryBadgeText(
    daysLeft: Long
): String {
    return when (daysLeft) {
        0L -> "BUGÜN"
        1L -> "1 GÜN"
        else -> "$daysLeft GÜN"
    }
}

@Composable
private fun SmallInfoCard(
    text: String
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFDDE9DF)
        )
    ) {

        Text(
            text = text,
            modifier = Modifier.padding(18.dp),
            color = Color(0xFF8B7061)
        )
    }
}
