package com.example.ui.components
import com.example.ui.theme.BlockyFontFamily

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.colorResource
import com.example.R
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalCustomTextColor
import kotlin.math.roundToInt

@Composable
fun FloatingIslandCapsule(
    timeText: String = "08:42",
    badgeText: String = "SHORTS",
    sizeMode: String = "MEDIUM",
    opacity: Float = 0.95f,
    modifier: Modifier = Modifier
) {
    val accentColor = LocalCustomTextColor.current

    val (paddingH, paddingV, fontSize, badgeSize) = when (sizeMode) {
        "SMALL" -> Quad(11.dp, 5.dp, 13.sp, 11.sp)
        "LARGE" -> Quad(19.dp, 9.dp, 18.sp, 13.sp)
        else -> Quad(14.dp, 7.dp, 15.sp, 12.sp)
    }

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF141416).copy(alpha = opacity.coerceIn(0.2f, 1f)))
            .padding(horizontal = paddingH, vertical = paddingV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        // Dot indicator
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(8.dp))

        Column(
            modifier = Modifier
                .background(colorResource(R.color.island_text_backdrop), RoundedCornerShape(5.dp))
                .padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Text(
                text = badgeText,
                fontSize = badgeSize,
                fontWeight = FontWeight.Medium,
                fontFamily = BlockyFontFamily,
                color = colorResource(R.color.island_label)
            )
            Text(
                text = timeText,
                fontSize = fontSize,
                fontWeight = FontWeight.Black,
                fontFamily = BlockyFontFamily,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Color(0xFF2A2A30))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(2.5.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun InteractiveIslandCanvas(
    sizeMode: String,
    opacity: Float,
    posXRatio: Float,
    posYRatio: Float,
    onPositionChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        IslandDragArea(sizeMode, opacity, posXRatio, posYRatio, onPositionChanged)
        IslandPositionMenu(onPositionChanged)
    }
}

@Composable
private fun IslandDragArea(
    sizeMode: String,
    opacity: Float,
    posXRatio: Float,
    posYRatio: Float,
    onPositionChanged: (Float, Float) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
    ) {
        var capsuleSize by remember { mutableStateOf(IntSize.Zero) }
        val travelX = (constraints.maxWidth - capsuleSize.width).coerceAtLeast(0)
        val travelY = (constraints.maxHeight - capsuleSize.height).coerceAtLeast(0)
        var currentX by remember(posXRatio) { mutableFloatStateOf(posXRatio.coerceIn(0f, 1f)) }
        var currentY by remember(posYRatio) { mutableFloatStateOf(posYRatio.coerceIn(0f, 1f)) }
        val savePosition by rememberUpdatedState(onPositionChanged)

        FloatingIslandCapsule(
            timeText = "09:30",
            badgeText = "Prévia",
            sizeMode = sizeMode,
            opacity = opacity,
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (currentX * travelX).roundToInt(),
                        y = (currentY * travelY).roundToInt()
                    )
                }
                .onSizeChanged { capsuleSize = it }
                .pointerInput(travelX, travelY, posXRatio, posYRatio) {
                    detectDragGestures(
                        onDragEnd = { savePosition(currentX, currentY) },
                        onDragCancel = { currentX = posXRatio; currentY = posYRatio }
                    ) { change, dragAmount ->
                        change.consume()
                        if (travelX > 0) currentX = (currentX + dragAmount.x / travelX).coerceIn(0f, 1f)
                        if (travelY > 0) currentY = (currentY + dragAmount.y / travelY).coerceIn(0f, 1f)
                    }
                }
        )
    }
}

@Composable
private fun IslandPositionMenu(onPositionChanged: (Float, Float) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer), onClick = { menuOpen = true }) { Text("Escolher posição") }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            for ((name, x, y) in listOf(
                Triple("Superior esquerda", 0f, 0f), Triple("Superior direita", 1f, 0f),
                Triple("Centro", 0.5f, 0.5f), Triple("Inferior esquerda", 0f, 1f),
                Triple("Inferior direita", 1f, 1f)
            )) {
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    menuOpen = false
                    onPositionChanged(x, y)
                })
            }
        }
    }
}
