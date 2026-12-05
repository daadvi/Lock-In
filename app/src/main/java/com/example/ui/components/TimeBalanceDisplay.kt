package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TimeBalanceDisplay(text: String, remainingFraction: Float, hasLimit: Boolean, color: Color, onSetLimit: () -> Unit) {
    if (!hasLimit) {
        Button(onClick = onSetLimit, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
        return
    }
    val track = MaterialTheme.colorScheme.outlineVariant
    val progress by animateFloatAsState(remainingFraction.coerceIn(0f, 1f), tween(300), label = "balance_progress")
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AnimatedContent(targetState = text, transitionSpec = {
            fadeIn(tween(160)) togetherWith fadeOut(tween(80))
        }, label = "balance_digits") { value ->
            Text(value, fontWeight = FontWeight.Medium, fontSize = 52.sp,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"))
        }
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val step = size.width / 32
            val radius = minOf(step * 0.24f, 3.dp.toPx())
            for (index in 0 until 32) {
                drawCircle(if (index / 32f < progress) color else track, radius,
                    Offset(step * (index + 0.5f), size.height / 2))
            }
        }
    }
}
