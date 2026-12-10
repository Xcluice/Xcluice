package com.xcluice.app.ui

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import coil.compose.AsyncImage
import com.xcluice.app.data.Api
import com.xcluice.app.data.ChatUser
import com.xcluice.app.data.Msg
import com.xcluice.app.data.Recorder
import com.xcluice.app.data.VoicePlayer
import com.xcluice.app.data.parseMs
import com.xcluice.app.state.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import java.time.format.TextStyle as JTextStyle

private sealed class TItem {
    abstract val key: String
    class Day(val label: String, override val key: String) : TItem()
    class Head(val m: Msg, val isMe: Boolean, val first: Boolean) : TItem() { override val key = "h${m.id}" }
    class Bubble(val m: Msg, val isMe: Boolean) : TItem() { override val key = "m${m.id}" }
}

private val QUICK = listOf("❤️", "😂", "😮", "😢", "👍", "🔥")
private val ZONE: ZoneId get() = ZoneId.systemDefault()
private val CLOCK = DateTimeFormatter.ofPattern("h:mm a")

private fun fmtClock(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZONE).format(CLOCK)

private fun dayLabel(ms: Long): String {
    val d = Instant.ofEpochMilli(ms).atZone(ZONE).toLocalDate()
    val today = LocalDate.now(ZONE)
    val diff = ChronoUnit.DAYS.between(d, today)
    return when {
        diff <= 0 -> "Today"
        diff == 1L -> "Yesterday"
        diff < 7 -> d.dayOfWeek.getDisplayName(JTextStyle.FULL, Locale.getDefault())
        else -> d.format(DateTimeFormatter.ofPattern(if (d.year != today.year) "d MMM yyyy" else "d MMM"))
    }
}

private fun fmtDur(s: Float): String {
    val t = s.toInt().coerceAtLeast(0)
    return "${t / 60}:${(t % 60).toString().padStart(2, '0')}"
}

private fun barHeights(id: Long, n: Int = 30): List<Float> {
    var h = id.toString().fold(0L) { a, c -> (a * 31 + c.code) and 0xFFFFFFFFL }
    return List(n) {
        h = (h * 1664525L + 1013904223L) and 0xFFFFFFFFL
        (28 + ((h shr 8) % 72)).toFloat() / 100f
    }
}

