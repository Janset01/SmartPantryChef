package com.smartpantry.chef.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.remote.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import java.time.LocalDate

@Composable internal fun SharedKitchensPanel(api: SupabaseProvider) {
    val user by api.user.collectAsState()
    val scope = rememberCoroutineScope()
    var kitchens by remember { mutableStateOf<List<CloudKitchen>>(emptyList()) }
    var selected by remember { mutableStateOf<CloudKitchen?>(null) }
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun task(block: suspend () -> Unit) {
        if (busy) return
        busy = true; message = ""
        scope.launch {
            try { block() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = e.message ?: "Mutfaklar yüklenemedi." }
            finally { busy = false }
        }
    }
    LaunchedEffect(Unit) { task { kitchens = api.kitchens() } }
    val kitchen = selected
    if (kitchen != null) {
        key(kitchen.id) { KitchenPanel(api, kitchen, onBack = { selected = null; task { kitchens = api.kitchens() } }) }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Ortak mutfaklarım", style = MaterialTheme.typography.headlineSmall)
        Text("Stok, alışveriş ve yemek planları mutfak üyeleri arasında paylaşılır. İşlem yapmak için internet bağlantısı gerekir.")
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message)
        OutlinedButton(enabled = !busy, onClick = { task { kitchens = api.kitchens() } }) { Text("Mutfakları yenile") }
        kitchens.forEach { kitchen ->
            Card(onClick = { task { selected = api.snapshot(kitchen.id) } }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) { Text(kitchen.name, fontWeight = FontWeight.Bold); Text(if (kitchen.owner_id == user?.id) "Mutfak sahibi" else "Mutfak üyesi") }
            }
        }
        HorizontalDivider()
        OutlinedTextField(name, { name = it.take(80) }, label = { Text("Yeni mutfağın adı") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        // Keep the creation UUID across retries of an uncertain network result.
        val creationId = remember(name) { java.util.UUID.randomUUID().toString() }
        Button(enabled = !busy && name.isNotBlank(), onClick = { task {
            selected = cloudJson.decodeFromJsonElement<CloudKitchen>(api.action("create", payload = obj("name" to name.trim().j()), operationId = creationId)); name = ""
        } }) { Text("Ortak mutfak oluştur") }
        OutlinedTextField(code, { code = it.trim() }, label = { Text("Mutfak davet kodu") }, modifier = Modifier.fillMaxWidth())
        OutlinedButton(enabled = !busy && code.isNotBlank(), onClick = { task {
            selected = cloudJson.decodeFromJsonElement<CloudKitchen>(api.action("join", payload = obj("token" to code.j()))); code = ""
        } }) { Text("Davetle katıl") }
    }
}

