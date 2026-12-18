package com.xcluice.app.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.data.Api
import com.xcluice.app.data.Post
import com.xcluice.app.data.Who
import com.xcluice.app.data.hostOf
import com.xcluice.app.data.normalizeLink
import com.xcluice.app.data.parseMs
import com.xcluice.app.state.App
import kotlinx.coroutines.launch

@Composable
fun ProfileTab() {
    val u = App.user
    if (u == null) {
        Box(Modifier.fillMaxSize().background(TgBg), contentAlignment = Alignment.Center) {
            Column(Modifier.enter(0).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(80.dp).clip(CircleShape).background(TgBlue), contentAlignment = Alignment.Center) {
                    Glyph(G.ME, 36.dp, Color.White)
                }
                Spacer(Modifier.height(20.dp))
                T("You're browsing as a guest", 20.sp, FontWeight.SemiBold, TgText, align = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                T("Sign in to post, customize your profile, and chat.", 14.5f.sp, color = TgSub, align = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                BtnWhite("Sign In", Modifier.width(200.dp)) { App.guest = false }
            }
        }
    } else {
        ProfileBody(Who(u.displayName, u.email, u.avatarUrl, u.id), own = true, onClose = null)
    }
}

@Composable
fun ProfileOverlay() {
    val w = App.profile
    var last by remember { mutableStateOf<Who?>(null) }
    if (w != null) last = w
    BackHandler(w != null) { App.profile = null }
    AnimatedVisibility(
        w != null,
        enter = slideInHorizontally(tween(300, easing = OutExpo)) { it } + fadeIn(tween(180)),
        exit = slideOutHorizontally(tween(220)) { it } + fadeOut(tween(160))
    ) {
        last?.let { ProfileBody(it, own = it.email.equals(App.user?.email, true), onClose = { App.profile = null }) }
    }
}

@Composable
private fun ProfileBody(who: Who, own: Boolean, onClose: (() -> Unit)?) {
    val ctx = LocalContext.current
    val pr = App.resolve(who)
    val id = pr.id.ifBlank { who.uid ?: "" }
    val email = pr.email.ifBlank { who.email }
    var posts by remember(email) { mutableStateOf<List<Post>?>(null) }
    LaunchedEffect(email, App.posts) { posts = (Api.postsByAuthor(email) ?: posts ?: emptyList()).distinctBy { it.id } }
    LaunchedEffect(id) { if (id.isNotBlank()) App.loadCounts(id) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) App.changeAvatarFromUri(uri)
    }
    val addStory = rememberStoryPicker()
    val photo = if (own) (App.user?.avatarUrl ?: pr.photo ?: who.photo) else (pr.photo ?: who.photo)
    val name = if (own) (App.user?.displayName ?: pr.name) else pr.name.ifBlank { who.name }
    val username = pr.username.ifBlank { email.substringBefore("@") }
    val list = posts
    val verified = pr.verified || App.isVerified(id.ifBlank { null }, email) || (own && App.user?.verified == true)
    val role = pr.role.ifBlank { if (own) App.user?.role ?: "" else "" }
    val chatUser = App.chatUsers.firstOrNull { it.email.equals(email, true) || (id.isNotBlank() && it.uid == id) }
    val following = id.isNotBlank() && App.isFollowing(id)
    val isBlockedEither = !own && id.isNotBlank() && App.isBlockedEither(id)
    val hasStory = !isBlockedEither && id.isNotBlank() && App.storiesOf(id).isNotEmpty()
    val activeNow = !isBlockedEither && chatUser?.lastActive != null && (System.currentTimeMillis() - parseMs(chatUser.lastActive)) < 60_000
    val joined = remember(pr.joined) {
        pr.joined?.let {
            runCatching {
                java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(parseMs(it)))
            }.getOrNull()
        }
    }
    val fc = App.counts[id]

    Column(Modifier.fillMaxSize().background(TgBgGray).blockTouches()) {
        Row(
            Modifier.fillMaxWidth().background(TgBar).statusBarsPadding().height(54.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onClose != null) {
                Box(Modifier.size(42.dp).pressable(true, 0.86f) { onClose() }.clip(CircleShape), contentAlignment = Alignment.Center) {
                    Glyph(G.BACK, 22.dp, TgText, sw = 2.2f)
                }
                Spacer(Modifier.width(6.dp))
                T("Profile", 19.sp, FontWeight.SemiBold, TgText, modifier = Modifier.weight(1f))
            } else {
                Spacer(Modifier.width(10.dp))
                T("Settings", 20.sp, FontWeight.SemiBold, TgText, modifier = Modifier.weight(1f))
            }
            if (own) {
                Box(Modifier.size(42.dp).pressable(true, 0.86f) { App.editingProfile = true }.clip(CircleShape), contentAlignment = Alignment.Center) {
                    Glyph(G.EDIT, 20.dp, TgText, sw = 2.0f)
                }
            }
            if (id.isNotBlank()) {
                Box(Modifier.size(42.dp).pressable(true, 0.86f) {
                    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "https://xcluice.vercel.app/#profile-$id") }
                    ctx.startActivity(Intent.createChooser(i, "Share profile").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.clip(CircleShape), contentAlignment = Alignment.Center) {
                    Glyph(G.SHARE, 20.dp, TgText, sw = 2.0f)
                }
            }
        }

        LazyVerticalGrid(
            GridCells.Fixed(3),
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 130.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(span = { GridItemSpan(3) }) {
                Column(
                    Modifier.fillMaxWidth().background(TgBg).padding(top = 18.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.pressable(true, 0.94f) {
                        if (hasStory) App.openStories(listOf(id), 0, 0) else if (own) pickPhoto.launch("image/*")
                    }, contentAlignment = Alignment.Center) {
                        StoryRing(if (isBlockedEither) null else id.ifBlank { null }, 104.dp) {
                            Avatar(photo, email.ifBlank { name }, if (hasStory) 94.dp else 100.dp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        T(name, 22.sp, FontWeight.SemiBold, TgText, maxLines = 1)
                        if (verified) Tick(18.dp)
                    }
                    Spacer(Modifier.height(2.dp))
                    T(
                        when {
                            own -> "online"
                            activeNow -> "online"
                            else -> "last seen recently"
                        },
                        14.sp,
                        color = if (own || activeNow) TgOnline else TgSub
                    )
                    Spacer(Modifier.height(16.dp))

                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (own) {
                            TgProfileTile(G.EDIT, "Edit", Modifier.weight(1f)) { App.editingProfile = true }
                            TgProfileTile(G.CAMERA, "Photo", Modifier.weight(1f)) { pickPhoto.launch("image/*") }
                            TgProfileTile(G.PLUS, "Story", Modifier.weight(1f)) { addStory() }
                            TgProfileTile(G.SHARE, "Share", Modifier.weight(1f)) {
                                if (id.isNotBlank()) {
                                    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "https://xcluice.vercel.app/#profile-$id") }
                                    ctx.startActivity(Intent.createChooser(i, "Share profile").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                        } else {
                            if (chatUser != null && App.user != null) {
                                TgProfileTile(G.CHAT, "Message", Modifier.weight(1f)) {
                                    App.profile = null; App.tab = 1; App.openThread(chatUser)
                                }
                            }
                            if (App.user != null && id.isNotBlank()) {
                                TgProfileTile(
                                    if (following) G.CHECK else G.PLUS,
                                    if (following) "Following" else "Follow",
                                    Modifier.weight(1f),
                                    active = following
                                ) { App.toggleFollow(id) }
                            }
                            if (id.isNotBlank()) {
                                TgProfileTile(G.SHARE, "Share", Modifier.weight(1f)) {
                                    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "https://xcluice.vercel.app/#profile-$id") }
                                    ctx.startActivity(Intent.createChooser(i, "Share profile").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                            if (App.user != null && id.isNotBlank()) {
                                val isB = id in App.blocked
                                val nm = chatUser?.name ?: name.ifBlank { "this user" }
                                TgProfileTile(
                                    G.BLOCK,
                                    if (isB) "Unblock" else "Block",
                                    Modifier.weight(1f),
                                    tint = TgRed
                                ) {
                                    if (isB) App.unblockContact(id, nm)
                                    else App.ask("Block $nm? They won't be able to message you, see your online status, or notify you.", "Block", true) { App.blockContact(id, nm) }
                                }
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(3) }) {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp).background(TgBg)) {
                    T("Info", 14.sp, FontWeight.SemiBold, TgBlueHeader, Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp))
                    TgInfoRow("@$username", "Username", divider = true)
                    if (pr.bio.isNotBlank()) {
                        Column(
                            Modifier.fillMaxWidth()
                                .drawBehind { drawLine(TgDivider, Offset(18.dp.toPx(), size.height), Offset(size.width, size.height), 0.75.dp.toPx()) }
                                .padding(horizontal = 18.dp, vertical = 11.dp)
                        ) {
                            LinkText(pr.bio, 15.5f.sp, TgText, lineHeight = 21.sp, linkColor = TgBlueText)
                            Spacer(Modifier.height(2.dp))
                            T("Bio", 13.sp, color = TgSub)
                        }
                    }
                    if (pr.website.isNotBlank()) {
                        TgInfoRow(
                            hostOf(pr.website), "Website",
                            valueColor = TgBlueText, divider = true,
                            onClick = { openUrl(ctx, pr.website) }
                        )
                    }
                    if (role.isNotBlank() && !role.equals("user", true) && !role.equals("member", true)) {
                        TgInfoRow(role.replaceFirstChar { it.uppercase() }, "Role", valueColor = TgBlueText, divider = true)
                    }
                    if (joined != null) {
                        TgInfoRow(joined, "Joined", divider = true)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TgStatItem((list?.size ?: 0).toString(), "Posts")
                        TgStatItem(if (id.isBlank()) "—" else num(App.followersOf(id)), "Followers")
                        TgStatItem(if (id.isBlank()) "—" else num(fc?.second ?: App.followingOf(id)), "Following")
                    }
                }
            }

            if (own) {
                item(span = { GridItemSpan(3) }) {
                    Column(Modifier.fillMaxWidth().padding(top = 12.dp).background(TgBg)) {
                        Row(
                            Modifier.fillMaxWidth()
                                .pressable(true, 0.985f) { App.ask("Log out of Xcluice?", "Log Out", true) { App.signOut() } }
                                .padding(horizontal = 18.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Glyph(G.LOGOUT, 20.dp, TgRed)
                            T("Log Out", 16.sp, FontWeight.Medium, TgRed)
                        }
                    }
                }
            }

            item(span = { GridItemSpan(3) }) {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp).background(TgBg)) {
                    T("Posts", 14.sp, FontWeight.SemiBold, TgBlueHeader, Modifier.padding(start = 18.dp, top = 14.dp, bottom = 10.dp))
                }
            }

            if (list == null) {
                item(span = { GridItemSpan(3) }) {
                    Box(Modifier.fillMaxWidth().background(TgBg).padding(28.dp), contentAlignment = Alignment.Center) { Spinner(26.dp, TgBlue) }
                }
            } else if (list.isEmpty()) {
                item(span = { GridItemSpan(3) }) {
                    Box(Modifier.fillMaxWidth().background(TgBg).padding(28.dp), contentAlignment = Alignment.Center) { T("No posts yet", 14.5f.sp, color = TgSub) }
                }
            } else {
                gridItems(list, key = { _, p -> p.id }) { _, p -> GridPost(p) }
            }
        }
    }
}

@Composable
private fun TgProfileTile(g: G, label: String, modifier: Modifier = Modifier, active: Boolean = false, tint: Color = TgBlueText, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (active) TgBlue.copy(alpha = 0.22f) else TgIn)
            .pressable(true, 0.93f, onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Glyph(g, 20.dp, if (active) TgBlue else tint, sw = 2.0f)
        T(label, 12.sp, FontWeight.Medium, if (active) TgBlue else tint, maxLines = 1)
    }
}

