package com.xcluice.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xcluice.app.data.FileType
import com.xcluice.app.data.Post
import com.xcluice.app.data.Who
import com.xcluice.app.data.agoShort
import com.xcluice.app.data.hostOf
import com.xcluice.app.data.isImageUrl
import com.xcluice.app.data.isLinkUrl
import com.xcluice.app.state.App
import kotlinx.coroutines.launch

fun num(n: Long): String = when {
    n >= 1_000_000 -> String.format("%.1f", n / 1_000_000.0).removeSuffix(".0") + "M"
    n >= 1_000 -> String.format("%.1f", n / 1_000.0).removeSuffix(".0") + "K"
    else -> n.toString()
}

fun kindLabel(p: Post): String = when {
    p.isShot -> "LINK"
    p.fileUrl.isBlank() -> if (p.link != null) "LINK" else "POST"
    isLinkUrl(p.fileUrl) -> "LINK"
    else -> when (p.type) {
        FileType.MEDIA -> "PREVIEW"; FileType.DOCS -> "ASSET"; FileType.HTML -> "DEMO"
        FileType.APK -> "APK"; FileType.ARCHIVE -> "ARCHIVE"; else -> "FILE"
    }
}

@Composable
fun PostThumb(p: Post, modifier: Modifier = Modifier, small: Boolean = false) {
    Box(modifier.background(TgDialogGray)) {
        val img = p.thumbUrl?.takeIf { it.isNotBlank() } ?: p.fileUrl.takeIf { isImageUrl(it) }
        when {
            img != null -> {
                val ctx = LocalContext.current
                val req = remember(img, small) {
                    if (small) coil.request.ImageRequest.Builder(ctx).data(img).crossfade(120).build()
                    else com.xcluice.app.data.feedImage(ctx, img)
                }
                AsyncImage(req, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            p.fileUrl.isBlank() -> Box(Modifier.fillMaxSize().padding(if (small) 8.dp else 20.dp), contentAlignment = Alignment.Center) {
                T(p.headline, if (small) 11.sp else 15.sp, FontWeight.Medium, Soft, maxLines = 4, align = TextAlign.Center, lineHeight = if (small) 14.sp else 21.sp)
            }
            isLinkUrl(p.fileUrl) -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Glyph(G.LINK, if (small) 22.dp else 38.dp, TgLinkIn)
                if (!small) { Spacer(Modifier.height(8.dp)); T(hostOf(p.fileUrl), 12.5f.sp, FontWeight.SemiBold, TgSub, maxLines = 1) }
            }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                T(kindLabel(p), if (small) 12.sp else 24.sp, FontWeight.Bold, TgBlueText.copy(alpha = 0.35f), spacing = if (small) 1.sp else 3.sp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeedTab() {
    val list = App.visiblePosts()
    val state = rememberLazyListState()
    val near by remember { nearEnd(state) }
    LaunchedEffect(near) { if (near) App.loadMore() }
    LaunchedEffect(list) {
        androidx.compose.runtime.snapshotFlow { state.firstVisibleItemIndex }.collect { App.prefetchImages(list, it) }
    }
    var searchOpen by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(searchOpen) { if (searchOpen) runCatching { fr.requestFocus() } else App.search = "" }
    BackHandler(searchOpen) { searchOpen = false }

    Box(Modifier.fillMaxSize().background(TgWallpaper)) {
        TgChatWallpaper(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().background(TgBar).statusBarsPadding().height(54.dp)
                    .drawBehind { drawLine(TgDivider, Offset(0f, size.height), Offset(size.width, size.height), 0.75.dp.toPx()) }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                AnimatedContent(
                    targetState = searchOpen,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                    label = "fsearch"
                ) { searching ->
                    if (!searching) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(32.dp).clip(CircleShape).background(TgBlue), contentAlignment = Alignment.Center) {
                                Glyph(G.SEND, 16.dp, Color.White, filled = true)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    T("Xcluice", 18.sp, FontWeight.SemiBold, TgText)
                                    Tick(15.dp)
                                }
                                T("Channel · ${list.size} posts", 12.sp, color = TgBarSubtitle)
                            }
                            Box(
                                Modifier.size(40.dp).pressable(true, 0.86f) { searchOpen = true }.clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Glyph(G.SEARCH, 21.dp, TgText, sw = 2.1f)
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(40.dp).pressable(true, 0.86f) { searchOpen = false }.clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Glyph(G.BACK, 22.dp, TgText, sw = 2.2f) }
                            Spacer(Modifier.width(6.dp))
                            BasicTextField(
                                value = App.search, onValueChange = { App.search = it }, singleLine = true,
                                textStyle = TextStyle(color = TgText, fontSize = 17.sp),
                                cursorBrush = SolidColor(TgBlue),
                                modifier = Modifier.weight(1f).focusRequester(fr),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (App.search.isEmpty()) T("Search posts", 17.sp, color = Color(0x82FFFFFF))
                                        inner()
                                    }
                                }
                            )
                            if (App.search.isNotEmpty()) {
                                Box(
                                    Modifier.size(38.dp).pressable(true, 0.86f) { App.search = "" }.clip(CircleShape),
                                    contentAlignment = Alignment.Center
                                ) { Glyph(G.CLOSE, 18.dp, TgHint, sw = 2.2f) }
                            }
                        }
                    }
                }
            }

            PullRefresh(App.showSkeleton, { App.refresh() }, Modifier.fillMaxSize()) {
                if (App.showSkeleton || (list.isEmpty() && App.postsLoading)) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(4) { SkeletonCard(it) }
                    }
                } else if (list.isEmpty()) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp).enter(0, 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        val err = App.postsError
                        if (err != null && App.search.isBlank()) {
                            T(err, 17.sp, FontWeight.SemiBold, TgText, align = TextAlign.Center)
                            Spacer(Modifier.height(6.dp))
                            T("Couldn't load posts. Swipe down to try again.", 14.sp, color = TgSub, align = TextAlign.Center)
                        } else {
                            Box(Modifier.clip(RoundedCornerShape(16.dp)).background(TgServiceBg).padding(horizontal = 18.dp, vertical = 12.dp)) {
                                T(if (App.search.isNotBlank()) "No matching posts" else "No posts here yet", 14.5f.sp, color = TgText)
                            }
                        }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        App.postsError?.let { e ->
                            item(key = "err") {
                                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TgServiceBg).padding(12.dp)) {
                                    T("$e · showing saved posts. Swipe down to retry.", 13.sp, color = TgText)
                                }
                            }
                        }
                        itemsIndexed(list, key = { _, p -> p.id }) { i, p ->
                            PostCard(p, i, Modifier.animateItemPlacement(spring(0.84f, Spring.StiffnessMediumLow)))
                        }
                        if (App.postsMore && App.search.isBlank()) item(key = "more") {
                            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { Spinner(24.dp, TgBlue) }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = App.user != null && !searchOpen,
            enter = scaleIn(spring(0.65f, Spring.StiffnessMedium), 0.7f) + fadeIn(tween(160)),
            exit = scaleOut(tween(130), 0.7f) + fadeOut(tween(130)),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 84.dp)
        ) {
            Box(
                Modifier.size(56.dp).shadow(6.dp, CircleShape).pressable(true, 0.9f) { App.composing = true }
                    .clip(CircleShape).background(TgFab),
                contentAlignment = Alignment.Center
            ) {
                Glyph(G.PLUS, 26.dp, Color.White, sw = 2.4f)
            }
        }
    }
}

