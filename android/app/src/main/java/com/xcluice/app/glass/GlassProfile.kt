@file:OptIn(androidx.compose.animation.ExperimentalAnimationApi::class)

package com.xcluice.app.glass

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.xcluice.app.data.Api
import com.xcluice.app.data.Cfg
import com.xcluice.app.data.ChatUser
import com.xcluice.app.data.Post
import com.xcluice.app.data.Profile
import com.xcluice.app.data.Who
import com.xcluice.app.data.agoShort
import com.xcluice.app.data.hostOf
import com.xcluice.app.data.isImageUrl
import com.xcluice.app.data.normalizeLink
import com.xcluice.app.state.App
import kotlinx.coroutines.launch

@Composable
fun GlassProfileTab() {
    val me = App.user
    if (me == null) {
        Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
            GlassCard(
                modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth(),
                corner = 26.dp,
                strong = true,
                contentPadding = PaddingValues(20.dp)
            ) {
                GlassEmptyState(
                    icon = Icons.Rounded.Person,
                    title = "Guest mode",
                    subtitle = "Sign in to manage your profile, follow creators, and post updates.",
                    actionLabel = "Sign in",
                    onAction = { App.signOut() }
                )
            }
        }
        return
    }
    GlassProfileBody(who = Who(me.displayName, me.email, me.avatarUrl, me.id), isOverlay = false, onBack = null)
}

@Composable
fun GlassProfileOverlay() {
    val target = App.profile
    AnimatedVisibility(
        visible = target != null,
        enter = fadeIn() + slideInVertically { it / 10 },
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize().zIndex(18f)
    ) {
        if (target != null) {
            BackHandler(
                enabled = App.viewing == null && !App.composing && !App.editingProfile &&
                    App.storyQueue == null && App.storyDraft == null && App.confirm == null
            ) { App.profile = null }
            GlassBackdrop {
                GlassProfileBody(who = target, isOverlay = true, onBack = { App.profile = null })
            }
        }
    }
}