@Composable
private fun TgInfoRow(value: String, label: String, valueColor: Color = TgText, divider: Boolean = false, onClick: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.pressable(true, 0.985f, onClick) else Modifier)
            .then(
                if (divider) Modifier.drawBehind {
                    drawLine(TgDivider, Offset(18.dp.toPx(), size.height), Offset(size.width, size.height), 0.75.dp.toPx())
                } else Modifier
            )
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        T(value, 16.sp, FontWeight.Normal, valueColor, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        T(label, 13.sp, color = TgSub, maxLines = 1)
    }
}

@Composable
private fun TgStatItem(n: String, label: String) {
    Column {
        T(n, 17.sp, FontWeight.SemiBold, TgText)
        T(label, 12.5f.sp, color = TgSub)
    }
}

@Composable
private fun GridPost(p: Post) {
    val ctx = LocalContext.current
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).pressable(true, 0.96f) { App.open(p, ctx) }.background(TgBg)
    ) {
        PostThumb(p, Modifier.fillMaxSize(), small = true)
        Box(Modifier.align(Alignment.BottomStart).padding(5.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xA6000000)).padding(horizontal = 5.dp, vertical = 2.dp)) {
            T(kindLabel(p), 8.5f.sp, FontWeight.Bold, Color.White, spacing = 0.5.sp)
        }
    }
}

