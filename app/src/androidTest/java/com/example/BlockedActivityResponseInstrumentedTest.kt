package com.example

import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BlockedActivityResponseInstrumentedTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun repeatedScreenTimeIntentsKeepTheLockResponsive() {
        check(Build.HARDWARE in listOf("ranchu", "goldfish")) { "Use the QA emulator." }
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(app, BlockedActivity::class.java).apply {
            putExtra(BlockedActivity.EXTRA_PACKAGE_NAME, app.packageName)
            putExtra(BlockedActivity.EXTRA_APP_NAME, "Tempo de tela")
            putExtra(BlockedActivity.EXTRA_IS_DEPLETED_LIMIT, true)
        }
        ActivityScenario.launch<BlockedActivity>(intent).use { activity ->
            repeat(5) {
                val started = SystemClock.elapsedRealtime()
                activity.onActivity {
                    InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, Intent(intent))
                }
                assertTrue("Repeated lock intents must not scan packages on the UI thread",
                    SystemClock.elapsedRealtime() - started < 2000L)
                compose.onNodeWithTag("blocked_go_home_button").assertIsDisplayed()
                compose.onNodeWithTag("blocked_uninstall_button").assertDoesNotExist()
            }
            compose.onNodeWithTag("blocked_go_home_button").performClick()
        }
    }
}