@Composable
fun ChatThread(person: ChatUser) {
    val me = App.user ?: return
    remember(person.uid) { App.threadMessages().forEach { App.renderedIds.add(it.id) }; 0 }

    val msgs = App.threadMessages()
    val rx = App.reactions
    var selectedIds by remember(person.uid) { mutableStateOf<Set<Long>>(emptySet()) }
    var draftImages by remember(person.uid) { mutableStateOf<List<Uri>>(emptyList()) }
    var viewingImage by remember(person.uid) { mutableStateOf<Msg?>(null) }

    val selectedMsgs = remember(msgs, selectedIds) {
        if (selectedIds.isEmpty()) emptyList() else msgs.filter { it.id in selectedIds }
    }
    LaunchedEffect(selectedMsgs.size, selectedIds.size) {
        if (selectedIds.isNotEmpty() && selectedMsgs.isEmpty()) selectedIds = emptySet()
    }
    BackHandler(selectedIds.isNotEmpty()) { selectedIds = emptySet() }

    fun toggleSelect(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    val items = remember(msgs) {
        val unique = msgs.distinctBy { it.id }
        val out = ArrayList<TItem>()
        var prev: Msg? = null
        var prevDay = ""
        for (m in unique) {
            val day = Instant.ofEpochMilli(m.createdMs).atZone(ZONE).toLocalDate().toString()
            val newDay = day != prevDay
            val newGroup = prev == null || newDay || prev.uid != m.uid || (m.createdMs - prev.createdMs) > 5 * 60_000
            if (newDay) out.add(TItem.Day(dayLabel(m.createdMs), "d_${day}_${m.id}"))
            val isMe = m.uid == me.id
            if (newGroup) out.add(TItem.Head(m, isMe, prev == null || newDay))
            out.add(TItem.Bubble(m, isMe))
            prev = m; prevDay = day
        }
        out
    }

    val isBlockedByMe = person.uid in App.blocked
    val isBlockedByThem = person.uid in App.blockedBy

    Box(Modifier.fillMaxSize().background(Color.Black).blockTouches()) {
        Column(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = selectedMsgs.isNotEmpty(),
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "hdr"
            ) { selecting ->
                if (selecting) {
                    SelectionHeader(
                        selected = selectedMsgs,
                        meId = me.id,
                        onClear = { selectedIds = emptySet() }
                    )
                } else {
                    ThreadHeader(person)
                }
            }
            AnimatedVisibility(
                visible = selectedMsgs.size == 1 && selectedMsgs.first().id > 0 && !isBlockedByMe && !isBlockedByThem,
                enter = expandVertically(tween(220, easing = OutExpo)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
            ) {
                val target = selectedMsgs.firstOrNull()
                if (target != null) {
                    val myEmoji = rx.firstOrNull { it.messageId == target.id && it.uid == me.id }?.emoji
                    Row(
                        Modifier.fillMaxWidth().background(Ink.copy(alpha = 0.96f))
                            .drawBehind { drawLine(Hair, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QUICK.forEachIndexed { idx, e ->
                            Box(
                                Modifier.size(44.dp).popInDelay(idx * 28L).pressable(true, 0.82f) {
                                    App.react(target.id, e)
                                    selectedIds = emptySet()
                                }.clip(CircleShape).background(if (e == myEmoji) Color(0x380FADFF) else Glass),
                                contentAlignment = Alignment.Center
                            ) { T(e, 24.sp) }
                        }
                    }
                }
            }
            ThreadMessages(
                items = items,
                rx = rx,
                selectedIds = selectedIds,
                onToggleSelect = { toggleSelect(it) },
                onOpenImage = { viewingImage = it },
                modifier = Modifier.weight(1f)
            )
            val footerState = when {
                isBlockedByMe -> 1
                isBlockedByThem -> 2
                else -> 0
            }
            AnimatedContent(
                targetState = footerState,
                transitionSpec = { (fadeIn(tween(200)) + slideInVertically(tween(240, easing = OutExpo)) { it / 3 }) togetherWith fadeOut(tween(140)) },
                label = "footer"
            ) { st ->
                when (st) {
                    1 -> Row(
                        Modifier.fillMaxWidth().background(Ink).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        T("You blocked ${person.name}", 14.sp, color = Muted, modifier = Modifier.weight(1f))
                        Box(Modifier.pressable(true, 0.92f) { App.unblockContact(person.uid, person.name) }.clip(CircleShape).background(Color.White).padding(horizontal = 16.dp, vertical = 9.dp)) {
                            T("Unblock", 13.sp, FontWeight.Bold, Color.Black)
                        }
                    }
                    2 -> Row(
                        Modifier.fillMaxWidth().background(Ink).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                    ) {
                        T("You can't message ${person.name}", 14.sp, color = Muted, align = TextAlign.Center)
                    }
                    else -> Composer(
                        onPickImages = { uris -> if (uris.isNotEmpty()) draftImages = uris },
                        onReceiveKeyboardMedia = { file, mime -> App.sendKeyboardMedia(file, mime) }
                    )
                }
            }
        }

        // WhatsApp-style image preview & caption composer overlay
        AnimatedVisibility(
            visible = draftImages.isNotEmpty(),
            enter = fadeIn(tween(180)) + scaleIn(tween(240, easing = OutExpo), 0.96f),
            exit = fadeOut(tween(150)) + scaleOut(tween(150), 0.96f)
        ) {
            ImageDraftOverlay(
                uris = draftImages,
                recipientName = person.name,
                onUpdateUris = { draftImages = it },
                onClose = { draftImages = emptyList() },
                onSend = { uris, cap ->
                    draftImages = emptyList()
                    App.sendImages(uris, cap)
                }
            )
        }

        // WhatsApp-style full-screen pinch-to-zoom image / GIF viewer
        AnimatedVisibility(
            visible = viewingImage != null,
            enter = fadeIn(tween(180)) + scaleIn(tween(240, easing = OutExpo), 0.94f),
            exit = fadeOut(tween(150)) + scaleOut(tween(150), 0.96f)
        ) {
            viewingImage?.let { imgMsg ->
                ChatImageViewer(msg = imgMsg, onClose = { viewingImage = null })
            }
        }
    }
}

@Composable
private fun SelectionHeader(selected: List<Msg>, meId: String, onClear: () -> Unit) {
    val clip = LocalClipboardManager.current
    val single = selected.singleOrNull()
    val copyable = selected.mapNotNull { m ->
        when {
            m.isAudio -> null
            m.isImage -> m.imageCaption.takeIf { it.isNotBlank() }?.let { m.name to it }
            else -> m.name to m.text
        }
    }
    val allMine = selected.isNotEmpty() && selected.all { it.uid == meId && it.id > 0 }

    Row(
        Modifier.fillMaxWidth().background(Panel2).statusBarsPadding()
            .drawBehind { drawLine(Hair, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier.size(36.dp).pressable(true, 0.86f) { onClear() }.clip(CircleShape).background(Glass),
            contentAlignment = Alignment.Center
        ) { Glyph(G.CLOSE, 18.dp, Color.White, sw = 2.4f) }
        Spacer(Modifier.width(4.dp))
        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = selected.size,
                transitionSpec = {
                    val up = targetState > initialState
                    (slideInVertically(tween(180)) { if (up) it else -it } + fadeIn(tween(150))) togetherWith
                        (slideOutVertically(tween(140)) { if (up) -it else it } + fadeOut(tween(120)))
                },
                label = "selCnt"
            ) { n ->
                T("$n", 18.sp, FontWeight.Bold, Color.White)
            }
        }
        AnimatedVisibility(single != null, enter = scaleIn(tween(180), 0.7f) + fadeIn(), exit = scaleOut(tween(120), 0.7f) + fadeOut()) {
            Box(
                Modifier.size(38.dp).pressable(true, 0.86f) { single?.let { App.reply = it }; onClear() }.clip(CircleShape).background(Glass),
                contentAlignment = Alignment.Center
            ) { Glyph(G.REPLY, 19.dp, Color.White) }
        }
        AnimatedVisibility(copyable.isNotEmpty(), enter = scaleIn(tween(180), 0.7f) + fadeIn(), exit = scaleOut(tween(120), 0.7f) + fadeOut()) {
            Box(
                Modifier.size(38.dp).pressable(true, 0.86f) {
                    val out = if (copyable.size == 1) copyable.first().second
                    else copyable.joinToString("\n") { "${it.first}: ${it.second}" }
                    clip.setText(AnnotatedString(out))
                    App.toast(if (copyable.size == 1) "Copied" else "Copied ${copyable.size} messages")
                    onClear()
                }.clip(CircleShape).background(Glass),
                contentAlignment = Alignment.Center
            ) { Glyph(G.COPY, 19.dp, Color.White) }
        }
        AnimatedVisibility(allMine, enter = scaleIn(tween(180), 0.7f) + fadeIn(), exit = scaleOut(tween(120), 0.7f) + fadeOut()) {
            Box(
                Modifier.size(38.dp).pressable(true, 0.86f) {
                    val count = selected.size
                    val msg = if (count == 1) "Delete this message for everyone? It disappears from every chat and can't be undone."
                    else "Delete $count messages for everyone? They disappear from every chat and can't be undone."
                    val toDelete = selected.toList()
                    onClear()
                    App.ask(msg, "Delete", true) { App.deleteMessages(toDelete) }
                }.clip(CircleShape).background(Glass),
                contentAlignment = Alignment.Center
            ) { Glyph(G.TRASH, 19.dp, Color.White) }
        }
    }
}

@Composable
private fun ThreadHeader(person: ChatUser) {
    App.tick // observe 1s tick for active/typing freshness
    val isBlk = App.isBlockedEither(person.uid)
    val u = App.chatUsers.firstOrNull { it.uid == person.uid }
    val age = if (!isBlk && u?.lastActive != null) System.currentTimeMillis() - parseMs(u.lastActive) else Long.MAX_VALUE
    val typing = !isBlk && System.currentTimeMillis() - (App.typingFrom[person.uid] ?: 0L) < 3200L
    val active = !isBlk && age < 60_000
    val statusKey = when {
        person.uid in App.blocked -> "blk"
        typing -> "typ"
        active -> "act"
        age < 86_400_000L -> "ago:${com.xcluice.app.data.agoShort(parseMs(u?.lastActive))}"
        else -> ""
    }

    Row(
        Modifier.fillMaxWidth().background(Ink.copy(alpha = 0.96f)).statusBarsPadding()
            .drawBehind { drawLine(Hair, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(36.dp).pressable(true, 0.86f) { App.closeThread() }.clip(CircleShape).background(Glass),
            contentAlignment = Alignment.Center
        ) { Glyph(G.BACK, 22.dp, Color.White, sw = 2.4f) }
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Avatar(person.photo, person.email.ifBlank { person.name }, 38.dp, Modifier.pressable(true, 0.88f) { App.openProfile(com.xcluice.app.data.Who(person.name, person.email, person.photo, person.uid)) })
            if (active) {
                val t = rememberInfiniteTransition(label = "hd")
                val s by t.animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "s")
                Box(
                    Modifier.align(Alignment.BottomEnd).size(13.dp).graphicsLayer { scaleX = s; scaleY = s }
                        .border(2.dp, Color.Black, CircleShape).padding(2.dp).clip(CircleShape).background(Green)
                )
            }
        }
        Column(Modifier.weight(1f).pressable(true, 0.98f) { App.openProfile(com.xcluice.app.data.Who(person.name, person.email, person.photo, person.uid)) }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                T(person.name, 17.sp, FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f, fill = false), spacing = (-0.1).sp)
                if (App.isVerified(person.uid, person.email)) Tick(14.dp)
            }
            Box(Modifier.height(16.dp), contentAlignment = Alignment.CenterStart) {
                AnimatedContent(
                    targetState = statusKey,
                    transitionSpec = { (slideInVertically(tween(200)) { it / 2 } + fadeIn(tween(180))) togetherWith (slideOutVertically(tween(150)) { -it / 2 } + fadeOut(tween(140))) },
                    label = "status"
                ) { st ->
                    when {
                        st == "blk" -> T("Blocked", 12.sp, color = Muted)
                        st == "typ" -> TypingDots()
                        st == "act" -> T("Active now", 12.sp, color = Green)
                        st.startsWith("ago:") -> T("Active ${st.removePrefix("ago:")} ago", 12.sp, color = Muted)
                        else -> Spacer(Modifier.height(1.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TypingDots() {
    val t = rememberInfiniteTransition(label = "ty")
    Row(verticalAlignment = Alignment.CenterVertically) {
        T("typing", 12.sp, FontWeight.SemiBold, Color(0xFF0FADFF))
        Spacer(Modifier.width(3.dp))
        for (i in 0 until 3) {
            val y by t.animateFloat(
                0f, 1f,
                infiniteRepeatable(tween(1100, delayMillis = i * 150, easing = LinearEasing), RepeatMode.Restart), label = "d$i"
            )
            Box(
                Modifier.padding(start = 2.dp).size(4.dp)
                    .graphicsLayer {
                        val k = if (y < 0.3f) sin(y / 0.3f * PI.toFloat()) else 0f
                        translationY = -3.dp.toPx() * k
                        alpha = 0.4f + 0.6f * k
                    }
                    .clip(CircleShape).background(Color(0xFF0FADFF))
            )
        }
    }
}

@Composable
private fun ThreadMessages(
    items: List<TItem>,
    rx: List<com.xcluice.app.data.Reaction>,
    selectedIds: Set<Long>,
    onToggleSelect: (Long) -> Unit,
    onOpenImage: (Msg) -> Unit,
    modifier: Modifier
) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var prevSize by remember { mutableIntStateOf(0) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)

    val showJumpDown by remember {
        derivedStateOf {
            val li = state.layoutInfo
            val lastVisible = li.visibleItemsInfo.lastOrNull()?.index ?: 0
            li.totalItemsCount > 4 && lastVisible < li.totalItemsCount - 3
        }
    }

    LaunchedEffect(items.size) {
        if (items.isNotEmpty()) {
            val lastVisible = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val wasAtBottom = prevSize == 0 || lastVisible >= prevSize - 2
            val lastIsMine = (items.last() as? TItem.Bubble)?.isMe == true
            if (prevSize == 0) state.scrollToItem(items.lastIndex)
            else if (wasAtBottom || lastIsMine) state.animateScrollToItem(items.lastIndex)
        }
        prevSize = items.size
    }
    LaunchedEffect(imeBottom > 0) { if (items.isNotEmpty()) state.scrollToItem(items.lastIndex) }

    fun jumpTo(id: Long) {
        val idx = items.indexOfFirst { it is TItem.Bubble && it.m.id == id }
        if (idx < 0) { App.toast("Original message deleted"); return }
        scope.launch {
            state.animateScrollToItem(idx)
            App.flashId = id
            delay(1200)
            if (App.flashId == id) App.flashId = null
        }
    }

    val byId = remember(App.messages) { App.messages.associateBy { it.id } }
    val rxBy = remember(rx) { rx.groupBy { it.messageId } }
    val selecting = selectedIds.isNotEmpty()

    if (items.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            T("No chats yet — say hi 👋", 14.sp, color = Muted, modifier = Modifier.enter(0))
        }
        return
    }

    Box(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), state = state) {
            itemsIndexed(items, key = { _, it -> it.key }) { _, it ->
                when (it) {
                    is TItem.Day -> Box(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.clip(CircleShape).background(Glass).padding(horizontal = 12.dp, vertical = 4.dp)) {
                            T(it.label, 12.sp, FontWeight.SemiBold, Muted)
                        }
                    }
                    is TItem.Head -> Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 3.dp),
                        horizontalArrangement = if (it.isMe) Arrangement.End else Arrangement.Start
                    ) {
                        if (!it.isMe) {
                            T(it.m.name.uppercase(), 11.5f.sp, FontWeight.ExtraBold, Color(0xFF0FADFF), spacing = 0.6.sp)
                            Spacer(Modifier.width(8.dp))
                        }
                        T(fmtClock(it.m.createdMs), 11.sp, color = Color(0xFF6B6B70))
                    }
                    is TItem.Bubble -> BubbleRow(
                        m = it.m,
                        isMe = it.isMe,
                        byId = byId,
                        rs = rxBy[it.m.id].orEmpty(),
                        me = App.user?.id ?: "",
                        selected = it.m.id in selectedIds,
                        selecting = selecting,
                        onToggleSelect = { onToggleSelect(it.m.id) },
                        onOpenImage = { onOpenImage(it.m) },
                        onJump = { jumpTo(it) }
                    )
                }
            }
            item(key = "pad") { Spacer(Modifier.height(10.dp)) }
        }

        AnimatedVisibility(
            visible = showJumpDown,
            enter = scaleIn(spring(0.65f, Spring.StiffnessMedium), 0.7f) + fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 2 },
            exit = scaleOut(tween(130), 0.7f) + fadeOut(tween(130)) + slideOutVertically(tween(140)) { it / 2 },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 12.dp)
        ) {
            Box(
                Modifier.size(38.dp).pressable(true, 0.86f) {
                    scope.launch { if (items.isNotEmpty()) state.animateScrollToItem(items.lastIndex) }
                }.clip(CircleShape).background(Panel2).border(1.dp, Hair, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.graphicsLayer { rotationZ = -90f }) {
                    Glyph(G.BACK, 18.dp, Color.White, sw = 2.4f)
                }
            }
        }
    }
}

