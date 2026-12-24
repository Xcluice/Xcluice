package com.xcluice.app.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.data.ChatUser
import com.xcluice.app.data.agoShort
import com.xcluice.app.data.parseMs
import com.xcluice.app.state.App

internal fun isOnline(lastActive: String?): Boolean {
    val ms = parseMs(lastActive)
    if (ms <= 0L) return false
    return System.currentTimeMillis() - ms < 3 * 60_000L
}

@Composable
fun GlassChatTab() {
    if (App.user == null) {
        Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
            GlassCard(
                modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth(),
                corner = 26.dp,
                strong = true,
                contentPadding = PaddingValues(20.dp)
            ) {
                GlassEmptyState(
                    icon = Icons.Rounded.Lock,
                    title = "Sign in to chat",
                    subtitle = "Messages, voice notes, GIFs & reactions unlock when you sign in.",
                    actionLabel = "Sign in",
                    onAction = { App.signOut() }
                )
            }
        }
        return
    }

    AnimatedContent(
        targetState = App.thread,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith fadeOut()
            } else {
                fadeIn() togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
            }
        },
        label = "chatNav"
    ) { peer ->
        if (peer == null) GlassChatListScreen() else GlassChatThreadScreen(peer)
    }
}

@Composable
private fun GlassChatListScreen() {
    val me = App.user?.id ?: return
    val tick = App.tick
    var query by remember { mutableStateOf("") }
    var showBlockedSheet by remember { mutableStateOf(false) }

    val noOverlayAbove = App.profile == null && App.viewing == null && !App.composing &&
        !App.editingProfile && App.storyQueue == null && App.storyDraft == null && App.confirm == null

    LaunchedEffect(App.blocked.size) {
        if (App.blocked.isEmpty()) showBlockedSheet = false
    }

    BackHandler(enabled = App.tab == 1 && App.thread == null && noOverlayAbove && showBlockedSheet) {
        showBlockedSheet = false
    }
    BackHandler(enabled = App.tab == 1 && App.thread == null && noOverlayAbove && !showBlockedSheet && query.isNotEmpty()) {
        query = ""
    }

    val visibleUsers = remember(App.chatUsers, App.messages, App.blocked, query, tick) {
        val q = query.trim().lowercase()
        App.chatUsers
            .filter { it.uid != me && it.uid !in App.blocked }
            .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.email.lowercase().contains(q) }
            .sortedByDescending { u ->
                val lastMsg = App.messages.lastOrNull {
                    ((it.uid == me && it.toUid == u.uid) || (it.uid == u.uid && it.toUid == me)) && !App.isBlockedMsg(it)
                }
                lastMsg?.createdMs ?: parseMs(u.lastActive)
            }
    }

    val onlineUsers = remember(visibleUsers, tick) { visibleUsers.filter { isOnline(it.lastActive) } }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        contentPadding = PaddingValues(top = 14.dp, bottom = 108.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        item(key = "hdr") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        GlassKicker(if (onlineUsers.isNotEmpty()) "${onlineUsers.size} online now" else "Direct Messages")
                        Spacer(Modifier.height(1.dp))
                        GlassText("Messages", 28.sp, FontWeight.Bold, GlassColors.text, serif = true)
                    }
                    if (App.blocked.isNotEmpty()) {
                        GlassPill(
                            tint = GlassColors.dangerSoft,
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                            onClick = { showBlockedSheet = true }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIcon(Icons.Rounded.Block, GlassColors.danger, 13.dp)
                                Spacer(Modifier.width(4.dp))
                                GlassText("${App.blocked.size} blocked", 11.5.sp, FontWeight.Medium, GlassColors.danger)
                            }
                        }
                    }
                }

                GlassInput(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search conversations…",
                    leading = Icons.Rounded.Search,
                    corner = 24.dp,
                    trailing = if (query.isNotEmpty()) {
                        {
                            GlassIcon(
                                Icons.Rounded.Close,
                                GlassColors.textMuted,
                                17.dp,
                                modifier = Modifier.clickable { query = "" }.padding(4.dp)
                            )
                        }
                    } else null
                )

                if (onlineUsers.isNotEmpty() && query.isBlank()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        items(onlineUsers, key = { "on_${it.uid}" }) { u ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(60.dp).glassPress(scaleTo = 0.94f) { App.openThread(u) }
                            ) {
                                GlassAvatar(url = u.photo, fallbackKey = u.email, size = 52.dp, online = true)
                                Spacer(Modifier.height(4.dp))
                                GlassText(u.name.substringBefore(' '), 11.sp, FontWeight.Normal, GlassColors.textSub, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (!App.chatUsersLoaded && visibleUsers.isEmpty()) {
            items(4) { GlassShimmerCard(height = 72.dp) }
        } else if (visibleUsers.isEmpty()) {
            item(key = "empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.ChatBubbleOutline,
                    title = if (query.isNotBlank()) "No matches" else "No conversations yet",
                    subtitle = if (query.isNotBlank()) "Try another name." else "When people join Xcluice they'll appear here."
                )
            }
        } else {
            items(visibleUsers, key = { it.uid }) { u ->
                val threadMsgs = App.messages.filter {
                    ((it.uid == me && it.toUid == u.uid) || (it.uid == u.uid && it.toUid == me)) && !App.isBlockedMsg(it)
                }
                val last = threadMsgs.lastOrNull()
                val lastRead = App.readMap[u.uid] ?: 0L
                val unread = threadMsgs.count { it.uid == u.uid && it.createdMs > lastRead }
                val typingAt = App.typingFrom[u.uid] ?: 0L
                val typing = typingAt > 0L && System.currentTimeMillis() - typingAt < 5000L
                val verified = App.isVerified(u.uid, u.email)
                GlassConversationCard(
                    user = u,
                    preview = when {
                        typing -> "typing…"
                        last != null -> last.preview
                        else -> "Tap to start chatting"
                    },
                    isTyping = typing,
                    isSentByMe = last?.uid == me,
                    time = last?.let { agoShort(it.createdMs) } ?: u.lastActive?.let { agoShort(parseMs(it)) } ?: "",
                    unread = unread,
                    verified = verified,
                    online = isOnline(u.lastActive),
                    onClick = { App.openThread(u) }
                )
            }
        }
    }

    if (showBlockedSheet) {
        GlassBlockedUsersSheet(onDismiss = { showBlockedSheet = false })
    }
    }
}

