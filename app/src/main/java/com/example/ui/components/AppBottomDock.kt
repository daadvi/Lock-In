package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.Screen
import com.example.ui.theme.LockInDesign

data class DockNavItem(val screen: Screen, val icon: ImageVector, val label: String, val testTag: String)

@Composable
fun AppBottomDock(currentScreen: Screen, accentColor: Color, onNavigate: (Screen) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val showLabels = LocalDensity.current.fontScale <= 1.15f
    val smallScreen = LocalConfiguration.current.screenWidthDp < 360
    val items = remember {
        listOf(
            DockNavItem(Screen.DASHBOARD, LockInIcons.Home, "Início", "dock_nav_dashboard"),
            DockNavItem(Screen.FOCUS_TIME, LockInIcons.Focus, "Foco", "dock_nav_lock_routines"),
            DockNavItem(Screen.STATISTICS, LockInIcons.Usage, "Uso", "dock_nav_status"),
            DockNavItem(Screen.FRIENDS_PANEL, LockInIcons.Friends, "Amigos", "dock_nav_friends"),
            DockNavItem(Screen.APP_SELECTION, LockInIcons.Apps, "Apps", "dock_nav_apps")
        )
    }
    val selectedScreen = when (currentScreen) {
        Screen.CLOCK_LIMIT, Screen.WEB_LINKS -> Screen.APP_SELECTION
        Screen.STYLING, Screen.RESET_SETTINGS, Screen.PERMISSIONS -> Screen.SETTINGS
        else -> currentScreen
    }
    val selectedIndex = items.indexOfFirst { it.screen == selectedScreen }
    val background = MaterialTheme.colorScheme.surfaceContainerHigh
    val border = MaterialTheme.colorScheme.outlineVariant
    fun navigate(screen: Screen) {
        if (currentScreen != screen) {
            com.example.util.AppHaptics.tap(context)
            onNavigate(screen)
        }
    }
    Row(modifier.widthIn(max = 416.dp).fillMaxWidth().selectableGroup(),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.weight(1f)
            .shadow(LockInDesign.dockElevation, CircleShape, clip = false)
            .clip(CircleShape).background(background).border(1.dp, border, CircleShape).padding(4.dp)) {
            val cellWidth = maxWidth / items.size
            val offset by animateDpAsState(cellWidth * selectedIndex.coerceAtLeast(0),
                tween(240, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)), label = "dock_selection_position")
            val selectionAlpha by animateFloatAsState(if (selectedIndex < 0) 0f else 1f, label = "dock_selection_visibility")
            Box(Modifier.align(Alignment.CenterStart).offset(x = offset)
                .width(cellWidth).height(LockInDesign.dockItemHeight)
                .graphicsLayer { alpha = selectionAlpha }.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(100), label = "dock_press_$index")
                    val lift by animateFloatAsState(if (selected) -1.5f else 0f, tween(180), label = "dock_icon_lift_$index")
                    val density = LocalDensity.current.density
                    val tint by animateColorAsState(if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(160),
                        label = "dock_tint_$index")
                    Column(Modifier.weight(1f).heightIn(min = LockInDesign.dockItemHeight).clip(CircleShape)
                        .semantics { if (!showLabels) contentDescription = item.label }
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .selectable(selected, interactionSource = interaction, indication = null, role = Role.Tab, onClick = { navigate(item.screen) }).testTag(item.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(item.icon, null, tint = tint, modifier = Modifier.size(21.dp).graphicsLayer { translationY = lift * density })
                        if (showLabels) Text(item.label, fontSize = 10.sp, lineHeight = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = tint,
                            modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        val settingsSelected = selectedScreen == Screen.SETTINGS
        val settingsInteraction = remember { MutableInteractionSource() }
        val settingsPressed by settingsInteraction.collectIsPressedAsState()
        val settingsScale by animateFloatAsState(if (settingsPressed) 0.96f else 1f, tween(100), label = "dock_settings_press")
        val settingsRotation by animateFloatAsState(if (settingsSelected) 18f else 0f, tween(240), label = "dock_settings_rotation")
        Box(Modifier.size(if (smallScreen) 48.dp else 52.dp)
            .graphicsLayer { scaleX = settingsScale; scaleY = settingsScale }
            .shadow(LockInDesign.dockElevation, CircleShape, clip = false).clip(CircleShape)
            .background(if (settingsSelected) MaterialTheme.colorScheme.primaryContainer else background)
            .border(1.dp, if (settingsSelected) accentColor.copy(alpha = .35f) else border, CircleShape)
            .semantics { contentDescription = "Ajustes" }
            .selectable(settingsSelected, interactionSource = settingsInteraction, indication = null, role = Role.Tab, onClick = { navigate(Screen.SETTINGS) })
            .testTag("dock_nav_settings"), contentAlignment = Alignment.Center) {
            Icon(LockInIcons.Settings, null, tint = if (settingsSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = settingsRotation })
        }
    }
}
