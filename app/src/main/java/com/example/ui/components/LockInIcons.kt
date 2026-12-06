package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object LockInIcons {
    val Home by lazy { vector("Home", "M3,10 L12,3 L21,10 M5,9 V21 H10 V14 H14 V21 H19 V9") }
    val Focus by lazy { vector("Focus", "M8,3 H4 Q3,3 3,4 V8 M16,3 H20 Q21,3 21,4 V8 M3,16 V20 Q3,21 4,21 H8 M16,21 H20 Q21,21 21,20 V16", "M14.4,12 A2.4,2.4 0,1 1,9.6,12 A2.4,2.4 0,1 1,14.4,12") }
    val Usage by lazy { vector("Usage", "M5,20 V13 M12,20 V4 M19,20 V9", strokeWidth = 3.2f) }
    val Friends by lazy { vector("Friends", "M12,7 A3,3 0,1 1,6,7 A3,3 0,1 1,12,7 M2,21 V19 A7,7 0,0 1,16,19 V21 M16,4 A3,3 0,0 1,16,10 M19,15 A6,6 0,0 1,22,20") }
    val Apps by lazy { vector("Apps", "M5,3 H7 Q9,3 9,5 V7 Q9,9 7,9 H5 Q3,9 3,7 V5 Q3,3 5,3 Z M17,3 H19 Q21,3 21,5 V7 Q21,9 19,9 H17 Q15,9 15,7 V5 Q15,3 17,3 Z M5,15 H7 Q9,15 9,17 V19 Q9,21 7,21 H5 Q3,21 3,19 V17 Q3,15 5,15 Z M17,15 H19 Q21,15 21,17 V19 Q21,21 19,21 H17 Q15,21 15,19 V17 Q15,15 17,15 Z") }
    val Settings by lazy { vector("Settings", "M3,6 H8 M12,6 H21 M3,12 H14 M18,12 H21 M3,18 H6 M10,18 H21 M12,6 A2,2 0,1 1,8,6 A2,2 0,1 1,12,6 M18,12 A2,2 0,1 1,14,12 A2,2 0,1 1,18,12 M10,18 A2,2 0,1 1,6,18 A2,2 0,1 1,10,18") }
    val Permissions by lazy { vector("Permissions", "M12,2 L20,6 V12 C20,17 12,22 12,22 C12,22 4,17 4,12 V6 Z M12,2 V22 M4,11 H12") }
    val Account by lazy { vector("Account", "M11,6 A3,3 0,1 1,5,6 A3,3 0,1 1,11,6 M2,20 V17 A6,6 0,0 1,11,12 M14,21 H19 A3,3 0,0 0,19.7,15.1 A4,4 0,0 0,12,13.8 A3.7,3.7 0,0 0,14,21 Z") }
    val Block by lazy { vector("Block", "M21,12 A9,9 0,1 1,3,12 A9,9 0,1 1,21,12 M5.6,18.4 L18.4,5.6") }
    val Check by lazy { vector("Check", "M21,12 A9,9 0,1 1,3,12 A9,9 0,1 1,21,12 M8,12 L11,15 L16,9") }
    val Play by lazy { vector("Play", "M9,5 L20,12 L9,19 Z") }

    private fun vector(name: String, outline: String, filled: String? = null, strokeWidth: Float = 1.8f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(addPathNodes(outline), fill = null, stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            if (filled != null) addPath(addPathNodes(filled), fill = SolidColor(Color.Black))
        }.build()
}
