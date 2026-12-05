package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.local.RestrictedAppEntity
import com.example.ui.screens.AppSelectionScreen
import com.example.ui.theme.LockInTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomTimeInstrumentedTest {
    @get:Rule val compose = createComposeRule()

    @Test fun reopeningFullDayLimitKeepsAll1440Minutes() {
        var saved = -1
        compose.setContent { LockInTheme {
            com.example.ui.components.DigitalClockDisplay(1440, { saved = it })
        } }
        compose.onNodeWithContentDescription("Abrir Relógio").performClick()
        compose.onNodeWithText("CONFIRMAR").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1440, saved) }
    }

    @Test fun clockHourAfter23IsMidnight() {
        var saved: Pair<Int, Int>? = null
        compose.setContent { LockInTheme {
            com.example.ui.components.CmfTimePickerDialog(
                initialHour = 23, initialMinute = 45,
                accentColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                onConfirm = { hour, minute -> saved = hour to minute }, onDismiss = {}
            )
        } }
        compose.onNodeWithText("+1h").performScrollTo().performClick()
        compose.onNodeWithText("CONFIRMAR").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(0 to 45, saved) }
    }

    @Test fun blockingRoutineCanSelectGamesAndExcludesFinancialApps() {
        val game = com.example.ui.screens.SelectableApp("test.fixture.game", "Game QA", true)
        val bank = com.example.ui.screens.SelectableApp("com.nu.production", "Bank QA", false)
        var selected: List<String>? = null
        compose.setContent { LockInTheme {
            com.example.ui.screens.AppExceptionPickerDialog(
                listOf(game, bank), androidx.compose.ui.graphics.Color(0xFFFF5500), {}, {},
                forBlocking = true, onConfirmMultiple = { selected = it })
        } }
        compose.onNodeWithText("Bank QA").assertDoesNotExist()
        compose.onNodeWithText("Game QA").performClick()
        compose.onNodeWithTag("multi_app_picker_confirm").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf(game.packageName), selected) }
    }

    @Test fun focusExceptionsStillRejectGames() {
        var selected: String? = null
        compose.setContent { LockInTheme {
            com.example.ui.screens.AppExceptionPickerDialog(
                listOf(com.example.ui.screens.SelectableApp("test.fixture.game", "Game QA", true)),
                androidx.compose.ui.graphics.Color(0xFFFF5500), {}, { selected = it })
        } }
        compose.onNodeWithText("Game QA").performClick()
        compose.onNodeWithText("PROIBIDO").assertExists()
        compose.runOnIdle { assertEquals(null, selected) }
    }

    @Test fun nonVideoAppSavesTypedLimit() {
        val app = LockInApplication.instance
        val configured = kotlinx.coroutines.runBlocking { app.repository.getAllAppsList().map { it.packageName }.toSet() }
        val pm = app.packageManager
        val candidate = pm.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0).first {
            val pkg = it.activityInfo.packageName
            pkg != app.packageName && pkg !in configured && !pkg.contains("settings") &&
                !com.example.service.AppVideoCategoryHelper.hasVideos(pkg) &&
                !com.example.service.BankingSecurityHelper.isBankingOrFinancialApp(pkg)
        }
        val pkg = candidate.activityInfo.packageName
        val entity = mutableStateOf(RestrictedAppEntity(pkg, candidate.loadLabel(pm).toString(),
            isLimited = true, individualLimitMinutes = 15, individualRemainingSeconds = 900))
        compose.setContent { LockInTheme {
            AppSelectionScreen(listOf(entity.value), onSaveApp = { entity.value = it }, onRemoveApp = {}, onBack = {})
        } }
        compose.onNode(hasSetTextAction()).performTextInput(pkg)
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.waitUntil(10000) { compose.onAllNodesWithText(pkg).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Configurar").performClick()
        compose.onNodeWithText("DIGITAR").performClick()
        compose.onNodeWithTag("custom_time_input_field").performTextReplacement("7")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.onNodeWithText("SALVAR").performClick()
        compose.runOnIdle {
            assertEquals(7, entity.value.individualLimitMinutes)
            assertEquals(420L, entity.value.individualRemainingSeconds)
        }
    }
}
