package com.example

import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ui.components.FirstVisitHints
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class NavigationResponseInstrumentedTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun tabsOpenFromTheDock() {
        check(Build.HARDWARE in listOf("ranchu", "goldfish")) { "Use the QA emulator." }
        val app = ApplicationProvider.getApplicationContext<LockInApplication>()
        check(app.userPreferences.isRegistered.value) { "Prepare the QA account first." }
        check(!com.example.service.FocusTimeManager.isFocusTimeActive(app))
        Screen.values().forEach { FirstVisitHints.markVisited(app, it) }
        val measurements = mutableListOf<String>()
        ActivityScenario.launch(MainActivity::class.java).use {
            fun open(tab: String, content: String) {
                val started = SystemClock.elapsedRealtime()
                compose.onNodeWithTag("dock_nav_$tab").performClick()
                compose.waitUntil(15_000) { compose.onAllNodesWithTag(content).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag(content).assertIsDisplayed()
                measurements += "$tab: ${SystemClock.elapsedRealtime() - started} ms"
            }
            repeat(2) {
                open("apps", "app_search_input")
                open("status", "stats_content")
                open("lock_routines", "focus_content")
                open("settings", "settings_content")
                open("dashboard", "dashboard_time_card")
            }
        }
        val version = app.packageManager.getPackageInfo(app.packageName, 0).versionName
        File(app.getExternalFilesDir(null), "navigation-response-$version.txt").writeText(measurements.joinToString("\n"))
    }
}
