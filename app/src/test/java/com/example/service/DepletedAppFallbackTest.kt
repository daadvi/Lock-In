package com.example.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [FocusAccessibilityServiceShadow::class])
class DepletedAppFallbackTest {
    @Suppress("UNCHECKED_CAST")
    private fun stateFlow() = LimitTimerManager.javaClass.getDeclaredField("_sessionState")
        .apply { isAccessible = true }
        .get(LimitTimerManager) as MutableStateFlow<ActiveSessionState>

    private fun setWindow(service: LockInAccessibilityService, pkg: String) {
        val root = AccessibilityNodeInfo.obtain().apply { packageName = pkg }
        AccessibilityNodeInfo::class.java.getDeclaredMethod("setSealed", Boolean::class.javaPrimitiveType)
            .invoke(root, true)
        shadowOf(service).setRootInActiveWindow(root)
    }

    @Test fun failedBlockScreenEjectsOnlyTheDepletedVisibleApp() {
        val controller = Robolectric.buildService(LockInAccessibilityService::class.java).create()
        val service = controller.get()
        val state = stateFlow()
        val original = state.value
        val pkg = "com.instagram.android"
        try {
            state.value = ActiveSessionState(packageName = pkg, isBlocked = true)
            setWindow(service, "com.whatsapp")
            service.ejectDepletedAppIfBlockScreenDidNotOpen(pkg)
            shadowOf(service.eventHandler.looper).idleFor(450, TimeUnit.MILLISECONDS)
            assertEquals(0, shadowOf(service).globalActionsPerformed.count { it == AccessibilityService.GLOBAL_ACTION_HOME })

            setWindow(service, pkg)
            service.ejectDepletedAppIfBlockScreenDidNotOpen(pkg)
            shadowOf(service.eventHandler.looper).idleFor(450, TimeUnit.MILLISECONDS)
            assertEquals(1, shadowOf(service).globalActionsPerformed.count { it == AccessibilityService.GLOBAL_ACTION_HOME })
        } finally {
            state.value = original
            controller.destroy()
        }
    }
}
