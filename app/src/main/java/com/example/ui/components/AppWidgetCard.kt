package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RestrictedAppEntity
import com.example.ui.animation.tactilePress
import com.example.ui.theme.BlockyFontFamily
import com.example.ui.theme.DotFontFamily
import com.example.ui.theme.CmfLightGray
import com.example.ui.theme.CmfMutedText
import com.example.ui.theme.LocalIsDarkTheme

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AppWidgetCard(
    app: RestrictedAppEntity,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSecs = app.totalAvailableSeconds
    val totalLimitSecs = (app.totalLimitMinutes * 60L).coerceAtLeast(1L)
    val remainingMins = (totalSecs / 60).coerceAtLeast(0)
    val remainingSecs = (totalSecs % 60).coerceAtLeast(0)
    val formattedTime = if (remainingMins >= 60) {
        val h = remainingMins / 60
        val m = remainingMins % 60
        if (m == 0L) "${h}h" else String.format("%dh %02dm", h, m)
    } else {
        String.format("%02d:%02d", remainingMins, remainingSecs)
    }
    val isZero = app.isLimitDepleted
    val isDark = LocalIsDarkTheme.current
    val targetProgress = (totalSecs.toFloat() / totalLimitSecs).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "widget_progress"
    )

    val surfaceBg = MaterialTheme.colorScheme.surface
    val cardBg = if (isZero) MaterialTheme.colorScheme.errorContainer else surfaceBg
    val borderCol = if (isZero) MaterialTheme.colorScheme.error else Color.Transparent
    val borderWidth = 1.dp
    val textColor = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(com.example.ui.theme.LockInDesign.cardRadius))
            .background(cardBg)
            .border(
                width = borderWidth,
                color = borderCol,
                shape = RoundedCornerShape(com.example.ui.theme.LockInDesign.cardRadius)
            )
            .tactilePress(scaleDown = 0.99f, onClick = onClick)
            .padding(com.example.ui.theme.LockInDesign.cardPadding)
            .testTag("app_widget_${app.packageName}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Real App Icon + Status / Badges
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Real App Icon using AppIconImage
                AppIconImage(
                    packageName = app.packageName,
                    fallbackLetter = app.appName.firstOrNull()?.uppercase() ?: "A",
                    sizeDp = 34.dp
                )

                if (app.isBlocked || isZero) {
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.error, RoundedCornerShape(2.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(9.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "ESGOTADO",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = BlockyFontFamily,
                                color = MaterialTheme.colorScheme.onError
                            )
                        }
                    }
                } else if (app.limitShortVideosOnly) {
                    Box(
                        modifier = Modifier
                            .background(accentColor.copy(alpha = 0.15f), RoundedCornerShape(2.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "SÓ SHORTS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = BlockyFontFamily,
                            color = accentColor
                        )
                    }
                } else if (!app.useAbsoluteTime) {
                    Box(
                        modifier = Modifier
                            .background(accentColor.copy(alpha = 0.15f), RoundedCornerShape(2.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "VÍDEOS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = BlockyFontFamily,
                            color = accentColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Middle: App Name
            Text(
                text = app.appName,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom: Remaining Time Digital Display
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isZero) "00:00" else formattedTime,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = DotFontFamily,
                        color = if (isZero) MaterialTheme.colorScheme.onErrorContainer else textColor,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isZero) "esgotado" else "restantes",
                        fontSize = 10.sp,
                        fontFamily = BlockyFontFamily,
                        color = if (isZero) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                if (isZero) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Bloqueio Rígido",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Animated Capacity Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(0.dp))
                    .background(if (isDark) Color(0xFF27272A) else CmfLightGray)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(if (isZero) 0f else animatedProgress)
                        .clip(RoundedCornerShape(0.dp))
                        .background(if (isZero) Color(0xFFEF4444) else accentColor)
                )
            }
        }
    }
}
