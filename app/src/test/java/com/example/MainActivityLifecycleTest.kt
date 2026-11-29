package com.example

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityLifecycleTest {
    @Test fun returningToLockInStopsTheOtherApplicationsTimer() {
        val manager = com.example.service.LimitTimerManager
        @Suppress("UNCHECKED_CAST")
        val state = manager.javaClass.getDeclaredField("_sessionState").apply { isAccessible = true }
            .get(manager) as kotlinx.coroutines.flow.MutableStateFlow<com.example.service.ActiveSessionState>
        state.value = com.example.service.ActiveSessionState(isRunning = true, packageName = "test.background", remainingSeconds = 60)
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup().visible()
            assertFalse(manager.sessionState.value.isRunning)
        }
    }
    @Test fun opensRecreatesAndClosesWithoutLosingActivity() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup().visible()
            assertFalse(controller.get().isFinishing)
            controller.recreate()
            assertFalse(controller.get().isFinishing)
        }
    }
}
