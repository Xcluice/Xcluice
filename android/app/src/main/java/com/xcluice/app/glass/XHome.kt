@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.xcluice.app.glass

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.xcluice.app.data.*
import com.xcluice.app.data.Updater
import com.xcluice.app.state.App
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ---------------- helpers ----------------

internal fun isOnline(lastActive: String?): Boolean {
    val ms = parseMs(lastActive)
    return ms > 0L && System.currentTimeMillis() - ms < 3 * 60_000L
}

/** 11:25, Tue, Dec 22 or 22.12.25, like the reference. */
private fun listTime(ms: Long): String {
    if (ms <= 0L) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = ms }
    val pattern = when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) -> "HH:mm"
        now.timeInMillis - ms < 6 * 86_400_000L -> "EEE"
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) -> "MMM d"
        else -> "dd.MM.yy"
    }
    return SimpleDateFormat(pattern, Locale.ENGLISH).format(then.time)
}

private fun strokeIcon(name: String, d: String, filled: Boolean): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes(d),
        pathFillType = PathFillType.NonZero,
        fill = if (filled) SolidColor(Color.Black) else null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ).build()

private const val BUBBLES =
    "M9.5 3.5C5.6 3.5 2.5 6.1 2.5 9.4C2.5 11 3.2 12.4 4.4 13.5L3.5 16.5L6.9 14.9C7.7 15.2 8.6 15.3 9.5 15.3C13.4 15.3 16.5 12.7 16.5 9.4C16.5 6.1 13.4 3.5 9.5 3.5Z " +
    "M18.6 9.6C20.4 10.6 21.5 12.3 21.5 14.2C21.5 15.5 21 16.7 20.1 17.6L20.8 20.3L17.9 18.9C17.1 19.2 16.3 19.3 15.4 19.3C13.4 19.3 11.6 18.6 10.4 17.4"
private val BubblesFilled by lazy { strokeIcon("bubblesF", BUBBLES, true) }
private val BubblesLine by lazy { strokeIcon("bubblesL", BUBBLES, false) }

/** Items slide up and fade in one after another. */
@Composable
private fun Stagger(index: Int, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (index < 12) delay(index * 35L)
        a.animateTo(1f, tween(340, easing = LiquidEase))
    }
    Box(Modifier.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 18.dp.toPx() }) { content() }
}

/** Spring pop used by the floating buttons. */
@Composable
private fun Pop(modifier: Modifier = Modifier, wait: Long = 0, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(wait); a.animateTo(1f, spring(0.6f, 420f)) }
    Box(modifier.graphicsLayer { scaleX = a.value; scaleY = a.value }) { content() }
}

@Composable
private fun RoundButton(icon: ImageVector, size: Dp, bg: Color, tint: Color, iconSize: Dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(size).glassPress(scaleTo = 0.9f, onClick = onClick).background(bg),
        contentAlignment = Alignment.Center
    ) { GlassIcon(icon, tint, iconSize) }
}

private class MenuItem(val icon: ImageVector, val label: String, val onClick: () -> Unit)

