package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// CMF Nothing OS Palette
val CmfWhite = Color(0xFFFFFFFF)
val CmfOffWhite = Color(0xFFF7F7F8)
val CmfCardBg = Color(0xFFFFFFFF)
val CmfBorder = Color(0xFFE5E5E5)
val CmfBorderHighlight = Color(0xFFCCCCCC)
val CmfDotGrid = Color(0xFFE0E0E0)
val CmfDark = Color(0xFF161616)
val CmfMutedText = Color(0xFF757575)
val CmfLightGray = Color(0xFFF0F0F0)

// Default CMF Orange
val CmfDefaultOrange = Color(0xFFFF8A00)

// Configurable Text & Accent Colors
val TextColorPresets = listOf(
    NamedColor("Laranja", Color(0xFFFF8A00), "#FF8A00", "#FF5500"),
    NamedColor("Terracota", Color(0xFFF56B2A), "#F56B2A", "#B84B24"),
    NamedColor("Pêssego", Color(0xFFFFAD5C), "#FFAD5C", "#FF9364"),
    NamedColor("Grafite", Color(0xFF171717), "#171717", "#333333"),
    NamedColor("Azul", Color(0xFF1264FF), "#1264FF", "#3468D4"),
    NamedColor("Verde", Color(0xFF00A86B), "#00A86B", "#34826A"),
    NamedColor("Violeta", Color(0xFF8B3DFF), "#8B3DFF", "#7957B8"),
    NamedColor("Vermelho", Color(0xFFED3434), "#ED3434", "#C7403B"),
    NamedColor("Oliva", Color(0xFF87A900), "#87A900", "#64813B")
)
data class NamedColor(
    val name: String,
    val color: Color,
    val hex: String,
    val previousHex: String
)

internal fun resolveAccentColor(color: Color): Color = TextColorPresets.firstOrNull {
    Color(it.previousHex.drop(1).toLong(16) or 0xFF000000L) == color
}?.color ?: color
