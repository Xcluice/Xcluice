package com.xcluice.app.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush

/**
 * Calm static frosted glass canvas with whisper-soft diffused rose & pearl ambient washes.
 * No spinning orbs or bright neon gradients — keeps content legible and serene.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val bg = GlassColors.bg
    val bgAlt = GlassColors.bgAlt
    val washRose = GlassColors.washRose
    val washWarm = GlassColors.washWarm
    val washMist = GlassColors.washMist

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgAlt, bg)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val r = maxOf(w, h) * 0.72f

            // Top-right soft blush ambient tint
            val topRight = Offset(w * 0.90f, h * 0.06f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(washRose, washRose.copy(alpha = 0f)),
                    center = topRight,
                    radius = r
                ),
                radius = r,
                center = topRight
            )

            // Mid-left whisper pearl/mist wash
            val midLeft = Offset(w * 0.06f, h * 0.42f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(washMist, washMist.copy(alpha = 0f)),
                    center = midLeft,
                    radius = r * 0.9f
                ),
                radius = r * 0.9f,
                center = midLeft
            )

            // Bottom-center ultra-soft warm rose veil
            val bot = Offset(w * 0.55f, h * 0.95f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(washWarm, washWarm.copy(alpha = 0f)),
                    center = bot,
                    radius = r * 0.85f
                ),
                radius = r * 0.85f,
                center = bot
            )
        }
        content()
    }
}
