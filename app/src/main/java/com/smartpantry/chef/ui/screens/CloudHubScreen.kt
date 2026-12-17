package com.smartpantry.chef.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.data.remote.*
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CloudHubScreen(initialTab: Int = 0, onBack: () -> Unit, onRecipeClick: ((Recipe) -> Unit)? = null) {
    val context = LocalContext.current
    val api = remember { SupabaseProvider.get(context) }
    val user by api.user.collectAsState()
    var tab by remember { mutableIntStateOf(initialTab) }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(Color(0xFFFFF8F2))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            TextButton(onClick = onBack) { Text("← Geri") }
            Text("Mutfak topluluğu", Modifier.padding(12.dp), fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("Hesabım", "Ortak mutfak", "Tarifler").forEachIndexed { index, label ->
                FilterChip(selected = tab == index, onClick = { tab = index }, label = { Text(label) })
            }
        }
        key(user?.id) {
            when {
                tab == 0 || user == null -> AccountPanel(api, afterLogin = { if (tab == 0) tab = initialTab })
                tab == 1 -> SharedKitchensPanel(api)
                else -> CommunityPanel(api, onRecipeClick)
            }
        }
    }
}

@Composable private fun AccountPanel(api: SupabaseProvider, afterLogin: () -> Unit) {
    val user by api.user.collectAsState()
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var mode by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun runTask(block: suspend () -> String) {
        if (busy) return
        busy = true; message = ""
        scope.launch {
            try { message = block() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = e.message ?: "İşlem tamamlanamadı." }
            finally { busy = false }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (user != null) {
            Text(user!!.displayName, style = MaterialTheme.typography.headlineSmall)
            Text(user!!.email)
            Text("Hesabınızla ortak mutfaklara katılabilir, tarif yayımlayabilir ve diğer kullanıcıların tariflerini kaydedebilirsiniz.")
            OutlinedTextField(password, { password = it }, label = { Text("Yeni şifre (en az 8 karakter)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && password.length >= 8, onClick = { runTask { api.updatePassword(password); password = ""; "Şifreniz güncellendi." } }) { Text("Şifreyi değiştir") }
            OutlinedButton(enabled = !busy, onClick = { runTask { api.signOut(); "Bu cihazdaki oturum kapatıldı." } }) { Text("Çıkış yap") }
        } else {
            Text("Ortak özellikler için giriş yapın", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Giriş yap", "Üye ol", "Şifremi unuttum").forEachIndexed { index, label ->
                    FilterChip(mode == index, { mode = index; message = "" }, label = { Text(label) })
                }
            }
            OutlinedTextField(email, { email = it }, label = { Text("E-posta") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (mode == 1) OutlinedTextField(name, { name = it }, label = { Text("Görünen ad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (mode != 2) OutlinedTextField(password, { password = it }, label = { Text("Şifre") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && api.configured && email.contains('@') && (mode == 2 || password.isNotBlank()), onClick = {
                runTask {
                    when (mode) {
                        0 -> { api.signIn(email, password); password = ""; afterLogin(); "Giriş yapıldı." }
                        1 -> { val signedIn = api.signUp(email, password, name); password = ""; if (signedIn) { afterLogin(); "Hesabınız oluşturuldu." } else "E-postanızdaki doğrulama bağlantısını açın, ardından buradan giriş yapın. Hesabınız zaten varsa giriş ekranını kullanın." }
                        else -> { api.recover(email); "Hesap mevcutsa kurtarma e-postası gönderildi. E-postadaki bağlantıyı açmadan kopyalayıp aşağıya yapıştırın; kod varsa kodu da kullanabilirsiniz." }
                    }
                }
            }) { Text(if (mode == 0) "Giriş yap" else if (mode == 1) "Hesap oluştur" else "Kurtarma e-postası gönder") }
            if (mode != 0) {
                OutlinedTextField(code, { code = it }, label = { Text("E-postadaki kod veya bağlantı") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(enabled = !busy && code.isNotBlank(), onClick = { runTask { api.verifyEmail(email, code, mode == 2); code = ""; "Doğrulandı. Hesabım ekranından şifrenizi değiştirebilirsiniz." } }) { Text("Kodu doğrula") }
            }
            Text("Kişisel mutfağınızdaki mevcut veriler bu cihazda kalır. Ortak mutfakta yaptığınız işlemler seçtiğiniz mutfağın üyeleriyle paylaşılır.", style = MaterialTheme.typography.bodySmall)
            if (!api.configured) Text("Bu derlemenin Supabase bağlantısı eksik.", color = MaterialTheme.colorScheme.error)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message, modifier = Modifier.fillMaxWidth())
    }
}

@Composable private fun CommunityPanel(api: SupabaseProvider, onRecipeClick: ((Recipe) -> Unit)?) {
    val context = LocalContext.current
    val repository = remember { CommunityRepository(context) }
    val db = remember { AppDatabase.getDatabase(context) }
    val local by db.recipeDao().observeRecipes().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<SharedRecipe>>(emptyList()) }
    var authors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var own by remember { mutableStateOf<List<SharedRecipe>>(emptyList()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var showLocal by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<SharedRecipe?>(null) }
    var publish by remember { mutableStateOf<Recipe?>(null) }
    var selectedImage by remember { mutableStateOf<String?>(null) }
    var imageError by remember { mutableStateOf("") }
    LaunchedEffect(selected?.id) {
        selectedImage = null; imageError = ""
        selected?.let { recipe ->
            try { selectedImage = repository.imageUrl(recipe) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { imageError = "Kapak fotoğrafı şu anda yüklenemedi." }
        }
    }
    fun task(block: suspend () -> Unit) {
        if (busy) return
        busy = true; message = ""
        scope.launch {
            try { block() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = e.message ?: "Tarifler yüklenemedi." }
            finally { busy = false }
        }
    }
    suspend fun load(more: Boolean = false) {
        val page = repository.browse(if (more) rows.size else 0)
        rows = if (more) (rows + page).distinctBy { it.id } else page
        hasMore = page.size == 50
        authors = repository.authors(rows.map { it.user_id })
        own = repository.mine()
    }
    LaunchedEffect(Unit) { task { load() } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Topluluğun tarifleri", style = MaterialTheme.typography.headlineSmall)
        Text("Kaydettiğiniz tarifler kişisel tariflerinize ve stok önerilerinize eklenir. Yazar bilgisi korunur.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy, onClick = { task { load() } }) { Text("Yenile") }
            Button(onClick = { showLocal = !showLocal }) { Text(if (showLocal) "Tariflere dön" else "Tarifimi paylaş") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message)
        if (showLocal) {
            Text("Yalnızca seçip onayladığınız tarif yayımlanır. Kapak fotoğrafını paylaşmayı onay ekranında seçebilirsiniz.")
            local.filter { it.communitySourceId == null }.forEach { recipe ->
                OutlinedButton(enabled = !busy, onClick = { publish = recipe }, modifier = Modifier.fillMaxWidth()) { Text(recipe.name) }
            }
            Text("Yayımladıklarım", fontWeight = FontWeight.Bold)
            own.forEach { recipe ->
                Row(Modifier.fillMaxWidth()) {
                    Text("${recipe.name} · ${if (recipe.published) "Yayında" else "Yayından kaldırıldı"}", Modifier.weight(1f))
                    if (recipe.published) TextButton(enabled = !busy, onClick = { task { repository.unpublish(recipe); load(); message = "Tarif yayından kaldırıldı. Önceden kaydedilen kişisel kopyalar korunur." } }) { Text("Kaldır") }
                }
            }
        } else {
            if (rows.isEmpty() && !busy) Text("Henüz yayımlanmış tarif yok. İlk tarifinizi paylaşabilirsiniz.")
            rows.forEach { recipe ->
                Card(onClick = { selected = recipe }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(recipe.name, fontWeight = FontWeight.Bold)
                        Text("${authors[recipe.user_id] ?: "Üye"} · ${recipe.category} · ${recipe.servings}")
                    }
                }
            }
            if (hasMore) OutlinedButton(enabled = !busy, onClick = { task { load(true) } }) { Text("Daha fazla tarif") }
        }
    }
    publish?.let { recipe ->
        var includeImage by remember(recipe.id) { mutableStateOf(!recipe.imageUri.isNullOrBlank()) }
        AlertDialog(onDismissRequest = { publish = null }, title = { Text("Tarifi yayımla") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(recipe.name, fontWeight = FontWeight.Bold)
                if (!recipe.imageUri.isNullOrBlank()) {
                    AsyncImage(recipe.imageUri, "Tarif kapağı", Modifier.fillMaxWidth().height(150.dp))
                    Row { Checkbox(includeImage, { includeImage = it }); Text("Kapak fotoğrafını da paylaş") }
                }
                Text(recipe.ingredients); Text(recipe.instructions)
                Text("Bu tarif ve görünen adınız diğer üyelere açık olacak.")
            }
        }, confirmButton = { TextButton(enabled = !busy, onClick = { val withImage = includeImage; publish = null; task { repository.publish(recipe, withImage); load(); message = "Tarifiniz yayımlandı." } }) { Text("Yayımla") } }, dismissButton = { TextButton(onClick = { publish = null }) { Text("Vazgeç") } })
    }
    selected?.let { recipe ->
        AlertDialog(onDismissRequest = { selected = null }, title = { Text(recipe.name) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectedImage != null) AsyncImage(selectedImage, "Tarif kapağı", Modifier.fillMaxWidth().height(180.dp))
                if (imageError.isNotBlank()) Text(imageError)
                Text("Yazar: ${authors[recipe.user_id] ?: "Üye"}")
                Text("${recipe.preparation_time} · ${recipe.servings}")
                if (recipe.details.ingredients.isEmpty()) Text(recipe.ingredients) else recipe.details.ingredients.forEach { Text("${it.name} · ${it.quantity} ${it.unit}") }
                Text(recipe.instructions)
                if (recipe.details.tips.isNotBlank()) Text("Püf noktaları: ${recipe.details.tips}")
            }
        }, confirmButton = { TextButton(enabled = !busy, onClick = { task {
            val saved = repository.importRecipe(recipe, authors[recipe.user_id] ?: "Üye")
            selected = null; message = "Tarif kişisel tariflerinize kaydedildi."; onRecipeClick?.invoke(saved)
        } }) { Text("Tariflerime kaydet") } }, dismissButton = { TextButton(onClick = { selected = null }) { Text("Kapat") } })
    }
}
