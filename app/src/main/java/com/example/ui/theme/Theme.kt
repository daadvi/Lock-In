package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import com.example.ui.components.TextInputProtection

val LocalCustomTextColor = compositionLocalOf { CmfDefaultOrange }
val LocalIsDarkTheme = compositionLocalOf { false }

private val CmfColorScheme = lightColorScheme(
    primary = CmfDefaultOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFF0EB),
    onPrimaryContainer = CmfDefaultOrange,
    secondary = CmfDark,
    onSecondary = Color.White,
    background = Color(0xFFF5F5F2),
    onBackground = Color(0xFF20221E),
    surface = CmfWhite,
    onSurface = Color(0xFF20221E),
    surfaceVariant = Color(0xFFEEEFEA),
    onSurfaceVariant = Color(0xFF555B51),
    outline = Color(0xFFD5D9D0),
    outlineVariant = Color(0xFFB9BFB4)
)

private val CmfDarkColorScheme = darkColorScheme(
    primary = CmfDefaultOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2E1508),
    onPrimaryContainer = Color(0xFFFF7A33),
    secondary = Color(0xFFEEEFEA),
    onSecondary = Color(0xFF20221E),
    background = Color(0xFF10120F),
    onBackground = Color(0xFFF0F2EB),
    surface = Color(0xFF1B1E19),
    onSurface = Color(0xFFF0F2EB),
    surfaceVariant = Color(0xFF252A22),
    onSurfaceVariant = Color(0xFFB9BFB4),
    outline = Color(0xFF535B4B),
    outlineVariant = Color(0xFF333A2D)
)

internal fun colorContrast(a: Color, b: Color): Float {
    val first = a.luminance()
    val second = b.luminance()
    return (maxOf(first, second) + 0.05f) / (minOf(first, second) + 0.05f)
}

internal fun readableAccent(requested: Color, surface: Color): Color {
    val ink = if (surface.luminance() > 0.5f) Color.Black else Color.White
    for (step in 0..20) {
        val candidate = lerp(requested, ink, step / 20f)
        val container = candidate.copy(alpha = 0.12f).compositeOver(surface)
        if (colorContrast(candidate, container) >= 4.5f) return candidate
    }
    return ink
}

@Composable
fun LockInTheme(
    customTextColor: Color = CmfDefaultOrange,
    themeMode: String = "SYSTEM",
    content: @Composable () -> Unit
) {
    val isSystemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemDark
    }

    val requested = if (customTextColor == CmfDefaultOrange) {
        if (isDark) Color(0xFFFF8A4C) else Color(0xFFB83D00)
    } else customTextColor
    val baseScheme = if (isDark) CmfDarkColorScheme else CmfColorScheme
    val accent = androidx.compose.runtime.remember(requested, baseScheme) { readableAccent(requested, baseScheme.surfaceVariant) }
    val dynamicScheme = baseScheme.copy(
        primary = accent,
        onPrimary = if (colorContrast(accent, Color.White) >= 4.5f) Color.White else Color.Black,
        primaryContainer = accent.copy(alpha = 0.12f).compositeOver(baseScheme.surface),
        onPrimaryContainer = accent
    )

    val platformHaptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val gatedHaptics = androidx.compose.runtime.remember(platformHaptics, context) {
        object : androidx.compose.ui.hapticfeedback.HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: androidx.compose.ui.hapticfeedback.HapticFeedbackType) {
                if (com.example.util.AppHaptics.isEnabled(context)) {
                    platformHaptics.performHapticFeedback(hapticFeedbackType)
                }
            }
        }
    }
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            val insetsController = androidx.core.view.WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(
        LocalCustomTextColor provides accent,
        LocalIsDarkTheme provides isDark,
        androidx.compose.ui.platform.LocalHapticFeedback provides gatedHaptics
    ) {
        MaterialTheme(
            colorScheme = dynamicScheme,
            typography = Typography
        ) {
            TextInputProtection {
                CompositionLocalProvider(
                    LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                    content = content
                )
            }
        }
    }
}
