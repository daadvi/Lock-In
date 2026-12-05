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
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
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
                icon = Icons.Outlined.Home,
                label = "Início",
                testTag = "dock_nav_dashboard"
            ),
            DockNavItem(
                screen = Screen.FOCUS_TIME,
                icon = Icons.Outlined.Lock,
                label = "Foco",
                testTag = "dock_nav_lock_routines"
            ),
            DockNavItem(
                screen = Screen.STATISTICS,
                icon = Icons.Outlined.BarChart,
                label = "Uso",
                testTag = "dock_nav_status"
            ),
            DockNavItem(
                screen = Screen.FRIENDS_PANEL,
                icon = Icons.Outlined.Groups,
                label = "Amigos",
                testTag = "dock_nav_friends"
            ),
            DockNavItem(
                screen = Screen.APP_SELECTION,
                icon = Icons.Outlined.Apps,
                label = "Apps",
                testTag = "dock_nav_apps"
            ),
            DockNavItem(
                screen = Screen.SETTINGS,
                icon = Icons.Outlined.Settings,
                label = "Ajustes",
                testTag = "dock_nav_settings"
            )
        )
    }

    val selectedScreen = when (currentScreen) {
        Screen.CLOCK_LIMIT, Screen.WEB_LINKS -> Screen.APP_SELECTION
        Screen.STYLING, Screen.RESET_SETTINGS, Screen.PERMISSIONS -> Screen.SETTINGS
        else -> currentScreen
    }
    val selectedIndex = items.indexOfFirst { it.screen == selectedScreen }.coerceAtLeast(0)
    val dockShape = RoundedCornerShape(28.dp)
    BoxWithConstraints(
        modifier = modifier.widthIn(max = 520.dp).fillMaxWidth()
            .shadow(LockInDesign.dockElevation, dockShape, clip = false)
            .clip(dockShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), dockShape)
            .padding(4.dp)
    ) {
        val cellWidth = maxWidth / items.size
        val indicatorOffset by animateDpAsState(
            cellWidth * selectedIndex + 4.dp,
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
            label = "dock_selection_position"
        )
        Box(
            Modifier.align(Alignment.CenterStart).offset(x = indicatorOffset)
                .width(cellWidth - 8.dp).heightIn(min = 48.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
        )
        Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { index, item ->
                val isSelected = selectedIndex == index
                val iconTint by animateColorAsState(
                    if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "dock_tint_$index"
                )
                Box(
                    Modifier.weight(1f).heightIn(min = LockInDesign.dockItemHeight)
                        .clip(RoundedCornerShape(20.dp))
                        .semantics { if (compact) contentDescription = item.label }
                        .selectable(selected = isSelected, role = Role.Tab, onClick = {
                            if (currentScreen != item.screen) {
                                com.example.util.AppHaptics.tap(context)
                                onNavigate(item.screen)
                            }
                        }).testTag(item.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(item.icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
                        if (!compact) Text(item.label, fontSize = 11.sp, lineHeight = 14.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = iconTint)
                    }
                }
            }
        }
    }
}