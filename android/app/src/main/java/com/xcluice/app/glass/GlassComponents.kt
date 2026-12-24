package com.xcluice.app.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.xcluice.app.data.defAvatar
import com.xcluice.app.state.App

/**
 * Core liquid frosted glass surface modifier:
 * translucent gradient fill, diagonal specular rim, upper caustic sheen, and soft ambient shadow.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    tint: Color? = null,
    elevation: Dp = 12.dp,
    borderWidth: Dp = 1.dp
): Modifier = composed {
    val fillTop = tint?.copy(alpha = if (GlassTheme.dark) 0.30f else 0.72f)
        ?: if (strong) GlassColors.surfaceStrongTop else GlassColors.surfaceTop
    val fillBottom = tint?.copy(alpha = if (GlassTheme.dark) 0.14f else 0.42f)
        ?: if (strong) GlassColors.surfaceStrongBottom else GlassColors.surfaceBottom
    val rimStart = tint?.copy(alpha = 0.65f) ?: GlassColors.rimStart
    val rimMid = GlassColors.rimMid
    val rimEnd = tint?.copy(alpha = 0.35f) ?: GlassColors.rimEnd
    val shadowColor = if (GlassTheme.dark) Color(0x66000000) else Color(0x241E3A5F)
    val caustic = GlassColors.caustic

    this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = shadowColor,
            spotColor = shadowColor
        )
        .clip(shape)
        .background(Brush.verticalGradient(listOf(fillTop, fillBottom)), shape)
        .drawWithContent {
            drawContent()
            // Subtle inner upper caustic lip gleam
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, caustic.copy(alpha = if (GlassTheme.dark) 0.28f else 0.75f), Color.Transparent)
                ),
                start = Offset(size.width * 0.12f, 1.dp.toPx()),
                end = Offset(size.width * 0.88f, 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
        .border(
            width = borderWidth,
            brush = Brush.linearGradient(listOf(rimStart, rimMid, rimEnd)),
            shape = shape
        )
}

/** Smooth spring-scale press feedback for any interactive glass surface. */
fun Modifier.glassPress(
    enabled: Boolean = true,
    scaleTo: Float = 0.96f,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sc by animateFloatAsState(
        targetValue = if (pressed && enabled) scaleTo else 1f,
        animationSpec = GlassSpring,
        label = "gPress"
    )
    this
        .graphicsLayer { scaleX = sc; scaleY = sc }
        .clickable(
            enabled = enabled,
            interactionSource = source,
            indication = null,
            onClick = onClick
        )
}

@Composable
fun GlassText(
    text: String,
    size: TextUnit = 15.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = GlassColors.text,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign = TextAlign.Start,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    BasicText(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontWeight = weight,
            textAlign = align,
            lineHeight = if (lineHeight != TextUnit.Unspecified) lineHeight else size * 1.32f
        )
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 26.dp,
    strong: Boolean = false,
    tint: Color? = null,
    elevation: Dp = 14.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .liquidGlass(shape = shape, strong = strong, tint = tint, elevation = elevation)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    tint: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = CircleShape
    val m = modifier
        .then(if (onClick != null) Modifier.glassPress(onClick = onClick) else Modifier)
        .liquidGlass(shape = shape, strong = strong, tint = tint, elevation = 6.dp, borderWidth = 0.85.dp)
        .padding(contentPadding)
    Box(modifier = m, contentAlignment = Alignment.Center, content = content)
}

