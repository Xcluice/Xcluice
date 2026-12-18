package com.xcluice.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.SimpleColorFilter
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.model.KeyPath
import com.xcluice.app.R
import com.xcluice.app.state.App
import kotlinx.coroutines.launch

private class TabItem(val label: String, val raw: Int)

private val TABS = listOf(
    TabItem("Feed", R.raw.tab_news),
    TabItem("Chats", R.raw.tab_chats),
    TabItem("Settings", R.raw.tab_settings)
)

private val Selected = TgBlue
private val Unselected = Color(0xFFFFFFFF).copy(alpha = 0.72f)

/**
 * Port of Telegram's MainTabsLayout / GlassTabView: a floating pill (56dp, 8dp margin, 28dp radius,
 * max 328dp wide), Lottie 24dp icons with 12sp bold labels, a rounded selector (0.09 alpha) that follows
 * the finger and settles with a low-bouncy spring (stiffness 1500, damping 0.75).
 */
@Composable
fun BottomBar(modifier: Modifier = Modifier) {
    val d = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp), contentAlignment = Alignment.BottomCenter) {
        val pillW = minOf(maxWidth, 328.dp)
        val inner = pillW - 8.dp
        val tabW = inner / TABS.size
        val tabWpx = with(d) { tabW.toPx() }
        val scope = rememberCoroutineScope()
        val sel = remember { Animatable(App.tab * tabWpx) }
        val scale = remember { Animatable(1f) }
        var dragging by remember { androidx.compose.runtime.mutableStateOf(false) }

        LaunchedEffect(App.tab, tabWpx) {
            if (!dragging) sel.animateTo(App.tab * tabWpx, spring(0.75f, 1500f))
        }

        Box(
            Modifier.width(pillW).height(56.dp)
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                .shadow(14.dp, RoundedCornerShape(28.dp), clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(RoundedCornerShape(28.dp))
                .background(TgDialog.copy(alpha = 0.94f))
                .border(0.5.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(28.dp))
                .pointerInput(tabWpx) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true; scope.launch { scale.animateTo(1.04f, spring(0.25f, 250f)) } },
                        onDragEnd = {
                            dragging = false
                            val i = (sel.value / tabWpx + 0.5f).toInt().coerceIn(0, TABS.size - 1)
                            App.tab = i
                            scope.launch { scale.animateTo(1f, spring(0.25f, 250f)) }
                            scope.launch { sel.animateTo(i * tabWpx, spring(0.75f, 1500f)) }
                        },
                        onDragCancel = {
                            dragging = false
                            scope.launch { scale.animateTo(1f, spring(0.25f, 250f)) }
                            scope.launch { sel.animateTo(App.tab * tabWpx, spring(0.75f, 1500f)) }
                        }
                    ) { _, dx ->
                        scope.launch { sel.snapTo((sel.value + dx).coerceIn(0f, (TABS.size - 1) * tabWpx)) }
                    }
                }
        ) {
            // selector
            Box(
                Modifier.padding(4.dp).offset { androidx.compose.ui.unit.IntOffset(sel.value.toInt(), 0) }
                    .width(tabW).fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp)).background(Selected.copy(alpha = 0.09f))
            )
            Row(Modifier.padding(4.dp).fillMaxWidth().fillMaxHeight()) {
                TABS.forEachIndexed { i, tab ->
                    val on = if (dragging) (sel.value / tabWpx + 0.5f).toInt() == i else App.tab == i
                    TabCell(tab, on, Modifier.width(tabW).fillMaxHeight()) { App.tab = i }
                }
            }
        }
    }
}

@Composable
private fun TabCell(tab: TabItem, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint by animateColorAsState(if (on) Selected else Unselected, tween(320, easing = androidx.compose.animation.core.LinearOutSlowInEasing), label = "tint")
    val comp by rememberLottieComposition(LottieCompositionSpec.RawRes(tab.raw))
    val progress = remember { Animatable(if (on) 1f else 0f) }
    LaunchedEffect(on) { progress.animateTo(if (on) 1f else 0f, tween(if (on) 700 else 350, easing = FastOutSlowInEasing)) }
    val props = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(LottieProperty.COLOR_FILTER, SimpleColorFilter(tint.toArgb()), "**")
    )
    Column(
        modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .semantics { role = Role.Tab; selected = on },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        androidx.compose.foundation.layout.Spacer(Modifier.height(4.dp))
        LottieAnimation(comp, { progress.value }, Modifier.size(24.dp), dynamicProperties = props)
        androidx.compose.foundation.layout.Spacer(Modifier.height(0.33.dp))
        T(tab.label, 12.sp, if (on) FontWeight.ExtraBold else FontWeight.Bold, tint, maxLines = 1)
    }
}
