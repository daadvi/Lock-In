package com.example

import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.RestrictedAppEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ReleaseUpgradeInstrumentedTest {
    private val app get() = ApplicationProvider.getApplicationContext<LockInApplication>()

    private fun requireUpgradeFixture(version: String) {
        assumeTrue(InstrumentationRegistry.getArguments().getString("releaseUpgradeFixture") == "true")
        check(Build.HARDWARE in listOf("ranchu", "goldfish")) { "Use the release test emulator." }
        assertEquals(version, app.packageManager.getPackageInfo(app.packageName, 0).versionName)
    }

    @Test fun preparePreviousVersion() = runBlocking {
        requireUpgradeFixture("1.6.2")
        check(!app.userPreferences.isRegistered.value) { "An existing user must not be overwritten." }
        app.userPreferences.setRegistration("QA Lock-In V2", "LockIn-V2-fixture-2026!")
        app.userPreferences.setThemeMode("DARK")
        app.repository.insertOrUpdateApp(RestrictedAppEntity("com.android.calendar", "Calendar",
            individualLimitMinutes = 7, individualRemainingSeconds = 420))
        assertTrue(app.getSharedPreferences("lock_in_user_prefs", 0).edit().commit())
        File(app.filesDir, "v2-upgrade-marker.txt").writeText(app.applicationInfo.uid.toString())
        assertTrue(app.userPreferences.isRegistered.value)
    }

    @Test fun upgradeKeepsPreferencesDatabaseAndFiles() = runBlocking {
        requireUpgradeFixture("2.0.0")
        val marker = File(app.filesDir, "v2-upgrade-marker.txt")
        assertTrue("Private files should survive the update", marker.exists())
        assertEquals("The Android user ID should remain unchanged", marker.readText(), app.applicationInfo.uid.toString())
        assertTrue(app.userPreferences.isRegistered.value)
        assertEquals("QA Lock-In V2", app.userPreferences.userName.value)
        assertEquals("DARK", app.userPreferences.themeMode.value)
        val calendar = checkNotNull(app.repository.getApp("com.android.calendar"))
        assertEquals(7, calendar.individualLimitMinutes)
        assertEquals(420L, calendar.individualRemainingSeconds)
    }
}
