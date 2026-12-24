package com.xcluice.app.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.data.Updater
import com.xcluice.app.state.App

@Composable
fun GlassUpdateGate() {
    val ctx = LocalContext.current
    val p = Updater.progress
    val err = Updater.error
    val downloading = p in 0f..1f
    val ready = p >= 2f

    // Prevent dismissing mandatory update gate with back button
    BackHandler(enabled = true) {}

    GlassBackdrop {
        Box(
            Modifier
                .fillMaxSize()
                .background(GlassColors.scrim.copy(alpha = 0.22f))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                corner = 26.dp,
                strong = true,
                elevation = 12.dp,
                contentPadding = PaddingValues(24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(GlassColors.blueSoft)
                            .border(0.5.dp, GlassColors.accentBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassIcon(Icons.Rounded.SystemUpdate, GlassColors.blue, 27.dp)
                    }
                    Spacer(Modifier.height(14.dp))
                    GlassKicker("App Update")
                    Spacer(Modifier.height(4.dp))
                    GlassText(
                        if (App.newBuild > 0) "Build ${App.newBuild} Ready" else "Update Required",
                        21.sp,
                        FontWeight.Bold,
                        GlassColors.text,
                        align = TextAlign.Center,
                        serif = true
                    )
                    Spacer(Modifier.height(6.dp))
                    GlassText(
                        App.updateMsg.ifBlank { "A newer version of Xcluice is ready. Update now to continue." },
                        13.5.sp,
                        FontWeight.Normal,
                        GlassColors.textSub,
                        align = TextAlign.Center,
                        serif = true
                    )

                    if (App.updateNotes.isNotBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 150.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(GlassColors.surfaceSubtle)
                                .border(0.5.dp, GlassColors.hairline, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            GlassText(App.updateNotes, 12.5.sp, FontWeight.Normal, GlassColors.textSub, lineHeight = 18.sp)
                        }
                    }

                    if (downloading) {
                        Spacer(Modifier.height(16.dp))
                        GlassProgressBar(p)
                        Spacer(Modifier.height(6.dp))
                        GlassText(
                            Updater.status.ifBlank { "Downloading… ${(p * 100).toInt()}%" },
                            12.5.sp, FontWeight.Medium, GlassColors.blueInk
                        )
                    }

                    if (!err.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GlassColors.dangerSoft)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            GlassText(err, 12.5.sp, FontWeight.Medium, GlassColors.danger, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    GlassPrimaryButton(
                        text = when {
                            ready -> "Install Update"
                            downloading -> "Downloading…"
                            else -> "Download & Install"
                        },
                        icon = if (ready) Icons.Rounded.InstallMobile else Icons.Rounded.Download,
                        loading = downloading,
                        enabled = !downloading,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (ready) Updater.reinstall(ctx)
                            else Updater.start(ctx, App.updateUrl)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun GlassUpdateBanner(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val show = !App.updateRequired && App.newBuild > 0 && !App.newBuildDismissed
    AnimatedVisibility(
        visible = show,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier.statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            corner = 20.dp,
            strong = true,
            elevation = 6.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(GlassColors.blueSoft),
                    contentAlignment = Alignment.Center
                ) {
                    GlassIcon(Icons.Rounded.Download, GlassColors.blue, 17.dp)
                }
                Column(Modifier.weight(1f)) {
                    GlassText("Build ${App.newBuild} available", 13.5.sp, FontWeight.SemiBold, GlassColors.text)
                    GlassText("Tap to update Xcluice", 12.sp, FontWeight.Normal, GlassColors.textSub)
                }
                GlassPill(
                    tint = GlassColors.blueSoft,
                    borderColor = GlassColors.accentBorder,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    onClick = { Updater.start(ctx, App.newBuildUrl()) }
                ) {
                    GlassText("Update", 12.sp, FontWeight.SemiBold, GlassColors.blueInk)
                }
                GlassIcon(
                    Icons.Rounded.Close,
                    GlassColors.textMuted,
                    17.dp,
                    modifier = Modifier.clickable { App.dismissNewBuild() }.padding(4.dp)
                )
            }
        }
    }
}

@Composable
fun GlassUploadBanner(modifier: Modifier = Modifier) {
    val label = App.upLabel
    AnimatedVisibility(
        visible = label != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            corner = 20.dp,
            strong = true,
            elevation = 8.dp,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassSpinner(size = 15.dp, stroke = 2.dp, color = GlassColors.blue)
                    Spacer(Modifier.width(10.dp))
                    GlassText(label ?: "", 13.5.sp, FontWeight.Medium, GlassColors.text, modifier = Modifier.weight(1f))
                    GlassText("${(App.upFrac * 100).toInt()}%", 12.sp, FontWeight.SemiBold, GlassColors.blueInk)
                }
                Spacer(Modifier.height(8.dp))
                GlassProgressBar(App.upFrac, height = 4.dp)
            }
        }
    }
}
