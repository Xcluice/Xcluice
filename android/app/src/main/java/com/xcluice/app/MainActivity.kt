package com.xcluice.app

import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xcluice.app.state.App
import com.xcluice.app.tg.TgTheme
import com.xcluice.app.ui.AuthScreen
import com.xcluice.app.ui.ChatTab
import com.xcluice.app.ui.ConfirmHost
import com.xcluice.app.ui.EditProfileSheet
import com.xcluice.app.ui.FeedTab
import com.xcluice.app.ui.Hair
import com.xcluice.app.ui.Intro
import com.xcluice.app.ui.OutExpo
import com.xcluice.app.ui.PostSheet
import com.xcluice.app.ui.PostViewer
import com.xcluice.app.ui.ProfileTab
import com.xcluice.app.ui.StoryComposer
import com.xcluice.app.ui.StoryViewer
import com.xcluice.app.ui.T
import com.xcluice.app.ui.TgBg
import com.xcluice.app.ui.TgDialog
import com.xcluice.app.ui.TgText

class MainActivity : ComponentActivity() {
    override fun onStart() { super.onStart(); App.foreground = true; App.onOpen() }
    override fun onStop() { super.onStop(); App.foreground = false }

    @android.annotation.SuppressLint("BatteryLife")
    private fun askBatteryExemption() {
        val pm = getSystemService(android.os.PowerManager::class.java) ?: return
        val sp = getSharedPreferences("xcluice_ui", MODE_PRIVATE)
        if (App.fcmConfirmed() || pm.isIgnoringBatteryOptimizations(packageName) || sp.getBoolean("batt_asked", false)) return
        sp.edit().putBoolean("batt_asked", true).apply()
        runCatching {
            startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(android.net.Uri.parse("package:$packageName")))
        }
    }

    override fun onNewIntent(i: android.content.Intent) { super.onNewIntent(i); if (i.hasExtra("tab")) App.tab = i.getIntExtra("tab", 0) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        TgTheme.init(this)
        com.xcluice.app.data.Notifier.setup(applicationContext)
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 11)
        App.tab = intent?.getIntExtra("tab", App.tab) ?: App.tab
        if (App.user != null) com.xcluice.app.data.Push.start(applicationContext)
        askBatteryExemption()
        window.decorView.layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR
        setContent { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) { Root() } }
    }
}

@Composable
private fun Root() {
    Box(Modifier.fillMaxSize().background(TgBg)) {
        val stage = when {
            !App.introDone -> 0
            App.user == null && !App.guest -> 1
            else -> 2
        }
        AnimatedContent(
            targetState = stage,
            transitionSpec = { (fadeIn(tween(360)) + scaleIn(tween(360, easing = OutExpo), 0.97f)) togetherWith fadeOut(tween(220)) },
            label = "stage"
        ) { s ->
            when (s) {
                0 -> Intro { App.introDone = true }
                1 -> AuthScreen()
                else -> MainShell()
            }
        }
        AnimatedVisibility(
            visible = App.updateRequired,
            enter = fadeIn(tween(240)) + scaleIn(tween(300, easing = OutExpo), 0.95f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), 0.96f),
            modifier = Modifier.fillMaxSize().zIndex(50f)
        ) {
            com.xcluice.app.ui.UpdateGate()
        }
        com.xcluice.app.ui.UpdateBanner(Modifier.align(Alignment.TopCenter).zIndex(40f))
        Toast()
    }
}

@Composable
private fun MainShell() {
    Box(Modifier.fillMaxSize().background(TgBg)) {
        val visited = remember { androidx.compose.runtime.mutableStateListOf(App.tab) }
        if (App.tab !in visited) visited.add(App.tab)
        for (i in 0..2) {
            if (i !in visited) continue
            val active = App.tab == i
            val p by animateFloatAsState(if (active) 1f else 0f, tween(240, easing = OutExpo), label = "tab$i")
            val shiftDir = if (i < App.tab) -1f else if (i > App.tab) 1f else 0f
            Box(
                Modifier.fillMaxSize()
                    .zIndex(if (active) 0f else -1f)
                    .graphicsLayer {
                        alpha = p
                        val sc = 0.98f + 0.02f * p
                        scaleX = sc; scaleY = sc
                        translationX = shiftDir * (1f - p) * 20.dp.toPx()
                    }
            ) {
                when (i) { 0 -> FeedTab(); 1 -> ChatTab(); else -> ProfileTab() }
            }
        }
        ShellBar(Modifier.align(Alignment.BottomCenter))
        com.xcluice.app.ui.ProfileOverlay()
        PostViewer()
        EditProfileSheet()
        PostSheet()
        StoryComposer()
        StoryViewer()
        ConfirmHost()
        com.xcluice.app.ui.UploadBanner()
    }
}

@Composable
private fun ShellBar(modifier: Modifier) {
    val hide = App.tab == 1 && App.thread != null
    val off by animateDpAsState(if (hide) 180.dp else 0.dp, spring(0.8f, 400f), label = "bar")
    com.xcluice.app.ui.BottomBar(modifier.offset(y = off))
}

@Composable
private fun Toast() {
    val m = App.toastMsg
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 12.dp, start = 16.dp, end = 16.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            m != null,
            enter = slideInVertically(tween(280, easing = OutExpo)) { -it * 2 } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(200)) { -it * 2 } + fadeOut(tween(140))
        ) {
            var last by remember { mutableStateOf("") }
            if (m != null) last = m
            Box(
                Modifier
                    .shadow(8.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(TgDialog)
                    .border(0.5.dp, Hair, RoundedCornerShape(10.dp))
                    .padding(horizontal = 18.dp, vertical = 11.dp)
            ) {
                T(last, 14.sp, FontWeight.Medium, TgText)
            }
        }
    }
}
