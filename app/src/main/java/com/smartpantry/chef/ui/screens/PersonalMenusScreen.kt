package com.smartpantry.chef.ui.screens
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import coil3.compose.rememberAsyncImagePainter
import com.smartpantry.chef.data.*
import org.json.JSONObject

internal data class SavedMenu(val collectionId:String,val menu:ReadyMenu,val cover:String?)
private val types = linkedMapOf("Kahvaltı" to "kahvalti","Akşam" to "aksam","Misafir" to "misafir","Çay Saati" to "cay","Gün Menüsü" to "gun","Doğum Günü" to "dogum")
@Composable internal fun rememberSavedMenus(context:Context):List<SavedMenu> {
    val prefs=remember(context){context.getSharedPreferences("user_created_menus",Context.MODE_PRIVATE)}
    fun read()=prefs.all.entries.mapNotNull { (key, raw) -> runCatching {
        val j=JSONObject(raw as String)
        val type=when(j.getString("type")){"Misafir menüsü"->"Misafir";"Günlük menü"->"Gün Menüsü";"Kahvaltı menüsü"->"Kahvaltı";"Özel gün menüsü"->"Doğum Günü";else->j.getString("type")}
        val id=types[type] ?: error("Unknown menu")
        val rows=j.getJSONArray("dishes")
        SavedMenu(id,ReadyMenu(j.getString("name"),j.optInt("people").toString()+" kişilik",(0 until rows.length()).map { i -> rows.getJSONObject(i).let { MenuDish(it.getString("role"),it.getString("name"),it.optInt("recipeId").takeIf { id -> id > 0 }) } },stableId=key),if(j.isNull("cover")) null else j.optString("cover"))
    }.getOrNull() }
    var menus by remember(prefs){mutableStateOf(read())}
    DisposableEffect(prefs){
        val listener=SharedPreferences.OnSharedPreferenceChangeListener { _,_->menus=read() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return menus
}
@Composable fun PersonalMenusScreen(onBack:()->Unit,onRecipeClick:(Recipe)->Unit){
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var savedOnly by rememberSaveable { mutableStateOf(false) }
    val context=LocalContext.current
    val saved=rememberSavedMenus(context)
    val db=remember(context){AppDatabase.getDatabase(context)}
    val recipes by db.recipeDao().observeRecipes().collectAsState(initial=emptyList())
    if(chosen!=null){ReadyMenusScreen(chosen!!,{chosen=null},onRecipeClick,personalOnly=!savedOnly, savedOnly=savedOnly);return}
    androidx.activity.compose.BackHandler(onBack=onBack)
    Column(Modifier.fillMaxSize().background(Color(0xFFFFF8F2)).verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        TextButton(onClick=onBack){Text("← Geri",color=Color(0xFFC77932))}
        Text("Özel Menülerim",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=Color(0xFF38231B))
        Text("Her sofraya ayrı bir hikâye.",color=Color(0xFF92735D),fontSize=13.sp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(selected=!savedOnly,onClick={savedOnly=false},label={Text("Oluşturduklarım")},modifier=Modifier.weight(1f))
            FilterChip(selected=savedOnly,onClick={savedOnly=true},label={Text("Kaydettiklerim")},modifier=Modifier.weight(1f))
        }
        Spacer(Modifier.height(4.dp))
        types.entries.toList().chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                pair.forEach { (type,id) ->
                    val collection=CuratedMenus.collections.first { it.id==id }
                    val photoId = when(id) {
                        "kahvalti" -> 23996505
                        "aksam" -> 5718029
                        "misafir" -> 5591223
                        "cay" -> 27152310
                        "gun" -> 15028374
                        "dogum" -> 17637172
                        else -> null
                    }
                    val cover = photoId?.let { "https://images.pexels.com/photos/$it/pexels-photo-$it.jpeg?auto=compress&cs=tinysrgb&w=800" }
                    Card(onClick={chosen=id},modifier=Modifier.weight(1f),shape=RoundedCornerShape(18.dp),elevation=CardDefaults.cardElevation(defaultElevation=3.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFFFFFCF8))){
                        if(cover!=null) Image(rememberAsyncImagePainter(cover),type,Modifier.fillMaxWidth().height(120.dp),contentScale=ContentScale.Crop)
                        else Box(Modifier.fillMaxWidth().height(110.dp),contentAlignment=androidx.compose.ui.Alignment.Center){Text(collection.emoji,style=MaterialTheme.typography.headlineLarge)}
                        Column(Modifier.padding(start=12.dp,end=12.dp,bottom=14.dp,top=3.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Text(collection.title,fontWeight=FontWeight.Bold,color=Color(0xFF38231B),fontSize=14.sp);Text(if(savedOnly) "Kaydedilen menüler" else "${saved.count{it.collectionId==id}} menü",color=Color(0xFFB87539),fontSize=12.sp)}
                    }
                }
            }
        }
    }
}
