package com.xcluice.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.xcluice.app.R
import com.xcluice.app.data.ChatUser
import com.xcluice.app.data.Msg
import com.xcluice.app.data.Who
import com.xcluice.app.data.agoShort
import com.xcluice.app.data.parseMs
import com.xcluice.app.state.App
import com.xcluice.app.tg.TgChatActivityEnterView
import com.xcluice.app.tg.TgChatView
import com.xcluice.app.tg.TgTheme
import java.io.File

private val QUICK_REACTIONS = listOf("❤️", "👍", "🔥", "😂", "😮", "😢", "🙏")

@Composable
fun ChatThreadScreen(peer: ChatUser) {
    val ctx = LocalContext.current
    val me = App.user
    val mode = TgTheme.mode

    var lightboxUrl by remember { mutableStateOf<String?>(null) }
    var activeMsg by remember { mutableStateOf<Msg?>(null) }
    var playingAudioId by remember { mutableStateOf<Long?>(null) }

    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recFile by remember { mutableStateOf<File?>(null) }
    var recStartMs by remember { mutableStateOf(0L) }

    val mediaPick = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) App.sendImages(uris, "")
    }
    val audioPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) App.toast("Microphone permission needed for voice notes")
    }

    fun stopAudio() {
        runCatching { player?.stop(); player?.release() }
        player = null
        playingAudioId = null
    }

    fun toggleAudio(m: Msg) {
        if (playingAudioId == m.id) {
            stopAudio()
            return
        }
        stopAudio()
        playingAudioId = m.id
        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(m.audioUrl)
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener { stopAudio() }
            mp.setOnErrorListener { _, _, _ -> stopAudio(); true }
            mp.prepareAsync()
            player = mp
        }.onFailure { stopAudio() }
    }

    fun startVoice() {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            audioPerm.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        runCatching {
            val f = File(ctx.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64000)
            mr.setAudioSamplingRate(44100)
            mr.setOutputFile(f.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            recFile = f
            recStartMs = System.currentTimeMillis()
        }.onFailure {
            App.toast("Could not start voice recording")
        }
    }

    fun stopVoice(send: Boolean) {
        val mr = recorder ?: return
        val f = recFile
        val secs = ((System.currentTimeMillis() - recStartMs) / 1000L).toInt().coerceAtLeast(1)
        recorder = null
        recFile = null
        runCatching { mr.stop() }
        runCatching { mr.release() }
        if (send && f != null && f.exists() && f.length() > 512) {
            App.sendVoice(f, secs)
        } else {
            f?.delete()
        }
    }

    DisposableEffect(peer.uid) {
        onDispose {
            stopAudio()
            stopVoice(false)
        }
    }

    BackHandler {
        when {
            lightboxUrl != null -> lightboxUrl = null
            activeMsg != null -> activeMsg = null
            else -> App.closeThread()
        }
    }

    val msgs = remember(peer.uid, App.messages, App.blocked, App.blockedBy) { App.threadMessages() }
    val now = System.currentTimeMillis()
    val isTyping = (App.typingFrom[peer.uid] ?: 0L) > now - 5_000L
    val lastActiveMs = parseMs(peer.lastActive)
    val isOnline = lastActiveMs > 0L && (now - lastActiveMs) < 120_000L
    val subtitle = when {
        isTyping -> "typing..."
        isOnline -> "online"
        lastActiveMs > 0L -> "last seen ${agoShort(lastActiveMs)} ago"
        else -> "last seen recently"
    }
    val isBlocked = peer.uid in App.blocked
    val peerReadMs = App.readMap[peer.uid] ?: 0L
    val replyMsg = App.reply

    Box(Modifier.fillMaxSize().background(TgWallpaper).navigationBarsPadding().imePadding()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                TgChatView(c).apply {
                    callbacks = object : TgChatView.Callbacks {
                        override fun onBack() { App.closeThread() }
                        override fun onOpenPeerProfile() {
                            App.openProfile(Who(peer.name, peer.email, peer.photo, peer.uid))
                        }
                        override fun onToggleBlock() {
                            if (peer.uid in App.blocked) App.unblockContact(peer.uid, peer.name)
                            else App.ask("Block ${peer.name}?", "Block", true) { App.blockContact(peer.uid, peer.name) }
                        }
                        override fun onMessageLongPress(m: Msg) { activeMsg = m }
                        override fun onMessageReply(m: Msg) { App.reply = m }
                        override fun onOpenImage(url: String) { lightboxUrl = url }
                        override fun onToggleAudio(m: Msg) { toggleAudio(m) }
                        override fun onReact(m: Msg, emoji: String) { App.react(m.id, emoji) }
                    }
                    enterView.delegate = object : TgChatActivityEnterView.Delegate {
                        override fun onSendText(text: String) { App.sendText(text) }
                        override fun onTyping() { App.onTypingInput() }
                        override fun onPickMedia() { mediaPick.launch("image/*") }
                        override fun onReceiveRichMedia(uri: Uri) { App.sendImages(listOf(uri), "") }
                        override fun onClearReply() { App.reply = null }
                        override fun onStartVoice() { startVoice() }
                        override fun onStopVoice(send: Boolean) { stopVoice(send) }
                    }
                }
            },
            update = { view ->
                mode.let { view.applyTheme() }
                view.bindPeer(
                    peer = peer,
                    verified = App.isVerified(peer.uid, peer.email),
                    subtitle = subtitle,
                    isOnlineOrTyping = isTyping || isOnline,
                    blocked = isBlocked
                )
                view.enterView.setReply(replyMsg)
                view.updateMessages(
                    msgs = msgs,
                    myUid = me?.id ?: "",
                    peerReadMs = peerReadMs,
                    allReactions = App.reactions,
                    playingAudioId = playingAudioId
                )
            }
        )

        activeMsg?.let { m ->
            val mine = m.uid == me?.id
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable { activeMsg = null },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier.padding(horizontal = 24.dp).clickable(enabled = false) {},
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        Modifier.clip(RoundedCornerShape(24.dp)).background(TgDialog).padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QUICK_REACTIONS.forEach { emoji ->
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).clickable {
                                    App.react(m.id, emoji)
                                    activeMsg = null
                                },
                                contentAlignment = Alignment.Center
                            ) {
                                T(emoji, 21.sp, FontWeight.Normal, Color.White)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(
                        Modifier.width(220.dp).clip(RoundedCornerShape(14.dp)).background(TgDialog).padding(vertical = 6.dp)
                    ) {
                        TgPopupRow(R.drawable.msg_reply_small, "Reply", TgText) {
                            App.reply = m
                            activeMsg = null
                        }
                        if (!m.isAudio && !m.isImage) {
                            TgPopupRow(R.drawable.msg_copy, "Copy", TgText) {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("msg", m.text))
                                App.toast("Copied to clipboard")
                                activeMsg = null
                            }
                        }
                        if (mine || App.isAdmin()) {
                            TgPopupRow(R.drawable.msg_delete, "Delete", TgRed) {
                                val target = m
                                activeMsg = null
                                App.ask("Delete this message?", "Delete", true) { App.deleteMessage(target) }
                            }
                        }
                    }
                }
            }
        }

        lightboxUrl?.let { url ->
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { lightboxUrl = null }) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier.statusBarsPadding().padding(12.dp).size(44.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)).clickable { lightboxUrl = null },
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = painterResource(R.drawable.ic_ab_back),
                        contentDescription = "Back",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TgPopupRow(iconRes: Int, label: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(iconRes),
            contentDescription = label,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(color),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(16.dp))
        T(label, 15.5.sp, FontWeight.Normal, color)
    }
}
