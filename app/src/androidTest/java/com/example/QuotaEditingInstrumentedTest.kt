package com.example

import android.os.Build
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.RestrictedAppEntity
import com.example.ui.components.FirstVisitHints
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuotaEditingInstrumentedTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<LockInApplication>()
    private val pkg = "com.google.android.youtube"
    private var original: RestrictedAppEntity? = null
    private var scenario: ActivityScenario<MainActivity>? = null
    private var prepared = false
    private val fresh = RestrictedAppEntity(pkg, "YouTube", useAbsoluteTime = false,
        hasVideoContent = true, hasShortVideoContent = true,
        individualLimitMinutes = 60, individualRemainingSeconds = 3600,
        shortVideoLimitMinutes = 20, shortVideoRemainingSeconds = 1200,
        longVideoLimitMinutes = 40, longVideoRemainingSeconds = 2400)

    @Before fun prepare() = runBlocking {
        check(Build.HARDWARE in listOf("ranchu", "goldfish")) { "Use the QA emulator." }
        checkNotNull(app.packageManager.getLaunchIntentForPackage(pkg)) { "Install the YouTube package fixture first." }
        check(!com.example.service.FocusTimeManager.isFocusTimeActive(app))
        original = app.repository.getApp(pkg)
        prepared = true
        if (!app.userPreferences.isRegistered.value) {
            app.userPreferences.setRegistration("QA limites", "Limites-QA-2026!")
        }
        FirstVisitHints.markVisited(app, Screen.DASHBOARD)
        FirstVisitHints.markVisited(app, Screen.APP_SELECTION)
        app.repository.insertOrUpdateApp(fresh)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun restore() = runBlocking {
        if (!prepared) return@runBlocking
        scenario?.close()
        original?.let { app.repository.insertOrUpdateApp(it) } ?: app.repository.deleteApp(pkg)
    }

    @Test fun anAlreadyOpenEditorCannotRefillAnExpiredShortQuota() = runBlocking {
        compose.onNodeWithText("Apps").performClick()
        compose.onNodeWithTag("app_search_input").performTextInput(pkg)
        val label = app.packageManager.getApplicationLabel(app.packageManager.getApplicationInfo(pkg, 0)).toString()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(label).performClick()
        compose.onAllNodesWithText("+")[0].performScrollTo().assertIsDisplayed()

        app.repository.updateApp(fresh.copy(shortVideoRemainingSeconds = 0, individualRemainingSeconds = 2400))
        compose.waitForIdle()
        compose.onAllNodesWithText("+")[0].performScrollTo().performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("Em uso").fetchSemanticsNodes().isNotEmpty() ||
                runBlocking { app.repository.getApp(pkg)!!.shortVideoRemainingSeconds > 0 }
        }
        val saved = app.repository.getApp(pkg)!!
        assertEquals("Editing must not bypass the exhausted Shorts quota", 0L, saved.shortVideoRemainingSeconds)
        assertEquals(20, saved.shortVideoLimitMinutes)
        assertEquals("Long videos must retain their independent allowance", 2400L, saved.longVideoRemainingSeconds)
        assertEquals(40, saved.longVideoLimitMinutes)
    }
}
