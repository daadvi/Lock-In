package com.example.service

import android.view.accessibility.AccessibilityEvent
import com.example.LockInApplication
import com.example.util.AppWebsiteMapper
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UserExperienceRegressionTest {
    private val app get() = LockInApplication.instance

    @After fun restore() {
        BankingSecurityHelper.onAccessibilityRestored(app)
        BankingSecurityHelper.resumeProtectionImmediately(app)
        BankingSecurityHelper.onForegroundChanged(app, app.packageName)
    }

    @Test fun financialForegroundSuppressesEveryLockEntryPoint() {
        for (pkg in listOf("com.nu.production", "com.mercadolibre", "br.com.gabba.Caixa")) {
            assertTrue(BankingSecurityHelper.isBankingOrFinancialApp(pkg))
            BankingSecurityHelper.onForegroundChanged(app, pkg)
            assertTrue(BankingSecurityHelper.shouldSuspendProtection())
            FocusTimeManager.bringFocusLockToFront(app)
            ScreenTimeManager.bringLockoutToFront(app)
            AppBlockEnforcer.triggerBlockScreen(app, "test.depleted", force = true)
            com.example.util.XiaomiCompatibilityHelper.safelyStartActivity(app, android.content.Intent(app, com.example.BlockedActivity::class.java))
            assertNull(shadowOf(app).nextStartedActivity)
            assertTrue(FocusTimeManager.isPackageAllowed(app, pkg))
            assertFalse(AppBlockEnforcer.isAppDepleted(pkg))
        }
        BankingSecurityHelper.onForegroundChanged(app, app.packageName)
        assertFalse(BankingSecurityHelper.shouldSuspendProtection())
    }

    @Test fun unknownApplicationDoesNotInventOrMatchADomain() {
        assertTrue(AppWebsiteMapper.getWebsitesForApp("com.android.calendar", "Calendar").isEmpty())
        assertTrue(AppWebsiteMapper.getWebsitesForApp("test.notes", "Notes").isEmpty())
        assertTrue(AppWebsiteMapper.getWebsitesForApp("com.google.android.youtube", "YouTube").contains("youtube.com"))
    }

    @Test fun bankingPauseClosesTheTunnelWithoutWaitingForServiceDestruction() {
        val controller = org.robolectric.Robolectric.buildService(LockInVpnService::class.java).create()
        val service = controller.get()
        val pipe = android.os.ParcelFileDescriptor.createPipe()
        service.javaClass.getDeclaredField("vpnInterface").apply { isAccessible = true }.set(service, pipe[0])
        LockInVpnManager.setVpnRunning(true)
        try {
            BankingSecurityHelper.onForegroundChanged(app, "com.nu.production")
            shadowOf(android.os.Looper.getMainLooper()).idle()
            assertFalse(LockInVpnManager.isVpnRunning.value)
            assertThrows(IllegalStateException::class.java) { pipe[0].fd }
        } finally {
            controller.destroy()
            pipe.forEach { it.close() }
        }
    }

    @Test fun unusedVideoQuotaDoesNotBlockAnAbsoluteLimitWithTimeRemaining() {
        val entity = com.example.data.local.RestrictedAppEntity(
            "test.absolute", "Test", useAbsoluteTime = true,
            individualRemainingSeconds = 120L, shortVideoRemainingSeconds = 0L)
        AppBlockEnforcer.updateDepletedList(listOf(entity))
        AppBlockEnforcer.markAppDepleted(entity.packageName)
        assertFalse(AppBlockEnforcer.isAppDepleted(entity.packageName))
        assertFalse(LockInVpnManager.depletedPackages.value.contains(entity.packageName))
        AppBlockEnforcer.updateDepletedList(emptyList())
    }

    @Test fun contentNoiseDoesNotChangeFinancialForeground() {
        val service = LockInAccessibilityService()
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED).apply {
            packageName = "com.nu.production"
        }
        try {
            service.onAccessibilityEvent(event)
            assertFalse(BankingSecurityHelper.bankingInForeground)
        } finally {
            event.recycle()
            service.onDestroy()
        }
    }

    @Test fun accessibilityContentStormIsCoalescedOffTheMainLooper() {
        val service = LockInAccessibilityService()
        val worker = shadowOf(service.eventHandler.looper)
        worker.pause()
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED).apply {
            packageName = "com.google.android.youtube"
        }
        try {
            repeat(500) { service.onAccessibilityEvent(event) }
            assertNotSame(android.os.Looper.getMainLooper(), service.eventHandler.looper)
            val field = service.javaClass.getDeclaredField("queuedEvents").apply { isAccessible = true }
            assertEquals(1, (field.get(service) as Collection<*>).size)
        } finally {
            event.recycle()
            service.onDestroy()
        }
    }

    @Test fun leavingTheMonitoredWindowStopsAndRejectsItsLateTimerUpdate() {
        val controller = org.robolectric.Robolectric.buildService(LockInAccessibilityService::class.java).create()
        val service = controller.get()
        service.javaClass.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(service)
        @Suppress("UNCHECKED_CAST")
        val state = LimitTimerManager.javaClass.getDeclaredField("_sessionState").apply { isAccessible = true }
            .get(LimitTimerManager) as kotlinx.coroutines.flow.MutableStateFlow<ActiveSessionState>
        state.value = ActiveSessionState(isRunning = true, packageName = "test.monitored", remainingSeconds = 60)
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = "com.android.systemui" }
        try {
            service.onAccessibilityEvent(event)
            assertFalse(state.value.isRunning)
            LimitTimerManager.onAppForegroundChanged(app, "test.monitored", false)
            assertFalse(state.value.isRunning)
        } finally {
            event.recycle()
            controller.destroy()
        }
    }

    @Test fun temporaryBankingPauseRestoresMonitoringWithoutOpeningAnActivity() {
        BankingSecurityHelper.pauseForBankingAccess(app, 1)
        assertTrue(BankingSecurityHelper.isBankingProtectionPaused())
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMinutes(1))
        assertFalse(BankingSecurityHelper.isBankingProtectionPaused())
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun realBankingPausePersistsUntilUserRestoresAccessibility() {
        BankingSecurityHelper.disableAccessibilityForBanking(app)
        assertTrue(BankingSecurityHelper.restoreRequired.value)
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofHours(1))
        BankingSecurityHelper.init(app)
        assertTrue(BankingSecurityHelper.isBankingProtectionPaused())
        BankingSecurityHelper.resumeProtectionImmediately(app)
        assertTrue(BankingSecurityHelper.isBankingProtectionPaused())
        assertEquals("android.settings.ACCESSIBILITY_DETAILS_SETTINGS", shadowOf(app).nextStartedActivity.action)
        BankingSecurityHelper.onAccessibilityRestored(app)
        assertFalse(BankingSecurityHelper.restoreRequired.value)
        assertFalse(BankingSecurityHelper.isBankingProtectionPaused())
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun repairsGeneratedWebsiteWithoutDeletingManualRestrictions() = kotlinx.coroutines.runBlocking {
        val generated = com.example.data.local.RestrictedWebsiteEntity(domain = "calendar.com", linkedPackageName = "com.android.calendar")
        val manual = com.example.data.local.RestrictedWebsiteEntity(domain = "manual.example")
        app.repository.insertWebsite(generated)
        app.repository.insertWebsite(manual)
        try {
            AppWebsiteMapper.syncWebsitesForApp(app.repository, com.example.data.local.RestrictedAppEntity("com.android.calendar", "Calendar"))
            val websites = app.repository.getAllWebsitesList()
            assertFalse(websites.any { it.domain == "calendar.com" })
            assertTrue(websites.any { it.domain == "manual.example" })
        } finally {
            app.repository.getAllWebsitesList().filter { it.domain in listOf("calendar.com", "manual.example") }
                .forEach { app.repository.deleteWebsite(it) }
        }
    }
}
