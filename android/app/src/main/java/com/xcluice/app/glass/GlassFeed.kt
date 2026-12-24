package com.xcluice.app.glass

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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

@Composable
fun GlassFeedTab() {
    val ctx = LocalContext.current
    val listState = rememberLazyListState()
    var searchOpen by remember { mutableStateOf(false) }
    var menuPost by remember { mutableStateOf<Post?>(null) }

    val storyPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) App.storyDraft = uri
    }

    val posts = App.visiblePosts()
    val queue = App.trayOrder()

    // Trigger pagination and prefetch ahead as user scrolls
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
            contentPadding = PaddingValues(top = 12.dp, bottom = 112.dp, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize().statusBarsPadding()
        ) {
            // Top floating glass header
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            GlassText("Xcluice", 26.sp, FontWeight.ExtraBold, GlassColors.text)
                            if (App.guest) {
                                GlassText("Guest preview · sign in to interact", 12.sp, FontWeight.Medium, GlassColors.accentCyan)
                            } else {
                                GlassText("Liquid Feed", 12.5.sp, FontWeight.Medium, GlassColors.textSub)
                            }
                        }
                        GlassCircleButton(
                            icon = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            size = 40.dp,
                            iconSize = 19.dp,
                            onClick = {
                                searchOpen = !searchOpen
                                if (!searchOpen) App.search = ""
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                        GlassCircleButton(
                            icon = if (GlassTheme.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            size = 40.dp,
                            iconSize = 19.dp,
                            onClick = { GlassTheme.toggle(ctx) }
                        )
                        Spacer(Modifier.width(8.dp))
                        GlassCircleButton(
                            icon = Icons.Rounded.Refresh,
                            size = 40.dp,
                            iconSize = 19.dp,
                            onClick = { App.refresh() }
                        )
                        if (App.user != null) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .glassPress(scaleTo = 0.90f) { App.composing = true }
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(GlassColors.accentCyan, GlassColors.orbB)))
                                    .border(1.dp, Color.White.copy(0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassIcon(Icons.Rounded.Add, Color.White, 22.dp)
                            }
                        }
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
                                        18.dp,
                                        modifier = Modifier.clickable { App.search = "" }.padding(4.dp)
                                    )
                                }
                            } else null
                        )
                    }
                }
            }

            // Guest prompt card
            if (App.guest) {
                item(key = "guest_bar") {
                    GlassCard(
                        corner = 22.dp,
                        tint = GlassColors.accentCyan.copy(0.16f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                GlassText("Browsing as guest", 14.sp, FontWeight.SemiBold, GlassColors.text)
                                GlassText("Sign in to post, like, chat & share stories", 12.sp, FontWeight.Normal, GlassColors.textSub)
                            }
                            GlassPill(
                                tint = GlassColors.accentCyan.copy(0.32f),
                                onClick = { App.signOut() }
                            ) {
                                GlassText("Sign in", 12.5.sp, FontWeight.SemiBold, GlassColors.text)
                            }
                        }
                    }
                }
            }

            // Stories strip
            if (queue.isNotEmpty() || App.user != null) {
                item(key = "stories") {
                    GlassStoriesTray(
                        queue = queue,
                        onAddStory = { storyPicker.launch("*/*") },
                        onOpenUser = { idx -> App.openStories(queue, idx, 0) }
                    )
                }
            }

            // Error banner
            val err = App.postsError
            if (err != null && posts.isNotEmpty()) {
                item(key = "err_banner") {
                    GlassCard(
                        corner = 18.dp,
                        tint = GlassColors.danger.copy(0.16f),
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

            // Loading skeletons
            if ((App.showSkeleton || (!App.ready && App.postsLoading)) && posts.isEmpty()) {
                items(3) {
                    GlassShimmerCard(height = 240.dp)
                }
            } else if (posts.isEmpty()) {
                item(key = "empty") {
                    GlassEmptyState(
                        icon = Icons.Rounded.Article,
                        title = if (App.search.isNotBlank()) "No matching posts" else "Nothing posted yet",
                        subtitle = if (App.search.isNotBlank()) "Try a different keyword."
                        else err ?: "Share the first post, file, or link with Xcluice.",
                        actionLabel = if (App.search.isNotBlank()) "Clear search" else if (App.user != null) "Create post" else "Retry",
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
                itemsIndexed(posts, key = { _, p -> p.id }) { _, post ->
                    GlassPostCard(
                        post = post,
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

            // Pagination footer
            if (App.postsLoading && posts.isNotEmpty()) {
                item(key = "loading_more") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        GlassSpinner(size = 24.dp, color = GlassColors.accentCyan)
                    }
                }
            }
        }

        // Post action sheet for author/admin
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
private fun GlassStoriesTray(
    queue: List<String>,
    onAddStory: () -> Unit,
    onOpenUser: (Int) -> Unit
) {
    val me = App.user
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (me != null) {
            item(key = "add_story") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(68.dp).glassPress(scaleTo = 0.92f, onClick = onAddStory)
                ) {
                    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                        GlassAvatar(url = me.avatarUrl, fallbackKey = me.email, size = 60.dp)
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(GlassColors.bg)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(GlassColors.accentCyan, GlassColors.orbB))),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassIcon(Icons.Rounded.Add, Color.White, 13.dp)
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    GlassText("Add story", 11.sp, FontWeight.Medium, GlassColors.textSub, maxLines = 1)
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
            val ring = if (unseen) listOf(GlassColors.accentCyan, GlassColors.orbB, GlassColors.accentPink)
            else listOf(GlassColors.textMuted.copy(0.45f), GlassColors.textMuted.copy(0.25f))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(68.dp).glassPress(scaleTo = 0.92f) { onOpenUser(idx) }
            ) {
                GlassAvatar(url = photo, fallbackKey = email, size = 64.dp, ringGradient = ring, ringWidth = 2.4.dp)
                Spacer(Modifier.height(5.dp))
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
    val heartScale by animateFloatAsState(if (liked) 1.18f else 1f, BubbleSpring, label = "hs")

    GlassCard(
        modifier = Modifier.fillMaxWidth().glassPress(scaleTo = 0.985f, onClick = onOpen),
        corner = 26.dp,
        strong = post.pinned,
        tint = if (post.pinned) GlassColors.accentCyan.copy(0.08f) else null,
        elevation = 14.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Author row
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f).clickable(onClick = onAuthor),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassAvatar(url = post.authorPhoto, fallbackKey = post.authorEmail, size = 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassText(
                                post.authorName.ifBlank { "Member" },
                                14.sp, FontWeight.SemiBold, GlassColors.text, maxLines = 1
                            )
                            if (verified) {
                                Spacer(Modifier.width(4.dp))
                                VerifiedSeal(14.dp)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassText(agoShort(post.createdMs), 11.5.sp, FontWeight.Normal, GlassColors.textMuted)
                            if (post.pinned) {
                                Row(
                                    Modifier
                                        .clip(CircleShape)
                                        .background(GlassColors.accentCyan.copy(0.22f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GlassIcon(Icons.Rounded.PushPin, GlassColors.accentCyan, 11.dp)
                                    Spacer(Modifier.width(3.dp))
                                    GlassText("Pinned", 10.sp, FontWeight.SemiBold, GlassColors.accentCyan)
                                }
                            }
                        }
                    }
                }
                if (canEdit) {
                    GlassIcon(
                        Icons.Rounded.MoreVert,
                        GlassColors.textSub,
                        20.dp,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onMenu).padding(6.dp)
                    )
                }
            }

            // Title & description
            if (post.title.isNotBlank()) {
                GlassText(post.title, 16.5.sp, FontWeight.Bold, GlassColors.text, lineHeight = 22.sp)
            }
            if (post.subject.isNotBlank() && post.subject != post.title) {
                GlassText(post.subject, 13.5.sp, FontWeight.Normal, GlassColors.textSub, maxLines = 4, lineHeight = 19.sp)
            }

            // Media preview
            if (previewUrl != null) {
                val req = remember(previewUrl) { feedImage(ctx, previewUrl) }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (GlassTheme.dark) Color(0xFF0E1629) else Color(0xFFDCE8F6))
                        .border(0.7.dp, GlassColors.hairline, RoundedCornerShape(18.dp))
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
                                .size(52.dp)
                                .liquidGlass(CircleShape, strong = true, elevation = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassIcon(Icons.Rounded.PlayArrow, Color.White, 30.dp)
                        }
                    }
                    if (post.downloadLink != null) {
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .liquidGlass(CircleShape, strong = true, tint = GlassColors.accentCyan.copy(0.45f))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIcon(Icons.Rounded.Download, Color.White, 14.dp)
                                Spacer(Modifier.width(5.dp))
                                GlassText("Download", 11.5.sp, FontWeight.SemiBold, Color.White)
                            }
                        }
                    }
                }
            }

            // File / link badge chips
            val link = post.downloadLink ?: post.link
            if (post.hasRealFile && previewUrl == null || link != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (post.hasRealFile && post.type != FileType.MEDIA && post.type != FileType.TEXT) {
                        val (ic, lbl) = when (post.type) {
                            FileType.DOCS -> Icons.Rounded.Article to (ext.uppercase().ifBlank { "DOC" })
                            FileType.HTML -> Icons.Rounded.Code to "HTML"
                            FileType.APK -> Icons.Rounded.Download to "APK"
                            FileType.ARCHIVE -> Icons.Rounded.Archive to (ext.uppercase().ifBlank { "ZIP" })
                            else -> Icons.Rounded.InsertDriveFile to (ext.uppercase().ifBlank { "FILE" })
                        }
                        GlassPill(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIcon(ic, GlassColors.accentCyan, 14.dp)
                                Spacer(Modifier.width(5.dp))
                                GlassText(lbl, 11.5.sp, FontWeight.SemiBold, GlassColors.text)
                            }
                        }
                    }
                    if (link != null) {
                        GlassPill(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            onClick = {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIcon(Icons.Rounded.Link, GlassColors.accentViolet, 14.dp)
                                Spacer(Modifier.width(5.dp))
                                GlassText(hostOf(link), 11.5.sp, FontWeight.Medium, GlassColors.textSub, maxLines = 1)
                                Spacer(Modifier.width(4.dp))
                                GlassIcon(Icons.Rounded.OpenInNew, GlassColors.textMuted, 12.dp)
                            }
                        }
                    }
                }
            }

            // Action footer: likes, taps, open
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(if (liked) GlassColors.accentPink.copy(0.20f) else Color.White.copy(if (GlassTheme.dark) 0.08f else 0.45f))
                        .clickable(onClick = onLike)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIcon(
                        if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        if (liked) GlassColors.accentPink else GlassColors.textSub,
                        16.dp,
                        modifier = Modifier.graphicsLayer { scaleX = heartScale; scaleY = heartScale }
                    )
                    Spacer(Modifier.width(5.dp))
                    GlassText(post.likes.toString(), 12.5.sp, FontWeight.SemiBold, if (liked) GlassColors.accentPink else GlassColors.textSub)
                }

                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(if (GlassTheme.dark) 0.06f else 0.35f))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIcon(Icons.Rounded.Visibility, GlassColors.textMuted, 15.dp)
                    Spacer(Modifier.width(5.dp))
                    GlassText(post.taps.toString(), 12.sp, FontWeight.Medium, GlassColors.textMuted)
                }

                Spacer(Modifier.weight(1f))

                if (post.downloadLink != null) {
                    GlassPill(
                        tint = GlassColors.accentCyan.copy(0.22f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        onClick = onOpen
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassIcon(Icons.Rounded.Download, GlassColors.accentCyan, 14.dp)
                            Spacer(Modifier.width(4.dp))
                            GlassText("Get", 12.sp, FontWeight.SemiBold, GlassColors.accentCyan)
                        }
                    }
                } else {
                    GlassText("Open", 12.5.sp, FontWeight.SemiBold, GlassColors.accentCyan)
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
                .padding(horizontal = 16.dp, vertical = 104.dp)
                .clickable(enabled = false) {},
            corner = 28.dp,
            strong = true,
            elevation = 24.dp,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GlassText(
                    post.title.ifBlank { "Post options" },
                    14.sp, FontWeight.SemiBold, GlassColors.textSub,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
                GlassMenuRow(Icons.Rounded.Edit, "Edit post", GlassColors.text, onEdit)
                GlassMenuRow(
                    Icons.Rounded.PushPin,
                    if (post.pinned) "Unpin post" else "Pin to top",
                    GlassColors.accentCyan,
                    onTogglePin
                )
                GlassMenuRow(Icons.Rounded.DeleteOutline, "Delete post", GlassColors.danger, onDelete)
            }
        }
    }
}

@Composable
internal fun GlassMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIcon(icon, color, 20.dp)
        Spacer(Modifier.width(12.dp))
        GlassText(label, 15.sp, FontWeight.Medium, color)
    }
}
