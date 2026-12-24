package com.xcluice.app.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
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
        delay(1050)
        onDone()
    }
    val sc by animateFloatAsState(if (shown) 1f else 0.92f, tween(520, easing = LiquidEase), label = "sc")
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(450, easing = LiquidEase), label = "al")

    GlassBackdrop {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc; this.alpha = alpha }
            ) {
                Box(
                    Modifier
                        .size(84.dp)
                        .liquidGlass(shape = RoundedCornerShape(26.dp), strong = true, elevation = 6.dp)
                        .background(GlassColors.accentSoft, RoundedCornerShape(26.dp))
                        .border(0.5.dp, GlassColors.accentBorder, RoundedCornerShape(26.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    GlassText("X", 40.sp, FontWeight.SemiBold, GlassColors.accent)
                }
                Spacer(Modifier.height(20.dp))
                GlassText("Xcluice", 28.sp, FontWeight.SemiBold, GlassColors.text)
                Spacer(Modifier.height(4.dp))
                GlassText("Feed · Stories · Chat", 13.5.sp, FontWeight.Normal, GlassColors.textSub)
                Spacer(Modifier.height(26.dp))
                GlassSpinner(size = 20.dp, stroke = 2.dp, color = GlassColors.accent)
            }
        }
    }
}
