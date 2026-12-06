package com.example

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.RestrictedAppEntity
import com.example.ui.components.AppBottomDock
import com.example.ui.components.AppWidgetCard
import com.example.ui.components.AccentColorPalette
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.LockInTheme
import com.example.ui.theme.LockInDesign
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ApprovedDesignInstrumentedTest {
    @get:Rule val compose = createComposeRule()
    private val samples = listOf(
        RestrictedAppEntity("com.google.android.youtube", "YouTube", individualLimitMinutes = 40, individualRemainingSeconds = 1080),
        RestrictedAppEntity("com.instagram.android", "Instagram", individualLimitMinutes = 20, individualRemainingSeconds = 720)
    )

    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        val windows = ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand("dumpsys window")
        ).bufferedReader().use { it.readText() }
        val focus = windows.lineSequence().firstOrNull { it.contains("mCurrentFocus=") }
        assertTrue("Unexpected window over the design capture: $focus",
            focus?.contains(instrumentation.targetContext.packageName) == true && focus.contains("ComponentActivity"))
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        File(instrumentation.targetContext.getExternalFilesDir(null), "approved-$name.png").outputStream().use {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
    }

    @Test fun prepareEmulatorForManualAudit() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(android.os.Build.HARDWARE in listOf("ranchu", "goldfish")) {
            "This fixture must only run on an emulator."
        }
        com.example.service.ScreenTimeManager.setLimitMinutes(context, 120)
        com.example.service.ScreenTimeManager.resetScreenTimeNow(context)
        LockInApplication.instance.userPreferences.setThemeMode("LIGHT")
        LockInApplication.instance.userPreferences.setTextColorHex("#FF5500")
    }

    @Test fun homeMatchesApprovedHierarchyInBothThemesAndKeepsActions() {
        com.example.service.StreakManager.getStreak(InstrumentationRegistry.getInstrumentation().targetContext)
        com.example.service.StreakManager.dismissStreakCelebration()
        var theme by mutableStateOf("LIGHT")
        var destination: Screen? = null
        compose.setContent {
            LockInTheme(themeMode = theme) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f)) {
                        DashboardScreen("Design QA", 120, 5040, 24, false, samples, emptyList(),
                            onNavigateToApps = { destination = Screen.APP_SELECTION },
                            onNavigateToLimits = { destination = Screen.CLOCK_LIMIT },
                            onNavigateToWebsites = { destination = Screen.WEB_LINKS },
                            onNavigateToStyling = { destination = Screen.STYLING },
                            onNavigateToResetSettings = { destination = Screen.RESET_SETTINGS },
                            onNavigateToPermissions = { destination = Screen.PERMISSIONS },
                            onNavigateToStatistics = { destination = Screen.STATISTICS },
                            onNavigateToFocusTime = { destination = Screen.FOCUS_TIME },
                            onUpdateAppEntity = {})
                    }
                    AppBottomDock(Screen.DASHBOARD, MaterialTheme.colorScheme.primary, { destination = it },
                        Modifier.padding(LockInDesign.dockInset))
                }
            }
        }
        compose.onNodeWithTag("dashboard_time_card").assertIsDisplayed()
        compose.onNodeWithTag("dashboard_focus_card").assertIsDisplayed()
        compose.onNodeWithTag("dashboard_adherence_card").assertIsDisplayed()
        compose.onNodeWithText("Design QA").assertDoesNotExist()
        val focus = compose.onNodeWithTag("dashboard_focus_card").fetchSemanticsNode().boundsInRoot
        val adherence = compose.onNodeWithTag("dashboard_adherence_card").fetchSemanticsNode().boundsInRoot
        assertEquals(focus.top, adherence.top, 1f)
        assertTrue(focus.right < adherence.left)
        val youtube = compose.onNodeWithTag("app_widget_com.google.android.youtube").fetchSemanticsNode().boundsInRoot
        val instagram = compose.onNodeWithTag("app_widget_com.instagram.android").fetchSemanticsNode().boundsInRoot
        assertEquals(youtube.top, instagram.top, 1f)
        assertTrue(youtube.right < instagram.left)
        assertTrue(youtube.top > focus.bottom)
        capture("home-light")
        compose.runOnIdle { theme = "DARK" }
        compose.waitForIdle()
        capture("home-dark")
        compose.onNodeWithTag("dashboard_focus_card").performClick()
        compose.runOnIdle { assertEquals(Screen.FOCUS_TIME, destination) }
        compose.onNodeWithTag("dashboard_adherence_card").performClick()
        compose.runOnIdle { assertEquals(Screen.STATISTICS, destination) }
        compose.onNodeWithTag("dashboard_adjust_limit").performClick()
        compose.onNodeWithText("TEMPO DE TELA & RESET").assertIsDisplayed()
        compose.onNodeWithText("CANCELAR").performClick()
        compose.onNodeWithTag("app_widget_com.google.android.youtube").performClick()
        compose.onNodeWithText("LIMITE EM ANDAMENTO • MODIFICAÇÃO BLOQUEADA").assertIsDisplayed()
        compose.onNodeWithText("ENTENDIDO").performClick()
        compose.onNodeWithTag("dashboard_statistics_button").performClick()
        compose.runOnIdle { assertEquals(Screen.STATISTICS, destination) }
        compose.onNodeWithContentDescription("Central de permissões").performClick()
        compose.runOnIdle { assertEquals(Screen.PERMISSIONS, destination) }
    }

    @Test fun dockKeepsSixDestinationsAndSettingsSubpageSelection() {
        var destination: Screen? = null
        compose.setContent { LockInTheme(themeMode = "DARK") {
            AppBottomDock(Screen.STYLING, MaterialTheme.colorScheme.primary, { destination = it })
        } }
        compose.onNodeWithTag("dock_nav_settings").assertIsSelected()
        listOf("dashboard" to Screen.DASHBOARD, "lock_routines" to Screen.FOCUS_TIME,
            "status" to Screen.STATISTICS, "friends" to Screen.FRIENDS_PANEL,
            "apps" to Screen.APP_SELECTION, "settings" to Screen.SETTINGS).forEach { (tag, screen) ->
            compose.onNodeWithTag("dock_nav_$tag").performClick()
            compose.runOnIdle { assertEquals(screen, destination) }
        }
    }

    @Test fun exhaustedShortQuotaStillDisplaysLongVideoBalance() {
        val video = RestrictedAppEntity("test.video", "Vídeos", useAbsoluteTime = false,
            hasShortVideoContent = true, hasVideoContent = true,
            shortVideoLimitMinutes = 20, shortVideoRemainingSeconds = 0,
            longVideoLimitMinutes = 40, longVideoRemainingSeconds = 540)
        compose.setContent { LockInTheme {
            AppWidgetCard(video, MaterialTheme.colorScheme.primary, {}, Modifier.fillMaxWidth())
        } }
        compose.onNodeWithText("9 min").assertIsDisplayed()
        compose.onNodeWithText("Esgotado").assertDoesNotExist()
    }

    @Test fun paletteUsesExistingSavedColorCallbacks() {
        var saved = "#FF5500"
        compose.setContent { LockInTheme { AccentColorPalette(saved) { saved = it } } }
        compose.onNodeWithTag("accent_Azul").performClick()
        compose.runOnIdle { assertEquals("#3468D4", saved) }
    }
}
