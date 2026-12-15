package com.smartpantry.chef.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.rememberAsyncImagePainter
import com.smartpantry.chef.data.RecipeMedia

/** Cover is independent of the ordered preparation gallery, including when editing. */
@Composable
internal fun RecipePhotoEditor(
    coverUri: String?,
    imageUris: List<String>,
    onCoverChange: (String?) -> Unit,
    onImagesChange: (List<String>) -> Unit
) {
    val context = LocalContext.current
    val orange = Color(0xFFEA681F)
    var targetIndex by rememberSaveable { mutableIntStateOf(0) }
    fun retain(uri: Uri): Boolean = try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        true
    } catch (_: SecurityException) {
        Toast.makeText(context, "Fotoğrafa kalıcı erişim sağlanamadı. Lütfen başka bir dosya seç.", Toast.LENGTH_LONG).show()
        false
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && retain(uri)) onCoverChange(uri.toString())
    }
    val slotPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && retain(uri)) {
            onImagesChange(selectPreparationImage(imageUris, targetIndex, uri.toString()))
        }
    }
    val morePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val incoming = uris.filter { retain(it) }.map { it.toString() }
        val merged = mergeRecipeImageUris(imageUris, incoming, RecipeMedia.MAX_IMAGES)
        if ((imageUris + incoming).distinct().size > RecipeMedia.MAX_IMAGES) {
            Toast.makeText(context, "En fazla 10 hazırlanış fotoğrafı ekleyebilirsin.", Toast.LENGTH_SHORT).show()
        }
        onImagesChange(merged)
    }

    Text("Bitmiş yemek – Kapak fotoğrafı", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    Spacer(Modifier.height(8.dp))
    Card(
        onClick = { coverPicker.launch(arrayOf("image/*")) },
        modifier = Modifier.fillMaxWidth().height(150.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFDCC8B5)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F2))
    ) {
        if (coverUri != null) {
            Image(rememberAsyncImagePainter(coverUri), "Kapak fotoğrafını değiştir", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("+", color = orange, fontSize = 32.sp)
                Text("Kapak fotoğrafı ekle", color = orange)
            }
        }
    }
    if (coverUri != null) TextButton(onClick = { onCoverChange(null) }) { Text("Kapak fotoğrafını kaldır") }
    Spacer(Modifier.height(16.dp))
    Text("Hazırlanış fotoğrafları (${imageUris.size}/10)", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    Spacer(Modifier.height(8.dp))
    val slots = maxOf(6, imageUris.size).coerceAtMost(RecipeMedia.MAX_IMAGES)
    repeat((slots + 2) / 3) { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { column ->
                val index = row * 3 + column
                if (index >= slots) {
                    Spacer(Modifier.weight(1f))
                } else {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Card(
                            onClick = { targetIndex = index; slotPicker.launch(arrayOf("image/*")) },
                            modifier = Modifier.fillMaxWidth().height(108.dp),
                            border = BorderStroke(1.dp, Color(0xFFDCC8B5)),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F2))
                        ) {
                            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                                imageUris.getOrNull(index)?.let { uri ->
                                    Image(rememberAsyncImagePainter(uri), "${index + 1}. hazırlanış fotoğrafını değiştir", Modifier.fillMaxWidth().height(82.dp), contentScale = ContentScale.Crop)
                                } ?: Text("+", color = orange, fontSize = 24.sp)
                                Text("${index + 1}. fotoğraf", fontSize = 11.sp)
                            }
                        }
                        if (index < imageUris.size) {
                            Row(horizontalArrangement = Arrangement.Center) {
                                TextButton(enabled = index > 0, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp), onClick = { onImagesChange(imageUris.toMutableList().apply { add(index - 1, removeAt(index)) }) }) { Text("←") }
                                TextButton(enabled = index < imageUris.lastIndex, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp), onClick = { onImagesChange(imageUris.toMutableList().apply { add(index + 1, removeAt(index)) }) }) { Text("→") }
                            }
                            TextButton(onClick = { onImagesChange(imageUris.filterIndexed { i, _ -> i != index }) }) { Text("${index + 1}. sil", fontSize = 11.sp) }
                        }
                    }
                }
            }
        }
    }
    TextButton(onClick = { morePicker.launch(arrayOf("image/*")) }, enabled = imageUris.size < RecipeMedia.MAX_IMAGES) { Text("+ Daha fazla ekle") }
    if (imageUris.isNotEmpty()) TextButton(onClick = { onImagesChange(emptyList()) }) { Text("Hazırlanış fotoğraflarını temizle") }
}
