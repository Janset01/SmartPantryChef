package com.smartpantry.chef.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.LinearProgressIndicator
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

private data class MealCategory(
    val databaseValue: String,
    val title: String,
    val emoji: String
)

private data class ExpiringRecipeRecommendation(
    val match: RecipeMatch,
    val ingredientName: String,
    val daysLeft: Long
)

private enum class SuggestionFilter {
    BEST,
    READY,
    ALMOST
}

private val mealCategories = listOf(
    MealCategory("Kahvaltı", "Kahvaltı", "☀️"),
    MealCategory("Öğle Yemeği", "Öğle", "🍲"),
    MealCategory("Akşam Yemeği", "Akşam", "🌙"),
    MealCategory("Ana Yemek", "Ana Yemek", "🍽️"),
    MealCategory("Çorba", "Çorba", "🥣"),
    MealCategory("Salata", "Salata", "🥗"),
    MealCategory("Fırın", "Fırın", "♨️"),
    MealCategory("Brunch", "Brunch", "🥞"),
    MealCategory("Atıştırmalık", "Atıştırmalık", "🍿"),
    MealCategory("Fit", "Fit", "🌿"),
    MealCategory("Tatlı", "Tatlı", "🍰")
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
    onRecipeClick: (Recipe) -> Unit,
    initialFilter: String = "BEST"
) {
    val backPress = remember { MutableInteractionSource() }
    val backScale = suggestionPressScale(backPress)
    val context = LocalContext.current
    val database = remember { AppDatabase.getDatabase(context) }

    val recipeDao = database.recipeDao()
    val ingredientDao = database.ingredientDao()
    val recipeIngredientDao = database.recipeIngredientDao()

    var matches by remember {
        mutableStateOf<List<RecipeMatch>>(emptyList())
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var selectedCategory by remember {
        mutableStateOf<MealCategory?>(if (initialFilter != "BEST") MealCategory("*", "Tüm tarifler", "🍽️") else null)
    }

    var selectedFilter by remember {
        mutableStateOf(runCatching { SuggestionFilter.valueOf(initialFilter) }.getOrDefault(SuggestionFilter.BEST))
    }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    var targetPortions by remember { mutableStateOf("") }
    var categorySearch by remember { mutableStateOf("") }
    var expiringRecommendations by remember {
        mutableStateOf<List<ExpiringRecipeRecommendation>>(emptyList())
    }

    LaunchedEffect(targetPortions, retry) {
        isLoading = true
        loadError = null
        try {
        val recipes = recipeDao.getAllRecipes()
        val pantryIngredients = ingredientDao.getAllIngredients()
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
                    recipeIngredients = ingredientsForRecipe.map { row ->
                        val original = Regex("[0-9]+").find(recipe.servings)?.value?.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1.0
                        val portions = targetPortions.toDoubleOrNull()?.takeIf { it > 0 } ?: original
                        row.copy(quantity = row.quantity * portions / original)
                    },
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFFF8F2))
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {

        Button(
            onClick = {
                if (selectedCategory == null) {
                    onBack()
                } else {
                    selectedCategory = null
                    selectedFilter = SuggestionFilter.BEST
                    categorySearch = ""
                }
            },
            interactionSource = backPress,
            modifier = Modifier.graphicsLayer { scaleX = backScale; scaleY = backScale },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF712B))
        ) {
            Text(
                if (selectedCategory == null) {
                    "← Buzdolabıma Dön"
                } else {
                    "← Kategoriler"
                }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(targetPortions, { targetPortions = it.filter(Char::isDigit).take(3) },
            label = { Text("Kaç porsiyon? (boşsa tarifteki miktar)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Tarif detayındaki kullanım miktarlarını yemeği yaptığında ayrıca onaylayabilirsin.", fontSize = 12.sp, color = Color.Gray)
        Spacer(Modifier.height(12.dp))
        when {
            loadError != null -> { Text(loadError!!); Button(onClick = { retry++ }) { Text("Tekrar dene") } }
            isLoading -> {
                Text(
                    text = "🍳 Tarifler kontrol ediliyor...",
                    fontSize = 18.sp,
                    color = Color(0xFF8B7061)
                )
            }

            matches.isEmpty() -> {
                SmallInfoCard(
                    text = "Henüz karşılaştırabileceğim miktarlı bir tarif yok. Önce bir tarif ekleyebilirsin. 🍳"
                )
            }

            selectedCategory == null -> {
                CategorySelectionContent(
                    matches = matches,
                    expiringRecommendations = expiringRecommendations,
                    onRecipeClick = onRecipeClick,
                    onCategoryClick = {
                        selectedCategory = it
                        selectedFilter = SuggestionFilter.BEST
                        categorySearch = ""
                    }
                )
            }

            else -> {
                CategoryRecipesContent(
                    category = selectedCategory!!,
                    matches = matches,
                    expiringRecommendations = expiringRecommendations,
                    selectedFilter = selectedFilter,
                    search = categorySearch,
                    onSearchChange = { categorySearch = it },
                    onFilterChange = {
                        selectedFilter = it
                    },
                    onRecipeClick = onRecipeClick
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
private fun CategorySelectionContent(
    matches: List<RecipeMatch>,
    expiringRecommendations: List<ExpiringRecipeRecommendation>,
    onRecipeClick: (Recipe) -> Unit,
    onCategoryClick: (MealCategory) -> Unit
) {

    Text(
        text = "🍳 Elimdekilerle Ne Yapabilirim?",
        fontSize = 27.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF493028)
    )

    Spacer(modifier = Modifier.height(6.dp))

    Text(
        text = "Önce ne yemek istediğini seç, sana en uygun tarifleri gösterelim.",
        fontSize = 15.sp,
        color = Color.Gray
    )

    Spacer(modifier = Modifier.height(20.dp))

    if (expiringRecommendations.isNotEmpty()) {
        ExpiringRecipesSection(
            recommendations = expiringRecommendations,
            onRecipeClick = onRecipeClick
        )

        Spacer(modifier = Modifier.height(24.dp))
    }

    availableMealCategories(matches)
        .chunked(2)
        .forEach { rowCategories ->

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                rowCategories.forEach { category ->

                    val categoryMatches =
                        matches.filter {
                            categoryMatchesRecipe(it.recipe, category)
                        }

                    val suitableCount =
                        categoryMatches.count {
                            it.status == MatchStatus.CAN_MAKE ||
                                    it.status == MatchStatus.ALMOST_READY
                        }

                    MealCategoryCard(
                        category = category,
                        suitableCount = suitableCount,
                        totalCount = categoryMatches.size,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onCategoryClick(category)
                        }
                    )
                }

                if (rowCategories.size == 1) {
                    Spacer(
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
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
        modifier = modifier
            .height(138.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 3.dp
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {

            Text(
                text = category.emoji,
                fontSize = 28.sp
            )

            Column {

                Text(
                    text = category.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF493028)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text =
                        when {
                            totalCount == 0 ->
                                "Henüz tarif yok"

                            suitableCount == 0 ->
                                "$totalCount tarif var"

                            else ->
                                "$suitableCount uygun tarif"
                        },
                    fontSize = 13.sp,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
private fun CategoryRecipesContent(
    category: MealCategory,
    matches: List<RecipeMatch>,
    expiringRecommendations: List<ExpiringRecipeRecommendation>,
    selectedFilter: SuggestionFilter,
    search: String,
    onSearchChange: (String) -> Unit,
    onFilterChange: (SuggestionFilter) -> Unit,
    onRecipeClick: (Recipe) -> Unit
) {

    val urgentDaysByRecipeId =
        expiringRecommendations.associate {
            it.match.recipe.id to it.daysLeft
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

    Spacer(modifier = Modifier.height(5.dp))

    Text(
        text = "Stoklarına ve son kullanma tarihine göre akıllıca sıralandı",
        fontSize = 14.sp,
        color = Color.Gray
    )

    Spacer(modifier = Modifier.height(14.dp))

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
            text = "Bu kategoride henüz tarif yok."
        )

    } else if (filteredMatches.isEmpty()) {

        SmallInfoCard(
            text =
                if (search.isNotBlank()) "Bu aramaya ve seçili filtreye uygun tarif bulunamadı."
                else when (selectedFilter) {
                    SuggestionFilter.READY ->
                        "Şu anda bu kategoride tamamen hazır bir tarif yok."

                    SuggestionFilter.ALMOST ->
                        "Bu kategoride yalnızca bir malzemesi eksik tarif yok."

                    SuggestionFilter.BEST ->
                        "Bu kategoride öneri bulunamadı."
                }
        )

    } else {

        filteredMatches
            .forEachIndexed { index, match ->

                CompactRecipeCard(
                    match = match,
                    expiringDaysLeft = urgentDaysByRecipeId[match.recipe.id],
                    rank =
                        if (selectedFilter == SuggestionFilter.BEST) {
                            index + 1
                        } else {
                            null
                        },
                    onClick = {
                        onRecipeClick(match.recipe)
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
    }
}

@Composable
private fun CompactRecipeCard(
    match: RecipeMatch,
    expiringDaysLeft: Long?,
    rank: Int?,
    onClick: () -> Unit
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 3.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(17.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                Text(
                    text =
                        buildString {
                            if (rank != null && rank <= 3) {
                                append(
                                    when (rank) {
                                        1 -> "🥇 "
                                        2 -> "🥈 "
                                        else -> "🥉 "
                                    }
                                )
                            }

                            append(match.recipe.name)
                        },
                    modifier = Modifier.weight(1f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF493028)
                )

                Text(
                    text = "%${match.compatibilityPercent}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE66A26)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = {
                    match.compatibilityPercent / 100f
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(11.dp))

            Text(
                text =
                    when (match.status) {
                        MatchStatus.CAN_MAKE ->
                            "✅ Evde her şey var"

                        MatchStatus.ALMOST_READY ->
                            "🛒 Sadece 1 malzeme eksik"

                        MatchStatus.MISSING -> {
                            val count =
                                match.missingIngredients.size

                            "🛒 $count malzeme eksik"
                        }
                    },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color =
                    when (match.status) {
                        MatchStatus.CAN_MAKE ->
                            Color(0xFFDD6826)

                        else ->
                            Color(0xFFB96A34)
                    }
            )

            if (expiringDaysLeft != null) {
                Spacer(modifier = Modifier.height(7.dp))

                Text(
                    text =
                        when (expiringDaysLeft) {
                            0L -> "♻️ Bugün tüketilmesi gereken malzeme kullanıyor"
                            1L -> "♻️ 1 gün içinde tüketilmesi gereken malzeme kullanıyor"
                            else -> "♻️ $expiringDaysLeft gün içinde tüketilmesi gereken malzeme kullanıyor"
                        },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE66A26)
                )
            }

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text =
                    "⏱ ${match.recipe.preparationTime}   •   ${match.recipe.servings}",
                fontSize = 13.sp,
                color = Color.Gray
            )
        }
    }
}

@Composable
private fun ExpiringRecipesSection(
    recommendations: List<ExpiringRecipeRecommendation>,
    onRecipeClick: (Recipe) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFFFE8D4)
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                text = "♻️ Önce Bunları Tüket",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF493028)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Önümüzdeki 5 gün içinde tüketmen iyi olacak malzemeleri değerlendirebileceğin tarifler.",
                fontSize = 14.sp,
                color = Color.Gray
            )

            Spacer(modifier = Modifier.height(14.dp))

            recommendations
                .take(3)
                .forEach { recommendation ->

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onRecipeClick(recommendation.match.recipe)
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = recommendation.match.recipe.name,
                                    modifier = Modifier.weight(1f),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF493028)
                                )

                                Text(
                                    text = expiryBadgeText(
                                        recommendation.daysLeft
                                    ),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF7A5A21)
                                )
                            }

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = expiryDescription(
                                    ingredientName = recommendation.ingredientName,
                                    daysLeft = recommendation.daysLeft
                                ),
                                fontSize = 13.sp,
                                color = Color(0xFFE66A26)
                            )

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = "Uygunluk: %${recommendation.match.compatibilityPercent}",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
        }
    }
}

private fun buildExpiringRecommendations(
    matches: List<RecipeMatch>,
    pantryIngredients: List<com.smartpantry.chef.data.Ingredient>,
    allRecipeIngredients: List<com.smartpantry.chef.data.RecipeIngredient>
): List<ExpiringRecipeRecommendation> {

    val formatter = SimpleDateFormat(
        "dd.MM.yyyy",
        Locale.getDefault()
    ).apply {
        isLenient = false
    }

    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val expiringPantry =
        pantryIngredients.mapNotNull { pantry ->

            if (pantry.remainingQuantity <= 0.0) {
                return@mapNotNull null
            }

            try {
                val expiration =
                    formatter.parse(pantry.expirationDate)
                        ?: return@mapNotNull null

                val expirationCalendar =
                    Calendar.getInstance().apply {
                        time = expiration
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }

                val daysLeft =
                    TimeUnit.MILLISECONDS.toDays(
                        expirationCalendar.timeInMillis -
                                today.timeInMillis
                    )

                if (daysLeft in 0L..5L) {
                    pantry to daysLeft
                } else {
                    null
                }

            } catch (_: Exception) {
                null
            }
        }

    return matches.mapNotNull { match ->

        val recipeIngredients =
            allRecipeIngredients.filter {
                it.recipeId == match.recipe.id
            }

        val urgentIngredient =
            expiringPantry
                .filter { (pantry, _) ->
                    recipeIngredients.any { recipeIngredient ->
                        normalizeIngredientName(recipeIngredient.name) ==
                                normalizeIngredientName(pantry.name)
                    }
                }
                .minByOrNull { (_, daysLeft) ->
                    daysLeft
                }

        urgentIngredient?.let { (pantry, daysLeft) ->
            ExpiringRecipeRecommendation(
                match = match,
                ingredientName = pantry.name,
                daysLeft = daysLeft
            )
        }

    }.sortedWith(
        compareBy<ExpiringRecipeRecommendation> {
            it.daysLeft
        }.thenBy {
            when (it.match.status) {
                MatchStatus.CAN_MAKE -> 0
                MatchStatus.ALMOST_READY -> 1
                MatchStatus.MISSING -> 2
            }
        }.thenByDescending {
            it.match.compatibilityPercent
        }
    )
}

private fun normalizeIngredientName(
    name: String
): String {
    return name
        .trim()
        .lowercase(Locale.getDefault())
        .replace("ı", "i")
        .replace("ş", "s")
        .replace("ğ", "g")
        .replace("ü", "u")
        .replace("ö", "o")
        .replace("ç", "c")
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

private fun expiryDescription(
    ingredientName: String,
    daysLeft: Long
): String {
    return when (daysLeft) {
        0L -> "$ingredientName bugün tüketilmeli."
        1L -> "$ingredientName için 1 gün kaldı."
        else -> "$ingredientName için $daysLeft gün kaldı."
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
