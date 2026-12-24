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
    var dark by mutableStateOf(false)
        private set

    private const val PREFS = "xcluice_ui"
    private const val KEY = "glass_theme_v3" // 0 = dark, 1 = light (default)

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

/** Semantic pastel tone triad matching the reference screenshot (Blue / Green / Coral). */
enum class GlassTone { BLUE, GREEN, CORAL }

data class ToneColors(
    val solid: Color,
    val soft: Color,
    val border: Color,
    val ink: Color
)

/**
 * Editorial frosted glass palette inspired by the user's reference:
 * warm cream-ivory top fading into cool mist-blue bottom, milky frosted cards,
 * serif headings, and harmonious Sky Blue / Emerald Green / Warm Coral accents.
 */
object GlassColors {
    // Base gradient canvas (warm cream top -> subtle cool mist bottom)
    val bgTop: Color @Composable get() = if (GlassTheme.dark) Color(0xFF151413) else Color(0xFFF3F0EA)
    val bgMid: Color @Composable get() = if (GlassTheme.dark) Color(0xFF141517) else Color(0xFFEEECE8)
    val bgBottom: Color @Composable get() = if (GlassTheme.dark) Color(0xFF12171B) else Color(0xFFDDE5EB)

    // Static soft ambient corner washes
    val washPeach: Color @Composable get() = if (GlassTheme.dark) Color(0x14D97D50) else Color(0x2EF2DCD0)
    val washSky: Color @Composable get() = if (GlassTheme.dark) Color(0x182B84C4) else Color(0x2AD6E6F2)
    val washSage: Color @Composable get() = if (GlassTheme.dark) Color(0x12229F69) else Color(0x1ED5ECE0)

    // Milky frosted glass surfaces
    val surfaceTop: Color @Composable get() = if (GlassTheme.dark) Color(0xFF212122) else Color(0xE0FAF8F5)
    val surfaceBottom: Color @Composable get() = if (GlassTheme.dark) Color(0xFF1C1C1E) else Color(0xCCF3F0EB)
    val surfaceStrongTop: Color @Composable get() = if (GlassTheme.dark) Color(0xF0222224) else Color(0xF2FAF8F5)
    val surfaceStrongBottom: Color @Composable get() = if (GlassTheme.dark) Color(0xEB1D1D1F) else Color(0xE6F4F1EC)
    val pillNeutral: Color @Composable get() = if (GlassTheme.dark) Color(0x20FFFFFF) else Color(0xB8F1EEEA)
    val surfaceSubtle: Color @Composable get() = if (GlassTheme.dark) Color(0x16FFFFFF) else Color(0x12302923)
    val scrim: Color @Composable get() = if (GlassTheme.dark) Color(0x94000000) else Color(0x471F1C18)

    // Hairline borders & top milk gleam
    val hairline: Color @Composable get() = if (GlassTheme.dark) Color(0x1EFFFFFF) else Color(0x1A3B322A)
    val hairlineStrong: Color @Composable get() = if (GlassTheme.dark) Color(0x2EFFFFFF) else Color(0x283B322A)
    val topGleam: Color @Composable get() = if (GlassTheme.dark) Color(0x24FFFFFF) else Color(0xCCFFFFFF)

    // Reference Accent Triad: Sky Blue (primary), Emerald Green, Warm Coral
    val blue: Color @Composable get() = if (GlassTheme.dark) Color(0xFF56A4DC) else Color(0xFF2882C4)
    val blueSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x2856A4DC) else Color(0xFFDEEDF7)
    val blueInk: Color @Composable get() = if (GlassTheme.dark) Color(0xFF87C1EC) else Color(0xFF246A9F)

    val green: Color @Composable get() = if (GlassTheme.dark) Color(0xFF42BA86) else Color(0xFF219E69)
    val greenSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x2642BA86) else Color(0xFFDCF1E6)
    val greenInk: Color @Composable get() = if (GlassTheme.dark) Color(0xFF79D4AA) else Color(0xFF1A7D52)

    val coral: Color @Composable get() = if (GlassTheme.dark) Color(0xFFE49164) else Color(0xFFD97846)
    val coralSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x28E49164) else Color(0xFFF6E4D9)
    val coralInk: Color @Composable get() = if (GlassTheme.dark) Color(0xFFF0B18F) else Color(0xFFB35D31)

    // Semantic primary aliases
    val accent: Color @Composable get() = blue
    val accentSoft: Color @Composable get() = blueSoft
    val accentBorder: Color @Composable get() = if (GlassTheme.dark) Color(0x4056A4DC) else Color(0x382882C4)
    val accentInk: Color @Composable get() = blueInk
    val onAccent: Color get() = Color(0xFFFFFFFF)

    val sage: Color @Composable get() = green
    val danger: Color @Composable get() = if (GlassTheme.dark) Color(0xFFE57878) else Color(0xFFC94F4F)
    val dangerSoft: Color @Composable get() = if (GlassTheme.dark) Color(0x26E57878) else Color(0xFFF6E0E0)

    // Warm editorial inks
    val text: Color @Composable get() = if (GlassTheme.dark) Color(0xFFF3F0EA) else Color(0xFF2A2724)
    val textSub: Color @Composable get() = if (GlassTheme.dark) Color(0xFFB5B0A8) else Color(0xFF5F5B55)
    val textMuted: Color @Composable get() = if (GlassTheme.dark) Color(0xFF837E77) else Color(0xFF8D877F)

    // Chat bubbles: soft sky-tinted outgoing, milky frosted cream incoming
    val bubbleOut: Color @Composable get() = if (GlassTheme.dark) Color(0xFF1F384A) else Color(0xFFDFEDF7)
    val bubbleOutBorder: Color @Composable get() = if (GlassTheme.dark) Color(0x3856A4DC) else Color(0x302882C4)
    val bubbleOutText: Color @Composable get() = if (GlassTheme.dark) Color(0xFFEFF6FC) else Color(0xFF1C2C38)
    val bubbleIn: Color @Composable get() = if (GlassTheme.dark) Color(0xFF232224) else Color(0xE8FAF8F5)
    val bubbleInText: Color @Composable get() = if (GlassTheme.dark) Color(0xFFF3F0EA) else Color(0xFF2A2724)

    // Dark translucent media chrome
    val mediaBg: Color get() = Color(0xFF0E0E10)
    val mediaChrome: Color get() = Color(0xA81A1918)
    val mediaBorder: Color get() = Color(0x2EFFFFFF)
    val mediaText: Color get() = Color(0xFFF6F4F0)

    val imgPlaceholder: Color @Composable get() = if (GlassTheme.dark) Color(0xFF222123) else Color(0xFFE8E4DE)

    @Composable
    fun tone(t: GlassTone): ToneColors = when (t) {
        GlassTone.BLUE -> ToneColors(blue, blueSoft, if (GlassTheme.dark) Color(0x4056A4DC) else Color(0x382882C4), blueInk)
        GlassTone.GREEN -> ToneColors(green, greenSoft, if (GlassTheme.dark) Color(0x4042BA86) else Color(0x38219E69), greenInk)
        GlassTone.CORAL -> ToneColors(coral, coralSoft, if (GlassTheme.dark) Color(0x40E49164) else Color(0x38D97846), coralInk)
    }
}
