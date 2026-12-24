package com.xcluice.app.glass

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed animated liquid aurora backdrop.
 * On Android 12+ uses hardware RenderEffect blur on the soft aurora mesh layer;
 * on API 26-30 renders smooth overlapping multi-stop radial gradients directly.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val bg = GlassColors.bg
    val bgDeep = GlassColors.bgDeep
    val orbA = GlassColors.orbA
    val orbB = GlassColors.orbB
    val orbC = GlassColors.orbC
    val orbD = GlassColors.orbD
    val isDark = GlassTheme.dark

    val inf = rememberInfiniteTransition(label = "aurora")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val meshAlpha = (if (isDark) 0.42f else 0.34f) * intensity

    Box(modifier = modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bg, bgDeep)))) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(64.dp) else Modifier)
        ) {
            val w = size.width
            val h = size.height
            val baseR = maxOf(w, h) * 0.56f

            val aCenter = Offset(
                w * (0.18f + 0.14f * cos(phase)),
                h * (0.14f + 0.08f * sin(phase * 1.1f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orbA.copy(alpha = meshAlpha), orbA.copy(alpha = 0f)),
                    center = aCenter,
                    radius = baseR * 1.02f
                ),
                radius = baseR * 1.02f,
                center = aCenter
            )

            val bCenter = Offset(
                w * (0.86f + 0.10f * sin(phase * 0.9f)),
                h * (0.34f + 0.11f * cos(phase * 1.2f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orbB.copy(alpha = meshAlpha * 0.95f), orbB.copy(alpha = 0f)),
                    center = bCenter,
                    radius = baseR * 1.12f
                ),
                radius = baseR * 1.12f,
                center = bCenter
            )

            val cCenter = Offset(
                w * (0.24f + 0.18f * sin(phase * 0.8f + 1.4f)),
                h * (0.80f + 0.08f * cos(phase * 1.0f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orbC.copy(alpha = meshAlpha * 0.78f), orbC.copy(alpha = 0f)),
                    center = cCenter,
                    radius = baseR * 0.98f
                ),
                radius = baseR * 0.98f,
                center = cCenter
            )

            val dCenter = Offset(
                w * (0.78f + 0.12f * cos(phase * 0.7f + 2.1f)),
                h * (0.88f + 0.07f * sin(phase * 1.3f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orbD.copy(alpha = meshAlpha * 0.70f), orbD.copy(alpha = 0f)),
                    center = dCenter,
                    radius = baseR * 0.90f
                ),
                radius = baseR * 0.90f,
                center = dCenter
            )
        }

        // Subtle refractive diagonal sheen overlay
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.03f else 0.18f),
                            Color.Transparent,
                            orbA.copy(alpha = if (isDark) 0.025f else 0.08f)
                        )
                    )
                )
        )

        content()
    }
}
