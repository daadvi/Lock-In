package com.example.service

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import androidx.room.withTransaction
import com.example.BlockedActivity
import com.example.LockInApplication
import com.example.data.local.AppGroupEntity
import com.example.data.local.RestrictedAppEntity
import com.example.data.local.RestrictedWebsiteEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine

data class ActiveSessionState(
    val isRunning: Boolean = false,
    val packageName: String? = null,
    val appName: String? = null,
    val isShortVideo: Boolean = false,
    val isPictureInPicture: Boolean = false,
    val websiteDomain: String? = null,
    val remainingSeconds: Long = 0L,
    val totalLimitSeconds: Long = 0L,
    val isBlocked: Boolean = false,
    val isAppGroup: Boolean = false,
    val appGroupName: String? = null,
    val isVideoQuota: Boolean = false
)

object LimitTimerManager {
    private val scope = CoroutineScope(Dispatchers.Default)
    private var timerJob: Job? = null

    private val _sessionState = MutableStateFlow(ActiveSessionState())
    val sessionState: StateFlow<ActiveSessionState> = _sessionState.asStateFlow()

    private var currentApp: RestrictedAppEntity? = null
    private var currentGroup: AppGroupEntity? = null
    private var currentWebsite: RestrictedWebsiteEntity? = null

    @Volatile
    private var cachedMonitoredPackages: Set<String> = emptySet()
    @Volatile
    private var cachedAppsMap: Map<String, RestrictedAppEntity> = emptyMap()
    @Volatile
    private var cachedGroupsList: List<AppGroupEntity> = emptyList()
    @Volatile
    private var cachedWebsitesList: List<RestrictedWebsiteEntity> = emptyList()
    @Volatile
    private var isCacheInitialized: Boolean = false
    @Volatile
    private var currentSwitchJob: Job? = null
    @Volatile
    private var pendingStopSaveJob: Job? = null
    private val cacheReady = CompletableDeferred<Unit>()

    /**
     * Initializes real-time reactive in-memory cache of monitored packages.
     * Prevents database hit on every accessibility event for non-restricted apps.
     */
    fun init(context: Context) {
        val app = LockInApplication.instance
        app.applicationScope.launch {
            combine(app.repository.getAllAppsFlow(), app.repository.getAllAppGroupsFlow()) { apps, groups ->
                apps to groups
            }.collect { (apps, groups) ->
                cachedAppsMap = apps.associateBy { it.packageName }
                cachedGroupsList = groups
                val before = cachedMonitoredPackages
                recomputeMonitoredSet()
                val pkg = LockInAccessibilityService.foregroundPackage
                if (pkg != null && (pkg in before) != isPackageMonitored(pkg)) {
                    if (!isPackageMonitored(pkg)) stopTimer(context)
                    LockInAccessibilityService.instance?.recheckForeground()
                }
            }
        }
        app.applicationScope.launch {
            app.repository.getAllWebsitesFlow().collect { websites ->
                cachedWebsitesList = websites
            }
        }
    }

    private fun recomputeMonitoredSet() {
        val monitored = cachedAppsMap.values.filter { it.isLimited }.map { it.packageName }.toMutableSet()
        monitored.addAll(cachedGroupsList.filter { it.limitMinutes > 0 }.flatMap { it.getPackageList() })
        cachedMonitoredPackages = monitored
        isCacheInitialized = true
        cacheReady.complete(Unit)
    }

    fun isPackageMonitored(packageName: String): Boolean {
        return cachedMonitoredPackages.contains(packageName)
    }

    fun needsVideoPlaybackState(packageName: String): Boolean =
        cachedAppsMap[packageName]?.let { it.isLimited && !it.useAbsoluteTime } == true &&
            cachedGroupsList.none { it.limitMinutes > 0 && it.containsPackage(packageName) }

    fun getCachedApps(): Collection<RestrictedAppEntity> = cachedAppsMap.values

