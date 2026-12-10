package com.smartpantry.chef.ui.screens

import com.smartpantry.chef.data.RecipeCategories

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import org.json.JSONObject
import org.json.JSONArray
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.withTransaction
import coil3.compose.rememberAsyncImagePainter
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.data.RecipeIngredient
import com.smartpantry.chef.data.RecipeMedia
import kotlinx.coroutines.launch

private val recipeOrange = Color(0xFFEA681F)
private val recipeButtonGradient = androidx.compose.ui.graphics.Brush.horizontalGradient(
    listOf(Color(0xFFFF943B), Color(0xFFE85A16))
)
private val recipeInk = Color(0xFF38231B)
private val recipeCream = Color(0xFFFFF8F2)
private val recipePeach = Color(0xFFFFE9D9)

@Composable
private fun recipePressScale(source: MutableInteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        label = "recipeButtonScale"
    )
    return scale
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleRecipeForm(initialCategory: String = "Kategori Seç", draftId: String = remember { java.util.UUID.randomUUID().toString() }, onSaved: ((Int) -> Unit)? = null, onBack: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    var equipment by rememberSaveable { mutableStateOf("") }
    var preview by rememberSaveable { mutableStateOf(false) }


    val ingredientPress = remember { MutableInteractionSource() }
    val ingredientScale = recipePressScale(ingredientPress)
    val photoPress = remember { MutableInteractionSource() }
    val photoScale = recipePressScale(photoPress)
    val videoPress = remember { MutableInteractionSource() }
    val videoScale = recipePressScale(videoPress)
    val sharePress = remember { MutableInteractionSource() }
    val shareScale = recipePressScale(sharePress)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val database = remember {
        AppDatabase.getDatabase(context)
    }

    val recipeDao = database.recipeDao()
    val recipeIngredientDao =
        database.recipeIngredientDao()

    val recipeMediaDao =
        database.recipeMediaDao()

    val categoryList = RecipeCategories.all

    val unitList = recipeUnits

    var recipeName by rememberSaveable {
        mutableStateOf("")
    }

    var category by rememberSaveable {
        mutableStateOf(initialCategory)
    }

    var categoryExpanded by rememberSaveable {
        mutableStateOf(false)
    }

    var preparationTime by rememberSaveable {
        mutableStateOf("")
    }

    var servings by rememberSaveable {
        mutableStateOf("")
    }

    var instructions by rememberSaveable {
        mutableStateOf("")
    }

    // Yeni malzeme giriş alanları

    var ingredientName by remember {
        mutableStateOf("")
    }

    var ingredientGroup by rememberSaveable { mutableStateOf("") }
    var ingredientQuantity by remember {
        mutableStateOf("")
    }

    var ingredientUnit by remember {
        mutableStateOf("Adet")
    }

    var ingredientUnitExpanded by remember {
        mutableStateOf(false)
    }

    val recipeIngredients =
        remember {
            mutableStateListOf<RecipeIngredientInput>()
        }

    val selectedImageUris =
        remember {
            mutableStateListOf<Uri>()
        }

    var selectedVideoUri by remember {
        mutableStateOf<Uri?>(null)
    }

    val prefs = remember { context.getSharedPreferences("creation_drafts", 0) }
    val initial = remember(draftId) { prefs.getString(draftId,null)?.let { JSONObject(it) } }
    var finished by remember { mutableStateOf(false) }
    var duplicate by remember { mutableStateOf(false) }
    LaunchedEffect(draftId) {
        initial?.let { j ->
            step=j.optInt("step").coerceIn(0,3); recipeName=j.optString("name"); category=j.optString("category",initialCategory); preparationTime=j.optString("time"); servings=j.optString("servings"); instructions=j.optString("instructions"); equipment=j.optString("equipment")
            ingredientName=j.optString("ingredientName"); ingredientQuantity=j.optString("ingredientQuantity"); ingredientUnit=j.optString("ingredientUnit","Adet"); ingredientGroup=j.optString("ingredientGroup")
            recipeIngredients.clear(); val a=j.optJSONArray("ingredients") ?: JSONArray()
            for(i in 0 until a.length()) { val x=a.getJSONObject(i); recipeIngredients.add(RecipeIngredientInput(x.getString("name"),x.getDouble("quantity"),x.getString("unit"),x.optString("group"))) }
            selectedImageUris.clear(); val images=j.optJSONArray("images") ?: JSONArray()
            for(i in 0 until images.length()) selectedImageUris.add(Uri.parse(images.getString(i)))
            selectedVideoUri=j.optString("video").takeIf { it.isNotBlank() }?.let(Uri::parse)
        }
    }
    fun draftJson(): JSONObject? {
        if(finished || (recipeName.isBlank() && preparationTime.isBlank() && servings.isBlank() && instructions.isBlank() && recipeIngredients.isEmpty() && ingredientName.isBlank() && selectedImageUris.isEmpty() && selectedVideoUri==null && equipment.isBlank() && category==initialCategory)) return null
        return JSONObject().put("kind","recipe").put("name",recipeName).put("step",step).put("category",category).put("time",preparationTime).put("servings",servings).put("instructions",instructions).put("equipment",equipment).put("ingredientName",ingredientName).put("ingredientQuantity",ingredientQuantity).put("ingredientUnit",ingredientUnit).put("ingredientGroup",ingredientGroup).put("ingredients",JSONArray().apply { recipeIngredients.forEach { put(JSONObject().put("name",it.name).put("quantity",it.quantity).put("unit",it.unit).put("group",it.groupName)) } }).put("images",JSONArray(selectedImageUris.map { it.toString() })).put("video",selectedVideoUri?.toString().orEmpty())
    }
    DisposableEffect(draftId) {
        onDispose { draftJson()?.let { j -> val fresh= !prefs.contains(draftId); if(prefs.edit().putString(draftId,j.toString()).commit() && fresh) Toast.makeText(context,"Taslaklara kaydedildi",Toast.LENGTH_LONG).show() } }
    }
    androidx.activity.compose.BackHandler { onBack() }
    if(duplicate) androidx.compose.material3.AlertDialog(onDismissRequest={duplicate=false},title={Text("Bu tarifi daha önce eklediniz.")},text={Text("Aynı malzeme ve hazırlanış bilgilerine sahip tarif zaten tarif defterinizde bulunuyor.")},confirmButton={TextButton(onClick={duplicate=false}){Text("Geri dön")}})
    val imagePickerLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->

            val limitedUris =
                uris.take(
                    RecipeMedia.MAX_IMAGES
                )

            limitedUris.forEach { uri ->
                try {
                    context.contentResolver
                        .takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                } catch (_: Exception) {
                }
            }

            selectedImageUris.clear()
            selectedImageUris.addAll(
                limitedUris
            )

            if (
                uris.size >
                RecipeMedia.MAX_IMAGES
            ) {
                Toast.makeText(
                    context,
                    "En fazla 10 fotoğraf seçebilirsin.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    val videoPickerLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.OpenDocument()
        ) { uri ->

            if (uri != null) {
                try {
                    context.contentResolver
                        .takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                } catch (_: Exception) {
                }

                selectedVideoUri = uri
            }
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                recipeCream
            )
            .verticalScroll(
                rememberScrollState()
            )
            .padding(
                horizontal = 20.dp
            )
    ) {

        Spacer(
            modifier =
                Modifier.height(28.dp)
        )

        Text(
            text = "Yeni tarif oluştur",
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            color = recipeInk
        )

        Spacer(
            modifier =
                Modifier.height(6.dp)
        )

        Text(
            text =
                listOf("Önce tarifini biraz tanıyalım.", "Malzemeleri ve miktarlarını ekle.", "Tarifinin nasıl yapıldığını sırayla anlat.", "Tarifine son dokunuş")[step],
            fontSize = 15.sp,
            color = Color(0xFF8B776B)
        )

        Spacer(
            modifier =
                Modifier.height(24.dp)
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Yeni tarif", fontWeight = FontWeight.Bold, color = recipeInk)
            Text("${step + 1}/4", color = recipeInk)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Tarif bilgileri", "Malzemeler", "Hazırlanış", "Son dokunuş").forEachIndexed { index, label ->
                Column(Modifier.weight(1f)) {
                    Spacer(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)).background(if (index <= step) recipeOrange else Color(0xFFE5D8CB)))
                    Text(label, fontSize = 10.sp, color = if (index == step) recipeOrange else recipeInk)
                }
            }
        }
        Text(listOf("Ne pişiriyoruz?", "Neler kullanacağız?", "Hazırlanış", "Tarifine son dokunuş")[step], fontSize = 20.sp, fontWeight = FontWeight.Bold, color = recipeInk)
        Spacer(Modifier.height(12.dp))
        if (step < 3) {
        Card(
            modifier =
                Modifier.fillMaxWidth(),
            shape =
                RoundedCornerShape(24.dp),
            colors =
                CardDefaults.cardColors(
                    containerColor =
                        Color(0xFFFFFDF9)
                ),
            elevation =
                CardDefaults.cardElevation(
                    defaultElevation =
                        3.dp
                )
        ) {

            Column(
                modifier =
                    Modifier.padding(18.dp)
            ) {

                if (step == 0) {
                // Tarif adı

                OutlinedTextField(
                    value = recipeName,
                    onValueChange = {
                        recipeName = it
                    },
                    modifier =
                        Modifier.fillMaxWidth(),
                    label = {
                        Text("Tarif Adı")
                    },
                    placeholder = {
                        Text(
                            "Örn: Kremalı Tavuklu Makarna"
                        )
                    },
                    singleLine = true,
                    shape =
                        RoundedCornerShape(16.dp)
                )

                Spacer(
                    modifier =
                        Modifier.height(14.dp)
                )

                // Kategori

                ExposedDropdownMenuBox(
                    expanded =
                        categoryExpanded,
                    onExpandedChange = {
                        categoryExpanded =
                            !categoryExpanded
                    }
                ) {

                    OutlinedTextField(
                        value = category,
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
                                        categoryExpanded
                                )
                        },
                        shape =
                            RoundedCornerShape(16.dp)
                    )

                    ExposedDropdownMenu(
                        expanded =
                            categoryExpanded,
                        onDismissRequest = {
                            categoryExpanded =
                                false
                        }
                    ) {

                        categoryList.forEach {
                                item ->

                            DropdownMenuItem(
                                text = {
                                    Text(item)
                                },
                                onClick = {

                                    category = item

                                    categoryExpanded =
                                        false
                                }
                            )
                        }
                    }
                }

                Spacer(
                    modifier =
                        Modifier.height(14.dp)
                )

                Row(
                    modifier =
                        Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(
                            10.dp
                        )
                ) {

                    OutlinedTextField(
                        value =
                            preparationTime,
                        onValueChange = { value ->
                            preparationTime =
                                value.filter { it.isDigit() }
                        },
                        modifier =
                            Modifier.weight(1f),
                        label = {
                            Text("Süre")
                        },
                        placeholder = {
                            Text("30")
                        },
                        suffix = {
                            Text("dk")
                        },
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType =
                                    KeyboardType.Number
                            ),
                        singleLine = true,
                        shape =
                            RoundedCornerShape(16.dp)
                    )

                    OutlinedTextField(
                        value = servings,
                        onValueChange = { value ->
                            servings =
                                value.filter { it.isDigit() }
                        },
                        modifier =
                            Modifier.weight(1f),
                        label = {
                            Text("Porsiyon")
                        },
                        placeholder = {
                            Text("4")
                        },
                        suffix = {
                            Text("kişi")
                        },
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType =
                                    KeyboardType.Number
                            ),
                        singleLine = true,
                        shape =
                            RoundedCornerShape(16.dp)
                    )
                }

                }
                if (step == 0) {
                    Text("Hangi ekipmanlar gerekli? (İsteğe bağlı)", color = recipeInk, fontSize = 14.sp)
                    listOf(listOf("Fırın", "Tencere", "Ocak"), listOf("Tava", "Airfryer", "Blender")).forEach { group ->
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            group.forEach { item ->
                                val selected = item in equipment.split("|")
                                Card(onClick = { equipment = if (selected) equipment.split("|").filter { it != item }.joinToString("|") else (equipment.split("|").filter { it.isNotBlank() } + item).joinToString("|") }, modifier = Modifier.weight(1f), border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) recipeOrange else Color(0xFFE5D8CB)), colors = CardDefaults.cardColors(containerColor = if (selected) recipePeach else Color.White)) {
                                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                        Text(if (selected) "✓" else "◇", color = recipeOrange)
                                        Text(item, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                if (step == 1) {
                Spacer(
                    modifier =
                        Modifier.height(18.dp)
                )

                Text(
                    text = "🥕 Tarif Malzemeleri",
                    fontSize = 18.sp,
                    fontWeight =
                        FontWeight.Bold,
                    color =
                        recipeInk
                )

                Spacer(
                    modifier =
                        Modifier.height(12.dp)
                )

                // Malzeme adı

                OutlinedTextField(value = ingredientGroup, onValueChange = { ingredientGroup = it }, label = { Text("Malzeme grubu (isteğe bağlı)") }, placeholder = { Text("Örn. Muhallebisi için") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                TextButton(onClick = { ingredientGroup = "" }) { Text("Grupsuz malzeme ekle") }
                OutlinedTextField(
                    value =
                        ingredientName,
                    onValueChange = {
                        ingredientName = it
                    },
                    modifier =
                        Modifier.fillMaxWidth(),
                    label = {
                        Text("Malzeme Adı")
                    },
                    placeholder = {
                        Text("Örn: Süt")
                    },
                    singleLine = true,
                    shape =
                        RoundedCornerShape(16.dp)
                )

                Spacer(
                    modifier =
                        Modifier.height(10.dp)
                )

                // Miktar + birim

                Row(
                    modifier =
                        Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(
                            10.dp
                        )
                ) {

                    OutlinedTextField(
                        value =
                            ingredientQuantity,
                        onValueChange = {
                                value ->

                            ingredientQuantity =
                                value.filter {

                                    it.isDigit() ||
                                            it == ',' ||
                                            it == '.' || it == '/'
                                }
                        },
                        modifier =
                            Modifier.weight(1f),
                        label = {
                            Text("Miktar")
                        },
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType =
                                    KeyboardType.Text
                            ),
                        singleLine = true,
                        shape =
                            RoundedCornerShape(16.dp)
                    )

                    ExposedDropdownMenuBox(
                        expanded =
                            ingredientUnitExpanded,
                        onExpandedChange = {

                            ingredientUnitExpanded =
                                !ingredientUnitExpanded
                        },
                        modifier =
                            Modifier.weight(1f)
                    ) {

                        OutlinedTextField(
                            value =
                                ingredientUnit,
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
                                        expanded =
                                            ingredientUnitExpanded
                                    )
                            },
                            singleLine = true
                        )

                        ExposedDropdownMenu(
                            expanded =
                                ingredientUnitExpanded,
                            onDismissRequest = {

                                ingredientUnitExpanded =
                                    false
                            }
                        ) {

                            unitList.forEach {
                                    unit ->

                                DropdownMenuItem(
                                    text = {
                                        Text(unit)
                                    },
                                    onClick = {

                                        ingredientUnit =
                                            unit

                                        ingredientUnitExpanded =
                                            false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(
                    modifier =
                        Modifier.height(10.dp)
                )

                Button(
                    onClick = {

                        val quantityValue = if (ingredientUnit in listOf("Aldığı kadar", "İsteğe göre")) 1.0 else parseRecipeAmount(ingredientQuantity)

                        if (
                            ingredientName
                                .isBlank()
                        ) {

                            Toast.makeText(
                                context,
                                "Malzeme adı gir",
                                Toast.LENGTH_SHORT
                            ).show()

                            return@Button
                        }

                        if (
                            quantityValue == null ||
                            quantityValue <= 0
                        ) {

                            Toast.makeText(
                                context,
                                "Geçerli bir miktar gir",
                                Toast.LENGTH_SHORT
                            ).show()

                            return@Button
                        }

                        val incomingIngredient =
                            RecipeIngredientInput(
                                name =
                                    ingredientName.trim(),
                                quantity =
                                    quantityValue,
                                unit = ingredientUnit,
                                groupName = ingredientGroup.trim()
                            )

                        val mergedIngredients =
                            mergeRecipeIngredient(
                                current =
                                    recipeIngredients.toList(),
                                incoming =
                                    incomingIngredient
                            )

                        val didMerge =
                            mergedIngredients.size ==
                                    recipeIngredients.size

                        recipeIngredients.clear()
                        recipeIngredients.addAll(
                            mergedIngredients
                        )

                        if (didMerge) {
                            Toast.makeText(
                                context,
                                "Aynı malzeme birleştirildi ✅",
                                Toast.LENGTH_SHORT
                            ).show()
                        }

                        ingredientName = ""
                        ingredientQuantity = ""
                        ingredientUnit = "Adet"
                    },
                    modifier = Modifier.fillMaxWidth()
                        .height(48.dp)
                        .graphicsLayer { scaleX = ingredientScale; scaleY = ingredientScale }
                        .clip(RoundedCornerShape(16.dp))
                        .background(recipeButtonGradient),
                    interactionSource = ingredientPress,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                ) {

                    Text(
                        "➕ Malzemeyi Tarife Ekle"
                    )
                }

                // Eklenen malzemeler

                if (
                    recipeIngredients
                        .isNotEmpty()
                ) {

                    Spacer(
                        modifier =
                            Modifier.height(16.dp)
                    )

                    Text(
                        text =
                            "Eklenen Malzemeler",
                        fontWeight =
                            FontWeight.SemiBold
                    )

                    Spacer(
                        modifier =
                            Modifier.height(8.dp)
                    )

                    recipeIngredients
                        .forEachIndexed {
                                index,
                                ingredient ->

                            Card(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            vertical =
                                                4.dp
                                        ),
                                colors =
                                    CardDefaults
                                        .cardColors(
                                            containerColor =
                                                Color(
                                                    0xFFF3F6F3
                                                )
                                        )
                            ) {

                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                12.dp
                                            ),
                                    horizontalArrangement =
                                        Arrangement
                                            .SpaceBetween
                                ) {

                                    Text(
                                        text =
                                            "${ingredient.name} • " +
                                                    (if (ingredient.groupName.isBlank()) "" else "${ingredient.groupName}: ") + "${ingredient.quantity} " +
                                                    ingredient.unit,
                                        modifier =
                                            Modifier
                                                .weight(
                                                    1f
                                                )
                                    )

                                    IconButton(
                                        onClick = {

                                            recipeIngredients
                                                .removeAt(
                                                    index
                                                )
                                        }
                                    ) {

                                        Text(
                                            "🗑️"
                                        )
                                    }
                                }
                            }
                        }
                }

                Spacer(
                    modifier =
                        Modifier.height(18.dp)
                )

                }
                if (step == 2) {
                // Hazırlanış

                OutlinedTextField(
                    value =
                        instructions,
                    onValueChange = {
                        instructions = if (it.endsWith("\n") && it.length > instructions.length) it + (it.count { ch -> ch == '\n' } + 1) + ". " else it
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    label = {
                        Text("Hazırlanışı")
                    },
                    placeholder = {
                        Text(
                            "1. Malzemeleri hazırlayın.\n" +
                                    "2. Karıştırın.\n" +
                                    "3. Pişirin."
                        )
                    },
                    shape =
                        RoundedCornerShape(16.dp)
                )
                }
            }
        }

        }
        Spacer(
            modifier =
                Modifier.height(18.dp)
        )

        // Tarif medyası

        if (step == 3) {
        Text("Lütfen tariflerinizde yaptığınız yemeklerin fotoğraflarını kullanınız.", color = recipeInk, fontSize = 13.sp)
        Card(
            modifier =
                Modifier.fillMaxWidth(),
            shape =
                RoundedCornerShape(20.dp),
            colors =
                CardDefaults.cardColors(
                    containerColor =
                        recipePeach
                )
        ) {

            Column(
                modifier =
                    Modifier.padding(18.dp)
            ) {

                Text(
                    text =
                        "📸 Yapım Aşamaları ve Medya",
                    fontSize = 17.sp,
                    fontWeight =
                        FontWeight.Bold,
                    color =
                        recipeInk
                )

                Spacer(
                    modifier =
                        Modifier.height(6.dp)
                )

                Text(
                    text =
                        "Malzemelerin toplu hali, karıştırma, pişirme veya servis gibi istediğin aşamalardan en fazla 10 fotoğraf ve 1 video ekleyebilirsin.",
                    fontSize = 13.sp,
                    color = Color(0xFF8B776B)
                )

                Spacer(
                    modifier =
                        Modifier.height(12.dp)
                )

                repeat(maxOf(2, (selectedImageUris.size + 2) / 3)) { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) { col ->
                            val index = row * 3 + col
                            Card(onClick = { imagePickerLauncher.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f).height(108.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDCC8B5)), colors = CardDefaults.cardColors(containerColor = recipeCream)) {
                                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                    if (index < selectedImageUris.size) {
                                        Image(rememberAsyncImagePainter(selectedImageUris[index]), "Tarif fotoğrafı", Modifier.fillMaxWidth().height(82.dp), contentScale = ContentScale.Crop)
                                        if (index == 0) Text("Kapak fotoğrafı", fontSize = 10.sp, color = recipeOrange)
                                    } else {
                                        Text("+", color = recipeOrange, fontSize = 24.sp)
                                        Text("${index + 1}. fotoğraf", fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = { imagePickerLauncher.launch(arrayOf("image/*")) }) { Text("+ Daha fazla ekle") }
                TextButton(onClick = { selectedImageUris.clear() }) { Text("Fotoğrafları temizle") }
                OutlinedButton(
                    onClick = {
                        videoPickerLauncher.launch(
                            arrayOf("video/*")
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                        .height(48.dp)
                        .graphicsLayer { scaleX = videoScale; scaleY = videoScale },
                    interactionSource = videoPress,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        if (
                            selectedVideoUri == null
                        ) {
                            "🎥 Video Seç (1 adet)"
                        } else {
                            "🎥 Video Seçildi ✓"
                        }
                    )
                }

                if (selectedVideoUri != null) {

                    TextButton(
                        onClick = {
                            selectedVideoUri = null
                        },
                        modifier =
                            Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Videoyu Kaldır"
                        )
                    }
                }
            }
        }

        }
        Spacer(
            modifier =
                Modifier.height(20.dp)
        )
        // ------------------------------------------------
        // TARİFİ KAYDET
        // ------------------------------------------------

        if (step == 3) {
        OutlinedButton(onClick = { preview = true }, modifier = Modifier.fillMaxWidth()) { Text("Tarif önizlemesi") }
        if (preview) androidx.compose.material3.AlertDialog(onDismissRequest = { preview = false }, title = { Text(recipeName) }, text = { Text("$category · $preparationTime dk · $servings kişilik\n\n$instructions") }, confirmButton = { TextButton(onClick = { preview = false }) { Text("Kapat") } })
        Button(
            onClick = {

                if (
                    recipeName.isBlank() ||
                    category ==
                    "Kategori Seç" ||
                    preparationTime
                        .isBlank() ||
                    servings.isBlank() ||
                    instructions
                        .isBlank()
                ) {

                    Toast.makeText(
                        context,
                        "Lütfen tarif bilgilerini doldur",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@Button
                }

                val preparationMinutes =
                    parsePositiveInt(
                        preparationTime
                    )

                if (
                    preparationMinutes == null ||
                    preparationMinutes <= 0
                ) {
                    Toast.makeText(
                        context,
                        "Hazırlama süresi 0'dan büyük olmalı",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@Button
                }

                val servingCount =
                    parsePositiveInt(
                        servings
                    )

                if (
                    servingCount == null ||
                    servingCount <= 0
                ) {
                    Toast.makeText(
                        context,
                        "Porsiyon sayısı 0'dan büyük olmalı",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@Button
                }

                if (
                    recipeIngredients
                        .isEmpty()
                ) {

                    Toast.makeText(
                        context,
                        "En az bir malzeme ekle",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@Button
                }

                val ingredientsText = groupedIngredientText(recipeIngredients)


                val recipe =
                    Recipe(
                        name =
                            recipeName.trim(),
                        category =
                            category,
                        preparationTime =
                            "$preparationMinutes dk",
                        servings =
                            "$servingCount kişi",
                        ingredients =
                            ingredientsText,
                        instructions =
                            instructions.trim(),
                        imageUri =
                            selectedImageUris
                                .firstOrNull()
                                ?.toString()
                    )

                scope.launch {

                    try {
                        val savedRecipeId = database.withTransaction {
                            val existing = recipeDao.getAllRecipes()
                            fun normalized(value: String) = value.lowercase(java.util.Locale.forLanguageTag("tr")).trim().replace(Regex("\\s+"), " ")
                            fun ingredientSignature(value: String) = value.lines().map { normalized(it) }.filter { it.isNotBlank() }.sorted()
                            if (existing.any { ingredientSignature(it.ingredients) == ingredientSignature(recipe.ingredients) && normalized(it.instructions) == normalized(recipe.instructions) }) throw DuplicateRecipeException()
                            var uniqueName = recipe.name
                            var variant = 2
                            while (existing.any { normalized(it.name) == normalized(uniqueName) }) { uniqueName = "${recipe.name} – ${variant++}. Çeşit" }

                            // Tarif ve malzemeleri tek işlemde kaydet.
                            // Malzeme kaydı başarısız olursa yarım tarif kalmaz.
                            val recipeId =
                                recipeDao
                                    .insertRecipe(
                                        recipe.copy(name = uniqueName)
                                    )

                            val databaseIngredients =
                                recipeIngredients
                                    .map {
                                            ingredient ->

                                        RecipeIngredient(
                                            recipeId =
                                                recipeId.toInt(),
                                            name =
                                                ingredient.name,
                                            quantity =
                                                ingredient.quantity,
                                            unit = ingredient.unit,
                                            groupName = ingredient.groupName
                                        )
                                    }

                            recipeIngredientDao
                                .insertRecipeIngredients(
                                    databaseIngredients
                                )

                            val databaseMedia =
                                buildList {

                                    selectedImageUris
                                        .forEachIndexed {
                                                index,
                                                uri ->

                                            add(
                                                RecipeMedia(
                                                    recipeId =
                                                        recipeId.toInt(),
                                                    mediaType =
                                                        RecipeMedia.TYPE_IMAGE,
                                                    uri =
                                                        uri.toString(),
                                                    sortOrder =
                                                        index
                                                )
                                            )
                                        }

                                    selectedVideoUri
                                        ?.let { uri ->

                                            add(
                                                RecipeMedia(
                                                    recipeId =
                                                        recipeId.toInt(),
                                                    mediaType =
                                                        RecipeMedia.TYPE_VIDEO,
                                                    uri =
                                                        uri.toString(),
                                                    sortOrder =
                                                        RecipeMedia.MAX_IMAGES
                                                )
                                            )
                                        }
                                }

                            if (
                                databaseMedia
                                    .isNotEmpty()
                            ) {
                                recipeMediaDao
                                    .insertMedia(
                                        databaseMedia
                                    )
                            }
                            recipeId.toInt()
                        }

                        Toast.makeText(
                            context,
                            "Tarif başarıyla eklendi ✅",
                            Toast.LENGTH_SHORT
                        ).show()

                        // Formu yalnızca başarılı kayıttan sonra temizle.
                        recipeName = ""
                        category =
                            "Kategori Seç"
                        preparationTime = ""
                        servings = ""
                        instructions = ""

                        recipeIngredients.clear()

                        ingredientName = ""
                        ingredientQuantity = ""
                        ingredientUnit = "Adet"

                        selectedImageUris.clear()
                        selectedVideoUri = null
                        finished = true
                        prefs.edit().remove(draftId).apply()
                        if(onSaved != null) onSaved.invoke(savedRecipeId) else onBack()

                    } catch (_: DuplicateRecipeException) {
                        duplicate = true
                    } catch (_: Exception) {

                        Toast.makeText(
                            context,
                            "Tarif kaydedilemedi. Tekrar dene.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp)
                .graphicsLayer { scaleX = shareScale; scaleY = shareScale }
                .clip(RoundedCornerShape(18.dp))
                .background(recipeButtonGradient),
            interactionSource = sharePress,
            shape =
                RoundedCornerShape(18.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent
                )
        ) {

            Text(
                text = "Tarifi kaydet",
                fontSize = 16.sp,
                fontWeight =
                    FontWeight.Bold,
                color = Color.White
            )
        }

        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { if (step > 0) step-- else onBack() }) { Text("Geri") }
            if (step < 3) Button(onClick = { step++ }, colors = ButtonDefaults.buttonColors(containerColor = recipeOrange)) { Text("Devam et →") }
        }
        Spacer(
            modifier =
                Modifier.height(30.dp)
        )
    }
}

private fun formatRecipeQuantity(
    quantity: Double
): String {

    return if (
        quantity % 1.0 == 0.0
    ) {

        quantity
            .toInt()
            .toString()

    } else {

        quantity.toString()
    }
}

@Composable
fun AddRecipeScreen() {
    var mode by remember { mutableStateOf(0) }
    val context=LocalContext.current
    val prefs=remember { context.getSharedPreferences("creation_drafts",0) }
    var draftId by remember { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    val drafts=if(mode==0 || mode==3) prefs.all.entries.mapNotNull { (k,v)->runCatching { k to JSONObject(v as String) }.getOrNull() } else emptyList()
    if(deleteId!=null) androidx.compose.material3.AlertDialog(onDismissRequest={deleteId=null},title={Text("Taslağı silmek istediğinizden emin misiniz?")},confirmButton={TextButton(onClick={prefs.edit().remove(deleteId!!).commit();deleteId=null}){Text("Evet, sil")}},dismissButton={TextButton(onClick={deleteId=null}){Text("Vazgeç")}})
    if (mode == 1) {
        SingleRecipeForm(draftId=draftId) { mode = 0 }
    } else if (mode == 2) {
        MenuCreationForm(draftId=draftId) { mode = 0 }
    } else if(mode==3) {
        androidx.activity.compose.BackHandler { mode=0 }
        Column(Modifier.fillMaxSize().background(recipeCream).verticalScroll(rememberScrollState()).padding(16.dp)) {
            TextButton(onClick={mode=0}){Text("← Geri")}; Text("Taslaklarım",fontSize=24.sp,fontWeight=FontWeight.Bold)
            if(drafts.isEmpty()) Text("Henüz taslak yok.")
            drafts.forEach { (id,j) -> Card(Modifier.fillMaxWidth().padding(vertical=6.dp)) { Column(Modifier.padding(12.dp)) { Text(j.optString("name").ifBlank{"İsimsiz taslak"}); Text(if(j.optString("kind")=="menu") "Özel menü" else "Tekil tarif"); Row { TextButton(onClick={draftId=id;mode=if(j.optString("kind")=="menu") 2 else 1}){Text("Kaldığın yerden devam et")}; TextButton(onClick={deleteId=id}){Text("Sil")} } } } }
        }
    } else {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(recipeCream)) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height * .32f)
                    quadraticBezierTo(size.width * .5f, size.height * .43f, 0f, size.height * .32f)
                    close()
                }
                drawPath(p, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFF2CDA7), Color(0xFFFCF5ED)), endY = size.height * .43f))
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick={mode=3}){Text("Taslaklarım (${drafts.size})",color=recipeOrange)}}
                Spacer(Modifier.height(24.dp))
                androidx.compose.foundation.Canvas(Modifier.width(76.dp).height(76.dp)) {
                    val w = size.width
                    val h = size.height
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w*.26f,h*.61f)
                        cubicTo(w*.02f,h*.55f,w*.02f,h*.25f,w*.25f,h*.24f)
                        cubicTo(w*.29f,h*.02f,w*.69f,h*.02f,w*.75f,h*.24f)
                        cubicTo(w*.98f,h*.25f,w*.98f,h*.55f,w*.74f,h*.61f)
                        lineTo(w*.74f,h*.85f)
                        lineTo(w*.26f,h*.85f)
                        close()
                        moveTo(w*.26f,h*.72f)
                        lineTo(w*.74f,h*.72f)
                    }
                    drawPath(p, Color(0xFFAD6C3B), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                }
                Spacer(Modifier.height(14.dp))
                Text("Mutfağında iz bırak.", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = recipeInk, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(64.dp))
                Text("Tarif Ekle", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = recipeInk)
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecipeEntryCard(Modifier.weight(1f), false, "Yeni tarif", "Tek bir yemek tarifi oluştur.") { draftId=java.util.UUID.randomUUID().toString(); mode = 1 }
                    RecipeEntryCard(Modifier.weight(1f), true, "Menü oluştur", "Birden fazla yemekle sofra hazırla.") { draftId=java.util.UUID.randomUUID().toString(); mode = 2 }
                }
                if (mode == 2) Text("Menü oluşturma akışı sonraki aşamada hazırlanacak.", modifier = Modifier.padding(top = 16.dp))
                Spacer(Modifier.height(48.dp))
                Text("Her tarif bir hikâye.", fontSize = 15.sp, color = Color(0xFF946B50), fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            }
        }
    }
}

