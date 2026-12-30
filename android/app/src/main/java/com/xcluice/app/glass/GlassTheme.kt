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

/** Smooth, grounded editorial motion curves. */
val LiquidEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
val GlassSpring = spring<Float>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
val BubbleSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 360f)

object GlassTheme {
    /** Soft warm cream-to-mist light mode by default; toggleable to warm charcoal dark. */
    var dark by mutableStateOf(true)
        private set

    private const val PREFS = "xcluice_ui"
    private const val KEY = "xchat_theme" // 0 = dark (default), 1 = light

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

/** Semantic pastel tone triad matching the reference screenshot (Blue / Green / Coral). */
enum class GlassTone { BLUE, GREEN, CORAL }

data class ToneColors(
    val solid: Color,
    val soft: Color,
    val border: Color,
    val ink: Color
)

/** Xchat palette: black and white shades with a soft pink accent. No neon. */
object GlassColors {
    val bgTop: Color @Composable get() = if (GlassTheme.dark) Color(0xFF181818) else Color(0xFFFFFFFF)
    val bgMid: Color @Composable get() = if (GlassTheme.dark) Color(0xFF181818) else Color(0xFFFFFFFF)
    val bgBottom: Color @Composable get() = if (GlassTheme.dark) Color(0xFF181818) else Color(0xFFFFFFFF)
    val profileBg: Color @Composable get() = if (GlassTheme.dark) Color(0xFF000000) else Color(0xFFF2F2F2)
    val surfaceTop: Color @Composable get() = if (GlassTheme.dark) Color(0xFF181818) else Color(0xFFFFFFFF)
    val surfaceBottom: Color @Composable get() = if (GlassTheme.dark) Color(0xFF181818) else Color(0xFFFFFFFF)
    val surfaceStrongTop: Color @Composable get() = if (GlassTheme.dark) Color(0xFF222222) else Color(0xFFFFFFFF)
    val surfaceStrongBottom: Color @Composable get() = if (GlassTheme.dark) Color(0xFF222222) else Color(0xFFFFFFFF)
    val field: Color @Composable get() = if (GlassTheme.dark) Color(0xFF272727) else Color(0xFFEDEDED)
    val card: Color @Composable get() = if (GlassTheme.dark) Color(0xFF181818) else Color(0xFFFFFFFF)
    val tile: Color @Composable get() = if (GlassTheme.dark) Color(0xFF232122) else Color(0xFFFFFFFF)
    val fabMuted: Color @Composable get() = if (GlassTheme.dark) Color(0xFF1F1F1F) else Color(0xFFEDEDED)
    val pillNeutral: Color @Composable get() = if (GlassTheme.dark) Color(0xFF272727) else Color(0xFFEDEDED)
    val surfaceSubtle: Color @Composable get() = if (GlassTheme.dark) Color(0x14FFFFFF) else Color(0x0F000000)
    val scrim: Color @Composable get() = if (GlassTheme.dark) Color(0x99000000) else Color(0x55000000)
    val hairline: Color @Composable get() = if (GlassTheme.dark) Color(0x14FFFFFF) else Color(0x14000000)
    val hairlineStrong: Color @Composable get() = if (GlassTheme.dark) Color(0x1FFFFFFF) else Color(0x1F000000)
    val topGleam: Color @Composable get() = if (GlassTheme.dark) Color(0x00FFFFFF) else Color(0x00FFFFFF)
    val blue: Color @Composable get() = if (GlassTheme.dark) Color(0xFFEC5A9C) else Color(0xFFD9468A)
    val blueSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x26EC5A9C) else Color(0x1FD9468A)
    val blueInk: Color @Composable get() = if (GlassTheme.dark) Color(0xFFF08AB8) else Color(0xFFC23576)
    val green: Color @Composable get() = if (GlassTheme.dark) Color(0xFF5FB98A) else Color(0xFF2E8B5E)
    val greenSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x265FB98A) else Color(0xFFDFF0E7)
    val greenInk: Color @Composable get() = if (GlassTheme.dark) Color(0xFF85CDA9) else Color(0xFF226B48)
    val coral: Color @Composable get() = if (GlassTheme.dark) Color(0xFFE0846A) else Color(0xFFC9664A)
    val coralSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x26E0846A) else Color(0xFFF6E3DD)
    val coralInk: Color @Composable get() = if (GlassTheme.dark) Color(0xFFEBA794) else Color(0xFFA24C33)
    val accentBorder: Color @Composable get() = if (GlassTheme.dark) Color(0x33EC5A9C) else Color(0x33D9468A)
    val danger: Color @Composable get() = if (GlassTheme.dark) Color(0xFFE57878) else Color(0xFFC94F4F)
    val dangerSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x26E57878) else Color(0xFFF6E0E0)
    val text: Color @Composable get() = if (GlassTheme.dark) Color(0xFFFFFFFF) else Color(0xFF111111)
    val textSub: Color @Composable get() = if (GlassTheme.dark) Color(0xFFA8A8A8) else Color(0xFF555555)
    val textMuted: Color @Composable get() = if (GlassTheme.dark) Color(0xFF7C7C7C) else Color(0xFF808080)
    val bubbleOut: Color @Composable get() = if (GlassTheme.dark) Color(0xFF3A2430) else Color(0xFFFBE0EC)
    val bubbleOutBorder: Color @Composable get() = if (GlassTheme.dark) Color(0x00000000) else Color(0x00000000)
    val bubbleOutText: Color @Composable get() = if (GlassTheme.dark) Color(0xFFFFFFFF) else Color(0xFF111111)
    val bubbleIn: Color @Composable get() = if (GlassTheme.dark) Color(0xFF242424) else Color(0xFFF0F0F0)
    val bubbleInText: Color @Composable get() = if (GlassTheme.dark) Color(0xFFFFFFFF) else Color(0xFF111111)
    val imgPlaceholder: Color @Composable get() = if (GlassTheme.dark) Color(0xFF2A2A2A) else Color(0xFFE4E4E4)
    val accent: Color @Composable get() = blue
    val accentSoft: Color @Composable get() = blueSoft
    val accentInk: Color @Composable get() = blueInk
    val sage: Color @Composable get() = green
    val onAccent: Color get() = Color(0xFFFFFFFF)
    val mediaBg: Color get() = Color(0xFF0E0E10)
    val mediaChrome: Color get() = Color(0xA8181818)
    val mediaBorder: Color get() = Color(0x2EFFFFFF)
    val mediaText: Color get() = Color(0xFFF5F5F5)

    @Composable
    fun tone(t: GlassTone): ToneColors = when (t) {
        GlassTone.BLUE -> ToneColors(blue, blueSoft, accentBorder, blueInk)
        GlassTone.GREEN -> ToneColors(green, greenSoft, hairline, greenInk)
        GlassTone.CORAL -> ToneColors(coral, coralSoft, hairline, coralInk)
    }
}