@Composable
private fun Kebab(items: List<MenuItem>, size: Dp = 40.dp, bg: Color = Color.Transparent) {
    var open by remember { mutableStateOf(false) }
    Box {
        RoundButton(Icons.Rounded.MoreVert, size, bg, GlassColors.text, 22.dp) { open = true }
        if (open) {
            Dialog(onDismissRequest = { open = false }) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(GlassColors.surfaceStrongTop).padding(vertical = 8.dp)
                ) {
                    items.forEachIndexed { i, m ->
                        Stagger(i) {
                            Row(
                                Modifier.fillMaxWidth().clickable { open = false; m.onClick() }.padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassIcon(m.icon, GlassColors.textSub, 20.dp)
                                Spacer(Modifier.width(16.dp))
                                GlassText(m.label, 14.sp, FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "Updating..." with breathing dots while syncing, otherwise the app name. */
@Composable
private fun TitleBar() {
    val busy = App.syncing || (App.user != null && !App.chatUsersLoaded)
    AnimatedContent(busy, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "title") { b ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassText(if (b) "Updating" else "Xchat", 17.sp, FontWeight.Medium)
            if (b) {
                val inf = rememberInfiniteTransition(label = "dots")
                repeat(3) { i ->
                    val al by inf.animateFloat(
                        0.15f, 1f,
                        infiniteRepeatable(tween(500), RepeatMode.Reverse, StartOffset(i * 170)),
                        label = "d$i"
                    )
                    GlassText(".", 17.sp, FontWeight.Medium, modifier = Modifier.graphicsLayer { alpha = al })
                }
            }
        }
    }
}

@Composable
private fun SearchPill(value: String, hint: String, onChange: (String) -> Unit) {
    Row(
        Modifier.padding(horizontal = 9.5.dp).fillMaxWidth().height(34.dp).clip(CircleShape).background(GlassColors.field)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIcon(Icons.Rounded.Search, GlassColors.textSub, 17.dp)
        Spacer(Modifier.width(19.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) GlassText(hint, 13.sp, FontWeight.Bold, GlassColors.textMuted)
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                cursorBrush = SolidColor(GlassColors.accent),
                textStyle = androidx.compose.ui.text.TextStyle(color = GlassColors.text, fontSize = 13.sp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            RoundButton(Icons.Rounded.Close, 26.dp, Color.Transparent, GlassColors.textMuted, 16.dp) { onChange("") }
        }
    }
}

@Composable
private fun Avatar(url: String?, key: String, size: Dp, online: Boolean = false) {
    GlassAvatar(url = url, fallbackKey = key, size = size, online = online)
}

/** One chat / contact / channel row, 65.5dp tall like the reference. */
@Composable
private fun ListRow(
    photo: String?, key: String, title: String, preview: String, time: String,
    online: Boolean = false, sent: Boolean = false, unread: Int = 0, verified: Boolean = false,
    highlight: Boolean = false, onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(65.5.dp).clickable(onClick = onClick).padding(start = 9.5.dp, end = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(photo, key, 48.dp, online)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    GlassText(title, 14.sp, FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    if (verified) { Spacer(Modifier.width(4.dp)); VerifiedSeal(13.dp) }
                }
                if (sent) { GlassIcon(Icons.Rounded.Check, GlassColors.blue, 15.dp); Spacer(Modifier.width(4.dp)) }
                GlassText(time, 11.sp, FontWeight.Bold, GlassColors.textMuted)
            }
            Spacer(Modifier.height(1.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassText(
                    preview, 13.sp, FontWeight.Bold,
                    if (highlight) GlassColors.blueInk else GlassColors.textMuted,
                    maxLines = 1, modifier = Modifier.weight(1f)
                )
                AnimatedVisibility(unread > 0, enter = scaleIn(spring(0.55f)), exit = scaleOut()) {
                    Box(
                        Modifier.padding(start = 8.dp).height(19.dp).widthIn(min = 19.dp).clip(CircleShape)
                            .background(GlassColors.blue).padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) { GlassText(if (unread > 99) "99+" else "$unread", 10.5.sp, FontWeight.Bold, Color.White) }
                }
            }
        }
    }
}

private fun channelPhoto(): String =
    App.profiles.firstOrNull { it.username.equals("momin", true) }?.photo?.takeIf { it.isNotBlank() } ?: "${Cfg.SITE}/icon-192.png"

private fun latestPost(): Post? = App.posts.maxByOrNull { it.createdMs }

private fun thread(me: String, uid: String) = App.messages.filter {
    ((it.uid == me && it.toUid == uid) || (it.uid == uid && it.toUid == me)) && !App.isBlockedMsg(it)
}

private fun unreadOf(me: String, uid: String): Int {
    val read = App.readMap[uid] ?: 0L
    return thread(me, uid).count { it.uid == uid && it.createdMs > read }
}

// ---------------- Chats ----------------

private class Entry(val user: ChatUser?, val at: Long)

@Composable
fun XChatsTab() {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var blockedSheet by remember { mutableStateOf(false) }
    val tick = App.tick
    val me = App.user?.id

    val storyPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) App.storyDraft = uri
    }

    BackHandler(enabled = App.tab == 0 && App.thread == null && !App.channelOpen && App.profile == null && (blockedSheet || query.isNotEmpty())) {
        if (blockedSheet) blockedSheet = false else query = ""
    }
    LaunchedEffect(App.blocked.size) { if (App.blocked.isEmpty()) blockedSheet = false }

    val entries = remember(App.chatUsers, App.messages, App.posts, App.blocked, query, tick, me) {
        val q = query.trim().lowercase()
        val list = ArrayList<Entry>()
        if (q.isEmpty() || "xcluice".contains(q)) list.add(Entry(null, latestPost()?.createdMs ?: 0L))
        if (me != null) {
            App.chatUsers.filter { it.uid != me && it.uid !in App.blocked }.forEach { u ->
                val last = thread(me, u.uid).lastOrNull()
                if (q.isEmpty()) { if (last != null) list.add(Entry(u, last.createdMs)) }
                else if (u.name.lowercase().contains(q) || u.email.lowercase().contains(q)) list.add(Entry(u, last?.createdMs ?: 0L))
            }
        }
        list.sortedByDescending { it.at }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 19.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TitleBar() }
                Kebab(buildList {
                    if (me != null) add(MenuItem(Icons.Rounded.Add, "New post") { App.composing = true })
                    add(MenuItem(Icons.Rounded.DarkMode, if (GlassTheme.dark) "Light theme" else "Dark theme") { GlassTheme.toggle(ctx) })
                    if (App.blocked.isNotEmpty()) add(MenuItem(Icons.Rounded.Block, "Blocked users") { blockedSheet = true })
                })
            }
            Spacer(Modifier.height(2.dp))
            SearchPill(query, "Search Chats") { query = it }
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 130.dp)) {
                items(entries, key = { it.user?.uid ?: "channel" }) { e ->
                    Box(Modifier.animateItemPlacement(tween(300))) {
                        Stagger(entries.indexOf(e)) {
                            val u = e.user
                            if (u == null) {
                                val p = latestPost()
                                ListRow(channelPhoto(), "xcluice", "Xcluice", p?.headline ?: "Channel", listTime(p?.createdMs ?: 0L), verified = true) {
                                    App.channelOpen = true
                                }
                            } else if (me != null) {
                                val last = thread(me, u.uid).lastOrNull()
                                val typingAt = App.typingFrom[u.uid] ?: 0L
                                val typing = typingAt > 0L && System.currentTimeMillis() - typingAt < 5000L
                                ListRow(
                                    u.photo, u.email, u.name.ifBlank { "Member" },
                                    if (typing) "typing…" else last?.preview ?: "Tap to start chatting",
                                    listTime(e.at), online = isOnline(u.lastActive), sent = last?.uid == me,
                                    unread = unreadOf(me, u.uid), verified = App.isVerified(u.uid, u.email), highlight = typing
                                ) { App.openThread(u) }
                            }
                        }
                    }
                }
                if (me == null) item(key = "signin") {
                    GlassEmptyState(Icons.Rounded.Lock, "Sign in to chat", "Messages and voice notes unlock when you sign in.", actionLabel = "Sign in", onAction = { App.signOut() })
                }
            }
        }

        if (me != null) {
            Column(
                Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 17.dp, bottom = 65.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Pop(wait = 60) {
                    RoundButton(Icons.Outlined.PhotoCamera, 31.dp, GlassColors.fabMuted, GlassColors.text, 18.dp) { storyPicker.launch("image/*") }
                }
                Spacer(Modifier.height(8.dp))
                Pop(wait = 130) {
                    Box(
                        Modifier.size(41.dp).glassPress(scaleTo = 0.9f) { App.tab = 1 }.background(GlassColors.blue),
                        contentAlignment = Alignment.Center
                    ) { NewChatGlyph() }
                }
            }
        }
        if (blockedSheet) BlockedSheet { blockedSheet = false }
    }
}