@Composable
fun EditProfileSheet() {
    val on = App.editingProfile
    val u = App.user
    BackHandler(on) { App.editingProfile = false }
    AnimatedVisibility(
        on && u != null,
        enter = slideInHorizontally(tween(280, easing = OutExpo)) { it } + fadeIn(tween(160)),
        exit = slideOutHorizontally(tween(220)) { it } + fadeOut(tween(140))
    ) {
        val me = App.user ?: return@AnimatedVisibility
        val pr = App.resolve(Who(me.displayName, me.email, me.avatarUrl, me.id))
        var name by remember { mutableStateOf(me.displayName) }
        var username by remember { mutableStateOf(me.username) }
        var bio by remember { mutableStateOf(pr.bio) }
        var site by remember { mutableStateOf(pr.website) }
        var err by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        var pwOpen by remember { mutableStateOf(false) }
        var cur by remember { mutableStateOf("") }
        var nw by remember { mutableStateOf("") }
        var cf by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        val chevRot by animateFloatAsState(if (pwOpen) 180f else 0f, spring(0.7f, 420f), label = "chev")

        fun save() {
            if (busy) return
            val n = name.trim(); val un = username.trim()
            when {
                n.isEmpty() -> err = "Enter a display name."
                un.length < 3 -> err = "Username must be 3–20 letters, numbers or _."
                else -> {
                    val w = site.trim().let { if (it.isBlank()) "" else normalizeLink(it) ?: "" }
                    if (site.isNotBlank() && w.isBlank()) { err = "That website doesn't look right."; return }
                    busy = true; err = null
                    App.saveProfile(n, un, bio.trim(), w) { e -> busy = false; err = e; if (e == null) App.editingProfile = false }
                }
            }
        }

        Column(Modifier.fillMaxSize().background(TgBgGray).blockTouches()) {
            Row(
                Modifier.fillMaxWidth().background(TgBar).statusBarsPadding().height(54.dp)
                    .drawBehind { drawLine(TgDivider, Offset(0f, size.height), Offset(size.width, size.height), 0.75.dp.toPx()) }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(42.dp).pressable(true, 0.86f) { App.editingProfile = false }.clip(CircleShape), contentAlignment = Alignment.Center) {
                    Glyph(G.BACK, 22.dp, TgText, sw = 2.2f)
                }
                Spacer(Modifier.width(8.dp))
                T("Edit Info", 19.sp, FontWeight.SemiBold, TgText, modifier = Modifier.weight(1f))
                Box(Modifier.size(42.dp).pressable(!busy, 0.86f) { save() }.clip(CircleShape), contentAlignment = Alignment.Center) {
                    if (busy) Spinner(20.dp, TgBlue) else Glyph(G.CHECK, 22.dp, TgBlue, sw = 2.4f)
                }
            }

            Column(
                Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())
            ) {
                Column(Modifier.fillMaxWidth().background(TgBg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Lbl("Display name"); InputBox(name, { name = it }, "Your name", maxLen = 40)
                    Lbl("Username"); InputBox(username, { username = it.lowercase().filter { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' } }, "username", maxLen = 20)
                    Lbl("Bio (${bio.length}/160)"); InputBox(bio, { bio = it }, "A few words about you", singleLine = false, minHeight = 76.dp, maxLen = 160)
                    Lbl("Website"); InputBox(site, { site = it }, "example.com", maxLen = 100, keyboard = KeyboardType.Uri)
                    AnimatedVisibility(err != null, enter = expandVertically(tween(200)) + fadeIn(), exit = shrinkVertically(tween(150)) + fadeOut()) {
                        T(err ?: "", 13.sp, FontWeight.Medium, TgRed)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().background(TgBg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth().pressable(true, 0.98f) { pwOpen = !pwOpen }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(G.LOCK, 19.dp, TgBlueText)
                        Spacer(Modifier.width(12.dp))
                        T("Change Password", 15.5f.sp, FontWeight.Medium, TgText, modifier = Modifier.weight(1f))
                        Box(Modifier.graphicsLayer { rotationZ = chevRot }) { Glyph(G.CHEVRON_DOWN, 19.dp, TgSub) }
                    }
                    AnimatedVisibility(pwOpen, enter = expandVertically(tween(240, easing = OutExpo)) + fadeIn(), exit = shrinkVertically(tween(180)) + fadeOut()) {
                        var pwErr by remember { mutableStateOf<String?>(null) }
                        var pwBusy by remember { mutableStateOf(false) }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            InputBox(cur, { cur = it }, "Current password", password = true)
                            InputBox(nw, { nw = it }, "New password (min 6)", password = true)
                            InputBox(cf, { cf = it }, "Confirm new password", password = true)
                            AnimatedVisibility(pwErr != null, enter = expandVertically(tween(200)) + fadeIn(), exit = shrinkVertically(tween(150)) + fadeOut()) {
                                T(pwErr ?: "", 13.sp, FontWeight.Medium, TgRed)
                            }
                            BtnWhite(if (pwBusy) "Updating…" else "Update Password", Modifier.fillMaxWidth(), enabled = !pwBusy) {
                                when {
                                    cur.isEmpty() -> pwErr = "Enter your current password."
                                    nw.length < 6 -> pwErr = "New password must be at least 6 characters."
                                    nw != cf -> pwErr = "Passwords don't match."
                                    else -> {
                                        pwBusy = true; pwErr = null
                                        scope.launch {
                                            val r = Api.changePassword(me.email, cur, nw)
                                            pwBusy = false
                                            if (r == null) { cur = ""; nw = ""; cf = ""; pwOpen = false; App.toast("Password updated") } else pwErr = r
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun Lbl(t: String) { T(t, 13.sp, FontWeight.SemiBold, TgBlueHeader) }