    fun getCachedWebsites(): List<RestrictedWebsiteEntity> = cachedWebsitesList

    private data class Window(
        val pkg: String, val short: Boolean, val video: Boolean, val domain: String?, val pip: Boolean
    )

    private var window: Window? = null
    private var lastTick = 0L
    private var budgetId: String? = null
    private val fractions = mutableMapOf<String, Long>()

    internal fun isDeviceInUse(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isInteractive != false &&
            context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true

    @Synchronized fun onAppForegroundChanged(
        context: Context, packageName: String, isShortVideo: Boolean, isVideoActive: Boolean = true,
        isPaused: Boolean = false, urlDomain: String? = null, isPictureInPicture: Boolean = false
    ) {
        if (!isDeviceInUse(context)) {
            stopTimer(context)
            return
        }
        if (!isPictureInPicture && LockInAccessibilityService.foregroundPackage?.let { it != packageName } == true) return
        if (BankingSecurityHelper.shouldSuspendProtection() || BankingSecurityHelper.isBankingOrFinancialApp(packageName) ||
            packageName == context.packageName ||
            (isCacheInitialized && !isPackageMonitored(packageName) && urlDomain == null)) {
            if (window != null || _sessionState.value.isRunning) stopTimer(context)
            return
        }
        val next = Window(packageName, isShortVideo, isVideoActive, urlDomain, isPictureInPicture)
        if (window == next) {
            val state = _sessionState.value
            if (state.isBlocked && currentApp?.useAbsoluteTime == false && currentGroup == null) {
                LockInAccessibilityService.instance?.leaveExhaustedVideo(packageName, isShortVideo, isPictureInPicture)
            }
            return
        }

        stopTimer(context)
        window = next
        val saved = pendingStopSaveJob
        currentSwitchJob = scope.launch {
            cacheReady.await()
            saved?.join()
            val db = LockInApplication.instance.repository
            val group = cachedGroupsList.firstOrNull { it.limitMinutes > 0 && it.containsPackage(packageName) }?.let { db.getAppGroup(it.id) }
            val website = urlDomain?.let { domain ->
                db.getAllWebsitesList().firstOrNull { domain.equals(it.domain, true) || domain.endsWith(".${it.domain}", true) }
            }
            val linkedPackage = website?.linkedPackageName ?: urlDomain?.let {
                com.example.util.AppWebsiteMapper.findAppForDomain(cachedAppsMap.values, it)?.packageName
            }
            val app = db.getApp(linkedPackage ?: packageName)?.takeIf { it.isLimited }
            val manualSite = website?.takeIf { it.linkedPackageName == null }
            val split = group == null && manualSite == null && app?.useAbsoluteTime == false
            if (split && !isVideoActive) return@launch
            val (minutes, seconds) = when {
                group != null -> group.limitMinutes to group.remainingSeconds
                manualSite != null -> manualSite.limitMinutes to manualSite.remainingSeconds
                app == null -> return@launch
                !split -> app.individualLimitMinutes to app.individualRemainingSeconds
                isShortVideo -> app.shortVideoLimitMinutes to app.shortVideoRemainingSeconds
                else -> app.longVideoLimitMinutes to app.longVideoRemainingSeconds
            }
            if (minutes <= 0) return@launch
            val name = group?.name ?: manualSite?.domain ?: app?.appName ?: packageName
            val label = when {
                !split -> name
                isShortVideo -> if (packageName.contains("instagram")) "$name (Reels)" else "$name (Shorts)"
                else -> "$name (Vídeo Longo)"
            }
            synchronized(this@LimitTimerManager) {
                if (window !== next) return@launch
                if (!isDeviceInUse(context)) {
                    stopTimer(context)
                    return@launch
                }
                if (BankingSecurityHelper.shouldSuspendProtection() ||
                    !next.pip && LockInAccessibilityService.foregroundPackage?.let { it != next.pkg } == true) return@launch
                currentGroup = group
                currentWebsite = manualSite
                currentApp = if (group == null && manualSite == null) app else null
                budgetId = when {
                    group != null -> "group:${group.id}"
                    manualSite != null -> "site:${manualSite.id}"
                    else -> "${app?.packageName}:${if (split) isShortVideo else "app"}"
                }
                lastTick = SystemClock.elapsedRealtime()
                val state = ActiveSessionState(
                    isRunning = seconds > 0, isBlocked = seconds <= 0, packageName = packageName,
                    appName = label, isShortVideo = isShortVideo, isPictureInPicture = next.pip,
                    websiteDomain = urlDomain, remainingSeconds = seconds.coerceAtLeast(0), totalLimitSeconds = minutes * 60L,
                    isAppGroup = group != null, appGroupName = group?.name, isVideoQuota = split
                )
                _sessionState.value = state
                if (state.isBlocked) {
                    enforce(context, state)
                } else {
                    FloatingIslandService.showIsland(context)
                    startTicker(context, next)
                }
            }
        }
    }

    private fun enforce(context: Context, state: ActiveSessionState) {
        val pkg = state.packageName ?: return
        if (!isDeviceInUse(context) || BankingSecurityHelper.shouldSuspendProtection()) return
        if (currentApp?.useAbsoluteTime == false || state.isPictureInPicture && LockInAccessibilityService.foregroundPackage != pkg) {
            LockInAccessibilityService.instance?.leaveExhaustedVideo(pkg, state.isShortVideo, state.isPictureInPicture)
        } else {
            triggerBlockScreen(context, state.appName ?: pkg, pkg)
        }
    }

    private fun chargeElapsed(context: Context): ActiveSessionState {
        val state = _sessionState.value
        val id = budgetId ?: return state
        if (!state.isRunning) return state
        // A delayed screen-off callback must not charge the interval spent asleep or locked.
        if (!isDeviceInUse(context)) return state
        val now = SystemClock.elapsedRealtime()
        val millis = (now - lastTick).coerceAtLeast(0) + (fractions[id] ?: 0)
        lastTick = now
        val seconds = (state.remainingSeconds - millis / 1000L).coerceAtLeast(0)
        fractions[id] = if (seconds == 0L) 0 else millis % 1000L
        return state.copy(remainingSeconds = seconds, isRunning = seconds > 0, isBlocked = seconds == 0L)
    }

    private fun startTicker(context: Context, owner: Window) {
        timerJob = scope.launch {
            var savedAt = _sessionState.value.remainingSeconds
            while (isActive) {
                delay(1000L)
                synchronized(this@LimitTimerManager) {
                    if (window !== owner) return@launch
                    if (!isDeviceInUse(context)) {
                        stopTimer(context)
                        return@launch
                    }
                    val state = chargeElapsed(context)
                    _sessionState.value = state
                    if (savedAt - state.remainingSeconds >= 4 || state.isBlocked) {
                        queueSave(state, scope)
                        savedAt = state.remainingSeconds
                    }
                    if (state.isBlocked) {
                        FloatingIslandService.hideIsland(context)
                        enforce(context, state)
                        return@launch
                    }
                }
            }
        }
    }

    // Writes belong to the quota captured at the transition. A later window must never cancel that save.
    private fun queueSave(state: ActiveSessionState, persistenceScope: CoroutineScope) {
        val group = currentGroup
        val website = currentWebsite
        val entity = currentApp
        if (group == null && website == null && entity == null) return
        val previous = pendingStopSaveJob
        pendingStopSaveJob = persistenceScope.launch {
            previous?.join()
            val app = LockInApplication.instance
            val db = app.repository
            val seconds = state.remainingSeconds
            app.database.withTransaction {
                when {
                    group != null -> db.getAppGroup(group.id)?.takeIf { it.limitMinutes == group.limitMinutes }?.let {
                        db.updateAppGroup(it.copy(remainingSeconds = seconds, isBlocked = seconds == 0L))
                    }
                    website != null -> db.getAllWebsitesList().firstOrNull { it.id == website.id && it.limitMinutes == website.limitMinutes }?.let {
                        db.updateWebsite(it.copy(remainingSeconds = seconds, isBlocked = seconds == 0L))
                    }
                    entity != null -> {
                        val row = db.getApp(entity.packageName) ?: return@withTransaction
                        if (!row.isLimited || row.useAbsoluteTime != entity.useAbsoluteTime) return@withTransaction
                        val updated = when {
                            row.useAbsoluteTime && row.individualLimitMinutes == entity.individualLimitMinutes ->
                                row.copy(individualRemainingSeconds = seconds, isBlocked = seconds == 0L)
                            row.useAbsoluteTime -> return@withTransaction
                            state.isShortVideo && row.shortVideoLimitMinutes == entity.shortVideoLimitMinutes ->
                                row.copy(shortVideoRemainingSeconds = seconds, isBlocked = false)
                            !state.isShortVideo && row.longVideoLimitMinutes == entity.longVideoLimitMinutes ->
                                row.copy(longVideoRemainingSeconds = seconds, isBlocked = false)
                            else -> return@withTransaction
                        }
                        val saved = if (row.useAbsoluteTime) updated else updated.copy(individualRemainingSeconds = updated.totalAvailableSeconds)
                        db.updateApp(saved)
                        db.getAllWebsitesList().filter { it.linkedPackageName == saved.packageName }.forEach {
                            db.updateWebsite(it.copy(remainingSeconds = saved.totalAvailableSeconds, isBlocked = saved.useAbsoluteTime && saved.isLimitDepleted))
                        }
                    }
                }
            }
        }
    }

    @Synchronized internal fun stopTimer(context: Context, persistenceScope: CoroutineScope = scope) {
        currentSwitchJob?.cancel()
        currentSwitchJob = null
        timerJob?.cancel()
        timerJob = null
        if (_sessionState.value.isRunning) queueSave(chargeElapsed(context), persistenceScope)
        val wasVisible = _sessionState.value.isRunning || _sessionState.value.isBlocked
        window = null
        budgetId = null
        _sessionState.value = ActiveSessionState()
        currentGroup = null
        currentApp = null
        currentWebsite = null
        if (wasVisible) FloatingIslandService.hideIsland(context)
    }

    internal suspend fun finishDay(context: Context) {
        val pending = synchronized(this) {
            stopTimer(context)
            fractions.clear()
            pendingStopSaveJob
        }
        pending?.join()
    }

    private fun triggerBlockScreen(context: Context, appOrSiteName: String, packageName: String? = null) {
        if (BankingSecurityHelper.shouldSuspendProtection()) return
        if (!_sessionState.value.isPictureInPicture && LockInAccessibilityService.foregroundPackage?.let { it != packageName } == true) return

        val intent = Intent(context, BlockedActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(BlockedActivity.EXTRA_BLOCKED_TARGET, appOrSiteName)
            putExtra(BlockedActivity.EXTRA_APP_NAME, appOrSiteName)
            if (packageName != null) {
                putExtra(BlockedActivity.EXTRA_PACKAGE_NAME, packageName)
                putExtra(BlockedActivity.EXTRA_PROHIBITED_PACKAGE, packageName)
            }
            putExtra(
                BlockedActivity.EXTRA_BLOCKED_REASON,
                "Você já excedeu o limite de uso deste app"
            )
            putExtra(BlockedActivity.EXTRA_IS_DEPLETED_LIMIT, true)
        }
        try {
            com.example.util.XiaomiCompatibilityHelper.safelyStartActivity(context, intent)
        } catch (e: Exception) {
            android.util.Log.e("LimitTimerManager", "Failed to launch BlockedActivity", e)
        }
    }
}
