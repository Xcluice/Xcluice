package com.xcluice.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.state.App

@Composable
fun UpdateGate() {
    val ctx = LocalContext.current
    BackHandler(true) { }
    val t = rememberInfiniteTransition(label = "upd")
    val pulse by t.animateFloat(0.94f, 1.06f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")
    val fade by animateFloatAsState(1f, tween(380), label = "f")
    Column(
        Modifier.fillMaxSize().background(TgBg).blockTouches().alpha(fade).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(88.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }.clip(CircleShape).background(TgBlue), contentAlignment = Alignment.Center) {
            Glyph(G.SEND, 38.dp, Color.White, filled = true)
        }
        Spacer(Modifier.height(24.dp))
        T("Update Required", 23.sp, FontWeight.SemiBold, TgText, align = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        T(App.updateMsg.ifBlank { "A new version of Xcluice is required to continue." }, 15.sp, color = TgSub, align = TextAlign.Center, lineHeight = 22.sp)
        if (App.updateNotes.isNotBlank()) {
            Spacer(Modifier.height(20.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TgIn).border(0.5.dp, Hair, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                T("What's New", 13.sp, FontWeight.SemiBold, TgBlueHeader)
                T(App.updateNotes, 14.sp, color = Soft, lineHeight = 20.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        val pr = com.xcluice.app.data.Updater.progress
        if (pr in 0f..0.995f) {
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(TgDialogGray)) {
                Box(Modifier.fillMaxWidth(pr).fillMaxHeight().clip(CircleShape).background(TgBlue))
            }
            Spacer(Modifier.height(10.dp))
            T("Downloading ${(pr * 100).toInt()}%", 13.5f.sp, color = TgBlueText)
        } else {
            BtnWhite(if (pr >= 2f) "Install Update" else "Update Now", Modifier.fillMaxWidth()) {
                if (pr >= 2f) com.xcluice.app.data.Updater.reinstall(ctx) else com.xcluice.app.data.Updater.start(ctx, App.updateUrl)
            }
        }
        com.xcluice.app.data.Updater.error?.let { Spacer(Modifier.height(12.dp)); T(it, 12.5f.sp, color = TgRed, align = TextAlign.Center) }
    }
}
