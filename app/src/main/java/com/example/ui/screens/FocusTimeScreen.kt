package com.example.ui.screens

import com.example.ui.components.popupEntrance

import com.example.ui.theme.DotFontFamily

import com.example.ui.theme.BlockyFontFamily

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.MotionDialog as Dialog
import androidx.compose.foundation.text.KeyboardOptions
import com.example.data.local.FocusRoutine
import com.example.service.FocusTimeManager
import com.example.service.PhoneAppHelper
import com.example.util.AppFilterHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.ui.components.AppIconImage
import com.example.ui.components.CmfTimePickerDialog
import com.example.ui.components.NothingCard
import com.example.ui.components.cmfTextFieldColors

import com.example.ui.theme.LocalCustomTextColor
import com.example.ui.theme.LocalIsDarkTheme

data class SelectableApp(
    val packageName: String,
    val appName: String,
    val isGame: Boolean
)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FocusTimeScreen(
    initialTargetPackage: String? = null,
    initialTargetAppName: String? = null,
    onClearTargetApp: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalCustomTextColor.current

    // Tabs: 0 = "BLOQUEIO TOTAL", 1 = "ROTINAS"
    var selectedTab by rememberSaveable { mutableIntStateOf(if (!initialTargetPackage.isNullOrBlank()) 1 else 0) }

    // Direct Focus State
    var durationMinutes by rememberSaveable { mutableIntStateOf(30) }
    val directAllowedApps = remember { mutableStateListOf<String>() }
    val allowedGroups = remember { mutableStateListOf<FocusTimeManager.AllowedAppGroup>().apply {
        addAll(FocusTimeManager.getAllowedAppGroups(context))
    } }
    var savingAllowedGroup by remember { mutableStateOf<Int?>(null) }

    // Routines State
    val routines = remember { mutableStateListOf<FocusRoutine>() }
    val expandedAppPackages = remember { mutableStateListOf<String>() }
    val targetAppsForNewRoutine = remember { mutableStateListOf<Pair<String, String>>() }
    var showAppPickerToCreateRoutine by remember { mutableStateOf(false) }

    // Presets State
    val presetsList = remember { mutableStateListOf<FocusTimeManager.FocusPreset>() }

    // Dialog States
    var showAppPickerForDirect by remember { mutableStateOf(false) }
    var showRoutineTypeChoiceDialog by remember { mutableStateOf(false) }
    var showCreateRoutineDialog by remember { mutableStateOf(false) }
    var showConfirmStartDialog by remember { mutableStateOf(false) }
    var showCustomDurationDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var selectedRoutineId by remember { mutableStateOf<String?>(null) }
    var showAppPickerForRoutineId by remember { mutableStateOf<String?>(null) }
    var timeAdjustDialogState by remember { mutableStateOf<Triple<FocusRoutine, Boolean, String>?>(null) }

    val installedApps = remember { mutableStateListOf<SelectableApp>() }

    // Load installed apps, routines, and presets
    LaunchedEffect(Unit) {
        val existingRoutines = FocusTimeManager.getRoutines(context)
        routines.clear()
        routines.addAll(existingRoutines)
        if (selectedRoutineId == null && routines.isNotEmpty()) {
            selectedRoutineId = routines.first().id
        }

        val loadedPresets = FocusTimeManager.getPresets(context)
        presetsList.clear()
        presetsList.addAll(loadedPresets)

        val existingAllowed = FocusTimeManager.getAllowedPackages(context)
            .filterNot { PhoneAppHelper.isPhoneDialerApp(context, it) }
            .filterNot { AppFilterHelper.isLockInSelfApp(context, it) }
            .take(3)
        directAllowedApps.clear()
        if (existingAllowed.isNotEmpty()) {
            directAllowedApps.addAll(existingAllowed)
            FocusTimeManager.setEmergencyAllowedPackages(context, directAllowedApps.toList())
        } else {
            // Check for installed essential messaging apps like WhatsApp, never Phone!
            val candidateEssential = listOf("com.whatsapp", "com.google.android.apps.messaging", "com.android.mms")
            val pm = context.packageManager
            val found = candidateEssential.firstOrNull { pkg ->
                try { pm.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }
            }
            if (found != null) {
                directAllowedApps.add(found)
                FocusTimeManager.setEmergencyAllowedPackages(context, directAllowedApps.toList())
            }
        }

        val apps = withContext(Dispatchers.IO) {
            com.example.util.LauncherAppsCatalog.load(context).mapNotNull { installed ->
                val pkg = installed.packageName
                val label = installed.label
                // Phone apps must NEVER be selectable as allowed apps (Requirement 2)
                if (PhoneAppHelper.isPhoneDialerApp(context, pkg, label)) return@mapNotNull null
                SelectableApp(pkg, label, FocusTimeManager.isGameApp(context, pkg))
            }.distinctBy { it.packageName }.sortedBy { it.appName }
        }

        installedApps.clear()
        installedApps.addAll(apps)
    }

    LaunchedEffect(initialTargetPackage) {
        if (!initialTargetPackage.isNullOrBlank()) {
            selectedTab = 1
            if (!expandedAppPackages.contains(initialTargetPackage)) {
                expandedAppPackages.add(initialTargetPackage)
            }
            val appName = initialTargetAppName ?: installedApps.firstOrNull { it.packageName == initialTargetPackage }?.appName ?: "App"
            val hasRoutines = routines.any { initialTargetPackage in it.resolvedTargetPackages }
            if (!hasRoutines) {
                targetAppsForNewRoutine.clear()
                    targetAppsForNewRoutine.add(Pair(initialTargetPackage, appName))
                showCreateRoutineDialog = true
            }
        }
    }

    val isDark = LocalIsDarkTheme.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val tabBg = MaterialTheme.colorScheme.surfaceVariant
    val activeTabBg = accentColor
    val activeTabTextColor = MaterialTheme.colorScheme.onPrimary

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("focus_time_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Voltar",
                            tint = textColor
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Foco e rotinas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = BlockyFontFamily,
                        color = textColor
                    )
                }

                // Nothing OS Tab Segmented Control
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                        .background(tabBg)
                        .selectableGroup()
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                            .background(if (selectedTab == 0) activeTabBg else Color.Transparent)
                            .selectable(selectedTab == 0, role = Role.Tab) { selectedTab = 0 }
                            .heightIn(min = 48.dp)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Foco agora",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = BlockyFontFamily,
                            color = if (selectedTab == 0) activeTabTextColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                            .background(if (selectedTab == 1) activeTabBg else Color.Transparent)
                            .selectable(selectedTab == 1, role = Role.Tab) { selectedTab = 1 }
                            .heightIn(min = 48.dp)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Rotinas",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = BlockyFontFamily,
                            color = if (selectedTab == 1) activeTabTextColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tab Content
                if (selectedTab == 0) {
                    // --- TAB 1: BLOQUEAR O TELEFONE POR UM DETERMINADO TEMPO ---
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().testTag("focus_content"),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Duration Selector & Presets
                        item {
                            NothingCard(
                                title = "Duração da sessão"
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = formatMinutesToReadable(durationMinutes),
                                            fontSize = 56.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = BlockyFontFamily,
                                            color = accentColor,
                                            letterSpacing = 0.sp
                                        )

                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            // Custom Time Button
                                            Box(
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                    .clickable { showCustomDurationDialog = true }
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = "Tempo Personalizado",
                                                        tint = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Personalizar",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }

                                            // Save as Preset Button
                                            Box(
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                    .clickable { showSavePresetDialog = true }
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.BookmarkAdd,
                                                        contentDescription = "Criar Preset",
                                                        tint = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Salvar Preset",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    Text(
                                        text = "Durações rápidas",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = BlockyFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))

                                    // Presets Grid / Flow Layout
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        presetsList.chunked(4).forEach { rowItems ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                rowItems.forEach { preset ->
                                                    val isSel = durationMinutes == preset.minutes
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                            .background(if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                                            .border(
                                                                width = 1.dp,
                                                                color = if (isSel) accentColor else MaterialTheme.colorScheme.outline,
                                                                shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius)
                                                            )
                                                            .clickable { durationMinutes = preset.minutes }
                                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.Center
                                                        ) {
                                                            Text(
                                                                text = preset.label,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                fontFamily = BlockyFontFamily,
                                                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                            )
                                                            if (!preset.isDefault) {
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Icon(
                                                                    imageVector = Icons.Default.Close,
                                                                    contentDescription = "Excluir preset",
                                                                    tint = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    modifier = Modifier
                                                                        .size(12.dp)
                                                                        .clickable {
                                                                            FocusTimeManager.deletePreset(context, preset.id)
                                                                            presetsList.remove(preset)
                                                                        }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                // Fill empty space if row has fewer than 4 items
                                                if (rowItems.size < 4) {
                                                    repeat(4 - rowItems.size) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Quick Adjust Buttons (+15m, +30m, -15m)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable {
                                                    durationMinutes = (durationMinutes - 15).coerceAtLeast(1)
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("-15m", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable {
                                                    durationMinutes = (durationMinutes + 15).coerceAtMost(1440)
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("+15m", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable {
                                                    durationMinutes = (durationMinutes + 30).coerceAtMost(1440)
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("+30m", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable {
                                                    durationMinutes = (durationMinutes + 60).coerceAtMost(1440)
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("+1h", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }

                        // Unbreakable Warning Notice
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .testTag("focus_warning_card")
                                    .border(1.dp, Color.Transparent, RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                    .padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Durante o foco",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = BlockyFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            letterSpacing = 0.sp
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = "Apps fora da lista de exceções ficam bloqueados até a sessão terminar. Você pode escolher até 3 apps; telefone e apps financeiros conhecidos também permanecem acessíveis. A pausa dos apps financeiros reconhecidos é automática.",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            lineHeight = 20.sp
                                        )
                                    }
                                }
                            }
                        }

                        // Allowed Apps Selector Card
                        item {
                            NothingCard(
                                modifier = Modifier.testTag("focus_allowed_apps_card"),
                                title = "Apps permitidos",
                                badge = "${directAllowedApps.size}/3"
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "Apps que permanecerão liberados e acessíveis durante o bloqueio (limite máximo rigoroso de 3 aplicativos, ex: WhatsApp, Mensagens, Mapas ou Banco).",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 16.sp
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Phone note
                                    Text("Seleções salvas", style = MaterialTheme.typography.titleSmall)
                                    allowedGroups.forEachIndexed { index, group ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(
                                                enabled = group.packages.isNotEmpty(),
                                                modifier = Modifier.weight(1f).testTag("focus_group_$index"),
                                                onClick = {
                                                    directAllowedApps.clear()
                                                    directAllowedApps.addAll(group.packages)
                                                    FocusTimeManager.setEmergencyAllowedPackages(context, group.packages)
                                                }
                                            ) {
                                                Column(Modifier.fillMaxWidth()) {
                                                    Text(group.name, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        if (group.packages.isEmpty()) "Nenhum app salvo"
                                                        else group.packages.joinToString(" · ") { pkg ->
                                                            installedApps.firstOrNull { it.packageName == pkg }?.appName ?: pkg
                                                        },
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                    if (group.packages.isNotEmpty() && group.packages == directAllowedApps.toList()) {
                                                        Text("Selecionado", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                            IconButton(
                                                enabled = directAllowedApps.isNotEmpty(),
                                                onClick = { savingAllowedGroup = index }
                                            ) {
                                                Icon(Icons.Default.BookmarkAdd, "Salvar apps atuais em ${group.name}")
                                            }
                                        }
                                    }
                                    Text(
                                        "Escolha até 3 apps abaixo e salve em um grupo. Toque no nome de um grupo para usá-lo.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "O telefone de emergência já fica disponível na tela de bloqueio.",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 14.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Useful Apps Indication (Requirement 3: e.g. WhatsApp to communicate if something happens)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                            .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                            .padding(12.dp)
                                    ) {
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Sugestões de apps",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = BlockyFontFamily,
                                                    color = accentColor
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Recomendamos selecionar apenas aplicativos essenciais para emergências ou comunicação vital caso algo aconteça (ex: WhatsApp):",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                lineHeight = 14.sp
                                            )

                                            Spacer(modifier = Modifier.height(8.dp))

                                            val usefulApps = listOf(
                                                Triple("com.whatsapp", "WhatsApp", "Comunicação urgente caso algo aconteça"),
                                                Triple("com.whatsapp.w4b", "WhatsApp Business", "Comunicação essencial de trabalho"),
                                                Triple("com.google.android.apps.maps", "Google Maps", "Navegação e direções"),
                                                Triple("com.ubercab", "Uber", "Transporte e locomoção rápida"),
                                                Triple("com.google.android.apps.messaging", "Mensagens SMS", "Envio e recebimento de códigos")
                                            )

                                            val pm = context.packageManager
                                            val installedUseful = usefulApps.filter { (pkg, _, _) ->
                                                try { pm.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }
                                            }

                                            if (installedUseful.isNotEmpty()) {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    installedUseful.forEach { (pkg, name, purpose) ->
                                                        val isAlreadyAdded = directAllowedApps.contains(pkg)
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                                .background(MaterialTheme.colorScheme.surface)
                                                                .border(1.dp, if (isAlreadyAdded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                                                AppIconImage(packageName = pkg, fallbackLetter = name.first().toString(), sizeDp = 24.dp)
                                                                Spacer(modifier = Modifier.width(8.dp))
                                                                Column {
                                                                    Text(text = name, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                                                                    Text(text = purpose, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                                }
                                                            }

                                                            if (isAlreadyAdded) {
                                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                                    Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                                                    Spacer(modifier = Modifier.width(3.dp))
                                                                    Text(text = "Liberado", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                                                }
                                                            } else {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .clip(RoundedCornerShape(6.dp))
                                                                        .background(MaterialTheme.colorScheme.primary)
                                                                        .clickable {
                                                                            if (directAllowedApps.size < 3) {
                                                                                directAllowedApps.add(pkg)
                                                                                FocusTimeManager.setEmergencyAllowedPackages(context, directAllowedApps.toList())
                                                                                Toast.makeText(context, "$name adicionado aos apps liberados!", Toast.LENGTH_SHORT).show()
                                                                            } else {
                                                                                Toast.makeText(context, "Limite máximo de 3 apps liberados atingido!", Toast.LENGTH_SHORT).show()
                                                                            }
                                                                        }
                                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                                ) {
                                                                    Text(text = "+ Liberar", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Display Allowed Apps List
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        directAllowedApps.forEach { pkg ->
                                            val appInfo = installedApps.firstOrNull { it.packageName == pkg }
                                            val displayName = appInfo?.appName ?: pkg.split(".").lastOrNull()?.replaceFirstChar { it.uppercase() } ?: pkg

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    AppIconImage(
                                                        packageName = pkg,
                                                        fallbackLetter = displayName.firstOrNull()?.uppercase() ?: "A",
                                                        sizeDp = 32.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column {
                                                        Text(
                                                            text = displayName,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 13.sp,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "Liberado durante o foco",
                                                            fontSize = 10.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }

                                                IconButton(
                                                    onClick = {
                                                        directAllowedApps.remove(pkg)
                                                        FocusTimeManager.setEmergencyAllowedPackages(context, directAllowedApps.toList())
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Remover",
                                                        tint = Color.Gray,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Add Button (strictly up to 3 apps)
                                        if (directAllowedApps.size < 3) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                                    .clickable { showAppPickerForDirect = true }
                                                    .padding(vertical = 12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = null,
                                                        tint = accentColor,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "ADICIONAR APP LIBERADO (${directAllowedApps.size}/3)",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = BlockyFontFamily,
                                                        color = accentColor
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Big Trigger CTA
                        item {
                            Button(
                                onClick = { showConfirmStartDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("start_focus_time_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (LocalIsDarkTheme.current) MaterialTheme.colorScheme.surfaceVariant else Color.Black,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Bloquear dispositivo agora",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = BlockyFontFamily,
                                        letterSpacing = 0.sp
                                    )
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                } else {
                    // --- TAB 2: ROTINAS DE BLOQUEIO SEPARADAS POR APPS (FOTO 1 & REQUISITO 1) ---
                    val appRoutinesMap = routines.filter { it.isAppSpecific }
                            .flatMap { r -> r.resolvedTargetPackages.map { pkg -> pkg to r } }
                            .groupBy({ it.first }, { it.second })
                    val generalRoutines = routines.filter { !it.isAppSpecific }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ROTINAS DE BLOQUEIO POR APP",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = BlockyFontFamily,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Bloqueie aplicativos em momentos específicos do dia",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Button(
                                    onClick = { showRoutineTypeChoiceDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius),
                                    modifier = Modifier.testTag("add_routine_button")
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Nova Rotina", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (appRoutinesMap.isEmpty() && generalRoutines.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Nenhuma rotina de bloqueio configurada ainda.",
                                            fontSize = 12.sp,
                                            fontFamily = BlockyFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Selecione um aplicativo para programar momentos do dia em que ele será bloqueado automaticamente.",
                                            fontSize = 10.sp,
                                            fontFamily = BlockyFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 15.sp
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Button(
                                            onClick = { showRoutineTypeChoiceDialog = true },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius),
                                            modifier = Modifier.testTag("empty_state_add_routine_button")
                                        ) {
                                            Text("+ Criar Nova Rotina de Bloqueio", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        // APPS SPECIFIC ROUTINES (Grouped by App with Expandable Accordion)
                        appRoutinesMap.forEach { (targetPkg, appRoutineList) ->
                            val isExpanded = expandedAppPackages.contains(targetPkg)
                            val appName = installedApps.firstOrNull { it.packageName == targetPkg }?.appName
                                ?: appRoutineList.firstOrNull()?.targetAppName
                                ?: targetPkg.split(".").lastOrNull()
                                ?: targetPkg

                            item(key = targetPkg) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, if (isExpanded) accentColor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                        .padding(14.dp)
                                ) {
                                    // App Header Card - Clicking expands/collapses routines
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (isExpanded) {
                                                    expandedAppPackages.remove(targetPkg)
                                                } else {
                                                    expandedAppPackages.add(targetPkg)
                                                }
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            AppIconImage(
                                                packageName = targetPkg,
                                                modifier = Modifier.size(38.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = appName,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = BlockyFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(if (appRoutineList.any { it.isEnabled }) MaterialTheme.colorScheme.primary else Color.Gray)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "${appRoutineList.size} rotina(s) de bloqueio",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontFamily = BlockyFontFamily
                                                    )
                                                }
                                            }
                                        }

                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = if (isExpanded) "Recolher" else "Expandir",
                                            tint = if (isExpanded) accentColor else Color.Gray,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    // WHEN EXPANDED: Show all routines of this specific app!
                                    if (isExpanded) {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                                        Spacer(modifier = Modifier.height(14.dp))

                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            appRoutineList.forEach { r ->
                                                AppRoutineDetailCard(
                                                    routine = r,
                                                    accentColor = accentColor,
                                                    onToggleEnabled = { isEnabled ->
                                                        FocusTimeManager.toggleRoutine(context, r.id, isEnabled)
                                                        val idx = routines.indexOfFirst { it.id == r.id }
                                                        if (idx >= 0) routines[idx] = r.copy(isEnabled = isEnabled)
                                                    },
                                                    onEditTime = { isStart ->
                                                        timeAdjustDialogState = Triple(
                                                            r,
                                                            isStart,
                                                            if (isStart) "Início do Bloqueio: $appName" else "Término do Bloqueio: $appName"
                                                        )
                                                    },
                                                    onToggleDay = { dayNum ->
                                                        val newDays = if (r.daysOfWeek.contains(dayNum)) {
                                                            if (r.daysOfWeek.size > 1) r.daysOfWeek - dayNum else r.daysOfWeek
                                                        } else {
                                                            (r.daysOfWeek + dayNum).sorted()
                                                        }
                                                        val updated = r.copy(daysOfWeek = newDays)
                                                        FocusTimeManager.saveRoutine(context, updated)
                                                        val idx = routines.indexOfFirst { it.id == r.id }
                                                        if (idx >= 0) routines[idx] = updated
                                                    },
                                                    onDelete = {
                                                        FocusTimeManager.deleteRoutine(context, r.id)
                                                        routines.remove(r)
                                                    }
                                                )
                                            }

                                            // CTA to add another routine for THIS app
                                            Button(
                                                onClick = {
                                                    targetAppsForNewRoutine.clear()
                                                        targetAppsForNewRoutine.add(Pair(targetPkg, appName))
                                                    showCreateRoutineDialog = true
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                ),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = accentColor
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "+ Adicionar outro horário para $appName",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = BlockyFontFamily
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // GENERAL / DEVICE-WIDE ROUTINES (if any)
                        if (generalRoutines.isNotEmpty()) {
                            item {
                                val isGeneralExpanded = expandedAppPackages.contains("__GENERAL__")
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (isGeneralExpanded) expandedAppPackages.remove("__GENERAL__") else expandedAppPackages.add("__GENERAL__")
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = "Bloqueio Geral do Dispositivo",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = BlockyFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${generalRoutines.size} rotina(s) geral",
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = if (isGeneralExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = Color.Gray
                                        )
                                    }

                                    if (isGeneralExpanded) {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        generalRoutines.forEach { r ->
                                            AppRoutineDetailCard(
                                                routine = r,
                                                accentColor = accentColor,
                                                onToggleEnabled = { isEnabled ->
                                                    FocusTimeManager.toggleRoutine(context, r.id, isEnabled)
                                                    val idx = routines.indexOfFirst { it.id == r.id }
                                                    if (idx >= 0) routines[idx] = r.copy(isEnabled = isEnabled)
                                                },
                                                onEditTime = { isStart ->
                                                    timeAdjustDialogState = Triple(r, isStart, "Ajustar Horário Geral")
                                                },
                                                onToggleDay = { dayNum ->
                                                    val newDays = if (r.daysOfWeek.contains(dayNum)) {
                                                        if (r.daysOfWeek.size > 1) r.daysOfWeek - dayNum else r.daysOfWeek
                                                    } else {
                                                        (r.daysOfWeek + dayNum).sorted()
                                                    }
                                                    val updated = r.copy(daysOfWeek = newDays)
                                                    FocusTimeManager.saveRoutine(context, updated)
                                                    val idx = routines.indexOfFirst { it.id == r.id }
                                                    if (idx >= 0) routines[idx] = updated
                                                },
                                                onDelete = {
                                                    FocusTimeManager.deleteRoutine(context, r.id)
                                                    routines.remove(r)
                                                }
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))
                                        Button(
                                            onClick = {
                                                targetAppsForNewRoutine.clear()
                                                showCreateRoutineDialog = true
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = accentColor
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "+ Adicionar outro horário geral",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = BlockyFontFamily
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }

        // App Picker Dialog to Create App-Specific Routine
        if (showAppPickerToCreateRoutine) {
            AppExceptionPickerDialog(
                installedApps = installedApps,
                accentColor = accentColor,
                onDismiss = { showAppPickerToCreateRoutine = false },
                onSelectApp = { selectedPkg ->
                    val appName = installedApps.firstOrNull { it.packageName == selectedPkg }?.appName
                        ?: selectedPkg.split(".").lastOrNull()
                        ?: selectedPkg
                    targetAppsForNewRoutine.clear()
                    targetAppsForNewRoutine.add(Pair(selectedPkg, appName))
                    showAppPickerToCreateRoutine = false
                    showCreateRoutineDialog = true
                },
                forBlocking = true,
                onConfirmMultiple = { selected ->
                    targetAppsForNewRoutine.clear()
                    selected.forEach { pkg ->
                        val appName = installedApps.firstOrNull { it.packageName == pkg }?.appName
                            ?: pkg.split(".").lastOrNull()
                            ?: pkg
                        targetAppsForNewRoutine.add(Pair(pkg, appName))
                    }
                    showAppPickerToCreateRoutine = false
                    showCreateRoutineDialog = true
                }
            )
        }

        // Choice Dialog between Device-Wide Routine and App-Specific Routine
        if (showRoutineTypeChoiceDialog) {
            AlertDialog(modifier = Modifier.popupEntrance(),
                onDismissRequest = { showRoutineTypeChoiceDialog = false },
                title = {
                    Text(
                        text = "TIPO DE ROTINA",
                        fontWeight = FontWeight.Bold,
                        fontFamily = BlockyFontFamily,
                        fontSize = 14.sp
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Escolha o tipo de rotina de bloqueio programado que deseja criar:",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Option 1: App Specific
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clickable {
                                    showRoutineTypeChoiceDialog = false
                                    showAppPickerToCreateRoutine = true
                                }
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "1. Rotina de Apps (Bloqueio de Apps Específicos)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    fontFamily = BlockyFontFamily,
                                    color = accentColor
                                )
                                Text(
                                    text = "Bloqueia aplicativos específicos selecionados (ex: YouTube, Instagram) em horários programados.",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Option 2: Absolute / Device-Wide
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .clickable {
                                    showRoutineTypeChoiceDialog = false
                                    targetAppsForNewRoutine.clear()
                                    showCreateRoutineDialog = true
                                }
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "2. Rotina Absoluta (Bloqueio Total do Celular)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    fontFamily = BlockyFontFamily,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Bloqueia o celular de forma absoluta durante o horário programado (exceto exceções de emergência).",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = { showRoutineTypeChoiceDialog = false }) {
                        Text("Cancelar", color = Color.Gray)
                    }
                }
            )
        }

        // App Picker Dialog (Ensures NO GAMES allowed as exceptions!)
        if (showAppPickerForDirect) {
            AppExceptionPickerDialog(
                installedApps = installedApps,
                accentColor = accentColor,
                onDismiss = { showAppPickerForDirect = false },
                onSelectApp = { selectedPkg ->
                    if (!directAllowedApps.contains(selectedPkg)) {
                        if (directAllowedApps.size < 3) {
                            directAllowedApps.add(selectedPkg)
                            FocusTimeManager.setEmergencyAllowedPackages(context, directAllowedApps.toList())
                            Toast.makeText(context, "App liberado salvo com sucesso!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Limite máximo de 3 apps liberados atingido!", Toast.LENGTH_SHORT).show()
                        }
                    }
                    showAppPickerForDirect = false
                }
            )
        }

        savingAllowedGroup?.let { index ->
            var groupName by remember(index) { mutableStateOf(allowedGroups[index].name) }
            AlertDialog(
                modifier = Modifier.popupEntrance(),
                onDismissRequest = { savingAllowedGroup = null },
                title = { Text("Salvar seleção de apps") },
                text = {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it.take(40) },
                        label = { Text("Nome do grupo") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        FocusTimeManager.saveAllowedAppGroup(context, index, groupName, directAllowedApps.toList())
                        allowedGroups.clear()
                        allowedGroups.addAll(FocusTimeManager.getAllowedAppGroups(context))
                        savingAllowedGroup = null
                    }) { Text("Salvar") }
                },
                dismissButton = {
                    TextButton(onClick = { savingAllowedGroup = null }) { Text("Cancelar") }
                }
            )
        }

        // Create Routine Dialog
        if (showCreateRoutineDialog) {
            CreateRoutineDialog(
                installedApps = installedApps,
                accentColor = accentColor,
                targetPackages = targetAppsForNewRoutine.map { it.first },
                targetAppNames = targetAppsForNewRoutine.map { it.second },
                onDismiss = {
                    showCreateRoutineDialog = false
                    targetAppsForNewRoutine.clear()
                },
                onSave = { newRoutine ->
                    FocusTimeManager.saveRoutine(context, newRoutine)
                    routines.add(newRoutine)
                    newRoutine.resolvedTargetPackages.forEach { pkg ->
                        if (!expandedAppPackages.contains(pkg)) {
                            expandedAppPackages.add(pkg)
                        }
                    }
                    showCreateRoutineDialog = false
                    targetAppsForNewRoutine.clear()
                    Toast.makeText(context, "Rotina programada com sucesso!", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Confirmation dialog before engaging unbreakable phone lock
        if (showConfirmStartDialog) {
            AlertDialog(modifier = Modifier.popupEntrance(),
                onDismissRequest = { showConfirmStartDialog = false },
                title = {
                    Text(
                        text = "CONFIRMAR FOCO",
                        fontWeight = FontWeight.Bold,
                        fontFamily = BlockyFontFamily,
                        fontSize = 14.sp
                    )
                },
                text = {
                    Text(
                        text = "A sessão de foco durará ${formatMinutesToReadable(durationMinutes)}. Apps fora da lista de exceções ficam bloqueados até a sessão terminar. Permanecem acessíveis os ${directAllowedApps.size} apps escolhidos, o telefone e os apps financeiros conhecidos.\n\nDeseja ativar agora?",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showConfirmStartDialog = false
                            FocusTimeManager.startFocusSession(
                                context = context,
                                durationMinutes = durationMinutes,
                                allowedPackages = directAllowedApps.toList()
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (LocalIsDarkTheme.current) MaterialTheme.colorScheme.surfaceVariant else Color.Black)
                    ) {
                        Text("Sim, Bloquear", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                dismissButton = {
                    TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = { showConfirmStartDialog = false }) {
                        Text("Cancelar", color = Color.Gray)
                    }
                }
            )
        }

        // Custom Duration Dialog (Permite colocar o tempo livremente com o relógio Nothing CMF)
        if (showCustomDurationDialog) {
            val initialH = (durationMinutes / 60).coerceIn(0, 24)
            val initialM = (durationMinutes % 60).coerceIn(0, 59)

            CmfTimePickerDialog(
                initialHour = initialH,
                initialMinute = initialM,
                title = "DEFINIR TEMPO DE BLOQUEIO",
                isDuration = true,
                accentColor = accentColor,
                onConfirm = { h, m ->
                    val total = (h * 60 + m).coerceIn(1, 1440)
                    durationMinutes = total
                    showCustomDurationDialog = false
                },
                onDismiss = { showCustomDurationDialog = false }
            )
        }

        // Save Preset Dialog (Permite criar presets com nome personalizado)
        if (showSavePresetDialog) {
            var presetName by remember {
                mutableStateOf(
                    if (durationMinutes >= 60 && durationMinutes % 60 == 0) "${durationMinutes / 60}h" else "${durationMinutes}m"
                )
            }

            AlertDialog(modifier = Modifier.popupEntrance(),
                onDismissRequest = { showSavePresetDialog = false },
                title = {
                    Text(
                        text = "CRIAR PRESET",
                        fontWeight = FontWeight.Bold,
                        fontFamily = BlockyFontFamily,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Deseja salvar a duração atual (${formatMinutesToReadable(durationMinutes)}) como um preset de acesso rápido?",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = presetName,
                            onValueChange = { if (it.length <= 12) presetName = it },
                            label = { Text("Etiqueta do Preset (ex: 45m, 1h30, Estudo)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = cmfTextFieldColors(accentColor = accentColor)
                        )

                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val finalLabel = presetName.trim().ifEmpty {
                                if (durationMinutes >= 60 && durationMinutes % 60 == 0) "${durationMinutes / 60}h" else "${durationMinutes}m"
                            }
                            FocusTimeManager.savePreset(context, finalLabel, durationMinutes)
                            presetsList.clear()
                            presetsList.addAll(FocusTimeManager.getPresets(context))
                            showSavePresetDialog = false
                            Toast.makeText(context, "Preset '$finalLabel' salvo com sucesso!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Salvar Preset", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                dismissButton = {
                    TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = { showSavePresetDialog = false }) {
                        Text("Cancelar", color = Color.Gray)
                    }
                }
            )
        }

        // App Picker Dialog for Routine Emergency Apps (prohibiting games)
        showAppPickerForRoutineId?.let { rId ->
            val targetRoutine = routines.firstOrNull { it.id == rId }
            if (targetRoutine != null) {
                AppExceptionPickerDialog(
                    installedApps = installedApps,
                    accentColor = accentColor,
                    onDismiss = { showAppPickerForRoutineId = null },
                    onSelectApp = { selectedPkg ->
                        if (!targetRoutine.allowedPackages.contains(selectedPkg)) {
                            if (targetRoutine.allowedPackages.size < 3) {
                                val updated = targetRoutine.copy(allowedPackages = (targetRoutine.allowedPackages + selectedPkg).take(3))
                                FocusTimeManager.saveRoutine(context, updated)
                                val idx = routines.indexOfFirst { it.id == rId }
                                if (idx >= 0) routines[idx] = updated
                                Toast.makeText(context, "App liberado salvo na rotina!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Limite máximo de 3 apps liberados atingido!", Toast.LENGTH_SHORT).show()
                            }
                        }
                        showAppPickerForRoutineId = null
                    }
                )
            } else {
                showAppPickerForRoutineId = null
            }
        }

        // Time Adjustment Dialog for Routines
        timeAdjustDialogState?.let { (routine, isStart, title) ->
            RoutineTimePickerDialog(
                title = title,
                initialHour = if (isStart) routine.startHour else routine.endHour,
                initialMinute = if (isStart) routine.startMinute else routine.endMinute,
                accentColor = accentColor,
                onDismiss = { timeAdjustDialogState = null },
                onConfirm = { h, m ->
                    val updated = if (isStart) {
                        routine.copy(startHour = h, startMinute = m)
                    } else {
                        routine.copy(endHour = h, endMinute = m)
                    }
                    FocusTimeManager.saveRoutine(context, updated)
                    val idx = routines.indexOfFirst { it.id == routine.id }
                    if (idx >= 0) routines[idx] = updated
                    timeAdjustDialogState = null
                }
            )
        }
    }
}

@Composable
fun AppRoutineDetailCard(
    routine: FocusRoutine,
    accentColor: Color,
    onToggleEnabled: (Boolean) -> Unit,
    onEditTime: (Boolean) -> Unit,
    onToggleDay: (Int) -> Unit,
    onDelete: () -> Unit
) {
    val durationText = formatRoutineDuration(routine.startHour, routine.startMinute, routine.endHour, routine.endMinute)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = routine.name.ifBlank { "Rotina de Bloqueio" },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = BlockyFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = durationText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = BlockyFontFamily,
                            color = accentColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${routine.formatTimeRange()} • ${routine.formatDays()}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = BlockyFontFamily
                )
            }

            Switch(
                checked = routine.isEnabled,
                onCheckedChange = onToggleEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                    .clickable { onEditTime(true) }
                    .padding(vertical = 8.dp, horizontal = 10.dp)
            ) {
                Column {
                    Text(text = "INÍCIO", fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    Text(
                        text = String.format("%02d:%02d", routine.startHour, routine.startMinute),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = BlockyFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                    .clickable { onEditTime(false) }
                    .padding(vertical = 8.dp, horizontal = 10.dp)
            ) {
                Column {
                    Text(text = "TÉRMINO", fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    Text(
                        text = String.format("%02d:%02d", routine.endHour, routine.endMinute),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = BlockyFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        RoutineTimelineRuler(
            startHour = routine.startHour,
            startMinute = routine.startMinute,
            endHour = routine.endHour,
            endMinute = routine.endMinute,
            accentColor = accentColor
        )

        Spacer(modifier = Modifier.height(10.dp))

        RoutineWeekdayElevator(
            selectedDays = routine.daysOfWeek,
            accentColor = accentColor,
            onToggleDay = onToggleDay
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Excluir rotina",
                    tint = Color(0xFFE53935),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Excluir",
                    color = Color(0xFFE53935),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun RoutineWeekdayElevator(
    selectedDays: List<Int>,
    accentColor: Color,
    onToggleDay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val dayDefs = listOf(
        Triple(1, "M", "SEG"),
        Triple(2, "T", "TER"),
        Triple(3, "W", "QUA"),
        Triple(4, "T", "QUI"),
        Triple(5, "F", "SEX"),
        Triple(6, "S", "SÁB"),
        Triple(7, "S", "DOM")
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        dayDefs.forEach { (dayNumber, letter, label) ->
            val isActive = selectedDays.contains(dayNumber)

            // Up when active (0.dp), down when inactive (44.dp)
            val animatedOffset by animateDpAsState(
                targetValue = if (isActive) 0.dp else 44.dp,
                animationSpec = tween(durationMillis = 280),
                label = "day_offset_$dayNumber"
            )

            val animatedColor by animateColorAsState(
                targetValue = if (isActive) accentColor else Color(0xFF68686E),
                animationSpec = tween(durationMillis = 250),
                label = "day_color_$dayNumber"
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                    .clickable { onToggleDay(dayNumber) }
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Day letter header
                Text(
                    text = letter,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = BlockyFontFamily,
                    color = if (isActive) accentColor else Color.Gray
                )

                Spacer(modifier = Modifier.height(6.dp))

                // The Vertical Track (Capsule)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(3.dp)
                ) {
                    // Sliding Rectangle Block:
                    // Retângulos para cima = dias ativados (cor vibrante laranja/accent)
                    // Retângulos para baixo = dias que não entram na rotina (cor cinza chumbo escuro)
                    Box(
                        modifier = Modifier
                            .offset(y = animatedOffset)
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(animatedColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height(2.dp)
                                    .background(Color.White.copy(alpha = if (isActive) 0.85f else 0.4f), RoundedCornerShape(1.dp))
                            )
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height(2.dp)
                                    .background(Color.White.copy(alpha = if (isActive) 0.85f else 0.4f), RoundedCornerShape(1.dp))
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = label,
                    fontSize = 8.sp,
                    fontFamily = BlockyFontFamily,
                    color = if (isActive) MaterialTheme.colorScheme.onSurface else Color.Gray,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun RoutineTimelineRuler(
    startHour: Int,
    startMinute: Int,
    endHour: Int,
    endMinute: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val tickColor = MaterialTheme.colorScheme.outline
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val totalMinutes = 1440f
                val startM = (startHour * 60 + startMinute).toFloat()
                val endM = (endHour * 60 + endMinute).toFloat()

                // Graduation ticks
                for (h in 0..24 step 2) {
                    val x = (h * 60f / totalMinutes) * size.width
                    val tickHeight = if (h % 6 == 0) size.height * 0.5f else size.height * 0.25f
                    drawLine(
                        color = tickColor,
                        start = Offset(x, size.height - tickHeight),
                        end = Offset(x, size.height),
                        strokeWidth = 1.5f
                    )
                }

                val yBar = size.height * 0.2f
                val barHeight = size.height * 0.45f

                if (startM <= endM) {
                    val x1 = (startM / totalMinutes) * size.width
                    val x2 = (endM / totalMinutes) * size.width
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(x1, yBar),
                        size = Size((x2 - x1).coerceAtLeast(4f), barHeight),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                } else {
                    val x1 = (startM / totalMinutes) * size.width
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(x1, yBar),
                        size = Size(size.width - x1, barHeight),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    val x2 = (endM / totalMinutes) * size.width
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(0f, yBar),
                        size = Size(x2, barHeight),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("00h", fontSize = 8.sp, fontFamily = BlockyFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("06h", fontSize = 8.sp, fontFamily = BlockyFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("12h", fontSize = 8.sp, fontFamily = BlockyFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("18h", fontSize = 8.sp, fontFamily = BlockyFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("24h", fontSize = 8.sp, fontFamily = BlockyFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun formatRoutineDuration(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int): String {
    val startTotal = startHour * 60 + startMinute
    val endTotal = endHour * 60 + endMinute
    val diffMinutes = if (endTotal >= startTotal) {
        endTotal - startTotal
    } else {
        (1440 - startTotal) + endTotal
    }
    val h = diffMinutes / 60
    val m = diffMinutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}

@Composable
fun RoutineTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    CmfTimePickerDialog(
        initialHour = initialHour,
        initialMinute = initialMinute,
        title = title,
        accentColor = accentColor,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}


@Composable
fun AppExceptionPickerDialog(
    installedApps: List<SelectableApp>,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSelectApp: (String) -> Unit,
    forBlocking: Boolean = false,
    initiallySelected: List<String> = emptyList(),
    onConfirmMultiple: ((List<String>) -> Unit)? = null
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    val multiSelected = remember { mutableStateListOf<String>().apply { addAll(initiallySelected) } }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (forBlocking) "SELECIONAR APPS PARA BLOQUEIO" else "SELECIONAR APP DE EXCEÇÃO",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = BlockyFontFamily,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (forBlocking) "Escolha os apps da rotina. Telefone e apps financeiros conhecidos permanecem liberados." else "Jogos não podem ser selecionados. O Telefone já possui botão fixo na tela de bloqueio.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = BlockyFontFamily
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Useful suggestions chips
                val usefulSuggestions = listOf(
                    "com.whatsapp" to "WhatsApp",
                    "com.whatsapp.w4b" to "WA Business",
                    "com.google.android.apps.maps" to "Mapas",
                    "com.google.android.apps.messaging" to "Mensagens"
                )
                val availableUseful = usefulSuggestions.filter { (pkg, _) ->
                    installedApps.any { it.packageName == pkg }
                }
                if (!forBlocking && availableUseful.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "💡 Recomendados:",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = BlockyFontFamily,
                            color = accentColor
                        )
                        availableUseful.forEach { (pkg, name) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                    .clickable { onSelectApp(pkg) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "+ $name",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar aplicativo...", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                val filtered = remember(installedApps, searchQuery, forBlocking) {
                    installedApps.filter {
                        !PhoneAppHelper.isPhoneDialerApp(context, it.packageName, it.appName) &&
                        !AppFilterHelper.isLockInSelfApp(context, it.packageName, it.appName) &&
                        (!forBlocking || !com.example.service.BankingSecurityHelper.isBankingOrFinancialApp(it.packageName)) &&
                        (searchQuery.isBlank() || it.appName.contains(searchQuery, ignoreCase = true) || it.packageName.contains(searchQuery, ignoreCase = true))
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered) { app ->
                        val excludedGame = app.isGame && !forBlocking
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                                .background(if (excludedGame) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    if (excludedGame) {
                                        Toast.makeText(
                                            context,
                                            "Jogos não podem ser colocados como exceção!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else if (forBlocking) {
                                        if (multiSelected.contains(app.packageName)) multiSelected.remove(app.packageName)
                                        else multiSelected.add(app.packageName)
                                    } else {
                                        onSelectApp(app.packageName)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconImage(
                                    packageName = app.packageName,
                                    fallbackLetter = app.appName.firstOrNull()?.uppercase() ?: "A",
                                    sizeDp = 30.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = app.appName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (excludedGame) Color.Gray else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (excludedGame) "CATEGORIA: JOGO (BLOQUEADO)" else app.packageName,
                                        fontSize = 9.sp,
                                        fontFamily = BlockyFontFamily,
                                        color = if (excludedGame) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (forBlocking && multiSelected.contains(app.packageName) && !excludedGame) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (excludedGame) {
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "PROIBIDO",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Red,
                                        fontFamily = BlockyFontFamily
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (forBlocking) {
                    Button(
                        onClick = { onConfirmMultiple?.invoke(multiSelected.toList()) },
                        enabled = multiSelected.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("multi_app_picker_confirm"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius)
                    ) {
                        Text(
                            "CONTINUAR COM ${multiSelected.size} APP(S)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius)
                ) {
                    Text(if (forBlocking) "Cancelar" else "Fechar", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun CreateRoutineDialog(
    installedApps: List<SelectableApp>,
    accentColor: Color,
    targetPackages: List<String> = emptyList(),
    targetAppNames: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (FocusRoutine) -> Unit
) {
    val context = LocalContext.current
    val defaultName = when {
        targetAppNames.size > 1 -> "Bloqueio de ${targetAppNames.size} apps"
        targetAppNames.size == 1 -> "Bloqueio ${targetAppNames.first()}"
        else -> "Foco Noturno"
    }
    var name by remember(targetAppNames) { mutableStateOf(defaultName) }
    var startHour by remember { mutableIntStateOf(21) }
    var startMinute by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(5) }
    var endMinute by remember { mutableIntStateOf(30) }
    var isPickingStartTime by remember { mutableStateOf(false) }
    var isPickingEndTime by remember { mutableStateOf(false) }
    val selectedDays = remember { mutableStateListOf(1, 2, 3, 4, 5) }
    val selectedAllowed = remember { mutableStateListOf("com.google.android.dialer") }
    var showAppPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        val scrollState = rememberScrollState()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = when {
                    targetAppNames.size > 1 -> "ROTINA PARA ${targetAppNames.size} APPS"
                    targetAppNames.size == 1 -> "ROTINA PARA ${targetAppNames.first().uppercase()}"
                    else -> "NOVA ROTINA DE BLOQUEIO"
                },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = BlockyFontFamily,
                    color = MaterialTheme.colorScheme.onSurface
                )

if (targetPackages.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Apps bloqueados por esta rotina:",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = BlockyFontFamily
                    )
                    targetAppNames.forEach { appName ->
                        Text(
                            text = "• $appName",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            fontFamily = BlockyFontFamily
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (targetPackages.size > 1) {
                            "Todos estes aplicativos serão bloqueados automaticamente nos horários programados."
                        } else {
                            "Este aplicativo será bloqueado automaticamente nos horários programados."
                        },
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = BlockyFontFamily
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome da Rotina") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = cmfTextFieldColors(accentColor = accentColor)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Start Time Picker with Clock Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Início do Bloqueio:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable { isPickingStartTime = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Abrir Relógio",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = String.format("%02d:%02d", startHour, startMinute),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = BlockyFontFamily,
                            color = accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // End Time Picker with Clock Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Término do Bloqueio:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable { isPickingEndTime = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Abrir Relógio",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = String.format("%02d:%02d", endHour, endMinute),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = BlockyFontFamily,
                            color = accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))


                // Day Selection Elevator (Matching reference style)
                Text(
                    text = "DIAS DE BLOQUEIO (RETÂNGULOS PARA CIMA):",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = BlockyFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(6.dp))

                RoutineWeekdayElevator(
                    selectedDays = selectedDays,
                    accentColor = accentColor,
                    onToggleDay = { dayNum ->
                        if (selectedDays.contains(dayNum)) {
                            if (selectedDays.size > 1) selectedDays.remove(dayNum)
                        } else {
                            selectedDays.add(dayNum)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Allowed apps row (Max 3) - Only relevant for Device-Wide routine (Foto 1 & Requisito 1)
                if (targetPackages.isEmpty()) {
                    Text(
                        text = "Apps permitidos durante esta rotina (máx 3):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectedAllowed.forEach { pkg ->
                            val nameLabel = installedApps.firstOrNull { it.packageName == pkg }?.appName ?: pkg.split(".").lastOrNull() ?: pkg
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = nameLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "x",
                                        fontSize = 11.sp,
                                        color = Color.Red,
                                        modifier = Modifier.clickable { selectedAllowed.remove(pkg) }
                                    )
                                }
                            }
                        }

                        if (selectedAllowed.size < 3) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable { showAppPicker = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("+ Adicionar (${selectedAllowed.size}/3)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Text("Cancelar")
                    }

                    Button(
                        onClick = {
                            val routine = FocusRoutine(
                                name = if (name.isBlank()) defaultName else name,
                                startHour = startHour,
                                startMinute = startMinute,
                                endHour = endHour,
                                endMinute = endMinute,
                                daysOfWeek = selectedDays.sorted(),
                                allowedPackages = selectedAllowed.take(3),
                                targetPackages = targetPackages,
                                targetAppNames = targetAppNames
                            )
                            onSave(routine)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
                    ) {
                        Text("Salvar")
                    }
                }
            }
        }

        if (showAppPicker) {
            AppExceptionPickerDialog(
                installedApps = installedApps,
                accentColor = accentColor,
                onDismiss = { showAppPicker = false },
                onSelectApp = { pkg ->
                    if (!selectedAllowed.contains(pkg)) {
                        if (selectedAllowed.size < 3) {
                            selectedAllowed.add(pkg)
                        } else {
                            Toast.makeText(context, "Limite máximo de 3 apps liberados atingido!", Toast.LENGTH_SHORT).show()
                        }
                    }
                    showAppPicker = false
                }
            )
        }

        if (isPickingStartTime) {
            CmfTimePickerDialog(
                initialHour = startHour,
                initialMinute = startMinute,
                title = "Início do Bloqueio",
                accentColor = accentColor,
                onConfirm = { h, m ->
                    startHour = h
                    startMinute = m
                    isPickingStartTime = false
                },
                onDismiss = { isPickingStartTime = false }
            )
        }

        if (isPickingEndTime) {
            CmfTimePickerDialog(
                initialHour = endHour,
                initialMinute = endMinute,
                title = "Término do Bloqueio",
                accentColor = accentColor,
                onConfirm = { h, m ->
                    endHour = h
                    endMinute = m
                    isPickingEndTime = false
                },
                onDismiss = { isPickingEndTime = false }
            )
        }
    }
}


private fun formatMinutesToReadable(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0 && m > 0) {
        "${h}h ${m}m"
    } else if (h > 0) {
        "${h}h"
    } else {
        "${m}m"
    }
}
