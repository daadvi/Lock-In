package com.example.service

import android.app.KeyguardManager
import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import androidx.room.withTransaction
import com.example.LockInApplication
import com.example.data.local.RestrictedAppEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScreenOffTimerTest {
    private val app get() = LockInApplication.instance
    private val pkg = "test.screen.off"
    private val power get() = shadowOf(app.getSystemService(PowerManager::class.java))
    private val keyguard get() = shadowOf(app.getSystemService(KeyguardManager::class.java))

    @Before fun awake() {
        power.setIsInteractive(true)
        keyguard.setKeyguardLocked(false)
    }

    @After fun cleanup() = runBlocking {
        LimitTimerManager.stopTimer(app)
        awaitJob("pendingStopSaveJob")
        app.repository.deleteApp(pkg)
        awake()
    }

    private suspend fun awaitJob(name: String) {
        val job = LimitTimerManager.javaClass.getDeclaredField(name).apply { isAccessible = true }
            .get(LimitTimerManager) as? Job
        withTimeout(5000) { job?.join() }
    }

    private suspend fun seed(split: Boolean = false) {
        app.repository.insertOrUpdateApp(RestrictedAppEntity(pkg, "Screen QA",
            individualRemainingSeconds = 60, useAbsoluteTime = !split,
            shortVideoRemainingSeconds = 60, longVideoRemainingSeconds = 120))
        withTimeout(15000) { while (!LimitTimerManager.isPackageMonitored(pkg)) delay(10) }
    }

    private suspend fun start(short: Boolean = false) {
        LimitTimerManager.onAppForegroundChanged(app, pkg, short, isPictureInPicture = true)
        awaitJob("currentSwitchJob")
    }

    @Test fun foregroundEventsCannotStartATimerWithTheScreenOff() = runBlocking {
        seed()
        power.setIsInteractive(false)
        start()
        assertFalse("A late foreground event must not restart the timer while asleep",
            LimitTimerManager.sessionState.value.isRunning)
    }

    @Test fun lightingTheLockScreenDoesNotStartCounting() = runBlocking {
        seed()
        keyguard.setKeyguardLocked(true)
        start()
        assertFalse(LimitTimerManager.sessionState.value.isRunning)
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun screenOffDuringDatabaseLoadingCancelsThePendingSession() = runBlocking {
        seed()
        val transactionStarted = CompletableDeferred<Unit>()
        val releaseTransaction = CompletableDeferred<Unit>()
        val transaction = launch(Dispatchers.IO) {
            app.database.withTransaction {
                transactionStarted.complete(Unit)
                releaseTransaction.await()
            }
        }
        try {
            withTimeout(5000) { transactionStarted.await() }
            synchronized(LimitTimerManager) {
                LimitTimerManager.onAppForegroundChanged(app, pkg, false, isPictureInPicture = true)
                power.setIsInteractive(false)
            }
        } finally {
            releaseTransaction.complete(Unit)
        }
        transaction.join()
        awaitJob("currentSwitchJob")
        assertFalse(LimitTimerManager.sessionState.value.isRunning)
        awake()
        start()
        assertTrue("The discarded window must not prevent resuming after unlock",
            LimitTimerManager.sessionState.value.isRunning)
    }

    @Test fun totalScreenTimeDoesNotCountTheLitLockScreen() = runBlocking {
        keyguard.setKeyguardLocked(true)
        ScreenTimeManager.setLimitMinutes(app, 1)
        try {
            val before = ScreenTimeManager.remainingSecondsFlow.value
            delay(1500)
            assertEquals(before, ScreenTimeManager.remainingSecondsFlow.value)
            keyguard.setKeyguardLocked(false)
            withTimeout(5000) {
                while (ScreenTimeManager.remainingSecondsFlow.value >= before) delay(10)
            }
        } finally {
            ScreenTimeManager.setEnabled(app, false)
        }
    }

    @Test fun delayedScreenOffDoesNotChargeSleepAndUnlockStartsAFreshInterval() = runBlocking {
        seed()
        start()
        assertTrue(LimitTimerManager.sessionState.value.isRunning)
        power.setIsInteractive(false)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(5))
        ScreenLockReceiver().onReceive(app, Intent(Intent.ACTION_SCREEN_OFF))
        awaitJob("pendingStopSaveJob")
        assertEquals(60L, app.repository.getApp(pkg)!!.individualRemainingSeconds)
        assertFalse(app.repository.getApp(pkg)!!.isBlocked)
        assertNull(shadowOf(app).nextStartedActivity)
        awake()
        start()
        assertEquals(60L, LimitTimerManager.sessionState.value.remainingSeconds)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
        LimitTimerManager.stopTimer(app)
        awaitJob("pendingStopSaveJob")
        assertEquals(58L, app.repository.getApp(pkg)!!.individualRemainingSeconds)
    }

    @Test fun tickerStopsEvenWhenTheScreenOffBroadcastIsMissing() = runBlocking {
        seed()
        start()
        power.setIsInteractive(false)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(5))
        withTimeout(5000) { while (LimitTimerManager.sessionState.value.isRunning) delay(10) }
        awaitJob("pendingStopSaveJob")
        assertEquals(60L, app.repository.getApp(pkg)!!.individualRemainingSeconds)
        assertFalse(app.repository.getApp(pkg)!!.isBlocked)
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun bothVideoQuotasSurviveSleep() = runBlocking {
        seed(split = true)
        for (short in listOf(true, false)) {
            awake()
            start(short)
            assertTrue(LimitTimerManager.sessionState.value.isRunning)
            power.setIsInteractive(false)
            ShadowSystemClock.advanceBy(Duration.ofMinutes(5))
            ScreenLockReceiver().onReceive(app, Intent(Intent.ACTION_SCREEN_OFF))
            awaitJob("pendingStopSaveJob")
            val saved = app.repository.getApp(pkg)!!
            assertEquals(60L, saved.shortVideoRemainingSeconds)
            assertEquals(120L, saved.longVideoRemainingSeconds)
            assertFalse(saved.isBlocked)
        }
    }

    @Test fun islandReceiverStopsCountingWithoutTheAccessibilityService() = runBlocking {
        seed()
        val controller = Robolectric.buildService(FloatingIslandService::class.java).create()
        try {
            assertNull(LockInAccessibilityService.instance)
            start()
            assertTrue(LimitTimerManager.sessionState.value.isRunning)
            power.setIsInteractive(false)
            app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(LimitTimerManager.sessionState.value.isRunning)
        } finally {
            controller.destroy()
        }
    }
}
