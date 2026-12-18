package com.xcluice.app.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.xcluice.app.data.Api
import com.xcluice.app.data.Post
import com.xcluice.app.data.Who
import com.xcluice.app.data.agoShort
import com.xcluice.app.data.hostOf
import com.xcluice.app.data.isImageUrl
import com.xcluice.app.state.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun PostViewer() {
    val p = App.viewing
    var last by remember { mutableStateOf<Post?>(null) }
    if (p != null) last = p
    BackHandler(p != null) { App.viewing = null }
    AnimatedVisibility(
        p != null,
        enter = slideInHorizontally(tween(280, easing = OutExpo)) { it } + fadeIn(tween(180)),
        exit = slideOutHorizontally(tween(220)) { it } + fadeOut(tween(160))
    ) {
        val v = last ?: return@AnimatedVisibility
        val ctx = LocalContext.current
        Column(Modifier.fillMaxSize().background(TgBg).blockTouches().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().background(TgBar).statusBarsPadding().height(54.dp)
                    .drawBehind { drawLine(TgDivider, Offset(0f, size.height), Offset(size.width, size.height), 0.75.dp.toPx()) }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(40.dp).pressable(true, 0.86f) { App.viewing = null }.clip(CircleShape), contentAlignment = Alignment.Center) { Glyph(G.BACK, 22.dp, TgText, sw = 2.2f) }
                Avatar(v.authorPhoto, v.authorEmail.ifBlank { v.authorName }, 36.dp, Modifier.pressable(true, 0.9f) { App.viewing = null; App.openProfile(Who(v.authorName, v.authorEmail, v.authorPhoto, null)) })
                Column(Modifier.weight(1f)) {
                    T(v.authorName, 16.sp, FontWeight.SemiBold, TgText, maxLines = 1)
                    T(agoShort(v.createdMs) + " ago", 12.5f.sp, color = TgBarSubtitle)
                }
                if (App.canEdit(v)) {
                    Box(Modifier.size(40.dp).pressable(true, 0.86f) { App.editing = v }.clip(CircleShape), contentAlignment = Alignment.Center) { Glyph(G.EDIT, 20.dp, TgText) }
                    Box(Modifier.size(40.dp).pressable(true, 0.86f) { App.ask("Delete this post?", "Delete", true) { App.deletePost(v) } }.clip(CircleShape), contentAlignment = Alignment.Center) { Glyph(G.TRASH, 20.dp, TgRed) }
                }
            }
            val isImg = isImageUrl(v.fileUrl)
            val isPdf = v.fileUrl.substringBefore('?').lowercase().endsWith(".pdf")
            when {
                v.hasRealFile && isVideoUrl(v.fileUrl) -> {
                    Header(v, ctx)
                    VideoPlayer(v.fileUrl, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp).clip(RoundedCornerShape(12.dp)))
                }
                v.hasRealFile && isPdf -> {
                    Header(v, ctx)
                    PdfView(v.fileUrl, Modifier.weight(1f).fillMaxWidth())
                }
                else -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
                    if (isImg) {
                        AsyncImage(v.fileUrl, null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)))
                        Spacer(Modifier.height(14.dp))
                    } else if (v.fileUrl.isNotBlank() && !v.thumbUrl.isNullOrBlank()) {
                        AsyncImage(v.thumbUrl, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(14.dp)))
                        Spacer(Modifier.height(14.dp))
                    }
                    if (v.title.isNotBlank() && v.title != v.subject) { T(v.title, 20.sp, FontWeight.SemiBold, TgText, lineHeight = 27.sp); Spacer(Modifier.height(8.dp)) }
                    if (v.subject.isNotBlank()) LinkText(v.subject, 16.sp, if (v.title.isNotBlank() && v.title != v.subject) Soft else TgText, lineHeight = 23.sp, linkColor = TgLinkIn)
                    v.linkUrl?.takeIf { it.isNotBlank() }?.let { l ->
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.pressable(true, 0.95f) { openUrl(ctx, l) }.clip(RoundedCornerShape(10.dp)).background(TgIn).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Glyph(G.LINK, 16.dp, TgLinkIn); T("Open link · " + hostOf(l), 13.5f.sp, FontWeight.Medium, TgLinkIn)
                        }
                    }
                    if (v.hasRealFile && !isImg) {
                        Spacer(Modifier.height(20.dp))
                        BtnWhite("Download", Modifier.fillMaxWidth(), g = G.DOWNLOAD) { openUrl(ctx, v.downloadLink ?: v.fileDownloadUrl) }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun Header(v: Post, ctx: android.content.Context) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        T(v.headline, 17.sp, FontWeight.SemiBold, TgText, maxLines = 2)
        v.linkUrl?.takeIf { it.isNotBlank() }?.let { l ->
            Spacer(Modifier.height(6.dp))
            Row(Modifier.pressable(true, 0.95f) { openUrl(ctx, l) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(G.LINK, 14.dp, TgLinkIn); T("Open link · " + hostOf(l), 13.sp, FontWeight.Medium, TgLinkIn)
            }
        }
    }
}

