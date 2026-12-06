package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BlockyFontFamily

@Composable
fun TimeBalanceDisplay(remainingSeconds: Long, hasLimit: Boolean, color: Color, onSetLimit: () -> Unit) {
    if (!hasLimit) {
        Button(onClick = onSetLimit, modifier = Modifier.heightIn(min = 52.dp)) {
            Text("Definir limite", style = MaterialTheme.typography.titleMedium)
        }
        return
    }
    val seconds = remainingSeconds.coerceAtLeast(0)
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    val fraction = seconds % 60
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val size = if (maxWidth < 280.dp || fontScale > 1.15f) 52.sp else 64.sp
        val value = buildAnnotatedString {
            if (hours > 0) {
                append(hours.toString())
                withStyle(SpanStyle(fontSize = 24.sp)) { append("h ") }
                append("%02d".format(minutes))
                withStyle(SpanStyle(fontSize = 24.sp)) { append("m") }
            } else append("%02d:%02d".format(minutes, fraction))
        }
        AnimatedContent(targetState = value, transitionSpec = {
            fadeIn(tween(160)) togetherWith fadeOut(tween(80))
        }, label = "balance_digits", modifier = Modifier.align(Alignment.Center)
            .semantics { contentDescription = "$hours horas, $minutes minutos e $fraction segundos restantes" }) { text ->
            Text(text, fontFamily = BlockyFontFamily, fontWeight = FontWeight.Bold, fontSize = size,
                lineHeight = size * 1.15f, letterSpacing = (-1).sp, textAlign = TextAlign.Center, color = color,
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"))
        }
    }
}

@Composable
fun TimeProgressDots(remainingFraction: Float, color: Color, modifier: Modifier = Modifier, count: Int = 32) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val progress by animateFloatAsState(remainingFraction.coerceIn(0f, 1f), tween(300), label = "time_progress")
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val step = size.width / count
        val radius = minOf(step * .3f, 2.5.dp.toPx())
        for (index in 0 until count) {
            drawCircle(if (index < kotlin.math.round(progress * count)) color else track,
                radius, Offset(step * (index + .5f), size.height / 2))
        }
    }
}