@Composable
private fun BubbleRow(
    m: Msg,
    isMe: Boolean,
    byId: Map<Long, Msg>,
    rs: List<com.xcluice.app.data.Reaction>,
    me: String,
    selected: Boolean,
    selecting: Boolean,
    onToggleSelect: () -> Unit,
    onOpenImage: () -> Unit,
    onJump: (Long) -> Unit
) {
    val pop = remember { !App.renderedIds.contains(m.id) }
    val a = remember { Animatable(if (pop) 0f else 1f) }
    LaunchedEffect(Unit) {
        App.renderedIds.add(m.id)
        if (pop) a.animateTo(1f, spring(0.62f, 380f))
    }
    val haptic = LocalHapticFeedback.current
    val maxW = (LocalConfiguration.current.screenWidthDp * 0.8f).dp
    val flash by animateColorAsState(if (App.flashId == m.id) Color(0x33FFFFFF) else Color.Transparent, tween(450), label = "fl")
    val selBg by animateColorAsState(if (selected) Color(0x280FADFF) else Color.Transparent, tween(160), label = "sel")

    Row(
        Modifier.fillMaxWidth()
            .background(selBg)
            .pointerInput(m.id, selecting, m.isImage) {
                detectTapGestures(
                    onTap = {
                        if (selecting) onToggleSelect()
                        else if (m.isImage) onOpenImage()
                    },
                    onDoubleTap = { if (!selecting) App.react(m.id, QUICK[0]) else onToggleSelect() },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleSelect()
                    }
                )
            }
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .graphicsLayer {
                alpha = a.value.coerceIn(0f, 1f)
                val v = a.value
                translationY = (1f - v) * 14.dp.toPx()
                scaleX = 0.95f + 0.05f * v; scaleY = 0.95f + 0.05f * v
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (isMe) 1f else 0f, 1f)
            },
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = if (isMe) Alignment.End else Alignment.Start) {
            Box(Modifier.widthIn(max = maxW)) {
                val shape = RoundedCornerShape(20.dp, 20.dp, if (isMe) 6.dp else 20.dp, if (isMe) 20.dp else 6.dp)
                val transparentBubble = m.isSticker && m.replyTo == null && m.imageCaption.isBlank()
                Box(
                    Modifier
                        .clip(shape)
                        .then(
                            when {
                                transparentBubble -> Modifier.background(Color.Transparent)
                                isMe -> Modifier.background(Brush.linearGradient(listOf(Color(0xFF0FADFF), Color(0xFF00C7C0)), Offset.Zero, Offset.Infinite))
                                else -> Modifier.background(Glass)
                            }
                        )
                        .drawBehind { drawRect(flash) }
                        .alpha05(m.temp && !m.isImage)
                        .padding(when { transparentBubble -> PaddingValues(0.dp); m.isImage -> PaddingForImage; m.isAudio -> PaddingForAudio; else -> PaddingForText })
                ) {
                    Column {
                        val ro = m.replyTo
                        if (ro != null) {
                            val o = byId[ro]
                            Row(
                                Modifier.padding(
                                    start = if (m.isImage) 4.dp else 0.dp,
                                    end = if (m.isImage) 4.dp else 0.dp,
                                    top = if (m.isImage) 3.dp else 0.dp,
                                    bottom = 4.dp
                                ).height(IntrinsicSize.Min)
                                    .clip(RoundedCornerShape(0.dp, 8.dp, 8.dp, 0.dp))
                                    .background(if (isMe) Color(0x29000000) else Glass2)
                                    .pointerInput(ro, selecting) {
                                        detectTapGestures(onTap = { if (selecting) onToggleSelect() else onJump(ro) })
                                    }
                            ) {
                                Box(Modifier.width(2.dp).fillMaxHeight().background(if (isMe) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.28f)))
                                Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                    T(
                                        if (o == null) "" else if (o.uid == me) "ME" else o.name.uppercase(), 11.sp, FontWeight.Bold,
                                        if (isMe) Color(0xD9FFFFFF) else if (o?.uid == me) Color(0xFFF23C57) else Color(0xFF8E8E93), spacing = 0.4.sp, maxLines = 1
                                    )
                                    T(
                                        o?.preview?.take(120) ?: "Original message deleted", 13.sp,
                                        color = if (isMe) Color(0xD9FFFFFF) else Soft, maxLines = 1
                                    )
                                }
                            }
                        }
                        when {
                            m.isAudio -> VoiceBubble(m, isMe)
                            m.isImage -> ImageBubble(m, selecting)
                            !selecting && firstUrl(m.text) != null -> LinkText(m.text, 16.sp, Color.White, lineHeight = 22.sp, linkColor = Color.White)
                            else -> T(m.text, 16.sp, color = Color.White, lineHeight = 22.sp)
                        }
                    }
                }
                BurstLayer(m.id, Modifier.align(Alignment.Center))
            }
            if (rs.isNotEmpty()) {
                val counts = rs.groupingBy { it.emoji }.eachCount()
                val mine = rs.any { it.uid == me }
                Row(
                    Modifier.padding(horizontal = 8.dp).offset(y = (-6).dp).popIn()
                        .clip(CircleShape).background(if (mine) Color(0x380FADFF) else Glass)
                        .padding(horizontal = 9.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    counts.forEach { (e, c) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            T(e, 13.sp)
                            if (c > 1) T(c.toString(), 11.sp, color = Soft, modifier = Modifier.padding(start = 3.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageBubble(m: Msg, selecting: Boolean) {
    val ctx = LocalContext.current
    val src: Any = remember(m.imageUrl) { if (m.imageUrl.startsWith("/")) File(m.imageUrl) else m.imageUrl }
    val isGif = m.isGif
    val isSticker = m.isSticker
    val model = remember(src, isGif) {
        coil.request.ImageRequest.Builder(ctx).data(src).crossfade(!isGif).build()
    }
    val cap = m.imageCaption
    Column(Modifier.widthIn(min = if (isSticker) 140.dp else 180.dp, max = if (isSticker) 210.dp else 270.dp)) {
        Box(
            Modifier.fillMaxWidth()
                .heightIn(min = if (isSticker) 120.dp else 140.dp, max = if (isSticker) 210.dp else 300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isSticker) Color.Transparent else Color(0xFF141416))
        ) {
            AsyncImage(
                model = model,
                contentDescription = cap.ifBlank { if (isGif) "GIF" else if (isSticker) "Sticker" else "Photo" },
                contentScale = if (isSticker || isGif) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().heightIn(min = if (isSticker) 120.dp else 160.dp, max = if (isSticker) 210.dp else 300.dp)
            )
            if (isGif && !m.temp) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(7.dp)
                        .clip(CircleShape).background(Color(0xA6000000))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    T("GIF", 9.5f.sp, FontWeight.ExtraBold, Color.White, spacing = 0.8.sp)
                }
            }
            if (m.temp) {
                Box(
                    Modifier.matchParentSize().background(Color(0x66000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(Color(0xAA000000)),
                        contentAlignment = Alignment.Center
                    ) { Spinner(22.dp, Color.White) }
                }
            }
            if (cap.isBlank()) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(7.dp)
                        .clip(CircleShape).background(Color(0x99000000))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    T(fmtClock(m.createdMs), 10.5f.sp, FontWeight.Medium, Color(0xF0FFFFFF))
                }
            }
        }
        if (cap.isNotBlank()) {
            Column(Modifier.padding(start = 9.dp, end = 9.dp, top = 6.dp, bottom = 5.dp)) {
                if (!selecting && firstUrl(cap) != null) LinkText(cap, 15.sp, Color.White, lineHeight = 20.sp, linkColor = Color.White)
                else T(cap, 15.sp, color = Color.White, lineHeight = 20.sp)
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    T(fmtClock(m.createdMs), 10.5f.sp, color = Color(0xCCFFFFFF))
                }
            }
        }
    }
}

@Composable
private fun ImageDraftOverlay(
    uris: List<Uri>,
    recipientName: String,
    onUpdateUris: (List<Uri>) -> Unit,
    onClose: () -> Unit,
    onSend: (List<Uri>, String) -> Unit
) {
    BackHandler(true) { onClose() }
    var idx by remember(uris.size) { mutableIntStateOf(0) }
    val safeIdx = idx.coerceIn(0, (uris.size - 1).coerceAtLeast(0))
    var caption by remember { mutableStateOf("") }
    val current = uris.getOrNull(safeIdx) ?: return

    Box(Modifier.fillMaxSize().background(Color.Black).blockTouches()) {
        // Full-screen preview with smooth transition between selected images
        AnimatedContent(
            targetState = current,
            transitionSpec = { (fadeIn(tween(180)) + scaleIn(tween(220, easing = OutExpo), 0.97f)) togetherWith fadeOut(tween(130)) },
            label = "draftPrev",
            modifier = Modifier.fillMaxSize().padding(top = 64.dp, bottom = 120.dp)
        ) { u ->
            AsyncImage(
                model = u,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top bar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(38.dp).pressable(true, 0.86f) { onClose() }.clip(CircleShape).background(Color(0x99000000)),
                contentAlignment = Alignment.Center
            ) { Glyph(G.CLOSE, 18.dp, Color.White, sw = 2.4f) }
            Box(
                Modifier.clip(CircleShape).background(Color(0x99000000)).padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                T(
                    if (uris.size > 1) "$recipientName · ${safeIdx + 1}/${uris.size}" else recipientName,
                    13.sp, FontWeight.SemiBold, Color.White, maxLines = 1
                )
            }
            Spacer(Modifier.weight(1f))
            if (uris.size > 1) {
                Box(
                    Modifier.size(38.dp).pressable(true, 0.86f) {
                        val next = uris.toMutableList().apply { removeAt(safeIdx) }
                        if (next.isEmpty()) onClose()
                        else {
                            idx = safeIdx.coerceAtMost(next.lastIndex)
                            onUpdateUris(next)
                        }
                    }.clip(CircleShape).background(Color(0x99000000)),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.TRASH, 18.dp, Color.White) }
            }
        }

        // Bottom thumbnail strip + WhatsApp-style caption bar
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000), Color.Black)))
                .navigationBarsPadding().imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (uris.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    itemsIndexed(uris) { i, u ->
                        val active = i == safeIdx
                        val thScale by animateFloatAsState(if (active) 1.06f else 0.94f, spring(0.65f, 500f), label = "thS")
                        val thBorder by animateColorAsState(if (active) Color.White else Hair, tween(180), label = "thB")
                        Box(
                            Modifier.size(54.dp)
                                .graphicsLayer { scaleX = thScale; scaleY = thScale }
                                .clip(RoundedCornerShape(10.dp))
                                .border(if (active) 2.dp else 1.dp, thBorder, RoundedCornerShape(10.dp))
                                .pressable(true, 0.92f) { idx = i }
                        ) {
                            AsyncImage(u, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 15.5f.sp),
                    cursorBrush = SolidColor(Color.White),
                    maxLines = 4,
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp))
                                .background(Color(0xFF1C1C1E)).border(1.dp, Hair, RoundedCornerShape(22.dp))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (caption.isEmpty()) T("Add a caption…", 15.5f.sp, color = Muted)
                            inner()
                        }
                    }
                )
                Box(
                    Modifier.size(46.dp).pressable(true, 0.86f) { onSend(uris, caption) }
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF0FADFF), Color(0xFF00D4C8)), Offset.Zero, Offset.Infinite)),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.SEND, 20.dp, Color.White, sw = 2.4f) }
            }
        }
    }
}