@Composable
private fun GlassProfileBody(who: Who, isOverlay: Boolean, onBack: (() -> Unit)?) {
    val ctx = LocalContext.current
    val me = App.user
    val resolved: Profile = App.resolve(who)
    val isSelf = me != null && (resolved.id == me.id || (resolved.email.isNotBlank() && resolved.email.equals(me.email, true)))
    val verified = App.isVerified(resolved.id.ifBlank { null }, resolved.email)
    val isFollowing = resolved.id.isNotBlank() && App.isFollowing(resolved.id)
    val isBlocked = resolved.id.isNotBlank() && resolved.id in App.blocked
    var authorPosts by remember(resolved.id, resolved.email) { mutableStateOf<List<Post>>(emptyList()) }
    var loadingPosts by remember(resolved.id, resolved.email) { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) App.changeAvatarFromUri(uri)
    }

    LaunchedEffect(resolved.id, resolved.email) {
        if (resolved.id.isNotBlank()) App.loadCounts(resolved.id)
        if (resolved.email.isNotBlank()) {
            loadingPosts = true
            authorPosts = Api.postsByAuthor(resolved.email)
                ?: App.posts.filter { it.authorEmail.equals(resolved.email, true) }
            loadingPosts = false
        }
    }

    fun shareProfile() {
        val url = "${Cfg.SITE}/#profile-${resolved.id}"
        val i = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Check out ${resolved.name.ifBlank { resolved.username }} on Xcluice: $url")
        runCatching { ctx.startActivity(Intent.createChooser(i, "Share profile")) }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            top = 14.dp,
            bottom = if (isOverlay) 48.dp else 108.dp,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        if (isOverlay && onBack != null) {
            item(key = "back") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassCircleButton(Icons.Rounded.ArrowBack, strong = true, onClick = onBack)
                    Spacer(Modifier.width(12.dp))
                    GlassText("Profile", 19.sp, FontWeight.Bold, GlassColors.text, serif = true)
                }
            }
        } else {
            item(key = "top_hdr") {
                Column {
                    GlassKicker("Your Account")
                    Spacer(Modifier.height(1.dp))
                    GlassText("Profile", 28.sp, FontWeight.Bold, GlassColors.text, serif = true)
                }
            }
        }

        item(key = "hero") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                corner = 26.dp,
                strong = true,
                elevation = 4.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(contentAlignment = Alignment.Center) {
                        GlassAvatar(
                            url = if (isSelf) me?.avatarUrl ?: resolved.photo else resolved.photo,
                            fallbackKey = resolved.email,
                            size = 84.dp,
                            ringColor = GlassColors.blue.copy(alpha = 0.6f),
                            ringWidth = 2.dp,
                            modifier = if (isSelf) Modifier.glassPress(scaleTo = 0.95f) { avatarPicker.launch("image/*") } else Modifier
                        )
                        if (isSelf) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(GlassColors.bgTop)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(GlassColors.blue)
                                    .clickable { avatarPicker.launch("image/*") },
                                contentAlignment = Alignment.Center
                            ) {
                                GlassIcon(Icons.Rounded.CameraAlt, Color.White, 14.dp)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        GlassText(
                            (if (isSelf) me?.displayName else resolved.name).orEmpty().ifBlank { resolved.username.ifBlank { "Member" } },
                            22.sp, FontWeight.Bold, GlassColors.text, serif = true
                        )
                        if (verified) {
                            Spacer(Modifier.width(5.dp))
                            VerifiedSeal(17.dp)
                        }
                    }

                    if (resolved.username.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        GlassText("@${resolved.username}", 13.sp, FontWeight.Medium, GlassColors.blueInk)
                    }

                    if (resolved.role.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        GlassToneBadge(resolved.role, GlassTone.GREEN)
                    }

                    if (resolved.bio.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        GlassText(resolved.bio, 13.5.sp, FontWeight.Normal, GlassColors.textSub, align = TextAlign.Center, serif = true)
                    }

                    if (resolved.website.isNotBlank()) {
                        val norm = normalizeLink(resolved.website)
                        if (norm != null) {
                            Spacer(Modifier.height(10.dp))
                            GlassPill(
                                tint = GlassColors.blueSoft,
                                borderColor = GlassColors.accentBorder,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.5.dp),
                                onClick = {
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(norm)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GlassIcon(Icons.Rounded.Link, GlassColors.blueInk, 14.dp)
                                    Spacer(Modifier.width(5.dp))
                                    GlassText(hostOf(norm), 12.5.sp, FontWeight.Medium, GlassColors.blueInk)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Box(Modifier.fillMaxWidth().height(0.6.dp).background(GlassColors.hairline))
                    Spacer(Modifier.height(14.dp))

                    // Multi-tone reference stats
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        GlassStatCell(authorPosts.size.toString(), "Posts", GlassColors.blue)
                        GlassStatCell(App.followersOf(resolved.id).toString(), "Followers", GlassColors.green)
                        GlassStatCell(App.followingOf(resolved.id).toString(), "Following", GlassColors.coral)
                    }

                    Spacer(Modifier.height(16.dp))

                    if (isSelf) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassActionTile(Icons.Rounded.Edit, "Edit", Modifier.weight(1f)) { App.editingProfile = true }
                            GlassActionTile(Icons.Rounded.Share, "Share", Modifier.weight(1f)) { shareProfile() }
                            GlassActionTile(
                                if (GlassTheme.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                if (GlassTheme.dark) "Light" else "Dark",
                                Modifier.weight(1f)
                            ) { GlassTheme.toggle(ctx) }
                            GlassActionTile(Icons.Rounded.Logout, "Sign out", Modifier.weight(1f), color = GlassColors.danger) {
                                App.ask("Sign out of Xcluice?", "Sign out", true) { App.signOut() }
                            }
                        }
                    } else if (resolved.id.isNotBlank()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPrimaryButton(
                                text = if (isFollowing) "Following" else "Follow",
                                icon = if (isFollowing) null else Icons.Rounded.PersonAdd,
                                modifier = Modifier.weight(1.35f),
                                height = 46.dp,
                                containerColor = if (isFollowing) GlassColors.pillNeutral else GlassColors.blue,
                                contentColor = if (isFollowing) GlassColors.text else Color.White,
                                onClick = { App.toggleFollow(resolved.id) }
                            )
                            GlassActionTile(Icons.Rounded.ChatBubbleOutline, "Chat", Modifier.weight(1f)) {
                                val cu = App.chatUsers.firstOrNull { it.uid == resolved.id }
                                    ?: ChatUser(resolved.id, resolved.name, resolved.email, resolved.photo, null)
                                App.profile = null
                                App.tab = 1
                                App.openThread(cu)
                            }
                            GlassActionTile(Icons.Rounded.Share, "Share", Modifier.weight(0.9f)) { shareProfile() }
                            GlassActionTile(
                                Icons.Rounded.Block,
                                if (isBlocked) "Unblock" else "Block",
                                Modifier.weight(0.9f),
                                color = if (isBlocked) GlassColors.blue else GlassColors.danger
                            ) {
                                if (isBlocked) App.unblockContact(resolved.id, resolved.name)
                                else App.ask("Block ${resolved.name}?", "Block", true) {
                                    App.blockContact(resolved.id, resolved.name)
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "posts_hdr") {
            GlassKicker("Published Posts", modifier = Modifier.padding(start = 6.dp, top = 4.dp))
        }

        if (loadingPosts && authorPosts.isEmpty()) {
            item(key = "p_load") { GlassShimmerCard(height = 100.dp) }
        } else if (authorPosts.isEmpty()) {
            item(key = "p_empty") {
                GlassCard(corner = 22.dp, contentPadding = PaddingValues(20.dp)) {
                    GlassText("No posts yet.", 13.5.sp, FontWeight.Normal, GlassColors.textMuted, align = TextAlign.Center, serif = true, modifier = Modifier.fillMaxWidth())
                }
            }
        } else {
            items(authorPosts.size, key = { "ap_${authorPosts[it].id}" }) { idx ->
                val p = authorPosts[idx]
                val tone = when (idx % 3) { 0 -> GlassTone.BLUE; 1 -> GlassTone.GREEN; else -> GlassTone.CORAL }
                val tc = GlassColors.tone(tone)
                val thumb = p.thumbUrl?.takeIf { it.isNotBlank() } ?: p.fileUrl.takeIf { isImageUrl(it) }
                GlassCard(
                    modifier = Modifier.fillMaxWidth().glassPress(scaleTo = 0.99f) { App.open(p, ctx) },
                    corner = 22.dp,
                    elevation = 1.5.dp,
                    contentPadding = PaddingValues(13.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (thumb != null) {
                            AsyncImage(
                                model = thumb,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(tc.solid))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            GlassText(p.title.ifBlank { p.headline }, 15.5.sp, FontWeight.Bold, GlassColors.text, maxLines = 1, serif = true)
                            if (p.subject.isNotBlank() && p.subject != p.title) {
                                GlassText(p.subject, 12.5.sp, FontWeight.Normal, GlassColors.textSub, maxLines = 2, serif = true)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassText(agoShort(p.createdMs), 11.sp, FontWeight.Normal, GlassColors.textMuted)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GlassIcon(Icons.Rounded.Favorite, GlassColors.coral, 11.5.dp)
                                    Spacer(Modifier.width(3.dp))
                                    GlassText(p.likes.toString(), 11.sp, FontWeight.Normal, GlassColors.textMuted)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GlassIcon(Icons.Rounded.Visibility, GlassColors.textMuted, 11.5.dp)
                                    Spacer(Modifier.width(3.dp))
                                    GlassText(p.taps.toString(), 11.sp, FontWeight.Normal, GlassColors.textMuted)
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
private fun GlassStatCell(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GlassText(value, 19.sp, FontWeight.Bold, color, serif = true)
        GlassText(label, 11.5.sp, FontWeight.Normal, GlassColors.textSub, serif = true)
    }
}

@Composable
private fun GlassActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    color: Color = GlassColors.textSub,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(54.dp)
            .glassPress(scaleTo = 0.95f, onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(GlassColors.pillNeutral)
            .border(0.6.dp, GlassColors.hairline, RoundedCornerShape(14.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GlassIcon(icon, color, 17.dp)
        Spacer(Modifier.height(2.dp))
        GlassText(label, 10.5.sp, FontWeight.Medium, color, maxLines = 1)
    }
}

@Composable
fun GlassEditProfileSheet() {
    val show = App.editingProfile
    val me = App.user
    AnimatedVisibility(
        visible = show && me != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize().zIndex(26f)
    ) {
        if (me == null) return@AnimatedVisibility
        val scope = rememberCoroutineScope()
        val prof = App.profiles.firstOrNull { it.id == me.id }
        var name by remember(show) { mutableStateOf(me.displayName) }
        var username by remember(show) { mutableStateOf(me.username) }
        var bio by remember(show) { mutableStateOf(prof?.bio ?: "") }
        var site by remember(show) { mutableStateOf(prof?.website ?: "") }
        var msg by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }

        var oldPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        var passMsg by remember { mutableStateOf<String?>(null) }
        var passBusy by remember { mutableStateOf(false) }

        BackHandler(enabled = true) { if (!busy && !passBusy) App.editingProfile = false }

        val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) App.changeAvatarFromUri(uri)
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(GlassColors.scrim)
                .clickable(remember { MutableInteractionSource() }, null) { if (!busy) App.editingProfile = false },
            contentAlignment = Alignment.BottomCenter
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 700.dp)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .animateEnterExit(slideInVertically { it / 2 }, slideOutVertically { it / 2 }),
                corner = 28.dp,
                strong = true,
                elevation = 14.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassText("Edit Profile", 21.sp, FontWeight.Bold, GlassColors.text, serif = true, modifier = Modifier.weight(1f))
                        GlassCircleButton(Icons.Rounded.Close, size = 34.dp, iconSize = 17.dp) {
                            if (!busy) App.editingProfile = false
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassAvatar(url = me.avatarUrl, fallbackKey = me.email, size = 54.dp)
                        GlassPill(tint = GlassColors.blueSoft, borderColor = GlassColors.accentBorder, onClick = { pickAvatar.launch("image/*") }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIcon(Icons.Rounded.CameraAlt, GlassColors.blueInk, 15.dp)
                                Spacer(Modifier.width(6.dp))
                                GlassText("Change photo", 13.sp, FontWeight.SemiBold, GlassColors.blueInk)
                            }
                        }
                    }

                    GlassInput(name, { name = it }, "Display name", leading = Icons.Rounded.Person)
                    GlassInput(username, { username = it }, "Username", leading = Icons.Rounded.AlternateEmail)
                    GlassInput(bio, { bio = it }, "Bio", singleLine = false, maxLines = 3, minHeight = 74.dp)
                    GlassInput(site, { site = it }, "Website (https://…)", leading = Icons.Rounded.Link)

                    if (msg != null) {
                        GlassText(msg ?: "", 13.sp, FontWeight.Medium, GlassColors.danger)
                    }

                    GlassPrimaryButton(
                        text = "Save profile",
                        icon = Icons.Rounded.Save,
                        loading = busy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (busy) return@GlassPrimaryButton
                            busy = true; msg = null
                            App.saveProfile(name.trim(), username.trim().lowercase(), bio.trim(), site.trim()) { err ->
                                busy = false
                                if (err != null) msg = err else App.editingProfile = false
                            }
                        }
                    )

                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(0.6.dp).background(GlassColors.hairline))
                    Spacer(Modifier.height(2.dp))

                    GlassText("Change password", 15.sp, FontWeight.Bold, GlassColors.text, serif = true)
                    GlassInput(
                        oldPass, { oldPass = it; passMsg = null }, "Current password",
                        leading = Icons.Rounded.Lock,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    GlassInput(
                        newPass, { newPass = it; passMsg = null }, "New password (min 6 chars)",
                        leading = Icons.Rounded.Lock,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    if (passMsg != null) {
                        GlassText(passMsg ?: "", 12.5.sp, FontWeight.Medium, GlassColors.blueInk)
                    }
                    GlassPill(
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        onClick = {
                            if (passBusy) return@GlassPill
                            if (newPass.length < 6) { passMsg = "New password must be at least 6 characters."; return@GlassPill }
                            passBusy = true; passMsg = null
                            scope.launch {
                                val res = Api.changePassword(me.email, oldPass, newPass)
                                passBusy = false
                                if (res == null) {
                                    oldPass = ""; newPass = ""
                                    passMsg = "Password updated!"
                                } else passMsg = res
                            }
                        }
                    ) {
                        if (passBusy) GlassSpinner(size = 17.dp, color = GlassColors.blue)
                        else GlassText("Update password", 13.5.sp, FontWeight.Medium, GlassColors.text)
                    }
                }
            }
        }
    }
}
