package com.smartpantry.chef

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.smartpantry.chef.data.remote.SupabaseProvider
import com.smartpantry.chef.ui.screens.CloudHubScreen
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class CloudAccountUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun signsInThroughFormOpensSharedKitchensAndLogsOut() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fixture = File(context.noBackupFilesDir, "cloud-test-accounts.json")
        assumeTrue(fixture.exists())
        val account = Json.parseToJsonElement(fixture.readText()).jsonArray[0].jsonObject
        val api = SupabaseProvider.get(context)
        runBlocking { api.signOut() }
        try {
            compose.setContent { MaterialTheme { CloudHubScreen(onBack = {}) } }
            compose.onNodeWithText("E-posta").performTextInput(account.getValue("email").jsonPrimitive.content)
            compose.onNodeWithText("Şifre", substring = false).performTextInput(account.getValue("password").jsonPrimitive.content)
            compose.onAllNodesWithText("Giriş yap", substring = false).onLast().performScrollTo().performClick()
            compose.waitUntil(30000) { api.user.value != null }
            compose.onNodeWithText("Ortak mutfak", substring = false).performClick()
            compose.onNodeWithText("Ortak mutfaklarım").assertExists()
            val kitchenName = "UI mutfak ${java.util.UUID.randomUUID().toString().take(8)}"
            compose.onNodeWithText("Yeni mutfağın adı").performScrollTo().performTextInput(kitchenName)
            compose.onNodeWithText("Ortak mutfak oluştur").performScrollTo().performClick()
            compose.waitUntil(30000) { compose.onAllNodesWithText("← Mutfaklarım").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Stoklar", substring = false).performClick()
            compose.onNodeWithText("Stok ekle").performScrollTo().performClick()
            compose.onNodeWithText("Ürün adı").performTextInput("UI pirinç")
            compose.onNodeWithText("Miktar").performTextReplacement("250")
            compose.onNodeWithText("g", substring = false).performClick()
            compose.onNodeWithText("Kaydet", substring = false).performClick()
            compose.waitUntil(30000) { compose.onAllNodesWithText("UI pirinç", substring = false).fetchSemanticsNodes().isNotEmpty() }
            val shared = runBlocking { api.kitchens().single { it.name == kitchenName } }
            assertEquals(250.0, runBlocking { api.snapshot(shared.id).state.stock.single().quantity }, 0.001)
            compose.onNodeWithText("Haftalık Plan", substring = false).performClick()
            compose.onNodeWithText("Yemek planla", substring = false).performScrollTo().performClick()
            compose.onNodeWithText("Yemek adı").performTextInput("UI pilav")
            compose.onNodeWithText("Planla", substring = false).performClick()
            compose.waitUntil(30000) { compose.onAllNodesWithText("Yaptım", substring = false).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Yaptım", substring = false).performScrollTo().performClick()
            compose.onNodeWithText("UI pirinç · en çok 250.0 g").performTextInput("50")
            compose.onNodeWithText("Onayla ve stoktan düş").performClick()
            compose.waitUntil(30000) { compose.onAllNodesWithText("Yaptım ✓").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(200.0, runBlocking { api.snapshot(shared.id).state.stock.single().quantity }, 0.001)
            compose.onNodeWithText("Hesabım", substring = false).performClick()
            compose.onNodeWithText("Çıkış yap").performScrollTo().performClick()
            compose.waitUntil(30000) { api.user.value == null }
            compose.onNodeWithText("Ortak özellikler için giriş yapın").assertExists()
        } finally { runBlocking { api.signOut() } }
    }
}