@Composable
private fun ChatImageViewer(msg: Msg, onClose: () -> Unit) {
    BackHandler(true) { onClose() }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scaleAnim = remember { Animatable(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var chrome by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    val src: Any = remember(msg.imageUrl) { if (msg.imageUrl.startsWith("/")) File(msg.imageUrl) else msg.imageUrl }

    suspend fun loadImageFile(): File? = withContext(Dispatchers.IO) {
        if (msg.imageUrl.startsWith("/")) {
            File(msg.imageUrl).takeIf { it.exists() }
        } else {
            val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
            val ext = msg.imageUrl.substringBefore('?').substringAfterLast('.', "jpg").lowercase().take(4).ifBlank { "jpg" }
            val f = File(dir, "img_${msg.id}.$ext")
            if (f.exists() && f.length() > 0L) f
            else if (Api.download(msg.imageUrl, f)) f else { f.delete(); null }
        }
    }

    fun mimeForExt(ext: String): String = when (ext.lowercase()) {
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "png" -> "image/png"
        else -> "image/jpeg"
    }

    fun saveToGallery() {
        if (saving) return
        saving = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                val f = loadImageFile() ?: return@withContext false
                val ext = f.extension.ifBlank { if (msg.isGif) "gif" else "jpg" }
                val mime = mimeForExt(ext)
                val name = "Xcluice_${System.currentTimeMillis()}.$ext"
                runCatching {
                    if (Build.VERSION.SDK_INT >= 29) {
                        val cv = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, name)
                            put(MediaStore.Images.Media.MIME_TYPE, mime)
                            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Xcluice")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                        val u = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return@runCatching false
                        ctx.contentResolver.openOutputStream(u)?.use { out -> f.inputStream().use { it.copyTo(out) } } ?: return@runCatching false
                        cv.clear(); cv.put(MediaStore.Images.Media.IS_PENDING, 0)
                        ctx.contentResolver.update(u, cv, null, null)
                        true
                    } else {
                        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Xcluice").apply { mkdirs() }
                        val dest = File(dir, name)
                        f.copyTo(dest, overwrite = true)
                        android.media.MediaScannerConnection.scanFile(ctx, arrayOf(dest.absolutePath), arrayOf(mime), null)
                        true
                    }
                }.getOrDefault(false)
            }
            saving = false
            App.toast(if (ok) "Saved to gallery" else "Couldn't save")
        }
    }

    fun sharePhoto() {
        scope.launch {
            val f = loadImageFile()
            if (f == null) { App.toast("Couldn't share"); return@launch }
            runCatching {
                val ext = f.extension.ifBlank { if (msg.isGif) "gif" else "jpg" }
                val shareDir = File(ctx.cacheDir, "share").apply { mkdirs() }
                val target = if (f.parentFile == shareDir) f else File(shareDir, "share_${System.currentTimeMillis()}.$ext").also { f.copyTo(it, true) }
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", target)
                val i = Intent(Intent.ACTION_SEND).apply {
                    type = mimeForExt(ext)
                    putExtra(Intent.EXTRA_STREAM, uri)
                    if (msg.imageCaption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, msg.imageCaption)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(Intent.createChooser(i, if (msg.isGif) "Share GIF" else "Share photo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { App.toast("Couldn't share") }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).blockTouches()
            .pointerInput(Unit) {
                detectTransformGestures { _, offset, zoom, _ ->
                    val next = (scaleAnim.value * zoom).coerceIn(1f, 4f)
                    scope.launch { scaleAnim.snapTo(next) }
                    pan = if (next <= 1.01f) Offset.Zero else pan + offset
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { chrome = !chrome },
                    onDoubleTap = {
                        scope.launch {
                            if (scaleAnim.value > 1.2f) {
                                pan = Offset.Zero
                                scaleAnim.animateTo(1f, spring(0.75f, Spring.StiffnessMediumLow))
                            } else {
                                scaleAnim.animateTo(2.5f, spring(0.75f, Spring.StiffnessMediumLow))
                            }
                        }
                    }
                )
            }
    ) {
        AsyncImage(
            model = src,
            contentDescription = msg.imageCaption.ifBlank { if (msg.isGif) "GIF" else "Photo" },
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scaleAnim.value; scaleY = scaleAnim.value
                translationX = pan.x; translationY = pan.y
            }
        )

        AnimatedVisibility(chrome, enter = fadeIn(tween(150)) + slideInVertically(tween(200)) { -it / 2 }, exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 2 }, modifier = Modifier.align(Alignment.TopCenter)) {
            Row(
                Modifier.fillMaxWidth().background(Color(0x99000000)).statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(36.dp).pressable(true, 0.86f) { onClose() }.clip(CircleShape).background(Glass),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.BACK, 20.dp, Color.White, sw = 2.4f) }
                Column(Modifier.weight(1f)) {
                    T(if (msg.uid == App.user?.id) "You" else msg.name, 15.sp, FontWeight.SemiBold, maxLines = 1)
                    T("${dayLabel(msg.createdMs)}, ${fmtClock(msg.createdMs)}", 12.sp, color = Soft, maxLines = 1)
                }
                Box(
                    Modifier.size(36.dp).pressable(!saving, 0.86f) { saveToGallery() }.clip(CircleShape).background(Glass),
                    contentAlignment = Alignment.Center
                ) { if (saving) Spinner(16.dp) else Glyph(G.DOWNLOAD, 18.dp, Color.White) }
                Box(
                    Modifier.size(36.dp).pressable(true, 0.86f) { sharePhoto() }.clip(CircleShape).background(Glass),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.SHARE, 18.dp, Color.White) }
            }
        }

        AnimatedVisibility(
            chrome && msg.imageCaption.isNotBlank(),
            enter = fadeIn(tween(150)) + slideInVertically(tween(200)) { it / 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                Modifier.fillMaxWidth().background(Color(0xB3000000)).navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                T(msg.imageCaption, 15.sp, color = Color.White, lineHeight = 21.sp)
            }
        }
    }
}

