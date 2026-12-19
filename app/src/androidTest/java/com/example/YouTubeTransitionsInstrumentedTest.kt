package com.example

import android.app.UiAutomation
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.RestrictedAppEntity
import com.example.service.FloatingIslandService
import com.example.service.FocusTimeManager
import com.example.service.LimitTimerManager
import com.example.service.LockInAccessibilityService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class YouTubeTransitionsInstrumentedTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val app get() = ApplicationProvider.getApplicationContext<LockInApplication>()
    private val automation get() = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private val pkg = "com.google.android.youtube"

    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        automation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    private fun await(message: String, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + 15000L
        while (SystemClock.elapsedRealtime() < end) {
            if (condition()) return
            SystemClock.sleep(100)
        }
        fail("$message; state=${LimitTimerManager.sessionState.value}")
    }

    private fun show(mode: String) {
        shell("am start -n $pkg/test.fixture.MainActivity --es qa_video_mode $mode")
        await("Fixture must show $mode") {
            automation.rootInActiveWindow?.findAccessibilityNodeInfosByText("QA $mode")?.isNotEmpty() == true
        }
    }

    private fun awaitVideo(short: Boolean) {
        await("Timer must follow the visible player") {
            LimitTimerManager.sessionState.value.let { it.packageName == pkg && it.isRunning && it.isShortVideo == short }
        }
        await("Rendered floating island must follow the timer") {
            var matches = false
            instrumentation.runOnMainSync {
                FloatingIslandService.instance?.let { service ->
                    val label = service.javaClass.getDeclaredField("labelTextView").apply { isAccessible = true }
                        .get(service) as? TextView
                    matches = label?.isShown == true && label.text.toString() == if (short) "Shorts" else "Vídeo longo"
                }
            }
            matches
        }
    }

    @Test fun feedLongMiniplayerShortsAndBackKeepSeparateBudgets() = runBlocking {
        check(Build.HARDWARE in listOf("ranchu", "goldfish"))
        check(app.packageManager.getPackageInfo(pkg, 0).versionCode == 0) { "Use the QA fixture, never the real YouTube app." }
        check(LockInAccessibilityService.instance != null)
        check(!FocusTimeManager.isFocusTimeActive(app))
        val previous = app.repository.getApp(pkg)
        val results = File(app.getExternalFilesDir(null), "youtube-transitions.txt")
        try {
            app.repository.insertOrUpdateApp(RestrictedAppEntity(pkg, "YouTube QA",
                useAbsoluteTime = false, hasVideoContent = true, hasShortVideoContent = true,
                shortVideoLimitMinutes = 20, shortVideoRemainingSeconds = 1200,
                longVideoLimitMinutes = 40, longVideoRemainingSeconds = 2400))
            await("Monitored cache must be ready") { LimitTimerManager.isPackageMonitored(pkg) }
            show("feed")
            SystemClock.sleep(2500)
            assertFalse(LimitTimerManager.sessionState.value.isRunning)
            assertEquals(1200L, app.repository.getApp(pkg)!!.shortVideoRemainingSeconds)
            assertEquals(2400L, app.repository.getApp(pkg)!!.longVideoRemainingSeconds)
            results.writeText("PASS feed: both budgets unchanged\n")
            show("long")
            awaitVideo(false)
            SystemClock.sleep(2500)
            val longBeforeMini = LimitTimerManager.sessionState.value.remainingSeconds
            assertTrue(longBeforeMini < 2400)
            show("mini")
            awaitVideo(false)
            assertTrue(LimitTimerManager.sessionState.value.remainingSeconds <= longBeforeMini)
            results.appendText("PASS long -> miniplayer: long budget continues\n")
            show("shorts")
            awaitVideo(true)
            val savedLong = app.repository.getApp(pkg)!!.longVideoRemainingSeconds
            SystemClock.sleep(2500)
            assertTrue(LimitTimerManager.sessionState.value.remainingSeconds < 1200)
            assertEquals(savedLong, app.repository.getApp(pkg)!!.longVideoRemainingSeconds)
            results.appendText("PASS miniplayer -> Shorts: long budget frozen, short budget running\n")
            shell("input keyevent KEYCODE_BACK")
            awaitVideo(false)
            assertTrue(LimitTimerManager.sessionState.value.remainingSeconds <= savedLong)
            assertTrue(app.repository.getApp(pkg)!!.shortVideoRemainingSeconds < 1200)
            results.appendText("PASS Back from Shorts: island and timer return to long budget\n")
            show("feed")
            await("Closing the player must stop counting") { !LimitTimerManager.sessionState.value.isRunning }
            SystemClock.sleep(500)
            val after = app.repository.getApp(pkg)!!
            SystemClock.sleep(2500)
            assertEquals(after.shortVideoRemainingSeconds, app.repository.getApp(pkg)!!.shortVideoRemainingSeconds)
            assertEquals(after.longVideoRemainingSeconds, app.repository.getApp(pkg)!!.longVideoRemainingSeconds)
            results.appendText("PASS feed after closing: both budgets frozen\n")
        } finally {
            shell("input keyevent KEYCODE_HOME")
            LimitTimerManager.stopTimer(app)
            SystemClock.sleep(700)
            if (previous == null) app.repository.deleteApp(pkg) else app.repository.insertOrUpdateApp(previous)
        }
    }
}
