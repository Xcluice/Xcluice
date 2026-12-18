package com.xcluice.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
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
private fun Field(value: String, onChange: (String) -> Unit, hint: String, password: Boolean, last: Boolean, onDone: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val borderC by animateColorAsState(if (focused) TgBlue else Color(0x22FFFFFF), tween(180), label = "fb")
    val bg by animateColorAsState(if (focused) TgIn else Color(0xFF1A1B1D), tween(180), label = "b")
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = TgText, fontSize = 16.5f.sp, fontWeight = FontWeight.Normal),
        cursorBrush = SolidColor(TgBlue),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else KeyboardType.Ascii,
            imeAction = if (last) ImeAction.Done else ImeAction.Next
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .border(if (focused) 1.5.dp else 1.dp, borderC, RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) T(hint, 16.5f.sp, FontWeight.Normal, TgHint)
                inner()
            }
        }
    )
}

@Composable
fun AuthScreen() {
    var register by remember { mutableStateOf(false) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (busy) return
        err = null
        scope.launch {
            busy = true
            val e = App.authenticate(user, pass, register, confirm)
            busy = false
            if (e != null) {
                err = e
                for (s in listOf(-1f, 1f, -0.7f, 0.7f, -0.3f, 0f)) shake.animateTo(s, tween(55))
            }
        }
    }

    Box(Modifier.fillMaxSize().background(TgBg)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.enter(0).size(84.dp).clip(CircleShape).background(TgBlue),
                contentAlignment = Alignment.Center
            ) { Glyph(G.SEND, 38.dp, Color.White, filled = true) }
            Spacer(Modifier.height(22.dp))
            Box(Modifier.enter(1)) {
                AnimatedContent(
                    targetState = register,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                    label = "title"
                ) { r ->
                    T(
                        if (r) "Create Account" else "Sign in to Xcluice",
                        24.sp, FontWeight.SemiBold, TgText, align = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.enter(2)) {
                T(
                    if (register) "Choose a username and password to get started."
                    else "Enter your username and password to continue.",
                    14.5f.sp, FontWeight.Normal, TgSub, align = TextAlign.Center, lineHeight = 20.sp
                )
            }
            Spacer(Modifier.height(28.dp))
            Column(
                Modifier.enter(3).fillMaxWidth().graphicsLayer { translationX = shake.value * 14.dp.toPx() },
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Field(user, { user = it }, "Username", false, false) { submit() }
                Field(pass, { pass = it }, "Password", true, !register) { submit() }
                AnimatedVisibility(register, enter = expandVertically(tween(260)) + fadeIn(), exit = shrinkVertically(tween(200)) + fadeOut()) {
                    Field(confirm, { confirm = it }, "Confirm password", true, true) { submit() }
                }
            }
            AnimatedVisibility(err != null) {
                T(err ?: "", 13.5f.sp, FontWeight.Medium, TgRed, Modifier.fillMaxWidth().padding(top = 10.dp, start = 2.dp))
            }
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier
                    .enter(4)
                    .fillMaxWidth()
                    .height(50.dp)
                    .pressable(!busy, 0.96f) { submit() }
                    .clip(RoundedCornerShape(10.dp))
                    .background(TgBlue),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = busy to register,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    label = "sub"
                ) { (b, r) ->
                    if (b) Spinner(24.dp, Color.White)
                    else T(if (r) "Create Account" else "Continue", 16.sp, FontWeight.SemiBold, Color.White)
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.enter(5).pressable(true, 0.94f) { register = !register; err = null }.padding(8.dp)) {
                AnimatedContent(
                    targetState = register,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                    label = "tog"
                ) { r ->
                    T(
                        if (r) "Already have an account? Sign in" else "New to Xcluice? Create account",
                        14.5f.sp, FontWeight.Medium, TgBlueText
                    )
                }
            }
            Box(Modifier.enter(6).pressable(true, 0.94f) { App.continueAsGuest() }.padding(8.dp)) {
                T("Browse without an account", 13.5f.sp, FontWeight.Normal, TgSub)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
