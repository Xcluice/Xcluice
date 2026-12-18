package com.xcluice.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xcluice.app.data.defAvatar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Exact Telegram Android "Night" theme tokens (DrKLO/Telegram night.attheme)
val TgBg = Color(0xFF181819)              // windowBackgroundWhite
val TgBgGray = Color(0xFF000000)          // windowBackgroundGray
val TgBar = Color(0xFF232326)             // actionBarDefault
val TgBarAction = Color(0xFF272727)       // actionBarActionModeDefault
val TgBarSubtitle = Color(0x73F2F2F2)     // actionBarDefaultSubtitle
val TgWallpaper = Color(0xFF0F0F10)       // chat_wallpaper
val TgDivider = Color(0xFF000000)         // divider
val TgRowRipple = Color(0x0DFFFFFF)       // listSelectorSDK21
val TgText = Color(0xFFFFFFFF)            // windowBackgroundWhiteBlackText
val TgName = Color(0xFFF1F1F1)            // chats_name
val TgNameMsg = Color(0xFFEBEBEB)         // chats_nameMessage
val TgSub = Color(0xFF828282)             // chats_message
val TgDate = Color(0xFF787878)            // chats_date
val TgGrayText = Color(0xFF868686)        // windowBackgroundWhiteGrayText3
val TgHint = Color(0x64FFFFFF)            // chat_messagePanelHint / chat_messagePanelIcons
val TgBlue = Color(0xFF229AF0)            // chat_messagePanelSend
val TgBlueText = Color(0xFF64B5EF)        // windowBackgroundWhiteBlueText / dialogTextBlue2
val TgBlueHeader = Color(0xFF6CB6F8)      // windowBackgroundWhiteBlueHeader
val TgOnline = Color(0xFF37A4F9)          // chats_onlineCircle
val TgBadge = Color(0xFF399EF3)           // chats_unreadCounter
val TgBadgeMuted = Color(0xFF454545)      // chats_unreadCounterMuted
val TgFab = Color(0xFF5EA0DB)             // chats_actionBackground
val TgCheck = Color(0xFF46ADF3)           // chats_sentCheck / chats_sentReadCheck
val TgOut = Color(0xFF366CAF)             // chat_outBubble
val TgOutSelected = Color(0xFF4B7DAF)     // chat_outBubbleSelected
val TgIn = Color(0xFF1F2123)              // chat_inBubble
val TgInSelected = Color(0xFF314A61)      // chat_inBubbleSelected
val TgSelectedRow = Color(0x2A5F9DE3)     // chat_selectedBackground
val TgTime = Color(0xFF7D7F81)            // chat_inTimeText
val TgOutTime = Color(0xFF94D3F6)         // chat_outTimeText
val TgOutCheck = Color(0xE1C9F0FF)        // chat_outSentCheck / chat_outSentCheckRead
val TgLinkIn = Color(0xFF79C4FC)          // chat_messageLinkIn
val TgLinkOut = Color(0xFFAEDFFF)         // chat_messageLinkOut
val TgReplyLineIn = Color(0xFF79C4FC)     // chat_inReplyLine
val TgReplyLineOut = Color(0xFF7ECEFF)    // chat_outReplyLine
val TgReplyNameIn = Color(0xFF79C4FC)     // chat_inReplyNameText
val TgReplyNameOut = Color(0xFF9FD9FF)    // chat_outReplyNameText
val TgServiceBg = Color(0x96373737)       // chat_serviceBackground
val TgPanel = Color(0xFF1E1E1F)           // chat_messagePanelBackground
val TgPanelShadow = Color(0x79000000)     // chat_messagePanelShadow
val TgReplyPanelName = Color(0xFF62B4F9)  // chat_replyPanelName
val TgDialog = Color(0xFF1E1E1E)          // dialogBackground
val TgDialogGray = Color(0xFF2A2A2A)      // dialogBackgroundGray
val TgGoDown = Color(0xFF212122)          // chat_goDownButton
val TgOutSeekbar = Color(0xDF7DC7FF)      // chat_outAudioSeekbar
val TgInSeekbar = Color(0xFF565656)       // chat_inAudioSeekbar
val TgRecordCancel = Color(0xFF5DA9EC)    // chat_recordVoiceCancel
val TgStory1 = Color(0xFF39DF3C)          // stories_circle1
val TgStory2 = Color(0xFF4DBBFF)          // stories_circle2
val TgRed = Color(0xFFEE686F)             // text_RedRegular

