package com.example.service

import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import com.example.LockInApplication
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.util.concurrent.TimeUnit

@Implements(android.accessibilityservice.AccessibilityService::class)
class CheckoutServiceShadow : org.robolectric.shadows.ShadowAccessibilityService() {
    private var configuration: AccessibilityServiceInfo? = null
    @Implementation
    protected fun setServiceInfo(info: AccessibilityServiceInfo?) { configuration = info }
    @Implementation
    protected fun getServiceInfo(): AccessibilityServiceInfo? = configuration
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [CheckoutServiceShadow::class])
class CheckoutIsolationTest {
    @Test fun returningFromBankToCheckoutKeepsProtectionPausedUntilLeavingCheckout() {
        val app = LockInApplication.instance
        BankingSecurityHelper.init(app)
        try {
            BankingSecurityHelper.onForegroundChanged(app, "com.shopee.br")
            assertTrue(BankingSecurityHelper.shouldSuspendProtection())
            BankingSecurityHelper.onForegroundChanged(app, "com.nu.production")
            BankingSecurityHelper.onForegroundChanged(app, "com.mercadolibre")
            shadowOf(Looper.getMainLooper()).idleFor(10, TimeUnit.SECONDS)
            assertTrue(BankingSecurityHelper.shouldSuspendProtection())
            BankingSecurityHelper.onForegroundChanged(app, "com.whatsapp")
            shadowOf(Looper.getMainLooper()).idleFor(7, TimeUnit.SECONDS)
            assertTrue(BankingSecurityHelper.shouldSuspendProtection())
            shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
            assertFalse(BankingSecurityHelper.shouldSuspendProtection())
        } finally {
            BankingSecurityHelper.init(app)
        }
    }

    @Test fun isolationRemovesWindowInspectionFlagsAndRestoresThemAfterwards() {
        val controller = Robolectric.buildService(LockInAccessibilityService::class.java).create()
        val service = controller.get()
        val inspectionFlags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
            AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        try {
            service.serviceInfo = AccessibilityServiceInfo().apply { flags = inspectionFlags }
            service.setBankingIsolationMode(true)
            assertEquals(0, service.serviceInfo.flags and inspectionFlags)
            assertEquals(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, service.serviceInfo.eventTypes)
            service.setBankingIsolationMode(false)
            assertEquals(inspectionFlags, service.serviceInfo.flags and inspectionFlags)
        } finally {
            controller.destroy()
        }
    }
}
