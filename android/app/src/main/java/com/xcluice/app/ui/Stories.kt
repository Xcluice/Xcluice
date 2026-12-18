package com.xcluice.app.ui

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.xcluice.app.data.Story
import com.xcluice.app.data.Who
import com.xcluice.app.data.agoShort
import com.xcluice.app.state.App
import com.xcluice.app.state.Posting
import kotlinx.coroutines.launch

@Composable
fun rememberStoryPicker(): () -> Unit {
    val l = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) App.storyDraft = u }
    return { if (App.user == null) App.toast("Sign in to add a story") else l.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
}

@Composable
fun StoryRing(uid: String?, size: Dp, content: @Composable () -> Unit) {
    val has = uid != null && App.storiesOf(uid).isNotEmpty()
    val unseen = has && App.hasUnseen(uid!!)
    val ringBrush = remember { Brush.linearGradient(listOf(TgStory1, TgStory2)) }
    Box(
        Modifier.size(size).then(
            when {
                unseen -> Modifier.border(2.5.dp, ringBrush, CircleShape)
                has -> Modifier.border(1.75.dp, TgBadgeMuted, CircleShape)
                else -> Modifier
            }
        ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun StoryTray() {
    val me = App.user ?: return
    val order = App.trayOrder()
    val pick = rememberStoryPicker()
    val others = order.filter { it != me.id }
    LazyRow(
        Modifier.fillMaxWidth().background(TgBar)
            .drawBehind { drawLine(TgDivider, Offset(0f, size.height), Offset(size.width, size.height), 0.75.dp.toPx()) }
            .padding(top = 4.dp, bottom = 10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "me") {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
                Box(Modifier.size(62.dp).pressable(true, 0.9f) {
                    if (App.storiesOf(me.id).isNotEmpty()) App.openStories(order, 0, 0) else pick()
                }, contentAlignment = Alignment.Center) {
                    StoryRing(me.id, 62.dp) { Avatar(me.avatarUrl, me.email, if (App.storiesOf(me.id).isEmpty()) 56.dp else 52.dp) }
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(21.dp).pressable(true, 0.82f) { pick() }
                            .clip(CircleShape).background(TgBlue).border(2.dp, TgBar, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Glyph(G.PLUS, 11.dp, Color.White, sw = 3.0f) }
                }
                Spacer(Modifier.height(4.dp))
                T("My Story", 11.5f.sp, FontWeight.Medium, TgName, maxLines = 1)
            }
        }
        itemsIndexed(others, key = { _, u -> u }) { _, uid ->
            val pr = App.resolve(Who("", "", null, uid))
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
                Box(Modifier.size(62.dp).pressable(true, 0.9f) { App.openStories(order, order.indexOf(uid), 0) }, contentAlignment = Alignment.Center) {
                    StoryRing(uid, 62.dp) { Avatar(pr.photo, pr.email.ifBlank { pr.name }, 52.dp) }
                }
                Spacer(Modifier.height(4.dp))
                T(pr.name.substringBefore(' '), 11.5f.sp, FontWeight.Medium, TgName, maxLines = 1)
            }
        }
    }
}

@Composable
fun StoryViewer() {
    val q = App.storyQueue
    BackHandler(q != null) { App.closeStories() }
    AnimatedVisibility(q != null, enter = fadeIn(tween(200)) + scaleIn(tween(280, easing = OutExpo), 0.92f), exit = fadeOut(tween(150)) + scaleOut(tween(180), 0.95f)) {
        val queue = App.storyQueue ?: return@AnimatedVisibility
        val uid = queue.getOrNull(App.storyU) ?: return@AnimatedVisibility
        val list = App.storiesOf(uid)
        if (list.isEmpty()) { LaunchedEffect(uid) { nextUser() }; return@AnimatedVisibility }
        val idx = App.storyI.coerceIn(0, list.size - 1)
        val s = list[idx]
        AnimatedContent(
            targetState = s.id,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
            label = "storyPage"
        ) { targetId ->
            val targetStory = list.firstOrNull { it.id == targetId } ?: s
            val targetIdx = list.indexOfFirst { it.id == targetId }.coerceAtLeast(0)
            StoryPage(uid, list, targetIdx, targetStory)
        }
    }
}

private fun nextUser() {
    val q = App.storyQueue ?: return
    if (App.storyU < q.size - 1) { App.storyU++; App.storyI = 0 } else App.closeStories()
}

private fun next(count: Int) { if (App.storyI < count - 1) App.storyI++ else nextUser() }
private fun prev() { if (App.storyI > 0) App.storyI-- else if (App.storyU > 0) { App.storyU--; App.storyI = 0 } }

@Composable
private fun StoryPage(uid: String, list: List<Story>, idx: Int, s: Story) {
    val me = App.user
    val pr = App.resolve(Who("", "", null, uid))
    val scope = rememberCoroutineScope()
    var paused by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var vv by remember { mutableStateOf<VideoView?>(null) }
    val dragY = remember { Animatable(0f) }
    val isVideo = s.kind == "video"
    LaunchedEffect(s.id) { App.markSeen(s.id) }
    LaunchedEffect(paused, vv) {
        if (isVideo) {
            runCatching {
                if (paused) vv?.pause() else if (ready) vv?.start()
                Unit
            }
        }
    }
    LaunchedEffect(s.id, ready) {
        if (!ready) return@LaunchedEffect
        var acc = 0L
        var lastT = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            if (!paused) acc += (now - lastT) / 1_000_000
            lastT = now
            val v = vv
            val dur = if (isVideo && v != null) runCatching { v.duration }.getOrDefault(0) else 0
            val pos = if (dur > 0 && v != null) runCatching { v.currentPosition }.getOrDefault(0) else 0
            val frac = if (dur > 0) pos.toFloat() / dur else acc / 5000f
            progress = frac.coerceIn(0f, 1f)
            if (frac >= 1f) { next(list.size); break }
        }
    }

    val dragFrac = (dragY.value / 420f).coerceIn(0f, 1f)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 1f - dragFrac * 0.5f))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { paused = true },
                    onDragEnd = {
                        paused = false
                        if (dragY.value > 160f) App.closeStories()
                        else scope.launch { dragY.animateTo(0f, spring(0.7f, Spring.StiffnessMedium)) }
                    },
                    onDragCancel = {
                        paused = false
                        scope.launch { dragY.animateTo(0f, spring(0.7f, Spring.StiffnessMedium)) }
                    },
                    onVerticalDrag = { _, d ->
                        val nextY = (dragY.value + d).coerceAtLeast(0f)
                        scope.launch { dragY.snapTo(nextY) }
                    }
                )
            }
            .pointerInput(s.id) {
                detectTapGestures(
                    onPress = { paused = true; tryAwaitRelease(); paused = false },
                    onTap = { o -> if (o.x < size.width * 0.34f) prev() else next(list.size) }
                )
            }
            .graphicsLayer {
                translationY = dragY.value
                val sc = 1f - dragFrac * 0.1f
                scaleX = sc; scaleY = sc
            }
    ) {
        if (isVideo) {
            AndroidView(
                factory = { c ->
                    VideoView(c).apply {
                        runCatching { setVideoURI(Uri.parse(s.mediaUrl)) }
                        setOnPreparedListener { runCatching { it.isLooping = false; ready = true; start() } }
                        setOnCompletionListener { next(list.size) }
                        setOnErrorListener { _, _, _ -> App.toast("Couldn't play this story"); next(list.size); true }
                        vv = this
                    }
                },
                modifier = Modifier.fillMaxSize().align(Alignment.Center),
                onRelease = { runCatching { it.stopPlayback() } }
            )
        } else {
            AsyncImage(s.mediaUrl, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(), onSuccess = { ready = true }, onError = { App.toast("Couldn't load this story"); next(list.size) })
        }
        if (!ready) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner(34.dp, TgBlue) }
        Box(Modifier.fillMaxWidth().height(120.dp).background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent))).align(Alignment.TopCenter))
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                list.forEachIndexed { i, _ ->
                    Box(Modifier.weight(1f).height(2.5f.dp).clip(CircleShape).background(Color(0x55FFFFFF))) {
                        val f = if (i < idx) 1f else if (i == idx) progress else 0f
                        Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(Color.White))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.weight(1f).pressable(true, 0.96f) { App.closeStories(); App.openProfile(Who(pr.name, pr.email, pr.photo, pr.id.ifBlank { uid })) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Avatar(pr.photo, pr.email.ifBlank { pr.name }, 36.dp)
                    Column {
                        T(if (me != null && uid == me.id) "My Story" else pr.name, 15.sp, FontWeight.SemiBold, maxLines = 1)
                        T(agoShort(s.createdMs), 12.sp, color = Color(0xCCFFFFFF))
                    }
                }
                if (me != null && uid == me.id) {
                    Box(Modifier.size(38.dp).pressable(true, 0.86f) {
                        paused = true
                        App.ask("Delete this story?", "Delete", true) {
                            App.deleteStory(s) { if (App.storiesOf(uid).isEmpty()) nextUser() }
                        }
                    }.clip(CircleShape), contentAlignment = Alignment.Center) { Glyph(G.TRASH, 20.dp, Color.White) }
                }
                Box(Modifier.size(38.dp).pressable(true, 0.86f) { App.closeStories() }.clip(CircleShape), contentAlignment = Alignment.Center) { Glyph(G.CLOSE, 20.dp, Color.White) }
            }
        }
        s.caption?.takeIf { it.isNotBlank() }?.let { c ->
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0x99000000)).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 18.dp)) {
                T(c, 16.sp, FontWeight.Medium, align = TextAlign.Center, modifier = Modifier.fillMaxWidth(), lineHeight = 22.sp)
            }
        }
    }
}