private val PaddingForText = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
private val PaddingForAudio = PaddingValues(5.dp)
private val PaddingForImage = PaddingValues(4.dp)

private fun Modifier.alpha05(temp: Boolean): Modifier = if (temp) this.graphicsLayer { alpha = 0.6f } else this

private fun Modifier.popIn(): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, spring(0.45f, 520f)) }
    this.graphicsLayer { scaleX = a.value; scaleY = a.value; alpha = a.value.coerceIn(0f, 1f) }
}

private fun Modifier.popInDelay(delayMs: Long): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMs > 0L) delay(delayMs)
        a.animateTo(1f, spring(0.52f, 540f))
    }
    this.graphicsLayer { scaleX = 0.4f + 0.6f * a.value; scaleY = scaleX; alpha = a.value.coerceIn(0f, 1f) }
}

@Composable
private fun BurstLayer(id: Long, modifier: Modifier) {
    val b = App.bursts[id] ?: return
    key(b.first) {
        val p = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            p.animateTo(1f, tween(900, easing = LinearEasing))
            if (App.bursts[id]?.first == b.first) App.bursts.remove(id)
        }
        Box(modifier.size(150.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val v = p.value
                for (i in 0 until 10) {
                    val ang = i / 10f * 2f * PI.toFloat()
                    val d = size.minDimension * 0.46f * (1f - (1f - v) * (1f - v))
                    drawCircle(
                        Confetti[i % Confetti.size].copy(alpha = (1f - v).coerceIn(0f, 1f)),
                        (4f * (1f - v) + 1f).dp.toPx(),
                        Offset(center.x + cos(ang) * d, center.y + sin(ang) * d)
                    )
                }
            }
            T(
                b.second, 46.sp,
                modifier = Modifier.graphicsLayer {
                    val v = p.value
                    val up = if (v < 0.25f) v / 0.25f else 1f
                    scaleX = 0.2f + 1.05f * up - 0.25f * ((v - 0.25f).coerceAtLeast(0f) / 0.75f)
                    scaleY = scaleX
                    translationY = -v * 80.dp.toPx()
                    alpha = if (v < 0.1f) v / 0.1f else (1f - ((v - 0.25f).coerceAtLeast(0f) / 0.75f))
                }
            )
        }
    }
}

