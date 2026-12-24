package com.xcluice.app.glass

import android.content.Context
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Calm, refined motion curves for soft frosted glass transitions. */
val LiquidEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
val GlassSpring = spring<Float>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
val BubbleSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 360f)

object GlassTheme {
    /** Soft Light (warm pearl #F4F5F8) by default; toggleable to Soft Charcoal dark. */
    var dark by mutableStateOf(false)
        private set

    private const val PREFS = "xcluice_ui"
    private const val KEY = "glass_theme_v2" // 0 = soft dark, 1 = soft light (default)

    fun init(ctx: Context) {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        dark = sp.getInt(KEY, 1) == 0
    }

    fun toggle(ctx: Context) {
        dark = !dark
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY, if (dark) 0 else 1).apply()
    }
}

/**
 * Minimal Apple-inspired Soft Rose / Blush frosted glass palette.
 * Neutral pearl/charcoal surfaces with a single muted dusty-rose accent family.
 */
object GlassColors {
    // Base neutral canvas
    val bg: Color @Composable get() = if (GlassTheme.dark) Color(0xFF111114) else Color(0xFFF4F5F8)
    val bgAlt: Color @Composable get() = if (GlassTheme.dark) Color(0xFF161519) else Color(0xFFFAF6F7)

    // Whisper-soft static ambient tint washes
    val washRose: Color @Composable get() = if (GlassTheme.dark) Color(0x1AE294AA) else Color(0x24EBBFCC)
    val washWarm: Color @Composable get() = if (GlassTheme.dark) Color(0x12C7A4AE) else Color(0x20F2E1E6)
    val washMist: Color @Composable get() = if (GlassTheme.dark) Color(0x0E9DA3B0) else Color(0x1AE2E6EF)

    // Frosted glass surfaces (translucent, calm, flat)
    val surfaceTop: Color @Composable get() = if (GlassTheme.dark) Color(0x1BFFFFFF) else Color(0xCFFFFFFF)
    val surfaceBottom: Color @Composable get() = if (GlassTheme.dark) Color(0x11FFFFFF) else Color(0xA6FFFFFF)
    val surfaceStrongTop: Color @Composable get() = if (GlassTheme.dark) Color(0xE81C1B20) else Color(0xE8FFFFFF)
    val surfaceStrongBottom: Color @Composable get() = if (GlassTheme.dark) Color(0xE018171C) else Color(0xD9FBF9FA)
    val surfaceSubtle: Color @Composable get() = if (GlassTheme.dark) Color(0x14FFFFFF) else Color(0x121C191B)
    val scrim: Color @Composable get() = if (GlassTheme.dark) Color(0x8A000000) else Color(0x4D1A1618)

    // Hairline 0.5dp borders & whisper specular edge
    val hairline: Color @Composable get() = if (GlassTheme.dark) Color(0x1EFFFFFF) else Color(0x181F1A1D)
    val hairlineStrong: Color @Composable get() = if (GlassTheme.dark) Color(0x2CFFFFFF) else Color(0x241F1A1D)
    val topGleam: Color @Composable get() = if (GlassTheme.dark) Color(0x22FFFFFF) else Color(0x99FFFFFF)

    // Single soft accent family: Dusty Rose / Blush
    val accent: Color @Composable get() = if (GlassTheme.dark) Color(0xFFE096AB) else Color(0xFFC46882)
    val accentSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x26E096AB) else Color(0x1CC46882)
    val accentBorder: Color @Composable get() = if (GlassTheme.dark) Color(0x40E096AB) else Color(0x38C46882)
    val blush: Color @Composable get() = if (GlassTheme.dark) Color(0xFF4A2F39) else Color(0xFFF0D6DE)
    val onAccent: Color @Composable get() = if (GlassTheme.dark) Color(0xFF1A1114) else Color(0xFFFFFFFF)

    // Subtle semantic accents
    val sage: Color @Composable get() = if (GlassTheme.dark) Color(0xFF7BC29F) else Color(0xFF569E7C)
    val danger: Color @Composable get() = if (GlassTheme.dark) Color(0xFFE38290) else Color(0xFFC25264)
    val dangerSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x24E38290) else Color(0x18C25264)

    // Typography inks
    val text: Color @Composable get() = if (GlassTheme.dark) Color(0xFFF3F0F2) else Color(0xFF1B181A)
    val textSub: Color @Composable get() = if (GlassTheme.dark) Color(0xFFB3ABB0) else Color(0xFF5E575C)
    val textMuted: Color @Composable get() = if (GlassTheme.dark) Color(0xFF81797E) else Color(0xFF8D858A)

    // Flat muted chat bubbles
    val bubbleOut: Color @Composable get() = if (GlassTheme.dark) Color(0xFF3E2931) else Color(0xFFF2DDE3)
    val bubbleOutBorder: Color @Composable get() = if (GlassTheme.dark) Color(0x38E096AB) else Color(0x2EC46882)
    val bubbleOutText: Color @Composable get() = if (GlassTheme.dark) Color(0xFFF7EEF1) else Color(0xFF23171B)
    val bubbleIn: Color @Composable get() = if (GlassTheme.dark) Color(0x1CFFFFFF) else Color(0xDBFFFFFF)
    val bubbleInText: Color @Composable get() = if (GlassTheme.dark) Color(0xFFF3F0F2) else Color(0xFF1B181A)

    // Media viewer chrome (always dark translucent over media)
    val mediaBg: Color get() = Color(0xFF0D0D10)
    val mediaChrome: Color get() = Color(0xA619181C)
    val mediaBorder: Color get() = Color(0x2EFFFFFF)
    val mediaText: Color get() = Color(0xFFF6F4F5)

    // Soft placeholder surface behind images
    val imgPlaceholder: Color @Composable get() = if (GlassTheme.dark) Color(0xFF1C1B20) else Color(0xFFEAE7EA)
}
