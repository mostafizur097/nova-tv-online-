package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppLanguage
import com.example.model.Channel
import com.example.model.ThemeMode
import com.example.repository.PreferencesRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.NovaTvTheme
import com.example.utils.LocaleHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUpFirebase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(context)
            if (initialized == null) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setApplicationId("1:000000000000:android:0000000000000000")
                        .setApiKey("test-api-key")
                        .setProjectId("novatv-test-project")
                        .build()
                )
            }
        }
    }

    @Test
    fun `read string resources in English and Bengali`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("NOVA TV", context.getString(R.string.app_name))
        assertEquals("Home", context.getString(R.string.nav_home))

        val bnContext = LocaleHelper.wrapContext(context, AppLanguage.BENGALI)
        assertEquals("হোম", bnContext.getString(R.string.nav_home))
        assertEquals("বাংলাদেশ টিভি", bnContext.getString(R.string.section_bangladesh))
    }

    @Test
    fun `preferences repository persists theme, language, history, and imported channels`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesRepository(context)

        prefs.setThemeMode(ThemeMode.LIGHT)
        prefs.setLanguage(AppLanguage.BENGALI)
        assertEquals(ThemeMode.LIGHT, prefs.getThemeMode())
        assertEquals(AppLanguage.BENGALI, prefs.getLanguage())

        val favs = prefs.toggleLocalFavorite("ch_1")
        assertTrue("ch_1" in favs)

        val history = prefs.recordLocalHistory("ch_1")
        assertEquals(listOf("ch_1"), history)

        prefs.saveLocalImportedChannels(
            listOf(
                Channel(
                    id = "imp_1",
                    name = "Test Public Stream",
                    streamUrl = "https://example.com/live.m3u8"
                )
            )
        )
        assertEquals(1, prefs.getLocalImportedChannels().size)
        prefs.clearLocalHistory()
        assertTrue(prefs.getLocalHistoryIds().isEmpty())
    }

    @Test
    fun `auth screen renders and supports guest continuation`() {
        var guestClicked = false
        composeTestRule.setContent {
            NovaTvTheme(themeMode = ThemeMode.DARK) {
                AuthScreen(
                    onAuthSuccess = {},
                    onContinueAsGuest = { guestClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("continue_guest_button").assertIsDisplayed().performClick()
        assertTrue(guestClicked)
    }

    @Test
    fun `main activity creates cleanly across lifecycle`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start()
        val activity = controller.get()
        assertEquals("NOVA TV", activity.getString(R.string.app_name))
        controller.stop().destroy()
    }
}