/** White speech bubble with a plus cut into it. */
@Composable
private fun NewChatGlyph() {
    val plus = GlassColors.blue
    Canvas(Modifier.size(20.dp)) {
        val s = size.width
        drawCircle(Color.White, s * 0.47f, Offset(s / 2, s / 2))
        drawPath(androidx.compose.ui.graphics.Path().apply {
            moveTo(s * 0.1f, s * 0.62f); lineTo(s * 0.04f, s * 0.95f); lineTo(s * 0.42f, s * 0.92f); close()
        }, Color.White)
        drawRect(plus, Offset(s * 0.28f, s * 0.45f), Size(s * 0.44f, s * 0.1f))
        drawRect(plus, Offset(s * 0.45f, s * 0.28f), Size(s * 0.1f, s * 0.44f))
    }
}

@Composable
private fun BlockedSheet(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).clip(RoundedCornerShape(20.dp)).background(GlassColors.surfaceStrongTop).padding(16.dp)) {
            GlassText("Blocked users", 17.sp, FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            if (App.blocked.isEmpty()) GlassText("No blocked users.", 13.sp, color = GlassColors.textSub)
            LazyColumn {
                items(App.blocked.sorted(), key = { it }) { uid ->
                    val cu = App.chatUsers.firstOrNull { it.uid == uid }
                    val pr = App.profiles.firstOrNull { it.id == uid }
                    val name = cu?.name?.takeIf { it.isNotBlank() } ?: pr?.name?.takeIf { it.isNotBlank() } ?: "Blocked user"
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(cu?.photo ?: pr?.photo, cu?.email ?: pr?.email ?: uid, 40.dp)
                        Spacer(Modifier.width(10.dp))
                        GlassText(name, 14.sp, FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
                        GlassPill(tint = GlassColors.blueSoft, onClick = { App.unblockContact(uid, name) }) {
                            GlassText("Unblock", 12.sp, FontWeight.Bold, GlassColors.blueInk)
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Contacts ----------------

@Composable
fun XContactsTab() {
    var query by remember { mutableStateOf("") }
    val tick = App.tick
    val me = App.user?.id
    val people = remember(App.chatUsers, App.blocked, query, tick) {
        val q = query.trim().lowercase()
        App.chatUsers.filter { it.uid != me && it.uid !in App.blocked }
            .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.email.lowercase().contains(q) }
            .sortedByDescending { parseMs(it.lastActive) }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Box(Modifier.height(48.dp).padding(start = 19.dp), contentAlignment = Alignment.CenterStart) {
            GlassText("Contacts", 17.sp, FontWeight.Medium)
        }
        SearchPill(query, "Search Contacts") { query = it }
        Spacer(Modifier.height(12.dp))
        if (me == null) {
            GlassEmptyState(Icons.Rounded.Lock, "Sign in", "Sign in to see contacts.", actionLabel = "Sign in", onAction = { App.signOut() })
        } else LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
            items(people, key = { it.uid }) { u ->
                Stagger(people.indexOf(u)) {
                    val on = isOnline(u.lastActive)
                    ListRow(
                        u.photo, u.email, u.name.ifBlank { "Member" },
                        if (on) "online" else "last seen " + listTime(parseMs(u.lastActive)).ifBlank { "recently" },
                        "", online = on, verified = App.isVerified(u.uid, u.email), highlight = on
                    ) { App.openThread(u) }
                }
            }
        }
    }
}

// ---------------- Settings ----------------

@Composable
private fun SettingRow(icon: ImageVector, label: String, sub: String, danger: Boolean = false, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIcon(icon, if (danger) GlassColors.danger else GlassColors.textSub, 22.dp)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            GlassText(label, 14.sp, FontWeight.Medium, if (danger) GlassColors.danger else GlassColors.text)
            GlassText(sub, 11.sp, FontWeight.Bold, GlassColors.textMuted)
        }
        trailing?.invoke()
    }
}

@Composable
private fun Toggle(on: Boolean) {
    val x by animateDpAsState(if (on) 18.dp else 2.dp, spring(0.7f, 500f), label = "tx")
    val bg by animateColorAsState(if (on) GlassColors.blue else GlassColors.field, label = "tb")
    Box(Modifier.size(38.dp, 22.dp).clip(CircleShape).background(bg)) {
        Box(Modifier.offset(x = x, y = 2.dp).size(18.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun XSettingsTab() {
    val ctx = LocalContext.current
    var blockedSheet by remember { mutableStateOf(false) }
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Box(Modifier.height(48.dp).padding(start = 19.dp), contentAlignment = Alignment.CenterStart) {
                GlassText("Settings", 17.sp, FontWeight.Medium)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 10.5.dp).clip(RoundedCornerShape(13.dp)).background(GlassColors.tile)) {
                if (App.user != null) SettingRow(Icons.Rounded.Edit, "Account", "Name, username, bio, password") { App.editingProfile = true }
                SettingRow(Icons.Rounded.DarkMode, "Dark mode", "Black and white shades", trailing = { Toggle(GlassTheme.dark) }) { GlassTheme.toggle(ctx) }
                SettingRow(Icons.Rounded.Notifications, "Notifications", "Sounds and alerts") {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
                }
                if (App.user != null) SettingRow(Icons.Rounded.Block, "Blocked users", "${App.blocked.size} blocked") { blockedSheet = true }
                SettingRow(Icons.Rounded.SystemUpdate, "Updates", if (App.newBuild > 0) "Build ${App.newBuild} is ready" else "Xchat $version") {
                    if (App.newBuild > 0) Updater.start(ctx, App.newBuildUrl()) else { App.checkLatestRelease(); App.toast("Checking for updates") }
                }
                if (App.user != null) SettingRow(Icons.Rounded.Logout, "Sign out", "Leave this account", danger = true) {
                    App.ask("Sign out of Xchat?", "Sign out", true) { App.signOut() }
                } else SettingRow(Icons.Rounded.Login, "Sign in", "Chat, post and share") { App.signOut() }
            }
        }
    }
    if (blockedSheet) BlockedSheet { blockedSheet = false }
}

// ---------------- Profile ----------------

@Composable
private fun QrDialog(url: String, onDismiss: () -> Unit) {
    val m = remember(url) { QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 0, 0) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(Modifier.size(230.dp)) {
                val cell = size.width / m.width
                for (x in 0 until m.width) for (y in 0 until m.height)
                    if (m.get(x, y)) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
            Spacer(Modifier.height(10.dp))
            GlassText("Scan to open my profile", 13.sp, FontWeight.Bold, Color.Black)
        }
    }
}

@Composable
private fun ProfileTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(46.dp).glassPress(scaleTo = 0.95f, shape = RoundedCornerShape(13.dp), onClick = onClick).background(GlassColors.tile),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GlassIcon(icon, GlassColors.text, 20.dp)
        Spacer(Modifier.height(2.dp))
        GlassText(label, 10.5.sp, FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun InfoLine(value: String, label: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 15.5.dp, vertical = 7.dp)) {
        GlassText(value, 14.sp, FontWeight.Bold, maxLines = 3)
        GlassText(label, 11.sp, FontWeight.Bold, GlassColors.textMuted)
    }
}

@Composable
private fun SegmentTabs(selected: Int, onSelect: (Int) -> Unit) {
    val x by animateDpAsState(if (selected == 0) 3.dp else 59.dp, spring(0.75f, 420f), label = "sx")
    val w by animateDpAsState(if (selected == 0) 53.dp else 108.dp, spring(0.75f, 420f), label = "sw")
    Box(Modifier.size(170.dp, 30.dp).clip(CircleShape).background(GlassColors.tile)) {
        Box(Modifier.offset(x = x, y = 3.dp).size(w, 24.dp).clip(CircleShape).background(GlassColors.blueSoft))
        Row(Modifier.fillMaxSize().padding(horizontal = 3.dp)) {
            listOf("Posts" to 53.dp, "Archived Posts" to 111.dp).forEachIndexed { i, (t, width) ->
                Box(
                    Modifier.width(width).fillMaxHeight().clip(CircleShape).clickable { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    GlassText(t, 12.sp, FontWeight.Medium, if (i == selected) GlassColors.blueInk else GlassColors.textSub, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun XProfileTab() {
    val ctx = LocalContext.current
    val me = App.user
    if (me == null) {
        Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
            GlassEmptyState(Icons.Rounded.Person, "Guest mode", "Sign in to manage your profile and post updates.", actionLabel = "Sign in", onAction = { App.signOut() })
        }
        return
    }
    val prof = App.profiles.firstOrNull { it.id == me.id }
    var segment by remember { mutableIntStateOf(0) }
    var qr by remember { mutableStateOf(false) }
    var fetched by remember(me.id) { mutableStateOf<List<Post>>(emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) App.changeAvatarFromUri(uri)
    }
    // Only refetch when the number of my posts in the feed changes, to save data.
    val mineInFeed = App.posts.count { it.authorEmail.equals(me.email, true) }
    LaunchedEffect(me.id, mineInFeed) {
        App.loadCounts(me.id)
        fetched = Api.postsByAuthor(me.email) ?: App.posts.filter { it.authorEmail.equals(me.email, true) }
    }
    val url = "${Cfg.SITE}/#profile-${me.id}"
    fun share() {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Find me on Xchat: $url")
        runCatching { ctx.startActivity(Intent.createChooser(i, "Share profile")) }
    }
    val shown = fetched.filter { (it.id in App.archived) == (segment == 1) }
    val grow = remember { Animatable(0.7f) }
    LaunchedEffect(App.tab == 3) { if (App.tab == 3) { grow.snapTo(0.7f); grow.animateTo(1f, spring(0.55f, 300f)) } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 120.dp)) {
            item(key = "head") {
                Box(Modifier.fillMaxWidth()) {
                    RoundButton(Icons.Rounded.QrCode2, 39.5.dp, GlassColors.tile, GlassColors.text, 21.dp, Modifier.padding(start = 5.5.dp, top = 4.dp)) { qr = true }
                    Box(Modifier.align(Alignment.TopEnd).padding(end = 6.dp, top = 4.dp)) {
                        Kebab(
                            listOf(
                                MenuItem(Icons.Rounded.Share, "Share profile") { share() },
                                MenuItem(Icons.Rounded.Logout, "Sign out") { App.ask("Sign out of Xchat?", "Sign out", true) { App.signOut() } }
                            ),
                            size = 39.5.dp, bg = GlassColors.tile
                        )
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value }
                                .glassPress(scaleTo = 0.95f) { picker.launch("image/*") }
                        ) { Avatar(me.avatarUrl ?: prof?.photo, me.email, 82.dp) }
                        Spacer(Modifier.height(13.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassText(me.displayName.ifBlank { me.username }, 18.sp, FontWeight.Medium)
                            if (App.isVerified(me.id, me.email)) { Spacer(Modifier.width(5.dp)); VerifiedSeal(16.dp) }
                        }
                        GlassText("online", 12.5.sp, FontWeight.Bold, GlassColors.textMuted)
                    }
                }
            }
            item(key = "tiles") {
                Row(Modifier.padding(start = 11.5.dp, end = 11.5.dp, top = 20.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ProfileTile(Icons.Rounded.AddAPhoto, "Set Photo", Modifier.weight(1f)) { picker.launch("image/*") }
                    ProfileTile(Icons.Rounded.Edit, "Edit Info", Modifier.weight(1f)) { App.editingProfile = true }
                    ProfileTile(Icons.Rounded.Settings, "Settings", Modifier.weight(1f)) { App.tab = 2 }
                }
            }
            item(key = "channel") {
                val p = latestPost()
                Column(
                    Modifier.padding(start = 10.5.dp, end = 10.5.dp, top = 15.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp)).background(GlassColors.card).clickable { App.channelOpen = true }
                        .padding(start = 13.dp, end = 13.dp, top = 11.dp, bottom = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassText("Channel", 12.5.sp, FontWeight.Medium, GlassColors.blueInk)
                        Spacer(Modifier.width(5.dp))
                        Box(Modifier.clip(CircleShape).background(GlassColors.blueSoft).padding(horizontal = 6.dp, vertical = 1.dp)) {
                            GlassText("${App.profiles.size} subscribers", 10.sp, FontWeight.Medium, GlassColors.blueInk)
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Row {
                        Avatar(channelPhoto(), "xcluice", 48.dp)
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassText("Xcluice", 14.sp, FontWeight.Medium, modifier = Modifier.weight(1f))
                                GlassText(listTime(p?.createdMs ?: 0L), 11.sp, FontWeight.Bold, GlassColors.textMuted)
                            }
                            GlassText(p?.headline ?: "No posts yet", 13.sp, FontWeight.Bold, GlassColors.textMuted, maxLines = 1)
                        }
                    }
                }
            }
            item(key = "info") {
                Column(
                    Modifier.padding(start = 10.5.dp, end = 10.5.dp, top = 10.5.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp)).background(GlassColors.card).padding(vertical = 8.dp)
                ) {
                    InfoLine(App.phone.ifBlank { "Add number" }, "Mobile") { App.editingProfile = true }
                    InfoLine(prof?.bio?.ifBlank { null } ?: "Add a few words about yourself", "Bio") { App.editingProfile = true }
                    InfoLine("@${me.username}", "Username") { share() }
                }
            }
            item(key = "segment") {
                Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
                    SegmentTabs(segment) { segment = it }
                }
            }
            if (shown.isEmpty()) item(key = "none") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 56.dp, vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    GlassText(if (segment == 0) "No posts yet…" else "Nothing archived", 17.sp, FontWeight.Medium, align = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    GlassText(
                        if (segment == 0) "Publish photos and videos to display on your profile page" else "Hold a post to archive it on this phone",
                        12.sp, FontWeight.Bold, GlassColors.textMuted, align = TextAlign.Center
                    )
                }
            }
            items(shown, key = { it.id }) { p ->
                Stagger(shown.indexOf(p)) {
                    val thumb = p.thumbUrl?.takeIf { it.isNotBlank() } ?: p.fileUrl.takeIf { isImageUrl(it) }
                    Row(
                        Modifier.padding(start = 10.5.dp, end = 10.5.dp, top = 10.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp)).background(GlassColors.card)
                            .combinedClickable(
                                onClick = { App.open(p, ctx) },
                                onLongClick = {
                                    App.toggleArchive(p.id)
                                    App.toast(if (p.id in App.archived) "Post archived" else "Post restored")
                                }
                            ).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (thumb != null) {
                            AsyncImage(thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)))
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            GlassText(p.headline, 14.sp, FontWeight.Medium, maxLines = 2)
                            GlassText(listTime(p.createdMs) + "  ·  " + p.likes + " likes", 11.sp, FontWeight.Bold, GlassColors.textMuted)
                        }
                    }
                }
            }
        }
        Pop(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 64.dp), wait = 100) {
            Row(
                Modifier.height(33.dp).glassPress(scaleTo = 0.94f) { App.composing = true }.background(GlassColors.blue).padding(horizontal = 17.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIcon(Icons.Rounded.PhotoCamera, Color.White, 16.dp)
                Spacer(Modifier.width(8.dp))
                GlassText("Add a post", 12.sp, FontWeight.Medium, Color.White)
            }
        }
    }
    if (qr) QrDialog(url) { qr = false }
}

