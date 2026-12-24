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

/** Easing curves tuned for liquid glass motion. */
val LiquidEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
val GlassSpring = spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
val BubbleSpring = spring<Float>(dampingRatio = 0.68f, stiffness = 360f)

object GlassTheme {
    var dark by mutableStateOf(true)
        private set

    private const val PREFS = "xcluice_ui"
    private const val KEY = "glass_mode" // 0 = obsidian dark, 1 = arctic light

    fun init(ctx: Context) {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        dark = sp.getInt(KEY, 0) == 0
    }

    fun toggle(ctx: Context) {
        dark = !dark
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY, if (dark) 0 else 1).apply()
    }
}

/** Reactive palette tokens for Obsidian (dark) and Arctic (light) Liquid Frosted Glass. */
object GlassColors {
    val bg: Color @Composable get() = if (GlassTheme.dark) Color(0xFF050814) else Color(0xFFEAF2FA)
    val bgDeep: Color @Composable get() = if (GlassTheme.dark) Color(0xFF03050C) else Color(0xFFDFEAF7)

    // Mesh aurora orbs
    val orbA: Color @Composable get() = if (GlassTheme.dark) Color(0xFF22D3EE) else Color(0xFF38BDF8) // glacier cyan
    val orbB: Color @Composable get() = if (GlassTheme.dark) Color(0xFF6366F1) else Color(0xFF818CF8) // iris indigo
    val orbC: Color @Composable get() = if (GlassTheme.dark) Color(0xFFC084FC) else Color(0xFFE879F9) // soft orchid
    val orbD: Color @Composable get() = if (GlassTheme.dark) Color(0xFF14B8A6) else Color(0xFF2DD4BF) // sea teal

    // Frosted glass fills
    val surfaceTop: Color @Composable get() = if (GlassTheme.dark) Color(0x28FFFFFF) else Color(0xB8FFFFFF)
    val surfaceBottom: Color @Composable get() = if (GlassTheme.dark) Color(0x10FFFFFF) else Color(0x70FFFFFF)
    val surfaceStrongTop: Color @Composable get() = if (GlassTheme.dark) Color(0x36111A30) else Color(0xDCFFFFFF)
    val surfaceStrongBottom: Color @Composable get() = if (GlassTheme.dark) Color(0x260A1020) else Color(0xB8F5FAFF)
    val scrim: Color @Composable get() = if (GlassTheme.dark) Color(0x9E02050D) else Color(0x660B172A)

    // Specular rim & caustic sheen
    val rimStart: Color @Composable get() = if (GlassTheme.dark) Color(0x60FFFFFF) else Color(0xE6FFFFFF)
    val rimMid: Color @Composable get() = if (GlassTheme.dark) Color(0x14FFFFFF) else Color(0x4DFFFFFF)
    val rimEnd: Color @Composable get() = if (GlassTheme.dark) Color(0x3822D3EE) else Color(0x6638BDF8)
    val hairline: Color @Composable get() = if (GlassTheme.dark) Color(0x1FFFFFFF) else Color(0x330F172A)
    val caustic: Color @Composable get() = if (GlassTheme.dark) Color(0x4DFFFFFF) else Color(0xCCFFFFFF)

    // Accents
    val accent: Color @Composable get() = if (GlassTheme.dark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val accentCyan: Color @Composable get() = if (GlassTheme.dark) Color(0xFF22D3EE) else Color(0xFF0891B2)
    val accentViolet: Color @Composable get() = if (GlassTheme.dark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    val accentPink: Color @Composable get() = if (GlassTheme.dark) Color(0xFFF472B6) else Color(0xFFDB2777)
    val mint: Color @Composable get() = if (GlassTheme.dark) Color(0xFF34D399) else Color(0xFF059669)
    val amber: Color @Composable get() = if (GlassTheme.dark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val danger: Color @Composable get() = if (GlassTheme.dark) Color(0xFFFB7185) else Color(0xFFE11D48)

    // Text
    val text: Color @Composable get() = if (GlassTheme.dark) Color(0xFFF4F8FF) else Color(0xFF0B1426)
    val textSub: Color @Composable get() = if (GlassTheme.dark) Color(0xFFB3C3DB) else Color(0xFF42546E)
    val textMuted: Color @Composable get() = if (GlassTheme.dark) Color(0xFF7B90B0) else Color(0xFF6B7E99)

    // Chat bubbles
    val bubbleOutTop: Color @Composable get() = if (GlassTheme.dark) Color(0x7022D3EE) else Color(0xCC0284C7)
    val bubbleOutBottom: Color @Composable get() = if (GlassTheme.dark) Color(0x666366F1) else Color(0xCC4F46E5)
    val bubbleInTop: Color @Composable get() = if (GlassTheme.dark) Color(0x28FFFFFF) else Color(0xCCFFFFFF)
    val bubbleInBottom: Color @Composable get() = if (GlassTheme.dark) Color(0x14FFFFFF) else Color(0x99F8FBFF)
    val bubbleOutText: Color @Composable get() = Color(0xFFF8FBFF)
}
