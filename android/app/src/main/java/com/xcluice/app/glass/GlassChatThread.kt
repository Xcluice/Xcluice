@file:OptIn(androidx.compose.animation.ExperimentalAnimationApi::class)

package com.xcluice.app.glass

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.view.ContentInfoCompat
import androidx.core.view.OnReceiveContentListener
import androidx.core.view.ViewCompat
import coil.compose.AsyncImage
import com.xcluice.app.data.ChatUser
import com.xcluice.app.data.Msg
import com.xcluice.app.data.VoicePlayer
import com.xcluice.app.data.Who
import com.xcluice.app.state.App
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_EMOJIS = listOf("❤️", "😂", "😮", "😢", "🔥", "👍")

@Composable
fun GlassChatThreadScreen(peer: ChatUser) {
    val ctx = LocalContext.current
    val me = App.user?.id ?: return
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val msgs = App.threadMessages()
    val tick = App.tick
    val typingAt = App.typingFrom[peer.uid] ?: 0L
    val isTyping = typingAt > 0L && System.currentTimeMillis() - typingAt < 5000L
    val online = isOnline(peer.lastActive)
    val isBlocked = peer.uid in App.blocked
    val isBlockedBy = peer.uid in App.blockedBy
    val cannotSend = isBlocked || isBlockedBy
    val verified = App.isVerified(peer.uid, peer.email)

    var draft by remember(peer.uid) { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var lightboxUrl by remember { mutableStateOf<String?>(null) }
    var pendingUris by remember(peer.uid) { mutableStateOf<List<Uri>>(emptyList()) }
    var imgCaption by remember(peer.uid) { mutableStateOf("") }
    val selectedIds = remember(peer.uid) { mutableStateListOf<Long>() }
    val editRef = remember { mutableStateOf<EditText?>(null) }

    // Voice recorder (44.1 kHz / 64 kbps AAC .m4a, slide >60dp left to cancel, discard <= 512 bytes)
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordFile by remember { mutableStateOf<File?>(null) }
    var recording by remember { mutableStateOf(false) }
    var recordStart by remember { mutableStateOf(0L) }
    var recordSecs by remember { mutableIntStateOf(0) }
    var dragCancelPx by remember { mutableFloatStateOf(0f) }
    val cancelThresholdPx = with(density) { 60.dp.toPx() }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) App.toast("Microphone permission required for voice notes")
    }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            pendingUris = uris
            App.prewarmImages(uris)
        }
    }

    fun startRecording() {
        if (cannotSend || recording) return
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        runCatching {
            val f = File(ctx.cacheDir, "vnote_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(64000)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            recordFile = f
            recordStart = System.currentTimeMillis()
            recordSecs = 0
            dragCancelPx = 0f
            recording = true
        }.onFailure {
            runCatching { recorder?.release() }
            recorder = null
            recordFile = null
            recording = false
            App.toast("Couldn't start recording")
        }
    }

    fun stopRecording(cancel: Boolean) {
        val r = recorder ?: return
        val f = recordFile
        recorder = null
        recordFile = null
        recording = false
        val secs = ((System.currentTimeMillis() - recordStart) / 1000).toInt().coerceAtLeast(1)
        runCatching { r.stop() }
        runCatching { r.release() }
        if (cancel || f == null || !f.exists() || f.length() <= 512L) {
            runCatching { f?.delete() }
            if (cancel) App.toast("Recording cancelled")
            return
        }
        App.sendVoice(f, secs)
    }

    LaunchedEffect(recording) {
        while (recording) {
            recordSecs = ((System.currentTimeMillis() - recordStart) / 1000).toInt()
            delay(250)
        }
    }

    DisposableEffect(peer.uid) {
        onDispose {
            if (recording) stopRecording(cancel = true)
            VoicePlayer.stop()
        }
    }

    // Keep read state updated & auto-scroll to latest message
    LaunchedEffect(msgs.size, peer.uid) {
        App.markRead(peer.uid)
        if (msgs.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(msgs.lastIndex) }
        }
    }

    // Handle reply-jump flash scroll
    LaunchedEffect(App.flashId) {
        val target = App.flashId ?: return@LaunchedEffect
        val idx = msgs.indexOfFirst { it.id == target }
        if (idx >= 0) runCatching { listState.animateScrollToItem(idx) }
        delay(1200)
        if (App.flashId == target) App.flashId = null
    }

    fun sendCurrentText() {
        val t = draft.trim()
        if (t.isEmpty() || cannotSend) return
        App.sendText(t)
        draft = ""
        editRef.value?.setText("")
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Floating glass top bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedIds.isNotEmpty()) {
                    GlassCircleButton(
                        icon = Icons.Rounded.Close,
                        size = 40.dp,
                        iconSize = 19.dp,
                        onClick = { selectedIds.clear() }
                    )
                    GlassPill(
                        modifier = Modifier.weight(1f).height(44.dp),
                        strong = true
                    ) {
                        GlassText("${selectedIds.size} selected", 14.5.sp, FontWeight.SemiBold, GlassColors.text)
                    }
                    GlassCircleButton(
                        icon = Icons.Rounded.DeleteOutline,
                        tint = GlassColors.danger,
                        size = 40.dp,
                        iconSize = 19.dp,
                        onClick = {
                            val targets = msgs.filter { it.id in selectedIds && it.uid == me && it.id > 0 }
                            selectedIds.clear()
                            if (targets.isNotEmpty()) {
                                App.ask("Delete ${targets.size} message(s) for everyone?", "Delete", true) {
                                    App.deleteMessages(targets)
                                }
                            }
                        }
                    )
                } else {
                    GlassCircleButton(
                        icon = Icons.Rounded.ArrowBack,
                        size = 40.dp,
                        iconSize = 20.dp,
                        strong = true,
                        onClick = { App.closeThread() }
                    )
                    GlassPill(
                        modifier = Modifier.weight(1f).height(50.dp),
                        strong = true,
                        contentPadding = PaddingValues(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                        onClick = { App.openProfile(Who(peer.name, peer.email, peer.photo, peer.uid)) }
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            GlassAvatar(url = peer.photo, fallbackKey = peer.email, size = 38.dp, online = online && !cannotSend)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GlassText(peer.name.ifBlank { "Member" }, 14.5.sp, FontWeight.SemiBold, GlassColors.text, maxLines = 1)
                                    if (verified) {
                                        Spacer(Modifier.width(4.dp))
                                        VerifiedSeal(13.dp)
                                    }
                                }
                                GlassText(
                                    when {
                                        isBlocked -> "Blocked"
                                        isBlockedBy -> "Unavailable"
                                        isTyping -> "typing…"
                                        online -> "online"
                                        else -> "tap for profile"
                                    },
                                    11.5.sp,
                                    FontWeight.Medium,
                                    when {
                                        isBlocked || isBlockedBy -> GlassColors.danger
                                        isTyping -> GlassColors.accentCyan
                                        online -> GlassColors.mint
                                        else -> GlassColors.textMuted
                                    }
                                )
                            }
                        }
                    }
                    GlassCircleButton(
                        icon = Icons.Rounded.MoreVert,
                        size = 40.dp,
                        iconSize = 19.dp,
                        strong = true,
                        onClick = { menuOpen = true }
                    )
                }
            }

            // Messages list
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (msgs.isEmpty()) {
                    GlassEmptyState(
                        icon = Icons.Rounded.Send,
                        title = "Say hello to ${peer.name.substringBefore(' ')}",
                        subtitle = "Send a message, photo, GIF, or hold the mic to record a voice note.",
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(msgs.size, key = { idx -> msgs[idx].id }) { idx ->
                            val m = msgs[idx]
                            val mine = m.uid == me
                            val prevSame = idx > 0 && msgs[idx - 1].uid == m.uid && (m.createdMs - msgs[idx - 1].createdMs) < 5 * 60_000L
                            val nextSame = idx < msgs.lastIndex && msgs[idx + 1].uid == m.uid && (msgs[idx + 1].createdMs - m.createdMs) < 5 * 60_000L
                            val msgReacts = App.reactions.filter { it.messageId == m.id }
                            val replyTarget = m.replyTo?.let { rid -> msgs.firstOrNull { it.id == rid } }
                            val flashed = App.flashId == m.id
                            val selected = m.id in selectedIds
                            GlassMessageBubble(
                                msg = m,
                                mine = mine,
                                prevSame = prevSame,
                                nextSame = nextSame,
                                replyTarget = replyTarget,
                                reactions = msgReacts.map { it.emoji },
                                flashed = flashed,
                                selected = selected,
                                peerId = peer.uid,
                                onTap = {
                                    when {
                                        selectedIds.isNotEmpty() -> {
                                            if (m.uid == me && m.id > 0) {
                                                if (m.id in selectedIds) selectedIds.remove(m.id) else selectedIds.add(m.id)
                                            }
                                        }
                                        m.isImage -> lightboxUrl = m.imageUrl
                                        !cannotSend -> App.sheetMsg = m
                                    }
                                },
                                onLongPress = {
                                    if (!cannotSend) App.sheetMsg = m
                                },
                                onReplyTap = { m.replyTo?.let { App.flashId = it } },
                                onReactTap = { emoji -> if (!cannotSend) App.react(m.id, emoji) }
                            )
                        }
                    }
                }
            }

            // Reply preview strip
            AnimatedVisibility(visible = App.reply != null && !cannotSend) {
                val r = App.reply
                if (r != null) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        corner = 18.dp,
                        strong = true,
                        tint = GlassColors.accentCyan.copy(0.14f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(3.dp).height(28.dp).clip(CircleShape).background(GlassColors.accentCyan))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                GlassText(if (r.uid == me) "Replying to yourself" else r.name, 11.5.sp, FontWeight.SemiBold, GlassColors.accentCyan)
                                GlassText(r.preview, 12.5.sp, FontWeight.Normal, GlassColors.textSub, maxLines = 1)
                            }
                            GlassIcon(
                                Icons.Rounded.Close,
                                GlassColors.textMuted,
                                18.dp,
                                modifier = Modifier.clickable { App.reply = null }.padding(4.dp)
                            )
                        }
                    }
                }
            }

            // Bottom composer bar or blocked notice
            if (cannotSend) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    corner = 24.dp,
                    strong = true,
                    tint = GlassColors.danger.copy(0.14f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        GlassIcon(Icons.Rounded.Block, GlassColors.danger, 18.dp)
                        Spacer(Modifier.width(8.dp))
                        GlassText(
                            if (isBlocked) "You blocked ${peer.name}. Unblock to message." else "You can't reply to this conversation.",
                            13.sp, FontWeight.Medium, GlassColors.textSub
                        )
                        if (isBlocked) {
                            Spacer(Modifier.width(10.dp))
                            GlassPill(onClick = { App.unblockContact(peer.uid, peer.name) }) {
                                GlassText("Unblock", 12.sp, FontWeight.SemiBold, GlassColors.accentCyan)
                            }
                        }
                    }
                }
            } else {
                // Floating liquid glass composer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (recording) {
                        GlassCard(
                            modifier = Modifier.weight(1f).height(50.dp),
                            corner = 25.dp,
                            strong = true,
                            tint = GlassColors.danger.copy(0.20f),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(GlassColors.danger))
                                Spacer(Modifier.width(10.dp))
                                GlassText(
                                    String.format(Locale.US, "%d:%02d", recordSecs / 60, recordSecs % 60),
                                    14.sp, FontWeight.SemiBold, GlassColors.text
                                )
                                Spacer(Modifier.width(12.dp))
                                GlassText(
                                    if (dragCancelPx < -cancelThresholdPx) "Release to cancel" else "‹ Slide left to cancel",
                                    12.5.sp, FontWeight.Medium,
                                    if (dragCancelPx < -cancelThresholdPx) GlassColors.danger else GlassColors.textSub
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp, max = 120.dp)
                                .liquidGlass(RoundedCornerShape(25.dp), strong = true, elevation = 12.dp)
                                .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassIcon(
                                Icons.Rounded.PhotoLibrary,
                                GlassColors.textSub,
                                21.dp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { mediaPicker.launch("image/*") }
                                    .padding(8.dp)
                            )
                            val textColor = GlassColors.text.toArgb()
                            val hintColor = GlassColors.textMuted.toArgb()
                            AndroidView(
                                factory = { c ->
                                    EditText(c).apply {
                                        background = null
                                        hint = "Message…"
                                        setTextColor(textColor)
                                        setHintTextColor(hintColor)
                                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                                        maxLines = 4
                                        gravity = Gravity.CENTER_VERTICAL
                                        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
                                        setPadding(4, 10, 4, 10)
                                        addTextChangedListener(object : TextWatcher {
                                            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                                            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                                                val v = s?.toString() ?: ""
                                                if (v != draft) {
                                                    draft = v
                                                    if (v.isNotBlank()) App.onTypingInput()
                                                }
                                            }
                                            override fun afterTextChanged(s: Editable?) {}
                                        })
                                        // Rich keyboard content insertion (Gboard GIFs / stickers)
                                        ViewCompat.setOnReceiveContentListener(
                                            this,
                                            arrayOf("image/*"),
                                            OnReceiveContentListener { _, payload ->
                                                val clip = payload.clip
                                                val uris = ArrayList<Uri>()
                                                for (i in 0 until clip.itemCount) {
                                                    clip.getItemAt(i).uri?.let { uris.add(it) }
                                                }
                                                if (uris.isNotEmpty()) {
                                                    App.sendImages(uris, "")
                                                    return@OnReceiveContentListener null
                                                }
                                                payload
                                            }
                                        )
                                        editRef.value = this
                                    }
                                },
                                update = { et ->
                                    et.setTextColor(textColor)
                                    et.setHintTextColor(hintColor)
                                    if (et.text.toString() != draft) {
                                        et.setText(draft)
                                        et.setSelection(draft.length)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Morphing Send <-> Hold-to-record Mic button
                    val hasText = draft.isNotBlank()
                    val btnScale by animateFloatAsState(if (recording) 1.15f else 1f, BubbleSpring, label = "micS")
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    if (recording) listOf(GlassColors.danger, Color(0xFFEF4444))
                                    else listOf(GlassColors.accentCyan, GlassColors.orbB)
                                )
                            )
                            .border(1.dp, Color.White.copy(0.55f), CircleShape)
                            .then(
                                if (hasText) {
                                    Modifier.clickable { sendCurrentText() }
                                } else {
                                    Modifier.pointerInput(cannotSend) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val startX = down.position.x
                                            dragCancelPx = 0f
                                            startRecording()
                                            var cancelled = false
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                                if (ch == null || !ch.pressed) break
                                                dragCancelPx = ch.position.x - startX
                                                cancelled = dragCancelPx < -cancelThresholdPx
                                                ch.consume()
                                            }
                                            if (recording) stopRecording(cancel = cancelled)
                                        }
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassIcon(
                            if (hasText) Icons.Rounded.Send else Icons.Rounded.Mic,
                            Color.White,
                            (22f * btnScale).dp
                        )
                    }
                }
            }
        }

        // Thread options menu (Block/Unblock, View profile)
        if (menuOpen) {
            Box(
                Modifier.fillMaxSize().background(GlassColors.scrim).clickable { menuOpen = false }.zIndex(15f),
                contentAlignment = Alignment.BottomCenter
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding().clickable(enabled = false) {},
                    corner = 26.dp,
                    strong = true,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlassMenuRow(
                            Icons.Rounded.Block,
                            if (isBlocked) "Unblock ${peer.name}" else "Block ${peer.name}",
                            if (isBlocked) GlassColors.accentCyan else GlassColors.danger
                        ) {
                            menuOpen = false
                            if (isBlocked) App.unblockContact(peer.uid, peer.name)
                            else App.ask("Block ${peer.name}? They won't be able to message you.", "Block", true) {
                                App.blockContact(peer.uid, peer.name)
                            }
                        }
                    }
                }
            }
        }

        // Message action sheet (reactions, reply, copy, delete, select)
        val sheet = App.sheetMsg
        AnimatedVisibility(
            visible = sheet != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize().zIndex(22f)
        ) {
            if (sheet != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(GlassColors.scrim)
                        .clickable(remember { MutableInteractionSource() }, null) { App.sheetMsg = null },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .navigationBarsPadding()
                            .animateEnterExit(slideInVertically { it / 2 }, slideOutVertically { it / 2 }),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Quick emoji reaction pill
                        GlassPill(
                            modifier = Modifier.fillMaxWidth(),
                            strong = true,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                QUICK_EMOJIS.forEach { emoji ->
                                    GlassText(
                                        emoji, 26.sp, FontWeight.Normal, GlassColors.text,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                App.react(sheet.id, emoji)
                                                App.sheetMsg = null
                                            }
                                            .padding(6.dp)
                                    )
                                }
                            }
                        }
                        GlassCard(
                            modifier = Modifier.fillMaxWidth().clickable(enabled = false) {},
                            corner = 26.dp,
                            strong = true,
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            Column {
                                GlassMenuRow(Icons.Rounded.Reply, "Reply", GlassColors.text) {
                                    App.reply = sheet
                                    App.sheetMsg = null
                                }
                                if (!sheet.isAudio && !sheet.isImage) {
                                    GlassMenuRow(Icons.Rounded.ContentCopy, "Copy text", GlassColors.text) {
                                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("message", sheet.text))
                                        App.toast("Copied")
                                        App.sheetMsg = null
                                    }
                                }
                                if (sheet.uid == me && sheet.id > 0) {
                                    GlassMenuRow(Icons.Rounded.Check, "Select messages", GlassColors.accentCyan) {
                                        if (sheet.id !in selectedIds) selectedIds.add(sheet.id)
                                        App.sheetMsg = null
                                    }
                                    GlassMenuRow(Icons.Rounded.DeleteOutline, "Delete for everyone", GlassColors.danger) {
                                        val target = sheet
                                        App.sheetMsg = null
                                        App.ask("Delete this message for everyone?", "Delete", true) {
                                            App.deleteMessage(target)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Multi-photo caption preview overlay
        if (pendingUris.isNotEmpty()) {
            Box(
                Modifier.fillMaxSize().background(Color(0xE6040712)).zIndex(25f)
            ) {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassCircleButton(Icons.Rounded.Close, tint = Color.White) {
                            pendingUris = emptyList(); imgCaption = ""
                        }
                        Spacer(Modifier.width(12.dp))
                        GlassText("${pendingUris.size} photo(s) selected", 16.sp, FontWeight.Bold, Color.White)
                    }
                    Spacer(Modifier.height(16.dp))
                    LazyRow(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(pendingUris) { u ->
                            AsyncImage(
                                model = u,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .widthIn(max = 320.dp)
                                    .heightIn(max = 460.dp)
                                    .clip(RoundedCornerShape(22.dp))
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassInput(
                            value = imgCaption,
                            onValueChange = { imgCaption = it },
                            placeholder = "Add a caption…",
                            modifier = Modifier.weight(1f),
                            corner = 24.dp
                        )
                        GlassPrimaryButton(
                            text = "Send",
                            icon = Icons.Rounded.Send,
                            height = 48.dp,
                            onClick = {
                                App.sendImages(pendingUris, imgCaption)
                                pendingUris = emptyList()
                                imgCaption = ""
                            }
                        )
                    }
                }
            }
        }

        // Image / GIF lightbox
        val lb = lightboxUrl
        if (lb != null) {
            Box(
                Modifier.fillMaxSize().background(Color(0xF202040A)).clickable { lightboxUrl = null }.zIndex(28f),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = lb,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                )
                GlassCircleButton(
                    icon = Icons.Rounded.Close,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp),
                    onClick = { lightboxUrl = null }
                )
            }
        }
    }
}

