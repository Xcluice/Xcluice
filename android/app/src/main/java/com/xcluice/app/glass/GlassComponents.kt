package com.xcluice.app.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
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
 * Milky frosted cream glass surface matching the reference cards:
 * warm translucent fill, crisp subtle border, soft top gleam, gentle shadow.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    tint: Color? = null,
    elevation: Dp = 3.dp,
    borderWidth: Dp = 0.75.dp
): Modifier = composed {
    val fillTop = tint ?: if (strong) GlassColors.surfaceStrongTop else GlassColors.surfaceTop
    val fillBottom = tint?.copy(alpha = (tint.alpha * 0.90f).coerceIn(0f, 1f))
        ?: if (strong) GlassColors.surfaceStrongBottom else GlassColors.surfaceBottom
    val borderColor = if (GlassTheme.dark) {
        if (strong) GlassColors.hairlineStrong else GlassColors.hairline
    } else {
        if (strong) Color(0xCCFFFFFF) else Color(0x99FFFFFF)
    }
    val outerHair = if (GlassTheme.dark) Color.Transparent else GlassColors.hairline
    val shadowColor = if (GlassTheme.dark) Color(0x36000000) else Color(0x0E2B241C)
    val gleam = GlassColors.topGleam

    this
        .shadow(elevation = elevation, shape = shape, ambientColor = shadowColor, spotColor = shadowColor)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(fillTop, fillBottom)), shape)
        .drawWithContent {
            drawContent()
            drawLine(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, gleam, Color.Transparent)),
                start = Offset(size.width * 0.08f, 0.75.dp.toPx()),
                end = Offset(size.width * 0.92f, 0.75.dp.toPx()),
                strokeWidth = 0.7.dp.toPx()
            )
        }
        .border(width = borderWidth, color = borderColor, shape = shape)
        .then(if (!GlassTheme.dark) Modifier.border(0.5.dp, outerHair, shape) else Modifier)
}

fun Modifier.glassPress(
    enabled: Boolean = true,
    scaleTo: Float = 0.97f,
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
        .clickable(enabled = enabled, interactionSource = source, indication = null, onClick = onClick)
}

@Composable
fun GlassText(
    text: String,
    size: TextUnit = 14.5.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = GlassColors.text,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign = TextAlign.Start,
    lineHeight: TextUnit = TextUnit.Unspecified,
    serif: Boolean = false,
    letterSpacing: TextUnit = TextUnit.Unspecified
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
            fontFamily = if (serif) FontFamily.Serif else FontFamily.SansSerif,
            textAlign = align,
            letterSpacing = letterSpacing,
            lineHeight = if (lineHeight != TextUnit.Unspecified) lineHeight else size * 1.32f
        )
    )
}

/** Uppercase tracked kicker label (e.g. "COMMUNITY FEED"). */
@Composable
fun GlassKicker(text: String, modifier: Modifier = Modifier) {
    GlassText(
        text = text.uppercase(),
        size = 10.5.sp,
        weight = FontWeight.Medium,
        color = GlassColors.textMuted,
        letterSpacing = 1.6.sp,
        maxLines = 1,
        modifier = modifier
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp,
    strong: Boolean = false,
    tint: Color? = null,
    elevation: Dp = 3.dp,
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
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = CircleShape
    val m = modifier
        .then(if (onClick != null) Modifier.glassPress(onClick = onClick) else Modifier)
        .liquidGlass(shape = shape, strong = strong, tint = tint ?: GlassColors.pillNeutral, elevation = 1.dp, borderWidth = 0.6.dp)
        .then(if (borderColor != null) Modifier.border(0.6.dp, borderColor, shape) else Modifier)
        .padding(contentPadding)
    Box(modifier = m, contentAlignment = Alignment.Center, content = content)
}

/** Soft pastel status badge (like "6 due" / "5 due" in the reference). */
@Composable
fun GlassToneBadge(
    label: String,
    tone: GlassTone,
    modifier: Modifier = Modifier
) {
    val tc = GlassColors.tone(tone)
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(tc.soft)
            .border(0.5.dp, tc.border, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassText(label, 11.sp, FontWeight.SemiBold, tc.ink, maxLines = 1)
    }
}

/** Solid colored rounded pill button (like "▶ Study (6)" in Blue / Green / Coral). */
@Composable
fun GlassToneButton(
    text: String,
    tone: GlassTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    height: Dp = 38.dp
) {
    val tc = GlassColors.tone(tone)
    Box(
        modifier = modifier
            .height(height)
            .glassPress(scaleTo = 0.96f, onClick = onClick)
            .shadow(3.dp, CircleShape, ambientColor = tc.solid.copy(0.24f), spotColor = tc.solid.copy(0.24f))
            .clip(CircleShape)
            .background(tc.solid)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                GlassIcon(icon, Color.White, 15.dp)
                Spacer(Modifier.width(5.dp))
            }
            GlassText(text, 12.5.sp, FontWeight.SemiBold, Color.White, maxLines = 1)
        }
    }
}

