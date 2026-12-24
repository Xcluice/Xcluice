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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xcluice.app.glass.GlassAuthScreen
import com.xcluice.app.glass.GlassBackdrop
import com.xcluice.app.glass.GlassBottomNav
import com.xcluice.app.glass.GlassChatTab
import com.xcluice.app.glass.GlassColors
import com.xcluice.app.glass.GlassConfirmHost
import com.xcluice.app.glass.GlassEditProfileSheet
import com.xcluice.app.glass.GlassFeedTab
import com.xcluice.app.glass.GlassIntro
import com.xcluice.app.glass.GlassPill
import com.xcluice.app.glass.GlassPostSheet
import com.xcluice.app.glass.GlassPostViewer
import com.xcluice.app.glass.GlassProfileOverlay
import com.xcluice.app.glass.GlassProfileTab
import com.xcluice.app.glass.GlassStoryComposer
import com.xcluice.app.glass.GlassStoryViewer
import com.xcluice.app.glass.GlassText
import com.xcluice.app.glass.GlassTheme
import com.xcluice.app.glass.GlassUpdateBanner
import com.xcluice.app.glass.GlassUpdateGate
import com.xcluice.app.glass.GlassUploadBanner
import com.xcluice.app.glass.LiquidEase
import com.xcluice.app.state.App

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        App.foreground = true
        App.onOpen()
    }

    override fun onStop() {
        super.onStop()
        App.foreground = false
    }

    @android.annotation.SuppressLint("BatteryLife")
    private fun askBatteryExemption() {
        val pm = getSystemService(android.os.PowerManager::class.java) ?: return
        val sp = getSharedPreferences("xcluice_ui", MODE_PRIVATE)
        if (App.fcmConfirmed() || pm.isIgnoringBatteryOptimizations(packageName) || sp.getBoolean("batt_asked", false)) return
        sp.edit().putBoolean("batt_asked", true).apply()
        runCatching {
            startActivity(
                android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(android.net.Uri.parse("package:$packageName"))
            )
        }
    }

    override fun onNewIntent(i: android.content.Intent) {
        super.onNewIntent(i)
        if (i.hasExtra("tab")) App.tab = i.getIntExtra("tab", 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GlassTheme.init(this)
        val initialStyle = if (GlassTheme.dark) {
            SystemBarStyle.dark(AColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = initialStyle, navigationBarStyle = initialStyle)
        com.xcluice.app.data.Notifier.setup(applicationContext)
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 11)
        }
        App.tab = intent?.getIntExtra("tab", App.tab) ?: App.tab
        if (App.user != null) com.xcluice.app.data.Push.start(applicationContext)
        askBatteryExemption()
        window.decorView.layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR
        setContent {
            val useDarkBars = GlassTheme.dark || App.viewing != null || App.storyQueue != null || App.storyDraft != null
            androidx.compose.runtime.LaunchedEffect(useDarkBars) {
                val style = if (useDarkBars) {
                    SystemBarStyle.dark(AColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                XcluiceGlassRoot()
            }
        }
    }
}

@Composable
private fun XcluiceGlassRoot() {
    Box(Modifier.fillMaxSize()) {
        val stage = when {
            !App.introDone -> 0
            App.user == null && !App.guest -> 1
            else -> 2
        }
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                (fadeIn(tween(380)) + scaleIn(tween(380, easing = LiquidEase), 0.96f)) togetherWith fadeOut(tween(220))
            },
            label = "stage"
        ) { s ->
            when (s) {
                0 -> GlassIntro { App.introDone = true }
                1 -> GlassAuthScreen()
                else -> GlassMainShell()
            }
        }
        AnimatedVisibility(
            visible = App.updateRequired,
            enter = fadeIn(tween(240)) + scaleIn(tween(300, easing = LiquidEase), 0.95f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), 0.96f),
            modifier = Modifier.fillMaxSize().zIndex(50f)
        ) {
            GlassUpdateGate()
        }
        GlassUpdateBanner(Modifier.align(Alignment.TopCenter).zIndex(40f))
        GlassToast()
    }
}

@Composable
private fun GlassMainShell() {
    GlassBackdrop {
        Box(Modifier.fillMaxSize()) {
            val visited = remember { mutableStateListOf(App.tab) }
            val tabHistory = remember { mutableStateListOf<Int>() }
            var prevTab by remember { mutableStateOf(App.tab) }
            var poppingTab by remember { mutableStateOf(false) }

            if (App.tab !in visited) visited.add(App.tab)
            androidx.compose.runtime.LaunchedEffect(App.tab) {
                if (poppingTab) {
                    poppingTab = false
                } else if (App.tab != prevTab) {
                    tabHistory.remove(prevTab)
                    tabHistory.add(prevTab)
                }
                prevTab = App.tab
            }

            fun selectTab(next: Int) {
                if (next == App.tab) return
                if (next == 0) {
                    tabHistory.clear()
                    poppingTab = true
                }
                App.tab = next
            }

            val noOverlayOpen = App.profile == null && App.viewing == null && !App.composing &&
                !App.editingProfile && App.storyQueue == null && App.storyDraft == null &&
                App.confirm == null && !(App.tab == 1 && App.thread != null)

            androidx.activity.compose.BackHandler(enabled = noOverlayOpen && (tabHistory.isNotEmpty() || App.tab != 0)) {
                poppingTab = true
                App.tab = if (tabHistory.isNotEmpty()) tabHistory.removeAt(tabHistory.lastIndex) else 0
            }

            for (i in 0..2) {
                if (i !in visited) continue
                val active = App.tab == i
                val p by animateFloatAsState(if (active) 1f else 0f, tween(240, easing = LiquidEase), label = "tab$i")
                val shiftDir = if (i < App.tab) -1f else if (i > App.tab) 1f else 0f
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(if (active) 0f else -1f)
                        .graphicsLayer {
                            alpha = p
                            val sc = 0.97f + 0.03f * p
                            scaleX = sc; scaleY = sc
                            translationX = shiftDir * (1f - p) * 20.dp.toPx()
                        }
                ) {
                    when (i) {
                        0 -> GlassFeedTab()
                        1 -> GlassChatTab()
                        else -> GlassProfileTab()
                    }
                }
            }

            val hideBar = App.tab == 1 && App.thread != null
            val barOff by animateDpAsState(if (hideBar) 180.dp else 0.dp, spring(0.84f, 400f), label = "navOff")
            GlassBottomNav(
                onSelectTab = { selectTab(it) },
                modifier = Modifier.align(Alignment.BottomCenter).offset(y = barOff)
            )

            GlassProfileOverlay()
            GlassPostViewer()
            GlassPostSheet()
            GlassEditProfileSheet()
            GlassStoryViewer()
            GlassStoryComposer()
            Box(Modifier.fillMaxSize().zIndex(55f)) {
                GlassConfirmHost()
            }
            GlassUploadBanner(Modifier.align(Alignment.TopCenter).zIndex(35f))
        }
    }
}

@Composable
private fun GlassToast() {
    val m = App.toastMsg
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 14.dp, start = 18.dp, end = 18.dp)
            .zIndex(60f),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = m != null,
            enter = slideInVertically(tween(280, easing = LiquidEase)) { -it * 2 } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(200)) { -it * 2 } + fadeOut(tween(140))
        ) {
            var last by remember { mutableStateOf("") }
            if (m != null) last = m
            GlassPill(
                strong = true,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp)
            ) {
                GlassText(last, 13.5.sp, FontWeight.SemiBold, GlassColors.text)
            }
        }
    }
}
