package com.xcluice.app.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.app.state.App
import kotlinx.coroutines.launch

@Composable
fun GlassAuthScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) } // 0 = sign in, 1 = register
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    BackHandler(enabled = mode == 1 && !busy) {
        mode = 0
        error = null
    }

    fun submit() {
        if (busy) return
        error = null
        busy = true
        scope.launch {
            val res = App.authenticate(username, password, mode == 1, confirm)
            busy = false
            if (res != null) error = res
        }
    }

    GlassBackdrop {
        Box(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            GlassCircleButton(
                icon = if (GlassTheme.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 18.dp),
                onClick = { GlassTheme.toggle(ctx) }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier
                        .size(62.dp)
                        .liquidGlass(RoundedCornerShape(20.dp), strong = true, elevation = 4.dp)
                        .background(GlassColors.blueSoft, RoundedCornerShape(20.dp))
                        .border(0.6.dp, GlassColors.accentBorder, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    GlassText("X", 29.sp, FontWeight.Bold, GlassColors.blue, serif = true)
                }
                Spacer(Modifier.height(14.dp))
                GlassKicker(if (mode == 0) "Welcome back" else "Get started")
                Spacer(Modifier.height(4.dp))
                GlassText("Xcluice", 28.sp, FontWeight.Bold, GlassColors.text, align = TextAlign.Center, serif = true)
                Spacer(Modifier.height(4.dp))
                GlassText(
                    if (mode == 0) "Sign in to access posts, stories & chat."
                    else "Create your handle in seconds.",
                    13.5.sp, FontWeight.Normal, GlassColors.textSub, align = TextAlign.Center, serif = true
                )
                Spacer(Modifier.height(24.dp))

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    corner = 26.dp,
                    strong = true,
                    elevation = 5.dp,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassSegmentBar(
                            options = listOf("Sign in", "Create account"),
                            selected = mode,
                            onSelect = { mode = it; error = null }
                        )

                        Spacer(Modifier.height(2.dp))

                        GlassInput(
                            value = username,
                            onValueChange = { username = it; error = null },
                            placeholder = "Username",
                            leading = Icons.Rounded.AlternateEmail,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next, keyboardType = KeyboardType.Ascii)
                        )

                        GlassInput(
                            value = password,
                            onValueChange = { password = it; error = null },
                            placeholder = "Password",
                            leading = Icons.Rounded.Lock,
                            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                imeAction = if (mode == 1) ImeAction.Next else ImeAction.Done,
                                keyboardType = KeyboardType.Password
                            ),
                            keyboardActions = KeyboardActions(onDone = { if (mode == 0) submit() }),
                            trailing = {
                                GlassIcon(
                                    if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    GlassColors.textMuted,
                                    18.dp,
                                    modifier = Modifier.clickable { showPass = !showPass }.padding(4.dp)
                                )
                            }
                        )

                        AnimatedVisibility(visible = mode == 1) {
                            GlassInput(
                                value = confirm,
                                onValueChange = { confirm = it; error = null },
                                placeholder = "Confirm password",
                                leading = Icons.Rounded.Lock,
                                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, keyboardType = KeyboardType.Password),
                                keyboardActions = KeyboardActions(onDone = { submit() })
                            )
                        }

                        AnimatedVisibility(visible = error != null, enter = fadeIn(), exit = fadeOut()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GlassColors.dangerSoft)
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                GlassText(error ?: "", 13.sp, FontWeight.Medium, GlassColors.danger)
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        GlassPrimaryButton(
                            text = if (mode == 0) "Sign in" else "Create account",
                            onClick = { submit() },
                            loading = busy,
                            modifier = Modifier.fillMaxWidth(),
                            height = 46.dp
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                GlassPill(
                    modifier = Modifier.height(42.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    onClick = { App.continueAsGuest() }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassIcon(Icons.Rounded.PersonOutline, GlassColors.textSub, 17.dp)
                        Spacer(Modifier.width(7.dp))
                        GlassText("Browse as guest", 13.5.sp, FontWeight.Medium, GlassColors.textSub)
                    }
                }
            }
        }
    }
}