private fun nearEnd(state: LazyListState) = derivedStateOf {
    val li = state.layoutInfo
    val last = li.visibleItemsInfo.lastOrNull()?.index ?: 0
    li.totalItemsCount > 0 && last >= li.totalItemsCount - 12
}

@Composable
private fun PostCard(p: Post, index: Int, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val liked = p.id in App.liked
    val heart = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val likeBg by animateColorAsState(if (liked) TgBlue else TgDialogGray, tween(180), label = "lbg")
    val likeFg by animateColorAsState(if (liked) Color.White else TgBlueText, tween(180), label = "lfg")
    Column(
        modifier.fillMaxWidth().enter(index.coerceAtMost(6), 22.dp)
            .clip(RoundedCornerShape(16.dp)).background(TgIn)
            .border(0.5.dp, Hair, RoundedCornerShape(16.dp))
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).pressable(true, 0.985f) { App.open(p, ctx) }) {
            PostThumb(p, Modifier.fillMaxSize())
            if (p.pinned) Box(Modifier.align(Alignment.TopStart).padding(10.dp).clip(CircleShape).background(TgBlue.copy(alpha = 0.92f)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Glyph(G.PIN, 11.dp, Color.White, filled = true)
                    T("PINNED", 9.5f.sp, FontWeight.Bold, Color.White, spacing = 0.6.sp)
                }
            }
            val l = p.linkUrl?.takeIf { it.isNotBlank() }
            if (l != null) Box(Modifier.align(Alignment.BottomStart).padding(10.dp).widthIn(max = 200.dp).clip(CircleShape).background(Color(0xB8000000)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Glyph(G.LINK, 11.dp, TgLinkIn)
                    T(hostOf(l), 10.5f.sp, FontWeight.SemiBold, TgLinkIn, maxLines = 1)
                }
            }
            Box(Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(CircleShape).background(Color(0xB8000000)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                T(kindLabel(p), 9.5f.sp, FontWeight.Bold, Color.White, spacing = 0.8.sp)
            }
        }
        Row(Modifier.padding(start = 13.dp, end = 13.dp, top = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.Top) {
            Avatar(p.authorPhoto, p.authorEmail.ifBlank { p.authorName }, 36.dp, Modifier.pressable(true, 0.9f) { App.openProfile(Who(p.authorName, p.authorEmail, p.authorPhoto, null)) })
            Column(Modifier.weight(1f).pressable(true, 0.985f) { App.open(p, ctx) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    T(p.authorName, 14.sp, FontWeight.SemiBold, TgBlueText, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    if (App.isVerified(null, p.authorEmail)) Tick(13.dp)
                    Spacer(Modifier.weight(1f))
                    T(agoShort(p.createdMs), 11.5f.sp, color = TgTime)
                }
                Spacer(Modifier.height(3.dp))
                T(p.headline, 15.5f.sp, FontWeight.Medium, Color(0xFFFAFAFA), maxLines = 3, lineHeight = 21.sp)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 11.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                Modifier.height(30.dp).graphicsLayer { scaleX = heart.value; scaleY = heart.value }
                    .clip(CircleShape).background(likeBg)
                    .pressable(true, 0.9f) {
                        App.toggleLike(p)
                        if (App.user != null) scope.launch { heart.snapTo(0.45f); heart.animateTo(1f, spring(0.32f, Spring.StiffnessMedium)) }
                    }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Glyph(G.HEART, 14.dp, likeFg, filled = liked, sw = 2.0f)
                AnimatedContent(
                    targetState = p.likes,
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically(tween(180)) { if (up) it else -it } + fadeIn(tween(160))) togetherWith
                            (slideOutVertically(tween(140)) { if (up) -it else it } + fadeOut(tween(120)))
                    },
                    label = "lc"
                ) { cnt ->
                    T(num(cnt), 12.sp, FontWeight.SemiBold, likeFg, maxLines = 1)
                }
            }
            if (p.hasRealFile) Pill("Download", G.DOWNLOAD, { openUrl(ctx, p.downloadLink ?: p.fileDownloadUrl) }, tint = TgBlueText)
            if (App.canEdit(p)) Pill("Edit", G.EDIT, { App.editing = p }, tint = Soft)
            if (App.isAdmin()) Pill(if (p.pinned) "Unpin" else "Pin", G.PIN, { App.togglePin(p) }, tint = Soft)
            if (App.canEdit(p)) Pill("Delete", G.TRASH, { App.ask("Delete this post?", "Delete", true) { App.deletePost(p) } }, tint = TgRed)
        }
    }
}

