package com.xcluice.app.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.state.App

@Composable
fun GlassBottomNav(
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val me = App.user?.id
    val unread = if (me == null) 0 else App.chatUsers.count { u ->
        if (u.uid == me || App.isBlockedEither(u.uid)) false
        else {
            val lastRead = App.readMap[u.uid] ?: 0L
            App.messages.any { m -> m.uid == u.uid && m.toUid == me && !App.isBlockedMsg(m) && m.createdMs > lastRead }
        }
    }

    val items = listOf(
        Triple("Feed", Icons.Rounded.Home, 0),
        Triple("Chat", Icons.Rounded.ChatBubble, unread),
        Triple("Profile", Icons.Rounded.Person, 0)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .liquidGlass(shape = CircleShape, strong = true, elevation = 8.dp, borderWidth = 0.75.dp)
                .padding(5.dp)
        ) {
            val slotW = maxWidth / items.size
            val thumbOffset by animateDpAsState(
                targetValue = slotW * App.tab,
                animationSpec = spring(0.84f, 400f),
                label = "navThumb"
            )

            // Reference-style soft sky-blue active pill
            Box(
                Modifier
                    .offset(x = thumbOffset)
                    .width(slotW)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(GlassColors.blueSoft)
                    .border(0.5.dp, GlassColors.accentBorder, CircleShape)
            )

            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { idx, (label, icon, badge) ->
                    val selected = App.tab == idx
                    val tint by animateColorAsState(
                        if (selected) GlassColors.blue else GlassColors.textSub,
                        tween(180),
                        label = "nt$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .glassPress(scaleTo = 0.94f) {
                                if (App.tab == 1 && idx == 1 && App.thread != null) App.closeThread()
                                onSelectTab(idx)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box {
                                GlassIcon(icon, tint, 20.dp)
                                if (badge > 0) {
                                    Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 8.dp, y = (-4).dp)
                                            .height(15.dp)
                                            .clip(CircleShape)
                                            .background(GlassColors.coral)
                                            .padding(horizontal = 4.5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        GlassText(
                                            if (badge > 9) "9+" else badge.toString(),
                                            9.5.sp,
                                            FontWeight.SemiBold,
                                            GlassColors.onAccent
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(1.5.dp))
                            GlassText(
                                label,
                                10.5.sp,
                                if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                tint
                            )
                        }
                    }
                }
            }
        }
    }
}
