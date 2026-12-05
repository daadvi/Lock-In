package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DotFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TimeBalanceDisplay(text: String, remainingFraction: Float, hasLimit: Boolean, color: Color, onSetLimit: () -> Unit) {
    if (!hasLimit) {
        Button(onClick = onSetLimit, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
        return
    }
    val track = MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.fillMaxWidth().height(168.dp), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = minOf(size.width * 0.44f, size.height * 0.92f)
            val center = Offset(size.width / 2f, size.height)
            for (index in 0..48) {
                val angle = PI + PI * index / 48
                val length = if (index % 4 == 0) 14.dp.toPx() else 7.dp.toPx()
                val outer = Offset(center.x + cos(angle).toFloat() * radius, center.y + sin(angle).toFloat() * radius)
                val inner = Offset(center.x + cos(angle).toFloat() * (radius - length), center.y + sin(angle).toFloat() * (radius - length))
                drawLine(
                    color = if (hasLimit && index / 48f < remainingFraction.coerceIn(0f, 1f)) color else track,
                    start = outer, end = inner, strokeWidth = 2.dp.toPx()
                )
            }
        }
        Text(text, fontFamily = DotFontFamily, fontWeight = FontWeight.Bold,
            fontSize = if (hasLimit) 46.sp else 28.sp, color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"))
    }
}
