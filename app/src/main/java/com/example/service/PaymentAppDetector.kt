package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import androidx.core.content.ContextCompat
import com.example.LockInApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.xmlpull.v1.XmlPullParser

/** Discovers payment integrations from installed app manifests without reading their screens. */
internal object PaymentAppDetector {
    @Volatile private var packages: Set<String> = emptySet()
    private var registered = false
    private val refreshMutex = Mutex()

    fun contains(packageName: String): Boolean = packageName in packages

    @Synchronized fun init(context: Context) {
        if (!registered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            ContextCompat.registerReceiver(context.applicationContext, object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) { refresh(context) }
            }, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            registered = true
        }
        refresh(context)
    }

    private fun refresh(context: Context) {
        LockInApplication.instance.applicationScope.launch(Dispatchers.IO) {
            refreshMutex.withLock {
                // Keep the previous snapshot if PackageManager is temporarily unavailable.
                val discovered = runCatching { discover(context.packageManager) }.getOrNull() ?: return@withLock
                if (discovered == packages) return@withLock
                packages = discovered
                LockInAccessibilityService.instance?.recheckForeground()
            }
        }
    }

    internal fun discover(manager: PackageManager): Set<String> {
        val result = mutableSetOf<String>()
        val paymentIntent = Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay"))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        manager.queryIntentActivities(paymentIntent, PackageManager.MATCH_DEFAULT_ONLY).forEach {
            if (it.activityInfo.enabled && it.activityInfo.exported) result.add(it.activityInfo.packageName)
        }
        manager.queryIntentServices(Intent("android.service.quickaccesswallet.QuickAccessWalletService"), 0)
            .mapNotNull { it.serviceInfo }
            .filter { it.enabled && it.exported && it.permission == "android.permission.BIND_QUICK_ACCESS_WALLET_SERVICE" }
            .forEach { result.add(it.packageName) }
        for ((action, metadata) in listOf(
            "android.nfc.cardemulation.action.HOST_APDU_SERVICE" to "android.nfc.cardemulation.host_apdu_service",
            "android.nfc.cardemulation.action.OFF_HOST_APDU_SERVICE" to "android.nfc.cardemulation.off_host_apdu_service"
        )) {
            manager.queryIntentServices(Intent(action), PackageManager.GET_META_DATA)
                .mapNotNull { it.serviceInfo }
                .filter { it.enabled && it.exported && it.permission == "android.permission.BIND_NFC_SERVICE" }
                .filter { hasPaymentCategory(manager, it, metadata) }
                .forEach { result.add(it.packageName) }
        }
        return result
    }

    private fun hasPaymentCategory(manager: PackageManager, service: ServiceInfo, metadata: String): Boolean =
        runCatching {
            service.loadXmlMetaData(manager, metadata)?.use { parser ->
                return@runCatching hasPaymentCategory(parser)
            }
            false
        }.getOrDefault(false)

    internal fun hasPaymentCategory(parser: XmlPullParser): Boolean {
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "aid-group" &&
                parser.getAttributeValue("http://schemas.android.com/apk/res/android", "category") == "payment") return true
        }
        return false
    }
}
