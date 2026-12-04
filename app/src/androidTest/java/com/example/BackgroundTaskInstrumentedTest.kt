package com.example

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.local.RestrictedAppEntity
import com.example.service.FloatingIslandService
import com.example.service.LimitTimerManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackgroundTaskInstrumentedTest {
    @Test fun removingTheMainTaskPreservesTheServiceAndTimer() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<LockInApplication>()
        val pkg = "test.background.lifecycle"
        app.repository.insertOrUpdateApp(RestrictedAppEntity(pkg, "Background QA",
            individualLimitMinutes = 5, individualRemainingSeconds = 300))
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            withTimeout(10000) {
                while (FloatingIslandService.instance == null || !LimitTimerManager.isPackageMonitored(pkg)) delay(50)
            }
            scenario.onActivity { it.finishAndRemoveTask() }
            val tasks = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            withTimeout(10000) {
                while (FloatingIslandService.isLockInInForeground ||
                    tasks.appTasks.any { it.taskInfo.baseActivity?.className == MainActivity::class.java.name }) delay(50)
            }
            assertNotNull(FloatingIslandService.instance)
            assertFalse(FloatingIslandService.isLockInInForeground)
            // A synthetic PiP session exercises the background clock without opening another app.
            LimitTimerManager.onAppForegroundChanged(app, pkg, false, isPictureInPicture = true)
            withTimeout(10000) {
                while (!LimitTimerManager.sessionState.value.isRunning) delay(50)
            }
            val before = LimitTimerManager.sessionState.value.remainingSeconds
            withTimeout(10000) {
                while (LimitTimerManager.sessionState.value.remainingSeconds >= before) delay(50)
            }
            assertNotNull(FloatingIslandService.instance)
            assertEquals(pkg, LimitTimerManager.sessionState.value.packageName)
        } finally {
            LimitTimerManager.stopTimer(app)
            scenario.close()
            app.repository.deleteApp(pkg)
        }
    }
}
