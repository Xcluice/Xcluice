package com.xcluice.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.state.App

fun openUrl(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private val URL_RE = Regex("(https?://[^\\s<>\"']+|www\\.[^\\s<>\"']+)", RegexOption.IGNORE_CASE)

fun firstUrl(text: String): String? {
    val m = URL_RE.find(text) ?: return null
    val t = m.value.trimEnd('.', ',', '!', '?', ';', ':', ')', ']')
    return if (t.startsWith("www.", true)) "https://$t" else t
}

fun linkified(text: String, link: Color): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (m in URL_RE.findAll(text)) {
        append(text.substring(last, m.range.first))
        val raw = m.value
        val trimmed = raw.trimEnd('.', ',', '!', '?', ';', ':', ')', ']')
        val trail = raw.substring(trimmed.length)
        val full = if (trimmed.startsWith("www.", true)) "https://$trimmed" else trimmed
        pushStringAnnotation("URL", full)
        withStyle(SpanStyle(color = link, textDecoration = TextDecoration.Underline)) { append(trimmed) }
        pop()
        append(trail)
        last = m.range.last + 1
    }
    append(text.substring(last))
}

@Composable
fun LinkText(text: String, size: TextUnit, color: Color, modifier: Modifier = Modifier, lineHeight: TextUnit = TextUnit.Unspecified, linkColor: Color = TgLinkIn) {
    val ctx = LocalContext.current
    val a = remember(text, linkColor) { linkified(text, linkColor) }
    ClickableText(
        a, modifier = modifier, style = TextStyle(color = color, fontSize = size, lineHeight = lineHeight),
        onClick = { off -> a.getStringAnnotations("URL", off, off).firstOrNull()?.let { openUrl(ctx, it.item) } }
    )
}

/** Telegram outlined input field with TgBlue focus ring. */
@Composable
fun InputBox(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    singleLine: Boolean = true, minHeight: Dp = 50.dp, password: Boolean = false, maxLen: Int = Int.MAX_VALUE,
    keyboard: KeyboardType = KeyboardType.Text
) {
    var focused by remember { mutableStateOf(false) }
    val borderC by animateColorAsState(if (focused) TgBlue else Color(0x22FFFFFF), tween(180), label = "ibBrd")
    val bg by animateColorAsState(if (focused) TgIn else Color(0xFF1A1B1D), tween(180), label = "ibBg")
    BasicTextField(
        value = value, onValueChange = { if (it.length <= maxLen) onChange(it) }, singleLine = singleLine,
        textStyle = TextStyle(color = TgText, fontSize = 16.sp), cursorBrush = SolidColor(TgBlue),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard),
        modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = minHeight)
                    .clip(RoundedCornerShape(10.dp)).background(bg)
                    .border(if (focused) 1.5.dp else 1.dp, borderC, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
            ) {
                if (value.isEmpty()) T(hint, 16.sp, color = TgHint)
                inner()
            }
        }
    )
}

@Composable
fun Pill(label: String?, g: G?, onClick: (() -> Unit)?, modifier: Modifier = Modifier, on: Boolean = false, tint: Color = Soft) {
    val bg by animateColorAsState(if (on) TgBlue else TgDialogGray, tween(180), label = "pill")
    val fg by animateColorAsState(if (on) Color.White else tint, tween(180), label = "pillFg")
    val base = modifier.height(32.dp).clip(CircleShape).background(bg)
    Row(
        (if (onClick != null) base.pressable(true, 0.92f, onClick) else base).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (g != null) Glyph(g, 15.dp, fg, filled = on && g == G.HEART, sw = 2.0f)
        if (label != null) T(label, 12.5f.sp, FontWeight.SemiBold, fg, maxLines = 1)
    }
}

