package com.xcluice.app.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** Flat page background. */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    color: Color = GlassColors.bgTop,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(modifier.fillMaxSize().background(color), content = content)
}
