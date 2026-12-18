package com.xcluice.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.data.ChatUser
import com.xcluice.app.data.Msg
import com.xcluice.app.data.agoShort
import com.xcluice.app.data.parseMs
import com.xcluice.app.state.App

private data class ChatRow(
    val u: ChatUser, val last: Msg?, val lastTs: Long, val fromThem: Boolean,
    val unreadCount: Int, val activeNow: Boolean, val act: Long
)

val Green = TgOnline

@Composable
fun ChatTab() {
    val me = App.user
    if (me == null) { ChatGate(); return }
    var last by remember { mutableStateOf<ChatUser?>(null) }
    val t = App.thread
    if (t != null) last = t
    BackHandler(t != null) { App.closeThread() }
    Box(Modifier.fillMaxSize().background(TgBg)) {
        val par by animateFloatAsState(if (t != null) 1f else 0f, tween(280, easing = OutExpo), label = "par")
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { translationX = -par * size.width * 0.24f }
                .drawWithContent { drawContent(); if (par > 0f) drawRect(Color.Black.copy(alpha = 0.42f * par)) }
        ) { ChatList() }
        AnimatedVisibility(
            visible = t != null,
            enter = slideInHorizontally(tween(280, easing = OutExpo)) { it },
            exit = slideOutHorizontally(tween(220, easing = OutExpo)) { it }
        ) {
            last?.let { ChatThread(it) }
        }
    }
}

