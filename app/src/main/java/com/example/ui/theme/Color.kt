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
val CmfDefaultOrange = Color(0xFFFF5500)

// Configurable Text & Accent Colors
val TextColorPresets = listOf(
    NamedColor("Laranja", Color(0xFFFF5500), "#FF5500"),
    NamedColor("Terracota", Color(0xFFB84B24), "#B84B24"),
    NamedColor("Pêssego", Color(0xFFFF9364), "#FF9364"),
    NamedColor("Grafite", Color(0xFF333333), "#333333"),
    NamedColor("Azul", Color(0xFF3468D4), "#3468D4"),
    NamedColor("Verde", Color(0xFF34826A), "#34826A"),
    NamedColor("Violeta", Color(0xFF7957B8), "#7957B8"),
    NamedColor("Vermelho", Color(0xFFC7403B), "#C7403B"),
    NamedColor("Oliva", Color(0xFF64813B), "#64813B")
)
data class NamedColor(
    val name: String,
    val color: Color,
    val hex: String
)
