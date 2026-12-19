package com.dama.editor.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SplashBackground = Color(0xFF07070A)

/**
 * Branded launch screen: the DAMA monogram fades and scales in over a warm gold glow,
 * the wordmark opens its letter spacing, and a hairline of gold draws itself.
 */
@Composable
fun DamaSplash(onFinished: () -> Unit) {
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.74f) }
    val glow = remember { Animatable(0.15f) }
    val wordAlpha = remember { Animatable(0f) }
    val spacing = remember { Animatable(26f) }
    val lineWidth = remember { Animatable(0f) }
    val tagAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
        launch { logoScale.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
        launch { glow.animateTo(1f, tween(1600)) }
        launch { wordAlpha.animateTo(1f, tween(700, delayMillis = 320)) }
        launch { spacing.animateTo(10f, tween(1400, easing = FastOutSlowInEasing)) }
        launch { lineWidth.animateTo(1f, tween(1000, delayMillis = 480)) }
        launch { tagAlpha.animateTo(1f, tween(800, delayMillis = 700)) }
        delay(2150)
        onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(SplashBackground),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * (0.42f + 0.22f * glow.value)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DamaGold.copy(alpha = 0.22f * glow.value),
                        DamaGold.copy(alpha = 0.06f * glow.value),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.44f),
                    radius = radius
                ),
                radius = radius,
                center = Offset(size.width / 2f, size.height * 0.44f)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DamaMark(
                modifier = Modifier
                    .size(118.dp)
                    .graphicsLayer {
                        alpha = logoAlpha.value
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                    }
            )
            Spacer(Modifier.height(26.dp))
            Box(
                Modifier.graphicsLayer { alpha = wordAlpha.value }
            ) {
                DamaWordmark(fontSize = 46.sp, letterSpacing = spacing.value.sp)
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.graphicsLayer { alpha = lineWidth.value }) {
                Box(
                    Modifier
                        .width(160.dp)
                        .height(1.dp)
                        .background(goldBrush())
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "PREMIUM VIDEO EDITOR",
                color = DamaGold.copy(alpha = 0.85f * tagAlpha.value),
                fontSize = 9.sp,
                letterSpacing = 5.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { alpha = tagAlpha.value },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "كل التعديلات على جهازك · بدون إنترنت",
                color = Color(0xFF6E6A62),
                fontSize = 10.sp
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}
