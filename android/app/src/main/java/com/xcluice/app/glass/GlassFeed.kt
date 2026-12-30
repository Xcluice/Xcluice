package com.xcluice.app.glass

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
import androidx.compose.material.icons.rounded.ArrowBack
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

    BackHandler(enabled = App.channelOpen && noOverlayAbove && menuPost != null) {
        menuPost = null
    }
    BackHandler(enabled = App.channelOpen && noOverlayAbove && menuPost == null && (searchOpen || App.search.isNotEmpty())) {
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

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 14.dp, bottom = 108.dp, start = 16.dp, end = 16.dp),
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
                        GlassCircleButton(Icons.Rounded.ArrowBack, size = 36.dp, iconSize = 19.dp, onClick = { App.channelOpen = false })
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            GlassKicker(if (App.guest) "Guest Preview" else "Channel")
                            Spacer(Modifier.height(1.dp))
                            GlassText("Xcluice", 28.sp, FontWeight.Bold, GlassColors.text, serif = true)
                        }
                        if (App.user != null) {
                            GlassPill(
                                tint = GlassColors.blueSoft,
                                borderColor = GlassColors.accentBorder,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                onClick = { App.composing = true }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GlassIcon(Icons.Rounded.Add, GlassColors.blueInk, 15.dp)
                                    Spacer(Modifier.width(4.dp))
                                    GlassText("New Post", 12.5.sp, FontWeight.SemiBold, GlassColors.blueInk, maxLines = 1)
                                }
                            }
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
                        Spacer(Modifier.width(6.dp))
                        GlassCircleButton(
                            icon = if (GlassTheme.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            size = 36.dp,
                            iconSize = 17.dp,
                            onClick = { GlassTheme.toggle(ctx) }
                        )
                    }

                    AnimatedVisibility(visible = searchOpen, enter = fadeIn(), exit = fadeOut()) {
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
                    GlassPostCard(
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
                    )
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

        val target = menuPost
        if (target != null) {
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
        }
    }
}

@Composable
private fun FeedStatCol(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GlassText(value, 19.sp, FontWeight.Bold, color, serif = true)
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
                GlassAvatar(
                    url = photo,
                    fallbackKey = email,
                    size = 58.dp,
                    ringColor = ringCol,
                    ringWidth = if (unseen) 2.dp else 1.dp
                )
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
    val tc = GlassColors.tone(tone)
    val authorProfile = App.profiles.firstOrNull { it.email.equals(post.authorEmail, true) }
    val verified = App.isVerified(authorProfile?.id, post.authorEmail)
    val previewUrl = post.thumbUrl?.takeIf { it.isNotBlank() } ?: post.fileUrl.takeIf { isImageUrl(it) }
    val ext = post.fileUrl.substringBefore('?').substringAfterLast('.', "").lowercase()
    val isVideo = ext in listOf("mp4", "webm", "mov", "mkv", "3gp", "m4v")
    val heartScale by animateFloatAsState(if (liked) 1.15f else 1f, BubbleSpring, label = "hs")

    val badgeLabel = when {
        post.pinned -> "Pinned"
        post.downloadLink != null -> "Download"
        isVideo -> "Video"
        post.hasRealFile && post.type == FileType.DOCS -> ext.uppercase().ifBlank { "Doc" }
        post.hasRealFile && post.type == FileType.APK -> "APK"
        post.hasRealFile && post.type == FileType.ARCHIVE -> ext.uppercase().ifBlank { "ZIP" }
        post.hasRealFile && post.type == FileType.HTML -> "HTML"
        post.link != null -> "Link"
        else -> agoShort(post.createdMs)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth().glassPress(scaleTo = 0.99f, shape = RoundedCornerShape(22.dp), onClick = onOpen),
        corner = 24.dp,
        elevation = 2.5.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            // Top title row with colored dot + serif title + pastel status badge
            Row(verticalAlignment = Alignment.Top) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(tc.solid))
                    Spacer(Modifier.width(9.dp))
                    GlassText(
                        post.title.ifBlank { post.headline },
                        17.5.sp,
                        FontWeight.Bold,
                        GlassColors.text,
                        maxLines = 2,
                        serif = true,
                        lineHeight = 22.sp
                    )
                }
                GlassToneBadge(badgeLabel, tone)
                if (canEdit) {
                    Spacer(Modifier.width(2.dp))
                    GlassIcon(
                        Icons.Rounded.MoreVert,
                        GlassColors.textMuted,
                        18.dp,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onMenu).padding(3.dp)
                    )
                }
            }

            // Serif muted description
            if (post.subject.isNotBlank() && post.subject != post.title) {
                GlassText(
                    post.subject,
                    13.5.sp,
                    FontWeight.Normal,
                    GlassColors.textSub,
                    maxLines = 3,
                    serif = true,
                    lineHeight = 19.sp
                )
            }

            // Optional 16:9 media preview
            if (previewUrl != null) {
                val req = remember(previewUrl) { feedImage(ctx, previewUrl) }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassColors.imgPlaceholder)
                        .border(0.6.dp, GlassColors.hairline, RoundedCornerShape(16.dp))
                ) {
                    AsyncImage(
                        model = req,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isVideo) {
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(GlassColors.mediaChrome)
                                .border(0.5.dp, GlassColors.mediaBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassIcon(Icons.Rounded.PlayArrow, Color.White, 28.dp)
                        }
                    }
                }
            }

            // Subtle author attribution line
            Row(
                modifier = Modifier.clickable(onClick = onAuthor),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassAvatar(url = post.authorPhoto, fallbackKey = post.authorEmail, size = 20.dp)
                Spacer(Modifier.width(6.dp))
                GlassText(post.authorName.ifBlank { "Member" }, 12.sp, FontWeight.Medium, GlassColors.textSub, maxLines = 1)
                if (verified) {
                    Spacer(Modifier.width(3.dp))
                    VerifiedSeal(12.dp)
                }
                GlassText(" · ${agoShort(post.createdMs)}", 12.sp, FontWeight.Normal, GlassColors.textMuted)
            }

            // Reference-style action pill bar: solid colored primary pill + neutral glass pills
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassToneButton(
                    text = if (post.downloadLink != null) "Download" else "Open",
                    icon = if (post.downloadLink != null) Icons.Rounded.Download else Icons.Rounded.PlayArrow,
                    tone = tone,
                    height = 36.dp,
                    onClick = onOpen
                )

                GlassPill(
                    tint = if (liked) GlassColors.coralSoft else GlassColors.pillNeutral,
                    borderColor = if (liked) GlassColors.tone(GlassTone.CORAL).border else null,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                    onClick = onLike
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassIcon(
                            if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            if (liked) GlassColors.coral else GlassColors.textSub,
                            14.dp,
                            modifier = Modifier.graphicsLayer { scaleX = heartScale; scaleY = heartScale }
                        )
                        Spacer(Modifier.width(5.dp))
                        GlassText(post.likes.toString(), 12.sp, FontWeight.Medium, if (liked) GlassColors.coralInk else GlassColors.textSub)
                    }
                }

                GlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassIcon(Icons.Rounded.Visibility, GlassColors.textSub, 14.dp)
                        Spacer(Modifier.width(5.dp))
                        GlassText("Views (${post.taps})", 12.sp, FontWeight.Medium, GlassColors.textSub)
                    }
                }

                val link = post.downloadLink ?: post.link
                if (link != null && post.downloadLink == null) {
                    GlassCircleButton(
                        icon = Icons.Rounded.OpenInNew,
                        size = 34.dp,
                        iconSize = 15.dp,
                        onClick = {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    )
                }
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
