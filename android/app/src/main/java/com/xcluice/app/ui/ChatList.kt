package com.xcluice.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.viewinterop.AndroidView
import com.xcluice.app.data.ChatUser
import com.xcluice.app.data.Msg
import com.xcluice.app.data.parseMs
import com.xcluice.app.state.App
import com.xcluice.app.tg.TgChatListView
import com.xcluice.app.tg.TgDialogCell
import com.xcluice.app.tg.TgTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ChatTab() {
    if (App.user == null) {
        Box(
            Modifier.fillMaxSize().background(TgBg).padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                T("Sign in to chat", 19.sp, FontWeight.SemiBold, TgText)
                Spacer(Modifier.height(8.dp))
                T("Sign in from Settings to send messages, voice notes, and media.", 14.sp, FontWeight.Normal, TgSub)
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(TgBlue)
                        .clickable { App.guest = false }
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    T("Sign In", 15.sp, FontWeight.SemiBold, Color.White)
                }
            }
        }
        return
    }
    AnimatedContent(
        targetState = App.thread,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(tween(240)) { it / 2 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(240)) { -it / 5 } + fadeOut(tween(160)))
            } else {
                (slideInHorizontally(tween(240)) { -it / 5 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(240)) { it / 2 } + fadeOut(tween(160)))
            }
        },
        label = "tg_chat_nav"
    ) { peer ->
        if (peer != null) ChatThreadScreen(peer) else ChatListScreen()
    }
}

@Composable
fun ChatListScreen() {
    val me = App.user
    val mode = TgTheme.mode
    var showNewChat by remember { mutableStateOf(false) }
    var viewRef by remember { mutableStateOf<TgChatListView?>(null) }

    val storyPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) App.storyDraft = uri
    }

    BackHandler(enabled = showNewChat || viewRef?.isDrawerOpen == true || viewRef?.actionBar?.isSearchOpen == true) {
        when {
            showNewChat -> showNewChat = false
            viewRef?.isDrawerOpen == true -> viewRef?.closeDrawer()
            viewRef?.actionBar?.isSearchOpen == true -> viewRef?.actionBar?.closeSearch()
        }
    }

    val dialogItems = remember(
        me?.id, App.chatUsers, App.messages, App.readMap, App.typingFrom.toMap(),
        App.blocked, App.blockedBy, App.verifiedIds, App.verifiedEmails, App.stories, App.seen, App.tick
    ) {
        if (me == null) emptyList()
        else {
            val byPeer = HashMap<String, MutableList<Msg>>()
            for (m in App.messages) {
                if (App.isBlockedMsg(m)) continue
                val peer = when {
                    m.uid == me.id && m.toUid != null -> m.toUid
                    m.toUid == me.id && m.uid != me.id -> m.uid
                    else -> null
                } ?: continue
                byPeer.getOrPut(peer) { ArrayList() }.add(m)
            }

            val now = System.currentTimeMillis()
            val users = App.chatUsers.filter { it.uid != me.id && !App.isBlockedEither(it.uid) }
            val sorted = users.sortedByDescending { u ->
                byPeer[u.uid]?.maxOfOrNull { it.createdMs } ?: 0L
            }

            sorted.mapIndexed { idx, u ->
                val list = byPeer[u.uid].orEmpty()
                val last = list.maxByOrNull { it.createdMs }
                val readAt = App.readMap[u.uid] ?: 0L
                val unread = list.count { it.uid == u.uid && it.createdMs > readAt }
                val lastActiveMs = parseMs(u.lastActive)
                val isOnline = lastActiveMs > 0L && (now - lastActiveMs) < 120_000L
                val isTyping = (App.typingFrom[u.uid] ?: 0L) > now - 5_000L
                val hasStory = App.storiesOf(u.uid).isNotEmpty()
                val unseenStory = hasStory && App.hasUnseen(u.uid)

                val model = TgDialogCell.Model(
                    uid = u.uid,
                    name = u.name,
                    avatarUrl = u.photo,
                    preview = last?.preview ?: "Start a conversation",
                    isFromMe = last != null && last.uid == me.id,
                    isRead = last != null && last.uid == me.id && !last.temp,
                    isPending = last?.temp == true,
                    timeText = if (last != null) formatDialogTime(last.createdMs) else "",
                    unreadCount = unread,
                    isOnline = isOnline,
                    isTyping = isTyping,
                    isVerified = App.isVerified(u.uid, u.email),
                    hasStory = hasStory,
                    hasUnseenStory = unseenStory,
                    useDivider = idx < sorted.lastIndex
                )
                model to u
            }
        }
    }

    val storyQueue = remember(App.stories, App.seen, App.user?.id, App.blocked, App.blockedBy) {
        App.trayOrder()
    }

    Box(Modifier.fillMaxSize().background(TgBg)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TgChatListView(ctx).apply {
                    viewRef = this
                    callbacks = object : TgChatListView.Callbacks {
                        override fun onOpenChat(user: ChatUser) { App.openThread(user) }
                        override fun onOpenStories(queue: List<String>, idx: Int) { App.openStories(queue, idx, 0) }
                        override fun onAddStory() { storyPick.launch("image/*") }
                        override fun onNewChat() { showNewChat = true }
                        override fun onNavigateTab(tab: Int) { App.tab = tab }
                        override fun onSignOut() {
                            App.ask("Sign out of Xcluice?", "Sign Out", true) { App.signOut() }
                        }
                    }
                }
            },
            update = { view ->
                mode.let { view.applyTheme() }
                view.updateData(dialogItems, storyQueue, me?.id)
            }
        )

        if (showNewChat) {
            NewChatSheet(
                users = App.chatUsers.filter { it.uid != me?.id && !App.isBlockedEither(it.uid) },
                onPick = { u -> showNewChat = false; App.openThread(u) },
                onDismiss = { showNewChat = false }
            )
        }
    }
}

@Composable
private fun NewChatSheet(users: List<ChatUser>, onPick: (ChatUser) -> Unit, onDismiss: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(TgDialog)
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .padding(vertical = 12.dp)
        ) {
            T("New Message", 17.sp, FontWeight.SemiBold, TgText, Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
            Spacer(Modifier.height(4.dp))
            LazyColumn(Modifier.fillMaxWidth().height(340.dp)) {
                items(users, key = { it.uid }) { u ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(u) }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(u.photo, u.uid, 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                T(u.name, 15.5.sp, FontWeight.Medium, TgText, maxLines = 1)
                                if (App.isVerified(u.uid, u.email)) {
                                    Spacer(Modifier.width(4.dp))
                                    Tick(15.dp)
                                }
                            }
                            T(u.email.substringBefore("@"), 13.sp, FontWeight.Normal, TgTextSec, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private fun formatDialogTime(ms: Long): String {
    if (ms <= 0L) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = ms }
    return when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) ->
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms))
        now.timeInMillis - ms < 6 * 86_400_000L ->
            SimpleDateFormat("EEE", Locale.getDefault()).format(Date(ms))
        else ->
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ms))
    }
}