@Composable
private fun PdfView(url: String, modifier: Modifier) {
    val ctx = LocalContext.current
    var renderer by remember(url) { mutableStateOf<PdfRenderer?>(null) }
    val closed = remember(url) { AtomicBoolean(false) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        withContext(Dispatchers.IO) {
            try {
                val f = File(ctx.cacheDir, "pdf_${url.hashCode()}.pdf")
                if (!f.exists() || f.length() == 0L) { if (!Api.download(url, f)) { f.delete(); failed = true; return@withContext } }
                val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
                val r = try { PdfRenderer(pfd) } catch (e: Exception) { runCatching { pfd.close() }; throw e }
                if (closed.get()) runCatching { r.close() } else renderer = r
            } catch (e: Exception) { failed = true }
        }
    }
    DisposableEffect(url) {
        onDispose {
            closed.set(true)
            val r = renderer
            if (r != null) synchronized(r) { runCatching { r.close() } }
        }
    }
    val r = renderer
    Box(modifier) {
        when {
            failed -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                T("Couldn't show this PDF here.", 14.sp, color = TgSub)
                Spacer(Modifier.height(14.dp))
                BtnWhite("Open", Modifier.padding(horizontal = 40.dp).fillMaxWidth(), g = G.OPEN) { openUrl(ctx, url) }
            }
            r == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner(30.dp, TgBlue) }
            else -> {
                val wPx = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp - 20.dp).roundToPx() }.coerceAtMost(1400)
                val count = remember(r) { synchronized(r) { if (closed.get()) 0 else runCatching { r.pageCount }.getOrDefault(0) } }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items((0 until count).toList(), key = { it }) { i -> PdfPage(r, closed, i, wPx) }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(r: PdfRenderer, closed: AtomicBoolean, i: Int, wPx: Int) {
    val bmp by produceState<Bitmap?>(null, i) {
        value = withContext(Dispatchers.IO) {
            try {
                synchronized(r) {
                    if (closed.get()) return@synchronized null
                    val page = r.openPage(i)
                    try {
                        val h = (wPx.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                        val b = Bitmap.createBitmap(wPx, h, Bitmap.Config.ARGB_8888)
                        b.eraseColor(android.graphics.Color.WHITE)
                        page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        b
                    } finally {
                        page.close()
                    }
                }
            } catch (e: Throwable) { null }
        }
    }
    val b = bmp
    if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)))
    else Box(Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(6.dp)).background(TgIn), contentAlignment = Alignment.Center) { Spinner(24.dp, TgBlue) }
}

private fun isVideoUrl(u: String) = u.substringBefore('?').substringAfterLast('.', "").lowercase() in listOf("mp4", "webm", "mov", "mkv", "3gp", "m4v")

@Composable
private fun VideoPlayer(url: String, modifier: Modifier) {
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { c ->
                val vv = android.widget.VideoView(c)
                val mc = android.widget.MediaController(c)
                mc.setAnchorView(vv)
                vv.setMediaController(mc)
                runCatching { vv.setVideoURI(android.net.Uri.parse(url)) }
                vv.setOnPreparedListener { runCatching { it.setVolume(1f, 1f); vv.start() } }
                vv.setOnErrorListener { _, _, _ -> App.toast("Couldn't play this video"); true }
                vv.layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                vv
            },
            modifier = Modifier.fillMaxSize(), onRelease = { runCatching { it.stopPlayback() } }
        )
    }
}
