package com.xcluice.app.glass

import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Send
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.xcluice.app.data.agoShort
import com.xcluice.app.state.App

@Composable
fun GlassStoryViewer() {
    val queue = App.storyQueue ?: return
    if (queue.isEmpty()) return
    val uIdx = App.storyU.coerceIn(0, queue.lastIndex)
    val uid = queue[uIdx]
    val items = App.storiesOf(uid)
    if (items.isEmpty()) {
        LaunchedEffect(uid) { App.closeStories() }
        return
    }
    val sIdx = App.storyI.coerceIn(0, items.lastIndex)
    val story = items[sIdx]
    val profile = App.profiles.firstOrNull { it.id == uid }
    val chatUser = App.chatUsers.firstOrNull { it.uid == uid }
    val name = profile?.name?.ifBlank { profile.username } ?: chatUser?.name ?: "Member"
    val photo = profile?.photo ?: chatUser?.photo
    val email = profile?.email ?: chatUser?.email ?: uid
    val isMine = App.user?.id == uid
    val progress = remember(story.id) { Animatable(0f) }

    fun next() {
        when {
            sIdx < items.lastIndex -> App.storyI = sIdx + 1
            uIdx < queue.lastIndex -> { App.storyU = uIdx + 1; App.storyI = 0 }
            else -> App.closeStories()
        }
    }

    fun prev() {
        when {
            sIdx > 0 -> App.storyI = sIdx - 1
            uIdx > 0 -> {
                val prevUid = queue[uIdx - 1]
                App.storyU = uIdx - 1
                App.storyI = (App.storiesOf(prevUid).size - 1).coerceAtLeast(0)
            }
        }
    }

    LaunchedEffect(story.id) {
        App.markSeen(story.id)
        if (story.kind != "video") {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(5500, easing = LinearEasing))
            next()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .zIndex(30f)
            .background(Color(0xFF04060E))
            .pointerInput(story.id) {
                detectTapGestures { pos ->
                    if (pos.x < size.width * 0.34f) prev() else next()
                }
            }
    ) {
        if (story.kind == "video") {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoPath(story.mediaUrl)
                        setOnPreparedListener { mp ->
                            mp.isLooping = false
                            start()
                        }
                        setOnCompletionListener { next() }
                        setOnErrorListener { _, _, _ -> next(); true }
                    }
                },
                update = { vv ->
                    // Keep active story URI synced
                    if (vv.tag != story.mediaUrl) {
                        vv.tag = story.mediaUrl
                        vv.setVideoPath(story.mediaUrl)
                        vv.start()
                    }
                },
                modifier = Modifier.fillMaxSize().align(Alignment.Center)
            )
        } else {
            AsyncImage(
                model = story.mediaUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top progress + glass author pill
        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items.forEachIndexed { idx, _ ->
                    val frac = when {
                        idx < sIdx -> 1f
                        idx == sIdx && story.kind != "video" -> progress.value
                        else -> 0f
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(0.28f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(frac)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                GlassPill(
                    strong = true,
                    contentPadding = PaddingValues(start = 5.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassAvatar(url = photo, fallbackKey = email, size = 32.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            GlassText(name, 13.sp, FontWeight.SemiBold, Color.White, maxLines = 1)
                            GlassText(agoShort(story.createdMs), 10.5.sp, FontWeight.Normal, Color.White.copy(0.75f))
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (isMine) {
                    GlassCircleButton(
                        icon = Icons.Rounded.DeleteOutline,
                        tint = GlassColors.danger,
                        size = 38.dp,
                        iconSize = 18.dp,
                        onClick = {
                            App.ask("Delete this story?", "Delete", true) {
                                App.deleteStory(story) { next() }
                            }
                        }
                    )
                    Spacer(Modifier.width(8.dp))
                }
                GlassCircleButton(
                    icon = Icons.Rounded.Close,
                    tint = Color.White,
                    size = 38.dp,
                    iconSize = 18.dp,
                    onClick = { App.closeStories() }
                )
            }
        }

        // Caption pill
        if (!story.caption.isNullOrBlank()) {
            GlassCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 22.dp)
                    .fillMaxWidth(),
                corner = 20.dp,
                strong = true,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                GlassText(story.caption, 14.5.sp, FontWeight.Medium, Color.White)
            }
        }
    }
}

@Composable
fun GlassStoryComposer() {
    val uri = App.storyDraft ?: return
    val ctx = LocalContext.current
    val mime = remember(uri) { ctx.contentResolver.getType(uri) ?: "" }
    val isVideo = mime.startsWith("video/")
    var caption by remember(uri) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = true,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize().zIndex(32f)
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFF04060E))) {
            if (isVideo) {
                AndroidView(
                    factory = { c ->
                        VideoView(c).apply {
                            setVideoURI(uri)
                            setOnPreparedListener { it.isLooping = true; start() }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCircleButton(
                    icon = Icons.Rounded.Close,
                    tint = Color.White,
                    onClick = { if (!busy) App.storyDraft = null }
                )
                Spacer(Modifier.width(12.dp))
                GlassText("New Story", 17.sp, FontWeight.Bold, Color.White)
            }

            GlassCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(16.dp)
                    .fillMaxWidth(),
                corner = 26.dp,
                strong = true,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassInput(
                        value = caption,
                        onValueChange = { caption = it },
                        placeholder = "Add a caption…",
                        modifier = Modifier.weight(1f),
                        corner = 22.dp
                    )
                    GlassPrimaryButton(
                        text = "Share",
                        icon = Icons.Rounded.Send,
                        loading = busy,
                        height = 48.dp,
                        onClick = {
                            if (busy) return@GlassPrimaryButton
                            busy = true
                            App.shareStory(uri, caption) { ok ->
                                busy = false
                                if (ok) App.storyDraft = null
                            }
                        }
                    )
                }
            }
        }
    }
}
