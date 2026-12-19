package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.example.R
import com.example.util.XiaomiCompatibilityHelper

class LockInAccessibilityService : AccessibilityService() {

    private var screenReceiver: ScreenLockReceiver? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val eventThread = HandlerThread("lockin-accessibility")
    internal val eventHandler by lazy { eventThread.start(); Handler(eventThread.looper) }
    private val queuedEvents = ArrayDeque<AccessibilityEvent>()
    @Volatile private var processingStopped = false
    @Volatile private var windowGeneration = 0L
    private val drainEvents = Runnable {
        while (!processingStopped) {
            val event = synchronized(queuedEvents) { queuedEvents.removeFirstOrNull() } ?: break
            try { processAccessibilityEvent(event) } finally { event.recycle() }
        }
    }
    private val scanBudget = NodeScanBudget()
    private fun currentWindowPackage(): String? {
        val root = if (Build.VERSION.SDK_INT >= 33) getRootInActiveWindow(0) else rootInActiveWindow
        return try { root?.packageName?.toString() } finally { root?.recycle() }
    }
    private val focusWindowCheckQueued = java.util.concurrent.atomic.AtomicBoolean(false)
    private val pendingFocusWindowCheck = Runnable(::checkFocusWindow)

    private fun checkFocusWindow() {
        focusWindowCheckQueued.set(false)
        if (processingStopped || getSystemService(android.os.PowerManager::class.java)?.isInteractive == false) return
        val focusActive = FocusTimeManager.policySnapshot(applicationContext).active
        if (!focusActive && !ScreenTimeManager.isLockoutActive(applicationContext)) return
        if (BankingSecurityHelper.shouldSuspendProtection()) return
        val generation = windowGeneration
        val current = currentWindowPackage()
        if (processingStopped) return
        if (current == null || generation != windowGeneration || current == "com.android.systemui") {
            scheduleFocusWindowCheck(1000L)
            return
        }
        foregroundPackage = current
        BankingSecurityHelper.onForegroundChanged(applicationContext, current)
        if (BankingSecurityHelper.shouldSuspendProtection() || current == packageName ||
            isFocusSystemHelperPackage(current) || FocusTimeManager.isPackageAllowed(applicationContext, current)) return
        if (focusActive) FocusTimeManager.bringFocusLockToFront(applicationContext)
        else ScreenTimeManager.bringLockoutToFront(applicationContext)
        // Starting an activity does not confirm that Android actually displayed it.
        scheduleFocusWindowCheck(1000L)
    }

    private fun scheduleFocusWindowCheck(delayMillis: Long) {
        if (focusWindowCheckQueued.compareAndSet(false, true)) {
            eventHandler.postDelayed(pendingFocusWindowCheck, delayMillis)
        }
    }

    private fun isFocusSystemHelperPackage(pkg: String): Boolean = pkg == "com.android.systemui" ||
        pkg.contains("inputmethod") || pkg.contains("keyboard") || pkg == "android" ||
        pkg == "com.google.android.permissioncontroller" || pkg == "com.android.permissioncontroller" ||
        pkg.contains("incallui") || pkg.contains("callui") || pkg.contains("telecom") ||
        PhoneAppHelper.isPhoneDialerApp(applicationContext, pkg)
    private val uninstallOverlay by lazy { UninstallChallengeOverlay(this) }
    private var depletedLimitOverlay: DepletedLimitOverlay? = null
    private var uninstallActionClickedEpoch = 0L
    private var pendingUninstallPackage: String? = null
    private val pendingUninstallCheck = Runnable {
        if (BankingSecurityHelper.shouldSuspendProtection()) return@Runnable
        val pkg = pendingUninstallPackage ?: return@Runnable
        pendingUninstallPackage = null
        scanBudget.reset()
        runCatching { checkUninstallAttempt(pkg, System.currentTimeMillis()) }
    }
    private fun isUninstallSurface(pkg: String): Boolean = pkg.contains("settings") || pkg.contains("installer") ||
        pkg.contains("securitycenter") || pkg.contains("launcher") || pkg.contains("home") || pkg == "com.android.vending" || pkg == "android"

    internal fun showUninstallChallenge(mode: String): Boolean {
        if (DeviceAdminManager.isUninstallAuthorized(this) || BankingSecurityHelper.shouldSuspendProtection()) return false
        if (Looper.myLooper() != Looper.getMainLooper()) {
            val show = java.util.concurrent.FutureTask {
                if (processingStopped || BankingSecurityHelper.shouldSuspendProtection()) false else uninstallOverlay.show(mode)
            }
            mainHandler.post(show)
            return try { show.get(1, java.util.concurrent.TimeUnit.SECONDS) } catch (_: Exception) {
                show.cancel(false)
                false
            }
        }
        return uninstallOverlay.show(mode)
    }


    // Debounce and caching state to guarantee zero main-thread ANR / freeze
    private var lastProcessedPackage: String? = null
    private var lastContentChangeProcessedEpoch = 0L

    private var lastPlayStoreBlockEpoch = 0L
    private var lastPlayStoreScanEpoch = 0L
    private var lastBlacklistLaunchEpoch = 0L
    private var lastAppRoutineBlockEpoch = 0L

    private var lastUninstallInterceptEpoch = 0L
    private var lastUninstallInterceptPackage: String? = null
    private var lastUninstallScanEpoch = 0L

    private var lastBrowserCheckEpoch = 0L
    private var cachedBrowserUrl: String? = null
    private var lastBrowserPackage: String? = null

    private var lastShortVideoCheckEpoch = 0L
    private var cachedShortVideoResult = false
    private var lastShortVideoPackage: String? = null

    private var cachedPipPackage: String? = null
    private val lockInNamePattern = Regex("""\b(lock[\s\-_]*in|lockin)\b""", RegexOption.IGNORE_CASE)
    private var lastWebsiteBlockEpoch: Long = 0L

    private val browserPackages = listOf(
        "com.android.chrome",
        "com.google.android.apps.chrome",
        "com.android.browser",
        "com.sec.android.app.sbrowser",
        "org.mozilla.firefox",
        "org.mozilla.focus",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.opera.gx.stable",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
        "com.kiwibrowser.browser",
        "com.yandex.browser",
        "com.UCMobile.intl",
        "com.quark.browser"
    )

    private var lastFormatExit = 0L
    private val pendingVideoStateRunnable = Runnable { refreshVideoState() }

