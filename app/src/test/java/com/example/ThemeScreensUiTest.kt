package com.example

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.service.FocusTimeManager
import com.example.ui.screens.FocusTimeScreen
import com.example.ui.screens.FriendsPanelScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.theme.LockInTheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowUsageStatsManager.UsageStatsBuilder

@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(ExperimentalTestApi::class, com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
class ThemeScreensUiTest(private val theme: String) {
    @get:Rule val compose = createComposeRule()
    private val context get() = LockInApplication.instance

    private fun todayUsageStart(now: Long): Long = maxOf(now - 3_600_000,
        java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes() = listOf(arrayOf("LIGHT"), arrayOf("DARK"))
    }

    @Before fun installSampleAppsAndUsage() {
        val pm = shadowOf(context.packageManager)
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        listOf("com.whatsapp" to "WhatsApp", "com.google.android.apps.maps" to "Google Maps",
            "com.google.android.apps.messaging" to "Mensagens SMS").forEach { (pkg, label) ->
            val info = ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = label }
            pm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = info })
            pm.addResolveInfoForIntent(launcher, ResolveInfo().apply {
                activityInfo = ActivityInfo().apply { packageName = pkg; name = "$pkg.MainActivity"; applicationInfo = info }
            })
        }
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        shadowOf(ops).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName, AppOpsManager.MODE_ALLOWED)
        val now = System.currentTimeMillis()
        val usage = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        shadowOf(usage).addUsageStats(UsageStatsManager.INTERVAL_DAILY, UsageStatsBuilder.newBuilder()
            .setPackageName("com.whatsapp").setFirstTimeStamp(todayUsageStart(now))
            .setLastTimeStamp(now).setTotalTimeInForeground(180_000).build())
        FocusTimeManager.setEmergencyAllowedPackages(context, listOf("com.whatsapp"))
    }

    private fun screenshot(name: String, node: SemanticsNodeInteraction = compose.onRoot()) {
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        node.captureRoboImage("build/outputs/theme/${theme.lowercase()}-$name.png",
            roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record))
    }

    /** Checks rendered pixels, including nested controls, rather than matching color constants. */
    private fun assertNoLightPanel(tag: String) {
        if (theme != "DARK") return
        // Roborazzi draws with Robolectric's native renderer; PixelCopy-based captureToImage
        // waits for a device window redraw that is not available in this JVM environment.
        val file = File("build/outputs/theme/panels/$tag.png")
        file.delete()
        compose.onNodeWithTag(tag).captureRoboImage(file.path,
            roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record))
        val pixels = checkNotNull(ImageIO.read(file))
        var light = 0
        var samples = 0
        for (y in 0 until pixels.height step 2) for (x in 0 until pixels.width step 2) {
            val pixel = pixels.getRGB(x, y)
            if ((pixel shr 16 and 255) > 191 && (pixel shr 8 and 255) > 191 && (pixel and 255) > 191) light++
            samples++
        }
        val lightFraction = light.toFloat() / samples
        assertTrue("$tag has a light panel: ${(lightFraction * 100).toInt()}% bright pixels", lightFraction < 0.16f)
    }

    @Test fun focusTimeCardsPresetsAndTimePickerUseSelectedTheme() {
        compose.setContent { LockInTheme(themeMode = theme) { FocusTimeScreen(onBack = {}) } }
        compose.waitUntil(5000) { compose.onAllNodesWithText("15m").fetchSemanticsNodes().isNotEmpty() }
        screenshot("focus-time")
        assertNoLightPanel("focus_warning_card")
        compose.onNodeWithTag("focus_content").performScrollToIndex(2)
        screenshot("focus-apps")
        assertNoLightPanel("focus_allowed_apps_card")
        compose.onNodeWithText("Liberado durante o foco").assertExists()
        compose.onNodeWithTag("focus_content").performScrollToIndex(0)
        compose.onNodeWithText("Personalizar").performClick()
        val picker = compose.onNodeWithTag("cmf_time_picker_dialog")
        picker.assertExists()
        screenshot("focus-time-picker", picker)
        assertNoLightPanel("cmf_time_picker_dialog")
    }

    @Test fun statisticsShowsMeasuredAppsAndTotalsInSelectedTheme() {
        compose.setContent { LockInTheme(themeMode = theme) { StatisticsScreen(emptyList(), emptyList(), onBack = {}) } }
        compose.waitUntil(20000) { compose.onAllNodesWithTag("stats_chart_card").fetchSemanticsNodes().isNotEmpty() }
        screenshot("statistics")
        assertNoLightPanel("stats_chart_card")
        compose.onNodeWithText("O Android disponibilizou apenas o total do período.").assertExists()
        compose.onNodeWithTag("stats_content").performScrollToNode(hasText("WhatsApp"))
        screenshot("statistics-apps")
        assertNoLightPanel("stats_monitored_time_tile")
        compose.onNodeWithText("WhatsApp").assertExists()
        compose.onAllNodesWithText("3 min").assertCountEquals(2)
        compose.onNodeWithText("0 min").assertExists()
    }

    @Test fun statisticsDistinguishesMissingPermissionFromAnEmptyPeriod() {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        shadowOf(ops).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName, AppOpsManager.MODE_IGNORED)
        compose.setContent { LockInTheme(themeMode = theme) { StatisticsScreen(emptyList(), emptyList(), onBack = {}) } }
        compose.waitUntil(5000) { compose.onAllNodesWithText("Permita o acesso ao uso").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Abrir configurações").assertExists()
        compose.onNodeWithTag("stats_chart_card").assertDoesNotExist()
        shadowOf(ops).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName, AppOpsManager.MODE_ALLOWED)
        compose.onNodeWithContentDescription("Período anterior").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("Sem uso registrado").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("stats_chart_card").assertDoesNotExist()
        compose.onNodeWithText("WhatsApp").assertDoesNotExist()
    }

    @Test fun appUsageBarsMatchMeasuredMinutesAcrossAllPeriods() {
        val now = System.currentTimeMillis()
        val usage = shadowOf(context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager)
        usage.addUsageStats(UsageStatsManager.INTERVAL_DAILY, UsageStatsBuilder.newBuilder()
            .setPackageName("com.google.android.apps.maps").setFirstTimeStamp(todayUsageStart(now))
            .setLastTimeStamp(now).setTotalTimeInForeground(90_000).build())
        usage.addUsageStats(UsageStatsManager.INTERVAL_DAILY, UsageStatsBuilder.newBuilder()
            .setPackageName("com.google.android.apps.messaging").setFirstTimeStamp(todayUsageStart(now))
            .setLastTimeStamp(now).setTotalTimeInForeground(20_000).build())
        compose.setContent { LockInTheme(themeMode = theme) { StatisticsScreen(emptyList(), emptyList(), onBack = {}) } }
        for (period in listOf("Dia", "Semana", "Mês", "Ano")) {
            compose.onNodeWithTag("stats_content").performScrollToIndex(0)
            compose.onNode(hasText(period) and hasClickAction()).performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("stats_chart_card").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("stats_content").performScrollToNode(hasText("WhatsApp"))
            val track = compose.onNodeWithTag("stats_app_track_com.whatsapp").fetchSemanticsNode().boundsInRoot
            val fill = compose.onNodeWithTag("stats_app_fill_com.whatsapp").fetchSemanticsNode().boundsInRoot
            assertTrue("Most-used app should fill the bar in $period", kotlin.math.abs(track.width - fill.width) < 1f)
            compose.onNodeWithTag("stats_content").performScrollToNode(hasText("Google Maps"))
            val mapsTrack = compose.onNodeWithTag("stats_app_track_com.google.android.apps.maps").fetchSemanticsNode().boundsInRoot
            val mapsFill = compose.onNodeWithTag("stats_app_fill_com.google.android.apps.maps").fetchSemanticsNode().boundsInRoot
            assertTrue("One minute should be one third of three minutes in $period", kotlin.math.abs(mapsFill.width / mapsTrack.width - 1f / 3f) < .02f)
            compose.onNodeWithTag("stats_content").performScrollToNode(hasText("Mensagens SMS"))
            compose.onNodeWithTag("stats_app_track_com.google.android.apps.messaging").assertExists()
            compose.onNodeWithTag("stats_app_fill_com.google.android.apps.messaging").assertDoesNotExist()
        }
    }

    @Test fun unavailableUsageServiceIsReportedAsAnError() {
        val missingService = object : android.content.ContextWrapper(context) {
            override fun getSystemService(name: String): Any? =
                if (name == Context.USAGE_STATS_SERVICE) null else super.getSystemService(name)
        }
        val stats = com.example.service.DeviceUsageStatsHelper.queryDeviceStats(
            missingService, com.example.ui.screens.StatsPeriod.DAY, 0, emptyList()
        )
        org.junit.Assert.assertEquals(com.example.service.UsageDataStatus.ERROR, stats.status)
        assertTrue(stats.chartBars.isEmpty() && stats.topApps.isEmpty())
    }

    @Test fun statisticsUsesObservedHoursAndStopsAtScreenOff() {
        val usage = shadowOf(context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager)
        val hour = java.util.Calendar.getInstance().apply {
            // Use a completed day so a run before 9am never puts these events in the future.
            add(java.util.Calendar.DAY_OF_YEAR, -1)
            set(java.util.Calendar.HOUR_OF_DAY, 9)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        usage.addEvent("com.whatsapp", hour - 60_000L, UsageEvents.Event.ACTIVITY_RESUMED)
        usage.addEvent("android", hour + 120_000L, UsageEvents.Event.SCREEN_NON_INTERACTIVE)
        val stats = com.example.service.DeviceUsageStatsHelper.queryDeviceStats(
            context, com.example.ui.screens.StatsPeriod.DAY, -1,
            listOf(com.example.data.local.RestrictedAppEntity(packageName = "com.whatsapp", appName = "WhatsApp", isLimited = true))
        )
        org.junit.Assert.assertEquals(3, stats.totalDeviceMinutes)
        org.junit.Assert.assertEquals(3, stats.totalRestrictedMinutes)
        org.junit.Assert.assertEquals(1, stats.chartBars[8].valueMinutes)
        org.junit.Assert.assertEquals(2, stats.chartBars[9].valueMinutes)
        org.junit.Assert.assertEquals(3, stats.chartBars.sumOf { it.valueMinutes })
    }

    @Test fun friendsJoinButtonUsesThemeAndSwitchingPreservesTypedCode() {
        var selectedTheme by mutableStateOf(theme)
        compose.setContent { LockInTheme(themeMode = selectedTheme) { FriendsPanelScreen(onBack = {}) } }
        val field = compose.onNodeWithTag("friends_code_input_field")
        field.performTextInput("LCK-1234")
        screenshot("friends")
        assertNoLightPanel("friends_join_party_button")
        compose.runOnIdle { selectedTheme = if (theme == "DARK") "LIGHT" else "DARK" }
        compose.waitForIdle()
        field.assertTextContains("LCK-1234")
    }
}
