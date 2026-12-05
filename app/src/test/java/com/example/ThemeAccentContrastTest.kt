package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.example.ui.theme.TextColorPresets
import com.example.ui.theme.colorContrast
import com.example.ui.theme.readableAccent
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAccentContrastTest {
    @Test fun accentLabelsStayReadableAcrossLightAndDarkSurfaces() {
        val accents = TextColorPresets.map { it.color } + listOf(Color.Black, Color.White)
        for (surface in listOf(Color(0xFFEEEFEA), Color(0xFF252A22))) {
            for (requested in accents) {
                val ink = readableAccent(requested, surface)
                val tinted = ink.copy(alpha = 0.12f).compositeOver(surface)
                assertTrue("Accent $requested on $surface", colorContrast(ink, tinted) >= 4.5f)
            }
        }
    }
}