@Composable
fun GlassCircleButton(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    tint: Color = GlassColors.text,
    surfaceTint: Color? = null,
    strong: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .glassPress(scaleTo = 0.90f, onClick = onClick)
            .liquidGlass(shape = CircleShape, strong = strong, tint = surfaceTint, elevation = 8.dp, borderWidth = 0.9.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Image(
            imageVector = icon,
            contentDescription = null,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun GlassIcon(
    icon: ImageVector,
    tint: Color = GlassColors.text,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Image(
        imageVector = icon,
        contentDescription = null,
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint),
        modifier = modifier.size(size)
    )
}

@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    gradient: List<Color>? = null,
    height: Dp = 52.dp
) {
    val g = gradient ?: listOf(GlassColors.accentCyan, GlassColors.orbB)
    val active = enabled && !loading
    Box(
        modifier = modifier
            .height(height)
            .glassPress(enabled = active, scaleTo = 0.96f, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .shadow(14.dp, CircleShape, ambientColor = g.first().copy(0.45f), spotColor = g.last().copy(0.45f))
            .clip(CircleShape)
            .background(Brush.horizontalGradient(g))
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color.White.copy(0.65f), Color.White.copy(0.18f), Color.White.copy(0.45f))),
                CircleShape
            )
            .drawWithContent {
                drawContent()
                drawLine(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(0.55f), Color.Transparent)),
                    start = Offset(size.width * 0.14f, 1.5.dp.toPx()),
                    end = Offset(size.width * 0.86f, 1.5.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            GlassSpinner(size = 20.dp, color = Color.White)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                if (icon != null) {
                    GlassIcon(icon, Color.White, 18.dp)
                    Spacer(Modifier.width(8.dp))
                }
                GlassText(text, 15.sp, FontWeight.SemiBold, Color.White)
            }
        }
    }
}

@Composable
fun GlassInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    trailing: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 5,
    corner: Dp = 18.dp,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    minHeight: Dp = 50.dp
) {
    val shape = RoundedCornerShape(corner)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (singleLine) Modifier.height(minHeight) else Modifier)
            .liquidGlass(shape = shape, strong = false, elevation = 4.dp, borderWidth = 0.85.dp)
            .padding(horizontal = 14.dp, vertical = if (singleLine) 0.dp else 12.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
    ) {
        if (leading != null) {
            GlassIcon(leading, GlassColors.textMuted, 19.dp, modifier = Modifier.padding(top = if (singleLine) 0.dp else 2.dp))
            Spacer(Modifier.width(10.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
            if (value.isEmpty()) {
                GlassText(placeholder, 14.5.sp, FontWeight.Normal, GlassColors.textMuted, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = maxLines,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                cursorBrush = SolidColor(GlassColors.accentCyan),
                textStyle = TextStyle(color = GlassColors.text, fontSize = 14.5.sp, fontWeight = FontWeight.Normal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun GlassAvatar(
    url: String?,
    fallbackKey: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    ringGradient: List<Color>? = null,
    ringWidth: Dp = 2.dp,
    online: Boolean = false
) {
    val ctx = LocalContext.current
    val resolved = url?.takeIf { it.isNotBlank() } ?: defAvatar(fallbackKey)
    val req = remember(resolved) {
        ImageRequest.Builder(ctx).data(resolved).crossfade(120).size(160).build()
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        val innerModifier = if (ringGradient != null) {
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(ringWidth, Brush.linearGradient(ringGradient), CircleShape)
                .padding(ringWidth + 1.5.dp)
                .clip(CircleShape)
        } else {
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(0.8.dp, GlassColors.rimStart.copy(alpha = 0.45f), CircleShape)
        }
        Box(
            innerModifier.background(if (GlassTheme.dark) Color(0xFF131D33) else Color(0xFFDCE8F6)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (online) {
            val dotSize = (size * 0.25f).coerceIn(10.dp, 14.dp)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(GlassColors.bg)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(GlassColors.mint)
            )
        }
    }
}

@Composable
fun VerifiedSeal(size: Dp = 15.dp, modifier: Modifier = Modifier) {
    GlassIcon(Icons.Rounded.Verified, GlassColors.accentCyan, size, modifier)
}

/** Pure Compose spinning glass arc indicator (avoids material3 dependency). */
@Composable
fun GlassSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    stroke: Dp = 2.5.dp,
    color: Color = GlassColors.accentCyan
) {
    val inf = rememberInfiniteTransition(label = "spin")
    val angle by inf.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "ang"
    )
    androidx.compose.foundation.Canvas(modifier.size(size)) {
        val sw = stroke.toPx()
        drawCircle(
            color = color.copy(alpha = 0.18f),
            radius = (this.size.minDimension - sw) / 2f,
            style = Stroke(sw)
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(sw / 2f, sw / 2f),
            size = Size(this.size.width - sw, this.size.height - sw),
            style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
    }
}

@Composable
fun GlassProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val anim by animateFloatAsState(clamped, tween(180, easing = LiquidEase), label = "prog")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(if (GlassTheme.dark) Color(0x26FFFFFF) else Color(0x260F172A))
    ) {
        Box(
            Modifier
                .fillMaxWidth(anim)
                .height(height)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(GlassColors.accentCyan, GlassColors.orbB, GlassColors.orbC)))
        )
    }
}

@Composable
fun GlassShimmerCard(modifier: Modifier = Modifier, height: Dp = 200.dp) {
    val inf = rememberInfiniteTransition(label = "shim")
    val x by inf.animateFloat(
        -0.6f, 1.6f,
        infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "sx"
    )
    val base = if (GlassTheme.dark) Color(0x14FFFFFF) else Color(0x66FFFFFF)
    val hi = if (GlassTheme.dark) Color(0x30FFFFFF) else Color(0xB8FFFFFF)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .liquidGlass(RoundedCornerShape(26.dp), elevation = 6.dp)
            .drawWithContent {
                val start = size.width * x
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, hi, base, Color.Transparent),
                        start = Offset(start - size.width * 0.3f, 0f),
                        end = Offset(start + size.width * 0.3f, size.height)
                    ),
                    cornerRadius = CornerRadius(26.dp.toPx())
                )
            }
    )
}