@Composable
private fun VoiceBubble(m: Msg, isMe: Boolean) {
    val playing = VoicePlayer.playingId == m.id
    val bars = remember(m.id) { barHeights(m.id) }
    val shown = if (playing && VoicePlayer.seconds > 0f) fmtDur(VoicePlayer.seconds) else fmtDur(m.audioDur.toFloat())
    val fg = if (isMe) Color.White else Color(0xFF0FADFF)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(end = 10.dp)) {
        Box(
            Modifier.size(36.dp).pressable(true, 0.86f) { VoicePlayer.toggle(m.id, m.audioUrl) }
                .clip(CircleShape).background(if (isMe) Color.White else Color(0xFF0FADFF)),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = playing,
                transitionSpec = { (scaleIn(tween(150), 0.6f) + fadeIn(tween(140))) togetherWith (scaleOut(tween(110), 0.6f) + fadeOut(tween(110))) },
                label = "vp"
            ) { pl ->
                Glyph(if (pl) G.PAUSE else G.PLAY, 16.dp, if (isMe) Color(0xFF0A8FD6) else Color.White)
            }
        }
        val phase = if (playing) {
            val t = rememberInfiniteTransition(label = "wv")
            val ph by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(700, easing = LinearEasing)), label = "ph")
            ph
        } else 0f
        Canvas(Modifier.width(150.dp).height(30.dp)) {
            val n = bars.size
            val gap = 2.dp.toPx()
            val bw = (size.width - gap * (n - 1)) / n
            val prog = if (playing) VoicePlayer.progress else 0f
            val k = (prog * n).toInt()
            for (i in 0 until n) {
                val pulse = if (playing) 0.82f + 0.18f * sin(phase + i * 0.7f) else 1f
                val h = bars[i] * size.height * pulse
                drawRoundRect(
                    if (i < k) fg else Color.White.copy(alpha = if (isMe) 0.45f else 0.28f),
                    Offset(i * (bw + gap), (size.height - h) / 2f), Size(bw, h), CornerRadius(bw / 2f, bw / 2f)
                )
            }
        }
        T(shown, 12.sp, color = if (isMe) Color(0xE6FFFFFF) else Soft, modifier = Modifier.width(34.dp), align = TextAlign.End)
    }
}