// Legacy aliases mapped onto Telegram Night tokens
val Ink = TgBg
val Panel = TgIn
val Panel2 = TgDialog
val Muted = TgSub
val Soft = Color(0xFFB8BCC2)
val Hair = Color(0x16FFFFFF)
val Glass = Color(0x18FFFFFF)
val Glass2 = Color(0xFF242528)

val OutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** Vivid colours used inside reaction bursts. */
val Confetti = listOf(
    Color(0xFFFF4D6D), Color(0xFFFFB400), Color(0xFF2EE66B), Color(0xFF0FADFF),
    Color(0xFFB36BFF), Color(0xFFFF8A3D), Color(0xFF00E5C3), Color(0xFFFF6FB5)
)

@Composable
fun T(
    text: String,
    size: TextUnit = 16.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = TgText,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign = TextAlign.Start,
    spacing: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color, fontSize = size, fontWeight = weight, textAlign = align,
            letterSpacing = spacing, lineHeight = lineHeight
        ),
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines
    )
}

/** Tap target with a springy squash. No ripple, no highlight. */
fun Modifier.pressable(enabled: Boolean = true, scaleTo: Float = 0.94f, onClick: () -> Unit): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val s by animateFloatAsState(
        if (pressed) scaleTo else 1f,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "press"
    )
    this
        .graphicsLayer { scaleX = s; scaleY = s }
        .pointerInput(enabled) {
            detectTapGestures(
                onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                onTap = { if (enabled) onClick() }
            )
        }
}

/** Staggered slide-up/fade-in when first shown. */
fun Modifier.enter(index: Int = 0, dist: Dp = 24.dp): Modifier = composed {
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { go = true }
    val a by animateFloatAsState(if (go) 1f else 0f, tween(420, (index * 45).coerceAtMost(360), OutExpo), label = "enter")
    this.graphicsLayer {
        alpha = a
        translationY = (1f - a) * dist.toPx()
    }
}

enum class G {
    BACK, SEND, MIC, SEARCH, CHATPLUS, HEART, PLAY, PAUSE, TRASH, CLOSE, PLUS, REPLY, COPY,
    FEED, CHAT, ME, EYE, OPEN, CHECK, IMAGE, REFRESH, EDIT, LINK, DOWNLOAD, PIN, SHARE, CAMERA,
    PAPERCLIP, CHEVRON_DOWN, BLOCK, LOGOUT, LOCK
}

@Composable
fun Glyph(g: G, dp: Dp = 22.dp, tint: Color = TgText, filled: Boolean = false, sw: Float = 2.0f, modifier: Modifier = Modifier) {
    Canvas(modifier.size(dp)) {
        val k = this.size.minDimension / 24f
        withTransform({ scale(k, k, Offset.Zero) }) { drawGlyph(g, tint, filled, sw) }
    }
}

private fun path(block: Path.() -> Unit): Path = Path().apply(block)

