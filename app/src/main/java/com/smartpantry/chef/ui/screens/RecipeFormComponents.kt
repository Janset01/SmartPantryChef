package com.smartpantry.chef.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import coil3.compose.rememberAsyncImagePainter

@Composable
internal fun GroupedIngredientEditor(items: List<RecipeIngredientInput>, onRemove: (Int) -> Unit) {
    ingredientGroups(items).forEach { (title, rows) ->
        if (title.isNotBlank() || items.any { it.groupName.isNotBlank() }) {
            Text(title.ifBlank { "Diğer malzemeler" }, Modifier.padding(top = 12.dp, bottom = 4.dp),
                fontWeight = FontWeight.Bold)
        }
        rows.forEach { row ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF3F6F3))) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(ingredientDisplayText(row.value), Modifier.weight(1f))
                    TextButton(onClick = { onRemove(row.index) }) { Text("Sil") }
                }
            }
        }
    }
}

internal val instructionNumbering = VisualTransformation { value ->
    val numbered = numberInstructionText(value.text)
    TransformedText(AnnotatedString(numbered.text), object : OffsetMapping {
        override fun originalToTransformed(offset: Int) = numbered.originalOffsets[offset]
        override fun transformedToOriginal(offset: Int) = numbered.transformedOffsets[offset]
    })
}

@Composable
internal fun RecipeInstructionsField(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().height(250.dp),
        label = { Text("Hazırlanışı") },
        visualTransformation = instructionNumbering,
        shape = RoundedCornerShape(16.dp))
}

@Composable
internal fun RecipePreviewDialog(
    name: String, category: String, minutes: String, servings: String,
    equipment: String, ingredients: List<RecipeIngredientInput>, instructions: String,
    cover: String?, images: List<String>, video: String?, cookTime: String = "", tips: String = "", difficulty: String = "", onDismiss: () -> Unit
) {
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(name.ifBlank { "Tarif önizlemesi" }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${category.ifBlank { "Kategori seçilmedi" }} · ${minutes.ifBlank { "—" }} dk · ${servings.ifBlank { "—" }} kişilik")
                Text("Hazırlama: ${minutes.ifBlank { "—" }} dk · Pişirme: ${cookTime.ifBlank { "0" }} dk")
                if (difficulty.isNotBlank()) Text("Zorluk: $difficulty")
                if (!cover.isNullOrBlank()) Image(rememberAsyncImagePainter(cover), "Kapak fotoğrafı",
                    Modifier.fillMaxWidth().height(160.dp), contentScale = ContentScale.Crop)
                Text("Gerekli Malzemeler", fontWeight = FontWeight.Bold)
                if (equipment.isNotBlank()) Text("Gerekli ekipmanlar: " + equipment.split("|").filter(String::isNotBlank).joinToString(", "))
                if (ingredients.isEmpty()) Text("Henüz malzeme eklenmedi.")
                ingredientDisplaySections(ingredients).forEach { section ->
                    if (section.title.isNotBlank()) Text(section.title, fontWeight = FontWeight.Bold)
                    section.lines.forEach { Text("• $it") }
                }
                Text("Hazırlanışı", fontWeight = FontWeight.Bold)
                val steps = recipeInstructionLines(instructions)
                if (steps.isEmpty()) Text("Henüz hazırlanış eklenmedi.")
                steps.forEachIndexed { index, line -> Text("${index + 1}. $line") }
                if (tips.isNotBlank()) { Text("Püf noktaları", fontWeight = FontWeight.Bold); Text(tips) }
                if (images.isNotEmpty()) {
                    Text("Hazırlanış Fotoğrafları (${images.size})", fontWeight = FontWeight.Bold)
                    images.forEachIndexed { index, uri -> Image(rememberAsyncImagePainter(uri), "Hazırlanış fotoğrafı ${index + 1}",
                        Modifier.fillMaxWidth().height(140.dp), contentScale = ContentScale.Crop) }
                }
                if (!video.isNullOrBlank()) Text("Hazırlanış videosu eklendi.")
            }
        }, confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } })
}