/** Native EditText bridge that accepts Gboard GIFs, stickers, Emoji Kitchen, and pasted images on Android 8.0+. */
private class RichEditText(ctx: Context) : EditText(ctx) {
    var updating = false
    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val ic = super.onCreateInputConnection(outAttrs) ?: return null
        EditorInfoCompat.setContentMimeTypes(
            outAttrs,
            arrayOf("image/gif", "image/webp", "image/png", "image/jpeg", "image/*")
        )
        return InputConnectionCompat.createWrapper(this, ic, outAttrs)
    }
}

@Composable
private fun RichChatInput(
    text: String,
    onTextChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onReceiveMedia: (File, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val curTextChange by rememberUpdatedState(onTextChange)
    val curFocusChange by rememberUpdatedState(onFocusChange)
    val curReceiveMedia by rememberUpdatedState(onReceiveMedia)
    val density = LocalDensity.current

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val padV = with(density) { 5.dp.roundToPx() }
            val cursorW = with(density) { 2.dp.roundToPx() }.coerceAtLeast(2)
            RichEditText(ctx).apply {
                background = null
                setPadding(0, padV, 0, padV)
                setTextColor(android.graphics.Color.WHITE)
                setHintTextColor(0xFF8E8E93.toInt())
                hint = "Send a chat"
                textSize = 16f
                maxLines = 5
                isVerticalScrollBarEnabled = true
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                if (Build.VERSION.SDK_INT >= 29) {
                    textCursorDrawable = GradientDrawable().apply {
                        setSize(cursorW, 0)
                        setColor(android.graphics.Color.WHITE)
                    }
                }
                setOnFocusChangeListener { _, hasFocus -> curFocusChange(hasFocus) }
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        if (!updating) curTextChange(s?.toString() ?: "")
                    }
                })
                ViewCompat.setOnReceiveContentListener(
                    this,
                    arrayOf("image/gif", "image/webp", "image/png", "image/jpeg", "image/*")
                ) { view, payload ->
                    val split = payload.partition { it.uri != null }
                    val media = split.first
                    val remaining = split.second
                    if (media != null) {
                        val clip = media.clip
                        val desc = clip.description
                        var descMime = ""
                        for (mIdx in 0 until desc.mimeTypeCount) {
                            val mt = desc.getMimeType(mIdx)
                            if (mt.startsWith("image/", true)) { descMime = mt; break }
                        }
                        for (i in 0 until clip.itemCount) {
                            val uri = clip.getItemAt(i).uri ?: continue
                            val mime = view.context.contentResolver.getType(uri)?.takeIf { it.startsWith("image/", true) }
                                ?: descMime.ifBlank { "image/gif" }
                            val copied = runCatching {
                                val f = File(view.context.cacheDir, "kbd_${System.nanoTime()}.tmp")
                                view.context.contentResolver.openInputStream(uri)?.use { ins ->
                                    f.outputStream().use { out -> ins.copyTo(out, 32 * 1024) }
                                } ?: return@runCatching null
                                if (f.length() > 0L) f else { f.delete(); null }
                            }.getOrNull()
                            if (copied != null) curReceiveMedia(copied, mime)
                        }
                    }
                    remaining
                }
            }
        },
        update = { et ->
            if (et.text.toString() != text) {
                et.updating = true
                et.setText(text)
                et.setSelection(text.length)
                et.updating = false
            }
        }
    )
}