@Composable
private fun ChatGate() {
    Box(Modifier.fillMaxSize().background(TgBg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.enter(0).padding(32.dp)) {
            Box(Modifier.size(80.dp).clip(CircleShape).background(TgBlue), contentAlignment = Alignment.Center) {
                Glyph(G.SEND, 34.dp, Color.White, filled = true)
            }
            Spacer(Modifier.height(20.dp))
            T("Sign in to Chats", 21.sp, FontWeight.SemiBold, TgText, align = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            T("Sign in to message everyone on Xcluice.", 14.5f.sp, color = TgSub, align = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            BtnWhite("Sign In", Modifier.width(200.dp)) { App.guest = false }
        }
    }
}

/** 1:1 port of Telegram DialogsActivity + DialogCell (night.attheme). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatList() {
    val me = App.user ?: return
    var searchOpen by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    val fr = remember { FocusRequester() }
    LaunchedEffect(searchOpen) { if (searchOpen) runCatching { fr.requestFocus() } else q = "" }
    BackHandler(searchOpen) { searchOpen = false }

    val users = App.chatUsers
    val msgs = App.messages
    val reads = App.readMap
    val blocked = App.blocked
    val blockedBy = App.blockedBy
    val blockedAt = App.blockedAt
    val bucket = App.tick / 15000L
    val rows = remember(users, msgs, reads, q, bucket, blocked, blockedBy, blockedAt) {
        val now = System.currentTimeMillis()
        val latest = HashMap<String, Msg>()
        val unreadCounts = HashMap<String, Int>()
        for (m in msgs) {
            if (App.isBlockedMsg(m)) continue
            val to = m.toUid ?: continue
            val peer = if (m.uid == me.id) to else if (to == me.id) m.uid else continue
            latest[peer] = m
            if (m.uid == peer && m.createdMs > (reads[peer] ?: 0L)) {
                unreadCounts[peer] = (unreadCounts[peer] ?: 0) + 1
            }
        }
        users.distinctBy { it.uid }.filter { it.uid != me.id }.map { u ->
            val last: Msg? = latest[u.uid]
            val lastTs = last?.createdMs ?: 0L
            val fromThem = last != null && last.uid == u.uid
            val isBlk = u.uid in blocked || u.uid in blockedBy
            val uCount = if (isBlk) 0 else (unreadCounts[u.uid] ?: 0)
            val act = parseMs(u.lastActive)
            val active = !isBlk && u.lastActive != null && now - act < 60_000
            ChatRow(u, last, lastTs, fromThem, uCount, active, if (isBlk) 0L else act)
        }.filter { q.isBlank() || it.u.name.lowercase().contains(q.trim().lowercase()) }
            .sortedWith(compareByDescending<ChatRow> { it.unreadCount > 0 }.thenByDescending { it.lastTs }.thenByDescending { it.act })
    }

    Box(Modifier.fillMaxSize().background(TgBg)) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().background(TgBar).statusBarsPadding().height(54.dp)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                AnimatedContent(
                    targetState = searchOpen,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                    label = "tgSearchBar"
                ) { searching ->
                    if (!searching) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.pressable(true, 0.9f) { App.tab = 2 }) {
                                Avatar(me.avatarUrl, me.email, 32.dp)
                            }
                            Spacer(Modifier.width(14.dp))
                            T("Chats", 20.sp, FontWeight.SemiBold, TgText, modifier = Modifier.weight(1f))
                            Box(
                                Modifier.size(40.dp).pressable(true, 0.86f) { searchOpen = true }.clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Glyph(G.SEARCH, 21.dp, TgText, sw = 2.1f)
                            }
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(40.dp).pressable(true, 0.86f) { searchOpen = false }.clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Glyph(G.BACK, 22.dp, TgText, sw = 2.2f)
                            }
                            Spacer(Modifier.width(6.dp))
                            BasicTextField(
                                value = q, onValueChange = { q = it }, singleLine = true,
                                textStyle = TextStyle(color = TgText, fontSize = 17.sp),
                                cursorBrush = SolidColor(TgBlue),
                                modifier = Modifier.weight(1f).focusRequester(fr),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (q.isEmpty()) T("Search", 17.sp, color = Color(0x82FFFFFF))
                                        inner()
                                    }
                                }
                            )
                            if (q.isNotEmpty()) {
                                Box(
                                    Modifier.size(38.dp).pressable(true, 0.86f) { q = "" }.clip(CircleShape),
                                    contentAlignment = Alignment.Center
                                ) { Glyph(G.CLOSE, 18.dp, TgHint, sw = 2.2f) }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !searchOpen,
                enter = expandVertically(tween(220, easing = OutExpo)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                StoryTray()
            }

            if (!App.chatUsersLoaded) {
                val t = rememberInfiniteTransition(label = "sk")
                val a by t.animateFloat(0.4f, 0.9f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "a")
                Column(Modifier.graphicsLayer { alpha = a }) {
                    repeat(8) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(54.dp).clip(CircleShape).background(TgDialogGray))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.height(14.dp).width(136.dp).clip(RoundedCornerShape(6.dp)).background(TgDialogGray))
                                Box(Modifier.height(12.dp).width(210.dp).clip(RoundedCornerShape(6.dp)).background(TgIn))
                            }
                        }
                    }
                }
            } else if (rows.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(top = 72.dp).enter(0, 12.dp), contentAlignment = Alignment.TopCenter) {
                    T(if (q.isNotBlank()) "No results for \"$q\"" else "No chats yet", 15.sp, color = TgSub)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 130.dp)) {
                    items(rows, key = { it.u.uid }) { r ->
                        DialogCellView(r, Modifier.animateItemPlacement(spring(0.84f, Spring.StiffnessMediumLow)))
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !searchOpen,
            enter = scaleIn(spring(0.65f, Spring.StiffnessMedium), 0.7f) + fadeIn(tween(160)),
            exit = scaleOut(tween(130), 0.7f) + fadeOut(tween(130)),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 84.dp)
        ) {
            Box(
                Modifier.size(56.dp)
                    .shadow(6.dp, CircleShape)
                    .pressable(true, 0.9f) { searchOpen = true }
                    .clip(CircleShape).background(TgFab),
                contentAlignment = Alignment.Center
            ) { Glyph(G.EDIT, 22.dp, Color.White, sw = 2.1f) }
        }
    }
}

@Composable
private fun DialogCellView(r: ChatRow, modifier: Modifier = Modifier) {
    val u = r.u
    val isBlocked = u.uid in App.blocked
    val hasStory = !isBlocked && App.storiesOf(u.uid).isNotEmpty()
    Row(
        modifier.fillMaxWidth()
            .pressable(true, 0.985f) { App.openThread(u) }
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(58.dp).padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
            StoryRing(if (hasStory) u.uid else null, 56.dp) {
                Avatar(
                    u.photo, u.email.ifBlank { u.name },
                    if (hasStory) 48.dp else 54.dp,
                    Modifier.pressable(true, 0.9f) { App.openProfile(com.xcluice.app.data.Who(u.name, u.email, u.photo, u.uid)) }
                )
            }
            if (r.activeNow) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 2.dp)
                        .size(14.dp).clip(CircleShape).background(TgBg).padding(2.dp)
                        .clip(CircleShape).background(TgOnline)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(
            Modifier.weight(1f)
                .drawBehind {
                    drawLine(TgDivider, Offset(0f, size.height), Offset(size.width, size.height), 0.75.dp.toPx())
                }
                .padding(end = 14.dp, top = 11.dp, bottom = 11.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                T(u.name, 16.5f.sp, FontWeight.SemiBold, TgName, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                if (App.isVerified(u.uid, u.email)) Tick(15.dp)
                Spacer(Modifier.weight(1f))
                if (r.last != null && !r.fromThem && !isBlocked) {
                    TgCheckmarks(sending = r.last.temp, doubleCheck = true, tint = TgCheck, dp = 14.dp)
                }
                if (r.last != null) {
                    T(agoShort(r.lastTs), 12.5f.sp, color = TgDate, maxLines = 1)
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val last = r.last
                if (isBlocked) {
                    T("Blocked", 15.sp, color = TgRed, maxLines = 1, modifier = Modifier.weight(1f))
                } else if (last == null) {
                    T(
                        if (r.activeNow) "online" else "Tap to start chatting",
                        15.sp,
                        color = if (r.activeNow) TgOnline else TgSub,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        if (!r.fromThem) {
                            T("You: ", 15.sp, FontWeight.Normal, TgNameMsg, maxLines = 1)
                        }
                        T(last.preview.replace('\n', ' '), 15.sp, color = TgSub, maxLines = 1, modifier = Modifier.weight(1f))
                    }
                }
                AnimatedVisibility(
                    visible = r.unreadCount > 0,
                    enter = scaleIn(spring(0.55f, Spring.StiffnessMedium)) + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Box(
                        Modifier.widthIn(min = 22.dp).height(22.dp)
                            .clip(CircleShape).background(TgBadge)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        T(if (r.unreadCount > 99) "99+" else r.unreadCount.toString(), 12.5f.sp, FontWeight.Bold, Color.White, maxLines = 1)
                    }
                }
            }
        }
    }
}