/** Telegram primary blue CTA button (10dp rounded rect). */
@Composable
fun BtnWhite(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, g: G? = null, onClick: () -> Unit) {
    val bg by animateColorAsState(if (enabled) TgBlue else TgBadgeMuted, tween(180), label = "bwBg")
    val fg by animateColorAsState(if (enabled) Color.White else TgSub, tween(180), label = "bwFg")
    Box(
        modifier.height(48.dp).pressable(enabled, 0.96f, onClick).clip(RoundedCornerShape(10.dp)).background(bg),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (g != null) Glyph(g, 18.dp, fg)
            T(label, 15.sp, FontWeight.SemiBold, fg)
        }
    }
}

/** Telegram secondary tinted button. */
@Composable
fun BtnGhost(label: String, modifier: Modifier = Modifier, g: G? = null, onClick: () -> Unit) {
    Box(
        modifier.height(48.dp).pressable(true, 0.96f, onClick)
            .clip(RoundedCornerShape(10.dp)).background(TgDialogGray),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (g != null) Glyph(g, 18.dp, TgBlueText)
            T(label, 15.sp, FontWeight.SemiBold, TgBlueText)
        }
    }
}

/** Exact Telegram Android AlertDialog (dialogBackground #1E1E1E, 12dp radius, text action buttons). */
@Composable
fun ConfirmHost() {
    val c = App.confirm
    var last by remember { mutableStateOf<com.xcluice.app.state.Confirm?>(null) }
    if (c != null) last = c
    AnimatedVisibility(c != null, enter = fadeIn(tween(150)), exit = fadeOut(tween(130))) {
        val l = last
        if (l != null) {
            val p = remember(l) { Animatable(0f) }
            LaunchedEffect(l) { p.animateTo(1f, spring(0.75f, Spring.StiffnessMedium)) }
            Box(
                Modifier.fillMaxSize().background(Color(0x99000000)).pointerInput(Unit) { detectTapGestures { App.confirm = null } },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier.padding(28.dp).widthIn(max = 336.dp)
                        .graphicsLayer { scaleX = 0.92f + 0.08f * p.value; scaleY = scaleX; alpha = p.value.coerceIn(0f, 1f) }
                        .clip(RoundedCornerShape(12.dp)).background(TgDialog)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 12.dp)
                ) {
                    T(l.ok, 19.sp, FontWeight.SemiBold, TgText)
                    Spacer(Modifier.height(10.dp))
                    T(l.msg, 15.sp, color = Soft, lineHeight = 22.sp)
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.pressable(true, 0.92f) { App.confirm = null }
                                .clip(RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 10.dp)
                        ) { T("Cancel", 14.5f.sp, FontWeight.SemiBold, TgBlueText) }
                        Box(
                            Modifier.pressable(true, 0.92f) { App.confirm = null; l.onOk() }
                                .clip(RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 10.dp)
                        ) { T(l.ok, 14.5f.sp, FontWeight.SemiBold, if (l.danger) TgRed else TgBlueText) }
                    }
                }
            }
        }
    }
}

@Composable
fun UploadBanner() {
    val label = App.upLabel
    var last by remember { mutableStateOf("") }
    if (label != null) last = label
    AnimatedVisibility(
        label != null,
        enter = slideInVertically(tween(260, easing = OutExpo)) { -it } + fadeIn(),
        exit = slideOutVertically(tween(200)) { -it } + fadeOut()
    ) {
        val f by animateFloatAsState(App.upFrac, tween(200), label = "up")
        Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TgBar)
                    .border(0.5.dp, Hair, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(label ?: last, 14.sp, FontWeight.SemiBold, TgText, modifier = Modifier.weight(1f))
                    T("${(f * 100).toInt()}%", 13.sp, FontWeight.Bold, TgBlueText)
                }
                Spacer(Modifier.height(7.dp))
                Box(Modifier.fillMaxWidth().height(3.5f.dp).clip(CircleShape).background(TgDialogGray)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(CircleShape).background(TgBlue))
                }
            }
        }
    }
}

/** Full-screen overlays must swallow touches so they never reach the screen underneath. */
fun Modifier.blockTouches(): Modifier = this.pointerInput(Unit) { detectTapGestures { } }
