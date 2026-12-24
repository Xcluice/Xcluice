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
 * Calm editorial backdrop matching the reference screenshot:
 * warm ivory-cream at top transitioning softly into cool mist-blue at bottom,
 * with delicate static peach/sky/sage corner washes.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val top = GlassColors.bgTop
    val mid = GlassColors.bgMid
    val bot = GlassColors.bgBottom
    val washPeach = GlassColors.washPeach
    val washSky = GlassColors.washSky
    val washSage = GlassColors.washSage

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to top,
                    0.55f to mid,
                    1.0f to bot
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val r = maxOf(w, h) * 0.75f

            // Subtle warm apricot wash upper-right
            val ur = Offset(w * 0.92f, h * 0.14f)
            drawCircle(
                brush = Brush.radialGradient(listOf(washPeach, washPeach.copy(0f)), ur, r * 0.85f),
                radius = r * 0.85f,
                center = ur
            )

            // Whisper sage tint mid-right behind frosted cards
            val mr = Offset(w * 0.80f, h * 0.56f)
            drawCircle(
                brush = Brush.radialGradient(listOf(washSage, washSage.copy(0f)), mr, r * 0.70f),
                radius = r * 0.70f,
                center = mr
            )

            // Soft sky mist wash bottom-left behind floating nav capsule
            val bl = Offset(w * 0.22f, h * 0.92f)
            drawCircle(
                brush = Brush.radialGradient(listOf(washSky, washSky.copy(0f)), bl, r * 0.95f),
                radius = r * 0.95f,
                center = bl
            )
        }
        content()
    }
}
