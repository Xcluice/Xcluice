@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.xcluice.app.glass

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedContent
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xcluice.app.data.FileType
import com.xcluice.app.data.Post
import com.xcluice.app.data.Who
import com.xcluice.app.data.agoShort
import com.xcluice.app.data.feedImage
import com.xcluice.app.data.hostOf
import com.xcluice.app.data.isImageUrl
import com.xcluice.app.state.App

private fun toneForPost(post: Post, idx: Int): GlassTone {
    if (post.pinned) return GlassTone.BLUE
    return when ((kotlin.math.abs(post.id.toInt()) + idx) % 3) {
        0 -> GlassTone.BLUE
        1 -> GlassTone.GREEN
        else -> GlassTone.CORAL
    }
}

@Composable
fun GlassFeedTab() {
    val ctx = LocalContext.current
    val listState = rememberLazyListState()
    var searchOpen by remember { mutableStateOf(false) }
    var menuPost by remember { mutableStateOf<Post?>(null) }

    val noOverlayAbove = App.profile == null && App.viewing == null && !App.composing &&
        !App.editingProfile && App.storyQueue == null && App.storyDraft == null && App.confirm == null

    BackHandler(enabled = App.tab == 0 && App.thread == null && noOverlayAbove && menuPost != null) {
        menuPost = null
    }
    BackHandler(enabled = App.tab == 0 && App.thread == null && noOverlayAbove && menuPost == null && (searchOpen || App.search.isNotEmpty())) {
        App.search = ""
        searchOpen = false
    }

    val storyPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) App.storyDraft = uri
    }

    val posts = App.visiblePosts()
    val queue = App.trayOrder()

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(shouldLoadMore, posts.size) {
        if (shouldLoadMore && App.postsMore && !App.postsLoading && App.search.isBlank()) {
            App.loadMore()
        }
    }
    LaunchedEffect(listState.firstVisibleItemIndex, posts.size) {
        if (posts.isNotEmpty()) {
            App.prefetchImages(posts, (listState.firstVisibleItemIndex - 2).coerceAtLeast(0))
        }
    }

    val seen = remember { mutableSetOf<Long>() }
    val hideNav = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -6f) App.navHidden = true else if (available.y > 6f) App.navHidden = false
                return Offset.Zero
            }
        }
    }

    Box(Modifier.fillMaxSize().nestedScroll(hideNav)) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 10.dp, bottom = 108.dp, start = 10.dp, end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
            modifier = Modifier.fillMaxSize().statusBarsPadding()
        ) {
            // Editorial header matching reference screenshot
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            GlassKicker(if (App.guest) "Guest Preview" else "Community Feed")
                            Spacer(Modifier.height(1.dp))
                            GlassText("Xchat", 24.sp, FontWeight.Bold, GlassColors.text, serif = true)
                        }
                        if (App.user != null) {
                            GlassCircleButton(Icons.Rounded.Add, size = 36.dp, iconSize = 19.dp, onClick = { App.composing = true })
                            Spacer(Modifier.width(7.dp))
                        }
                        GlassCircleButton(
                            icon = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            size = 36.dp,
                            iconSize = 17.dp,
                            onClick = {
                                searchOpen = !searchOpen
                                if (!searchOpen) App.search = ""
                            }
                        )
                    }

                    AnimatedVisibility(visible = searchOpen, enter = expandVertically(spring(0.8f, 400f)) + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        GlassInput(
                            value = App.search,
                            onValueChange = { App.search = it },
                            placeholder = "Search posts or subjects…",
                            leading = Icons.Rounded.Search,
                            corner = 24.dp,
                            trailing = if (App.search.isNotEmpty()) {
                                {
                                    GlassIcon(
                                        Icons.Rounded.Close,
                                        GlassColors.textMuted,
                                        17.dp,
                                        modifier = Modifier.clickable { App.search = "" }.padding(4.dp)
                                    )
                                }
                            } else null
                        )
                    }
                }
            }

            // Reference-style 4-column summary stats pill card
            item(key = "stats") {
                val totalLikes = App.posts.sumOf { it.likes }
                GlassCard(
                    corner = 22.dp,
                    elevation = 2.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        FeedStatCol(App.posts.size.toString(), "Posts", GlassColors.blue)
                        FeedStatCol(App.profiles.size.toString(), "Members", GlassColors.text)
                        FeedStatCol(App.stories.size.toString(), "Stories", GlassColors.green)
                        FeedStatCol(totalLikes.toString(), "Likes", GlassColors.coral)
                    }
                }
            }

            if (App.guest) {
                item(key = "guest_bar") {
                    GlassCard(
                        corner = 20.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                GlassText("Browsing as guest", 14.5.sp, FontWeight.SemiBold, GlassColors.text, serif = true)
                                GlassText("Sign in to post, like, chat & share stories", 12.sp, FontWeight.Normal, GlassColors.textSub)
                            }
                            Spacer(Modifier.width(8.dp))
                            GlassPill(
                                tint = GlassColors.blueSoft,
                                borderColor = GlassColors.accentBorder,
                                onClick = { App.signOut() }
                            ) {
                                GlassText("Sign in", 12.5.sp, FontWeight.SemiBold, GlassColors.blueInk)
                            }
                        }
                    }
                }
            }

            if (queue.isNotEmpty() || App.user != null) {
                item(key = "stories") {
                    GlassStoriesTray(
                        queue = queue,
                        onAddStory = { storyPicker.launch("*/*") },
                        onOpenUser = { idx -> App.openStories(queue, idx, 0) }
                    )
                }
            }

            val err = App.postsError
            if (err != null && posts.isNotEmpty()) {
                item(key = "err_banner") {
                    GlassCard(
                        corner = 18.dp,
                        tint = GlassColors.dangerSoft,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassText(err, 13.sp, FontWeight.Medium, GlassColors.danger, modifier = Modifier.weight(1f))
                            GlassPill(onClick = { App.refresh() }) {
                                GlassText("Retry", 12.sp, FontWeight.SemiBold, GlassColors.text)
                            }
                        }
                    }
                }
            }

            if ((App.showSkeleton || (!App.ready && App.postsLoading)) && posts.isEmpty()) {
                items(3) { GlassShimmerCard(height = 176.dp) }
            } else if (posts.isEmpty()) {
                item(key = "empty") {
                    GlassEmptyState(
                        icon = Icons.Rounded.Article,
                        title = if (App.search.isNotBlank()) "No matching posts" else "Nothing posted yet",
                        subtitle = if (App.search.isNotBlank()) "Try a different keyword."
                        else err ?: "Share the first post, file, or link with Xchat.",
                        actionLabel = if (App.search.isNotBlank()) "Clear search" else if (App.user != null) "New Post" else "Retry",
                        onAction = {
                            when {
                                App.search.isNotBlank() -> App.search = ""
                                App.user != null -> App.composing = true
                                else -> App.refresh()
                            }
                        }
                    )
                }
            } else {
                itemsIndexed(posts, key = { _, p -> p.id }) { idx, post ->
                    Box(Modifier.animateItemPlacement(spring(0.85f, 320f))) { Reveal(post.id, seen) { GlassPostCard(
                        post = post,
                        tone = toneForPost(post, idx),
                        liked = post.id in App.liked,
                        canEdit = App.canEdit(post),
                        onOpen = { App.open(post, ctx) },
                        onLike = { App.toggleLike(post) },
                        onAuthor = {
                            val author = App.profiles.firstOrNull { it.email.equals(post.authorEmail, true) }
                            App.openProfile(Who(post.authorName, post.authorEmail, post.authorPhoto, author?.id))
                        },
                        onMenu = { menuPost = post }
                    ) } }
                }
            }

            if (App.postsLoading && posts.isNotEmpty()) {
                item(key = "loading_more") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        GlassSpinner(size = 22.dp, color = GlassColors.blue)
                    }
                }
            }
        }

        var held by remember { mutableStateOf<Post?>(null) }
        if (menuPost != null) held = menuPost
        AnimatedVisibility(
            visible = menuPost != null,
            enter = fadeIn() + slideInVertically(spring(0.85f, 380f)) { it / 4 },
            exit = fadeOut() + slideOutVertically { it / 4 }
        ) { held?.let { target ->
            GlassPostMenuOverlay(
                post = target,
                onDismiss = { menuPost = null },
                onEdit = {
                    menuPost = null
                    App.editing = target
                    App.composing = true
                },
                onTogglePin = {
                    menuPost = null
                    App.togglePin(target)
                },
                onDelete = {
                    menuPost = null
                    App.ask("Delete \"${target.title.ifBlank { "this post" }}\"?", "Delete", true) {
                        App.deletePost(target)
                    }
                }
            )
        } }
    }
}

