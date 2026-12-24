package com.xcluice.app.glass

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
                corner = 28.dp,
                strong = true,
                contentPadding = PaddingValues(24.dp)
            ) {
                GlassEmptyState(
                    icon = Icons.Rounded.Lock,
                    title = "Sign in to chat",
                    subtitle = "Real-time messages, voice notes, GIFs & reactions unlock when you sign in.",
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
        if (peer == null) {
            GlassChatListScreen()
        } else {
            GlassChatThreadScreen(peer)
        }
    }
}

@Composable
private fun GlassChatListScreen() {
    val me = App.user?.id ?: return
    val tick = App.tick // react to 1s loop for typing/online freshness
    var query by remember { mutableStateOf("") }

    // Exclude blocked users from chat lists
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

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = 112.dp, start = 14.dp, end = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        item(key = "hdr") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        GlassText("Messages", 26.sp, FontWeight.ExtraBold, GlassColors.text)
                        GlassText(
                            if (onlineUsers.isNotEmpty()) "${onlineUsers.size} online now" else "${visibleUsers.size} people",
                            12.5.sp, FontWeight.Medium,
                            if (onlineUsers.isNotEmpty()) GlassColors.mint else GlassColors.textSub
                        )
                    }
                    if (App.blocked.isNotEmpty()) {
                        GlassPill(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIcon(Icons.Rounded.Block, GlassColors.danger, 14.dp)
                                Spacer(Modifier.width(5.dp))
                                GlassText("${App.blocked.size} blocked", 11.5.sp, FontWeight.Medium, GlassColors.textSub)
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
                                18.dp,
                                modifier = Modifier.clickable { query = "" }.padding(4.dp)
                            )
                        }
                    } else null
                )

                // Active online horizontal rail
                if (onlineUsers.isNotEmpty() && query.isBlank()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        items(onlineUsers, key = { "on_${it.uid}" }) { u ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(62.dp).glassPress(scaleTo = 0.92f) { App.openThread(u) }
                            ) {
                                GlassAvatar(url = u.photo, fallbackKey = u.email, size = 54.dp, online = true)
                                Spacer(Modifier.height(4.dp))
                                GlassText(u.name.substringBefore(' '), 11.sp, FontWeight.Medium, GlassColors.textSub, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (!App.chatUsersLoaded && visibleUsers.isEmpty()) {
            items(4) { GlassShimmerCard(height = 76.dp) }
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
        modifier = Modifier.fillMaxWidth().glassPress(scaleTo = 0.985f, onClick = onClick),
        corner = 24.dp,
        strong = unread > 0,
        tint = if (unread > 0) GlassColors.accentCyan.copy(0.10f) else null,
        elevation = if (unread > 0) 14.dp else 8.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassAvatar(url = user.photo, fallbackKey = user.email, size = 50.dp, online = online)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassText(user.name.ifBlank { "Member" }, 15.sp, FontWeight.SemiBold, GlassColors.text, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    if (verified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedSeal(14.dp)
                    }
                    Spacer(Modifier.weight(1f))
                    GlassText(
                        time, 11.5.sp,
                        if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                        if (unread > 0) GlassColors.accentCyan else GlassColors.textMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSentByMe && !isTyping) {
                        GlassIcon(Icons.Rounded.DoneAll, GlassColors.accentCyan.copy(0.8f), 14.dp)
                        Spacer(Modifier.width(4.dp))
                    }
                    GlassText(
                        preview,
                        13.sp,
                        if (unread > 0 || isTyping) FontWeight.Medium else FontWeight.Normal,
                        if (isTyping) GlassColors.accentCyan else if (unread > 0) GlassColors.text else GlassColors.textSub,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    if (unread > 0) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier
                                .height(20.dp)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(GlassColors.accentCyan, GlassColors.orbB)))
                                .padding(horizontal = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassText(if (unread > 99) "99+" else unread.toString(), 11.sp, FontWeight.Bold, Color.White)
                        }
                    }
                }
            }
        }
    }
}
