package com.xcluice.app.glass

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.xcluice.app.data.Api
import com.xcluice.app.data.Who
import com.xcluice.app.data.isImageUrl
import com.xcluice.app.state.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun GlassPostViewer() {
    val post = App.viewing
    AnimatedVisibility(
        visible = post != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize().zIndex(20f)
    ) {
        if (post == null) return@AnimatedVisibility
        val ctx = LocalContext.current
        val live = App.posts.firstOrNull { it.id == post.id } ?: post
        val liked = live.id in App.liked
        val canEdit = App.canEdit(live)
        val ext = live.fileUrl.substringBefore('?').substringAfterLast('.', "").lowercase()
        val isVideo = ext in listOf("mp4", "webm", "mov", "mkv", "3gp", "m4v")
        val isPdf = ext == "pdf"
        val isImg = isImageUrl(live.fileUrl)

        var scale by remember(live.id) { mutableFloatStateOf(1f) }
        var offset by remember(live.id) { mutableStateOf(Offset.Zero) }
        var pdfPages by remember(live.id) { mutableStateOf<List<Bitmap>?>(null) }
        var pdfError by remember(live.id) { mutableStateOf(false) }

        if (isPdf) {
            LaunchedEffect(live.fileUrl) {
                val rendered = withContext(Dispatchers.IO) {
                    runCatching {
                        val dest = File(ctx.cacheDir, "pdf_${Api.sha256Hex(live.fileUrl.toByteArray())}.pdf")
                        if (!dest.exists() || dest.length() == 0L) {
                            if (!Api.download(live.fileUrl, dest)) return@runCatching null
                        }
                        val pfd = ParcelFileDescriptor.open(dest, ParcelFileDescriptor.MODE_READ_ONLY)
                        val r = PdfRenderer(pfd)
                        val list = ArrayList<Bitmap>(r.pageCount)
                        for (i in 0 until r.pageCount) {
                            val page = r.openPage(i)
                            val targetW = minOf(page.width * 2, 1400).coerceAtLeast(320)
                            val targetH = (page.height.toFloat() / page.width * targetW).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()
                            list.add(bmp)
                        }
                        r.close()
                        pfd.close()
                        list
                    }.getOrNull()
                }
                if (rendered != null && rendered.isNotEmpty()) pdfPages = rendered else pdfError = true
            }
        }

        fun openExternal() {
            val url = live.downloadLink ?: live.fileDownloadUrl.ifBlank { live.link ?: return }
            runCatching {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }

        Box(Modifier.fillMaxSize().background(Color(0xFF040712))) {
            // Content body
            when {
                isImg -> {
                    AsyncImage(
                        model = live.fileUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(live.id) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = nextScale
                                    offset = if (nextScale > 1f) offset + pan else Offset.Zero
                                }
                            }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }
                isVideo -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AndroidView(
                            factory = { c ->
                                VideoView(c).apply {
                                    val mc = MediaController(c)
                                    mc.setAnchorView(this)
                                    setMediaController(mc)
                                    setVideoURI(Uri.parse(live.fileUrl))
                                    setOnPreparedListener { start() }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                isPdf -> {
                    val pages = pdfPages
                    when {
                        pages != null -> LazyColumn(
                            contentPadding = PaddingValues(top = 86.dp, bottom = 140.dp, start = 12.dp, end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(pages) { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                )
                            }
                        }
                        pdfError -> GlassEmptyState(
                            icon = Icons.Rounded.InsertDriveFile,
                            title = "Couldn't preview PDF",
                            subtitle = "Open it externally in your PDF reader.",
                            actionLabel = "Open / Download",
                            onAction = { openExternal() },
                            modifier = Modifier.align(Alignment.Center)
                        )
                        else -> Column(
                            Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GlassSpinner(size = 34.dp, color = GlassColors.accentCyan)
                            Spacer(Modifier.height(12.dp))
                            GlassText("Rendering PDF…", 13.5.sp, FontWeight.Medium, Color.White.copy(0.8f))
                        }
                    }
                }
                else -> {
                    GlassBackdrop {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlassCard(
                                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                corner = 28.dp,
                                strong = true,
                                contentPadding = PaddingValues(24.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    GlassIcon(Icons.Rounded.InsertDriveFile, GlassColors.accentCyan, 44.dp)
                                    Spacer(Modifier.height(14.dp))
                                    GlassText(live.title.ifBlank { "Attachment" }, 18.sp, FontWeight.Bold, GlassColors.text, align = TextAlign.Center)
                                    if (live.subject.isNotBlank() && live.subject != live.title) {
                                        Spacer(Modifier.height(6.dp))
                                        GlassText(live.subject, 13.5.sp, FontWeight.Normal, GlassColors.textSub, align = TextAlign.Center)
                                    }
                                    Spacer(Modifier.height(20.dp))
                                    if (live.fileUrl.isNotBlank() || live.link != null) {
                                        GlassPrimaryButton(
                                            text = if (live.type == com.xcluice.app.data.FileType.HTML) "Download file" else "Open externally",
                                            icon = if (live.type == com.xcluice.app.data.FileType.HTML) Icons.Rounded.Download else Icons.Rounded.OpenInNew,
                                            onClick = { openExternal() }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating glass top chrome
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassCircleButton(
                    icon = Icons.Rounded.ArrowBack,
                    tint = Color.White,
                    strong = true,
                    onClick = { App.viewing = null }
                )
                GlassPill(
                    strong = true,
                    contentPadding = PaddingValues(start = 5.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    onClick = {
                        val p = App.profiles.firstOrNull { it.email.equals(live.authorEmail, true) }
                        App.viewing = null
                        App.openProfile(Who(live.authorName, live.authorEmail, live.authorPhoto, p?.id))
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassAvatar(url = live.authorPhoto, fallbackKey = live.authorEmail, size = 30.dp)
                        Spacer(Modifier.width(8.dp))
                        GlassText(live.authorName.ifBlank { "Member" }, 13.sp, FontWeight.SemiBold, Color.White, maxLines = 1)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (live.fileUrl.isNotBlank() || live.link != null) {
                    GlassCircleButton(
                        icon = Icons.Rounded.OpenInNew,
                        tint = Color.White,
                        size = 38.dp,
                        iconSize = 18.dp,
                        strong = true,
                        onClick = { openExternal() }
                    )
                }
                if (canEdit) {
                    GlassCircleButton(
                        icon = Icons.Rounded.PushPin,
                        tint = if (live.pinned) GlassColors.accentCyan else Color.White,
                        size = 38.dp,
                        iconSize = 18.dp,
                        strong = true,
                        onClick = { App.togglePin(live) }
                    )
                    GlassCircleButton(
                        icon = Icons.Rounded.Edit,
                        tint = Color.White,
                        size = 38.dp,
                        iconSize = 18.dp,
                        strong = true,
                        onClick = { App.viewing = null; App.editing = live; App.composing = true }
                    )
                    GlassCircleButton(
                        icon = Icons.Rounded.DeleteOutline,
                        tint = GlassColors.danger,
                        size = 38.dp,
                        iconSize = 18.dp,
                        strong = true,
                        onClick = {
                            App.ask("Delete this post?", "Delete", true) { App.deletePost(live) }
                        }
                    )
                }
            }

            // Bottom metadata glass bar
            GlassCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .fillMaxWidth(),
                corner = 24.dp,
                strong = true,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (live.title.isNotBlank()) {
                        GlassText(live.title, 15.5.sp, FontWeight.Bold, Color.White, maxLines = 2)
                    }
                    if (live.subject.isNotBlank() && live.subject != live.title) {
                        GlassText(live.subject, 13.sp, FontWeight.Normal, Color.White.copy(0.78f), maxLines = 3)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (liked) GlassColors.accentPink.copy(0.26f) else Color.White.copy(0.12f))
                                .clickable { App.toggleLike(live) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassIcon(
                                if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                if (liked) GlassColors.accentPink else Color.White,
                                16.dp
                            )
                            Spacer(Modifier.width(5.dp))
                            GlassText(live.likes.toString(), 12.5.sp, FontWeight.SemiBold, Color.White)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassIcon(Icons.Rounded.Visibility, Color.White.copy(0.7f), 15.dp)
                            Spacer(Modifier.width(4.dp))
                            GlassText("${live.taps} views", 12.sp, FontWeight.Medium, Color.White.copy(0.7f))
                        }
                    }
                }
            }
        }
    }
}