@Composable
private fun Composer(
    onPickImages: (List<Uri>) -> Unit,
    onReceiveKeyboardMedia: (File, String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var recording by remember { mutableStateOf(false) }
    var secs by remember { mutableIntStateOf(0) }
    var focused by remember { mutableStateOf(false) }
    var pendingCamUri by remember { mutableStateOf<Uri?>(null) }
    val ctx = LocalContext.current
    val recorder = remember { Recorder(ctx) }
    DisposableEffect(Unit) { onDispose { recorder.stop(true) } }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) onPickImages(uris.take(10))
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingCamUri
        pendingCamUri = null
        if (ok && u != null) onPickImages(listOf(u))
    }

    fun launchCamera() {
        runCatching {
            val dir = File(ctx.cacheDir, "camera").apply { mkdirs() }
            val f = File(dir, "shot_${System.currentTimeMillis()}.jpg")
            val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
            pendingCamUri = u
            cameraLauncher.launch(u)
        }.onFailure { App.toast("Couldn't open camera") }
    }

    fun startRec() {
        if (recorder.start()) { recording = true; secs = 0 } else App.toast("Couldn't start recording")
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startRec() else App.toast("Microphone access denied")
    }
    LaunchedEffect(recording) {
        if (recording) while (true) { delay(1000); secs++ }
    }
    fun stopRec(cancel: Boolean) {
        recording = false
        val r = recorder.stop(cancel)
        if (r != null) App.sendVoice(r.first, r.second)
    }
    fun send() { App.sendText(text); text = "" }

    val ring by animateColorAsState(if (focused) Color(0x730FADFF) else Color.Transparent, tween(200), label = "ring")

    Column(
        Modifier.fillMaxWidth().background(Ink.copy(alpha = 0.96f))
            .drawBehind { drawLine(Hair, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .navigationBarsPadding().imePadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)
    ) {
        AnimatedVisibility(App.reply != null, enter = expandVertically(tween(220, easing = OutExpo)) + fadeIn(), exit = shrinkVertically(tween(180)) + fadeOut()) {
            val r = App.reply
            Row(
                Modifier.padding(start = 2.dp, end = 2.dp, bottom = 8.dp).fillMaxWidth().height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(0.dp, 12.dp, 12.dp, 0.dp)).background(Glass2),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(3.dp).fillMaxHeight().background(Color.White))
                Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 7.dp)) {
                    T("Replying to " + (if (r?.uid == App.user?.id) "ME" else (r?.name ?: "")), 11.sp, FontWeight.Bold, Color.White, maxLines = 1)
                    T(r?.preview?.take(90) ?: "", 13.sp, color = Soft, maxLines = 1)
                }
                Box(
                    Modifier.padding(end = 8.dp).size(30.dp).pressable(true, 0.85f) { App.reply = null }.clip(CircleShape).background(Glass),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.CLOSE, 14.dp, Color.White, sw = 2.6f) }
            }
        }
        AnimatedContent(
            targetState = recording,
            transitionSpec = { (fadeIn(tween(200)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(120)) },
            label = "composer"
        ) { rec ->
            if (!rec) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(21.dp)).background(Glass)
                            .border(2.dp, ring, RoundedCornerShape(21.dp))
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RichChatInput(
                            text = text,
                            onTextChange = { text = it; App.onTypingInput() },
                            onFocusChange = { focused = it },
                            onReceiveMedia = onReceiveKeyboardMedia,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            Modifier.size(34.dp).pressable(true, 0.85f) { galleryPicker.launch("image/*") }.clip(CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Glyph(G.IMAGE, 20.dp, Soft) }
                        AnimatedVisibility(
                            visible = text.isEmpty(),
                            enter = expandHorizontally(tween(180, easing = OutExpo)) + scaleIn(tween(180), 0.7f) + fadeIn(tween(140)),
                            exit = shrinkHorizontally(tween(140)) + scaleOut(tween(120), 0.7f) + fadeOut(tween(110))
                        ) {
                            Box(
                                Modifier.size(34.dp).pressable(true, 0.85f) { launchCamera() }.clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Glyph(G.CAMERA, 20.dp, Soft) }
                        }
                    }
                    AnimatedContent(
                        targetState = text.isNotBlank(),
                        transitionSpec = { (scaleIn(spring(0.5f, Spring.StiffnessMedium), 0.3f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.3f) + fadeOut(tween(100))) },
                        label = "action"
                    ) { has ->
                        if (has) {
                            Box(
                                Modifier.size(42.dp).pressable(true, 0.86f) { send() }.clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF0FADFF), Color(0xFF00D4C8)), Offset.Zero, Offset.Infinite)),
                                contentAlignment = Alignment.Center
                            ) { Glyph(G.SEND, 19.dp, Color.White, sw = 2.4f) }
                        } else {
                            Box(
                                Modifier.size(42.dp).pressable(true, 0.86f) {
                                    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRec()
                                    else perm.launch(Manifest.permission.RECORD_AUDIO)
                                }.clip(CircleShape).background(Glass),
                                contentAlignment = Alignment.Center
                            ) { Glyph(G.MIC, 20.dp, Color.White) }
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(Glass2).padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val t = rememberInfiniteTransition(label = "rec")
                    val s by t.animateFloat(0.7f, 1.25f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "rs")
                    Box(Modifier.size(10.dp).graphicsLayer { scaleX = s; scaleY = s }.clip(CircleShape).background(Color(0xFFFF3B4E)))
                    Spacer(Modifier.width(12.dp))
                    T(fmtDur(secs.toFloat()), 15.sp, FontWeight.SemiBold, Color.White, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(38.dp).pressable(true, 0.85f) { stopRec(true) }.clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Glyph(G.TRASH, 19.dp, Soft) }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        Modifier.size(38.dp).pressable(true, 0.85f) { stopRec(false) }.clip(CircleShape).background(Color.White),
                        contentAlignment = Alignment.Center
                    ) { Glyph(G.SEND, 18.dp, Color.Black, sw = 2.4f) }
                }
            }
        }
    }
}
