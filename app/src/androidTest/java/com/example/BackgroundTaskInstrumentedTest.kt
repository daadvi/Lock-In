package com.example

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
    @Test fun sleepingPreservesTheBudgetAndUnlockingResumesCounting() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<LockInApplication>()
        val pkg = "test.background.sleep"
        fun shell(command: String) {
            ParcelFileDescriptor.AutoCloseInputStream(
                InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
            ).use { it.readBytes() }
        }
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        app.repository.insertOrUpdateApp(RestrictedAppEntity(pkg, "Sleep QA",
            individualLimitMinutes = 1, individualRemainingSeconds = 8))
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            withTimeout(10000) {
                while (FloatingIslandService.instance == null || !LimitTimerManager.isPackageMonitored(pkg)) delay(50)
            }
            // MainActivity intentionally stops app timers when it resumes after unlocking.
            scenario.onActivity { it.finishAndRemoveTask() }
            withTimeout(10000) { while (FloatingIslandService.isLockInInForeground) delay(50) }
            LimitTimerManager.onAppForegroundChanged(app, pkg, false, isPictureInPicture = true)
            withTimeout(10000) { while (!LimitTimerManager.sessionState.value.isRunning) delay(50) }
            shell("input keyevent KEYCODE_SLEEP")
            withTimeout(5000) { while (LimitTimerManager.sessionState.value.isRunning) delay(50) }
            delay(500)
            val sleepingBudget = app.repository.getApp(pkg)!!.individualRemainingSeconds
            assertTrue(sleepingBudget in 1..8)
            // A delayed PiP/foreground callback must not restart monitoring behind the lock screen.
            LimitTimerManager.onAppForegroundChanged(app, pkg, false, isPictureInPicture = true)
            delay(10000)
            assertFalse(LimitTimerManager.sessionState.value.isRunning)
            assertEquals(sleepingBudget, app.repository.getApp(pkg)!!.individualRemainingSeconds)
            assertFalse(app.repository.getApp(pkg)!!.isBlocked)
            shell("input keyevent KEYCODE_WAKEUP")
            shell("wm dismiss-keyguard")
            withTimeout(5000) { while (!LimitTimerManager.isDeviceInUse(app)) delay(50) }
            LimitTimerManager.onAppForegroundChanged(app, pkg, false, isPictureInPicture = true)
            withTimeout(10000) { while (!LimitTimerManager.sessionState.value.isRunning) delay(50) }
            assertEquals(sleepingBudget, LimitTimerManager.sessionState.value.remainingSeconds)
            withTimeout(5000) {
                while (LimitTimerManager.sessionState.value.remainingSeconds >= sleepingBudget) delay(50)
            }
        } finally {
            shell("input keyevent KEYCODE_WAKEUP")
            shell("wm dismiss-keyguard")
            LimitTimerManager.stopTimer(app)
            scenario.close()
            app.repository.deleteApp(pkg)
        }
    }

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