@Composable private fun KitchenPanel(api: SupabaseProvider, initial: CloudKitchen, onBack: () -> Unit) {
    val user by api.user.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current
    val repository = remember { KitchenRepository(context) }
    var kitchen by remember { mutableStateOf(initial) }
    var tab by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf(true) }
    var pending by remember { mutableStateOf(repository.hasPending(initial.id)) }
    var itemForm by remember { mutableStateOf<Pair<String, CloudItem?>?>(null) }
    var planForm by remember { mutableStateOf(false) }
    var cookPlan by remember { mutableStateOf<CloudPlan?>(null) }
    var confirmation by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var invite by remember { mutableStateOf("") }
    val owner = kitchen.owner_id == user?.id
    fun accept(value: CloudKitchen) { if (value.revision >= kitchen.revision) kitchen = value; online = true }
    suspend fun refresh() { accept(api.snapshot(kitchen.id)) }
    fun task(block: suspend () -> Unit) {
        if (busy) return
        busy = true; message = ""
        scope.launch {
            try { block() } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                message = e.message ?: "İşlem tamamlanamadı."
                online = false
                if (e is CloudFailure && e.code == "42501") onBack()
            } finally { pending = runCatching { repository.hasPending(kitchen.id) }.getOrDefault(false); busy = false }
        }
    }
    fun mutate(action: String, payload: JsonObject) { task { accept(repository.mutate(action, kitchen, payload)) } }
    LaunchedEffect(lifecycle, kitchen.id) {
        lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(10000)
                if (!busy && !pending && itemForm == null && cookPlan == null && !planForm && confirmation == null) {
                    busy = true
                    try { refresh() } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { online = false; message = e.message ?: "Güncelleme alınamadı."; if (e is CloudFailure && e.code == "42501") onBack() }
                    finally { busy = false }
                }
            }
        }
    }
    BackHandler(onBack = onBack)
    val editable = !busy && online && !pending
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onBack) { Text("← Mutfaklarım") }
        Text(kitchen.name, style = MaterialTheme.typography.headlineSmall)
        Text(if (online) "Sunucuyla eşitlendi · sürüm ${kitchen.revision}" else "Bağlantı doğrulanamadı · gösterilen bilgiler güncel olmayabilir", style = MaterialTheme.typography.bodySmall)
        Text("Ekran açıkken 10 saniyede bir güncellenir.", style = MaterialTheme.typography.bodySmall)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
        OutlinedButton(enabled = !busy, onClick = { task { refresh(); message = "Güncel mutfak alındı." } }) { Text("Yenile") }
        if (pending) {
            Text("Bir işlemin sonucu henüz doğrulanmadı. Aynı işlem kimliğiyle tekrar denemek iki kez stok düşmez.")
            Button(enabled = !busy, onClick = { task { accept(repository.retry(kitchen)) } }) { Text("Bekleyen işlemi tekrar dene") }
            OutlinedButton(enabled = !busy, onClick = { task { accept(repository.discardAndRefresh(kitchen)); message = "Sunucudaki son durum alındı. Daha önce kaydedilmiş işlemler geri alınmadı." } }) { Text("Bekleyenden vazgeç ve yenile") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Özet", "Stoklar", "Haftalık Plan", "Alışveriş", "Üyeler").forEachIndexed { index, title -> FilterChip(tab == index, { tab = index }, label = { Text(title) }) }
        }
        when (tab) {
            0 -> {
                Text("${kitchen.state.stock.count { it.quantity > 0 }} stok kalemi · ${kitchen.state.shopping.size} alışveriş ürünü")
                Text("Bugünün planı", fontWeight = FontWeight.Bold)
                kitchen.state.plans.filter { it.date == LocalDate.now().toString() }.forEach { Text("${it.name} · ${if (it.done) "Yaptım" else "Planlandı"}") }
                Text("Önce tüket", fontWeight = FontWeight.Bold)
                kitchen.state.stock.filter { it.quantity > 0 && it.expiry.isNotEmpty() && it.expiry <= LocalDate.now().plusDays(5).toString() }.sortedBy { it.expiry }.forEach { Text("${it.name} · ${it.expiry} · ${it.quantity} ${it.unit}") }
                Text("Son hareketler", fontWeight = FontWeight.Bold)
                kitchen.activity.forEach { Text("${it.actor}: ${it.description}\n${it.created_at.take(16).replace('T',' ')} UTC", style = MaterialTheme.typography.bodySmall) }
            }
            1, 3 -> {
                val stock = tab == 1
                val bucket = if (stock) "stock" else "shopping"
                Button(enabled = editable, onClick = { itemForm = bucket to null }) { Text(if (stock) "Stok ekle" else "Alışveriş ürünü ekle") }
                val items = if (stock) kitchen.state.stock else kitchen.state.shopping
                if (items.isEmpty()) Text("Bu liste henüz boş.")
                items.forEach { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(item.name, fontWeight = FontWeight.Bold)
                            Text("${item.quantity} ${item.unit}" + if (stock) " · ${item.location}\n${item.expiry.ifBlank { "Tarih girilmedi" }}" else "")
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                TextButton(enabled = editable, onClick = { itemForm = bucket to item }) { Text("Düzenle") }
                                TextButton(enabled = editable, onClick = { confirmation = "${item.name} listeden silinsin mi?" to { mutate("delete_$bucket", obj("id" to item.id.j(), "description" to "${item.name} silindi".j())) } }) { Text("Sil") }
                                if (!stock) TextButton(enabled = editable, onClick = { itemForm = "purchase" to item }) { Text("Aldım → stoğa aktar") }
                            }
                        }
                    }
                }
            }
            2 -> {
                Button(enabled = editable, onClick = { planForm = true }) { Text("Yemek planla") }
                Text("Planlamak stoktan düşmez. Yaptım derken kullanılan miktarları seçip onaylayın.", style = MaterialTheme.typography.bodySmall)
                kitchen.state.plans.sortedBy { it.date }.forEach { plan ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("${plan.date} · ${plan.name}", fontWeight = FontWeight.Bold)
                            if (plan.done) Text("Yaptım ✓") else Row {
                                TextButton(enabled = editable, onClick = { cookPlan = plan }) { Text("Yaptım") }
                                TextButton(enabled = editable, onClick = { confirmation = "${plan.name} planı silinsin mi?" to { mutate("delete_plan", obj("id" to plan.id.j(), "description" to "${plan.name} planı silindi".j())) } }) { Text("Sil") }
                            }
                        }
                    }
                }
            }
            4 -> {
                if (owner) Button(enabled = editable, onClick = { task { invite = api.action("invite", kitchen).jsonObject.getValue("token").jsonPrimitive.content } }) { Text("Davet kodu oluştur") }
                if (invite.isNotBlank()) {
                    Text("Davet 7 gün geçerlidir ve bir kişi tarafından kullanılabilir.")
                    Text(invite)
                    OutlinedButton(onClick = { (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Mutfak daveti", invite)); message = "Davet kodu kopyalandı." }) { Text("Kodu kopyala") }
                }
                kitchen.members.forEach { member ->
                    Row(Modifier.fillMaxWidth()) {
                        Text("${member.name} · ${if (member.role == "owner") "Sahip" else "Üye"}", Modifier.weight(1f))
                        if (member.role != "owner" && (owner || member.id == user?.id)) TextButton(enabled = editable, onClick = {
                            confirmation = "${member.name} bu mutfaktan ayrılsın mı?" to { task {
                                api.action("remove_member", kitchen, obj("user_id" to member.id.j()))
                                if (member.id == user?.id) onBack() else refresh()
                            } }
                        }) { Text(if (member.id == user?.id) "Ayrıl" else "Çıkar") }
                    }
                }
            }
        }
    }
    itemForm?.let { (bucket, existing) ->
        CloudItemDialog(bucket, existing, onDismiss = { itemForm = null }) { item ->
            itemForm = null
            if (bucket == "purchase") mutate("purchase", obj("id" to item.id.j(), "location" to item.location.j(), "expiry" to item.expiry.j(), "description" to "${item.name} alışverişten stoğa aktarıldı".j()))
            else mutate("put_$bucket", obj("item" to cloudJson.encodeToJsonElement(item), "description" to "${item.name} ${if (bucket == "stock") "stoğu" else "alışverişi"} kaydedildi".j()))
        }
    }
    if (planForm) CloudPlanDialog(onDismiss = { planForm = false }) { plan -> planForm = false; mutate("put_plan", obj("item" to cloudJson.encodeToJsonElement(plan), "description" to "${plan.name} planlandı".j())) }
    cookPlan?.let { plan -> CloudCookDialog(plan, kitchen.state.stock, onDismiss = { cookPlan = null }) { uses -> cookPlan = null; mutate("cook", obj("id" to plan.id.j(), "uses" to uses, "description" to "${plan.name} yapıldı; stok güncellendi".j())) } }
    confirmation?.let { (text, action) -> AlertDialog(onDismissRequest = { confirmation = null }, title = { Text("Onayla") }, text = { Text(text) }, confirmButton = { TextButton(onClick = { confirmation = null; action() }) { Text("Onayla") } }, dismissButton = { TextButton(onClick = { confirmation = null }) { Text("Vazgeç") } }) }
}

