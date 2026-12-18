package com.xcluice.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.state.App

private class TabItem(val label: String, val icon: ImageVector, val filled: ImageVector)

private val TABS = listOf(
    TabItem("Feed", Icons.Outlined.Home, Icons.Filled.Home),
    TabItem("Chat", Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble),
    TabItem("You", Icons.Outlined.Person, Icons.Filled.Person)
)

/** Flat full-width bar like Telegram: grey icons, the selected one turns blue and bounces. */
@Composable
fun BottomBar(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(TgBar)) {
        Row(Modifier.navigationBarsPadding().fillMaxWidth().height(58.dp)) {
            TABS.forEachIndexed { i, tab ->
                val on = App.tab == i
                val tint by animateColorAsState(if (on) TgBlue else TgTime, tween(180), label = "tint")
                val bounce = remember { Animatable(1f) }
                LaunchedEffect(on) {
                    if (on && App.tab == i) {
                        bounce.snapTo(0.78f)
                        bounce.animateTo(1f, spring(0.28f, 380f))
                    }
                }
                Column(
                    Modifier.weight(1f).height(58.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { App.tab = i }
                        .semantics { role = Role.Tab; selected = on }.padding(top = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size(26.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }) {
                        Crossfade(on, animationSpec = tween(160), label = "fill") { filled ->
                            Image(if (filled) tab.filled else tab.icon, null, Modifier.size(26.dp), colorFilter = ColorFilter.tint(tint))
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    T(tab.label, 11.5f.sp, if (on) FontWeight.SemiBold else FontWeight.Medium, tint, maxLines = 1)
                }
            }
        }
    }
}
