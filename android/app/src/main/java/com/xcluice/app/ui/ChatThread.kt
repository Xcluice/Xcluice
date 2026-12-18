package com.xcluice.app.ui

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.MimeTypeMap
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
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
    class Bubble(val m: Msg, val isMe: Boolean, val hasTail: Boolean, val gapTop: Boolean) : TItem() {
        override val key = "m${m.id}"
    }
}

private val QUICK = listOf("👍", "❤️", "🔥", "😂", "😮", "😢")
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
        else -> d.format(DateTimeFormatter.ofPattern(if (d.year != today.year) "MMMM d, yyyy" else "MMMM d"))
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

/** 1:1 port of Telegram ChatActivity + ChatMessageCell + ChatActivityEnterView (night.attheme). */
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
        var prevDay = ""
        for (i in unique.indices) {
            val m = unique[i]
            val prev = unique.getOrNull(i - 1)
            val next = unique.getOrNull(i + 1)
            val day = Instant.ofEpochMilli(m.createdMs).atZone(ZONE).toLocalDate().toString()
            val newDay = day != prevDay
            if (newDay) out.add(TItem.Day(dayLabel(m.createdMs), "d_${day}_${m.id}"))
            val nextDay = next?.let { Instant.ofEpochMilli(it.createdMs).atZone(ZONE).toLocalDate().toString() }
            val sameAsPrev = prev != null && !newDay && prev.uid == m.uid && (m.createdMs - prev.createdMs) <= 5 * 60_000
            val sameAsNext = next != null && nextDay == day && next.uid == m.uid && (next.createdMs - m.createdMs) <= 5 * 60_000
            out.add(TItem.Bubble(m, isMe = m.uid == me.id, hasTail = !sameAsNext, gapTop = !sameAsPrev && !newDay))
            prevDay = day
        }
        out
    }

    val isBlockedByMe = person.uid in App.blocked
    val isBlockedByThem = person.uid in App.blockedBy

    Box(Modifier.fillMaxSize().background(TgWallpaper).blockTouches()) {
        TgChatWallpaper(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = selectedMsgs.isNotEmpty(),
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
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
                enter = expandVertically(tween(190, easing = OutExpo)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
            ) {
                val target = selectedMsgs.firstOrNull()
                if (target != null) {
                    val myEmoji = rx.firstOrNull { it.messageId == target.id && it.uid == me.id }?.emoji
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Row(
                            Modifier.shadow(8.dp, CircleShape).clip(CircleShape).background(TgDialog)
                                .border(0.5.dp, Hair, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QUICK.forEachIndexed { idx, e ->
                                Box(
                                    Modifier.size(42.dp).popInDelay(idx * 24L).pressable(true, 0.8f) {
                                        App.react(target.id, e)
                                        selectedIds = emptySet()
                                    }.clip(CircleShape).background(if (e == myEmoji) TgBlue.copy(alpha = 0.25f) else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) { T(e, 24.sp) }
                            }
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
                transitionSpec = { (fadeIn(tween(180)) + slideInVertically(tween(220, easing = OutExpo)) { it / 3 }) togetherWith fadeOut(tween(130)) },
                label = "footer"
            ) { st ->
                when (st) {
                    1 -> Row(
                        Modifier.fillMaxWidth().background(TgPanel)
                            .drawBehind { drawLine(TgPanelShadow, Offset.Zero, Offset(size.width, 0f), 0.75.dp.toPx()) }
                            .navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        T("You blocked ${person.name}", 14.5f.sp, color = TgSub, modifier = Modifier.weight(1f))
                        Box(
                            Modifier.pressable(true, 0.92f) { App.unblockContact(person.uid, person.name) }
                                .clip(RoundedCornerShape(8.dp)).background(TgBlue).padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            T("UNBLOCK", 13.sp, FontWeight.Bold, Color.White)
                        }
                    }
                    2 -> Row(
                        Modifier.fillMaxWidth().background(TgPanel)
                            .drawBehind { drawLine(TgPanelShadow, Offset.Zero, Offset(size.width, 0f), 0.75.dp.toPx()) }
                            .navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                    ) {
                        T("You can't message ${person.name}", 14.sp, color = TgSub, align = TextAlign.Center)
                    }
                    else -> Composer(onPickImages = { uris -> if (uris.isNotEmpty()) draftImages = uris })
                }
            }
        }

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
        Modifier.fillMaxWidth().background(TgBarAction).statusBarsPadding().height(54.dp)
            .drawBehind { drawLine(TgDivider, Offset(0f, size.height), Offset(size.width, size.height), 0.75.dp.toPx()) }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            Modifier.size(42.dp).pressable(true, 0.86f) { onClear() }.clip(CircleShape),
            contentAlignment = Alignment.Center
        ) { Glyph(G.CLOSE, 20.dp, TgText, sw = 2.2f) }
        Spacer(Modifier.width(6.dp))
        AnimatedContent(
            targetState = selected.size,
            transitionSpec = {
                val up = targetState > initialState
                (slideInVertically(tween(160)) { if (up) it else -it } + fadeIn(tween(140))) togetherWith
                    (slideOutVertically(tween(140)) { if (up) -it else it } + fadeOut(tween(110)))
            },
            modifier = Modifier.weight(1f),
            label = "selCnt"
        ) { cnt ->
            T("$cnt", 19.sp, FontWeight.SemiBold, TgText)
        }
        AnimatedVisibility(single != null, enter = scaleIn(tween(160), 0.7f) + fadeIn(), exit = scaleOut(tween(120), 0.7f) + fadeOut()) {
            val s = single ?: return@AnimatedVisibility
            Box(
                Modifier.size(42.dp).pressable(true, 0.86f) { App.reply = s; onClear() }.clip(CircleShape),
                contentAlignment = Alignment.Center
            ) { Glyph(G.REPLY, 21.dp, TgText) }
        }
        AnimatedVisibility(copyable.isNotEmpty(), enter = scaleIn(tween(160), 0.7f) + fadeIn(), exit = scaleOut(tween(120), 0.7f) + fadeOut()) {
            Box(
                Modifier.size(42.dp).pressable(true, 0.86f) {
                    val out = if (copyable.size == 1) copyable.first().second
                    else copyable.joinToString("\n") { "${it.first}: ${it.second}" }
                    clip.setText(AnnotatedString(out))
                    App.toast(if (copyable.size == 1) "Message copied" else "Copied ${copyable.size} messages")
                    onClear()
                }.clip(CircleShape),
                contentAlignment = Alignment.Center
            ) { Glyph(G.COPY, 20.dp, TgText) }
        }
        AnimatedVisibility(allMine, enter = scaleIn(tween(160), 0.7f) + fadeIn(), exit = scaleOut(tween(120), 0.7f) + fadeOut()) {
            Box(
                Modifier.size(42.dp).pressable(true, 0.86f) {
                    val count = selected.size
                    val msg = if (count == 1) "Delete this message for everyone? It will be permanently removed."
                    else "Delete $count messages for everyone? They will be permanently removed."
                    val toDelete = selected.toList()
                    onClear()
                    App.ask(msg, "Delete", true) { App.deleteMessages(toDelete) }
                }.clip(CircleShape),
                contentAlignment = Alignment.Center
            ) { Glyph(G.TRASH, 20.dp, TgText) }
        }
    }
}

@Composable
private fun ThreadHeader(person: ChatUser) {
    App.tick
    val isBlk = App.isBlockedEither(person.uid)
    val u = App.chatUsers.firstOrNull { it.uid == person.uid }
    val age = if (!isBlk && u?.lastActive != null) System.currentTimeMillis() - parseMs(u.lastActive) else Long.MAX_VALUE
    val typing = !isBlk && System.currentTimeMillis() - (App.typingFrom[person.uid] ?: 0L) < 3200L
    val active = !isBlk && age < 60_000

    Row(
        Modifier.fillMaxWidth().background(TgBar).statusBarsPadding().height(54.dp)
            .drawBehind { drawLine(TgDivider, Offset(0f, size.height), Offset(size.width, size.height), 0.75.dp.toPx()) }
            .padding(start = 4.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier.size(42.dp).pressable(true, 0.86f) { App.closeThread() }.clip(CircleShape),
            contentAlignment = Alignment.Center
        ) { Glyph(G.BACK, 22.dp, TgText, sw = 2.2f) }
        Avatar(
            person.photo, person.email.ifBlank { person.name }, 40.dp,
            Modifier.pressable(true, 0.9f) { App.openProfile(com.xcluice.app.data.Who(person.name, person.email, person.photo, person.uid)) }
        )
        Column(
            Modifier.weight(1f).pressable(true, 0.98f) {
                App.openProfile(com.xcluice.app.data.Who(person.name, person.email, person.photo, person.uid))
            }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                T(person.name, 17.sp, FontWeight.SemiBold, TgText, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                if (App.isVerified(person.uid, person.email)) Tick(15.dp)
            }
            val statusKey = when {
                person.uid in App.blocked -> "blocked"
                typing -> "typing"
                active -> "active"
                age < 86_400_000L -> "ago:${com.xcluice.app.data.agoShort(parseMs(u?.lastActive))}"
                else -> "recently"
            }
            Box(Modifier.height(17.dp), contentAlignment = Alignment.CenterStart) {
                AnimatedContent(
                    targetState = statusKey,
                    transitionSpec = { (slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(160))) togetherWith (slideOutVertically(tween(140)) { -it / 2 } + fadeOut(tween(120))) },
                    label = "hdrSt"
                ) { st ->
                    when {
                        st == "blocked" -> T("blocked", 13.sp, color = TgRed)
                        st == "typing" -> TypingDots()
                        st == "active" -> T("online", 13.sp, color = TgOnline)
                        st.startsWith("ago:") -> T("last seen ${st.removePrefix("ago:")} ago", 13.sp, color = TgBarSubtitle)
                        else -> T("last seen recently", 13.sp, color = TgBarSubtitle)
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
        T("typing", 13.sp, FontWeight.Medium, TgOnline)
        Spacer(Modifier.width(3.dp))
        for (i in 0 until 3) {
            val y by t.animateFloat(
                0f, 1f,
                infiniteRepeatable(tween(1050, delayMillis = i * 150, easing = LinearEasing), RepeatMode.Restart), label = "d$i"
            )
            Box(
                Modifier.padding(start = 2.dp).size(3.5.dp)
                    .graphicsLayer {
                        val k = if (y < 0.3f) sin(y / 0.3f * PI.toFloat()) else 0f
                        translationY = -2.5.dp.toPx() * k
                        alpha = 0.4f + 0.6f * k
                    }
                    .clip(CircleShape).background(TgOnline)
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
            Box(Modifier.clip(RoundedCornerShape(16.dp)).background(TgServiceBg).padding(horizontal = 18.dp, vertical = 12.dp)) {
                T("No messages here yet…", 14.sp, FontWeight.Medium, TgText)
            }
        }
        return
    }

    Box(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(top = 6.dp, bottom = 8.dp)) {
            itemsIndexed(items, key = { _, it -> it.key }) { _, it ->
                when (it) {
                    is TItem.Day -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.clip(CircleShape).background(TgServiceBg).padding(horizontal = 12.dp, vertical = 4.dp)) {
                            T(it.label, 12.5f.sp, FontWeight.SemiBold, Color.White)
                        }
                    }
                    is TItem.Bubble -> BubbleRow(
                        m = it.m,
                        isMe = it.isMe,
                        hasTail = it.hasTail,
                        gapTop = it.gapTop,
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
        }
        AnimatedVisibility(
            visible = showJumpDown,
            enter = scaleIn(spring(0.65f, Spring.StiffnessMedium), 0.7f) + fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
            exit = scaleOut(tween(120), 0.7f) + fadeOut(tween(120)) + slideOutVertically(tween(130)) { it / 2 },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 12.dp)
        ) {
            Box(
                Modifier.size(42.dp)
                    .shadow(4.dp, CircleShape)
                    .pressable(true, 0.88f) {
                        scope.launch { if (items.isNotEmpty()) state.animateScrollToItem(items.lastIndex) }
                    }
                    .clip(CircleShape).background(TgGoDown).border(0.5.dp, Hair, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Glyph(G.CHEVRON_DOWN, 20.dp, TgSub, sw = 2.2f)
            }
        }
    }
}

@Composable
private fun BubbleRow(
    m: Msg,
    isMe: Boolean,
    hasTail: Boolean,
    gapTop: Boolean,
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
        if (pop) a.animateTo(1f, spring(0.68f, 420f))
    }
    val haptic = LocalHapticFeedback.current
    val maxW = (LocalConfiguration.current.screenWidthDp * 0.80f).dp
    val flash by animateColorAsState(if (App.flashId == m.id) Color(0x385F9DE3) else Color.Transparent, tween(420), label = "fl")
    val selBg by animateColorAsState(if (selected) TgSelectedRow else Color.Transparent, tween(150), label = "sel")
    val bubbleBg by animateColorAsState(
        when {
            isMe && selected -> TgOutSelected
            isMe -> TgOut
            selected -> TgInSelected
            else -> TgIn
        },
        tween(150), label = "bbg"
    )

    Row(
        Modifier.fillMaxWidth()
            .background(selBg)
            .pointerInput(m.id, selecting, m.isImage) {
                detectTapGestures(
                    onTap = {
                        if (selecting) onToggleSelect()
                        else if (m.isImage) onOpenImage()
                    },
                    onDoubleTap = { if (!selecting) App.react(m.id, QUICK[1]) else onToggleSelect() },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleSelect()
                    }
                )
            }
            .padding(
                start = if (isMe) 44.dp else 6.dp,
                end = if (isMe) 6.dp else 44.dp,
                top = if (gapTop) 6.dp else 1.5.dp,
                bottom = 1.5.dp
            )
            .graphicsLayer {
                alpha = a.value.coerceIn(0f, 1f)
                val v = a.value
                translationY = (1f - v) * 12.dp.toPx()
                scaleX = 0.96f + 0.04f * v; scaleY = 0.96f + 0.04f * v
                transformOrigin = TransformOrigin(if (isMe) 1f else 0f, 1f)
            },
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = if (isMe) Alignment.End else Alignment.Start) {
            Box(Modifier.widthIn(max = maxW)) {
                val mediaOnly = m.isImage && m.imageCaption.isBlank() && m.replyTo == null
                val shape: androidx.compose.ui.graphics.Shape = if (mediaOnly) RoundedCornerShape(17.dp) else TgBubbleShape(isMe, tail = hasTail)
                Box(
                    Modifier
                        .clip(shape)
                        .then(if (mediaOnly) Modifier else Modifier.background(bubbleBg))
                        .drawBehind { drawRect(flash) }
                        .alpha05(m.temp && !m.isImage)
                        .padding(start = if (!mediaOnly && !isMe) 8.dp else 0.dp, end = if (!mediaOnly && isMe) 8.dp else 0.dp)
                        .padding(when { m.isImage -> PaddingValues(0.dp); m.isAudio -> PaddingForAudio; else -> PaddingForText })
                ) {
                    Column {
                        val ro = m.replyTo
                        if (ro != null) {
                            val o = byId[ro]
                            Row(
                                Modifier.padding(
                                    start = if (m.isImage) 6.dp else 0.dp,
                                    end = if (m.isImage) 6.dp else 0.dp,
                                    top = if (m.isImage) 6.dp else 0.dp,
                                    bottom = if (m.isImage) 6.dp else 4.dp
                                ).height(IntrinsicSize.Min)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isMe) Color(0x26FFFFFF) else Color(0x1879C4FC))
                                    .pointerInput(ro, selecting) {
                                        detectTapGestures(onTap = { if (selecting) onToggleSelect() else onJump(ro) })
                                    }
                            ) {
                                Box(
                                    Modifier.width(3.dp).fillMaxHeight()
                                        .background(if (isMe) TgReplyLineOut else TgReplyLineIn)
                                )
                                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                    T(
                                        if (o == null) "Deleted message" else if (o.uid == me) "You" else o.name,
                                        13.sp, FontWeight.SemiBold,
                                        if (isMe) TgReplyNameOut else TgReplyNameIn,
                                        maxLines = 1
                                    )
                                    T(
                                        o?.preview?.take(120) ?: "Original message deleted", 13.5f.sp,
                                        color = Color(0xE6FFFFFF), maxLines = 1
                                    )
                                }
                            }
                        }
                        when {
                            m.isAudio -> VoiceBubble(m, isMe)
                            m.isImage -> ImageBubble(m, isMe, selecting)
                            !selecting && firstUrl(m.text) != null -> LinkText(
                                m.text, 16.sp, Color(0xFFFAFAFA), lineHeight = 21.sp,
                                linkColor = if (isMe) TgLinkOut else TgLinkIn
                            )
                            else -> T(m.text, 16.sp, color = Color(0xFFFAFAFA), lineHeight = 21.sp)
                        }
                        if (!m.isImage) {
                            Row(
                                Modifier.align(Alignment.End).padding(top = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                T(fmtClock(m.createdMs), 11.sp, color = if (isMe) TgOutTime else TgTime)
                                if (isMe) TgCheckmarks(sending = m.temp, doubleCheck = true, tint = TgOutCheck, dp = 13.dp)
                            }
                        }
                    }
                }
                BurstLayer(m.id, Modifier.align(Alignment.Center))
            }
            if (rs.isNotEmpty()) {
                val counts = rs.groupingBy { it.emoji }.eachCount()
                val mine = rs.any { it.uid == me }
                Row(
                    Modifier.padding(start = if (isMe) 0.dp else 10.dp, end = if (isMe) 10.dp else 0.dp, top = 3.dp)
                        .popIn()
                        .clip(CircleShape)
                        .background(if (mine) TgBlue.copy(alpha = 0.28f) else TgDialogGray)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    counts.forEach { (e, c) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            T(e, 13.sp)
                            if (c > 1) T(c.toString(), 11.5f.sp, FontWeight.SemiBold, if (mine) Color.White else Soft, modifier = Modifier.padding(start = 3.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageBubble(m: Msg, isMe: Boolean, selecting: Boolean) {
    val ctx = LocalContext.current
    val src: Any = remember(m.imageUrl) {
        when {
            m.imageUrl.startsWith("/") -> File(m.imageUrl)
            m.imageUrl.startsWith("content://") -> Uri.parse(m.imageUrl)
            else -> m.imageUrl
        }
    }
    val model = remember(src) {
        coil.request.ImageRequest.Builder(ctx).data(src).crossfade(120).build()
    }
    val cap = m.imageCaption
    val isSticker = m.isSticker
    Column(Modifier.widthIn(min = if (isSticker) 140.dp else 180.dp, max = 276.dp)) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = if (isSticker) 120.dp else 140.dp, max = 310.dp)
                .background(if (isSticker) Color.Transparent else TgIn)
        ) {
            AsyncImage(
                model = model,
                contentDescription = cap.ifBlank { if (m.isGif) "GIF" else "Photo" },
                contentScale = if (isSticker) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().heightIn(min = if (isSticker) 120.dp else 160.dp, max = 310.dp)
            )
            if (m.isGif) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(8.dp)
                        .clip(CircleShape).background(Color(0x99000000))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    T("GIF", 10.sp, FontWeight.Bold, Color.White, spacing = 0.4.sp)
                }
            }
            if (m.temp) {
                Box(
                    Modifier.matchParentSize().background(Color(0x38000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(Color(0x99000000)),
                        contentAlignment = Alignment.Center
                    ) { Spinner(20.dp, Color.White) }
                }
            }
            if (cap.isBlank()) {
                Row(
                    Modifier.align(Alignment.BottomEnd).padding(7.dp)
                        .clip(CircleShape).background(Color(0x8C000000))
                        .padding(horizontal = 7.dp, vertical = 2.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    T(fmtClock(m.createdMs), 10.5f.sp, FontWeight.Medium, Color(0xF0FFFFFF))
                    if (isMe) TgCheckmarks(sending = m.temp, doubleCheck = true, tint = Color.White, dp = 12.dp)
                }
            }
        }
        if (cap.isNotBlank()) {
            Column(Modifier.padding(start = 11.dp, end = 11.dp, top = 7.dp, bottom = 6.dp)) {
                if (!selecting && firstUrl(cap) != null) LinkText(cap, 15.5f.sp, Color(0xFFFAFAFA), lineHeight = 20.sp, linkColor = if (isMe) TgLinkOut else TgLinkIn)
                else T(cap, 15.5f.sp, color = Color(0xFFFAFAFA), lineHeight = 20.sp)
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    T(fmtClock(m.createdMs), 11.sp, color = if (isMe) TgOutTime else TgTime)
                    if (isMe) {
                        Spacer(Modifier.width(3.dp))
                        TgCheckmarks(sending = m.temp, doubleCheck = true, tint = TgOutCheck, dp = 13.dp)
                    }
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
    LaunchedEffect(uris) { App.prewarmImages(uris) }
    var idx by remember(uris.size) { mutableIntStateOf(0) }
    val safeIdx = idx.coerceIn(0, (uris.size - 1).coerceAtLeast(0))
    var caption by remember { mutableStateOf("") }
    val current = uris.getOrNull(safeIdx) ?: return

    Box(Modifier.fillMaxSize().background(Color.Black).blockTouches()) {
        AnimatedContent(
            targetState = current,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "draftImg"
        ) { imgUri ->
            AsyncImage(
                model = imgUri,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(top = 64.dp, bottom = 120.dp)
            )
        }

        Row(
            Modifier.fillMaxWidth().background(Color(0x99000000)).statusBarsPadding().height(54.dp)
                .padding(horizontal = 8.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.size(40.dp).pressable(true, 0.86f) { onClose() }.clip(CircleShape),
                contentAlignment = Alignment.Center
            ) { Glyph(G.BACK, 22.dp, Color.White, sw = 2.2f) }
            T(
                if (uris.size > 1) "$recipientName · ${safeIdx + 1}/${uris.size}" else recipientName,
                16.sp, FontWeight.SemiBold, Color.White, maxLines = 1, modifier = Modifier.weight(1f)
            )
            if (uris.size > 1) {
                Box(
                    Modifier.size(40.dp).pressable(true, 0.86f) {
                        val next = uris.toMutableList().apply { removeAt(safeIdx) }
                        if (next.isEmpty()) onClose()
                        else {
                            idx = safeIdx.coerceAtMost(next.lastIndex)
                            onUpdateUris(next)
                        }
                    }.clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.TRASH, 20.dp, Color.White) }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000), TgPanel)))
                .navigationBarsPadding().imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (uris.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    itemsIndexed(uris) { i, u ->
                        val active = i == safeIdx
                        val thScale by animateFloatAsState(if (active) 1.06f else 0.94f, spring(0.65f, 500f), label = "thS")
                        Box(
                            Modifier.size(54.dp)
                                .graphicsLayer { scaleX = thScale; scaleY = thScale }
                                .clip(RoundedCornerShape(8.dp))
                                .border(if (active) 2.dp else 1.dp, if (active) TgBlue else Hair, RoundedCornerShape(8.dp))
                                .pressable(true, 0.92f) { idx = i }
                        ) {
                            AsyncImage(u, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    textStyle = TextStyle(color = TgText, fontSize = 16.sp),
                    cursorBrush = SolidColor(TgBlue),
                    maxLines = 4,
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp))
                                .background(TgBar)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (caption.isEmpty()) T("Add a caption…", 16.sp, color = TgHint)
                            inner()
                        }
                    }
                )
                Box(
                    Modifier.size(46.dp).pressable(true, 0.88f) { onSend(uris, caption) }
                        .clip(CircleShape)
                        .background(TgBlue),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.SEND, 21.dp, Color.White, filled = true) }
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
    val src: Any = remember(msg.imageUrl) {
        when {
            msg.imageUrl.startsWith("/") -> File(msg.imageUrl)
            msg.imageUrl.startsWith("content://") -> Uri.parse(msg.imageUrl)
            else -> msg.imageUrl
        }
    }

    suspend fun loadImageFile(): File? = withContext(Dispatchers.IO) {
        if (msg.imageUrl.startsWith("/")) {
            File(msg.imageUrl).takeIf { it.exists() }
        } else if (msg.imageUrl.startsWith("content://")) {
            val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
            val f = File(dir, "img_${msg.id}.jpg")
            runCatching {
                ctx.contentResolver.openInputStream(Uri.parse(msg.imageUrl))?.use { ins ->
                    f.outputStream().use { ins.copyTo(it, 64 * 1024) }
                }
                f.takeIf { it.exists() && it.length() > 0L }
            }.getOrNull()
        } else {
            val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
            val ext = msg.imageUrl.substringBefore('?').substringAfterLast('.', "jpg").lowercase().take(4).ifBlank { "jpg" }
            val f = File(dir, "img_${msg.id}.$ext")
            if (f.exists() && f.length() > 0L) f
            else if (Api.download(msg.imageUrl, f)) f else { f.delete(); null }
        }
    }

    fun saveToGallery() {
        if (saving) return
        saving = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                val f = loadImageFile() ?: return@withContext false
                val ext = f.extension.ifBlank { "jpg" }
                val mime = when (ext) {
                    "gif" -> "image/gif"
                    "webp" -> "image/webp"
                    "png" -> "image/png"
                    else -> "image/jpeg"
                }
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
            App.toast(if (ok) "Saved to gallery" else "Couldn't save photo")
        }
    }

    fun sharePhoto() {
        scope.launch {
            val f = loadImageFile()
            if (f == null) { App.toast("Couldn't share photo"); return@launch }
            runCatching {
                val shareDir = File(ctx.cacheDir, "share").apply { mkdirs() }
                val target = if (f.parentFile == shareDir) f else File(shareDir, "share_${System.currentTimeMillis()}.${f.extension.ifBlank { "jpg" }}").also { f.copyTo(it, true) }
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", target)
                val i = Intent(Intent.ACTION_SEND).apply {
                    type = "image/*"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    if (msg.imageCaption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, msg.imageCaption)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(Intent.createChooser(i, "Share photo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { App.toast("Couldn't share photo") }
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
                Modifier.fillMaxWidth().background(Color(0x99000000)).statusBarsPadding().height(54.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier.size(40.dp).pressable(true, 0.86f) { onClose() }.clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.BACK, 22.dp, Color.White, sw = 2.2f) }
                Column(Modifier.weight(1f)) {
                    T(if (msg.uid == App.user?.id) "You" else msg.name, 16.sp, FontWeight.SemiBold, maxLines = 1)
                    T("${dayLabel(msg.createdMs)} at ${fmtClock(msg.createdMs)}", 12.5f.sp, color = TgBarSubtitle, maxLines = 1)
                }
                Box(
                    Modifier.size(40.dp).pressable(!saving, 0.86f) { saveToGallery() }.clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) { if (saving) Spinner(18.dp, Color.White) else Glyph(G.DOWNLOAD, 20.dp, Color.White) }
                Box(
                    Modifier.size(40.dp).pressable(true, 0.86f) { sharePhoto() }.clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.SHARE, 20.dp, Color.White) }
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

private val PaddingForText = PaddingValues(start = 12.dp, end = 11.dp, top = 7.dp, bottom = 6.dp)
private val PaddingForAudio = PaddingValues(start = 8.dp, end = 10.dp, top = 7.dp, bottom = 6.dp)

private fun Modifier.alpha05(temp: Boolean): Modifier = if (temp) this.graphicsLayer { alpha = 0.68f } else this

private fun Modifier.popIn(): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, spring(0.45f, 520f)) }
    this.graphicsLayer { scaleX = a.value; scaleY = a.value; alpha = a.value.coerceIn(0f, 1f) }
}

private fun Modifier.popInDelay(delayMs: Long): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMs > 0L) delay(delayMs)
        a.animateTo(1f, spring(0.5f, 520f))
    }
    this.graphicsLayer { scaleX = a.value; scaleY = a.value; alpha = a.value.coerceIn(0f, 1f) }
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
    val fillCol = if (isMe) Color.White else TgBlue
    val trackCol = if (isMe) TgOutSeekbar.copy(alpha = 0.48f) else TgInSeekbar
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(42.dp).pressable(true, 0.88f) { VoicePlayer.toggle(m.id, m.audioUrl) }
                .clip(CircleShape).background(if (isMe) Color.White else TgBlue),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = playing,
                transitionSpec = { (scaleIn(tween(140), 0.6f) + fadeIn(tween(130))) togetherWith (scaleOut(tween(110), 0.6f) + fadeOut(tween(110))) },
                label = "vp"
            ) { pl ->
                Glyph(if (pl) G.PAUSE else G.PLAY, 18.dp, if (isMe) TgOut else Color.White)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val phase = if (playing) {
                val t = rememberInfiniteTransition(label = "wv")
                val ph by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(700, easing = LinearEasing)), label = "ph")
                ph
            } else 0f
            Canvas(Modifier.width(156.dp).height(24.dp)) {
                val n = bars.size
                val gap = 2.dp.toPx()
                val bw = (size.width - gap * (n - 1)) / n
                val prog = if (playing) VoicePlayer.progress else 0f
                val k = (prog * n).toInt()
                for (i in 0 until n) {
                    val pulse = if (playing) 0.82f + 0.18f * sin(phase + i * 0.7f) else 1f
                    val h = bars[i] * size.height * pulse
                    drawRoundRect(
                        if (i < k) fillCol else trackCol,
                        Offset(i * (bw + gap), (size.height - h) / 2f), Size(bw, h), CornerRadius(bw / 2f, bw / 2f)
                    )
                }
            }
            T(shown, 11.5f.sp, color = if (isMe) TgOutTime else TgTime)
        }
    }
}

