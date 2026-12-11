package com.example

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import com.example.util.LauncherAppsCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LauncherAppsCatalogTest {
    @Test fun returningToATabReusesLabelsAndPackageChangesRefreshThem() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        fun install(pkg: String) {
            val app = ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = pkg }
            val resolve = ResolveInfo().apply {
                activityInfo = ActivityInfo().apply { packageName = pkg; name = "$pkg.Main"; applicationInfo = app }
                nonLocalizedLabel = pkg
            }
            shadowOf(context.packageManager).addResolveInfoForIntent(launcher, resolve)
        }
        install("test.first")
        val first = LauncherAppsCatalog.load(context, forceRefresh = true)
        assertTrue(first.any { it.packageName == "test.first" })
        assertSame(first, LauncherAppsCatalog.load(context))
        install("test.new")
        context.sendBroadcast(Intent(Intent.ACTION_PACKAGE_ADDED, Uri.parse("package:test.new")))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val refreshed = LauncherAppsCatalog.load(context)
        assertNotSame(first, refreshed)
        assertTrue(refreshed.any { it.packageName == "test.new" })
    }
}
