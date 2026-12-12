package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.core.graphics.toColorInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.BlockedScreen
import com.example.LockInApplication
import com.example.MainActivity
import com.example.ui.theme.LockInTheme

/** Shows the existing blocked screen when Android suppresses its activity launch. */
internal class DepletedLimitOverlay(private val service: AccessibilityService) {
    private var view: ComposeView? = null
    private var owner: Owner? = null
    var blockedPackage: String? = null
        private set
    val isShowing: Boolean get() = view != null

    fun show(pkg: String, appName: String): Boolean {
        if (isShowing) return blockedPackage == pkg
        val manager = service.getSystemService(WindowManager::class.java) ?: return false
        val lifecycleOwner = Owner(::goHome)
        val content = ComposeView(service)
        return try {
            lifecycleOwner.create()
            content.setViewTreeLifecycleOwner(lifecycleOwner)
            content.setViewTreeViewModelStoreOwner(lifecycleOwner)
            content.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            content.setViewTreeOnBackPressedDispatcherOwner(lifecycleOwner)
            content.filterTouchesWhenObscured = true
            content.isFocusableInTouchMode = true
            content.setOnKeyListener { _, code, event ->
                if (code == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    goHome()
                    true
                } else false
            }
            val prefs = LockInApplication.instance.userPreferences
            val accent = runCatching { Color(prefs.textColorHex.value.toColorInt()) }
                .getOrDefault(com.example.ui.theme.CmfDefaultOrange)
            content.setContent {
                val theme by prefs.themeMode.collectAsStateWithLifecycle()
                LockInTheme(customTextColor = accent, themeMode = theme) {
                    BlockedScreen(
                        blockedTarget = appName,
                        prohibitedPackage = pkg,
                        isDepletedLimit = true,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onGoHome = ::goHome,
                        onOpenLockIn = {
                            dismiss()
                            service.startActivity(Intent(service, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            })
                        }
                    )
                }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_SECURE,
                PixelFormat.TRANSLUCENT
            ).apply { title = "Lock-In • Limite esgotado" }
            manager.addView(content, params)
            view = content
            owner = lifecycleOwner
            blockedPackage = pkg
            lifecycleOwner.resume()
            content.requestFocus()
            true
        } catch (_: Exception) {
            runCatching { manager.removeViewImmediate(content) }
            content.disposeComposition()
            lifecycleOwner.destroy()
            view = null
            owner = null
            blockedPackage = null
            false
        }
    }

    private fun goHome() {
        dismiss()
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    }

    fun dismiss() {
        view?.let { content ->
            content.disposeComposition()
            runCatching { service.getSystemService(WindowManager::class.java)?.removeViewImmediate(content) }
        }
        view = null
        owner?.destroy()
        owner = null
        blockedPackage = null
    }

    private class Owner(private val onBack: () -> Unit) : LifecycleOwner, SavedStateRegistryOwner,
        ViewModelStoreOwner, OnBackPressedDispatcherOwner {
        private val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
        override val viewModelStore = ViewModelStore()
        override val onBackPressedDispatcher = OnBackPressedDispatcher(onBack)
        fun create() { savedState.performAttach(); savedState.performRestore(null); registry.currentState = Lifecycle.State.CREATED }
        fun resume() { registry.currentState = Lifecycle.State.RESUMED }
        fun destroy() { registry.currentState = Lifecycle.State.DESTROYED; viewModelStore.clear() }
    }
}