@Composable
private fun Composer(onPickImages: (List<Uri>) -> Unit) {
    var text by remember { mutableStateOf("") }
    var recording by remember { mutableStateOf(false) }
    var secs by remember { mutableIntStateOf(0) }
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

    Column(
        Modifier.fillMaxWidth().background(TgPanel)
            .drawBehind { drawLine(TgPanelShadow, Offset.Zero, Offset(size.width, 0f), 0.75.dp.toPx()) }
            .navigationBarsPadding().imePadding()
    ) {
        AnimatedVisibility(App.reply != null, enter = expandVertically(tween(200, easing = OutExpo)) + fadeIn(), exit = shrinkVertically(tween(160)) + fadeOut()) {
            val r = App.reply
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                    .drawBehind { drawLine(TgDivider, Offset(0f, size.height), Offset(size.width, size.height), 0.75.dp.toPx()) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Glyph(G.REPLY, 20.dp, TgBlueText)
                Box(Modifier.width(2.dp).fillMaxHeight().background(TgBlue))
                Column(Modifier.weight(1f)) {
                    T(
                        "Reply to " + (if (r?.uid == App.user?.id) "You" else (r?.name ?: "")),
                        13.sp, FontWeight.SemiBold, TgReplyPanelName, maxLines = 1
                    )
                    T(r?.preview?.take(90) ?: "", 13.5f.sp, color = TgSub, maxLines = 1)
                }
                Box(
                    Modifier.size(34.dp).pressable(true, 0.85f) { App.reply = null }.clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) { Glyph(G.CLOSE, 18.dp, TgHint, sw = 2.2f) }
            }
        }

        AnimatedContent(
            targetState = recording,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "composer"
        ) { rec ->
            if (!rec) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    AndroidView(
                        factory = { c ->
                            EditText(c).apply {
                                background = null
                                setTextColor(android.graphics.Color.WHITE)
                                setHintTextColor(0x64FFFFFF)
                                hint = "Message"
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                                setPadding(0, 10, 0, 10)
                                maxLines = 6
                                gravity = Gravity.CENTER_VERTICAL
                                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                                addTextChangedListener(object : TextWatcher {
                                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                                        val v = s?.toString() ?: ""
                                        if (text != v) {
                                            text = v
                                            App.onTypingInput()
                                        }
                                    }
                                    override fun afterTextChanged(s: Editable?) {}
                                })
                                ViewCompat.setOnReceiveContentListener(
                                    this,
                                    arrayOf("image/*", "image/gif", "image/webp", "image/png", "image/jpeg")
                                ) { _, payload ->
                                    val split = payload.partition { item -> item.uri != null }
                                    val uriContent = split.first
                                    val remaining = split.second
                                    if (uriContent != null) {
                                        val clip = uriContent.clip
                                        val savedUris = ArrayList<Uri>()
                                        for (i in 0 until clip.itemCount) {
                                            val uri = clip.getItemAt(i).uri ?: continue
                                            runCatching {
                                                val mime = c.contentResolver.getType(uri) ?: "image/gif"
                                                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                                                    ?.takeIf { it.isNotBlank() } ?: "gif"
                                                val outFile = File(c.cacheDir, "gboard_${System.nanoTime()}.$ext")
                                                c.contentResolver.openInputStream(uri)?.use { ins ->
                                                    outFile.outputStream().use { ins.copyTo(it, 64 * 1024) }
                                                }
                                                if (outFile.exists() && outFile.length() > 0L) {
                                                    savedUris.add(Uri.fromFile(outFile))
                                                }
                                            }
                                        }
                                        if (savedUris.isNotEmpty()) {
                                            App.sendImages(savedUris, "")
                                        }
                                    }
                                    remaining
                                }
                            }
                        },
                        update = { et ->
                            if (et.text?.toString() != text) {
                                et.setText(text)
                                et.setSelection(text.length)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AnimatedVisibility(
                        visible = text.isEmpty(),
                        enter = expandHorizontally(tween(160)) + fadeIn(tween(140)),
                        exit = shrinkHorizontally(tween(140)) + fadeOut(tween(110))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(40.dp).pressable(true, 0.85f) { galleryPicker.launch("image/*") }.clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Glyph(G.PAPERCLIP, 21.dp, TgHint, sw = 1.9f) }
                            Box(
                                Modifier.size(40.dp).pressable(true, 0.85f) { launchCamera() }.clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Glyph(G.CAMERA, 21.dp, TgHint, sw = 1.9f) }
                        }
                    }
                    AnimatedContent(
                        targetState = text.isNotBlank(),
                        transitionSpec = { (scaleIn(spring(0.55f, Spring.StiffnessMedium), 0.4f) + fadeIn(tween(120))) togetherWith (scaleOut(targetScale = 0.4f) + fadeOut(tween(90))) },
                        label = "action"
                    ) { has ->
                        if (has) {
                            Box(
                                Modifier.size(42.dp).pressable(true, 0.86f) { send() }.clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Glyph(G.SEND, 24.dp, TgBlue, filled = true) }
                        } else {
                            Box(
                                Modifier.size(42.dp).pressable(true, 0.86f) {
                                    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRec()
                                    else perm.launch(Manifest.permission.RECORD_AUDIO)
                                }.clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Glyph(G.MIC, 22.dp, TgHint, sw = 2.0f) }
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val t = rememberInfiniteTransition(label = "rec")
                    val s by t.animateFloat(0.75f, 1.22f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "rs")
                    Box(Modifier.size(9.dp).graphicsLayer { scaleX = s; scaleY = s }.clip(CircleShape).background(TgRed))
                    Spacer(Modifier.width(10.dp))
                    T(fmtDur(secs.toFloat()), 16.sp, FontWeight.Medium, Color(0xCCFFFFFF))
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.pressable(true, 0.9f) { stopRec(true) }.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) { T("Cancel", 15.sp, FontWeight.SemiBold, TgRecordCancel) }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(38.dp).pressable(true, 0.86f) { stopRec(false) }.clip(CircleShape).background(TgBlue),
                        contentAlignment = Alignment.Center
                    ) { Glyph(G.SEND, 18.dp, Color.White, filled = true) }
                }
            }
        }
    }
}
