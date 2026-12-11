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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import com.example.ui.components.TextInputProtection

val LocalCustomTextColor = compositionLocalOf { CmfDefaultOrange }
val LocalIsDarkTheme = compositionLocalOf { false }
val LocalIndicatorColor = compositionLocalOf { CmfDefaultOrange }

private val CmfColorScheme = lightColorScheme(
    primary = CmfDefaultOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFF0EB),
    onPrimaryContainer = CmfDefaultOrange,
    secondary = CmfDark,
    onSecondary = Color.White,
    background = Color(0xFFF3F3F0),
    onBackground = Color(0xFF20211F),
    surface = CmfWhite,
    onSurface = Color(0xFF20211F),
    surfaceVariant = Color(0xFFEAEAE6),
    onSurfaceVariant = Color(0xFF61635D),
    outline = Color(0xFF85877E),
    outlineVariant = Color(0xFFD3D4CE),
    surfaceContainerHigh = Color.White
)

private val CmfDarkColorScheme = darkColorScheme(
    primary = CmfDefaultOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2E1508),
    onPrimaryContainer = CmfDefaultOrange,
    secondary = Color(0xFFEDEDED),
    onSecondary = Color(0xFF191919),
    background = Color(0xFF10120F),
    onBackground = Color(0xFFF4F4EF),
    surface = Color(0xFF1C1E1A),
    onSurface = Color(0xFFF4F4EF),
    surfaceVariant = Color(0xFF282B25),
    onSurfaceVariant = Color(0xFFAFB3A7),
    outline = Color(0xFF777E6C),
    outlineVariant = Color(0xFF3C4036),
    surfaceContainerHigh = Color(0xFF252822)
)

internal fun colorContrast(a: Color, b: Color): Float {
    val first = a.luminance()
    val second = b.luminance()
    return (maxOf(first, second) + 0.05f) / (minOf(first, second) + 0.05f)
}

internal fun readableAccent(requested: Color, surface: Color, minContrast: Float = 4.5f): Color {
    val ink = if (surface.luminance() > 0.5f) Color.Black else Color.White
    for (step in 0..20) {
        val candidate = lerp(requested, ink, step / 20f)
        val container = candidate.copy(alpha = 0.12f).compositeOver(surface)
        if (colorContrast(candidate, container) >= minContrast) return candidate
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

    val requested = resolveAccentColor(customTextColor)
    val baseScheme = if (isDark) CmfDarkColorScheme else CmfColorScheme
    val accent = androidx.compose.runtime.remember(requested, baseScheme) { readableAccent(requested, baseScheme.surfaceVariant) }
    val fill = if (isDark && requested.luminance() < 0.08f) accent else requested
    val dynamicScheme = baseScheme.copy(
        primary = fill,
        onPrimary = if (colorContrast(fill, Color.White) >= 4.5f) Color.White else Color.Black,
        primaryContainer = requested.copy(alpha = if (isDark) 0.18f else 0.12f).compositeOver(baseScheme.surface),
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
        LocalIndicatorColor provides requested,
        LocalIsDarkTheme provides isDark,
        androidx.compose.ui.platform.LocalHapticFeedback provides gatedHaptics
    ) {
        MaterialTheme(
            colorScheme = dynamicScheme,
            shapes = androidx.compose.material3.Shapes(
                small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                medium = androidx.compose.foundation.shape.RoundedCornerShape(LockInDesign.controlRadius),
                large = androidx.compose.foundation.shape.RoundedCornerShape(LockInDesign.cardRadius)
            ),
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