// ---------------- bottom bar ----------------

@Composable
fun XBottomNav(modifier: Modifier = Modifier) {
    val me = App.user
    val unread = if (me == null) 0 else App.chatUsers.filter { it.uid != me.id && !App.isBlockedEither(it.uid) }
        .count { unreadOf(me.id, it.uid) > 0 }
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier.widthIn(max = 279.dp).fillMaxWidth().height(47.5.dp).clip(CircleShape)
                .background(GlassColors.surfaceStrongTop).padding(3.dp)
        ) {
            val slot = maxWidth / 4
            val x by animateDpAsState(slot * App.tab, spring(0.72f, 380f), label = "thumb")
            Box(Modifier.offset(x = x).width(slot).fillMaxHeight().padding(horizontal = 1.5.dp).clip(CircleShape).background(GlassColors.blueSoft))
            Row(Modifier.fillMaxSize()) {
                listOf("Chats", "Contacts", "Settings", "Profile").forEachIndexed { i, label ->
                    val on = App.tab == i
                    val tint by animateColorAsState(if (on) GlassColors.blue else GlassColors.text, tween(200), label = "t$i")
                    val bounce = remember { Animatable(1f) }
                    LaunchedEffect(on) { if (on) { bounce.snapTo(0.7f); bounce.animateTo(1f, spring(0.4f, 500f)) } }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().glassPress(scaleTo = 0.92f) { App.tab = i },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(Modifier.size(22.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }, contentAlignment = Alignment.Center) {
                            when {
                                i == 0 -> GlassIcon(if (on) BubblesFilled else BubblesLine, tint, 21.dp)
                                i == 1 -> GlassIcon(Icons.Outlined.AccountCircle, tint, 21.dp)
                                i == 2 -> GlassIcon(if (on) Icons.Rounded.Settings else Icons.Outlined.Settings, tint, 21.dp)
                                me != null -> Avatar(me.avatarUrl, me.email, 19.dp)
                                else -> GlassIcon(Icons.Rounded.Person, tint, 21.dp)
                            }
                            if (i == 0 && unread > 0) {
                                Box(Modifier.align(Alignment.TopEnd).size(8.dp).clip(CircleShape).background(GlassColors.coral))
                            }
                        }
                        GlassText(label, 10.sp, FontWeight.Medium, tint, maxLines = 1)
                    }
                }
            }
        }
    }
}