@Composable private fun CloudItemDialog(bucket: String, existing: CloudItem?, onDismiss: () -> Unit, onSave: (CloudItem) -> Unit) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var quantity by remember { mutableStateOf(existing?.quantity?.toString() ?: "1") }
    var unit by remember { mutableStateOf(existing?.unit ?: "adet") }
    var location by remember { mutableStateOf(existing?.location ?: "Buzdolabı") }
    var expiry by remember { mutableStateOf(existing?.expiry.orEmpty()) }
    val buying = bucket == "purchase"
    val amount = quantity.replace(',', '.').toDoubleOrNull()
    val validDate = expiry.isBlank() || runCatching { LocalDate.parse(expiry) }.isSuccess
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (buying) "Satın alınanı stoğa aktar" else "Ürün bilgileri") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it.take(120) }, enabled = !buying, label = { Text("Ürün adı") })
            OutlinedTextField(quantity, { quantity = it }, enabled = !buying, label = { Text("Miktar") })
            Text("Birim")
            Row(Modifier.horizontalScroll(rememberScrollState())) { listOf("adet","g","kg","ml","l","yemek kaşığı","çay kaşığı","su bardağı").forEach { value -> FilterChip(unit == value, { unit = value }, enabled = !buying, label = { Text(value) }) } }
            if (bucket != "shopping") {
                Text("Saklama yeri")
                Row(Modifier.horizontalScroll(rememberScrollState())) { listOf("Buzdolabı","Dondurucu","Kiler","Diğer").forEach { value -> FilterChip(location == value, { location = value }, label = { Text(value) }) } }
                OutlinedTextField(expiry, { expiry = it }, label = { Text("Son tüketim tarihi (YYYY-AA-GG)") }, isError = !validDate)
            }
        }
    }, confirmButton = { TextButton(enabled = name.isNotBlank() && amount != null && amount.isFinite() && amount > 0 && amount <= 1000000 && validDate, onClick = { onSave(CloudItem(existing?.id ?: java.util.UUID.randomUUID().toString(), name.trim(), amount!!, unit, location, expiry.trim())) }) { Text(if (buying) "Stoğa aktar" else "Kaydet") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } })
}

