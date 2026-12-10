package com.xcluice.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.xcluice.app.state.App
import kotlin.math.abs
import kotlin.math.roundToInt

private val TABS = listOf(G.FEED to "Feed", G.CHAT to "Chat", G.ME to "You")

/** Bottom bar with a bubble that glides between tabs; press and slide your finger to drag it. */
@Composable
fun BottomBar(modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    // Finger position in tab units (0 = first tab) while touching, otherwise null.
    var finger by remember { mutableStateOf<Float?>(null) }
    val target = finger ?: App.tab.toFloat()
    val pos by animateFloatAsState(target, spring(0.72f, if (finger != null) 900f else 380f), label = "pos")
    val moving = abs(target - pos) > 0.06f
    val lift by animateFloatAsState(if (finger != null || moving) 1f else 0f, spring(0.6f, 500f), label = "lift")
    // The bubble stretches sideways the faster it has to travel.
    val stretch = abs(target - pos).coerceAtMost(1f)

    Column(modifier.fillMaxWidth().background(Color(0xFF151516))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hair))
        BoxWithConstraints(
            Modifier.navigationBarsPadding().fillMaxWidth().height(66.dp).pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val slot = size.width / TABS.size.toFloat()
                    fun at(x: Float) = (x / slot - 0.5f).coerceIn(0f, TABS.size - 1f)
                    var over = at(down.position.x).roundToInt()
                    finger = at(down.position.x)
                    down.consume()
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) break
                            if (!change.pressed) {
                                change.consume()
                                App.tab = at(change.position.x).roundToInt()
                                break
                            }
                            change.consume()
                            finger = at(change.position.x)
                            val now = at(change.position.x).roundToInt()
                            if (now != over) {
                                over = now
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    } finally {
                        finger = null
                    }
                }
            }
        ) {
            val slotW = maxWidth / TABS.size
            val w = lerp(64.dp, 86.dp, lift) + 26.dp * stretch
            val h = lerp(34.dp, 62.dp, lift) - 8.dp * stretch
            val centerY = lerp(22.dp, 33.dp, lift)
            Box(
                Modifier
                    .offset(x = slotW * (pos + 0.5f) - w / 2, y = centerY - h / 2)
                    .size(w, h)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = (0.09f + 0.05f * lift).coerceIn(0f, 1f)))
            )
            Row(Modifier.fillMaxWidth().fillMaxHeight()) {
                TABS.forEachIndexed { i, (glyph, label) ->
                    val on = pos.roundToInt() == i
                    val tint by animateColorAsState(if (on) Color.White else Muted, tween(160), label = "tint")
                    val pop by animateFloatAsState(if (on && finger != null) 1.14f else 1f, spring(0.45f, 600f), label = "pop")
                    Column(
                        Modifier.weight(1f).fillMaxHeight().padding(top = 10.dp).semantics(mergeDescendants = true) {
                            role = Role.Tab
                            selected = App.tab == i
                            onClick { App.tab = i; true }
                        },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { Glyph(glyph, 24.dp * pop, tint) }
                        Spacer(Modifier.height(7.dp))
                        T(label, 12.sp, FontWeight.SemiBold, tint, maxLines = 1)
                    }
                }
            }
        }
    }
}