// ---------------- full screen overlays ----------------

@Composable
fun XChannelOverlay() {
    AnimatedVisibility(
        visible = App.channelOpen,
        enter = slideInHorizontally(tween(300, easing = LiquidEase)) { it } + fadeIn(),
        exit = slideOutHorizontally(tween(240)) { it } + fadeOut(),
        modifier = Modifier.fillMaxSize().zIndex(12f)
    ) {
        BackHandler(
            enabled = App.viewing == null && !App.composing && App.profile == null &&
                App.storyQueue == null && App.storyDraft == null && App.confirm == null
        ) { App.channelOpen = false }
        GlassBackdrop(Modifier.clickable(remember { MutableInteractionSource() }, null) {}) { GlassFeedTab() }
    }
}

@Composable
fun XThreadOverlay() {
    AnimatedContent(
        targetState = App.thread,
        transitionSpec = {
            if (targetState != null) (slideInHorizontally(tween(300, easing = LiquidEase)) { it } + fadeIn()) togetherWith fadeOut()
            else fadeIn() togetherWith (slideOutHorizontally(tween(240)) { it } + fadeOut())
        },
        contentKey = { it?.uid },
        modifier = Modifier.fillMaxSize().zIndex(14f),
        label = "thread"
    ) { peer ->
        if (peer != null) GlassBackdrop(Modifier.clickable(remember { MutableInteractionSource() }, null) {}) { GlassChatThreadScreen(peer) }
        else Box(Modifier.fillMaxSize())
    }
}
