package com.example.ui.screens

import com.example.ui.components.popupEntrance

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.RestrictedAppEntity
import com.example.data.local.RestrictedWebsiteEntity
import com.example.service.DeviceStatsResult
import com.example.service.DeviceUsageStatsHelper
import com.example.service.InstallFilterMode
import com.example.service.StreakManager
import com.example.service.UsageDataStatus
import com.example.ui.components.AppIconImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class StatsPeriod(val ptLabel: String, val enLabel: String) {
    DAY("Dia", "Day"), WEEK("Semana", "Week"), MONTH("Mês", "Month"), YEAR("Ano", "Year")
}

data class ChartBarData(val label: String, val valueMinutes: Int, val fullDateDesc: String)

@Composable
fun StatisticsScreen(
    limitedApps: List<RestrictedAppEntity>,
    websites: List<RestrictedWebsiteEntity>,
    sharedRemainingSeconds: Long = 0L,
    sharedLimitMinutes: Int = 20,
    isSharedMode: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val owner = LocalLifecycleOwner.current
    val streak by StreakManager.streakFlow.collectAsStateWithLifecycle()
    var showStreak by rememberSaveable { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(StatsPeriod.DAY) }
    var filter by rememberSaveable { mutableStateOf(InstallFilterMode.AFTER) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val apps = remember(limitedApps) {
        limitedApps.filter { it.isLimited }.map {
            RestrictedAppEntity(packageName = it.packageName, appName = it.appName,
                isLimited = true, individualLimitMinutes = it.individualLimitMinutes)
        }
    }
    var result by remember(period, filter, offset, refresh, apps) { mutableStateOf<DeviceStatsResult?>(null) }
    LaunchedEffect(period, filter, offset, refresh, apps) {
        result = withContext(Dispatchers.IO) {
            DeviceUsageStatsHelper.queryDeviceStats(context, period, offset, apps, filter)
        }
    }
    val stats = result
    Column(
        Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("stats_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
            }
            Text("Estatísticas", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, color = colors.onBackground)
            TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = { showStreak = true }, modifier = Modifier.testTag("stats_streak_top_left_button")) {
                Text(if (streak == 1) "1 dia seguido" else "$streak dias seguidos")
            }
        }
        LazyColumn(
            Modifier.fillMaxSize().testTag("stats_content"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StatsSelector(listOf(InstallFilterMode.BEFORE, InstallFilterMode.AFTER), filter,
                    { if (it == InstallFilterMode.BEFORE) "Antes da instalação" else "Desde a instalação" },
                    { filter = it; offset = 0 })
            }
            item {
                StatsSelector(StatsPeriod.values().toList(), period, { it.ptLabel }, { period = it; offset = 0 })
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { offset-- }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Período anterior")
                    }
                    Text(stats?.periodLabel?.takeIf { it.isNotEmpty() } ?: period.ptLabel, Modifier.weight(1f),
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    IconButton(onClick = { offset++ }, enabled = offset < 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo período")
                    }
                }
            }
            when (stats?.status) {
                null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                UsageDataStatus.PERMISSION_REQUIRED -> item {
                    StatsMessage("Permita o acesso ao uso", "Autorize o Lock-In nas configurações do Android para ver o tempo de uso dos apps.") {
                        TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: android.content.ActivityNotFoundException) {
                                Toast.makeText(context, "Busque Acesso ao uso nas configurações do Android.", Toast.LENGTH_LONG).show()
                            }
                        }) { Text("Abrir configurações") }
                    }
                }
                UsageDataStatus.EMPTY -> item {
                    StatsMessage("Sem uso registrado", "O Android não forneceu registros para esse período.")
                }
                UsageDataStatus.ERROR -> item {
                    StatsMessage("Não foi possível carregar o uso", "Tente consultar o histórico do Android novamente.") {
                        TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = { refresh++ }) { Text("Tentar novamente") }
                    }
                }
                UsageDataStatus.AVAILABLE -> {
                    item {
                        Surface(shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius), color = colors.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().testTag("stats_chart_card")) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Tempo nos apps", Modifier.testTag("stats_screen_time_tile"),
                                    style = MaterialTheme.typography.titleMedium)
                                Text(formatUsage(stats.totalDeviceMinutes), style = MaterialTheme.typography.headlineLarge,
                                    color = colors.onSurface, fontWeight = FontWeight.Bold)
                                if (stats.chartBars.any { it.valueMinutes > 0 }) {
                                    UsageChart(stats.chartBars)
                                } else if (stats.chartBars.isEmpty()) {
                                    Text("O Android disponibilizou apenas o total do período.",
                                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    item {
                        Surface(shape = RoundedCornerShape(14.dp), color = colors.primaryContainer,
                            modifier = Modifier.fillMaxWidth().testTag("stats_monitored_time_tile")) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Apps com limite ativo", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                Text(if (stats.totalRestrictedMinutes == 0 && stats.topApps.none { it.isRestricted }) "0 min"
                                    else formatUsage(stats.totalRestrictedMinutes), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    item { Text("Uso por aplicativo", style = MaterialTheme.typography.titleMedium, color = colors.onSurface) }
                    val maxAppMinutes = stats.topApps.maxOfOrNull { it.foregroundMinutes }?.coerceAtLeast(1) ?: 1
                    items(stats.topApps, key = { it.packageName }) { app ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                AppIconImage(packageName = app.packageName, fallbackLetter = app.appName.take(1), sizeDp = 36.dp)
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(app.appName, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                                    if (app.isRestricted) Text("Limite ativo", style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryContainer)
                                }
                                Text(formatUsage(app.foregroundMinutes), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                            }
                            Box(Modifier.fillMaxWidth().padding(start = 48.dp).height(8.dp)
                                .clip(RoundedCornerShape(4.dp)).background(colors.surfaceVariant)
                                .testTag("stats_app_track_${app.packageName}")) {
                                if (app.foregroundMinutes > 0) {
                                    Box(Modifier.fillMaxWidth(app.foregroundMinutes.toFloat() / maxAppMinutes).fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp)).background(colors.primary)
                                        .testTag("stats_app_fill_${app.packageName}"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showStreak) {
        val record = StreakManager.getRecordStreak(context)
        AlertDialog(modifier = Modifier.popupEntrance(), onDismissRequest = { showStreak = false }, title = { Text("Sequência de foco") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (streak == 1) "1 dia seguido" else "$streak dias seguidos",
                        color = colors.onPrimaryContainer, style = MaterialTheme.typography.headlineMedium)
                    Text(if (record == 1) "Seu recorde é 1 dia." else "Seu recorde é de $record dias.")
                    Text("A sequência acompanha os dias em que você respeitou seus limites de foco.")
                }
            }, confirmButton = { TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = { showStreak = false }) { Text("Entendido") } })
    }
}

private fun formatUsage(minutes: Int): String = when {
    minutes == 0 -> "Menos de 1 min"
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

@Composable
private fun <T> StatsSelector(options: List<T>, current: T, label: (T) -> String, select: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup().background(colors.surfaceVariant, RoundedCornerShape(14.dp)).padding(3.dp)) {
        options.forEach { option ->
            val selected = option == current
            val fill by animateColorAsState(if (selected) colors.primaryContainer else Color.Transparent, label = "seleção")
            Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(fill)
                .selectable(selected, role = Role.Tab, onClick = { select(option) })
                .heightIn(min = 48.dp).padding(3.dp), contentAlignment = Alignment.Center) {
                Text(label(option), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StatsMessage(title: String, text: String, action: @Composable () -> Unit = {}) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.controlRadius), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            action()
        }
    }
}

@Composable
private fun UsageChart(bars: List<ChartBarData>) {
    val colors = MaterialTheme.colorScheme
    val max = bars.maxOf { it.valueMinutes }.coerceAtLeast(1)
    var selected by remember(bars) { mutableIntStateOf(bars.indexOfLast { it.valueMinutes > 0 }.coerceAtLeast(0)) }
    Row(Modifier.fillMaxWidth().height(108.dp), verticalAlignment = Alignment.Bottom) {
        bars.forEachIndexed { index, bar ->
            val active by animateColorAsState(if (index == selected) colors.primary else colors.onSurfaceVariant, label = "intervalo")
            Box(Modifier.weight(1f).fillMaxHeight().clickable { selected = index }
                .semantics { contentDescription = bar.fullDateDesc }, contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.fillMaxWidth(0.64f).fillMaxHeight(bar.valueMinutes.toFloat() / max)
                    .clip(RoundedCornerShape(3.dp)).background(active))
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { selected-- }, enabled = selected > 0) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Intervalo anterior")
        }
        Text(bars[selected].fullDateDesc, Modifier.weight(1f), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = { selected++ }, enabled = selected < bars.lastIndex) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo intervalo")
        }
    }
}
