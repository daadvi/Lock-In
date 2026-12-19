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
        BankingSecurityHelper.init(app)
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
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(8))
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
        assertFalse(AppBlockEnforcer.isAppDepleted(entity.packageName))
        assertFalse(LockInVpnManager.depletedPackages.value.contains(entity.packageName))
        AppBlockEnforcer.updateDepletedList(emptyList())
    }

    @Test fun exhaustedXDoesNotBlockNetflixOrAnUnrelatedChatDomain() {
        LockInVpnManager.registerDepletedApp(app, "com.twitter.android")
        try {
            assertTrue(LockInVpnService.isDomainBelongingToDepletedApp("media.twimg.com"))
            assertFalse(LockInVpnService.isDomainBelongingToDepletedApp("netflix.com"))
            assertFalse(LockInVpnService.isDomainBelongingToDepletedApp("x.com.chat.example"))
        } finally { LockInVpnManager.clearDepletedApp(app, "com.twitter.android") }
    }

    @Test fun selectedShortsTabAloneDoesNotConsumeShortsAfterClosingThePlayer() {
        val service = LockInAccessibilityService()
        val root = android.view.accessibility.AccessibilityNodeInfo.obtain().apply {
            packageName = "com.google.android.youtube"
            contentDescription = "Shorts"
            isSelected = true
            isVisibleToUser = true
        }
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        try {
            assertFalse(service.detectYouTubeVideoState(event, root).isVideoActive)
            root.viewIdResourceName = "com.google.android.youtube:id/player_fragment"
            val long = service.detectYouTubeVideoState(event, root)
            assertTrue(long.isVideoActive)
            assertFalse(long.isShortVideo)
            root.viewIdResourceName = "com.google.android.youtube:id/reel_player_page_container"
            assertTrue(service.detectYouTubeVideoState(event, root).isShortVideo)
        } finally {
            event.recycle()
            root.recycle()
            service.onDestroy()
        }
    }

    @Test fun youtubeUsesTheVisiblePlayerAcrossFeedMiniplayerAndShorts() {
        val service = LockInAccessibilityService()
        val root = android.view.accessibility.AccessibilityNodeInfo.obtain().apply {
            packageName = "com.google.android.youtube"
            isVisibleToUser = true
        }
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED).apply {
            className = "com.youtube.ReelPlayer"
        }
        try {
            // A queued event must not keep the previous Shorts player alive.
            assertFalse(service.detectYouTubeVideoState(event, root).isVideoActive)
            for (id in listOf("watch_player", "miniplayer", "reel_player_page_container", "miniplayer", "watch_player")) {
                root.viewIdResourceName = "com.google.android.youtube:id/$id"
                val state = service.detectYouTubeVideoState(event, root)
                assertTrue("Player $id must be active", state.isVideoActive)
                assertEquals(id == "reel_player_page_container", state.isShortVideo)
            }
            root.viewIdResourceName = "com.google.android.youtube:id/shorts_container"
            assertFalse("A Shorts shelf is browsing", service.detectYouTubeVideoState(event, root).isVideoActive)
            root.viewIdResourceName = "com.google.android.youtube:id/reel_player_page_container"
            root.isVisibleToUser = false
            assertFalse("A hidden player cannot consume time", service.detectYouTubeVideoState(event, root).isVideoActive)
        } finally {
            event.recycle()
            root.recycle()
            service.onDestroy()
        }
    }

    @Test fun youtubeShortsTakePriorityOverMiniplayerAndReturnToItsLongBudget() {
        val service = LockInAccessibilityService()
        val root = android.view.accessibility.AccessibilityNodeInfo.obtain().apply {
            packageName = "com.google.android.youtube"
            viewIdResourceName = "com.google.android.youtube:id/miniplayer"
            isVisibleToUser = true
        }
        val shorts = android.view.accessibility.AccessibilityNodeInfo.obtain().apply {
            viewIdResourceName = "com.google.android.youtube:id/reel_player_page_container"
            isVisibleToUser = true
        }
        shadowOf(root).addChild(shorts)
        val seal = android.view.accessibility.AccessibilityNodeInfo::class.java
            .getDeclaredMethod("setSealed", Boolean::class.javaPrimitiveType)
        seal.invoke(root, true)
        seal.invoke(shorts, true)
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        try {
            val budget = service.javaClass.getDeclaredField("scanBudget").apply { isAccessible = true }
            budget.set(service, NodeScanBudget(120, Long.MAX_VALUE, { 0 }).apply { reset() })
            assertTrue(service.detectYouTubeVideoState(event, root).isShortVideo)
            seal.invoke(shorts, false)
            shorts.isVisibleToUser = false
            seal.invoke(shorts, true)
            val state = service.detectYouTubeVideoState(event, root)
            assertTrue(state.isVideoActive)
            assertFalse(state.isShortVideo)
        } finally {
            event.recycle()
            shorts.recycle()
            root.recycle()
            service.onDestroy()
        }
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

    @Test fun returningForPixRestartsTheGracePeriodOnlyAfterLeavingAgain() {
        val clock = shadowOf(android.os.Looper.getMainLooper())
        BankingSecurityHelper.onForegroundChanged(app, "com.nu.production")
        BankingSecurityHelper.onForegroundChanged(app, "com.whatsapp")
        clock.idleFor(java.time.Duration.ofSeconds(6))
        assertTrue(BankingSecurityHelper.shouldSuspendProtection())
        BankingSecurityHelper.onForegroundChanged(app, "com.nu.production")
        clock.idleFor(java.time.Duration.ofSeconds(12))
        assertTrue(BankingSecurityHelper.shouldSuspendProtection())
        BankingSecurityHelper.onForegroundChanged(app, "com.whatsapp")
        clock.idleFor(java.time.Duration.ofSeconds(7))
        assertTrue(BankingSecurityHelper.shouldSuspendProtection())
        clock.idleFor(java.time.Duration.ofSeconds(1))
        assertFalse(BankingSecurityHelper.shouldSuspendProtection())
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun screenBudgetPausesForBankAndForThePixGracePeriod() = kotlinx.coroutines.runBlocking {
        ScreenTimeManager.setLimitMinutes(app, 1)
        try {
            BankingSecurityHelper.onForegroundChanged(app, "com.nu.production")
            val before = ScreenTimeManager.remainingSecondsFlow.value
            kotlinx.coroutines.delay(1200)
            assertEquals(before, ScreenTimeManager.remainingSecondsFlow.value)
            BankingSecurityHelper.onForegroundChanged(app, "com.whatsapp")
            kotlinx.coroutines.delay(1200)
            assertEquals(before, ScreenTimeManager.remainingSecondsFlow.value)
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(8))
            kotlinx.coroutines.withTimeout(5000) {
                while (ScreenTimeManager.remainingSecondsFlow.value == before) kotlinx.coroutines.delay(50)
            }
        } finally { ScreenTimeManager.setLimitMinutes(app, 0) }
    }

    @Test fun obsoleteManualPauseDoesNotPersistIntoAutomaticBankHandling() {
        val prefs = app.getSharedPreferences("lock_in_banking_security_prefs", 0)
        prefs.edit().putBoolean("accessibility_restore_required", true).apply()
        BankingSecurityHelper.init(app)
        assertFalse(BankingSecurityHelper.shouldSuspendProtection())
        assertFalse(prefs.contains("accessibility_restore_required"))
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