@Composable
fun GlassCircleButton(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 18.dp,
    tint: Color = GlassColors.textSub,
    surfaceTint: Color? = null,
    strong: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .glassPress(scaleTo = 0.92f, onClick = onClick)
            .liquidGlass(shape = CircleShape, strong = strong, tint = surfaceTint, elevation = 2.dp, borderWidth = 0.6.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            imageVector = icon,
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun MediaCircleButton(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 18.dp,
    tint: Color = GlassColors.mediaText,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .glassPress(scaleTo = 0.92f, onClick = onClick)
            .clip(CircleShape)
            .background(GlassColors.mediaChrome)
            .border(0.5.dp, GlassColors.mediaBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            imageVector = icon,
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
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
    Image(
        imageVector = icon,
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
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
    containerColor: Color? = null,
    contentColor: Color? = null,
    height: Dp = 46.dp
) {
    val bg = containerColor ?: GlassColors.accent
    val fg = contentColor ?: GlassColors.onAccent
    val active = enabled && !loading
    Box(
        modifier = modifier
            .height(height)
            .glassPress(enabled = active, scaleTo = 0.97f, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .shadow(3.dp, CircleShape, ambientColor = bg.copy(0.22f), spotColor = bg.copy(0.22f))
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            GlassSpinner(size = 18.dp, stroke = 2.dp, color = fg)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                if (icon != null) {
                    GlassIcon(icon, fg, 16.dp)
                    Spacer(Modifier.width(7.dp))
                }
                GlassText(text, 14.sp, FontWeight.SemiBold, fg)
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
    minHeight: Dp = 46.dp
) {
    val shape = RoundedCornerShape(corner)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (singleLine) Modifier.height(minHeight) else Modifier)
            .liquidGlass(shape = shape, strong = false, elevation = 1.dp, borderWidth = 0.6.dp)
            .padding(horizontal = 14.dp, vertical = if (singleLine) 0.dp else 11.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
    ) {
        if (leading != null) {
            GlassIcon(leading, GlassColors.textMuted, 17.dp, modifier = Modifier.padding(top = if (singleLine) 0.dp else 2.dp))
            Spacer(Modifier.width(10.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
            if (value.isEmpty()) {
                GlassText(placeholder, 14.sp, FontWeight.Normal, GlassColors.textMuted, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = maxLines,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                cursorBrush = SolidColor(GlassColors.accent),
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
    ringColor: Color? = null,
    ringWidth: Dp = 1.8.dp,
    online: Boolean = false
) {
    val ctx = LocalContext.current
    val resolved = url?.takeIf { it.isNotBlank() } ?: defAvatar(fallbackKey)
    val req = remember(resolved) {
        ImageRequest.Builder(ctx).data(resolved).crossfade(120).size(160).build()
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        val innerModifier = if (ringColor != null) {
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(ringWidth, ringColor, CircleShape)
                .padding(ringWidth + 2.dp)
                .clip(CircleShape)
        } else {
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(0.6.dp, GlassColors.hairlineStrong, CircleShape)
        }
        Box(
            innerModifier.background(GlassColors.imgPlaceholder),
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
            val dotSize = (size * 0.24f).coerceIn(10.dp, 13.dp)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(GlassColors.bgTop)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(GlassColors.green)
            )
        }
    }
}

@Composable
fun VerifiedSeal(size: Dp = 14.dp, modifier: Modifier = Modifier) {
    GlassIcon(Icons.Rounded.Verified, GlassColors.blue, size, modifier)
}

@Composable
fun GlassSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    stroke: Dp = 2.dp,
    color: Color = GlassColors.blue
) {
    val inf = rememberInfiniteTransition(label = "spin")
    val angle by inf.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Restart),
        label = "ang"
    )
    Canvas(modifier.size(size)) {
        val sw = stroke.toPx()
        drawCircle(
            color = color.copy(alpha = 0.16f),
            radius = (this.size.minDimension - sw) / 2f,
            style = Stroke(sw)
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = Offset(sw / 2f, sw / 2f),
            size = Size(this.size.width - sw, this.size.height - sw),
            style = Stroke(sw, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun GlassProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val anim by animateFloatAsState(clamped, tween(180, easing = LiquidEase), label = "prog")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(GlassColors.blueSoft)
    ) {
        Box(
            Modifier
                .fillMaxWidth(anim)
                .height(height)
                .clip(CircleShape)
                .background(GlassColors.blue)
        )
    }
}

@Composable
fun GlassShimmerCard(modifier: Modifier = Modifier, height: Dp = 180.dp) {
    val inf = rememberInfiniteTransition(label = "shim")
    val x by inf.animateFloat(
        -0.5f, 1.5f,
        infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "sx"
    )
    val hi = if (GlassTheme.dark) Color(0x14FFFFFF) else Color(0x99FFFFFF)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .liquidGlass(RoundedCornerShape(24.dp), elevation = 2.dp)
            .drawWithContent {
                val start = size.width * x
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, hi, Color.Transparent),
                        start = Offset(start - size.width * 0.25f, 0f),
                        end = Offset(start + size.width * 0.25f, size.height)
                    ),
                    cornerRadius = CornerRadius(24.dp.toPx())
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
            .height(42.dp)
            .clip(CircleShape)
            .background(GlassColors.surfaceSubtle)
            .border(0.6.dp, GlassColors.hairline, CircleShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val active = idx == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .glassPress(scaleTo = 0.97f) { onSelect(idx) }
                    .then(
                        if (active) Modifier
                            .shadow(1.5.dp, CircleShape, ambientColor = Color(0x12000000), spotColor = Color(0x12000000))
                            .clip(CircleShape)
                            .background(GlassColors.blueSoft)
                            .border(0.5.dp, GlassColors.accentBorder, CircleShape)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                GlassText(
                    label, 13.sp,
                    if (active) FontWeight.SemiBold else FontWeight.Medium,
                    if (active) GlassColors.blueInk else GlassColors.textSub,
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
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(GlassColors.blueSoft)
                .border(0.5.dp, GlassColors.accentBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            GlassIcon(icon, GlassColors.blue, 26.dp)
        }
        Spacer(Modifier.height(14.dp))
        GlassText(title, 18.sp, FontWeight.SemiBold, GlassColors.text, align = TextAlign.Center, serif = true)
        Spacer(Modifier.height(5.dp))
        GlassText(subtitle, 13.5.sp, FontWeight.Normal, GlassColors.textSub, align = TextAlign.Center, serif = true)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            GlassPrimaryButton(actionLabel, onClick = onAction, height = 42.dp)
        }
    }
}

@Composable
fun GlassConfirmHost() {
    val c = App.confirm ?: return
    androidx.activity.compose.BackHandler(enabled = true) { App.confirm = null }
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
            corner = 26.dp,
            strong = true,
            elevation = 14.dp,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column {
                GlassText(c.msg, 16.sp, FontWeight.Medium, GlassColors.text, lineHeight = 22.sp, serif = true)
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPill(
                        modifier = Modifier.weight(1f).height(44.dp),
                        onClick = { App.confirm = null }
                    ) {
                        GlassText("Cancel", 13.5.sp, FontWeight.Medium, GlassColors.textSub)
                    }
                    GlassPrimaryButton(
                        text = c.ok,
                        onClick = {
                            App.confirm = null
                            c.onOk()
                        },
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        containerColor = if (c.danger) GlassColors.danger else GlassColors.blue,
                        contentColor = Color.White
                    )
                }
            }
        }
    }
}
