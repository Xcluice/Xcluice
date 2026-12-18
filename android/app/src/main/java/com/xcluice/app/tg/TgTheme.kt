package com.xcluice.app.tg

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import android.graphics.drawable.shapes.RoundRectShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color as ComposeColor
import kotlin.math.ceil

/**
 * 1:1 port of DrKLO/Telegram's Theme.java + AndroidUtilities.dp() with official
 * darkblue.attheme (default) and night.attheme color tokens.
 */
object TgTheme {
    const val MODE_DARKBLUE = 0
    const val MODE_NIGHT = 1

    private const val PREF_FILE = "xcluice_tg_theme"
    private const val PREF_MODE = "mode"

    var mode by mutableIntStateOf(MODE_DARKBLUE)
        private set

    private var density = 1f
    private val listeners = ArrayList<() -> Unit>()

    fun init(ctx: Context) {
        density = ctx.resources.displayMetrics.density
        mode = ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).getInt(PREF_MODE, MODE_DARKBLUE)
    }

    fun toggleMode(ctx: Context) {
        setMode(ctx, if (mode == MODE_DARKBLUE) MODE_NIGHT else MODE_DARKBLUE)
    }

    fun setMode(ctx: Context, newMode: Int) {
        if (mode == newMode) return
        mode = newMode
        ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).edit().putInt(PREF_MODE, newMode).apply()
        listeners.toList().forEach { it() }
    }

    fun addListener(l: () -> Unit) {
        if (!listeners.contains(l)) listeners.add(l)
    }

    fun removeListener(l: () -> Unit) {
        listeners.remove(l)
    }

    fun dp(v: Float): Int = if (v == 0f) 0 else ceil((density * v).toDouble()).toInt()
    fun dpf(v: Float): Float = density * v

    val isNight: Boolean get() = mode == MODE_NIGHT

    val windowBackgroundWhite: Int get() = if (isNight) 0xFF181819.toInt() else 0xFF1D2733.toInt()
    val windowBackgroundGray: Int get() = if (isNight) 0xFF000000.toInt() else 0xFF151E27.toInt()
    val actionBarDefault: Int get() = if (isNight) 0xFF232326.toInt() else 0xFF242D39.toInt()
    val actionBarDefaultIcon: Int get() = 0xFFFFFFFF.toInt()
    val actionBarDefaultTitle: Int get() = 0xFFFFFFFF.toInt()
    val actionBarDefaultSubtitle: Int get() = if (isNight) 0x73F2F2F2 else 0x7DDBF2FF
    val actionBarActionModeDefault: Int get() = if (isNight) 0xFF272727.toInt() else 0xFF263240.toInt()
    val windowBackgroundWhiteBlackText: Int get() = 0xFFFFFFFF.toInt()
    val windowBackgroundWhiteGrayText: Int get() = if (isNight) 0x6EFFFFFF else 0xFF7D8B99.toInt()
    val windowBackgroundWhiteGrayText3: Int get() = if (isNight) 0xFF868686.toInt() else 0xFF7D8B99.toInt()
    val windowBackgroundWhiteBlueText: Int get() = 0xFF64B5EF.toInt()
    val windowBackgroundWhiteBlueHeader: Int get() = if (isNight) 0xFF6CB6F8.toInt() else 0xFF79C4FC.toInt()
    val divider: Int get() = if (isNight) 0xFF000000.toInt() else 0x95000000.toInt()
    val chatsName: Int get() = if (isNight) 0xFFF1F1F1.toInt() else 0xFFE9EEF4.toInt()
    val chatsMessage: Int get() = if (isNight) 0xFF828282.toInt() else 0xFF7D8B99.toInt()
    val chatsDate: Int get() = if (isNight) 0xFF787878.toInt() else 0xFF737F8B.toInt()
    val chatsUnreadCounter: Int get() = if (isNight) 0xFF399EF3.toInt() else 0xFF64B5EF.toInt()
    val chatsUnreadCounterMuted: Int get() = if (isNight) 0xFF454545.toInt() else 0xFF3E5263.toInt()
    val chatsActionBackground: Int get() = if (isNight) 0xFF5EA0DB.toInt() else 0xFF5FA3DE.toInt()
    val chatsOnlineCircle: Int get() = 0xFF37A4F9.toInt()
    val chatsSentCheck: Int get() = if (isNight) 0xFF46ADF3.toInt() else 0xFF64B5EF.toInt()
    val chatsMenuBackground: Int get() = if (isNight) 0xFF242426.toInt() else 0xFF1B242F.toInt()
    val chatsMenuHeader: Int get() = if (isNight) 0xFF232326.toInt() else 0xFF233040.toInt()
    val chatsMenuItemText: Int get() = 0xF4FFFFFF.toInt()
    val chatsMenuItemIcon: Int get() = if (isNight) 0xFF828282.toInt() else 0xFF7E8D9A.toInt()
    val chatWallpaper: Int get() = if (isNight) 0xFF0F0F10.toInt() else 0xFF151E27.toInt()
    val chatPatternTint: Int get() = if (isNight) 0x16FFFFFF else 0x1E87B8E8
    val chatInBubble: Int get() = if (isNight) 0xFF1F2123.toInt() else 0xFF232E3B.toInt()
    val chatInBubbleSelected: Int get() = 0xFF314A61.toInt()
    val chatOutBubble: Int get() = if (isNight) 0xFF366CAF.toInt() else 0xFF3E618A.toInt()
    val chatOutBubbleSelected: Int get() = 0xFF4B7DAF.toInt()
    val chatBubbleShadow: Int get() = 0x32000000
    val chatMessageTextIn: Int get() = 0xFFFAFAFA.toInt()
    val chatMessageTextOut: Int get() = 0xFFFAFAFA.toInt()
    val chatInTimeText: Int get() = if (isNight) 0xFF7D7F81.toInt() else 0xD98091A0.toInt()
    val chatOutTimeText: Int get() = if (isNight) 0xFF94D3F6.toInt() else 0xFF8FBCDF.toInt()
    val chatOutSentCheck: Int get() = if (isNight) 0xE1C9F0FF.toInt() else 0xFF87C7FF.toInt()
    val chatMessagePanelBackground: Int get() = if (isNight) 0xFF1E1E1F.toInt() else 0xFF212D3B.toInt()
    val chatMessagePanelHint: Int get() = if (isNight) 0x64FFFFFF else 0x6EDBEFFF
    val chatMessagePanelIcons: Int get() = if (isNight) 0x8AFFFFFF.toInt() else 0x8AE0F0FF.toInt()
    val chatMessagePanelSend: Int get() = 0xFF229AF0.toInt()
    val chatGoDownButton: Int get() = if (isNight) 0xFF212122.toInt() else 0xFF212D3B.toInt()
    val chatServiceBackground: Int get() = if (isNight) 0x96373737.toInt() else 0x82354251.toInt()
    val chatInReplyLine: Int get() = 0xFF79C4FC.toInt()
    val chatOutReplyLine: Int get() = if (isNight) 0xFF7ECEFF.toInt() else 0xFF9ACDFF.toInt()
    val dialogBackground: Int get() = if (isNight) 0xFF1E1E1E.toInt() else 0xFF212D3B.toInt()
    val dialogBackgroundGray: Int get() = if (isNight) 0xFF2A2A2A.toInt() else 0xFF1C2631.toInt()
    val listSelector: Int get() = if (isNight) 0x14FFFFFF else 0x18E6F7FF
    val textRed: Int get() = 0xFFEE686F.toInt()
    val storyRingStart: Int get() = 0xFF39DF3C.toInt()
    val storyRingEnd: Int get() = 0xFF4DBBFF.toInt()

    val cBg: ComposeColor get() = ComposeColor(windowBackgroundWhite)
    val cBgGray: ComposeColor get() = ComposeColor(windowBackgroundGray)
    val cBar: ComposeColor get() = ComposeColor(actionBarDefault)
    val cBarAction: ComposeColor get() = ComposeColor(actionBarActionModeDefault)
    val cWallpaper: ComposeColor get() = ComposeColor(chatWallpaper)
    val cPanel: ComposeColor get() = ComposeColor(chatMessagePanelBackground)
    val cDialog: ComposeColor get() = ComposeColor(dialogBackground)
    val cDialogGray: ComposeColor get() = ComposeColor(dialogBackgroundGray)
    val cText: ComposeColor get() = ComposeColor(windowBackgroundWhiteBlackText)
    val cTextSec: ComposeColor get() = ComposeColor(chatsMessage)
    val cTextMuted: ComposeColor get() = ComposeColor(chatsDate)
    val cBlue: ComposeColor get() = ComposeColor(chatMessagePanelSend)
    val cBlueText: ComposeColor get() = ComposeColor(windowBackgroundWhiteBlueText)
    val cBlueHeader: ComposeColor get() = ComposeColor(windowBackgroundWhiteBlueHeader)
    val cBadge: ComposeColor get() = ComposeColor(chatsUnreadCounter)
    val cFab: ComposeColor get() = ComposeColor(chatsActionBackground)
    val cInBubble: ComposeColor get() = ComposeColor(chatInBubble)
    val cOutBubble: ComposeColor get() = ComposeColor(chatOutBubble)
    val cDivider: ComposeColor get() = ComposeColor(divider)
    val cRed: ComposeColor get() = ComposeColor(textRed)

    val avatarGradients = arrayOf(
        intArrayOf(0xFFFF885E.toInt(), 0xFFFF516A.toInt()),
        intArrayOf(0xFFFFCD6A.toInt(), 0xFFFFA85C.toInt()),
        intArrayOf(0xFF82B1FF.toInt(), 0xFF665FFF.toInt()),
        intArrayOf(0xFFA0DE7E.toInt(), 0xFF54CB68.toInt()),
        intArrayOf(0xFF53EDD6.toInt(), 0xFF28C9B7.toInt()),
        intArrayOf(0xFF72D5FD.toInt(), 0xFF2A9EF1.toInt()),
        intArrayOf(0xFFE0A2F3.toInt(), 0xFFD669ED.toInt())
    )

    fun avatarGradientFor(key: String): IntArray {
        val h = kotlin.math.abs(key.hashCode())
        return avatarGradients[h % avatarGradients.size]
    }

    fun createSelectorDrawable(color: Int = listSelector, maskType: Int = 2): Drawable {
        val mask: Drawable? = when (maskType) {
            1 -> ShapeDrawable(OvalShape()).apply { paint.color = Color.WHITE }
            2 -> ColorDrawable(Color.WHITE)
            else -> null
        }
        return RippleDrawable(ColorStateList.valueOf(color), null, mask)
    }

    fun createCircleDrawable(color: Int): Drawable =
        ShapeDrawable(OvalShape()).apply { paint.color = color }

    fun createRoundRectDrawable(radiusPx: Float, color: Int): Drawable {
        val r = FloatArray(8) { radiusPx }
        return ShapeDrawable(RoundRectShape(r, null, null)).apply { paint.color = color }
    }
}
