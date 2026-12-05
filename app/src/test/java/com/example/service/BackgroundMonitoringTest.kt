package com.example.service

import android.app.Service
import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackgroundMonitoringTest {
    @Test fun floatingOverlayWindowDoesNotTakeOwnershipOfTheMonitoredApp() {
        val controller = Robolectric.buildService(LockInAccessibilityService::class.java).create()
        val service = controller.get()
        @Suppress("UNCHECKED_CAST")
        val state = LimitTimerManager.javaClass.getDeclaredField("_sessionState").apply { isAccessible = true }
            .get(LimitTimerManager) as kotlinx.coroutines.flow.MutableStateFlow<ActiveSessionState>
        state.value = ActiveSessionState(isRunning = true, packageName = "com.google.android.youtube", remainingSeconds = 60)
        val event = android.view.accessibility.AccessibilityEvent.obtain(
            android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
            packageName = service.packageName
            className = "android.widget.LinearLayout"
        }
        try {
            service.onAccessibilityEvent(event)
            assertTrue(state.value.isRunning)
            assertEquals("com.google.android.youtube", state.value.packageName)
        } finally {
            event.recycle()
            LimitTimerManager.stopTimer(service)
            controller.destroy()
        }
    }

    @Test fun removingTheTaskKeepsTheMonitorAndClearsTheActivityVisibility() {
        val controller = Robolectric.buildService(FloatingIslandService::class.java).create()
        val service = controller.get()
        try {
            FloatingIslandService.setLockInInForeground(true)
            service.onTaskRemoved(Intent(service, com.example.MainActivity::class.java))
            assertFalse(FloatingIslandService.isLockInInForeground)
            assertFalse(shadowOf(service).isStoppedBySelf)
            assertSame(service, FloatingIslandService.instance)
        } finally { controller.destroy() }
    }

    @Test fun systemRestartRetainsStickyMonitoringWithoutOpeningTheActivity() {
        val controller = Robolectric.buildService(FloatingIslandService::class.java).create()
        val service = controller.get()
        try {
            FloatingIslandService.setLockInInForeground(true)
            assertEquals(Service.START_STICKY, service.onStartCommand(null, 0, 1))
            assertFalse(FloatingIslandService.isLockInInForeground)
            assertFalse(shadowOf(service).isStoppedBySelf)
            assertNull(shadowOf(com.example.LockInApplication.instance).nextStartedActivity)
        } finally { controller.destroy() }
    }
}