private fun DrawScope.drawGlyph(g: G, c: Color, filled: Boolean, sw: Float) {
    val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (g) {
        G.BACK -> {
            drawLine(c, Offset(19f, 12f), Offset(5f, 12f), sw, StrokeCap.Round)
            drawPath(path { moveTo(11.5f, 5.5f); lineTo(5f, 12f); lineTo(11.5f, 18.5f) }, c, style = st)
        }
        G.SEND -> drawPath(path {
            moveTo(2.5f, 3.6f)
            lineTo(21.8f, 12f)
            lineTo(2.5f, 20.4f)
            lineTo(4.6f, 13.6f)
            lineTo(14.2f, 12f)
            lineTo(4.6f, 10.4f)
            close()
        }, c, style = if (filled) Fill else Fill)
        G.MIC -> {
            drawRoundRect(c, Offset(9f, 3f), Size(6f, 11.5f), CornerRadius(3f, 3f), style = st)
            drawArc(c, 0f, 180f, false, Offset(5.2f, 4.5f), Size(13.6f, 13.6f), style = st)
            drawLine(c, Offset(12f, 18.2f), Offset(12f, 21f), sw, StrokeCap.Round)
        }
        G.SEARCH -> {
            drawCircle(c, 6.8f, Offset(10.8f, 10.8f), style = st)
            drawLine(c, Offset(19.8f, 19.8f), Offset(16f, 16f), sw, StrokeCap.Round)
        }
        G.CHATPLUS -> {
            drawPath(path { moveTo(4f, 20f); lineTo(4.8f, 15.5f); lineTo(16f, 4.3f); quadraticBezierTo(17.3f, 3f, 18.7f, 4.3f); lineTo(19.7f, 5.3f); quadraticBezierTo(21f, 6.7f, 19.7f, 8f); lineTo(8.5f, 19.2f); close() }, c, style = st)
            drawLine(c, Offset(14f, 6.5f), Offset(17.5f, 10f), sw, StrokeCap.Round)
        }
        G.HEART -> drawPath(path {
            moveTo(12f, 21f)
            cubicTo(5f, 15.5f, 2f, 12f, 2f, 8.5f)
            cubicTo(2f, 5.5f, 4.3f, 3.5f, 7f, 3.5f)
            cubicTo(9f, 3.5f, 11f, 4.6f, 12f, 6.5f)
            cubicTo(13f, 4.6f, 15f, 3.5f, 17f, 3.5f)
            cubicTo(19.7f, 3.5f, 22f, 5.5f, 22f, 8.5f)
            cubicTo(22f, 12f, 19f, 15.5f, 12f, 21f)
            close()
        }, c, style = if (filled) Fill else st)
        G.PLAY -> drawPath(path { moveTo(8.2f, 5.5f); lineTo(8.2f, 18.5f); lineTo(19.2f, 12f); close() }, c)
        G.PAUSE -> {
            drawRoundRect(c, Offset(6.2f, 5f), Size(4.2f, 14f), CornerRadius(1.5f, 1.5f))
            drawRoundRect(c, Offset(13.6f, 5f), Size(4.2f, 14f), CornerRadius(1.5f, 1.5f))
        }
        G.TRASH -> {
            drawLine(c, Offset(4f, 7f), Offset(20f, 7f), sw, StrokeCap.Round)
            drawRoundRect(c, Offset(6f, 7f), Size(12f, 13f), CornerRadius(2f, 2f), style = st)
            drawPath(path { moveTo(9f, 7f); lineTo(9f, 4.2f); lineTo(15f, 4.2f); lineTo(15f, 7f) }, c, style = st)
            drawLine(c, Offset(10f, 11f), Offset(10f, 16f), sw, StrokeCap.Round)
            drawLine(c, Offset(14f, 11f), Offset(14f, 16f), sw, StrokeCap.Round)
        }
        G.CLOSE -> {
            drawLine(c, Offset(6f, 6f), Offset(18f, 18f), sw, StrokeCap.Round)
            drawLine(c, Offset(18f, 6f), Offset(6f, 18f), sw, StrokeCap.Round)
        }
        G.PLUS -> {
            drawLine(c, Offset(12f, 5f), Offset(12f, 19f), sw, StrokeCap.Round)
            drawLine(c, Offset(5f, 12f), Offset(19f, 12f), sw, StrokeCap.Round)
        }
        G.REPLY -> {
            drawPath(path { moveTo(9.5f, 14.5f); lineTo(4.2f, 9.2f); lineTo(9.5f, 4f) }, c, style = st)
            drawPath(path { moveTo(4.2f, 9.2f); lineTo(14.2f, 9.2f); quadraticBezierTo(20f, 9.2f, 20f, 15f); lineTo(20f, 19f) }, c, style = st)
        }
        G.COPY -> {
            drawRoundRect(c, Offset(9f, 9f), Size(11f, 11f), CornerRadius(2.5f, 2.5f), style = st)
            drawPath(path { moveTo(5f, 15f); lineTo(5f, 6.5f); quadraticBezierTo(5f, 4f, 7.5f, 4f); lineTo(15f, 4f) }, c, style = st)
        }
        G.FEED -> {
            drawRoundRect(c, Offset(4f, 4f), Size(6.5f, 6.5f), CornerRadius(2f, 2f), style = st)
            drawRoundRect(c, Offset(13.5f, 4f), Size(6.5f, 6.5f), CornerRadius(2f, 2f), style = st)
            drawRoundRect(c, Offset(4f, 13.5f), Size(6.5f, 6.5f), CornerRadius(2f, 2f), style = st)
            drawRoundRect(c, Offset(13.5f, 13.5f), Size(6.5f, 6.5f), CornerRadius(2f, 2f), style = st)
        }
        G.CHAT -> {
            drawCircle(c, 8f, Offset(12f, 11f), style = st)
            drawPath(path { moveTo(7f, 17.5f); lineTo(4.5f, 21f); lineTo(10f, 19f) }, c, style = st)
        }
        G.ME -> {
            drawCircle(c, 4f, Offset(12f, 8f), style = st)
            drawArc(c, 180f, 180f, false, Offset(4f, 15f), Size(16f, 16f), style = st)
        }
        G.EYE -> {
            drawPath(path { moveTo(2f, 12f); quadraticBezierTo(12f, 3f, 22f, 12f); quadraticBezierTo(12f, 21f, 2f, 12f) }, c, style = st)
            drawCircle(c, 3f, Offset(12f, 12f), style = st)
        }
        G.OPEN -> {
            drawLine(c, Offset(7f, 17f), Offset(17f, 7f), sw, StrokeCap.Round)
            drawPath(path { moveTo(9f, 7f); lineTo(17f, 7f); lineTo(17f, 15f) }, c, style = st)
        }
        G.CHECK -> drawPath(path { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) }, c, style = st)
        G.IMAGE -> {
            drawRoundRect(c, Offset(3f, 5f), Size(18f, 14f), CornerRadius(3f, 3f), style = st)
            drawCircle(c, 1.6f, Offset(9f, 10f))
            drawPath(path { moveTo(3f, 17f); lineTo(9f, 12.5f); lineTo(14f, 16f); lineTo(17f, 13.5f); lineTo(21f, 17f) }, c, style = st)
        }
        G.LINK -> withTransform({ rotate(-45f, Offset(12f, 12f)) }) {
            drawRoundRect(c, Offset(1.5f, 8.5f), Size(11.5f, 7f), CornerRadius(3.5f, 3.5f), style = st)
            drawRoundRect(c, Offset(11f, 8.5f), Size(11.5f, 7f), CornerRadius(3.5f, 3.5f), style = st)
        }
        G.DOWNLOAD -> {
            drawLine(c, Offset(12f, 4f), Offset(12f, 15f), sw, StrokeCap.Round)
            drawPath(path { moveTo(7f, 11f); lineTo(12f, 16f); lineTo(17f, 11f) }, c, style = st)
            drawPath(path { moveTo(4f, 18f); lineTo(4f, 20f); lineTo(20f, 20f); lineTo(20f, 18f) }, c, style = st)
        }
        G.PIN -> {
            drawCircle(c, 4.5f, Offset(12f, 8f), style = if (filled) Fill else st)
            drawLine(c, Offset(12f, 12.5f), Offset(12f, 21f), sw, StrokeCap.Round)
            drawLine(c, Offset(7.5f, 13f), Offset(16.5f, 13f), sw, StrokeCap.Round)
        }
        G.SHARE -> {
            drawPath(path { moveTo(4f, 12f); lineTo(4f, 19f); lineTo(20f, 19f); lineTo(20f, 12f) }, c, style = st)
            drawLine(c, Offset(12f, 15f), Offset(12f, 3.5f), sw, StrokeCap.Round)
            drawPath(path { moveTo(8f, 7.5f); lineTo(12f, 3.5f); lineTo(16f, 7.5f) }, c, style = st)
        }
        G.CAMERA -> {
            drawRoundRect(c, Offset(3f, 7f), Size(18f, 13f), CornerRadius(3f, 3f), style = st)
            drawPath(path { moveTo(8f, 7f); lineTo(9.5f, 4f); lineTo(14.5f, 4f); lineTo(16f, 7f) }, c, style = st)
            drawCircle(c, 3.6f, Offset(12f, 13.5f), style = st)
        }
        G.EDIT -> {
            drawPath(path { moveTo(4f, 20f); lineTo(4.8f, 15.5f); lineTo(16f, 4.3f); quadraticBezierTo(17.3f, 3f, 18.7f, 4.3f); lineTo(19.7f, 5.3f); quadraticBezierTo(21f, 6.7f, 19.7f, 8f); lineTo(8.5f, 19.2f); close() }, c, style = st)
            drawLine(c, Offset(14f, 6.5f), Offset(17.5f, 10f), sw, StrokeCap.Round)
        }
        G.REFRESH -> {
            drawArc(c, -50f, 280f, false, Offset(4f, 4f), Size(16f, 16f), style = st)
            drawPath(path { moveTo(20f, 3.5f); lineTo(20f, 8.5f); lineTo(15f, 8.5f) }, c, style = st)
        }
        G.PAPERCLIP -> drawPath(path {
            moveTo(20.5f, 11.2f)
            lineTo(11.4f, 20.3f)
            cubicTo(9.2f, 22.5f, 5.6f, 22.5f, 3.4f, 20.3f)
            cubicTo(1.2f, 18.1f, 1.2f, 14.5f, 3.4f, 12.3f)
            lineTo(12.8f, 2.9f)
            cubicTo(14.3f, 1.4f, 16.7f, 1.4f, 18.2f, 2.9f)
            cubicTo(19.7f, 4.4f, 19.7f, 6.8f, 18.2f, 8.3f)
            lineTo(9.2f, 17.3f)
            cubicTo(8.4f, 18.1f, 7.1f, 18.1f, 6.3f, 17.3f)
            cubicTo(5.5f, 16.5f, 5.5f, 15.2f, 6.3f, 14.4f)
            lineTo(14.5f, 6.2f)
        }, c, style = st)
        G.CHEVRON_DOWN -> drawPath(path { moveTo(6f, 9f); lineTo(12f, 15.5f); lineTo(18f, 9f) }, c, style = st)
        G.BLOCK -> {
            drawCircle(c, 8.5f, Offset(12f, 12f), style = st)
            drawLine(c, Offset(6f, 6f), Offset(18f, 18f), sw, StrokeCap.Round)
        }
        G.LOGOUT -> {
            drawPath(path { moveTo(10f, 4f); lineTo(5.5f, 4f); quadraticBezierTo(4f, 4f, 4f, 5.5f); lineTo(4f, 18.5f); quadraticBezierTo(4f, 20f, 5.5f, 20f); lineTo(10f, 20f) }, c, style = st)
            drawLine(c, Offset(10f, 12f), Offset(20f, 12f), sw, StrokeCap.Round)
            drawPath(path { moveTo(16f, 8f); lineTo(20f, 12f); lineTo(16f, 16f) }, c, style = st)
        }
        G.LOCK -> {
            drawRoundRect(c, Offset(5f, 10.5f), Size(14f, 10f), CornerRadius(2.5f, 2.5f), style = st)
            drawPath(path { moveTo(8f, 10.5f); lineTo(8f, 7.5f); cubicTo(8f, 4.5f, 16f, 4.5f, 16f, 7.5f); lineTo(16f, 10.5f) }, c, style = st)
        }
    }
}