    private fun refreshVideoState() {
        if (processingStopped || BankingSecurityHelper.shouldSuspendProtection() ||
            getSystemService(android.os.PowerManager::class.java)?.isInteractive == false) return
        scanBudget.reset()
        var root: AccessibilityNodeInfo? = null
        try {
            root = rootInActiveWindow ?: return
            val activePkg = root.packageName?.toString() ?: return
            if (activePkg != foregroundPackage || !LimitTimerManager.isPackageMonitored(activePkg)) return
            if (AppVideoCategoryHelper.hasVideos(activePkg)) {
                val now = System.currentTimeMillis()
                val rawBrowserUrl = detectBrowserRawUrl(activePkg, now)
                val browserUrlDomain = rawBrowserUrl?.replace("https://", "")?.replace("http://", "")?.split("/")?.firstOrNull()
                val dummyEvent = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
                val videoState = detectVideoPlaybackState(dummyEvent, activePkg, rawBrowserUrl, now, root)
                dummyEvent.recycle()
                if (activePkg != foregroundPackage || BankingSecurityHelper.shouldSuspendProtection()) return
                LimitTimerManager.onAppForegroundChanged(
                    context = applicationContext,
                    packageName = activePkg,
                    isShortVideo = videoState.isShortVideo,
                    isVideoActive = videoState.isVideoActive,
                    isPaused = videoState.isPaused,
                    urlDomain = browserUrlDomain,
                    isPictureInPicture = false
                )
            }
        } catch (_: Exception) {
        } finally {
            try { root?.recycle() } catch (_: Exception) {}
            val pkg = foregroundPackage
            if (!processingStopped && !BankingSecurityHelper.shouldSuspendProtection() &&
                pkg != null && LimitTimerManager.isPackageMonitored(pkg) && AppVideoCategoryHelper.hasVideos(pkg) &&
                getSystemService(android.os.PowerManager::class.java)?.isInteractive != false) {
                eventHandler.removeCallbacks(pendingVideoStateRunnable)
                eventHandler.postDelayed(pendingVideoStateRunnable, if (pkg.contains("android.youtube")) 500L else 1200L)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || processingStopped) return
        val pkg = event.packageName?.toString()
        if (pkg != null && (pkg.contains("inputmethod") || pkg.contains("keyboard"))) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            windowGeneration++
            scheduleFocusWindowCheck(200L)
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg == "com.android.systemui") {
            scheduleFocusWindowCheck(200L)
        }
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            depletedLimitOverlay?.isShowing == true && pkg != null &&
            (pkg == packageName && event.className?.toString()?.endsWith("Activity") == true ||
                pkg != packageName && pkg != depletedLimitOverlay?.blockedPackage &&
                !isFocusSystemHelperPackage(pkg))) {
            mainHandler.post { depletedLimitOverlay?.dismiss() }
        }
        // Overlay windows belong to Lock-In but do not move the user into its activity.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg == packageName &&
            event.className?.toString()?.endsWith("Activity") != true) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != null) {
            windowGeneration++
            scheduleFocusWindowCheck(600L)
            foregroundPackage = pkg
            val current = LimitTimerManager.sessionState.value
            if (current.isRunning && current.packageName != pkg && !current.isPictureInPicture) LimitTimerManager.stopTimer(applicationContext)
        }
        if (pkg == "com.android.systemui") return
        if (pkg != null && event.eventType in listOf(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, AccessibilityEvent.TYPE_VIEW_CLICKED) &&
            !isUninstallSurface(pkg) && pkg !in browserPackages && !AppVideoCategoryHelper.hasVideos(pkg)) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && BankingSecurityHelper.isBankingOrFinancialApp(pkg)) {
            BankingSecurityHelper.onForegroundChanged(applicationContext, pkg!!)
            mainHandler.post { uninstallOverlay.dismiss() }
            return
        }
        if (BankingSecurityHelper.shouldSuspendProtection() && event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            eventHandler.removeCallbacks(pendingVideoStateRunnable)
            eventHandler.removeCallbacks(pendingUninstallCheck)
            mainHandler.post { uninstallOverlay.dismiss() }
            return
        }
        val copy = AccessibilityEvent.obtain(event)
        synchronized(queuedEvents) {
            if (copy.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                val stale = queuedEvents.lastOrNull()
                if (stale?.eventType == copy.eventType && stale.packageName == copy.packageName) {
                    queuedEvents.removeLast().recycle()
                }
            }
            if (queuedEvents.size >= 32) queuedEvents.removeFirst().recycle()
            queuedEvents.addLast(copy)
        }
        eventHandler.removeCallbacks(drainEvents)
        eventHandler.post(drainEvents)
    }

    internal fun processAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val generation = windowGeneration
        scanBudget.reset()
        try {
            val eventType = event.eventType
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) lastBrowserPackage = null
            if (getSystemService(android.os.PowerManager::class.java)?.isInteractive == false) return

        // 1. Ignore scroll, hover, notification and gesture noise
        val isClick = eventType == AccessibilityEvent.TYPE_VIEW_CLICKED
        if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            eventType == AccessibilityEvent.TYPE_VIEW_HOVER_ENTER ||
            eventType == AccessibilityEvent.TYPE_VIEW_HOVER_EXIT ||
            eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED ||
            eventType == AccessibilityEvent.TYPE_ANNOUNCEMENT ||
            eventType == AccessibilityEvent.TYPE_GESTURE_DETECTION_START ||
            eventType == AccessibilityEvent.TYPE_GESTURE_DETECTION_END) {
            return
        }

        val pkg = event.packageName?.toString() ?: if (eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            currentWindowPackage()
        } else null
        if (pkg.isNullOrBlank()) return
        if (BankingSecurityHelper.bankingInForeground) {
            if (foregroundPackage != pkg) return
            val current = currentWindowPackage()
            if (generation != windowGeneration || processingStopped) return
            if (current != pkg) {
                if (current != null) BankingSecurityHelper.onForegroundChanged(applicationContext, current)
                return
            }
            BankingSecurityHelper.onForegroundChanged(applicationContext, pkg)
            if (BankingSecurityHelper.shouldSuspendProtection()) return
        }
        if (BankingSecurityHelper.shouldSuspendProtection()) return
        if (pkg == packageName) {
            if (currentWindowPackage() == pkg) BankingSecurityHelper.onForegroundChanged(applicationContext, pkg)
            return
        }

        // CRITICAL BANKING & FINANCIAL SECURITY ISOLATION:
        // Banking apps (Caixa, Nubank, Itaú, Bradesco, Santander, Inter, etc.) scan for active
        // accessibility services. When a banking app is active or protection is paused,
        // we exit IMMEDIATELY with zero inspection, zero window interrogation, and zero delay,
        // and instantly suppress any overlay.
        if (BankingSecurityHelper.isBankingOrFinancialApp(pkg) || BankingSecurityHelper.shouldSuspendProtection()) {
            FloatingIslandService.hideIsland(applicationContext)
            return
        }

        if (com.example.service.DeviceAdminManager.isUninstallAuthorized(applicationContext)) {
            return
        }

        DailyResetManager.checkResetIfDue(applicationContext)

        val now = System.currentTimeMillis()

        if (isUninstallSurface(pkg)) {
            if (isClick) {
                val clickLabels = event.text.map { it.toString() } + listOfNotNull(event.contentDescription?.toString())
                if (clickLabels.any { it.trim().lowercase(java.util.Locale.ROOT) in setOf("desinstalar", "uninstall", "desativar e desinstalar", "deactivate and uninstall") }) {
                    uninstallActionClickedEpoch = now
                }
            }
            if (checkUninstallAttempt(pkg, now)) return
            pendingUninstallPackage = pkg
            eventHandler.removeCallbacks(pendingUninstallCheck)
            eventHandler.postDelayed(pendingUninstallCheck, 250L)
        }

        // Debounce clicks slightly (200ms) to avoid double work, but NEVER debounce video platform clicks (Instagram, YouTube)
        val isVideoPlatform = pkg.contains("instagram") || pkg.contains("youtube") || pkg.contains("tiktok") ||
                pkg.contains("kwai") || pkg.contains("kuaishou")
        if (isClick && !isVideoPlatform && (now - lastContentChangeProcessedEpoch < 200L)) {
            return
        }

        // 2. Coalesce rapid content changed events for the SAME package to eliminate UI thread saturation and ANRs
        val isVideoApp = isVideoPlatform || AppVideoCategoryHelper.hasVideos(pkg)
        val minInterval = if (isVideoApp) 500L else 3000L
        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (pkg == lastProcessedPackage && (now - lastContentChangeProcessedEpoch < minInterval)) {
                return
            }
        }
        lastProcessedPackage = pkg
        lastContentChangeProcessedEpoch = now

        val activePkg = currentWindowPackage()
        if (generation != windowGeneration || processingStopped) return
        if (activePkg != null) foregroundPackage = activePkg
        if (activePkg != null) BankingSecurityHelper.onForegroundChanged(applicationContext, activePkg)
        if (BankingSecurityHelper.shouldSuspendProtection() || activePkg != null && activePkg != pkg) return


        // 2.35 CRITICAL: If an uninstallation of ANY other application is occurring, ALLOW IT FREELY!
        // Never block or trigger installation blocked screen when uninstalling an app!
        val isPackageInstaller = pkg.contains("packageinstaller") || pkg.contains("installer")
        if (isPackageInstaller) {
            // B3: use the event payload the framework already collected instead of walking the
            // window tree on the accessibility callback. The deeper scan still runs later in
            // the deferred pendingUninstallCheck (250ms) where the cost is off the hot path.
            val texts = event.text.map { it?.toString() ?: "" } +
                listOfNotNull(event.contentDescription?.toString())

            val className = event.className?.toString() ?: ""
            val isUninstallerClass = className.contains("Uninstall", ignoreCase = true) || className.contains("Delete", ignoreCase = true)
            val hasUninstall = isUninstallerClass || texts.any {
                it.contains("desinstalar") || it.contains("uninstall") ||
                        it.contains("deseja desinstalar") || it.contains("desinstalação") ||
                        it.contains("remover") || it.contains("excluir")
            }

            if (hasUninstall) {
                isUninstallingOtherApp = true
                allowedUninstallTimestamp = now
                Log.d("LockInAccessibility", "Uninstallation in progress for other app - allowing freely without blocking.")
                return
            }

            if (isUninstallingOtherApp) {
                if (now - allowedUninstallTimestamp < 15_000L) {
                    return
                } else {
                    isUninstallingOtherApp = false
                }
            }
        }

        // Check if launcher / home screen
        val isLauncher = (pkg.contains("launcher") || pkg.contains("home") || pkg.contains("trebuchet") || pkg.contains("nexuslauncher") || pkg.contains("pixel")) &&
                !pkg.contains("packageinstaller")
        if (isLauncher) {
            LimitTimerManager.stopTimer(applicationContext)
            isUninstallingOtherApp = false
            // A focus session outranks the home screen, but the user may be opening an allowed
            // app from the launcher/dock: give that app's launch event a moment to win before
            // pulling the lock screen back (otherwise allowed apps bounce straight back here).
            if (FocusTimeManager.policySnapshot(applicationContext).active) {
                scheduleFocusWindowCheck(600L)
            }
            return
        }

        val isSystemHelperPackage = isFocusSystemHelperPackage(pkg)

        // 1. Check if FOCUS TIME is active (Device Total Lockdown)
        if (!isSystemHelperPackage) {
            // Single memory read for the whole event: policy prefs are not touched per event.
            val focusPolicy = FocusTimeManager.policySnapshot(applicationContext)
            if (focusPolicy.active && pkg !in focusPolicy.allowedPackages) {
                FocusTimeManager.bringFocusLockToFront(applicationContext)
                return
            }
        }

        // 2. Check if ABSOLUTE SCREEN TIME LOCKOUT is active
        if (ScreenTimeManager.isLockoutActive(applicationContext) && !isSystemHelperPackage) {
            val isAllowed = FocusTimeManager.isPackageAllowed(applicationContext, pkg)
            if (!isAllowed) {
                ScreenTimeManager.bringLockoutToFront(applicationContext)
                return
            }
        }

        if (isSystemHelperPackage) return

        // 2.0 ZERO-TOLERANCE PLAY STORE & INSTALLATION BLACKLIST CHECK
        val earlyBlacklistMatch = PlayStoreBlacklistManager.isAppOrPackageBlacklisted(applicationContext, pkg)
        if (earlyBlacklistMatch != null) {
            // Check if friend in party granted temporary approval
            val isFriendApproved = FriendsPartyManager.isPackageTemporarilyAllowed(pkg) ||
                    FriendsPartyManager.isPackageTemporarilyAllowed(earlyBlacklistMatch)
            if (!isFriendApproved) {
                if (now - lastBlacklistLaunchEpoch > 500L) {
                    lastBlacklistLaunchEpoch = now
                    val blockIntent = Intent(applicationContext, com.example.BlockedActivity::class.java).apply {
                        putExtra(com.example.BlockedActivity.EXTRA_BLOCKED_TARGET, earlyBlacklistMatch)
                        putExtra(com.example.BlockedActivity.EXTRA_PROHIBITED_PACKAGE, pkg)
                        putExtra(com.example.BlockedActivity.EXTRA_PACKAGE_NAME, pkg)
                        putExtra(com.example.BlockedActivity.EXTRA_APP_NAME, earlyBlacklistMatch)
                        putExtra(
                            com.example.BlockedActivity.EXTRA_BLOCKED_REASON,
                            "Este aplicativo ('$earlyBlacklistMatch') está na sua lista de bloqueio de instalação e não pode ser acessado."
                        )
                        putExtra(com.example.BlockedActivity.EXTRA_IS_BLACKLIST_RESTRICTED, true)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    }
                    XiaomiCompatibilityHelper.safelyStartActivity(applicationContext, blockIntent)
                    try {
                        android.widget.Toast.makeText(
                            applicationContext,
                            "LOCK IN: '$earlyBlacklistMatch' está na lista de bloqueio de instalação!",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    } catch (_: Exception) {}
                }
                return
            }
        }

        // 2.1 PICTURE-IN-PICTURE (PIP) DETECTION & ENFORCEMENT
        var pipPackage: String? = null
        var pipNode: AccessibilityNodeInfo? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val isWindowChangeEvent = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
            val shouldScanPip = isWindowChangeEvent
            if (shouldScanPip) {
                try {
                    val pipWindow = windows?.firstOrNull { isWindowInPictureInPicture(it) }
                    if (pipWindow != null) {
                        val root = pipWindow.root
                        val p = root?.packageName?.toString()
                        if (!p.isNullOrBlank() && p != applicationContext.packageName) {
                            pipPackage = p
                            pipNode = root
                        }
                    }
                } catch (_: Exception) {}
                cachedPipPackage = pipPackage
            } else {
                pipPackage = cachedPipPackage
            }
        }

        if (pipPackage != null) {
            try {
                val pipBlacklist = PlayStoreBlacklistManager.isAppOrPackageBlacklisted(applicationContext, pipPackage)
                if (pipBlacklist != null) {
                    dismissPipNode(pipNode)
                    if (pkg != pipPackage) return
                    val blockIntent = Intent(applicationContext, com.example.BlockedActivity::class.java).apply {
                        putExtra(com.example.BlockedActivity.EXTRA_BLOCKED_TARGET, pipBlacklist)
                        putExtra(com.example.BlockedActivity.EXTRA_PROHIBITED_PACKAGE, pipPackage)
                        putExtra(com.example.BlockedActivity.EXTRA_PACKAGE_NAME, pipPackage)
                        putExtra(com.example.BlockedActivity.EXTRA_APP_NAME, pipBlacklist)
                        putExtra(
                            com.example.BlockedActivity.EXTRA_BLOCKED_REASON,
                            "Este aplicativo está na sua lista de bloqueio da Play Store e está totalmente bloqueado para ser usado."
                        )
                        putExtra(com.example.BlockedActivity.EXTRA_IS_BLACKLIST_RESTRICTED, true)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    XiaomiCompatibilityHelper.safelyStartActivity(applicationContext, blockIntent)
                    return
                }

                // If the app in PiP is depleted (daily or absolute limit reached): ZERO TOLERANCE!
                if (AppBlockEnforcer.isAppDepleted(pipPackage)) {
                    Log.w("LockInAccessibility", "PiP app depleted: $pipPackage. Dismissing PiP and showing block!")
                    dismissPipNode(pipNode)
                    if (pkg == pipPackage) AppBlockEnforcer.triggerBlockScreen(applicationContext, pipPackage, force = true)
                    return
                }

                // If the user minimized to PiP and is on launcher/unmonitored app, track PiP usage!
                val isForegroundMonitored = AppBlockEnforcer.isAppMonitored(pkg)
                if (!isForegroundMonitored || pkg.contains("launcher") || pkg.contains("home")) {
                    val pipVideoState = if (pipPackage.contains("android.youtube")) {
                        VideoPlaybackState(isShortVideo = false, isVideoActive = true)
                    } else if (pipNode != null) {
                        detectVideoPlaybackStateForRoot(event, pipPackage, pipNode, now)
                    } else {
                        VideoPlaybackState(isShortVideo = false, isVideoActive = true)
                    }

                    LimitTimerManager.onAppForegroundChanged(
                        context = applicationContext,
                        packageName = pipPackage,
                        isShortVideo = pipVideoState.isShortVideo,
                        isVideoActive = true,
                        urlDomain = null,
                        isPictureInPicture = true
                    )
                    return
                }
            } finally {
                try { pipNode?.recycle() } catch (_: Exception) {}
            }
        }

        // 2.5 IMMEDIATE CHECK: Is this app's daily limit DEPLETED? (Zero tolerance blocking)
        if (AppBlockEnforcer.isAppDepleted(pkg)) {
            AppBlockEnforcer.triggerBlockScreen(applicationContext, pkg)
            return
        }

        // 4. Check if current app is prohibited by the Installation / Play Store Blacklist
        val blacklistedMatch = PlayStoreBlacklistManager.isAppOrPackageBlacklisted(applicationContext, pkg)
        if (blacklistedMatch != null) {
            val isFriendApproved = FriendsPartyManager.isPackageTemporarilyAllowed(pkg) ||
                    FriendsPartyManager.isPackageTemporarilyAllowed(blacklistedMatch)
            if (!isFriendApproved) {
                if (now - lastBlacklistLaunchEpoch > 500L) {
                    lastBlacklistLaunchEpoch = now
                    val blockIntent = Intent(applicationContext, com.example.BlockedActivity::class.java).apply {
                        putExtra(com.example.BlockedActivity.EXTRA_BLOCKED_TARGET, blacklistedMatch)
                        putExtra(com.example.BlockedActivity.EXTRA_PROHIBITED_PACKAGE, pkg)
                        putExtra(com.example.BlockedActivity.EXTRA_PACKAGE_NAME, pkg)
                        putExtra(com.example.BlockedActivity.EXTRA_APP_NAME, blacklistedMatch)
                        putExtra(
                            com.example.BlockedActivity.EXTRA_BLOCKED_REASON,
                            "Este aplicativo ('$blacklistedMatch') está na sua lista de bloqueio de instalação e não pode ser acessado."
                        )
                        putExtra(com.example.BlockedActivity.EXTRA_IS_BLACKLIST_RESTRICTED, true)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    }
                    XiaomiCompatibilityHelper.safelyStartActivity(applicationContext, blockIntent)
                }
            }
            return
        }

        // 4.1 Check if current browser is opening a website on the Website Blacklist
        if (browserPackages.contains(pkg)) {
            val rawBrowserUrl = detectBrowserRawUrl(pkg, now)
            val matchedBlockedSite = WebsiteBlacklistManager.isWebsiteBlacklisted(rawBrowserUrl)
            if (matchedBlockedSite != null) {
                if (now - lastWebsiteBlockEpoch > 800L) {
                    lastWebsiteBlockEpoch = now
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    val blockIntent = Intent(applicationContext, com.example.BlockedActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        putExtra(com.example.BlockedActivity.EXTRA_BLOCKED_TARGET, matchedBlockedSite)
                        putExtra(com.example.BlockedActivity.EXTRA_APP_NAME, "Navegador Web")
                        putExtra(com.example.BlockedActivity.EXTRA_PACKAGE_NAME, pkg)
                        putExtra(
                            com.example.BlockedActivity.EXTRA_BLOCKED_REASON,
                            "O site '$matchedBlockedSite' está na sua lista de sites bloqueados e o acesso foi totalmente impedido."
                        )
                        putExtra(com.example.BlockedActivity.EXTRA_IS_BLACKLIST_RESTRICTED, true)
                    }
                    XiaomiCompatibilityHelper.safelyStartActivity(applicationContext, blockIntent)
                }
                return
            }

            // Check if current browser URL corresponds to an app in the Installation / Play Store Blacklist!
            val installationBlacklistSiteApp = PlayStoreBlacklistManager.isWebsiteBlacklistedByInstallationBlacklist(rawBrowserUrl)
            if (installationBlacklistSiteApp != null) {
                if (now - lastWebsiteBlockEpoch > 800L) {
                    lastWebsiteBlockEpoch = now
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    val blockIntent = Intent(applicationContext, com.example.BlockedActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        putExtra(com.example.BlockedActivity.EXTRA_BLOCKED_TARGET, installationBlacklistSiteApp)
                        putExtra(com.example.BlockedActivity.EXTRA_APP_NAME, installationBlacklistSiteApp)
                        putExtra(com.example.BlockedActivity.EXTRA_PACKAGE_NAME, pkg)
                        putExtra(
                            com.example.BlockedActivity.EXTRA_BLOCKED_REASON,
                            "O site '$rawBrowserUrl' pertence ao aplicativo '$installationBlacklistSiteApp', que está na sua lista de bloqueio de instalação. O acesso ao site está 100% bloqueado."
                        )
                        putExtra(com.example.BlockedActivity.EXTRA_IS_BLACKLIST_RESTRICTED, true)
                    }
                    XiaomiCompatibilityHelper.safelyStartActivity(applicationContext, blockIntent)
                }
                return
            }

            // Check if current browser URL corresponds to an app whose time limit is depleted
            val appForSite = com.example.util.AppWebsiteMapper.findAppForDomain(LimitTimerManager.getCachedApps(), rawBrowserUrl)
            if (appForSite != null && AppBlockEnforcer.isAppDepleted(appForSite.packageName)) {
                if (now - lastWebsiteBlockEpoch > 800L) {
                    lastWebsiteBlockEpoch = now
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    val blockIntent = Intent(applicationContext, com.example.BlockedActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        putExtra(com.example.BlockedActivity.EXTRA_BLOCKED_TARGET, appForSite.appName)
                        putExtra(com.example.BlockedActivity.EXTRA_APP_NAME, appForSite.appName)
                        putExtra(com.example.BlockedActivity.EXTRA_PACKAGE_NAME, appForSite.packageName)
                        putExtra(
                            com.example.BlockedActivity.EXTRA_BLOCKED_REASON,
                            "O tempo limite do app '${appForSite.appName}' foi esgotado. O site correspondente também está bloqueado."
                        )
                    }
                    XiaomiCompatibilityHelper.safelyStartActivity(applicationContext, blockIntent)
                }
                return
            }
        }

        // 4.5 Package Installer & Play Store: User installs freely without interruption or warnings.
        // Once installation completes, PackageAddedReceiver locks all access and prompts uninstallation.
        if (pkg == "com.android.vending" || pkg.contains("packageinstaller") || pkg.contains("installer")) {
            return
        }

        // 6. Check if current app is scheduled to be blocked by an App Routine
        val activeAppRoutine = FocusTimeManager.getActiveAppRoutine(applicationContext, pkg)
        if (activeAppRoutine != null) {
            if (now - lastAppRoutineBlockEpoch > 2000L) {
                lastAppRoutineBlockEpoch = now
                performGlobalAction(GLOBAL_ACTION_HOME)
                val blockIntent = Intent(applicationContext, com.example.BlockedActivity::class.java).apply {
                    putExtra(com.example.BlockedActivity.EXTRA_BLOCKED_TARGET,
                        activeAppRoutine.resolvedTargetNames.joinToString(", ").takeIf { it.isNotBlank() }
                            ?: activeAppRoutine.name)
                    putExtra(com.example.BlockedActivity.EXTRA_PROHIBITED_PACKAGE, pkg)
                    putExtra(
                        com.example.BlockedActivity.EXTRA_BLOCKED_REASON,
                        "Bloqueado pela rotina programada: '${activeAppRoutine.name}' (${activeAppRoutine.formatTimeRange()})"
                    )
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                XiaomiCompatibilityHelper.safelyStartActivity(applicationContext, blockIntent)
            }
            return
        }

        val rawBrowserUrl = detectBrowserRawUrl(pkg, now)
        val browserUrlDomain = rawBrowserUrl?.replace("https://", "")?.replace("http://", "")?.split("/")?.firstOrNull()

        if (isVideoApp && browserUrlDomain == null && LimitTimerManager.isPackageMonitored(pkg)) {
            eventHandler.removeCallbacks(pendingVideoStateRunnable)
            refreshVideoState()
            return
        }
        if (!LimitTimerManager.isPackageMonitored(pkg) && browserUrlDomain == null) {
            LimitTimerManager.stopTimer(applicationContext)
            return
        }

        val videoState = detectVideoPlaybackState(event, pkg, rawBrowserUrl, now)

        LimitTimerManager.onAppForegroundChanged(
            context = applicationContext,
            packageName = pkg,
            isShortVideo = videoState.isShortVideo,
            isVideoActive = videoState.isVideoActive,
            isPaused = videoState.isPaused,
            urlDomain = browserUrlDomain,
            isPictureInPicture = false
        )
        } catch (t: Throwable) {
            Log.e("LockInAccessibility", "Safe catch in onAccessibilityEvent: ${t.message}", t)
        }
    }

    data class VideoPlaybackState(
        val isShortVideo: Boolean = false,
        val isVideoActive: Boolean = false,
        val isPaused: Boolean = false
    )

    data class StoreBlacklistResult(
        val matchedApp: String,
        val isInstalled: Boolean,
        val targetPackage: String?
    )

    private fun detectVideoPlaybackState(
        event: AccessibilityEvent,
        pkg: String,
        rawBrowserUrl: String? = null,
        now: Long,
        activeRoot: AccessibilityNodeInfo? = null
    ): VideoPlaybackState {
        if (!rawBrowserUrl.isNullOrBlank()) {
            val lowerUrl = rawBrowserUrl.lowercase()
            if (lowerUrl.contains("/shorts") || lowerUrl.contains("/reel") ||
                lowerUrl.contains("tiktok.com") || lowerUrl.contains("kwai.com")) {
                val res = VideoPlaybackState(isShortVideo = true, isVideoActive = true)
                return res
            }
            if (lowerUrl.contains("youtube.com/watch") || lowerUrl.contains("youtu.be")) {
                val res = VideoPlaybackState(isShortVideo = false, isVideoActive = true)
                return res
            }
            if (lowerUrl.contains("youtube.com")) {
                // Browsing YouTube website
                val res = VideoPlaybackState(isShortVideo = false, isVideoActive = false)
                return res
            }
        }

        // TikTok / Kwai are inherently short video platforms
        if (pkg.contains("zhiliaoapp") || pkg.contains("tiktok") || pkg.contains("trill") || pkg.contains("kwai") || pkg.contains("kuaishou")) {
            // Pause detection removed: the flag has no consumer and it forced a full tree walk.
            val res = VideoPlaybackState(isShortVideo = true, isVideoActive = true)
            return res
        }

        val isYouTube = pkg.contains("android.youtube")
        val isInstagram = pkg.contains("instagram")
        val isFacebook = pkg.contains("katana") || pkg.contains("facebook")
        val isSnapchat = pkg.contains("snapchat")

        if (!isYouTube && !isInstagram && !isFacebook && !isSnapchat) {
            // Check if app has long videos only (Netflix, Twitch, Disney+, VLC)
            val hasLongOnly = AppVideoCategoryHelper.hasLongVideosOnly(pkg)
            val res = VideoPlaybackState(isShortVideo = false, isVideoActive = hasLongOnly || !AppVideoCategoryHelper.hasVideos(pkg))
            return res
        }

        val root = activeRoot ?: rootInActiveWindow ?: return VideoPlaybackState(isShortVideo = false, isVideoActive = false)
        val computed = try {
            if (root.packageName?.toString() != pkg) return VideoPlaybackState()
            when {
                isYouTube -> detectYouTubeVideoState(event, root)
                isInstagram -> {
                    detectInstagramVideoState(event, root, now)
                }
                isFacebook -> {
                    val isReels = containsViewIdKeyword(root, listOf("reel", "short_form_video", "fb_reels"), maxDepth = 3)
                    VideoPlaybackState(isShortVideo = isReels, isVideoActive = isReels)
                }
                isSnapchat -> {
                    val isSpotlight = containsViewIdKeyword(root, listOf("spotlight", "discover_feed"), maxDepth = 3)
                    VideoPlaybackState(isShortVideo = isSpotlight, isVideoActive = isSpotlight)
                }
                else -> VideoPlaybackState(isShortVideo = false, isVideoActive = true)
            }
        } finally {
            try { if (activeRoot == null) root.recycle() } catch (_: Exception) {}
        }
        return computed
    }

    private fun isWindowInPictureInPicture(window: android.view.accessibility.AccessibilityWindowInfo): Boolean {
        return try {
            val method = window.javaClass.getMethod("isInPictureInPictureMode")
            method.invoke(window) as? Boolean ?: false
        } catch (_: Exception) {
            try {
                val method = window.javaClass.getMethod("isInPictureInPicture")
                method.invoke(window) as? Boolean ?: false
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun detectVideoPlaybackStateForRoot(
        event: AccessibilityEvent,
        pkg: String,
        root: AccessibilityNodeInfo,
        now: Long
    ): VideoPlaybackState {
        if (pkg.contains("android.youtube")) {
            return detectYouTubeVideoState(event, root)
        }
        if (pkg.contains("instagram")) {
            val isReels = isInstagramReelsFast(event, root)
            return VideoPlaybackState(isShortVideo = isReels, isVideoActive = true)
        }
        if (pkg.contains("tiktok") || pkg.contains("kwai")) {
            return VideoPlaybackState(isShortVideo = true, isVideoActive = true)
        }
        return VideoPlaybackState(isShortVideo = false, isVideoActive = true)
    }

    private fun dismissPipNode(node: AccessibilityNodeInfo?) {
        if (node == null) return
        val closeKeywords = listOf("close", "fechar", "descartar", "dismiss", "remover")
        fun searchAndClick(n: AccessibilityNodeInfo, depth: Int): Boolean {
            if (depth > 3) return false
            val desc = n.contentDescription?.toString()?.lowercase() ?: ""
            val text = n.text?.toString()?.lowercase() ?: ""
            val id = n.viewIdResourceName?.lowercase() ?: ""
            if (closeKeywords.any { desc.contains(it) || text.contains(it) || id.contains(it) }) {
                if (n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                val p = n.parent
                if (p != null) {
                    val parentClicked = try {
                        p.isClickable && p.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    } finally {
                        try { p.recycle() } catch (_: Exception) {}
                    }
                    if (parentClicked) return true
                }
            }
            for (i in 0 until n.childCount) {
                if (!scanBudget.tryAcquire()) break
                val child = n.getChild(i) ?: continue
                val clicked = try {
                    searchAndClick(child, depth + 1)
                } finally {
                    try { child.recycle() } catch (_: Exception) {}
                }
                if (clicked) return true
            }
            return false
        }
        try {
            searchAndClick(node, 0)
        } catch (_: Exception) {}
    }

    private fun findBlacklistMatchInStore(root: AccessibilityNodeInfo): StoreBlacklistResult? {
        val blacklist = PlayStoreBlacklistManager.blacklistedApps.value.ifEmpty {
            AppBlockerAccessibilityService.DEFAULT_BLACKLIST
        }
        val texts = mutableListOf<String>()
        fun collect(n: AccessibilityNodeInfo, depth: Int) {
            if (depth > 3 || texts.size >= 30) return
            n.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            n.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            for (i in 0 until n.childCount) {
                if (!scanBudget.tryAcquire()) break
                val child = n.getChild(i) ?: continue
                try {
                    collect(child, depth + 1)
                } finally {
                    try { child.recycle() } catch (_: Exception) {}
                }
            }
        }
        try { collect(root, 0) } catch (_: Exception) {}

        // If this is an uninstallation dialog on Play Store or PackageInstaller, allow uninstallation freely
        val isUninstallPrompt = texts.any {
            val lower = it.lowercase()
            lower.contains("desinstalar") || lower.contains("uninstall") ||
                    lower.contains("deseja desinstalar") || lower.contains("desinstalação") ||
                    lower.contains("remover") || lower.contains("excluir")
        }
        if (isUninstallPrompt) {
            return null
        }

        val hasInstalledIndicator = texts.any {
            val lower = it.lowercase()
            lower == "abrir" || lower == "open" || lower.startsWith("abrir ") ||
                    lower == "jogar" || lower == "play" || lower == "instalado" || lower == "installed" ||
                    lower.contains("desinstalar") || lower.contains("uninstall")
        }

        for (item in blacklist) {
            val normItem = item.lowercase().trim()
            if (normItem.isBlank()) continue
            val hasMatch = texts.any { t ->
                val normT = t.lowercase().trim()
                normT == normItem ||
                        normT.startsWith("$normItem ") ||
                        normT.startsWith("$normItem:") ||
                        normT.startsWith("$normItem -") ||
                        normT.startsWith("$normItem –") ||
                        normT.contains(" $normItem ") ||
                        PlayStoreBlacklistManager.isAppBlacklisted(t) != null
            }
            if (hasMatch) {
                val installedPkg = PlayStoreBlacklistManager.findInstalledPackageForBlacklist(applicationContext, item)
                val isInstalled = hasInstalledIndicator || installedPkg != null
                return StoreBlacklistResult(item, isInstalled, installedPkg)
            }
        }
        return null
    }

    internal fun detectYouTubeVideoState(event: AccessibilityEvent, root: AccessibilityNodeInfo): VideoPlaybackState {
        // Window event classes may describe a Shorts player that has already closed.
        // Always classify the current visible player, including the in-app miniplayer.

        fun visiblePlayer(id: String): Boolean {
            if (!scanBudget.tryAcquire()) return false
            val nodes = root.findAccessibilityNodeInfosByViewId("${root.packageName}:id/$id").orEmpty()
            return try { nodes.any { it.isVisibleToUser } } finally { nodes.forEach { it.recycle() } }
        }
        if (visiblePlayer("reel_player_page_container") || visiblePlayer("reel_watch_player") ||
            visiblePlayer("shorts_player") || visiblePlayer("shorts_pager")) {
            return VideoPlaybackState(isShortVideo = true, isVideoActive = true)
        }
        var hasMiniplayer = false
        var hasShortsContainer = false
        var hasLongControls = false
        var visitedNodes = 0
        val directLongPlayer = visiblePlayer("watch_player") || visiblePlayer("player_fragment") ||
            visiblePlayer("watch_while_player") || visiblePlayer("watch_while_watch_metadata")
        val directMiniplayer = visiblePlayer("miniplayer") || visiblePlayer("miniplayer_view")

        fun scanYouTube(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 12 || visitedNodes >= 100) return
            visitedNodes++

            val viewId = node.viewIdResourceName?.lowercase() ?: ""
            val desc = node.contentDescription?.toString()?.lowercase() ?: ""
            if (node.isVisibleToUser) {
                if (viewId.contains(":id/miniplayer") || desc.contains("expandir miniplayer") ||
                    desc.contains("expand miniplayer") || desc.contains("maximizar reprodutor")) {
                    hasMiniplayer = true
                }
                if (listOf("reel_watch_player", "reel_player_page_container", "shorts_player", "shorts_pager").any(viewId::contains)) {
                    hasShortsContainer = true
                }
                if (viewId.endsWith(":id/player_fragment") || viewId.endsWith(":id/watch_player") ||
                    viewId.endsWith(":id/watch_while_player") ||
                    viewId.endsWith(":id/watch_while_watch_metadata")) {
                    hasLongControls = true
                }
            }

            for (i in 0 until node.childCount) {
                if (!scanBudget.tryAcquire()) break
                val child = node.getChild(i) ?: continue
                try { scanYouTube(child, depth + 1) } finally { child.recycle() }
            }
        }

        try {
            scanYouTube(root, 0)
        } catch (_: Exception) {}

        if (hasShortsContainer) return VideoPlaybackState(isShortVideo = true, isVideoActive = true)
        if (directMiniplayer || directLongPlayer || hasMiniplayer || hasLongControls) {
            return VideoPlaybackState(isShortVideo = false, isVideoActive = true)
        }
        return VideoPlaybackState(isShortVideo = false, isVideoActive = false)
    }

    /**
     * Precision Instagram Reels detection in a single pass (max depth 6)
     */
    private fun isInstagramReelsFast(event: AccessibilityEvent, root: AccessibilityNodeInfo): Boolean {
        val className = event.className?.toString() ?: ""
        if (className.contains("Clips", ignoreCase = true) || className.contains("Reel", ignoreCase = true)) {
            return true
        }

        var isReels = false
        fun inspectNode(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 3 || isReels) return

            val desc = node.contentDescription?.toString() ?: ""
            if (desc.contains("Reels", ignoreCase = true) && (node.isSelected || node.isChecked)) {
                isReels = true
                return
            }

            val viewId = node.viewIdResourceName?.lowercase() ?: ""
            if (viewId.contains("clips_viewer") || viewId.contains("reel_viewer") ||
                viewId.contains("clips_video_container") || viewId.contains("clips_surface") ||
                viewId.contains("reels_container") || viewId.contains("reels_tab") ||
                viewId.contains("clips_tab") || viewId.contains("reel_watch_feed")) {
                isReels = true
                return
            }

            for (i in 0 until node.childCount) {
                if (!scanBudget.tryAcquire()) break
                val child = node.getChild(i) ?: continue
                try {
                    inspectNode(child, depth + 1)
                } finally {
                    try { child.recycle() } catch (_: Exception) {}
                }
                if (isReels) break
            }
        }

        inspectNode(root, 0)
        return isReels
    }

    /**
     * Precision Instagram video & Reels playback detection.
     * Accurately determines when a video is playing vs paused:
     * - When paused: Instagram shows a play button/overlay with contentDescription "Play" or "Reproduzir" or id containing "play".
     * - When unpaused: The play button disappears, video is active and playing.
     */
    private fun detectInstagramVideoState(event: AccessibilityEvent, root: AccessibilityNodeInfo, now: Long): VideoPlaybackState {
        val isReels = isInstagramReelsFast(event, root)
        val isPaused = isInstagramVideoPaused(root) || isUniversalVideoPaused(root)
        if (!isReels) {
            val hasVideoContainer = containsViewIdKeyword(root, listOf("feed_video", "video_container", "story_viewer", "clips_surface"), maxDepth = 3)
            if (hasVideoContainer) {
                return VideoPlaybackState(isShortVideo = false, isVideoActive = true, isPaused = isPaused)
            }
            return VideoPlaybackState(isShortVideo = false, isVideoActive = false, isPaused = false)
        }

        // Reels is active!
        return VideoPlaybackState(
            isShortVideo = true,
            isVideoActive = true,
            isPaused = isPaused
        )
    }

    private fun isInstagramVideoPaused(root: AccessibilityNodeInfo): Boolean {
        val playKeywords = listOf("play", "reproduzir", "tocar", "iniciar vídeo", "resume")
        val playIdKeywords = listOf("play_button", "video_play_button", "indicator_play", "clips_play_button", "button_play")

        var isPaused = false
        fun checkNode(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 3 || isPaused) return
            val cd = node.contentDescription?.toString()?.trim()?.lowercase() ?: ""
            val text = node.text?.toString()?.trim()?.lowercase() ?: ""
            val viewId = node.viewIdResourceName?.lowercase() ?: ""

            if (node.isVisibleToUser) {
                val isExcludedTab = viewId.contains("tab") || cd.contains("áudio") || cd.contains("audio") || cd.contains("perfil")
                if (!isExcludedTab) {
                    if (playKeywords.any { cd == it || cd.startsWith("$it ") } ||
                        playKeywords.any { text == it || text.startsWith("$it ") } ||
                        playIdKeywords.any { viewId.contains(it) }) {
                        isPaused = true
                        return
                    }
                }
            }

            for (i in 0 until node.childCount) {
                if (!scanBudget.tryAcquire()) break
                val child = node.getChild(i) ?: continue
                try {
                    checkNode(child, depth + 1)
                } finally {
                    try { child.recycle() } catch (_: Exception) {}
                }
                if (isPaused) break
            }
        }

        checkNode(root, 0)
        return isPaused
    }

    private fun isUniversalVideoPaused(root: AccessibilityNodeInfo): Boolean {
        var isPaused = false
        var hasActivePauseButton = false
        val playKeywords = listOf("play", "reproduzir", "reproduzir vídeo", "play video", "tocar", "continuar", "iniciar", "resume")
        val pauseKeywords = listOf("pause", "pausar", "pausar vídeo", "pause video")
        val playIdKeywords = listOf("play_button", "video_play_button", "indicator_play", "clips_play_button", "button_play", "exo_play", "btn_play", "player_play", "playback_play")
        val pauseIdKeywords = listOf("pause_button", "video_pause_button", "clips_pause_button", "button_pause", "exo_pause", "btn_pause", "player_pause", "playback_pause")

        fun check(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 4 || hasActivePauseButton) return
            val cd = node.contentDescription?.toString()?.trim()?.lowercase() ?: ""
            val text = node.text?.toString()?.trim()?.lowercase() ?: ""
            val viewId = node.viewIdResourceName?.lowercase() ?: ""

            if (node.isVisibleToUser) {
                if (pauseKeywords.any { cd == it || cd.startsWith("$it ") } ||
                    pauseKeywords.any { text == it || text.startsWith("$it ") } ||
                    pauseIdKeywords.any { viewId.contains(it) }) {
                    hasActivePauseButton = true
                    isPaused = false
                    return
                }

                val isExcludedTab = viewId.contains("tab") || cd.contains("áudio") || cd.contains("audio") || cd.contains("perfil") || cd.contains("profile")
                if (!isExcludedTab) {
                    if (playKeywords.any { cd == it || cd.startsWith("$it ") } ||
                        playKeywords.any { text == it || text.startsWith("$it ") } ||
                        playIdKeywords.any { viewId.contains(it) }) {
                        isPaused = true
                    }
                }
            }

            for (i in 0 until node.childCount) {
                if (!scanBudget.tryAcquire()) break
                val child = node.getChild(i) ?: continue
                try {
                    check(child, depth + 1)
                } finally {
                    try { child.recycle() } catch (_: Exception) {}
                }
                if (hasActivePauseButton) break
            }
        }

        check(root, 0)
        return if (hasActivePauseButton) false else isPaused
    }

    private fun containsViewIdKeyword(
        node: AccessibilityNodeInfo,
        keywords: List<String>,
        maxDepth: Int,
        currentDepth: Int = 0,
        excludeIds: List<String> = emptyList()
    ): Boolean {
        if (currentDepth > maxDepth) return false
        val viewId = node.viewIdResourceName?.lowercase() ?: ""

        if (excludeIds.any { viewId.contains(it) }) {
            return false
        }

        if (keywords.any { viewId.contains(it) }) {
            return true
        }

        for (i in 0 until node.childCount) {
            if (!scanBudget.tryAcquire()) break
            val child = node.getChild(i) ?: continue
            val match = try {
                containsViewIdKeyword(child, keywords, maxDepth, currentDepth + 1, excludeIds)
            } finally {
                try { child.recycle() } catch (_: Exception) {}
            }
            if (match) {
                return true
            }
        }
        return false
    }

    private fun detectBrowserRawUrl(pkg: String, now: Long): String? {
        if (!browserPackages.contains(pkg)) return null

        if (now - lastBrowserCheckEpoch < 300L && lastBrowserPackage == pkg) {
            return cachedBrowserUrl
        }

        val root = rootInActiveWindow ?: return null
        val url = try {
            findUrlTextInNode(root, depth = 0)
        } finally {
            try { root.recycle() } catch (_: Exception) {}
        }
        lastBrowserCheckEpoch = now
        lastBrowserPackage = pkg
        cachedBrowserUrl = url
        return url
    }

    private fun findUrlTextInNode(node: AccessibilityNodeInfo, depth: Int = 0): String? {
        if (depth > 4) return null
        val viewId = node.viewIdResourceName?.lowercase() ?: ""
        if (viewId.contains("url_bar") || viewId.contains("location_bar") || viewId.contains("search_box")) {
            val text = node.text?.toString()
            if (!text.isNullOrBlank() && (text.contains(".") || text.contains("http"))) {
                return text
            }
        }

        for (i in 0 until node.childCount) {
            if (!scanBudget.tryAcquire()) break
            val child = node.getChild(i) ?: continue
            val found = try {
                findUrlTextInNode(child, depth + 1)
            } finally {
                try { child.recycle() } catch (_: Exception) {}
            }
            if (found != null) return found
        }
        return null
    }

    private fun checkPlayStoreBlacklist(pkg: String, now: Long): Boolean {
        if (now - lastPlayStoreBlockEpoch < 2000L) return true
        if (now - lastPlayStoreScanEpoch < 400L) return false
        lastPlayStoreScanEpoch = now

        val root = rootInActiveWindow ?: return false

        // Fast non-recursive BFS pass (max 60 nodes) to collect texts and buttons
        val queue = java.util.ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visitedCount = 0

        var hasInstallAction = false
        var isExplicitUninstall = false
        var matchedBlacklistApp: String? = null

        try {
            while (!queue.isEmpty() && visitedCount < 40) {
                val node = queue.poll() ?: continue
                try {
                    visitedCount++

                    val t = node.text?.toString()?.trim()
                    val cd = node.contentDescription?.toString()?.trim()

                    if (!t.isNullOrEmpty()) {
                        val lowerT = t.lowercase()
                        if (lowerT == "instalar" || lowerT == "install" || lowerT == "obter" ||
                            lowerT == "get" || lowerT.startsWith("instalar ") || lowerT.startsWith("install ") ||
                            lowerT == "atualizar" || lowerT == "update" || lowerT.contains("deseja instalar") ||
                            lowerT.contains("want to install")) {
                            hasInstallAction = true
                        }
                        if (lowerT.contains("deseja desinstalar") || lowerT.contains("uninstall this app") ||
                            lowerT == "desinstalar" || lowerT == "uninstall") {
                            isExplicitUninstall = true
                        }
                        if (matchedBlacklistApp == null) {
                            matchedBlacklistApp = PlayStoreBlacklistManager.isAppBlacklisted(t)
                        }
                    }

                    if (!cd.isNullOrEmpty()) {
                        val lowerCd = cd.lowercase()
                        if (lowerCd == "instalar" || lowerCd == "install" || lowerCd == "obter" ||
                            lowerCd == "get" || lowerCd.startsWith("instalar ") || lowerCd.startsWith("install ") ||
                            lowerCd == "atualizar" || lowerCd == "update") {
                            hasInstallAction = true
                        }
                        if (matchedBlacklistApp == null) {
                            matchedBlacklistApp = PlayStoreBlacklistManager.isAppBlacklisted(cd)
                        }
                    }

                    for (i in 0 until node.childCount) {
                        if (!scanBudget.tryAcquire()) break
                        val child = node.getChild(i)
                        if (child != null) queue.add(child)
                    }
                } finally {
                    try { node.recycle() } catch (_: Exception) {}
                }
            }
        } finally {
            while (!queue.isEmpty()) {
                try { queue.poll()?.recycle() } catch (_: Exception) {}
            }
        }

        // If this is an uninstallation dialog, NEVER treat it as an installation attempt
        if (isExplicitUninstall && !hasInstallAction) {
            return false
        }

        // If a blacklisted app is found on Play Store or PackageInstaller, block it!
        if (matchedBlacklistApp != null) {
            if (pkg.contains("packageinstaller") || pkg.contains("installer") || hasInstallAction || pkg == "com.android.vending") {
                lastPlayStoreBlockEpoch = now
                performGlobalAction(GLOBAL_ACTION_BACK)
                val intent = Intent(applicationContext, com.example.BlockedActivity::class.java).apply {
                    putExtra(
                        com.example.BlockedActivity.EXTRA_BLOCKED_TARGET,
                        "Instalação Bloqueada: '$matchedBlacklistApp' (Blacklist do Lock In)"
                    )
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                XiaomiCompatibilityHelper.safelyStartActivity(applicationContext, intent)
                return true
            }
        }

        return false
    }

    private fun checkUninstallAttempt(pkg: String, now: Long): Boolean {
        // If uninstallation has been verified and authorized by user, NEVER intercept!
        if (DeviceAdminManager.isUninstallAuthorized(applicationContext)) {
            return false
        }

        // Never intercept inside our own application (e.g. UninstallProtectionActivity, BlockedActivity, or Settings)
        if (pkg == packageName) {
            return false
        }

        val isSettings = pkg.contains("settings")
        val isInstaller = pkg.contains("installer")
        val isXiaomiMiui = pkg.contains("securitycenter")
        val isLauncherDialog = !isSettings && !isInstaller && !isXiaomiMiui && isUninstallSurface(pkg)
        if (!isSettings && !isInstaller && !isXiaomiMiui && !isLauncherDialog) return false

        // An earlier removal of another app must never suppress a new attempt against Lock In.
        if (now - lastUninstallInterceptEpoch < 1500L && pkg == lastUninstallInterceptPackage) return true
        if (now - lastUninstallScanEpoch < 200L && now - uninstallActionClickedEpoch !in 0L..200L) return false
        lastUninstallScanEpoch = now

        val targetRoot: AccessibilityNodeInfo = if (isInstaller) {
            val active = rootInActiveWindow
            val activePkg = active?.packageName?.toString() ?: ""
            if (activePkg.contains("packageinstaller") || activePkg.contains("installer") || activePkg == pkg) {
                active
            } else {
                try { active?.recycle() } catch (_: Exception) {}
                null
            }
        } else {
            val active = rootInActiveWindow
            val activePkg = active?.packageName?.toString() ?: ""
            if (activePkg == pkg) {
                active
            } else {
                try { active?.recycle() } catch (_: Exception) {}
                null
            }
        } ?: return false

        try {
            val targetRootPkg = targetRoot.packageName?.toString() ?: ""
            if (targetRootPkg.isNotBlank() && targetRootPkg != pkg &&
                !targetRootPkg.contains("packageinstaller") &&
                !targetRootPkg.contains("installer") &&
                !targetRootPkg.contains("settings") &&
                !targetRootPkg.contains("securitycenter") && !isLauncherDialog) {
                return false
            }

            val texts = mutableListOf<String>()
            collectWindowTexts(targetRoot, texts, depth = 0)
            if (texts.isEmpty()) return false

            val appLabel = try {
                packageManager.getApplicationLabel(applicationInfo).toString().trim().lowercase()
            } catch (_: Exception) {
                "lock in"
            }
            val myPkgLower = packageName.lowercase()
            val adminLabel = try {
                getString(R.string.device_admin_label).trim().lowercase()
            } catch (_: Exception) {
                "proteção contra desinstalação lock in"
            }

            // Check common external app names to prevent intercepting other apps
            val commonOtherApps = listOf(
                "whatsapp", "instagram", "youtube", "chrome", "spotify",
                "telegram", "facebook", "tiktok", "kwai", "kuaishou", "netflix", "duolingo",
                "twitter", "uber", "gmail", "maps", "discord", "camera", "clock", "calculator"
            )

            // CASE 1: PackageInstaller confirmation dialog (e.g. from Launcher, Play Store, or App prompt)
            if (isInstaller || isLauncherDialog) {
                val hasUninstallQuestion = texts.any {
                    it.contains("deseja desinstalar") || it.contains("uninstall this app") ||
                            it.contains("want to uninstall") || it.contains("desinstalar este app") ||
                            it.contains("desinstalar o app") || it == "desinstalar" || it == "uninstall" ||
                            ((it.contains("desinstalar") || it.contains("uninstall")) && it.contains("?"))
                }
                if (!hasUninstallQuestion) return false
                // A home screen/long-press menu can contain many app labels. Require an actual
                // removal question rather than matching its generic "Uninstall" shortcut.
                if (isLauncherDialog && texts.none { (it.contains("desinstalar") || it.contains("uninstall")) &&
                    (it.contains("?") || it.contains("deseja") || it.contains("want to") || it.contains("removido") || it.contains("removed")) }) return false

                // Check if there is an explicit app title in the dialog
                val alertTitleNodes = targetRoot.findAccessibilityNodeInfosByViewId("android:id/alertTitle")
                val alertTitle = try {
                    if (alertTitleNodes.isNotEmpty()) alertTitleNodes[0].text?.toString()?.trim()?.lowercase() else null
                } finally {
                    alertTitleNodes.forEach { try { it.recycle() } catch (_: Exception) {} }
                }

                val appNameNodes = targetRoot.findAccessibilityNodeInfosByViewId("com.android.packageinstaller:id/app_name")
                val gAppNameNodes = targetRoot.findAccessibilityNodeInfosByViewId("com.google.android.packageinstaller:id/app_name")
                val specificAppName = try {
                    when {
                        appNameNodes.isNotEmpty() -> appNameNodes[0].text?.toString()?.trim()?.lowercase()
                        gAppNameNodes.isNotEmpty() -> gAppNameNodes[0].text?.toString()?.trim()?.lowercase()
                        else -> null
                    }
                } finally {
                    appNameNodes.forEach { try { it.recycle() } catch (_: Exception) {} }
                    gAppNameNodes.forEach { try { it.recycle() } catch (_: Exception) {} }
                }

                // If the dialog explicitly names another app, NEVER intercept!
                if (specificAppName != null) {
                    if (specificAppName != appLabel && specificAppName != "lock in" && specificAppName != "lockin") {
                        return false
                    }
                }
                if (alertTitle != null) {
                    if (alertTitle.contains("deseja desinstalar") && !alertTitle.contains("lock") && !alertTitle.contains(appLabel)) {
                        // Title mentions another app specifically, e.g. "Deseja desinstalar o WhatsApp?"
                        val isOtherInTitle = commonOtherApps.any { alertTitle.contains(it) }
                        if (isOtherInTitle) return false
                    }
                }

                // Check if ANY other app is mentioned in the dialog texts
                val mentionsOtherApp = commonOtherApps.any { other -> texts.any { it.equals(other, ignoreCase = true) } }
                if (mentionsOtherApp) return false

                // Strict check: Dialog MUST explicitly reference Lock In as the target app
                val hasLockInTarget = texts.any { t ->
                    t == appLabel || t == "lock in" || t == "lockin" || t == myPkgLower ||
                            t == "deseja desinstalar o app lock in?" || t == "deseja desinstalar lock in?" ||
                            t == "uninstall lock in?" || t == "desinstalar lock in" ||
                            (lockInNamePattern.containsMatchIn(t) &&
                                    !t.contains("serviço") && !t.contains("acessibilidade") && !t.contains("service"))
                }

                if (hasLockInTarget) {
                    return interceptUninstall(pkg, now)
                }
                return false
            }

            // CASE 2: Device Settings (App Info or Device Admin deactivation)
            if (isSettings || isXiaomiMiui) {
                // Subcase 2.0: Force stop attempt against Lock In (App info -> Forcar parada).
                // Without root the kill cannot be prevented, but silently disabling the
                // protection is not allowed: close the dialog and pull the lock back.
                val mentionsLockIn = texts.any { t ->
                    val lt = t.lowercase(java.util.Locale.ROOT)
                    lt == appLabel || lt == myPkgLower || lt == "lock in" || lt == "lockin"
                }
                if (mentionsLockIn) {
                    val forceStopPhrases = listOf(
                        "forcar parada", "for\u00e7ar parada", "force stop",
                        "for\u00e7ar encerramento", "force close"
                    )
                    val isForceStopAttempt = texts.any { t ->
                        val lt = t.lowercase(java.util.Locale.ROOT)
                        forceStopPhrases.any { lt.contains(it) }
                    }
                    if (isForceStopAttempt) {
                        lastUninstallInterceptEpoch = now
                        lastUninstallInterceptPackage = pkg
                        Log.w("LockInAccessibility", "Force stop attempt blocked while protection is active")
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        if (FocusTimeManager.policySnapshot(applicationContext).active) {
                            FocusTimeManager.bringFocusLockToFront(applicationContext)
                        } else if (ScreenTimeManager.isLockoutActive(applicationContext)) {
                            ScreenTimeManager.bringLockoutToFront(applicationContext)
                        }
                        return true
                    }
                }

                // Subcase 2.1: Device Admin Deactivation attempt
                val isDeviceAdminDeactivation = texts.any {
                    it.contains("desativar e desinstalar") || it.contains("deactivate and uninstall") ||
                    it.contains("desativar este app de administração") ||
                            it.contains("desativar administrador") ||
                            it.contains("deactivate this device admin") ||
                            it.contains("desativar este app de admin") ||
                            it.contains("desativar app de administração") ||
                            it.contains("desativar este administrador") ||
                            it.contains("desativar o administrador") ||
                            it.contains("deactivate device admin") ||
                            it.contains("deactivate admin") ||
                            it.contains("remover administrador")
                }
                if (isDeviceAdminDeactivation) {
                    val isAdminLockIn = texts.any {
                        it.contains("lock in") || it.contains("lockin") || it.contains(adminLabel) || it.contains(appLabel) || it.contains(myPkgLower)
                    }
                    if (isAdminLockIn) {
                        val removingApp = texts.any { it.contains("desinstalar") || it.contains("uninstall") }
                        return interceptUninstall(pkg, now, challengeMode = if (removingApp)
                            com.example.UninstallProtectionActivity.MODE_UNINSTALL_APP else
                            com.example.UninstallProtectionActivity.MODE_DEACTIVATE_ADMIN)
                    }
                    return false
                }

                // Subcase 2.2: Settings App Info page for Lock In
                val entityHeaderNodes = targetRoot.findAccessibilityNodeInfosByViewId("com.android.settings:id/entity_header_title")
                val entityHeaderSamsung = targetRoot.findAccessibilityNodeInfosByViewId("com.samsung.android.settings:id/entity_header_title")
                val entityHeaderMiui = targetRoot.findAccessibilityNodeInfosByViewId("com.miui.securitycenter:id/app_name")
                val headerTitle = try {
                    when {
                        entityHeaderNodes.isNotEmpty() -> entityHeaderNodes[0].text?.toString()?.trim()?.lowercase()
                        entityHeaderSamsung.isNotEmpty() -> entityHeaderSamsung[0].text?.toString()?.trim()?.lowercase()
                        entityHeaderMiui.isNotEmpty() -> entityHeaderMiui[0].text?.toString()?.trim()?.lowercase()
                        else -> null
                    }
                } finally {
                    entityHeaderNodes.forEach { try { it.recycle() } catch (_: Exception) {} }
                    entityHeaderSamsung.forEach { try { it.recycle() } catch (_: Exception) {} }
                    entityHeaderMiui.forEach { try { it.recycle() } catch (_: Exception) {} }
                }

                // If the App Info header title is another app, NEVER intercept!
                if (headerTitle != null && headerTitle != appLabel && headerTitle != "lock in" && headerTitle != "lockin") {
                    return false
                }

                // Check if user is browsing an app list rather than Lock In's individual page
                val otherAppsFound = commonOtherApps.count { otherApp ->
                    texts.any { t -> t.contains(otherApp, ignoreCase = true) }
                }
                if (otherAppsFound >= 1 && headerTitle == null) {
                    return false
                }

                // Check if there is an uninstall / clear data / force stop action specifically on Lock In's screen
                val hasUninstallAction = texts.any {
                    it == "desinstalar" || it == "uninstall" ||
                            it == "forçar parada" || it == "force stop" ||
                            it == "limpar dados" || it == "limpar armazenamento" || it == "clear storage" ||
                            it == "desinstalação" || it.contains("deseja desinstalar")
                }
                if (!hasUninstallAction) return false

                val hasSpecificLockIn = texts.any { t ->
                    t == appLabel || t == "lock in" || t == "lockin" || t == myPkgLower
                }
                val isRemovalConfirmation = texts.any { it.contains("deseja desinstalar") || it.contains("want to uninstall") ||
                    it.contains("desinstalar") && it.contains("?") || it.contains("uninstall") && it.contains("?") }
                if (hasSpecificLockIn && (isRemovalConfirmation || now - uninstallActionClickedEpoch in 0L..1500L)) {
                    return interceptUninstall(pkg, now)
                }
            }

            return false
        } finally {
            try { targetRoot.recycle() } catch (_: Exception) {}
        }
    }

    private fun interceptUninstall(
        pkg: String,
        now: Long,
        challengeMode: String = com.example.UninstallProtectionActivity.MODE_UNINSTALL_APP
    ): Boolean {
        Log.w("LockInAccessibility", "INTERCEPTED UNINSTALL / DEACTIVATION ATTEMPT SPECIFICALLY FOR LOCK IN (pkg: $pkg, mode: $challengeMode)")
        lastUninstallInterceptEpoch = now
        lastUninstallInterceptPackage = pkg
        eventHandler.removeCallbacks(pendingUninstallCheck)
        pendingUninstallPackage = null
        if (showUninstallChallenge(challengeMode)) return true
        // Keep the originating window in place until the challenge is foreground.
        // HOME races the launch and can hide the challenge behind the launcher.
        val intent = Intent(this, com.example.UninstallProtectionActivity::class.java).apply {
            putExtra(com.example.UninstallProtectionActivity.EXTRA_CHALLENGE_MODE, challengeMode)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        XiaomiCompatibilityHelper.safelyStartActivity(this, intent)
        return true
    }

    fun isUninstallDialogActive(): Boolean {
        if (Companion.isAnyUninstallActive()) return true
        var root: AccessibilityNodeInfo? = null
        try {
            root = rootInActiveWindow ?: return false
            val p = root.packageName?.toString() ?: ""
            if (p.contains("packageinstaller") || p.contains("installer") || p.contains("settings")) {
                val texts = mutableListOf<String>()
                collectWindowTexts(root, texts, depth = 0)
                return texts.any {
                    it.contains("desinstalar") || it.contains("uninstall") ||
                            it.contains("deseja desinstalar") || it.contains("desinstalação") ||
                            it.contains("remover")
                }
            }
        } catch (_: Exception) {
        } finally {
            try { root?.recycle() } catch (_: Exception) {}
        }
        return false
    }

    private fun collectWindowTexts(node: AccessibilityNodeInfo, texts: MutableList<String>, depth: Int) {
        if (depth > 4 || texts.size >= 20) return
        val t = node.text?.toString()?.trim()
        if (!t.isNullOrEmpty()) texts.add(t.lowercase())
        val cd = node.contentDescription?.toString()?.trim()
        if (!cd.isNullOrEmpty()) texts.add(cd.lowercase())

        for (i in 0 until node.childCount) {
            if (!scanBudget.tryAcquire()) break
            val child = node.getChild(i) ?: continue
            try {
                collectWindowTexts(child, texts, depth + 1)
            } finally {
                try { child.recycle() } catch (_: Exception) {}
            }
        }
    }

    override fun onInterrupt() {
        uninstallOverlay.dismiss()
        depletedLimitOverlay?.dismiss()
        Log.d("LockInAccessibility", "Service interrupted")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        if (BankingSecurityHelper.shouldSuspendProtection()) setBankingIsolationMode(true)
        recheckForeground()
        Log.d("LockInAccessibility", "Lock in Accessibility Service connected")
        try {
            screenReceiver = ScreenLockReceiver()
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            screenReceiver?.let {
                ContextCompat.registerReceiver(
                    this,
                    it,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
            }
        } catch (_: Exception) {
        }
        try {
            if (android.provider.Settings.canDrawOverlays(applicationContext)) {
                FloatingIslandService.ensureStarted(applicationContext)
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Durante a pausa, recebe apenas mudanças de janela para reconhecer a saída do banco.
     */
    fun setBankingIsolationMode(isolated: Boolean) {
        if (isolated) {
            eventHandler.removeCallbacks(pendingVideoStateRunnable)
            eventHandler.removeCallbacks(pendingUninstallCheck)
            eventHandler.removeCallbacks(pendingFocusWindowCheck)
            focusWindowCheckQueued.set(false)
            synchronized(queuedEvents) {
                queuedEvents.forEach { it.recycle() }
                queuedEvents.clear()
            }
            mainHandler.post {
                if (BankingSecurityHelper.shouldSuspendProtection()) {
                    uninstallOverlay.dismiss()
                    depletedLimitOverlay?.dismiss()
                }
            }
        }
        try {
            val info = serviceInfo ?: return
            info.packageNames = null
            if (isolated) {
                info.flags = info.flags and
                    (android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                        android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS).inv()
                info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                Log.i("LockInAccessibility", "Accessibility isolated for banking safety")
            } else {
                info.flags = info.flags or
                    android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                    android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                    AccessibilityEvent.TYPE_VIEW_CLICKED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
                Log.i("LockInAccessibility", "Accessibility restored to standard monitoring")
            }
            serviceInfo = info
        } catch (e: Exception) {
            Log.w("LockInAccessibility", "Failed to update serviceInfo isolation mode", e)
        }
    }

    internal fun showDepletedScreenIfActivityDidNotOpen(pkg: String, appName: String) {
        eventHandler.postDelayed({
            if (processingStopped || BankingSecurityHelper.shouldSuspendProtection()) return@postDelayed
            if (currentWindowPackage() == pkg &&
                (LimitTimerManager.sessionState.value.let { it.packageName == pkg && it.isBlocked } ||
                    AppBlockEnforcer.isAppDepleted(pkg))) {
                mainHandler.post {
                    if (processingStopped || BankingSecurityHelper.shouldSuspendProtection() ||
                        currentWindowPackage() != pkg) return@post
                    val overlay = depletedLimitOverlay ?: DepletedLimitOverlay(this).also { depletedLimitOverlay = it }
                    if (!overlay.show(pkg, appName)) performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }
        }, 400L)
    }

    internal fun leaveExhaustedVideo(pkg: String, short: Boolean, pip: Boolean) {
        eventHandler.post {
            if (processingStopped || BankingSecurityHelper.shouldSuspendProtection()) return@post
            if (pip) {
                val window = windows.orEmpty().firstOrNull { isWindowInPictureInPicture(it) } ?: return@post
                val node = window.root ?: return@post
                try { if (node.packageName?.toString() == pkg) dismissPipNode(node) } finally { node.recycle() }
                return@post
            }
            val generation = windowGeneration
            if (foregroundPackage != pkg || currentWindowPackage() != pkg) return@post
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastFormatExit < 900L) return@post
            scanBudget.reset()
            lastBrowserPackage = null
            val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
            val state = try {
                detectVideoPlaybackState(event, pkg, detectBrowserRawUrl(pkg, System.currentTimeMillis()), System.currentTimeMillis())
            } finally { event.recycle() }
            if (!state.isVideoActive || state.isShortVideo != short || generation != windowGeneration ||
                foregroundPackage != pkg || currentWindowPackage() != pkg || BankingSecurityHelper.shouldSuspendProtection()) return@post
            if (performGlobalAction(GLOBAL_ACTION_BACK)) {
                lastFormatExit = now
                mainHandler.post {
                    if (foregroundPackage == pkg && !BankingSecurityHelper.shouldSuspendProtection()) {
                        Toast.makeText(this, if (short) "Tempo de vídeos curtos esgotado" else "Tempo de vídeos longos esgotado", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    internal fun recheckForeground() {
        eventHandler.post {
            if (BankingSecurityHelper.shouldSuspendProtection()) return@post
            val pkg = currentWindowPackage() ?: return@post
            BankingSecurityHelper.onForegroundChanged(applicationContext, pkg)
            foregroundPackage = pkg
            val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = pkg }
            try { processAccessibilityEvent(event) } finally { event.recycle() }
        }
    }

    override fun onDestroy() {
        processingStopped = true
        synchronized(queuedEvents) { queuedEvents.forEach { it.recycle() }; queuedEvents.clear() }
        if (eventThread.isAlive) {
            eventHandler.removeCallbacksAndMessages(null)
            eventThread.quitSafely()
        }
        super.onDestroy()
        uninstallOverlay.dismiss()
        depletedLimitOverlay?.dismiss()
        mainHandler.removeCallbacks(pendingUninstallCheck)
        if (instance == this) {
            LimitTimerManager.stopTimer(applicationContext)
            instance = null
            foregroundPackage = null
        }
        try {
            mainHandler.removeCallbacks(pendingVideoStateRunnable)
            screenReceiver?.let { unregisterReceiver(it) }
            screenReceiver = null
        } catch (_: Exception) {
        }
    }

    companion object {
        @Volatile internal var foregroundPackage: String? = null
            private set
        var instance: LockInAccessibilityService? = null
            private set

        @Volatile
        var isUninstallingOtherApp: Boolean = false

        @Volatile
        var allowedUninstallPackage: String? = null

        @Volatile
        var allowedUninstallTimestamp: Long = 0L

        fun isAnyUninstallActive(): Boolean {
            val elapsed = System.currentTimeMillis() - allowedUninstallTimestamp
            if (elapsed > 15_000L) {
                isUninstallingOtherApp = false
                return false
            }
            return isUninstallingOtherApp
        }

        fun allowTemporaryUninstall(targetPackage: String?) {
            allowedUninstallPackage = targetPackage
            allowedUninstallTimestamp = System.currentTimeMillis()
            isUninstallingOtherApp = true
        }

        /**
         * Dismisses the target app's active window without sending
         * the device to the launcher Home screen (which would minimize BlockedActivity).
         */
        fun closeAndDismissApp(context: Context, targetPackage: String? = null) {
            // Dismiss the active window through the user-enabled accessibility service.
            instance?.let { service ->
                var activeRoot: AccessibilityNodeInfo? = null
                try {
                    activeRoot = service.rootInActiveWindow
                    val activePkg = activeRoot?.packageName?.toString()
                    if (!targetPackage.isNullOrBlank() && activePkg == targetPackage) {
                        service.performGlobalAction(GLOBAL_ACTION_BACK)
                    }
                } catch (e: Exception) {
                    Log.w("LockInAccessibility", "Error performing back on active app window", e)
                } finally {
                    try { activeRoot?.recycle() } catch (_: Exception) {}
                }
            }
        }

        fun closeActiveAppWindow(context: Context? = null, targetPackage: String? = null) {
            val ctx = context ?: instance?.applicationContext
            if (ctx != null) {
                closeAndDismissApp(ctx, targetPackage)
            } else if (!targetPackage.isNullOrBlank()) {
                instance?.let { service ->
                    var activeRoot: AccessibilityNodeInfo? = null
                    try {
                        activeRoot = service.rootInActiveWindow
                        val activePkg = activeRoot?.packageName?.toString()
                        if (activePkg == targetPackage) {
                            service.performGlobalAction(GLOBAL_ACTION_BACK)
                        }
                    } catch (_: Exception) {
                    } finally {
                        try { activeRoot?.recycle() } catch (_: Exception) {}
                    }
                }
            }
        }
    }
}