@Composable
private fun SkeletonCard(index: Int) {
    val t = rememberInfiniteTransition(label = "sk")
    val a by t.animateFloat(0.38f, 0.85f, infiniteRepeatable(tween(850, delayMillis = index * 90), RepeatMode.Reverse), label = "a")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TgIn).graphicsLayer { alpha = a }) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(TgDialogGray))
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(TgDialogGray))
                Box(Modifier.height(13.dp).width(120.dp).clip(RoundedCornerShape(6.dp)).background(TgDialogGray))
            }
            Box(Modifier.height(15.dp).fillMaxWidth(0.8f).clip(RoundedCornerShape(6.dp)).background(TgDialogGray))
            Box(Modifier.height(11.dp).fillMaxWidth(0.5f).clip(RoundedCornerShape(6.dp)).background(TgBar))
        }
    }
}

@Composable
fun PullRefresh(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var pull by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val threshold = with(LocalDensity.current) { 80.dp.toPx() }
    val busy by rememberUpdatedState(refreshing)
    val onRef by rememberUpdatedState(onRefresh)
    val conn = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pull > 0f && available.y < 0f) { val c = maxOf(available.y, -pull); pull += c; return Offset(0f, c) }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && available.y > 0f && !busy) {
                    dragging = true
                    pull = (pull + available.y * 0.5f).coerceAtMost(threshold * 1.5f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                val had = pull > 0f
                if (pull >= threshold && !busy) onRef()
                dragging = false; pull = 0f
                return if (had) available else Velocity.Zero
            }
        }
    }
    val shown by animateFloatAsState(if (dragging) pull else if (busy) threshold * 0.55f else 0f, spring(stiffness = 500f), label = "pull")
    Box(modifier.nestedScroll(conn)) {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 10.dp).graphicsLayer { alpha = (shown / threshold).coerceIn(0f, 1f); scaleX = 0.6f + 0.4f * (shown / threshold).coerceIn(0f, 1f); scaleY = scaleX }) {
            Box(Modifier.size(36.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(TgDialog), contentAlignment = Alignment.Center) {
                if (busy || pull >= threshold) Spinner(18.dp, TgBlue) else Glyph(G.REFRESH, 17.dp, TgBlueText)
            }
        }
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = shown }) { content() }
    }
}