@Composable
private fun RecipeEntryCard(modifier: Modifier, menu: Boolean, title: String, description: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.height(190.dp),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE1DDD5)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8EB))) {
        Column(Modifier.padding(14.dp)) {
            androidx.compose.foundation.Canvas(Modifier.width(32.dp).height(32.dp)) {
                val c = Color(0xFFC77A39)
                val w = size.width
                val h = size.height
                val p = androidx.compose.ui.graphics.Path()
                if (menu) {
                    p.moveTo(w*.1f,h*.08f); p.lineTo(w*.1f,h*.38f); p.quadraticBezierTo(w*.3f,h*.55f,w*.5f,h*.38f); p.lineTo(w*.5f,h*.08f)
                    p.moveTo(w*.3f,h*.08f); p.lineTo(w*.3f,h*.92f)
                    p.moveTo(w*.9f,h*.92f); p.lineTo(w*.9f,h*.08f); p.quadraticBezierTo(w*.6f,h*.08f,w*.65f,h*.58f); p.lineTo(w*.9f,h*.58f)
                } else {
                    p.moveTo(w*.5f,h*.22f); p.quadraticBezierTo(w*.25f,h*.05f,w*.06f,h*.13f); p.lineTo(w*.06f,h*.78f); p.quadraticBezierTo(w*.25f,h*.73f,w*.5f,h*.9f); p.quadraticBezierTo(w*.75f,h*.73f,w*.94f,h*.78f); p.lineTo(w*.94f,h*.13f); p.quadraticBezierTo(w*.75f,h*.05f,w*.5f,h*.22f); p.lineTo(w*.5f,h*.9f)
                }
                drawPath(p, c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            Spacer(Modifier.height(18.dp))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF161410))
            Spacer(Modifier.height(8.dp))
            Text(description, fontSize = 14.sp, color = Color(0xFF66615A))
        }
    }
}

