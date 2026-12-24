package com.xcluice.app.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun GlassIntro(onDone: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        shown = true
        delay(1250)
        onDone()
    }
    val sc by animateFloatAsState(if (shown) 1f else 0.84f, tween(700, easing = LiquidEase), label = "sc")
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(600, easing = LiquidEase), label = "al")
    val inf = rememberInfiniteTransition(label = "orb")
    val pulse by inf.animateFloat(
        0.95f, 1.06f,
        infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    GlassBackdrop(intensity = 1.25f) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer {
                    scaleX = sc; scaleY = sc; this.alpha = alpha
                }
            ) {
                Box(
                    Modifier
                        .size(116.dp)
                        .graphicsLayer { scaleX = pulse; scaleY = pulse }
                        .liquidGlass(shape = RoundedCornerShape(36.dp), strong = true, elevation = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Geometric liquid X prism mark
                    val c1 = GlassColors.accentCyan
                    val c2 = GlassColors.orbB
                    val c3 = GlassColors.orbC
                    Canvas(Modifier.size(54.dp)) {
                        val w = size.width
                        val h = size.height
                        drawLine(
                            brush = Brush.linearGradient(listOf(c1, c2)),
                            start = Offset(w * 0.16f, h * 0.16f),
                            end = Offset(w * 0.84f, h * 0.84f),
                            strokeWidth = 9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            brush = Brush.linearGradient(listOf(c3, c1)),
                            start = Offset(w * 0.84f, h * 0.16f),
                            end = Offset(w * 0.16f, h * 0.84f),
                            strokeWidth = 9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f),
                            radius = 3.5.dp.toPx(),
                            center = Offset(w * 0.5f, h * 0.5f)
                        )
                    }
                }
                Spacer(Modifier.height(26.dp))
                GlassText("Xcluice", 34.sp, FontWeight.Bold, GlassColors.text)
                Spacer(Modifier.height(6.dp))
                GlassText("Feed · Stories · Real-time Chat", 13.5.sp, FontWeight.Medium, GlassColors.textSub)
                Spacer(Modifier.height(28.dp))
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    GlassSpinner(size = 20.dp, stroke = 2.dp, color = GlassColors.accentCyan)
                }
            }
        }
    }
}
