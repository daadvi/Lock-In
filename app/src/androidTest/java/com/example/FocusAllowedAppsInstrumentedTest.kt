package com.example

import android.app.UiAutomation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.MotionEvent
import android.view.InputDevice
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.data.local.FocusRoutine
import com.example.service.FocusRoutineAlarmReceiver
import com.example.service.FocusTimeManager
import com.example.service.LockInAccessibilityService
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Calendar

@RunWith(AndroidJUnit4::class)
class FocusAllowedAppsInstrumentedTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val app get() = instrumentation.targetContext
    private val automation get() = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private val selected = listOf("com.android.contacts", "com.android.messaging", "com.android.gallery3d")
    private var originalRoutines: List<FocusRoutine>? = null
    private var originalAllowed = emptyList<String>()

    private fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(
        automation.executeShellCommand(command)
    ).bufferedReader().use { it.readText() }

    private fun await(message: String, timeout: Long = 15_000L, condition: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < until) {
            if (condition()) return
            SystemClock.sleep(150)
        }
        automation.takeScreenshot()?.let { bitmap ->
            File(app.getExternalFilesDir(null), "allowed-failure.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
        fail("$message; window=${currentWindow()}; policy=${FocusTimeManager.policySnapshot(app)}")
    }

    private fun find(node: AccessibilityNodeInfo?, label: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.contentDescription?.toString() == label && node.isClickable) return node
        for (index in 0 until node.childCount) find(node.getChild(index), label)?.let { return it }
        return null
    }

    private fun currentWindow() = shell("dumpsys window").lineSequence()
        .firstOrNull { it.contains("mCurrentFocus=") }.orEmpty()

    private fun lockIsVisible() = currentWindow().contains("com.example.FocusLockActivity")

    private fun shortcutBounds(label: String): Rect {
        var bounds = Rect()
        await("The focused lock window must expose the $label shortcut") {
            val root = automation.rootInActiveWindow
            val node = if (lockIsVisible() && root?.packageName?.toString() == app.packageName) find(root, label) else null
            if (node == null || !node.isEnabled) return@await false
            if (!node.isVisibleToUser) {
                node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
                return@await false
            }
            bounds = Rect().also { node.getBoundsInScreen(it) }
            !bounds.isEmpty
        }
        return bounds
    }

    private fun acceptTestAppPrompt(label: String) {
        val root = automation.rootInActiveWindow ?: return
        if (root.packageName?.toString() == app.packageName &&
            root.findAccessibilityNodeInfosByText("Seu painel").isNotEmpty()) {
            root.findAccessibilityNodeInfosByText("Entendi").firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        if (root.packageName?.toString() == "com.android.permissioncontroller" &&
            root.findAccessibilityNodeInfosByText(label).isNotEmpty()) {
            for (id in listOf("permission_allow_button", "permission_allow_all_button")) {
                root.findAccessibilityNodeInfosByViewId("com.android.permissioncontroller:id/$id")
                    .firstOrNull { it.isClickable && it.isEnabled }?.let {
                        it.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        return
                    }
            }
        }
        if (root.packageName?.toString() == "android" &&
            root.findAccessibilityNodeInfosByText("older version").isNotEmpty()) {
            root.findAccessibilityNodeInfosByText("OK").firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
    }

    @Before fun prepare() {
        check(Build.HARDWARE in listOf("ranchu", "goldfish")) { "This fixture is restricted to the test emulator." }
        automation
        val services = shell("settings get secure enabled_accessibility_services").trim()
        val component = "${app.packageName}/com.example.service.LockInAccessibilityService"
        check(component in services.split(':')) { "Enable Lock-In accessibility on the test emulator first." }
        val otherServices = services.split(':').filter { it != component }.joinToString(":")
        if (otherServices.isEmpty()) shell("settings delete secure enabled_accessibility_services")
        else shell("settings put secure enabled_accessibility_services $otherServices")
        await("Previous accessibility connection should detach") {
            val enabled = shell("dumpsys accessibility").lineSequence().firstOrNull { it.contains("Enabled services:") }
            enabled != null && !enabled.contains(component) && LockInAccessibilityService.instance == null
        }
        shell("settings put secure enabled_accessibility_services $services")
        shell("settings put secure accessibility_enabled 1")
        await("The real accessibility service must be connected") { LockInAccessibilityService.instance != null }
        check(!FocusTimeManager.isFocusTimeActive(app)) { "An existing focus session must not be overwritten." }
        check(!com.example.service.ScreenTimeManager.isLockoutActive(app)) { "Renew the QA screen-time allowance before testing focus shortcuts." }
        originalRoutines = FocusTimeManager.getRoutines(app).toList()
        originalAllowed = FocusTimeManager.getAllowedPackages(app).toList()
        FocusTimeManager.setAllRoutines(app, emptyList())
        selected.forEach {
            assertNotNull("Missing test app $it", app.packageManager.getLaunchIntentForPackage(it))
            shell("am force-stop $it")
        }
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        shell("am start -n ${app.packageName}/com.example.MainActivity")
        await("Main activity should be ready") {
            acceptTestAppPrompt(app.packageManager.getApplicationLabel(app.applicationInfo).toString())
            currentWindow().contains("com.example.MainActivity") &&
                com.example.ui.components.FirstVisitHints.wasVisited(app, Screen.DASHBOARD)
        }
    }

    @After fun restore() {
        val routines = originalRoutines ?: return
        FocusTimeManager.setAllRoutines(app, emptyList())
        FocusTimeManager.stopFocusSession(app)
        instrumentation.runOnMainSync {
            Stage.values().flatMap { ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(it).toList() }
                .filterIsInstance<FocusLockActivity>().distinct().forEach { it.finish() }
        }
        FocusTimeManager.setEmergencyAllowedPackages(app, originalAllowed)
        FocusTimeManager.setAllRoutines(app, routines)
        shell("am start -n ${app.packageName}/com.example.MainActivity")
    }

    private fun capture(mode: String) {
        assertTrue(lockIsVisible())
        val bitmap = checkNotNull(automation.takeScreenshot())
        File(app.getExternalFilesDir(null), "allowed-$mode.png").outputStream().use {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
    }

    private fun exerciseThreeLaunches(mode: String, apps: List<String> = selected) {
        await("Focus lock should appear") { lockIsVisible() }
        assertEquals(apps, FocusTimeManager.getAllowedPackages(app))
        apps.forEach { pkg ->
            val label = app.packageManager.getApplicationLabel(app.packageManager.getApplicationInfo(pkg, 0)).toString()
            await("Missing shortcut for $label") { find(automation.rootInActiveWindow, label) != null }
        }
        capture(mode)
        val results = File(app.getExternalFilesDir(null), "allowed-$mode.txt")
        results.writeText("Accessibility service connected. Selected: ${apps.joinToString()}\n")
        apps.forEach { pkg ->
            val label = app.packageManager.getApplicationLabel(app.packageManager.getApplicationInfo(pkg, 0)).toString()
            val bounds = shortcutBounds(label)
            val previousLaunch = FocusLockActivity.lastAllowedLaunchEpoch
            val time = SystemClock.uptimeMillis()
            listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
                val event = MotionEvent.obtain(time, SystemClock.uptimeMillis(), action,
                    bounds.exactCenterX(), bounds.exactCenterY(), 0)
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                // Synchronize the input surface and restrict this tap to Lock-In's own window.
                instrumentation.sendPointerSync(event)
                event.recycle()
                if (action == MotionEvent.ACTION_DOWN) SystemClock.sleep(80)
            }
            await("Touch should activate the $label shortcut") {
                FocusLockActivity.lastAllowedLaunchEpoch > previousLaunch
            }
            await("$label should open from the lock screen") {
                acceptTestAppPrompt(label)
                automation.rootInActiveWindow?.packageName?.toString() == pkg
            }
            SystemClock.sleep(600)
            await("$label should finish its normal startup prompts") {
                acceptTestAppPrompt(label)
                automation.rootInActiveWindow?.packageName?.toString() == pkg
            }
            val until = SystemClock.elapsedRealtime() + 7_000L
            while (SystemClock.elapsedRealtime() < until) {
                assertEquals("$label must remain accessible beyond the launch grace period", pkg,
                    automation.rootInActiveWindow?.packageName?.toString())
                SystemClock.sleep(250)
            }
            assertTrue(FocusTimeManager.isFocusTimeActive(app))
            results.appendText("PASS $pkg: launched by shortcut and remained in front for 7 seconds.\n")
            shell("input keyevent KEYCODE_HOME")
            await("Home should return to the focus lock") { lockIsVisible() }
        }
        val launch = shell("am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p com.android.camera2")
        assertFalse(launch, launch.contains("Error"))
        SystemClock.sleep(1500)
        await("An app outside the three exceptions must stay blocked") { lockIsVisible() }
        assertFalse(FocusTimeManager.isPackageAllowed(app, "com.android.camera2"))
        results.appendText("PASS unlisted app: focus lock returned.\n")
    }

    @Test fun directFocusKeepsAllThreeShortcutsUsable() {
        instrumentation.runOnMainSync { FocusTimeManager.startFocusSession(app, 10, selected) }
        exerciseThreeLaunches("focus")
    }

    @Test fun allThreeSavedGroupsOpenTheirAppsDuringTheLock() {
        val originalGroups = FocusTimeManager.getAllowedAppGroups(app)
        val combinations = listOf(
            selected,
            listOf("com.android.messaging", "com.android.deskclock", "com.android.calendar"),
            listOf("com.android.contacts", "com.android.gallery3d", "com.android.deskclock")
        )
        try {
            combinations.forEachIndexed { index, packages ->
                FocusTimeManager.saveAllowedAppGroup(app, index, "QA grupo ${index + 1}", packages)
            }
            for (index in 0..2) {
                val group = FocusTimeManager.getAllowedAppGroups(app)[index]
                instrumentation.runOnMainSync {
                    FocusTimeManager.startFocusSession(app, 10, group.packages)
                }
                exerciseThreeLaunches("group-${index + 1}", group.packages)
                FocusTimeManager.stopFocusSession(app)
                instrumentation.runOnMainSync {
                    Stage.values().flatMap { ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(it).toList() }
                        .filterIsInstance<FocusLockActivity>().distinct().forEach { it.finish() }
                }
            }
        } finally {
            originalGroups.forEachIndexed { index, group ->
                FocusTimeManager.saveAllowedAppGroup(app, index, group.name, group.packages)
            }
        }
    }

    @Test fun routineKeepsAllThreeShortcutsUsableWithoutChangingFocusDefaults() {
        val defaults = listOf("com.android.messaging")
        FocusTimeManager.setEmergencyAllowedPackages(app, defaults)
        val now = Calendar.getInstance()
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val start = (minute + 1439) % 1440
        val end = (minute + 10) % 1440
        FocusTimeManager.setAllRoutines(app, listOf(FocusRoutine(name = "QA três apps",
            startHour = start / 60, startMinute = start % 60, endHour = end / 60, endMinute = end % 60,
            allowedPackages = selected)))
        app.sendBroadcast(Intent(app, FocusRoutineAlarmReceiver::class.java))
        exerciseThreeLaunches("routine")
        FocusTimeManager.setAllRoutines(app, emptyList())
        assertEquals("Opening a routine must preserve the direct-focus choices", defaults, FocusTimeManager.getAllowedPackages(app))
    }

    @Test fun openingRoutineScreenPreservesDirectFocusChoices() {
        val defaults = listOf("com.android.messaging")
        FocusTimeManager.setEmergencyAllowedPackages(app, defaults)
        val now = Calendar.getInstance()
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val start = (minute + 1439) % 1440
        val end = (minute + 10) % 1440
        FocusTimeManager.setAllRoutines(app, listOf(FocusRoutine(name = "QA preservar escolhas",
            startHour = start / 60, startMinute = start % 60, endHour = end / 60, endMinute = end % 60,
            allowedPackages = selected)))
        app.sendBroadcast(Intent(app, FocusRoutineAlarmReceiver::class.java))
        await("Routine lock should appear") { lockIsVisible() }
        selected.forEach { pkg ->
            val label = app.packageManager.getApplicationLabel(app.packageManager.getApplicationInfo(pkg, 0)).toString()
            await("Missing routine shortcut for $label") { find(automation.rootInActiveWindow, label) != null }
        }
        SystemClock.sleep(500)
        FocusTimeManager.setAllRoutines(app, emptyList())
        assertEquals("The routine screen must not overwrite the user's focus choices", defaults, FocusTimeManager.getAllowedPackages(app))
    }

    private fun exerciseRecents(routine: Boolean) {
        val pkg = "com.android.deskclock"
        checkNotNull(app.packageManager.getLaunchIntentForPackage(pkg))
        val label = app.packageManager.getApplicationLabel(app.packageManager.getApplicationInfo(pkg, 0)).toString()
        shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $pkg")
        await("The pre-existing task should open") {
            acceptTestAppPrompt(label)
            automation.rootInActiveWindow?.packageName?.toString() == pkg
        }
        if (routine) {
            val now = Calendar.getInstance()
            val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val start = (minute + 1439) % 1440
            val end = (minute + 10) % 1440
            FocusTimeManager.setAllRoutines(app, listOf(FocusRoutine(name = "QA Recentes",
                startHour = start / 60, startMinute = start % 60, endHour = end / 60, endMinute = end % 60,
                allowedPackages = selected)))
            app.sendBroadcast(Intent(app, FocusRoutineAlarmReceiver::class.java))
        } else {
            instrumentation.runOnMainSync { FocusTimeManager.startFocusSession(app, 10, selected) }
        }
        await("The focus lock should appear before Recents") { lockIsVisible() }
        automation.waitForIdle(300L, 5000L)
        val reblocks = instrumentation.addMonitor(FocusLockActivity::class.java.name, null, false)
        try {
          repeat(3) {
            shell("input keyevent KEYCODE_APP_SWITCH")
            SystemClock.sleep(350)
            val card = automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(label)?.firstOrNull()
            if (card != null) {
                val bounds = Rect().also { card.getBoundsInScreen(it) }
                shell("input tap ${bounds.centerX()} ${bounds.centerY()}")
            }
            // Observe the lock's reaction instead of waiting for a blocked task to draw.
            val previousReblocks = reblocks.hits
            val restored = shell("am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $pkg --activity-reorder-to-front")
            assertTrue("Android must accept the existing task request: $restored", restored.contains("Starting: Intent"))
            await("An existing task selected from Recents must trigger the lock") {
                reblocks.hits > previousReblocks && lockIsVisible()
            }
            SystemClock.sleep(1500)
            assertTrue("Lock must remain in front: ${currentWindow()}; root=${automation.rootInActiveWindow?.packageName}", lockIsVisible())
            assertTrue("The session must remain active", FocusTimeManager.isFocusTimeActive(app))
          }
        } finally {
            instrumentation.removeMonitor(reblocks)
        }
        capture(if (routine) "recents-routine" else "recents-focus")
    }

    @Test fun directFocusBlocksExistingTasksThroughRecents() = exerciseRecents(false)

    @Test fun routineBlocksExistingTasksThroughRecents() = exerciseRecents(true)
}
