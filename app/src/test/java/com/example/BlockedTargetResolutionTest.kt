package com.example

import android.content.ContextWrapper
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Looper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BlockedTargetResolutionTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun screenTimeLockoutNeverSearchesInstalledApps() = runBlocking {
        val noLookup = object : ContextWrapper(context) {
            override fun getPackageManager(): PackageManager = error("Screen-time lockout must not query installed apps")
        }
        assertEquals(context.packageName, resolveBlockedTargetPackage(noLookup, context.packageName, "Tempo de tela", false))
        assertEquals(null, resolveBlockedTargetPackage(noLookup, null, "Tempo de tela", false))
    }

    @Test fun explicitTargetDoesNotSearchByLabel() = runBlocking {
        val noLookup = object : ContextWrapper(context) {
            override fun getPackageManager(): PackageManager = error("Explicit target needs no lookup")
        }
        assertEquals("test.blocked", resolveBlockedTargetPackage(noLookup, "test.blocked", "YouTube", true))
    }

    @Test fun blacklistFallbackQueriesPackagesOffTheMainThread() = runBlocking {
        val target = "com.google.android.youtube"
        shadowOf(context.packageManager).installPackage(PackageInfo().apply {
            packageName = target
            applicationInfo = ApplicationInfo().apply { packageName = target }
        })
        var queried = false
        val checked = object : ContextWrapper(context) {
            override fun getPackageManager(): PackageManager {
                check(Looper.myLooper() != Looper.getMainLooper()) { "Package lookup must run off the main thread" }
                queried = true
                return super.getPackageManager()
            }
        }
        assertEquals(target, resolveBlockedTargetPackage(checked, null, "YouTube", true))
        org.junit.Assert.assertTrue(queried)
    }
}
