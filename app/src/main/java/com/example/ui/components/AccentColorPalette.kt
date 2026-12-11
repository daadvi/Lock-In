package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TextColorPresets

@Composable
fun AccentColorPalette(currentHex: String, onSelect: (String) -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth / fontScale < 250.dp) 2 else 4
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextColorPresets.chunked(columns).forEach { colors ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colors.forEach { preset ->
                        val selected = (currentHex.equals(preset.hex, ignoreCase = true) || currentHex.equals(preset.previousHex, ignoreCase = true))
                        val shape = RoundedCornerShape(14.dp)
                        Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = 66.dp).clip(shape)
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
                            .selectable(selected, role = Role.RadioButton) { onSelect(preset.hex) }
                            .testTag("accent_${preset.name}").padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                            Box(Modifier.size(20.dp).background(preset.color, CircleShape), contentAlignment = Alignment.Center) {
                                if (selected) Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp),
                                    tint = if (preset.color.luminance() > .179f) Color.Black else Color.White)
                            }
                            Text(preset.name, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, textAlign = TextAlign.Center)
                        }
                    }
                    repeat(columns - colors.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
