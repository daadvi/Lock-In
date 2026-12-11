package com.example.ui.screens

import com.example.ui.components.popupEntrance

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import com.example.service.CloudSyncManager
import com.example.service.LockInVpnManager
import com.example.ui.components.AccountSyncDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.ui.components.cmfTextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.MotionDialog as Dialog
import com.example.data.local.AppGroupEntity
import com.example.data.local.RestrictedAppEntity
import com.example.data.local.RestrictedWebsiteEntity
import com.example.service.StreakManager
import com.example.ui.components.AppConfigDialog
import com.example.ui.components.AppIconImage
import com.example.ui.components.AppWidgetCard
import com.example.ui.components.LockInBranding
import com.example.ui.components.NothingCard
import com.example.service.PlayStoreBlacklistManager
import com.example.ui.components.PlayStoreBlacklistDialog
import com.example.ui.theme.BlockyFontFamily
import com.example.ui.theme.CmfBorder
import com.example.ui.theme.CmfDark
import com.example.ui.theme.CmfLightGray
import com.example.ui.theme.CmfMutedText
import com.example.ui.theme.CmfWhite
import com.example.ui.theme.LocalCustomTextColor
import com.example.ui.theme.LocalIsDarkTheme

@Composable
fun DashboardScreen(
    userName: String,
    screenTimeLimitMinutes: Int = 23,
    screenTimeRemainingSeconds: Long = 23 * 60L,
    screenTimeResetHours: Int = 24,
    isScreenTimeLockout: Boolean = false,
    limitedApps: List<RestrictedAppEntity>,
    websites: List<RestrictedWebsiteEntity>,
    resetIntervalHours: Int = 24,
    floatingIslandSize: String = "MEDIUM",
    floatingIslandOpacity: Float = 0.95f,
    onNavigateToApps: () -> Unit,
    onNavigateToLimits: () -> Unit,
    onNavigateToWebsites: () -> Unit,
    onNavigateToStyling: () -> Unit,
    onNavigateToResetSettings: () -> Unit,
    onNavigateToTrustUnlock: ((packageName: String?, appName: String?) -> Unit)? = null,
    onNavigateToPermissions: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToFocusTime: () -> Unit,
    onNavigateToAppRoutine: ((packageName: String, appName: String) -> Unit)? = null,
    onUpdateAppEntity: (RestrictedAppEntity) -> Unit,
    onUpdateScreenTimeLimit: (Int) -> Unit = {},
    onUpdateResetIntervalHours: (Int) -> Unit = {},
    onResetScreenTimeNow: () -> Unit = {},
    // Compatibility parameters for legacy calls
    isSharedMode: Boolean = false,
    sharedRemainingSeconds: Long = 0L,
    sharedLimitMinutes: Int = 20,
    appGroups: List<AppGroupEntity> = emptyList(),
    onSaveAppGroup: (AppGroupEntity) -> Unit = {},
    onDeleteAppGroup: (String) -> Unit = {},
    onToggleSharedMode: ((Boolean) -> Unit)? = null,
    onUpdateSharedMinutes: ((Int) -> Unit)? = null
) {
    val accentColor = LocalCustomTextColor.current
    val context = LocalContext.current

    val remainingMinutes = screenTimeRemainingSeconds / 60
    val remainingSeconds = screenTimeRemainingSeconds % 60
    val formattedClock = String.format("%02d:%02d", remainingMinutes, remainingSeconds)

    val activeSelectedApps = remember(limitedApps) {
        limitedApps.filter {
            it.isLimited &&
            !com.example.util.AppFilterHelper.isLockInSelfApp(context, it.packageName, it.appName)
        }
    }
    val activeCount = activeSelectedApps.size

    val isDark = LocalIsDarkTheme.current
    var selectedAppForConfig by remember { mutableStateOf<RestrictedAppEntity?>(null) }
    var blockedAppForUnlock by remember { mutableStateOf<RestrictedAppEntity?>(null) }
    var inProgressAppNotice by remember { mutableStateOf<RestrictedAppEntity?>(null) }
    var showAdjustScreenTimeDialog by remember { mutableStateOf(false) }
    var showAccountSyncDialog by remember { mutableStateOf(false) }
    var showPlayStoreBlacklistDialog by remember { mutableStateOf(false) }

    val blacklistedAppsList by PlayStoreBlacklistManager.blacklistedApps.collectAsStateWithLifecycle()
    val isBlacklistActive by PlayStoreBlacklistManager.isBlacklistEnabled.collectAsStateWithLifecycle()

    val currentAccount by CloudSyncManager.currentAccount.collectAsStateWithLifecycle()

    val streakJustIncreased by StreakManager.streakJustIncreased.collectAsStateWithLifecycle()
    val currentStreak = remember(context, streakJustIncreased) { StreakManager.getStreak(context) }

    val resetIntervalLabel = if (screenTimeResetHours == 24) "1 dia (24h)" else "${screenTimeResetHours} horas"

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(modifier = Modifier.height(10.dp)) }

                // Streak Celebration Card
                if (streakJustIncreased) {
                    item {
                        NothingCard(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            borderColor = accentColor
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(text = "🔥", fontSize = 22.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "SEQUÊNCIA SUBIU! +1 DIA",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = com.example.ui.theme.BlockyFontFamily,
                                            color = accentColor
                                        )
                                    }

                                    IconButton(
                                        onClick = { StreakManager.dismissStreakCelebration() },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Fechar",
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Parabéns! Você respeitou o limite do seu aparelho ontem! Sua sequência atual é de $currentStreak dias consecutivos.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 15.sp
                                )

                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { StreakManager.dismissStreakCelebration() },
                                    modifier = Modifier.fillMaxWidth().height(36.dp),
                                    shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Text(
                                        text = "CONTINUAR FOCADO",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val stacked = maxWidth < 340.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
                        val actions: @Composable () -> Unit = {
                            Row {
                                IconButton(onClick = onNavigateToStatistics, modifier = Modifier.testTag("dashboard_statistics_button")) {
                                    Icon(com.example.ui.components.LockInIcons.Usage, "Estatísticas", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = onNavigateToPermissions) {
                                    Icon(com.example.ui.components.LockInIcons.Permissions, "Central de permissões", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { showAccountSyncDialog = true }, modifier = Modifier.testTag("dashboard_cloud_button")) {
                                    Icon(com.example.ui.components.LockInIcons.Account, "Conta e backup", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { showPlayStoreBlacklistDialog = true }, modifier = Modifier.testTag("dashboard_installation_blocker_button")) {
                                    Icon(com.example.ui.components.LockInIcons.Block, "Bloqueio de instalação", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        if (stacked) {
                            Column {
                                LockInBranding(iconSize = 30.dp, textSize = 22.sp,
                                    textColor = MaterialTheme.colorScheme.onBackground, iconTint = MaterialTheme.colorScheme.primary)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { actions() }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                LockInBranding(iconSize = 30.dp, textSize = 22.sp,
                                    textColor = MaterialTheme.colorScheme.onBackground, iconTint = MaterialTheme.colorScheme.primary)
                                actions()
                            }
                        }
                    }
                }

                // HERO CARD: TEMPO ABSOLUTO DE TELA DO TELEFONE
                item {
                    val hasLimit = screenTimeLimitMinutes > 0
                    val progress = if (hasLimit) {
                        (screenTimeRemainingSeconds.toFloat() / (screenTimeLimitMinutes * 60f)).coerceIn(0f, 1f)
                    } else 0f
                    NothingCard(
                        modifier = Modifier.testTag("dashboard_time_card"),
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        borderColor = accentColor.copy(alpha = .22f),
                        contentPadding = 20.dp
                    ) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Tempo restante", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            com.example.ui.components.TimeBalanceDisplay(
                                remainingSeconds = if (isScreenTimeLockout) 0 else screenTimeRemainingSeconds,
                                hasLimit = hasLimit,
                                color = if (isScreenTimeLockout) MaterialTheme.colorScheme.error else
                                    com.example.ui.theme.readableAccent(MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.primaryContainer, minContrast = 3f),
                                onSetLimit = { showAdjustScreenTimeDialog = true }
                            )
                            if (hasLimit) {
                                Text(
                                    if (isScreenTimeLockout) "Tempo esgotado. Renova após $resetIntervalLabel."
                                    else "de " + (if (screenTimeLimitMinutes >= 60) {
                                        "${screenTimeLimitMinutes / 60}h" + (if (screenTimeLimitMinutes % 60 > 0) " ${screenTimeLimitMinutes % 60}m" else "")
                                    } else "$screenTimeLimitMinutes min") + " definidas",
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                com.example.ui.components.TimeProgressDots(if (isScreenTimeLockout) 0f else progress,
                                    com.example.ui.theme.LocalIndicatorColor.current,
                                    Modifier.widthIn(max = 280.dp))
                                TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = { showAdjustScreenTimeDialog = true },
                                    modifier = Modifier.testTag("dashboard_adjust_limit")) { Text("Ajustar limite") }
                            }
                        }
                    }
                }

                item {
                    val exceeded = StreakManager.isTodayViolated(context) || isScreenTimeLockout
                    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NothingCard(modifier = Modifier.weight(1f).fillMaxHeight().testTag("dashboard_focus_card"),
                            contentPadding = 14.dp, onClick = onNavigateToFocusTime) {
                            Column(Modifier.heightIn(min = 102.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Icon(com.example.ui.components.LockInIcons.Focus, null, tint = accentColor, modifier = Modifier.size(18.dp))
                                    Text("Foco", style = MaterialTheme.typography.labelMedium)
                                }
                                Text("Sessão e rotinas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Iniciar sessão", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accentColor)
                                    Icon(com.example.ui.components.LockInIcons.Play, null, tint = accentColor, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        NothingCard(modifier = Modifier.weight(1f).fillMaxHeight().testTag("dashboard_adherence_card"),
                            contentPadding = 14.dp, onClick = onNavigateToStatistics) {
                            Column(Modifier.heightIn(min = 102.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Icon(if (exceeded) com.example.ui.components.LockInIcons.Block else com.example.ui.components.LockInIcons.Check,
                                        null, tint = if (exceeded) MaterialTheme.colorScheme.error else accentColor, modifier = Modifier.size(18.dp))
                                    Text("Limite respeitado", style = MaterialTheme.typography.labelMedium)
                                }
                                Text(if (exceeded) "0%" else "100%", style = MaterialTheme.typography.headlineMedium,
                                    fontSize = 29.sp, fontWeight = FontWeight.Bold)
                                Text(when {
                                    exceeded -> "Limite excedido"
                                    currentStreak > 0 -> "$currentStreak ${if (currentStreak == 1) "dia seguido" else "dias seguidos"}"
                                    else -> "Nenhum limite violado"
                                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Apps Widgets Carousel
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Apps monitorados $activeCount",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            androidx.compose.material3.TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = onNavigateToApps) { Text("Gerenciar") }
                        }
                        Spacer(Modifier.height(8.dp))

                        if (activeSelectedApps.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                    .clickable { onNavigateToApps() }
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Nenhum aplicativo monitorado ainda.",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Escolher aplicativos",
                                        fontSize = 11.sp,
                                        color = accentColor,
                                        fontFamily = com.example.ui.theme.BlockyFontFamily
                                    )
                                }
                            }
                        } else {
                            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val appCardWidth = if (maxWidth / androidx.compose.ui.platform.LocalDensity.current.fontScale < 270.dp) maxWidth else (maxWidth - 12.dp) / 2
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(activeSelectedApps, key = { it.packageName }) { app ->
                                    AppWidgetCard(
                                        app = app,
                                        accentColor = accentColor,
                                        onClick = {
                                            if (app.isLimitDepleted) {
                                                blockedAppForUnlock = app
                                            } else if (app.isLimitEditingLocked) {
                                                inProgressAppNotice = app
                                            } else {
                                                selectedAppForConfig = app
                                            }
                                        },
                                        modifier = Modifier.width(appCardWidth)
                                    )
                                }
                            }
                            }
                        }
                    }
                }


                // CARD DE DESTAQUE: BLOQUEIO DE INSTALAÇÃO (PLAY STORE BLACKLIST)
                item {
                    val count = blacklistedAppsList.size
                    NothingCard(modifier = Modifier.testTag("dashboard_manage_installation_block_button"),
                        contentPadding = 14.dp, onClick = { showPlayStoreBlacklistDialog = true }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(com.example.ui.components.LockInIcons.Block, null, tint = accentColor, modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Bloqueio de instalação", style = MaterialTheme.typography.labelMedium)
                                Text(if (count == 0) "Nenhum app proibido" else "$count ${if (count == 1) "app bloqueado" else "apps bloqueados"}",
                                    style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(if (isBlacklistActive) "Ativo" else "Desativado",
                                style = MaterialTheme.typography.labelSmall, color = accentColor)
                        }
                    }
                }

                // QUICK ACTIONS (BENTO GRID 2x2)
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Focus Time
                            BentoSmallTile(
                                modifier = Modifier.weight(1f),
                                label = "Limites",
                                value = "Tempo de tela",
                                subValue = "Configurar limites",
                                icon = Icons.Default.HourglassBottom,
                                onClick = onNavigateToLimits
                            )

                            // Apps
                            BentoSmallTile(
                                modifier = Modifier.weight(1f),
                                label = "Aparência",
                                value = "Ilha e cores",
                                subValue = "Personalizar",
                                icon = Icons.Default.Apps,
                                onClick = onNavigateToStyling
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Websites
                            val isVpnRunning by LockInVpnManager.isVpnRunning.collectAsStateWithLifecycle()
                            BentoSmallTile(
                                modifier = Modifier.weight(1f),
                                label = "Sites",
                                value = "${websites.size} SITES",
                                subValue = if (isVpnRunning) "Escudo DNS Ativo" else "Restrições de navegador",
                                icon = Icons.Default.Link,
                                onClick = onNavigateToWebsites
                            )

                            // Settings & Reset
                            BentoSmallTile(
                                modifier = Modifier.weight(1f),
                                label = "Reset",
                                value = "${screenTimeResetHours}h",
                                subValue = "Intervalo de reinício",
                                icon = Icons.Default.Schedule,
                                onClick = onNavigateToResetSettings
                            )
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "LOCK IN • DIGITAL WELLBEING",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = com.example.ui.theme.BlockyFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Davi Gabriel Vieira Mercês",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = com.example.ui.theme.BlockyFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }

        // App Options Dialog
        selectedAppForConfig?.let { app ->
            AppConfigDialog(
                app = app,
                accentColor = accentColor,
                onDismiss = { selectedAppForConfig = null },
                onSaveApp = { updatedApp ->
                    onUpdateAppEntity(updatedApp)
                },
                onNavigateToAppRoutine = onNavigateToAppRoutine,
                onNavigateToTrustUnlock = { pkg, name ->
                    onNavigateToTrustUnlock?.invoke(pkg, name)
                }
            )
        }

        // Security Unlock Dialog
        blockedAppForUnlock?.let { app ->
            AppSecurityUnlockDialog(
                app = app,
                accentColor = accentColor,
                onDismiss = { blockedAppForUnlock = null },
                onProceedToUnlock = {
                    val toUnlock = app
                    blockedAppForUnlock = null
                    onNavigateToTrustUnlock?.invoke(toUnlock.packageName, toUnlock.appName)
                }
            )
        }

        // In-Progress App Time Modification Barrier Dialog
        inProgressAppNotice?.let { app ->
            AppInProgressBlockedDialog(
                app = app,
                accentColor = accentColor,
                onDismiss = { inProgressAppNotice = null }
            )
        }

        // Dialog: Absolute Screen Time & Reset Time Config
        if (showAdjustScreenTimeDialog) {
            AdjustScreenTimeDialog(
                currentLimitMinutes = screenTimeLimitMinutes,
                currentResetHours = screenTimeResetHours,
                accentColor = accentColor,
                onDismiss = { showAdjustScreenTimeDialog = false },
                onSave = { newMinutes, newResetHours ->
                    onUpdateScreenTimeLimit(newMinutes)
                    onUpdateResetIntervalHours(newResetHours)
                    showAdjustScreenTimeDialog = false
                },
                onResetNow = {
                    onResetScreenTimeNow()
                    showAdjustScreenTimeDialog = false
                }
            )
        }

        if (showAccountSyncDialog) {
            AccountSyncDialog(
                accentColor = accentColor,
                onDismiss = { showAccountSyncDialog = false }
            )
        }

        if (showPlayStoreBlacklistDialog) {
            val userPrefs = remember { com.example.LockInApplication.instance.userPreferences }
            PlayStoreBlacklistDialog(
                accentColor = accentColor,
                trustPassword = userPrefs.getTrustPassword(),
                onDismiss = { showPlayStoreBlacklistDialog = false }
            )
        }
    }
}

@Composable
fun AdjustScreenTimeDialog(
    currentLimitMinutes: Int,
    currentResetHours: Int,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit,
    onResetNow: () -> Unit
) {
    var isEnabled by remember(currentLimitMinutes) { mutableStateOf(currentLimitMinutes > 0) }
    val initialMinutes = if (currentLimitMinutes > 0) currentLimitMinutes else 23
    var tempMinutes by remember(currentLimitMinutes) { mutableIntStateOf(initialMinutes) }
    var tempResetHours by remember(currentResetHours) { mutableIntStateOf(currentResetHours) }
    var minutesInput by remember(currentLimitMinutes) { mutableStateOf(initialMinutes.toString()) }

    val isDark = LocalIsDarkTheme.current
    val dialogBg = if (isDark) Color(0xFF18181B) else CmfWhite
    val cardBg = if (isDark) Color(0xFF27272A) else Color(0xFFF7F7F9)
    val textColor = if (isDark) Color.White else CmfDark
    val pillBg = if (isDark) Color(0xFF3F3F46) else Color(0xFFEBEBF0)
    val pillTextColor = if (isDark) Color.White else CmfDark

    AlertDialog(modifier = Modifier.popupEntrance(),
        onDismissRequest = onDismiss,
        containerColor = dialogBg,
        title = {
            Text(
                text = "TEMPO DE TELA & RESET",
                fontWeight = FontWeight.Bold,
                fontFamily = com.example.ui.theme.BlockyFontFamily,
                fontSize = 14.sp,
                color = textColor
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Section 0: Enable or Disable Absolute Screen Time
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                        .background(if (isEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else cardBg)
                        .border(1.dp, if (isEnabled) accentColor.copy(alpha = 0.4f) else (if (isDark) Color(0xFF3F3F46) else CmfBorder), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ATIVAR TEMPO ABSOLUTO",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = com.example.ui.theme.BlockyFontFamily,
                            color = textColor
                        )
                        Text(
                            text = if (isEnabled) "Limite diário ativo no aparelho." else "Sem limite de tempo absoluto diário.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { isEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!isEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                            .background(cardBg)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Você optou por NÃO colocar tempo absoluto no aparelho. O celular não será bloqueado por tempo geral diário. Você ainda pode colocar limites individuais em apps específicos.",
                            fontSize = 11.sp,
                            color = textColor,
                            lineHeight = 15.sp
                        )
                    }
                } else {
                    // Section 1: Screen Time Limit
                Text(
                    text = "1. TEMPO DE TELA DO CELULAR",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = com.example.ui.theme.BlockyFontFamily,
                    color = accentColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tempo total de tela permitido para usar o telefone no dia inteiro (ex: 23 minutos):",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                            .background(Color(0xFFEBEBF0))
                            .clickable {
                                if (tempMinutes > 5) {
                                    val newM = tempMinutes - 5
                                    tempMinutes = newM
                                    minutesInput = newM.toString()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("-5m", fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = com.example.ui.theme.BlockyFontFamily)
                    }

                    OutlinedTextField(
                        value = minutesInput,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() }
                            minutesInput = filtered
                            val num = filtered.toIntOrNull()
                            if (num != null && num > 0) {
                                tempMinutes = num
                            }
                        },
                        placeholder = { Text("Ex: 23") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = {
                            Text(
                                text = "min",
                                fontFamily = com.example.ui.theme.BlockyFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_screen_time_input"),
                        shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius),
                        colors = cmfTextFieldColors(accentColor = accentColor)
                    )

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                            .background(pillBg)
                            .clickable {
                                val newM = tempMinutes + 5
                                tempMinutes = newM
                                minutesInput = newM.toString()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+5m", fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = com.example.ui.theme.BlockyFontFamily, color = pillTextColor)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Presets for minutes (including 23m example!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(15, 23, 30, 45, 60, 120).forEach { mins ->
                        val isSel = tempMinutes == mins
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSel) MaterialTheme.colorScheme.primary else pillBg)
                                .clickable {
                                    tempMinutes = mins
                                    minutesInput = mins.toString()
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${mins}m",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = com.example.ui.theme.BlockyFontFamily,
                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else pillTextColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section 2: Reset Interval
                Text(
                    text = "2. TEMPO DE RESET (INTERVALO)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = com.example.ui.theme.BlockyFontFamily,
                    color = accentColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Se você usar até o tempo acabar, o telefone bloqueia e só libera após o reset (ex: 2h, padrão 1 dia):",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Reset options chips: 2h, 4h, 6h, 12h, 24h (1 dia)
                val resetChips = listOf(
                    1 to "1h",
                    2 to "2h",
                    4 to "4h",
                    6 to "6h",
                    12 to "12h",
                    24 to "1 dia"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    resetChips.forEach { (hrs, label) ->
                        val isSel = tempResetHours == hrs
                        Box(
                            modifier = Modifier
                                .weight(if (hrs == 24) 1.4f else 1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSel) MaterialTheme.colorScheme.primary else pillBg)
                                .clickable { tempResetHours = hrs }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = com.example.ui.theme.BlockyFontFamily,
                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else pillTextColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Button to reset timer immediately
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                        .background(cardBg)
                        .clickable { onResetNow() }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "REINICIAR SALDO DE TELA AGORA",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = com.example.ui.theme.BlockyFontFamily,
                            color = textColor
                        )
                    }
                }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(if (isEnabled) tempMinutes else 0, tempResetHours) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius)
            ) {
                Text("SALVAR", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, fontFamily = com.example.ui.theme.BlockyFontFamily)
            }
        },
        dismissButton = {
            TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = onDismiss) {
                Text("CANCELAR", color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = com.example.ui.theme.BlockyFontFamily)
            }
        }
    )
}

@Composable
fun AppSecurityUnlockDialog(
    app: RestrictedAppEntity,
    accentColor: Color,
    onDismiss: () -> Unit,
    onProceedToUnlock: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val currentLockLevel by com.example.LockInApplication.instance.userPreferences.lockLevel.collectAsStateWithLifecycle()
    val passwordRepeats = currentLockLevel.passwordRepeatCount
    val maxDailyUnlocks = currentLockLevel.maxDailyUnlocksPerApp
    val isAlreadyUnlockedToday = com.example.service.AppUnlockDailyTracker.isAppUnlockedToday(context, app.packageName)
    val dialogBg = if (isDark) Color(0xFF18181B) else CmfWhite
    val dialogBorder = Color(0xFFEF4444)
    val textColor = if (isDark) Color.White else CmfDark
    val subtextColor = if (isDark) Color(0xFFD1D5DB) else Color(0xFF52525B)

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                .background(dialogBg)
                .border(1.8.dp, dialogBorder, RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFFEF4444).copy(alpha = 0.15f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                        .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isAlreadyUnlockedToday) "LIMITE DIÁRIO ATINGIDO ($maxDailyUnlocks/$maxDailyUnlocks)" else "TEMPO ESGOTADO • BLOQUEIO RÍGIDO",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = com.example.ui.theme.BlockyFontFamily,
                        color = Color(0xFFEF4444)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                AppIconImage(
                    packageName = app.packageName,
                    fallbackLetter = app.appName.firstOrNull()?.uppercase() ?: "A",
                    sizeDp = 54.dp
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = app.appName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )

                Text(
                    text = "00:00 restante hoje",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = com.example.ui.theme.BlockyFontFamily,
                    color = Color(0xFFEF4444)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color(0xFF241517) else Color(0xFFFEF2F2), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = if (isAlreadyUnlockedToday) {
                            "Você já atingiu o limite de $maxDailyUnlocks desbloqueio(s) deste aplicativo hoje, conforme o nível de Lock escolhido.\n\nPara preservar seu foco e meta diária, novos desbloqueios deste app só serão permitidos após o reset à meia-noite."
                        } else {
                            "Este aplicativo atingiu o limite de uso diário programado e foi totalmente bloqueado. Para poder reajustar o limite ou usá-lo novamente hoje, conclua o Desafio Rigoroso digitando sua senha $passwordRepeats vez${if (passwordRepeats > 1) "es consecutivas" else ""} e confirmando a frase de compromisso."
                        },
                        fontSize = 11.sp,
                        color = subtextColor,
                        lineHeight = 16.sp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (isAlreadyUnlockedToday) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF71717A),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "FECHAR (AGUARDAR MEIA-NOITE)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = com.example.ui.theme.BlockyFontFamily
                        )
                    }
                } else {
                    Button(
                        onClick = onProceedToUnlock,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_unlock_action_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEF4444),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Desbloqueio",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DESBLOQUEAR (${passwordRepeats}X SENHA + FRASE)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = com.example.ui.theme.BlockyFontFamily,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = onDismiss) {
                        Text(
                            text = "Voltar ao Foco",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = subtextColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppInProgressBlockedDialog(
    app: RestrictedAppEntity,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val dialogBg = if (isDark) Color(0xFF18181B) else CmfWhite
    val dialogBorder = Color(0xFFF59E0B)
    val textColor = if (isDark) Color.White else CmfDark

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                .background(dialogBg)
                .border(1.8.dp, dialogBorder, RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFFF59E0B).copy(alpha = 0.15f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                        .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f), RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "LIMITE EM ANDAMENTO • MODIFICAÇÃO BLOQUEADA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = com.example.ui.theme.BlockyFontFamily,
                        color = Color(0xFFD97706)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                AppIconImage(
                    packageName = app.packageName,
                    fallbackLetter = app.appName.firstOrNull()?.uppercase() ?: "A",
                    sizeDp = 54.dp
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = app.appName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )

                val remMin = app.totalAvailableSeconds / 60
                val remSec = app.totalAvailableSeconds % 60
                Text(
                    text = String.format("%02d:%02d restantes hoje", remMin, remSec),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = com.example.ui.theme.BlockyFontFamily,
                    color = Color(0xFFD97706)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color(0xFF261D0C) else Color(0xFFFEF3C7), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Você já utilizou este aplicativo hoje e ainda possui tempo restante disponível.\n\nPara manter a disciplina e evitar burlar suas metas de tempo, o Lock In não permite alterar o limite de tempo enquanto o timer estiver em andamento.\n\nAguarde o tempo esgotar (chegar a zero) para poder redefini-lo.",
                        fontSize = 11.sp,
                        color = if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E),
                        lineHeight = 16.sp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "ENTENDIDO",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = com.example.ui.theme.BlockyFontFamily
                    )
                }
            }
        }
    }
}

@Composable
fun BentoSmallTile(
    label: String,
    value: String,
    subValue: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = LocalCustomTextColor.current

    val isDark = LocalIsDarkTheme.current
    val tileBg = MaterialTheme.colorScheme.surface
    val tileBorder = MaterialTheme.colorScheme.outlineVariant
    val primaryText = MaterialTheme.colorScheme.onSurface
    val mutedText = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.cardRadius))
            .background(tileBg)
            .border(1.dp, tileBorder, RoundedCornerShape(com.example.ui.theme.LockInDesign.cardRadius))
            .clickable { onClick() }
            .padding(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = com.example.ui.theme.BlockyFontFamily,
                    color = mutedText,
                    letterSpacing = 0.sp
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = com.example.ui.theme.BlockyFontFamily,
                color = primaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subValue,
                fontSize = 10.sp,
                color = mutedText,
                maxLines = 1
            )
        }
    }
}
