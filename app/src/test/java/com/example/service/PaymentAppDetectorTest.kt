package com.example.service

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.net.Uri
import com.example.LockInApplication
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PaymentAppDetectorTest {
    @Test fun discoversPreviouslyUnknownWalletAndPaymentHandlers() {
        val manager = LockInApplication.instance.packageManager
        shadowOf(manager).addResolveInfoForIntent(
            Intent("android.service.quickaccesswallet.QuickAccessWalletService"),
            ResolveInfo().apply {
                serviceInfo = ServiceInfo().apply {
                    packageName = "example.newwallet"
                    name = "example.newwallet.Wallet"
                    enabled = true
                    exported = true
                    permission = "android.permission.BIND_QUICK_ACCESS_WALLET_SERVICE"
                }
            })
        shadowOf(manager).addResolveInfoForIntent(
            Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay")).addCategory(Intent.CATEGORY_BROWSABLE),
            ResolveInfo().apply {
                activityInfo = ActivityInfo().apply {
                    packageName = "example.newpayment"
                    name = "example.newpayment.Pay"
                    enabled = true
                    exported = true
                }
            })
        val found = PaymentAppDetector.discover(manager)
        assertTrue("example.newwallet" in found)
        assertTrue("example.newpayment" in found)
        assertFalse("com.whatsapp" in found)
    }

    @Test fun walletActionWithoutTheSystemBindingPermissionDoesNotGrantAnException() {
        val manager = LockInApplication.instance.packageManager
        shadowOf(manager).addResolveInfoForIntent(
            Intent("android.service.quickaccesswallet.QuickAccessWalletService"),
            ResolveInfo().apply {
                serviceInfo = ServiceInfo().apply {
                    packageName = "example.fakewallet"
                    name = "example.fakewallet.Service"
                    enabled = true
                    exported = true
                }
            })
        assertFalse("example.fakewallet" in PaymentAppDetector.discover(manager))
    }

    @Test fun nfcTransitAndLoyaltyCardsDoNotCountAsPayments() {
        fun category(value: String): Boolean {
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
            parser.setInput(StringReader("""
                <host-apdu-service xmlns:android="http://schemas.android.com/apk/res/android">
                  <aid-group android:category="$value" />
                </host-apdu-service>
            """.trimIndent()))
            return PaymentAppDetector.hasPaymentCategory(parser)
        }
        assertTrue(category("payment"))
        assertFalse(category("other"))
    }
}