/** Telegram verified scalloped blue badge with white check. */
@Composable
fun Tick(dp: Dp = 15.dp) {
    Canvas(Modifier.size(dp)) {
        val k = this.size.minDimension / 24f
        val p = Path()
        val pts = 16
        for (i in 0 until pts) {
            val ang = (i.toFloat() / pts) * 2f * PI.toFloat() - PI.toFloat() / 2f
            val r = (if (i % 2 == 0) 11.4f else 9.6f) * k
            val x = 12f * k + cos(ang) * r
            val y = 12f * k + sin(ang) * r
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        drawPath(p, TgBlue)
        drawPath(
            path { moveTo(7.4f * k, 12.2f * k); lineTo(10.6f * k, 15.4f * k); lineTo(16.8f * k, 8.8f * k) },
            Color.White, style = Stroke(2.2f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/** Crisp Telegram vector sent / delivered checkmarks or sending clock. */
@Composable
fun TgCheckmarks(sending: Boolean, doubleCheck: Boolean = true, tint: Color = TgOutCheck, dp: Dp = 14.dp) {
    Canvas(Modifier.size(width = if (doubleCheck && !sending) dp * 1.25f else dp, height = dp)) {
        val h = size.height
        val sw = (h * 0.12f).coerceAtLeast(1.3f.dp.toPx())
        val st = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (sending) {
            val r = h * 0.36f
            val c = Offset(size.width / 2f, h / 2f)
            drawCircle(tint, r, c, style = Stroke(sw * 0.9f))
            drawLine(tint, c, Offset(c.x, c.y - r * 0.55f), sw * 0.9f, StrokeCap.Round)
            drawLine(tint, c, Offset(c.x + r * 0.45f, c.y + r * 0.15f), sw * 0.9f, StrokeCap.Round)
        } else {
            val p1 = Path().apply {
                moveTo(h * 0.12f, h * 0.56f)
                lineTo(h * 0.38f, h * 0.80f)
                lineTo(h * 0.86f, h * 0.24f)
            }
            drawPath(p1, tint, style = st)
            if (doubleCheck) {
                val dx = h * 0.32f
                val p2 = Path().apply {
                    moveTo(h * 0.12f + dx, h * 0.56f)
                    lineTo(h * 0.38f + dx, h * 0.80f)
                    lineTo(h * 0.86f + dx, h * 0.24f)
                }
                drawPath(p2, tint, style = st)
            }
        }
    }
}

/** Subtle Telegram Night monochrome chat wallpaper pattern on #0F0F10. */
@Composable
fun TgChatWallpaper(modifier: Modifier = Modifier) {
    Canvas(modifier.background(TgWallpaper)) {
        val cell = 64.dp.toPx()
        val cols = (size.width / cell).toInt() + 2
        val rows = (size.height / cell).toInt() + 2
        val ink = Color.White.copy(alpha = 0.032f)
        val st = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val ox = c * cell + if (r % 2 == 1) cell * 0.5f else 0f
                val oy = r * cell
                when ((r * 7 + c * 3) % 5) {
                    0 -> {
                        val p = Path().apply {
                            moveTo(ox + 10f, oy + 20f); lineTo(ox + 28f, oy + 12f); lineTo(ox + 18f, oy + 30f); lineTo(ox + 16f, oy + 22f); close()
                        }
                        drawPath(p, ink, style = st)
                    }
                    1 -> drawRoundRect(ink, Offset(ox + 12f, oy + 14f), Size(20f, 14f), CornerRadius(6f, 6f), style = st)
                    2 -> {
                        drawLine(ink, Offset(ox + 18f, oy + 12f), Offset(ox + 18f, oy + 24f), 1.2.dp.toPx(), StrokeCap.Round)
                        drawLine(ink, Offset(ox + 12f, oy + 18f), Offset(ox + 24f, oy + 18f), 1.2.dp.toPx(), StrokeCap.Round)
                    }
                    3 -> drawCircle(ink, 6.dp.toPx(), Offset(ox + 20f, oy + 20f), style = st)
                    else -> {
                        val p = Path().apply {
                            moveTo(ox + 10f, oy + 22f)
                            quadraticBezierTo(ox + 16f, oy + 14f, ox + 22f, oy + 22f)
                            quadraticBezierTo(ox + 28f, oy + 30f, ox + 34f, oy + 22f)
                        }
                        drawPath(p, ink, style = st)
                    }
                }
            }
        }
    }
}

@Composable
fun Avatar(url: String?, key: String?, dp: Dp, modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { dp.roundToPx() }
    val src = if (url.isNullOrBlank()) defAvatar(key) else url
    val model = remember(src, px) {
        coil.request.ImageRequest.Builder(ctx).data(src).size(px).memoryCacheKey("$src@$px").diskCacheKey(src)
            .crossfade(false).build()
    }
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.size(dp).clip(CircleShape).background(TgDialogGray)
    )
}

@Composable
fun Spinner(dp: Dp = 22.dp, color: Color = TgBlue) {
    val t = rememberInfiniteTransition(label = "spin")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "a")
    Canvas(Modifier.size(dp)) {
        inset(2.5f.dp.toPx()) {
            drawArc(color, a, 120f, false, style = Stroke(2.5f.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** Kept for API compatibility — renders a subtle Telegram-toned ambient dot grid. */
@Composable
fun DotField(modifier: Modifier = Modifier, spacing: Dp = 26.dp, strength: Float = 1f) {
    val t = rememberInfiniteTransition(label = "dots")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    Canvas(modifier) {
        val sp = spacing.toPx()
        val cx = size.width / 2f; val cy = size.height * 0.38f
        var y = sp / 2f
        while (y < size.height) {
            var x = sp / 2f
            while (x < size.width) {
                val dx = x - cx; val dy = y - cy
                val d = sqrt(dx * dx + dy * dy)
                val w = (sin(d / (sp * 1.6f) - phase) * 0.5f + 0.5f)
                val r = (0.8f + 1.4f * w * w) * strength
                drawCircle(TgBlue.copy(alpha = (0.03f + 0.14f * w * w) * strength), r.dp.toPx() * 0.85f, Offset(x, y))
                x += sp
            }
            y += sp
        }
    }
}

@Composable
fun Dot(dp: Dp, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(dp).clip(CircleShape).background(color))
}

/**
 * 1:1 port of Telegram's MessageDrawable.generatePath:
 * - tail = true (last message in a group): 17dp outer radius with 8dp curved bottom tail
 * - tail = false (grouped/stacked message): 17dp outer radius, 6dp inner corner on sender side, still 8dp inset
 */
class TgBubbleShape(private val out: Boolean, private val tail: Boolean = true) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        fun dp(v: Float) = v * density.density
        val w = size.width; val h = size.height
        val rad = minOf(dp(17f), h / 2f)
        val small = minOf(dp(6f), h / 2f)
        val inset = dp(8f)
        val path = Path()
        fun arc(l: Float, t: Float, r: Float, b: Float, st: Float, sw: Float) =
            path.arcTo(Rect(l, t, r, b), st, sw, false)

        if (!tail) {
            val left = if (out) 0f else inset
            val right = if (out) w - inset else w
            val tl = if (out) rad else small
            val tr = if (out) small else rad
            val br = if (out) small else rad
            val bl = if (out) rad else small
            path.moveTo(left + tl, 0f)
            path.lineTo(right - tr, 0f); arc(right - tr * 2, 0f, right, tr * 2, 270f, 90f)
            path.lineTo(right, h - br); arc(right - br * 2, h - br * 2, right, h, 0f, 90f)
            path.lineTo(left + bl, h); arc(left, h - bl * 2, left + bl * 2, h, 90f, 90f)
            path.lineTo(left, tl); arc(left, 0f, left + tl * 2, tl * 2, 180f, 90f)
            path.close()
            return Outline.Generic(path)
        }

        if (out) {
            path.moveTo(w - dp(2.6f), h)
            path.lineTo(rad, h); arc(0f, h - rad * 2, rad * 2, h, 90f, 90f)
            path.lineTo(0f, rad); arc(0f, 0f, rad * 2, rad * 2, 180f, 90f)
            path.lineTo(w - inset - rad, 0f); arc(w - inset - rad * 2, 0f, w - inset, rad * 2, 270f, 90f)
            path.lineTo(w - inset, h - small - dp(3f))
            arc(w - inset, h - small * 2 - dp(9f), w - dp(7f) + small * 2, h - dp(1f), 180f, -83f)
        } else {
            path.moveTo(dp(2.6f), h)
            path.lineTo(w - rad, h); arc(w - rad * 2, h - rad * 2, w, h, 90f, -90f)
            path.lineTo(w, rad); arc(w - rad * 2, 0f, w, rad * 2, 0f, -90f)
            path.lineTo(inset + rad, 0f); arc(inset, 0f, inset + rad * 2, rad * 2, 270f, -90f)
            path.lineTo(inset, h - small - dp(3f))
            arc(dp(7f) - small * 2, h - small * 2 - dp(9f), inset, h - dp(1f), 0f, 83f)
        }
        path.close()
        return Outline.Generic(path)
    }
}
