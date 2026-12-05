package com.example.ui.components


import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.example.ui.theme.LockInDesign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.Screen
import com.example.ui.theme.CmfDark

data class DockNavItem(
    val screen: Screen,
    val icon: ImageVector,
    val label: String,
    val testTag: String
)

@Composable
fun AppBottomDock(
    currentScreen: Screen,
    accentColor: Color,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val compact = LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale > 1.15f
    val items = remember {
        listOf(
            DockNavItem(
                screen = Screen.DASHBOARD,
                icon = Icons.Default.Dashboard,
                label = "Início",
                testTag = "dock_nav_dashboard"
            ),
            DockNavItem(
                screen = Screen.FOCUS_TIME,
                icon = Icons.Default.Lock,
                label = "Foco",
                testTag = "dock_nav_lock_routines"
            ),
            DockNavItem(
                screen = Screen.STATISTICS,
                icon = Icons.Default.BarChart,
                label = "Uso",
                testTag = "dock_nav_status"
            ),
            DockNavItem(
                screen = Screen.FRIENDS_PANEL,
                icon = Icons.Default.Groups,
                label = "Amigos",
                testTag = "dock_nav_friends"
            ),
            DockNavItem(
                screen = Screen.APP_SELECTION,
                icon = Icons.Default.Apps,
                label = "Apps",
                testTag = "dock_nav_apps"
            ),
            DockNavItem(
                screen = Screen.SETTINGS,
                icon = Icons.Default.Settings,
                label = "Ajustes",
                testTag = "dock_nav_settings"
            )
        )
    }

    val isDark = com.example.ui.theme.LocalIsDarkTheme.current
    val dockBg = Color(0xFF191919)
    val selectedPillBg = Color(0xFFF7F7F5)
    val unselectedIconColor = Color(0xFFBDBDBD)

    // Outer floating pill dock with rounded corners and subtle shadow/border
    Box(
        modifier = modifier.widthIn(max = 520.dp).fillMaxWidth()
            .shadow(LockInDesign.dockElevation, RoundedCornerShape(50), clip = false)
            .clip(RoundedCornerShape(50))
            .background(dockBg)
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            items.forEach { item ->
                val isSelected = when (item.screen) {
                    Screen.DASHBOARD -> currentScreen == Screen.DASHBOARD
                    Screen.FOCUS_TIME -> currentScreen == Screen.FOCUS_TIME
                    Screen.STATISTICS -> currentScreen == Screen.STATISTICS
                    Screen.FRIENDS_PANEL -> currentScreen == Screen.FRIENDS_PANEL
                    Screen.APP_SELECTION -> currentScreen == Screen.APP_SELECTION || currentScreen == Screen.CLOCK_LIMIT || currentScreen == Screen.WEB_LINKS
                    Screen.SETTINGS -> currentScreen == Screen.SETTINGS || currentScreen == Screen.STYLING || currentScreen == Screen.RESET_SETTINGS || currentScreen == Screen.PERMISSIONS
                    else -> currentScreen == item.screen
                }

                val animatedBgColor by animateColorAsState(
                    targetValue = if (isSelected) selectedPillBg else Color.Transparent,
                    label = "dock_pill_bg_${item.screen}"
                )

                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) Color(0xFF191919) else unselectedIconColor,
                    label = "dock_pill_tint_${item.screen}"
                )

                Box(
                    modifier = Modifier
                        .heightIn(min = LockInDesign.dockItemHeight)
                        .weight(1f)
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(animatedBgColor)
                        .semantics { if (compact) contentDescription = item.label }
                        .selectable(selected = isSelected, role = Role.Tab, onClick = {
                            if (currentScreen != item.screen) {
                                com.example.util.AppHaptics.tap(context)
                                onNavigate(item.screen)
                            }
                        })
                        .testTag(item.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(imageVector = item.icon, contentDescription = null, tint = iconTint,
                            modifier = Modifier.size(22.dp))
                        if (!compact) Text(item.label, fontSize = 12.sp, lineHeight = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = iconTint)
                    }
                }
            }
        }
    }
}
