package com.xcluice.app.glass

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.xcluice.app.data.NearbyChat
import com.xcluice.app.data.NearbyChat.Link
import com.xcluice.app.state.App

private fun nearbyPermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT <= 32) {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    if (Build.VERSION.SDK_INT >= 31) {
        add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
        add(Manifest.permission.BLUETOOTH_SCAN)
    }
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.NEARBY_WIFI_DEVICES)
}.toTypedArray()

@Composable
fun XNearbyOverlay() {
    AnimatedVisibility(
        visible = App.nearbyOpen,
        enter = slideInHorizontally(spring(0.88f, 320f)) { it } + fadeIn(),
        exit = slideOutHorizontally(tween(260, easing = LiquidEase)) { it } + fadeOut(),
        modifier = Modifier.fillMaxSize().zIndex(13f)
    ) {
        GlassBackdrop(Modifier.clickable(remember { MutableInteractionSource() }, null) {}) { NearbyScreen() }
    }
}

@Composable
private fun NearbyScreen() {
    val ctx = LocalContext.current
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    var openPeer by remember { mutableStateOf<String?>(null) }
    var granted by remember {
        mutableStateOf(nearbyPermissions().all { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED })
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        granted = r.values.all { it }
    }
    val myName = App.user?.displayName?.takeIf { it.isNotBlank() } ?: Build.MODEL

    LaunchedEffect(Unit) { if (!granted) ask.launch(nearbyPermissions()) }
    // Search only while this screen is visible, to save battery.
    DisposableEffect(granted, owner) {
        val watch = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_STOP) NearbyChat.stop()
            if (e == Lifecycle.Event.ON_START && granted) NearbyChat.start(ctx, myName)
        }
        owner.lifecycle.addObserver(watch)
        if (granted) NearbyChat.start(ctx, myName)
        view.keepScreenOn = true
        onDispose {
            owner.lifecycle.removeObserver(watch)
            view.keepScreenOn = false
            NearbyChat.stop()
        }
    }

    val peer = openPeer?.let { NearbyChat.peers[it] }
    BackHandler { if (peer != null) openPeer = null else App.nearbyOpen = false }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassCircleButton(Icons.Rounded.ArrowBack, size = 38.dp, iconSize = 20.dp, onClick = { if (peer != null) openPeer = null else App.nearbyOpen = false })
            Spacer(Modifier.width(10.dp))
            Column {
                GlassText(peer?.name ?: "Nearby chat", 17.sp, FontWeight.Medium, maxLines = 1)
                GlassText(
                    if (peer == null) "No internet needed" else if (peer.link == Link.CONNECTED) "connected" else "connecting…",
                    11.sp, FontWeight.Bold, GlassColors.textMuted
                )
            }
        }
        if (peer != null) NearbyThread(peer) else {
            Radar(Modifier.fillMaxWidth().height(170.dp), NearbyChat.running)
            val note = NearbyChat.problem
                ?: if (!granted) "Allow the permissions to find phones near you."
                else "Open Nearby chat on the other phone too. Keep Bluetooth, Wi-Fi and Location on."
            GlassText(note, 12.sp, FontWeight.Bold, GlassColors.textMuted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 36.dp))
            if (!granted) Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                PinkButton("Allow") { ask.launch(nearbyPermissions()) }
            }
            Spacer(Modifier.height(14.dp))
            val list = NearbyChat.peers.values.sortedBy { it.name.lowercase() }
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                items(list, key = { it.endpoint }) { p ->
                    val pop = remember { Animatable(0.8f) }
                    LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.5f, 350f)) }
                    Column(
                        Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }.fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp)).background(GlassColors.tile)
                            .clickable { if (p.link == Link.CONNECTED) openPeer = p.endpoint else if (p.link == Link.FOUND) NearbyChat.connect(p.endpoint) }
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassAvatar(url = null, fallbackKey = p.name, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                GlassText(p.name, 14.sp, FontWeight.Medium, maxLines = 1)
                                GlassText(
                                    when (p.link) {
                                        Link.FOUND -> "Tap to connect"
                                        Link.CONNECTING -> "Waiting…"
                                        Link.ASKING -> "Check the code: ${p.code}"
                                        Link.CONNECTED -> "Connected. Tap to chat"
                                    },
                                    12.sp, FontWeight.Bold,
                                    if (p.link == Link.FOUND) GlassColors.textMuted else GlassColors.blueInk
                                )
                            }
                        }
                        if (p.link == Link.ASKING) {
                            GlassText("Accept only if both phones show ${p.code}.", 11.sp, FontWeight.Bold, GlassColors.textMuted, modifier = Modifier.padding(top = 8.dp))
                            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PinkButton("Accept") { NearbyChat.answer(p.endpoint, true) }
                                GlassPill(onClick = { NearbyChat.answer(p.endpoint, false) }) { GlassText("Decline", 12.sp, FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinkButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.height(34.dp).glassPress(scaleTo = 0.93f, onClick = onClick).background(GlassColors.blue).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) { GlassText(label, 12.5.sp, FontWeight.Bold, androidx.compose.ui.graphics.Color.White) }
}

/** Rings spreading out from the centre while searching. */
@Composable
private fun Radar(modifier: Modifier, active: Boolean) {
    val t = rememberInfiniteTransition(label = "radar")
    val x by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "x")
    val pink = GlassColors.blue
    Box(modifier, contentAlignment = Alignment.Center) {
        if (active) Canvas(Modifier.fillMaxSize()) {
            repeat(3) { i ->
                val k = (x + i / 3f) % 1f
                drawCircle(pink.copy(alpha = (1f - k) * 0.6f), radius = 28.dp.toPx() + k * 56.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            }
        }
        Box(Modifier.size(56.dp).clip(CircleShape).background(GlassColors.blue), contentAlignment = Alignment.Center) {
            GlassIcon(Icons.Rounded.WifiTethering, androidx.compose.ui.graphics.Color.White, 28.dp)
        }
    }
}

@Composable
private fun ColumnScope.NearbyThread(peer: NearbyChat.Peer) {
    var draft by remember(peer.endpoint) { mutableStateOf("") }
    val messages = NearbyChat.history[peer.key].orEmpty()
    val state = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) state.animateScrollToItem(messages.size - 1) }
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        state = state,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        items(messages, key = { it.id }) { m ->
            val a = remember { Animatable(0f) }
            LaunchedEffect(Unit) { a.animateTo(1f, spring(0.7f, 400f)) }
            Box(Modifier.fillMaxWidth(), contentAlignment = if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                Column(
                    Modifier.graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1f - a.value) * 24.dp.toPx() }
                        .widthIn(max = 280.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (m.mine) GlassColors.bubbleOut else GlassColors.bubbleIn)
                        .padding(horizontal = 13.dp, vertical = 8.dp)
                ) {
                    GlassText(m.text, 14.sp, FontWeight.Normal, if (m.mine) GlassColors.bubbleOutText else GlassColors.bubbleInText)
                    if (m.mine && !m.sent) GlassText("not delivered yet", 9.5.sp, FontWeight.Bold, GlassColors.textMuted)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(GlassColors.field).padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (draft.isEmpty()) GlassText("Message", 14.sp, FontWeight.Medium, GlassColors.textMuted)
            BasicTextField(
                value = draft,
                onValueChange = { draft = it.take(NearbyChat.MAX_TEXT) },
                maxLines = 4,
                cursorBrush = SolidColor(GlassColors.accent),
                textStyle = TextStyle(color = GlassColors.text, fontSize = 14.sp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.width(8.dp))
        GlassCircleButton(Icons.Rounded.Send, size = 44.dp, iconSize = 19.dp, onClick = {
            if (peer.link == Link.CONNECTED && draft.isNotBlank()) { NearbyChat.send(peer.endpoint, draft); draft = "" }
        })
    }
}
