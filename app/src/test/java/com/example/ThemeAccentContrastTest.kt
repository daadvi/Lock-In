package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.example.ui.theme.TextColorPresets
import com.example.ui.theme.colorContrast
import com.example.ui.theme.readableAccent
import com.example.ui.theme.resolveAccentColor
import com.example.ui.theme.CmfDefaultOrange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAccentContrastTest {
    @Test fun savedPaletteChoicesUseTheRefreshedColors() {
        TextColorPresets.forEach {
            val saved = Color(it.previousHex.drop(1).toLong(16) or 0xFF000000L)
            assertEquals(it.color, resolveAccentColor(saved))
        }
        assertEquals(CmfDefaultOrange, resolveAccentColor(Color(0xFFFF5500)))
        assertEquals(Color(0xFF123456), resolveAccentColor(Color(0xFF123456)))
    }

    @Test fun defaultOrangeHasMoreYellowThanThePreviousRedOrange() {
        assertEquals(1f, CmfDefaultOrange.red, 0.001f)
        assertTrue(CmfDefaultOrange.green >= 0.53f)
        assertEquals(0f, CmfDefaultOrange.blue, 0.001f)
    }

    @Test fun largeReadingsUseBrighterInkWithEnoughContrast() {
        for (surface in listOf(Color.White, Color(0xFF1C1E1A))) {
            val container = CmfDefaultOrange.copy(alpha = if (surface == Color.White) .12f else .18f).compositeOver(surface)
            val display = readableAccent(CmfDefaultOrange, container, minContrast = 3f)
            assertTrue(colorContrast(display, container) >= 3f)
            if (surface == Color.White) {
                val smallText = readableAccent(CmfDefaultOrange, container)
                assertTrue(display.green > smallText.green)
            }
        }
    }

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
