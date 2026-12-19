package com.dama.editor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** DAMA brand gold: champagne at the top, deep gold at the bottom. */
val DamaGold = Color(0xFFD4AF37)
val DamaGoldLight = Color(0xFFF6E7B0)
val DamaGoldDark = Color(0xFF9C7A2A)

fun goldBrush(): Brush = Brush.verticalGradient(
    colors = listOf(DamaGoldLight, DamaGold, DamaGoldDark)
)

/** The DAMA monogram: a gold "D" with a play triangle cut out of it. */
@Composable
fun DamaMark(modifier: Modifier = Modifier, brush: Brush = goldBrush()) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.46f
        val cy = h * 0.5f
        val radius = h * 0.40f
        val left = w * 0.18f

        val body = Path().apply {
            moveTo(left, cy - radius)
            lineTo(cx, cy - radius)
            arcTo(
                rect = Rect(cx - radius, cy - radius, cx + radius, cy + radius),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            lineTo(left, cy + radius)
            close()
        }

        val triangle = Path().apply {
            moveTo(cx + w * 0.02f, cy - h * 0.14f)
            lineTo(cx + w * 0.24f, cy)
            lineTo(cx + w * 0.02f, cy + h * 0.14f)
            close()
        }

        val combined = Path.combine(PathOperation.Difference, body, triangle)
        drawPath(combined, brush)
    }
}

/** "DAMA" set in a wide, serif, gold wordmark. */
@Composable
fun DamaWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 30.sp,
    letterSpacing: TextUnit = 8.sp
) {
    Box(modifier) {
        Text(
            text = "DAMA",
            style = TextStyle(
                brush = goldBrush(),
                fontSize = fontSize,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif,
                letterSpacing = letterSpacing
            )
        )
    }
}