@Composable private fun CloudPlanDialog(onDismiss: () -> Unit, onSave: (CloudPlan) -> Unit) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getDatabase(context) }
    val recipes by db.recipeDao().observeRecipes().collectAsState(initial = emptyList())
    var name by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Yemek planla") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            OutlinedTextField(name, { name = it.take(120) }, label = { Text("Yemek adı") })
            OutlinedTextField(date, { date = it }, label = { Text("Tarih (YYYY-AA-GG)") })
            Text("Kayıtlı tariflerden seç")
            recipes.filter { name.isBlank() || it.name.contains(name, true) }.take(20).forEach { recipe -> TextButton(onClick = { name = recipe.name }) { Text(recipe.name) } }
        }
    }, confirmButton = { TextButton(enabled = name.isNotBlank() && runCatching { LocalDate.parse(date) }.isSuccess, onClick = { onSave(CloudPlan(name = name.trim(), date = date)) }) { Text("Planla") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } })
}

@Composable private fun CloudCookDialog(plan: CloudPlan, stock: List<CloudItem>, onDismiss: () -> Unit, onSave: (JsonArray) -> Unit) {
    val quantities = remember { mutableStateMapOf<String, String>() }
    var withoutStock by remember { mutableStateOf(false) }
    val selected = stock.filter { quantities[it.id].orEmpty().isNotBlank() }
    val valid = selected.all { val value = quantities[it.id]?.replace(',', '.')?.toDoubleOrNull(); value != null && value.isFinite() && value > 0 && value <= it.quantity }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("${plan.name} · Yaptım") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Yalnızca kullandığınız stoklara miktar yazın. Birimler stok satırındaki birimlerdir. Onaylayınca plan tamamlanır ve miktarlar birlikte düşülür.")
            stock.filter { it.quantity > 0 }.forEach { item ->
                OutlinedTextField(quantities[item.id].orEmpty(), { quantities[item.id] = it }, label = { Text("${item.name} · en çok ${item.quantity} ${item.unit}") }, supportingText = { Text("${item.location} · ${item.expiry.ifBlank { "Tarih yok" }}") })
            }
            if (selected.isEmpty()) Row { Checkbox(withoutStock, { withoutStock = it }); Text("Bu yemek için ortak stok kullanılmadı.") }
            if (!valid) Text("Miktarlar sıfırdan büyük ve mevcut stoktan fazla olmamalı.", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { TextButton(enabled = valid && (selected.isNotEmpty() || withoutStock), onClick = { onSave(JsonArray(selected.map { obj("id" to it.id.j(), "quantity" to quantities.getValue(it.id).replace(',', '.').toDouble().j()) })) }) { Text("Onayla ve stoktan düş") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } })
}