private data class MenuDishDraft(val role: String, val recipe: Recipe, val photo: String? = recipe.imageUri)

@Composable
private fun MenuCreationForm(draftId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val dao = remember { AppDatabase.getDatabase(context).recipeDao() }
    val scope = rememberCoroutineScope()

    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("Misafir")
    }
    val roles = menuRoles[type] ?: menuRoles.getValue("Misafir")
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Tümü") }
    val selected = remember { mutableStateListOf<Int>() }
    var pendingType by remember { mutableStateOf<String?>(null) }
    var people by rememberSaveable { mutableStateOf("6") }
    var cover by rememberSaveable { mutableStateOf<String?>(null) }
    var typeOpen by remember { mutableStateOf(false) }
    var role by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var photoIndex by remember { mutableStateOf(-1) }
    var recipes by remember { mutableStateOf(emptyList<Recipe>()) }
    val dishes = remember { mutableStateListOf<MenuDishDraft>() }
    val draftPrefs=remember { context.getSharedPreferences("creation_drafts",0) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(draftId) { draftPrefs.getString(draftId,null)?.let { raw -> val j=JSONObject(raw); name=j.optString("name");type=j.optString("type","Misafir");people=j.optString("people","6");cover=j.optString("cover").takeIf{it.isNotBlank()}; val all=dao.getAllRecipes(); val a=j.optJSONArray("dishes") ?: JSONArray(); dishes.clear(); for(i in 0 until a.length()){val x=a.getJSONObject(i);all.firstOrNull{it.id==x.optInt("recipeId")}?.let{dishes.add(MenuDishDraft(x.getString("role"),it,x.optString("photo").takeIf{p->p.isNotBlank()}))}} } }
    DisposableEffect(draftId) { onDispose { if(!finished && (name.isNotBlank() || dishes.isNotEmpty() || cover!=null || type!="Misafir" || people!="6")) { val fresh= !draftPrefs.contains(draftId); val j=JSONObject().put("kind","menu").put("name",name).put("type",type).put("people",people).put("cover",cover.orEmpty()).put("dishes",JSONArray().apply{dishes.forEach{put(JSONObject().put("role",it.role).put("recipeId",it.recipe.id).put("photo",it.photo.orEmpty()))}}); if(draftPrefs.edit().putString(draftId,j.toString()).commit() && fresh) Toast.makeText(context,"Taslaklara kaydedildi",Toast.LENGTH_LONG).show() } } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            if (photoIndex == -1) cover = uri.toString()
            else if (photoIndex in dishes.indices) dishes[photoIndex] = dishes[photoIndex].copy(photo = uri.toString())
        }
    }
    androidx.activity.compose.BackHandler { if (creating) creating = false else onBack() }
    if (creating) {
        SingleRecipeForm(initialCategory = menuCategory(role.orEmpty()), onSaved = { id ->
            scope.launch {
                dao.getAllRecipes().firstOrNull { it.id == id }?.let { dishes.add(MenuDishDraft(role ?: "Ana yemek", it)) }
                creating = false
                role = null
            }
        }, onBack = { creating = false })
        return
    }
    Column(Modifier.fillMaxSize().background(recipeCream).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onBack) { Text("← Geri") }
        Text("Yeni menü oluştur", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = recipeInk)
        Card(onClick = { photoIndex = -1; picker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth().height(140.dp), colors = CardDefaults.cardColors(containerColor = recipePeach)) {
            if (cover != null) Image(rememberAsyncImagePainter(cover), "Menü kapak fotoğrafı", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else if (dishes.any { it.photo != null }) {
                Row(Modifier.fillMaxSize()) {
                    dishes.filter { it.photo != null }.take(3).forEach { dish -> Image(rememberAsyncImagePainter(dish.photo), dish.recipe.name, Modifier.weight(1f).fillMaxSize(), contentScale = ContentScale.Crop) }
                }
            } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Text("+", color = recipeOrange, fontSize = 30.sp)
                Text("Menü kapak fotoğrafı seç", color = recipeInk)
            }
        }
        Text("Lütfen tariflerinizde yaptığınız yemeklerin fotoğraflarını kullanınız.", color = recipeInk, fontSize = 13.sp, modifier = Modifier.background(recipePeach, RoundedCornerShape(10.dp)).padding(12.dp))
        OutlinedTextField(name, { name = it }, label = { Text("Menü adı") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { typeOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(type) }
                androidx.compose.material3.DropdownMenu(expanded = typeOpen, onDismissRequest = { typeOpen = false }) {
                    menuRoles.keys.forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = { if (dishes.any { it.role !in menuRoles.getValue(option) }) pendingType = option else type = option; typeOpen = false })
                    }
                }
            }
            OutlinedTextField(people, { people = it.filter(Char::isDigit) }, label = { Text("Kaç kişilik?") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        roles.forEach { item ->
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp)) {
                    Text(item, color = recipeInk, fontSize = 13.sp)
                    dishes.forEachIndexed { index, dish ->
                        if (dish.role == item) Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Card(onClick = { photoIndex = index; picker.launch(arrayOf("image/*")) }, modifier = Modifier.width(76.dp).height(76.dp), colors = CardDefaults.cardColors(containerColor = recipePeach)) {
                                if (dish.photo != null) Image(rememberAsyncImagePainter(dish.photo), "Fotoğraf değiştir", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                else Text("+ Fotoğraf seç", modifier = Modifier.padding(8.dp), fontSize = 12.sp)
                            }
                            Text(dish.recipe.name, Modifier.weight(1f).padding(8.dp), fontWeight = FontWeight.Bold)
                            TextButton(onClick = { dishes.removeAt(index) }) { Text("Sil") }
                        }
                    }
                    TextButton(onClick = { role = item }) { Text("+ Tarif seç veya yeni oluştur", color = recipeOrange) }
                }
            }
        }
        Button(onClick = {
            val json = org.json.JSONObject().put("name", name.trim()).put("type", type).put("people", people.toInt()).put("cover", cover ?: org.json.JSONObject.NULL)
            val rows = org.json.JSONArray()
            dishes.forEach { dish -> rows.put(org.json.JSONObject().put("role", dish.role).put("recipeId", dish.recipe.id).put("name", dish.recipe.name).put("photo", dish.photo ?: org.json.JSONObject.NULL)) }
            json.put("dishes", rows)
            val prefs = context.getSharedPreferences("user_created_menus", android.content.Context.MODE_PRIVATE)
            val ok = prefs.edit().putString(java.util.UUID.randomUUID().toString(), json.toString()).commit()
            Toast.makeText(context, if (ok) "Menü kaydedildi" else "Menü kaydedilemedi", Toast.LENGTH_SHORT).show()
            if (ok) { finished=true; draftPrefs.edit().remove(draftId).apply(); onBack() }
        }, enabled = name.isNotBlank() && (people.toIntOrNull() ?: 0) > 0 && dishes.isNotEmpty(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDD904C))) { Text("Menüyü kaydet") }
    }
    if (role != null && !picking) androidx.compose.material3.AlertDialog(onDismissRequest = { role = null }, title = { Text("Menüye yemek ekle") }, text = {
        Column {
            TextButton(onClick = { scope.launch { recipes = dao.getAllRecipes(); search = ""; filter = "Tümü"; selected.clear(); picking = true } }) { Text("Mevcut tariflerden seç") }
            TextButton(onClick = { creating = true }) { Text("Yeni tarif oluştur") }
        }
    }, confirmButton = { TextButton(onClick = { role = null }) { Text("Kapat") } })
    if (pendingType != null) androidx.compose.material3.AlertDialog(
        onDismissRequest = { pendingType = null }, title = { Text("Menü türünü değiştir?") },
        text = { Text("Yeni menü türüne uygun olmayan yemekler kaldırılacak.") },
        confirmButton = { TextButton(onClick = { pendingType?.let { next -> dishes.removeAll { it.role !in menuRoles.getValue(next) }; type = next }; pendingType = null }) { Text("Değiştir") } },
        dismissButton = { TextButton(onClick = { pendingType = null }) { Text("Vazgeç") } })
    if (picking) androidx.compose.material3.AlertDialog(
        onDismissRequest = { picking = false; role = null },
        title = { Text("${role.orEmpty()} seç") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(search, { search = it }, label = { Text("Tarif ara") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Tümü", "30 dk", "6+ kişi").forEach { option ->
                        TextButton(onClick = { filter = option }) { Text(option, color = if (filter == option) recipeOrange else recipeInk) }
                    }
                }
                val visible = recipes.filter { recipe ->
                    matchesMenuRole(recipe, role.orEmpty()) &&
                    recipe.name.lowercase(java.util.Locale.forLanguageTag("tr")).contains(search.lowercase(java.util.Locale.forLanguageTag("tr"))) &&
                    when (filter) {
                        "30 dk" -> (Regex("[0-9]+").find(recipe.preparationTime)?.value?.toIntOrNull() ?: Int.MAX_VALUE) <= 30
                        "6+ kişi" -> (Regex("[0-9]+").find(recipe.servings)?.value?.toIntOrNull() ?: 0) >= 6
                        else -> true
                    }
                }
                Column(Modifier.height(300.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (visible.isEmpty()) Text("Uygun tarif bulunamadı.")
                    visible.forEach { recipe ->
                        Card(onClick = { if (recipe.id in selected) selected.remove(recipe.id) else selected.add(recipe.id) }, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (recipe.id in selected) recipePeach else Color.White)) {
                            Row(Modifier.padding(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Image(rememberAsyncImagePainter(recipe.imageUri), recipe.name, Modifier.width(64.dp).height(64.dp), contentScale = ContentScale.Crop)
                                Column(Modifier.weight(1f).padding(8.dp)) {
                                    Text(recipe.name, fontWeight = FontWeight.Bold)
                                    Text("${recipe.preparationTime} · ${recipe.servings}", fontSize = 12.sp)
                                }
                                androidx.compose.material3.Checkbox(checked = recipe.id in selected, onCheckedChange = { if (it) selected.add(recipe.id) else selected.remove(recipe.id) })
                            }
                        }
                    }
                }
                TextButton(onClick = { picking = false; creating = true }) { Text("+ Yeni tarif oluştur", color = recipeOrange) }
            }
        },
        confirmButton = { Button(enabled = selected.isNotEmpty(), onClick = {
            recipes.filter { it.id in selected }.forEach { recipe -> if (dishes.none { it.recipe.id == recipe.id && it.role == role }) dishes.add(MenuDishDraft(role.orEmpty(), recipe)) }
            picking = false; role = null
        }) { Text("${selected.size} tarifi ekle") } },
        dismissButton = { TextButton(onClick = { picking = false; role = null }) { Text("Kapat") } })
}