/** A post rises into place the first time it is shown. */
@Composable
private fun Reveal(id: Long, seen: MutableSet<Long>, content: @Composable () -> Unit) {
    val a = remember(id) { Animatable(if (id in seen) 1f else 0f) }
    LaunchedEffect(id) { seen.add(id); a.animateTo(1f, spring(0.78f, 220f)) }
    Box(
        Modifier.graphicsLayer {
            val v = a.value
            alpha = v.coerceIn(0f, 1f)
            translationY = (1f - v) * 40.dp.toPx()
            scaleX = 0.94f + 0.06f * v
            scaleY = 0.94f + 0.06f * v
        }
    ) { content() }
}

@Composable
private fun FeedStatCol(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val count by animateIntAsState(value.toIntOrNull() ?: 0, tween(900, easing = LiquidEase), label = "count")
        GlassText(count.toString(), 19.sp, FontWeight.Bold, color)
        Spacer(Modifier.height(1.dp))
        GlassText(label, 11.sp, FontWeight.Normal, GlassColors.textSub, serif = true)
    }
}

@Composable
private fun GlassStoriesTray(
    queue: List<String>,
    onAddStory: () -> Unit,
    onOpenUser: (Int) -> Unit
) {
    val me = App.user
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (me != null) {
            item(key = "add_story") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(64.dp).glassPress(scaleTo = 0.94f, shape = RoundedCornerShape(16.dp), onClick = onAddStory)
                ) {
                    Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                        GlassAvatar(url = me.avatarUrl, fallbackKey = me.email, size = 54.dp)
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(GlassColors.bgTop)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(GlassColors.blue),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassIcon(Icons.Rounded.Add, Color.White, 12.dp)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    GlassText("Story", 11.sp, FontWeight.Medium, GlassColors.textSub, maxLines = 1)
                }
            }
        }
        itemsIndexed(queue, key = { _, uid -> uid }) { idx, uid ->
            val p = App.profiles.firstOrNull { it.id == uid }
            val cu = App.chatUsers.firstOrNull { it.uid == uid }
            val name = if (uid == me?.id) "You" else (p?.name?.ifBlank { p.username } ?: cu?.name ?: "User")
            val photo = p?.photo ?: cu?.photo
            val email = p?.email ?: cu?.email ?: uid
            val unseen = App.hasUnseen(uid)
            val ringCol = when {
                !unseen -> GlassColors.hairlineStrong
                idx % 3 == 0 -> GlassColors.blue
                idx % 3 == 1 -> GlassColors.green
                else -> GlassColors.coral
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(64.dp).glassPress(scaleTo = 0.94f, shape = RoundedCornerShape(16.dp)) { onOpenUser(idx) }
            ) {
                Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                    if (unseen) {
                        val spin = rememberInfiniteTransition(label = "ring")
                        val turn by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "turn")
                        val pink = GlassColors.blue
                        val ink = GlassColors.text
                        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn }) {
                            drawCircle(Brush.sweepGradient(listOf(pink, ink, pink)), radius = size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(2.dp.toPx()))
                        }
                    }
                    GlassAvatar(url = photo, fallbackKey = email, size = 54.dp, ringColor = if (unseen) Color.Transparent else ringCol, ringWidth = 1.dp)
                }
                Spacer(Modifier.height(4.dp))
                GlassText(
                    name.substringBefore(' '),
                    11.sp,
                    if (unseen) FontWeight.SemiBold else FontWeight.Normal,
                    if (unseen) GlassColors.text else GlassColors.textSub,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun GlassPostCard(
    post: Post,
    tone: GlassTone,
    liked: Boolean,
    canEdit: Boolean,
    onOpen: () -> Unit,
    onLike: () -> Unit,
    onAuthor: () -> Unit,
    onMenu: () -> Unit
) {
    val ctx = LocalContext.current
    val authorProfile = App.profiles.firstOrNull { it.email.equals(post.authorEmail, true) }
    val verified = App.isVerified(authorProfile?.id, post.authorEmail)
    val previewUrl = post.thumbUrl?.takeIf { it.isNotBlank() } ?: post.fileUrl.takeIf { isImageUrl(it) }
    val ext = post.fileUrl.substringBefore('?').substringAfterLast('.', "").lowercase()
    val isVideo = ext in listOf("mp4", "webm", "mov", "mkv", "3gp", "m4v")
    val heart = remember { Animatable(1f) }
    val burst = remember { Animatable(0f) }
    var bursts by remember { mutableIntStateOf(0) }
    var wasLiked by remember { mutableStateOf(liked) }
    LaunchedEffect(liked) {
        if (liked && !wasLiked) { heart.snapTo(0.4f); heart.animateTo(1f, spring(0.35f, 500f)) }
        wasLiked = liked
    }
    LaunchedEffect(bursts) {
        if (bursts > 0) {
            burst.snapTo(0f)
            burst.animateTo(1f, spring(0.45f, 320f))
            kotlinx.coroutines.delay(260)
            burst.animateTo(0f, tween(220))
        }
    }
    val like by rememberUpdatedState(onLike)
    val open by rememberUpdatedState(onOpen)
    val isLiked by rememberUpdatedState(liked)
    val main = post.downloadLink != null

    Column(
        Modifier.fillMaxWidth()
            .glassPress(scaleTo = 0.985f, shape = RoundedCornerShape(24.dp), onClick = onOpen)
            .background(GlassColors.tile)
            .padding(vertical = 12.dp)
    ) {
        // author
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(CircleShape).clickable(onClick = onAuthor), verticalAlignment = Alignment.CenterVertically) {
                GlassAvatar(url = post.authorPhoto, fallbackKey = post.authorEmail, size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassText(post.authorName.ifBlank { "Member" }, 13.5.sp, FontWeight.Bold, GlassColors.text, maxLines = 1)
                        if (verified) { Spacer(Modifier.width(3.dp)); VerifiedSeal(13.dp) }
                    }
                    GlassText(agoShort(post.createdMs), 11.sp, FontWeight.Medium, GlassColors.textMuted)
                }
            }
            if (post.pinned) GlassIcon(Icons.Rounded.PushPin, GlassColors.blue, 16.dp)
            if (canEdit) {
                Spacer(Modifier.width(4.dp))
                GlassCircleButton(Icons.Rounded.MoreVert, size = 32.dp, iconSize = 18.dp, onClick = onMenu)
            }
        }

        // words
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp)) {
            GlassText(post.title.ifBlank { post.headline }, 16.sp, FontWeight.Bold, GlassColors.text, maxLines = 2, lineHeight = 21.sp)
            if (post.subject.isNotBlank() && post.subject != post.title) {
                Spacer(Modifier.height(4.dp))
                GlassText(post.subject, 13.sp, FontWeight.Normal, GlassColors.textSub, maxLines = 3, lineHeight = 18.sp)
            }
        }

        // media: tap to open, double tap to like
        if (previewUrl != null) {
            val req = remember(previewUrl) { feedImage(ctx, previewUrl) }
            Box(
                Modifier.padding(start = 6.dp, end = 6.dp, top = 10.dp).fillMaxWidth().aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(20.dp)).background(GlassColors.imgPlaceholder)
                    .pointerInput(post.id) {
                        detectTapGestures(
                            onTap = { open() },
                            onDoubleTap = { if (!isLiked) like(); bursts++ }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(model = req, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (isVideo) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(GlassColors.mediaChrome), contentAlignment = Alignment.Center) {
                        GlassIcon(Icons.Rounded.PlayArrow, Color.White, 30.dp)
                    }
                }
                if (burst.value > 0f) {
                    GlassIcon(
                        Icons.Rounded.Favorite, Color.White, 88.dp,
                        modifier = Modifier.graphicsLayer {
                            alpha = burst.value.coerceIn(0f, 1f)
                            scaleX = 0.5f + 0.5f * burst.value
                            scaleY = 0.5f + 0.5f * burst.value
                        }
                    )
                }
            }
        }

        // actions
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.height(36.dp).glassPress(scaleTo = 0.9f, onClick = onLike)
                    .background(if (liked) GlassColors.blueSoft else GlassColors.pillNeutral).padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIcon(
                    if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (liked) GlassColors.blue else GlassColors.text,
                    18.dp,
                    modifier = Modifier.graphicsLayer { scaleX = heart.value; scaleY = heart.value }
                )
                Spacer(Modifier.width(6.dp))
                AnimatedContent(
                    post.likes,
                    transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
                    label = "likes"
                ) { GlassText(it.toString(), 12.sp, FontWeight.Bold, GlassColors.text) }
            }
            Spacer(Modifier.width(12.dp))
            GlassIcon(Icons.Rounded.Visibility, GlassColors.textMuted, 16.dp)
            Spacer(Modifier.width(5.dp))
            GlassText(post.taps.toString(), 12.sp, FontWeight.Bold, GlassColors.textMuted)
            Spacer(Modifier.weight(1f))
            val link = post.link
            if (link != null && !main) {
                GlassCircleButton(Icons.Rounded.OpenInNew, size = 36.dp, iconSize = 16.dp, onClick = {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                })
                Spacer(Modifier.width(8.dp))
            }
            Row(
                Modifier.height(36.dp).glassPress(scaleTo = 0.93f, onClick = onOpen).background(GlassColors.blue).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIcon(if (main) Icons.Rounded.Download else Icons.Rounded.PlayArrow, Color.White, 16.dp)
                Spacer(Modifier.width(6.dp))
                GlassText(if (main) "Download" else "Open", 12.5.sp, FontWeight.Bold, Color.White)
            }
        }
    }
}

@Composable
private fun GlassPostMenuOverlay(
    post: Post,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(GlassColors.scrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 96.dp)
                .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {},
            corner = 24.dp,
            strong = true,
            elevation = 14.dp,
            contentPadding = PaddingValues(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GlassText(
                    post.title.ifBlank { "Post options" },
                    13.5.sp, FontWeight.SemiBold, GlassColors.textMuted,
                    maxLines = 1, serif = true,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
                GlassMenuRow(Icons.Rounded.Edit, "Edit post", GlassColors.text, onEdit)
                GlassMenuRow(
                    Icons.Rounded.PushPin,
                    if (post.pinned) "Unpin post" else "Pin to top",
                    GlassColors.blue,
                    onTogglePin
                )
                GlassMenuRow(Icons.Rounded.DeleteOutline, "Delete post", GlassColors.danger, onDelete)
            }
        }
    }
}

@Composable
internal fun GlassMenuRow(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIcon(icon, color, 19.dp)
        Spacer(Modifier.width(12.dp))
        GlassText(label, 14.5.sp, FontWeight.Medium, color)
    }
}
