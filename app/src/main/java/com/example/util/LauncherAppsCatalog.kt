package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicInteger

internal data class LauncherApp(val packageName: String, val label: String)

internal object LauncherAppsCatalog {
    private val mutex = Mutex()
    private val generation = AtomicInteger()
    private var registered = false
    private var cached: List<LauncherApp>? = null
    private var loadedAt = 0L
    private var loadedGeneration = -1
    private var locales = ""

    suspend fun load(context: Context, forceRefresh: Boolean = false): List<LauncherApp> = mutex.withLock {
        val app = context.applicationContext
        if (!registered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            ContextCompat.registerReceiver(app, object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) { generation.incrementAndGet() }
            }, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            registered = true
        }
        val currentGeneration = generation.get()
        val currentLocales = app.resources.configuration.locales.toLanguageTags()
        cached?.let {
            if (!forceRefresh && loadedGeneration == currentGeneration && locales == currentLocales &&
                SystemClock.elapsedRealtime() - loadedAt < 60_000L) return@withLock it
        }
        val pm = app.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val result = pm.queryIntentActivities(intent, 0).mapNotNull {
            val pkg = it.activityInfo.packageName
            val label = it.loadLabel(pm).toString()
            // Never show Lock in itself in the app limit selection list
            if (AppFilterHelper.isLockInSelfApp(app, pkg, label)) null else LauncherApp(pkg, label)
        }.distinctBy { it.packageName }
        cached = result
        loadedAt = SystemClock.elapsedRealtime()
        loadedGeneration = currentGeneration
        locales = currentLocales
        result
    }
}