@Composable
fun GlassSegmentBar(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .liquidGlass(CircleShape, strong = false, elevation = 6.dp, borderWidth = 0.85.dp)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val active = idx == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .glassPress(scaleTo = 0.96f) { onSelect(idx) }
                    .then(
                        if (active) Modifier
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(GlassColors.accentCyan.copy(0.32f), GlassColors.orbB.copy(0.32f))))
                            .border(0.8.dp, GlassColors.rimStart.copy(0.55f), CircleShape)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                GlassText(
                    label, 13.5.sp,
                    if (active) FontWeight.SemiBold else FontWeight.Medium,
                    if (active) GlassColors.text else GlassColors.textSub,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun GlassEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(68.dp)
                .liquidGlass(CircleShape, tint = GlassColors.accentCyan.copy(0.18f), elevation = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassIcon(icon, GlassColors.accentCyan, 30.dp)
        }
        Spacer(Modifier.height(16.dp))
        GlassText(title, 18.sp, FontWeight.SemiBold, GlassColors.text, align = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        GlassText(subtitle, 13.5.sp, FontWeight.Normal, GlassColors.textSub, align = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            GlassPrimaryButton(actionLabel, onClick = onAction, height = 46.dp)
        }
    }
}

@Composable
fun GlassConfirmHost() {
    val c = App.confirm ?: return
    Box(
        Modifier
            .fillMaxSize()
            .background(GlassColors.scrim)
            .clickable(remember { MutableInteractionSource() }, null) { App.confirm = null },
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .clickable(remember { MutableInteractionSource() }, null) {},
            corner = 28.dp,
            strong = true,
            elevation = 24.dp,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column {
                GlassText(c.msg, 16.sp, FontWeight.Medium, GlassColors.text, lineHeight = 22.sp)
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPill(
                        modifier = Modifier.weight(1f).height(46.dp),
                        onClick = { App.confirm = null }
                    ) {
                        GlassText("Cancel", 14.sp, FontWeight.Medium, GlassColors.textSub)
                    }
                    GlassPrimaryButton(
                        text = c.ok,
                        onClick = {
                            App.confirm = null
                            c.onOk()
                        },
                        modifier = Modifier.weight(1f),
                        height = 46.dp,
                        gradient = if (c.danger) listOf(GlassColors.danger, Color(0xFFEF4444)) else null
                    )
                }
            }
        }
    }
}
