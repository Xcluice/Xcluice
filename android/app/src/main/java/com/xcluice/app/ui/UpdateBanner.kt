package com.xcluice.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.state.App

@Composable
fun UpdateBanner(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    AnimatedVisibility(
        visible = App.newBuild > 0 && !App.newBuildDismissed && !App.updateRequired,
        enter = slideInVertically(tween(340, easing = OutExpo)) { -it } + fadeIn(tween(260)),
        exit = slideOutVertically(tween(240)) { -it } + fadeOut(tween(200)),
        modifier = modifier
    ) {
        Row(
            Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp)).background(TgDialog)
                .border(0.5.dp, Hair, RoundedCornerShape(12.dp))
                .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f)) {
                T("Update Available", 14.5f.sp, FontWeight.SemiBold, TgText)
                T("A newer version of Xcluice is ready", 12.5f.sp, color = TgSub)
            }
            Box(Modifier.pressable(true, 0.92f) { App.dismissNewBuild() }.clip(RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 8.dp)) {
                T("Later", 13.5f.sp, FontWeight.SemiBold, TgSub)
            }
            Box(
                Modifier.pressable(true, 0.92f) { com.xcluice.app.data.Updater.start(ctx, App.newBuildUrl()) }
                    .clip(RoundedCornerShape(8.dp)).background(TgBlue).padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                T("Update", 13.5f.sp, FontWeight.SemiBold, Color.White)
            }
        }
    }
}
