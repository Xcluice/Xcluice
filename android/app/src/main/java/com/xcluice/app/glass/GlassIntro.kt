package com.xcluice.app.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
        delay(1000)
        onDone()
    }
    val sc by animateFloatAsState(if (shown) 1f else 0.92f, tween(500, easing = LiquidEase), label = "sc")
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(420, easing = LiquidEase), label = "al")

    GlassBackdrop {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc; this.alpha = alpha }
            ) {
                Box(
                    Modifier
                        .size(82.dp)
                        .liquidGlass(shape = RoundedCornerShape(26.dp), strong = true, elevation = 5.dp)
                        .background(GlassColors.blueSoft, RoundedCornerShape(26.dp))
                        .border(0.6.dp, GlassColors.accentBorder, RoundedCornerShape(26.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    GlassText("X", 38.sp, FontWeight.Bold, GlassColors.blue, serif = true)
                }
                Spacer(Modifier.height(18.dp))
                GlassKicker("Community · Notes · Chat")
                Spacer(Modifier.height(4.dp))
                GlassText("Xcluice", 30.sp, FontWeight.Bold, GlassColors.text, serif = true)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(GlassColors.blue))
                    Box(Modifier.size(7.dp).clip(CircleShape).background(GlassColors.green))
                    Box(Modifier.size(7.dp).clip(CircleShape).background(GlassColors.coral))
                }
                Spacer(Modifier.height(22.dp))
                GlassSpinner(size = 20.dp, stroke = 2.dp, color = GlassColors.blue)
            }
        }
    }
}