@Composable
private fun GlassMessageBubble(
    msg: Msg,
    mine: Boolean,
    prevSame: Boolean,
    nextSame: Boolean,
    replyTarget: Msg?,
    reactions: List<String>,
    flashed: Boolean,
    selected: Boolean,
    peerId: String,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onReplyTap: () -> Unit,
    onReactTap: (String) -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val time = remember(msg.createdMs) { if (msg.createdMs > 0) timeFmt.format(Date(msg.createdMs)) else "" }
    val shape = RoundedCornerShape(
        topStart = if (!mine && prevSame) 8.dp else 22.dp,
        topEnd = if (mine && prevSame) 8.dp else 22.dp,
        bottomStart = if (!mine && nextSame) 8.dp else if (!mine) 6.dp else 22.dp,
        bottomEnd = if (mine && nextSame) 8.dp else if (mine) 6.dp else 22.dp
    )
    val bgBrush = when {
        flashed -> Brush.linearGradient(listOf(GlassColors.accentCyan.copy(0.6f), GlassColors.orbC.copy(0.5f)))
        mine -> Brush.linearGradient(listOf(GlassColors.bubbleOutTop, GlassColors.bubbleOutBottom))
        else -> Brush.linearGradient(listOf(GlassColors.bubbleInTop, GlassColors.bubbleInBottom))
    }
    val fg = if (mine) GlassColors.bubbleOutText else GlassColors.text
    val subFg = if (mine) Color.White.copy(0.75f) else GlassColors.textMuted
    val grouped = reactions.groupingBy { it }.eachCount()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(GlassColors.accentCyan.copy(0.18f), RoundedCornerShape(14.dp)) else Modifier)
            .padding(vertical = 1.dp),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(shape)
                .then(
                    if (msg.isSticker) Modifier
                    else Modifier
                        .background(bgBrush, shape)
                        .border(0.8.dp, if (mine) Color.White.copy(0.35f) else GlassColors.rimStart.copy(0.38f), shape)
                )
                .pointerInput(msg.id) {
                    detectTapGestures(onTap = { onTap() }, onLongPress = { onLongPress() })
                }
                .padding(
                    horizontal = if (msg.isImage) 6.dp else 13.dp,
                    vertical = if (msg.isImage) 6.dp else 9.dp
                )
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (replyTarget != null) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(if (GlassTheme.dark) 0.26f else 0.10f))
                            .clickable(onClick = onReplyTap)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(2.5.dp).height(24.dp).clip(CircleShape).background(if (mine) Color.White else GlassColors.accentCyan))
                        Spacer(Modifier.width(7.dp))
                        Column {
                            GlassText(replyTarget.name, 10.5.sp, FontWeight.SemiBold, if (mine) Color.White else GlassColors.accentCyan, maxLines = 1)
                            GlassText(replyTarget.preview, 11.5.sp, FontWeight.Normal, subFg, maxLines = 1)
                        }
                    }
                }

                when {
                    msg.isAudio -> GlassVoiceContent(msg, mine, fg, subFg)
                    msg.isImage -> {
                        AsyncImage(
                            model = msg.imageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .widthIn(min = 160.dp, max = 260.dp)
                                .heightIn(min = 120.dp, max = 260.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        if (msg.imageCaption.isNotBlank()) {
                            GlassText(
                                msg.imageCaption, 14.sp, FontWeight.Normal, fg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    else -> GlassText(msg.text, 14.5.sp, FontWeight.Normal, fg, lineHeight = 20.sp)
                }

                // Time + status ticks
                Row(
                    modifier = Modifier.align(Alignment.End).padding(horizontal = if (msg.isImage) 6.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    GlassText(time, 10.sp, FontWeight.Normal, subFg)
                    if (mine) {
                        val icon = when {
                            msg.temp -> Icons.Rounded.Schedule
                            else -> Icons.Rounded.DoneAll
                        }
                        GlassIcon(icon, subFg, 13.dp)
                    }
                }
            }
        }

        if (grouped.isNotEmpty()) {
            Row(
                Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                grouped.forEach { (emoji, count) ->
                    GlassPill(
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                        onClick = { onReactTap(emoji) }
                    ) {
                        GlassText(if (count > 1) "$emoji $count" else emoji, 11.5.sp, FontWeight.Medium, GlassColors.text)
                    }
                }
            }
        }

        // Reaction burst pop
        val burst = App.bursts[msg.id]
        if (burst != null) {
            keyOfBurst(burst.first, burst.second)
        }
    }
}

@Composable
private fun keyOfBurst(seq: Int, emoji: String) {
    var visible by remember(seq) { mutableStateOf(true) }
    LaunchedEffect(seq) { delay(700); visible = false }
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        GlassText(emoji, 20.sp, FontWeight.Normal, GlassColors.text, align = TextAlign.Center)
    }
}

@Composable
private fun GlassVoiceContent(msg: Msg, mine: Boolean, fg: Color, subFg: Color) {
    val playing = VoicePlayer.playingId == msg.id
    val prog = if (playing) VoicePlayer.progress else 0f
    val secs = if (playing && VoicePlayer.seconds > 0f) VoicePlayer.seconds.toInt() else msg.audioDur
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(200.dp)) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (mine) Color.White.copy(0.24f) else GlassColors.accentCyan.copy(0.22f))
                .clickable { VoicePlayer.toggle(msg.id, msg.audioUrl) },
            contentAlignment = Alignment.Center
        ) {
            GlassIcon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, fg, 20.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth().height(22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val bars = remember(msg.id) {
                    val h = kotlin.math.abs(msg.id.hashCode())
                    List(18) { i -> 0.3f + (((h + i * 37) % 10) / 14f) }
                }
                bars.forEachIndexed { idx, amp ->
                    val filled = (idx.toFloat() / bars.size) <= prog
                    Box(
                        Modifier
                            .weight(1f)
                            .height((20 * amp).dp)
                            .clip(CircleShape)
                            .background(if (filled) fg else subFg.copy(0.45f))
                    )
                }
            }
            GlassText(
                String.format(Locale.US, "%d:%02d", secs / 60, secs % 60),
                10.5.sp, FontWeight.Medium, subFg
            )
        }
    }
}
