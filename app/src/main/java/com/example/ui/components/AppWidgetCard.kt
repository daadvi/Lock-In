package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RestrictedAppEntity
import com.example.ui.animation.tactilePress
import com.example.ui.theme.BlockyFontFamily
import com.example.ui.theme.LockInDesign

@Composable
fun AppWidgetCard(app: RestrictedAppEntity, accentColor: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val totalSecs = app.totalAvailableSeconds
    val totalLimitSecs = (app.totalLimitMinutes * 60L).coerceAtLeast(1L)
    val remainingMins = (totalSecs / 60).coerceAtLeast(0)
    val remainingSecs = (totalSecs % 60).coerceAtLeast(0)
    val isZero = app.isLimitDepleted
    val unitStyle = SpanStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    val formattedTime = buildAnnotatedString {
        when {
            isZero -> {
                append("0")
                withStyle(unitStyle) { append(" min") }
            }
            remainingMins >= 60 -> {
                append((remainingMins / 60).toString())
                withStyle(unitStyle) { append("h") }
                if (remainingMins % 60 > 0) {
                    append(" %02d".format(remainingMins % 60))
                    withStyle(unitStyle) { append("m") }
                }
            }
            remainingMins > 0 -> {
                append(remainingMins.toString())
                withStyle(unitStyle) { append(" min") }
            }
            else -> {
                append(remainingSecs.toString())
                withStyle(unitStyle) { append(" s") }
            }
        }
    }
    val cardBg = if (isZero) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface
    val ink = if (isZero) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
    val border = if (isZero) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
    val muted = if (isZero) ink else MaterialTheme.colorScheme.onSurfaceVariant
    Box(modifier.clip(RoundedCornerShape(LockInDesign.tileRadius)).background(cardBg)
        .border(1.dp, border, RoundedCornerShape(LockInDesign.tileRadius))
        .tactilePress(scaleDown = .985f, onClick = onClick)
        .testTag("app_widget_${app.packageName}").padding(LockInDesign.tilePadding)) {
        Column(Modifier.fillMaxWidth()) {
            // Top Row: Real App Icon + Status / Badges
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Real App Icon using AppIconImage
                AppIconImage(packageName = app.packageName, fallbackLetter = app.appName.firstOrNull()?.uppercase() ?: "A", sizeDp = 27.dp)
                // Middle: App Name
                Text(app.appName, style = MaterialTheme.typography.bodySmall, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
            if (app.isBlocked || isZero || !app.useAbsoluteTime) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isZero) Icon(LockInIcons.Block, null, tint = ink, modifier = Modifier.size(12.dp))
                    Text(when {
                        isZero -> "Esgotado"
                        app.isBlocked -> "Bloqueado"
                        app.limitShortVideosOnly -> "Só vídeos curtos"
                        else -> "Vídeos curtos e longos"
                    }, style = MaterialTheme.typography.labelSmall, color = if (isZero) ink else accentColor)
                }
            }
            Spacer(Modifier.height(12.dp))
            // Bottom: Remaining Time Digital Display
            Text(formattedTime, fontFamily = BlockyFontFamily,
                fontSize = 29.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = ink,
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"))
            Text(if (isZero) "esgotado" else "restantes", style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp, color = muted)
            Spacer(Modifier.height(10.dp))
            Text("Limite ${app.totalLimitMinutes} min", style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp, color = muted)
            Spacer(Modifier.height(6.dp))
            // Animated Capacity Progress Bar
            TimeProgressDots(if (isZero) 0f else (totalSecs.toFloat() / totalLimitSecs).coerceIn(0f, 1f),
                if (isZero) MaterialTheme.colorScheme.error else com.example.ui.theme.LocalIndicatorColor.current, count = 16)
        }
    }
}
