package com.example.service

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.example.data.local.RestrictedAppEntity
import com.example.ui.screens.ChartBarData
import com.example.ui.screens.StatsPeriod
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class InstallFilterMode(val label: String) {
    BEFORE("Antes"),
    AFTER("Depois")
}

data class DeviceAppUsageItem(
    val packageName: String,
    val appName: String,
    val foregroundMinutes: Int,
    val isRestricted: Boolean,
    val limitMinutes: Int = 0
)

data class DeviceStatsResult(
    val chartBars: List<ChartBarData>,
    val totalDeviceMinutes: Int,
    val totalRestrictedMinutes: Int,
    val topApps: List<DeviceAppUsageItem>,
    val periodLabel: String,
    val status: UsageDataStatus
)

enum class UsageDataStatus { AVAILABLE, EMPTY, PERMISSION_REQUIRED, ERROR }

object DeviceUsageStatsHelper {

    private fun getAppInstallTime(context: Context): Long {
        @Suppress("DEPRECATION")
        return context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
    }

    fun hasUsageAccessPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun getIgnoredPackages(context: Context): Set<String> {
        val set = mutableSetOf(
            context.packageName,
            "android",
            "com.android.systemui",
            "com.google.android.googlequicksearchbox",
            "com.google.android.inputmethod.latin",
            "com.android.settings"
        )
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolveInfo = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            resolveInfo?.activityInfo?.packageName?.let { set.add(it) }
        } catch (_: Exception) {}
        return set
    }

    fun queryDeviceStats(
        context: Context,
        period: StatsPeriod,
        offset: Int,
        restrictedApps: List<RestrictedAppEntity>,
        filterMode: InstallFilterMode = InstallFilterMode.AFTER
    ): DeviceStatsResult {
        fun unavailable(status: UsageDataStatus) = DeviceStatsResult(emptyList(), 0, 0, emptyList(), "", status)
        return try {
            if (!hasUsageAccessPermission(context)) return unavailable(UsageDataStatus.PERMISSION_REQUIRED)
            val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return unavailable(UsageDataStatus.ERROR)
            val install = getAppInstallTime(context)
            val now = System.currentTimeMillis()
            val before = filterMode == InstallFilterMode.BEFORE
            val calendar = Calendar.getInstance().apply {
                timeInMillis = if (before) (install - 1).coerceAtLeast(0) else now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val field = when (period) {
                StatsPeriod.DAY -> Calendar.DAY_OF_YEAR
                StatsPeriod.WEEK -> {
                    calendar.add(Calendar.DAY_OF_YEAR, -((calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7))
                    Calendar.WEEK_OF_YEAR
                }
                StatsPeriod.MONTH -> { calendar.set(Calendar.DAY_OF_MONTH, 1); Calendar.MONTH }
                StatsPeriod.YEAR -> { calendar.set(Calendar.DAY_OF_YEAR, 1); Calendar.YEAR }
            }
            calendar.add(field, offset)
            val first = calendar.timeInMillis
            val limit = (calendar.clone() as Calendar).apply { add(field, 1) }.timeInMillis
            val start = if (before) first else maxOf(first, install)
            val end = minOf(limit, if (before) install else now)
            val locale = Locale("pt", "BR")
            fun date(pattern: String, millis: Long) = SimpleDateFormat(pattern, locale).format(Date(millis))
            val label = when (period) {
                StatsPeriod.DAY -> date("d 'de' MMMM, yyyy", first)
                StatsPeriod.WEEK -> date("d MMM", first) + " – " + date("d MMM yyyy", limit - 1)
                StatsPeriod.MONTH -> date("MMMM yyyy", first)
                StatsPeriod.YEAR -> date("yyyy", first)
            }
            val restricted = restrictedApps.associateBy { it.packageName }
            if (end <= start) return buildResult(context, emptyList(), emptyMap(), restricted, label)

            val ignored = getIgnoredPackages(context)
            val totals = mutableMapOf<String, Long>()
            val buckets = mutableListOf<ChartBarData>()
            if (period == StatsPeriod.DAY) {
                val hourly = LongArray(24)
                readEvents(manager, start, end, ignored) { pkg, from, until ->
                    totals[pkg] = totals.getOrDefault(pkg, 0L) + until - from
                    var cursor = from
                    while (cursor < until) {
                        calendar.timeInMillis = cursor
                        val hour = calendar.get(Calendar.HOUR_OF_DAY)
                        calendar.set(Calendar.MINUTE, 0)
                        calendar.set(Calendar.SECOND, 0)
                        calendar.set(Calendar.MILLISECOND, 0)
                        calendar.add(Calendar.HOUR_OF_DAY, 1)
                        val next = calendar.timeInMillis.coerceIn(cursor + 1, until)
                        hourly[hour] += next - cursor
                        cursor = next
                    }
                }
                if (totals.isEmpty()) {
                    readDailyTotals(manager, start, end, ignored).forEach { (_, pkg, millis) ->
                        totals[pkg] = totals.getOrDefault(pkg, 0L) + millis
                    }
                } else {
                    hourly.forEachIndexed { hour, millis ->
                        val minutes = (millis / 60_000L).toInt()
                        buckets.add(ChartBarData("${hour}h", minutes, "${hour}h · $minutes min"))
                    }
                }
            } else {
                val slotFormat = if (period == StatsPeriod.YEAR) "MMM" else if (period == StatsPeriod.WEEK) "EEE" else "d"
                val calendarField = if (period == StatsPeriod.YEAR) Calendar.MONTH else Calendar.DAY_OF_YEAR
                val boundary = Calendar.getInstance()
                fun dayStart(time: Long): Long {
                    boundary.timeInMillis = time
                    boundary.set(Calendar.HOUR_OF_DAY, 0)
                    boundary.set(Calendar.MINUTE, 0)
                    boundary.set(Calendar.SECOND, 0)
                    boundary.set(Calendar.MILLISECOND, 0)
                    return boundary.timeInMillis
                }
                val perDay = readDailyTotals(manager, start, end, ignored).groupBy { dayStart(it.first) }
                val eventDays = mutableMapOf<Long, MutableMap<String, Long>>()
                readEvents(manager, start, end, ignored) { pkg, from, until ->
                    var cursor = from
                    while (cursor < until) {
                        val day = dayStart(cursor)
                        boundary.add(Calendar.DAY_OF_YEAR, 1)
                        val next = minOf(boundary.timeInMillis, until)
                        val totalsForDay = eventDays.getOrPut(day) { mutableMapOf() }
                        totalsForDay[pkg] = totalsForDay.getOrDefault(pkg, 0L) + next - cursor
                        cursor = next
                    }
                }
                while (calendar.timeInMillis < limit) {
                    val bucketStart = calendar.timeInMillis
                    val bucketEnd = (calendar.clone() as Calendar).apply { add(calendarField, 1) }.timeInMillis
                    var duration = 0L
                    while (calendar.timeInMillis < bucketEnd) {
                        val day = calendar.timeInMillis
                        calendar.add(Calendar.DAY_OF_YEAR, 1)
                        val from = maxOf(start, day)
                        val until = minOf(end, calendar.timeInMillis)
                        if (from >= until) continue
                        val records = perDay[day].orEmpty()
                        val eventTotals = eventDays[day]
                        val partialDay = from != day || until != calendar.timeInMillis
                        if (eventTotals != null && (records.isEmpty() || partialDay)) {
                            eventTotals.forEach { (pkg, millis) ->
                                duration += millis
                                totals[pkg] = totals.getOrDefault(pkg, 0L) + millis
                            }
                        } else {
                            records.forEach { (_, pkg, millis) ->
                                duration += millis
                                totals[pkg] = totals.getOrDefault(pkg, 0L) + millis
                            }
                        }
                    }
                    val minutes = (duration / 60_000L).toInt()
                    val description = date(if (period == StatsPeriod.YEAR) "MMMM yyyy" else "d MMM", bucketStart)
                    buckets.add(ChartBarData(date(slotFormat, bucketStart), minutes, "$description · $minutes min"))
                }
            }
            buildResult(context, buckets, totals, restricted, label)
        } catch (_: SecurityException) {
            unavailable(UsageDataStatus.PERMISSION_REQUIRED)
        } catch (_: Exception) {
            unavailable(UsageDataStatus.ERROR)
        }
    }

    private fun readDailyTotals(
        manager: UsageStatsManager, start: Long, end: Long, ignored: Set<String>
    ): List<Triple<Long, String, Long>> {
        // Android can return whole buckets that extend past either requested boundary.
        val stats = checkNotNull(manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end))
        return stats.filter { it.firstTimeStamp >= start && it.lastTimeStamp <= end &&
            it.packageName !in ignored && it.totalTimeInForeground > 0 }
            .map { Triple(it.firstTimeStamp, it.packageName, it.totalTimeInForeground) }
    }

    private fun readEvents(
        manager: UsageStatsManager, start: Long, end: Long, ignored: Set<String>,
        record: (String, Long, Long) -> Unit
    ) {
        val events = checkNotNull(manager.queryEvents((start - 86_400_000L).coerceAtLeast(0L), end))
        val event = UsageEvents.Event()
        var active: String? = null
        var resumed = start
        fun close(at: Long) {
            val from = maxOf(start, resumed)
            active?.let { if (at > from) record(it, from, at) }
            active = null
        }
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    close(event.timeStamp)
                    active = event.packageName?.takeUnless { it in ignored }
                    resumed = event.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED ->
                    if (event.packageName == active) close(event.timeStamp)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN,
                UsageEvents.Event.DEVICE_SHUTDOWN, UsageEvents.Event.DEVICE_STARTUP -> close(event.timeStamp)
            }
        }
        close(end)
    }

    private fun buildResult(
        context: Context,
        bars: List<ChartBarData>,
        packageTimeMap: Map<String, Long>,
        restrictedMap: Map<String, RestrictedAppEntity>,
        periodLabel: String
    ): DeviceStatsResult {
        val pm = context.packageManager
        val appUsageList = mutableListOf<DeviceAppUsageItem>()

        var totalDeviceMillis = 0L
        var totalRestrictedMillis = 0L

        packageTimeMap.forEach { (pkg, millis) ->
            totalDeviceMillis += millis
            val isRestricted = restrictedMap.containsKey(pkg) && restrictedMap[pkg]?.isLimited == true
            if (isRestricted) {
                totalRestrictedMillis += millis
            }

            val appName = try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                appInfo.loadLabel(pm).toString()
            } catch (_: Exception) {
                pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            }

            val mins = (millis / 60_000L).toInt()
            if (millis > 0) {
                val limitMinutes = restrictedMap[pkg]?.individualLimitMinutes ?: 0
                appUsageList.add(
                    DeviceAppUsageItem(
                        packageName = pkg,
                        appName = appName,
                        foregroundMinutes = mins,
                        isRestricted = isRestricted,
                        limitMinutes = limitMinutes
                    )
                )
            }
        }

        val sortedApps = appUsageList.sortedByDescending { packageTimeMap[it.packageName] }

        val totalDeviceMinutes = (totalDeviceMillis / 60_000L).toInt()
        val totalRestrictedMinutes = (totalRestrictedMillis / 60_000L).toInt()

        return DeviceStatsResult(
            chartBars = bars,
            totalDeviceMinutes = totalDeviceMinutes,
            totalRestrictedMinutes = totalRestrictedMinutes,
            topApps = sortedApps,
            periodLabel = periodLabel,
            status = if (totalDeviceMillis > 0) UsageDataStatus.AVAILABLE else UsageDataStatus.EMPTY
        )
    }

    const val EXTRA_PACKAGE_NAME = InstallationBlockerHelper.EXTRA_PACKAGE_NAME
    const val EXTRA_APP_NAME = InstallationBlockerHelper.EXTRA_APP_NAME
    const val EXTRA_BLOCKED_REASON = InstallationBlockerHelper.EXTRA_BLOCKED_REASON

    const val DEFAULT_APP_NAME = InstallationBlockerHelper.DEFAULT_APP_NAME
    const val DEFAULT_BLOCKED_REASON = InstallationBlockerHelper.DEFAULT_BLOCKED_REASON

    val BLOCKED_INSTALLER_PACKAGES = InstallationBlockerHelper.BLOCKED_INSTALLER_PACKAGES

    /**
     * Checks if the foreground application in the last 5 seconds belongs to a known installer
     * or Google Play Store, and blocks it if detected.
     */
    fun checkAndBlockInstallation(context: Context, detectedPackage: String? = null): Boolean {
        return InstallationBlockerHelper.checkAndBlockInstallation(context, detectedPackage)
    }

    fun isInstallerPackage(packageName: String?): Boolean {
        return InstallationBlockerHelper.isInstallerPackage(packageName)
    }

    fun getForegroundPackageLast5Seconds(context: Context): String? {
        return InstallationBlockerHelper.getForegroundPackageLast5Seconds(context)
    }

    fun triggerBlockedActivity(
        context: Context,
        detectedPackage: String,
        appName: String = DEFAULT_APP_NAME,
        blockedReason: String = DEFAULT_BLOCKED_REASON
    ) {
        InstallationBlockerHelper.triggerBlockedActivity(context, detectedPackage, appName, blockedReason)
    }
}
