package com.xcluice.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.SimpleColorFilter
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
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
 * 1:1 port of Telegram's MainTabsLayout / GlassTabView:
 * floating pill (56dp, 8dp margin, 28dp radius, max 328dp wide), Lottie 24dp icons with 12sp bold labels,
 * rounded selector (0.09 alpha) that tracks drag and settles with spring(0.75, 1500), plus unread chat counter badge.
 */
@Composable
fun BottomBar(modifier: Modifier = Modifier) {
    val d = LocalDensity.current
    val me = App.user
    val unreadChats = remember(me?.id, App.messages, App.readMap, App.blocked, App.blockedBy) {
        if (me == null) 0
        else {
            val latest = HashMap<String, Long>()
            for (m in App.messages) {
                if (App.isBlockedMsg(m)) continue
                if (m.toUid == me.id && m.uid != me.id) {
                    val prev = latest[m.uid] ?: 0L
                    if (m.createdMs > prev) latest[m.uid] = m.createdMs
                }
            }
            latest.count { (uid, ts) -> uid !in App.blocked && uid !in App.blockedBy && ts > (App.readMap[uid] ?: 0L) }
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp), contentAlignment = Alignment.BottomCenter) {
        val pillW = minOf(maxWidth, 328.dp)
        val inner = pillW - 8.dp
        val tabW = inner / TABS.size
        val tabWpx = with(d) { tabW.toPx() }
        val scope = rememberCoroutineScope()
        val sel = remember { Animatable(App.tab * tabWpx) }
        val scale = remember { Animatable(1f) }
        var dragging by remember { mutableStateOf(false) }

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
            Box(
                Modifier.padding(4.dp).offset { IntOffset(sel.value.toInt(), 0) }
                    .width(tabW).fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp)).background(Selected.copy(alpha = 0.11f))
            )
            Row(Modifier.padding(4.dp).fillMaxWidth().fillMaxHeight()) {
                TABS.forEachIndexed { i, tab ->
                    val on = if (dragging) (sel.value / tabWpx + 0.5f).toInt() == i else App.tab == i
                    val badge = if (i == 1) unreadChats else 0
                    TabCell(tab, on, badge, Modifier.width(tabW).fillMaxHeight()) { App.tab = i }
                }
            }
        }
    }
}

@Composable
private fun TabCell(tab: TabItem, on: Boolean, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    val tint by animateColorAsState(if (on) Selected else Unselected, tween(320, easing = LinearOutSlowInEasing), label = "tint")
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
        Spacer(Modifier.height(4.dp))
        Box(contentAlignment = Alignment.TopEnd) {
            LottieAnimation(comp, { progress.value }, Modifier.size(24.dp), dynamicProperties = props)
            AnimatedVisibility(
                visible = badge > 0,
                enter = scaleIn(spring(0.55f, 600f)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier.offset(x = 8.dp, y = (-2).dp)
            ) {
                Box(
                    Modifier.widthIn(min = 16.dp).height(16.dp)
                        .clip(CircleShape).background(TgBadge)
                        .border(1.5.dp, TgDialog, CircleShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    T(if (badge > 99) "99+" else badge.toString(), 9.5f.sp, FontWeight.Bold, Color.White, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(0.33.dp))
        T(tab.label, 12.sp, if (on) FontWeight.ExtraBold else FontWeight.Bold, tint, maxLines = 1)
    }
}