private val menuRoles = linkedMapOf(
    "Kahvaltı" to listOf("Kahvaltılık", "Hamur işleri", "Salata", "Tuzlu atıştırmalık", "Tatlı", "İçecek"),
    "Akşam" to listOf("Çorba", "Ana yemek", "Yardımcı yemek", "Salata", "Meze", "Tatlı", "İçecek"),
    "Misafir" to listOf("Çorba", "Ana yemek", "Yardımcı yemek", "Kahvaltılık", "Hamur işleri", "Salata", "Meze", "Tuzlu atıştırmalık", "Tatlı", "Pasta", "İçecek"),
    "Çay Saati" to listOf("Hamur işleri", "Salata", "Tuzlu atıştırmalık", "Tatlı", "Pasta", "İçecek"),
    "Gün Menüsü" to listOf("Hamur işleri", "Salata", "Meze", "Tuzlu atıştırmalık", "Tatlı", "Pasta", "İçecek"),
    "Doğum Günü" to listOf("Hamur işleri", "Salata", "Tuzlu atıştırmalık", "Tatlı", "Pasta", "İçecek")
)
private fun menuCategory(role: String): String = when (role) {
    "Kahvaltılık", "Hamur işleri" -> "Kahvaltılık ve hamur işleri"
    "Yardımcı yemek" -> "Ana yemek"
    "Meze" -> "Tuzlu atıştırmalık"
    "Pasta" -> "Tatlı"
    "İçecek" -> "Kategori Seç"
    else -> role
}
private fun matchesMenuRole(recipe: Recipe, role: String): Boolean {
    val locale = java.util.Locale.forLanguageTag("tr")
    val name = recipe.name.lowercase(locale)
    val category = recipe.category.lowercase(locale)
    fun has(vararg words: String) = words.any { name.contains(it) }
    return when (role) {
        "Çorba" -> category == "çorba"
        "Salata" -> category == "salata"
        "Kahvaltılık" -> category == "kahvaltılık ve hamur işleri" && !has("börek", "poğaça", "açma", "kurabiye")
        "Hamur işleri" -> category == "kahvaltılık ve hamur işleri" && has("börek", "poğaça", "açma", "simit", "kek", "kurabiye", "hamur", "çörek")
        "Yardımcı yemek" -> category == "ana yemek" && has("pilav", "makarna", "püre", "bulgur")
        "Ana yemek" -> category in listOf("ana yemek", "tek tabak") && !has("pilav", "makarna", "püre")
        "Meze" -> category in listOf("tuzlu atıştırmalık", "salata") && has("meze", "haydari", "humus", "ezme", "cacık")
        "Pasta" -> category == "tatlı" && has("pasta", "cheesecake")
        "İçecek" -> has("limonata", "ayran", "smoothie", "komposto", "şerbet", "kahve", "çay", "içecek")
        else -> category == menuCategory(role).lowercase(locale)
    }
}

private class DuplicateRecipeException : Exception()