@Composable
private fun GlassBlockedUsersSheet(onDismiss: () -> Unit) {
    val list = remember(App.blocked, App.chatUsers, App.profiles) {
        App.blocked.sorted().map { uid ->
            val cu = App.chatUsers.firstOrNull { it.uid == uid }
            val pr = App.profiles.firstOrNull { it.id == uid }
            val name = cu?.name?.takeIf { it.isNotBlank() }
                ?: pr?.name?.takeIf { it.isNotBlank() }
                ?: pr?.username?.takeIf { it.isNotBlank() }
                ?: "Blocked user"
            val email = cu?.email?.takeIf { it.isNotBlank() } ?: pr?.email ?: uid
            val photo = cu?.photo ?: pr?.photo
            Triple(uid, name, email to photo)
        }
    }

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
                .heightIn(max = 460.dp)
                .padding(horizontal = 14.dp, vertical = 96.dp)
                .navigationBarsPadding()
                .clickable(enabled = false) {},
            corner = 26.dp,
            strong = true,
            elevation = 14.dp,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        GlassKicker("Privacy")
                        GlassText("Blocked Users", 20.sp, FontWeight.Bold, GlassColors.text, serif = true)
                    }
                    GlassCircleButton(Icons.Rounded.Close, size = 34.dp, iconSize = 17.dp, onClick = onDismiss)
                }
                if (list.isEmpty()) {
                    GlassText("No blocked users.", 13.5.sp, FontWeight.Normal, GlassColors.textSub, serif = true)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list, key = { it.first }) { (uid, name, meta) ->
                            val (email, photo) = meta
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(GlassColors.surfaceSubtle)
                                    .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassAvatar(url = photo, fallbackKey = email, size = 40.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    GlassText(name, 14.5.sp, FontWeight.SemiBold, GlassColors.text, maxLines = 1, serif = true)
                                    if (email != uid) {
                                        GlassText(email, 11.5.sp, FontWeight.Normal, GlassColors.textMuted, maxLines = 1)
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                GlassPill(
                                    tint = GlassColors.blueSoft,
                                    borderColor = GlassColors.accentBorder,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    onClick = { App.unblockContact(uid, name) }
                                ) {
                                    GlassText("Unblock", 12.sp, FontWeight.SemiBold, GlassColors.blueInk)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassConversationCard(
    user: ChatUser,
    preview: String,
    isTyping: Boolean,
    isSentByMe: Boolean,
    time: String,
    unread: Int,
    verified: Boolean,
    online: Boolean,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().glassPress(scaleTo = 0.99f, onClick = onClick),
        corner = 22.dp,
        elevation = if (unread > 0) 3.dp else 1.5.dp,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassAvatar(url = user.photo, fallbackKey = user.email, size = 48.dp, online = online)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassText(
                        user.name.ifBlank { "Member" },
                        15.5.sp,
                        if (unread > 0) FontWeight.Bold else FontWeight.SemiBold,
                        GlassColors.text,
                        maxLines = 1,
                        serif = true,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (verified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedSeal(13.dp)
                    }
                    Spacer(Modifier.weight(1f))
                    GlassText(
                        time, 11.5.sp,
                        if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                        if (unread > 0) GlassColors.blueInk else GlassColors.textMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSentByMe && !isTyping) {
                        GlassIcon(Icons.Rounded.Check, GlassColors.textMuted, 14.dp)
                        Spacer(Modifier.width(4.dp))
                    }
                    GlassText(
                        preview,
                        13.sp,
                        if (unread > 0 || isTyping) FontWeight.Medium else FontWeight.Normal,
                        if (isTyping) GlassColors.greenInk else if (unread > 0) GlassColors.text else GlassColors.textSub,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    if (unread > 0) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier
                                .height(19.dp)
                                .clip(CircleShape)
                                .background(GlassColors.blue)
                                .padding(horizontal = 6.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassText(if (unread > 99) "99+" else unread.toString(), 10.5.sp, FontWeight.SemiBold, Color.White)
                        }
                    }
                }
            }
        }
    }
}