@Composable
fun StoryComposer() {
    val u = App.storyDraft
    var last by remember { mutableStateOf<Uri?>(null) }
    if (u != null) last = u
    BackHandler(u != null) { App.storyDraft = null }
    AnimatedVisibility(u != null, enter = fadeIn(tween(200)) + scaleIn(tween(280, easing = OutExpo), 0.94f), exit = fadeOut(tween(150)) + scaleOut(tween(150), 0.96f)) {
        val uri = last ?: return@AnimatedVisibility
        var caption by remember(uri) { mutableStateOf("") }
        var busy by remember(uri) { mutableStateOf(false) }
        val isVideo = remember(uri) { Posting.mimeOf(uri).startsWith("video/") }
        Column(Modifier.fillMaxSize().background(TgBg).blockTouches().navigationBarsPadding().imePadding()) {
            Row(
                Modifier.fillMaxWidth().background(TgBar).statusBarsPadding().height(54.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(40.dp).pressable(true, 0.86f) { App.storyDraft = null }.clip(CircleShape), contentAlignment = Alignment.Center) { Glyph(G.BACK, 22.dp, TgText) }
                Spacer(Modifier.width(8.dp))
                T("New Story", 19.sp, FontWeight.SemiBold, TgText, modifier = Modifier.weight(1f))
            }
            Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TgWallpaper), contentAlignment = Alignment.Center) {
                    if (isVideo) AndroidView(
                        factory = { c -> VideoView(c).apply { runCatching { setVideoURI(uri) }; setOnPreparedListener { runCatching { it.isLooping = true; start() } } } },
                        modifier = Modifier.fillMaxSize(), onRelease = { runCatching { it.stopPlayback() } }
                    ) else AsyncImage(uri, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                InputBox(caption, { caption = it }, "Add a caption…", maxLen = 200, minHeight = 48.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BtnGhost("Cancel", Modifier.weight(1f)) { App.storyDraft = null }
                    BtnWhite(if (busy) "Sharing…" else "Share Story", Modifier.weight(1f), enabled = !busy) {
                        busy = true
                        App.shareStory(uri, caption) { ok -> busy = false; if (ok) App.storyDraft = null }
                    }
                }
            }
        }
    }
}
