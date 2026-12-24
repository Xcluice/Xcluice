@file:OptIn(androidx.compose.animation.ExperimentalAnimationApi::class)

package com.xcluice.app.glass

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Title
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.xcluice.app.data.isLinkUrl
import com.xcluice.app.data.normalizeLink
import com.xcluice.app.state.App
import com.xcluice.app.state.Draft
import com.xcluice.app.state.EditDraft
import com.xcluice.app.state.Posting
import kotlinx.coroutines.launch

@Composable
fun GlassPostSheet() {
    val show = App.composing
    val editing = App.editing
    AnimatedVisibility(
        visible = show,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize().zIndex(24f)
    ) {
        val scope = rememberCoroutineScope()
        var title by remember(editing?.id, show) { mutableStateOf(editing?.title ?: "") }
        var desc by remember(editing?.id, show) { mutableStateOf(editing?.subject ?: "") }
        var linkText by remember(editing?.id, show) {
            mutableStateOf(editing?.linkUrl?.takeIf { it.isNotBlank() } ?: editing?.fileUrl?.takeIf { isLinkUrl(it) } ?: "")
        }
        var thumbText by remember(editing?.id, show) { mutableStateOf("") }
        var thumbLink by remember(editing?.id, show) { mutableStateOf("") }
        var fileUri by remember(editing?.id, show) { mutableStateOf<Uri?>(null) }
        var thumbUri by remember(editing?.id, show) { mutableStateOf<Uri?>(null) }
        var keepThumb by remember(editing?.id, show) { mutableStateOf(editing?.thumbUrl != null) }
        var busy by remember { mutableStateOf(false) }

        val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) fileUri = it }
        val pickThumb = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) { thumbUri = it; keepThumb = false } }

        fun close() {
            if (busy) return
            App.composing = false
            App.editing = null
        }

        androidx.activity.compose.BackHandler(enabled = true) { close() }

        Box(
            Modifier
                .fillMaxSize()
                .background(GlassColors.scrim)
                .clickable(remember { MutableInteractionSource() }, null) { close() },
            contentAlignment = Alignment.BottomCenter
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 700.dp)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .animateEnterExit(
                        enter = slideInVertically { it / 2 },
                        exit = slideOutVertically { it / 2 }
                    ),
                corner = 28.dp,
                strong = true,
                elevation = 16.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassText(
                            if (editing != null) "Edit Post" else "Create Post",
                            21.sp, FontWeight.Bold, GlassColors.text, serif = true,
                            modifier = Modifier.weight(1f)
                        )
                        GlassCircleButton(
                            icon = Icons.Rounded.Close,
                            size = 34.dp,
                            iconSize = 17.dp,
                            tint = GlassColors.textSub,
                            onClick = { close() }
                        )
                    }

                    GlassInput(title, { title = it }, "Title", leading = Icons.Rounded.Title)

                    GlassInput(
                        desc, { desc = it }, "Description or subject…",
                        singleLine = false, maxLines = 4, minHeight = 88.dp
                    )

                    GlassInput(linkText, { linkText = it }, "External link (optional)", leading = Icons.Rounded.Link)

                    if (editing == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassPill(
                                modifier = Modifier.height(40.dp),
                                tint = if (fileUri != null) GlassColors.accentSoft else null,
                                borderColor = if (fileUri != null) GlassColors.accentBorder else null,
                                onClick = { pickFile.launch("*/*") }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GlassIcon(Icons.Rounded.AttachFile, GlassColors.accent, 16.dp)
                                    Spacer(Modifier.width(6.dp))
                                    GlassText(
                                        fileUri?.let { Posting.nameOf(it).ifBlank { "File selected" } } ?: "Attach file",
                                        13.sp, FontWeight.Medium, GlassColors.text, maxLines = 1
                                    )
                                }
                            }
                            if (fileUri != null) {
                                GlassCircleButton(
                                    icon = Icons.Rounded.Close,
                                    size = 32.dp,
                                    iconSize = 15.dp,
                                    tint = GlassColors.textSub,
                                    onClick = { fileUri = null }
                                )
                            }
                        }
                    }

                    GlassText("Cover thumbnail (optional)", 12.5.sp, FontWeight.Medium, GlassColors.textSub)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassPill(
                            modifier = Modifier.height(38.dp),
                            onClick = { pickThumb.launch("image/*") }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIcon(Icons.Rounded.Image, GlassColors.accent, 15.dp)
                                Spacer(Modifier.width(6.dp))
                                GlassText("Pick image", 12.5.sp, FontWeight.Medium, GlassColors.text)
                            }
                        }
                        if (thumbUri != null || keepThumb) {
                            GlassPill(
                                modifier = Modifier.height(38.dp),
                                onClick = { thumbUri = null; keepThumb = false }
                            ) {
                                GlassText("Remove", 12.sp, FontWeight.Medium, GlassColors.danger)
                            }
                        }
                    }

                    val previewModel: Any? = thumbUri ?: if (keepThumb) editing?.thumbUrl else null
                    if (previewModel != null) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }

                    GlassInput(
                        thumbText,
                        { thumbText = it; if (it.isNotBlank()) keepThumb = false },
                        "Or auto-generate text cover card",
                        leading = Icons.Rounded.TextFields
                    )

                    GlassInput(
                        thumbLink,
                        { thumbLink = it },
                        "Or cover image URL (https://…)",
                        leading = Icons.Rounded.Image
                    )

                    Spacer(Modifier.height(2.dp))

                    GlassPrimaryButton(
                        text = if (editing != null) "Save changes" else "Publish post",
                        icon = if (editing != null) Icons.Rounded.Save else Icons.Rounded.Publish,
                        loading = busy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (busy) return@GlassPrimaryButton
                            val rawLink = linkText.trim()
                            val normLink = if (rawLink.isEmpty()) null else normalizeLink(rawLink)
                            val badLink = rawLink.isNotEmpty() && normLink == null
                            val normThumb = thumbLink.trim().takeIf { it.isNotEmpty() }?.let { normalizeLink(it) }
                            if (editing == null) {
                                if (badLink) { App.toast("That link doesn't look right"); return@GlassPrimaryButton }
                                if (title.isBlank() && desc.isBlank() && fileUri == null && normLink == null) {
                                    App.toast("Add a title, file, or link"); return@GlassPrimaryButton
                                }
                                busy = true
                                val draft = Draft(
                                    title = title.trim(),
                                    desc = desc.trim(),
                                    link = normLink,
                                    file = fileUri,
                                    thumbUri = thumbUri,
                                    thumbText = thumbText.trim().takeIf { it.isNotEmpty() },
                                    thumbLink = normThumb
                                )
                                close()
                                scope.launch { Posting.publish(draft); busy = false }
                            } else {
                                busy = true
                                scope.launch {
                                    val ok = Posting.saveEdit(
                                        editing,
                                        EditDraft(
                                            title = title.trim(),
                                            desc = desc.trim(),
                                            link = normLink,
                                            newThumb = thumbUri,
                                            thumbText = thumbText.trim().takeIf { it.isNotEmpty() },
                                            keepThumb = keepThumb,
                                            rawLinkBad = badLink,
                                            thumbLink = normThumb
                                        )
                                    )
                                    busy = false
                                    if (ok) { App.composing = false; App.editing = null }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
