package com.xcluice.app.tg

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import androidx.core.content.ContextCompat
import coil.imageLoader
import coil.request.ImageRequest
import coil.transform.CircleCropTransformation
import com.xcluice.app.R

class TgDialogCell(ctx: Context) : View(ctx) {

    data class Model(
        val uid: String,
        val name: String,
        val avatarUrl: String?,
        val preview: String,
        val isFromMe: Boolean,
        val isRead: Boolean,
        val isPending: Boolean,
        val timeText: String,
        val unreadCount: Int,
        val isOnline: Boolean,
        val isTyping: Boolean,
        val isVerified: Boolean,
        val hasStory: Boolean,
        val hasUnseenStory: Boolean,
        val useDivider: Boolean
    )

    private var model: Model? = null
    private var avatarDrawable: Drawable? = null
    private var avatarBitmap: Bitmap? = null
    private var loadedAvatarUrl: String? = null

    private val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TgTheme.dpf(17f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val messagePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TgTheme.dpf(16f)
        typeface = Typeface.DEFAULT
    }
    private val prefixPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TgTheme.dpf(16f)
        typeface = Typeface.DEFAULT
    }
    private val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TgTheme.dpf(13f)
        typeface = Typeface.DEFAULT
    }
    private val countPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TgTheme.dpf(13f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }
    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dividerPaint = Paint().apply { strokeWidth = maxOf(1f, TgTheme.dpf(0.5f)) }
    private val onlineRingPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val onlineDotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val storyRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = TgTheme.dpf(2.2f)
    }
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val avatarRect = Rect()
    private val badgeRect = RectF()

    private val checkDrawable = ContextCompat.getDrawable(ctx, R.drawable.list_check)?.mutate()
    private val halfCheckDrawable = ContextCompat.getDrawable(ctx, R.drawable.list_halfcheck)?.mutate()
    private val verifiedArea = ContextCompat.getDrawable(ctx, R.drawable.verified_area)?.mutate()
    private val verifiedCheck = ContextCompat.getDrawable(ctx, R.drawable.verified_check)?.mutate()

    init {
        isClickable = true
        isFocusable = true
        background = TgTheme.createSelectorDrawable(maskType = 2)
    }

    fun bind(m: Model) {
        model = m
        avatarDrawable = TgAvatarDrawable(m.name, m.uid)
        if (m.avatarUrl != loadedAvatarUrl) {
            loadedAvatarUrl = m.avatarUrl
            avatarBitmap = null
            if (!m.avatarUrl.isNullOrBlank()) {
                val targetUrl = m.avatarUrl
                val req = ImageRequest.Builder(context)
                    .data(targetUrl)
                    .size(TgTheme.dp(54f))
                    .transformations(CircleCropTransformation())
                    .allowHardware(false)
                    .target(onSuccess = { dr ->
                        if (loadedAvatarUrl == targetUrl) {
                            avatarBitmap = (dr as? BitmapDrawable)?.bitmap
                            invalidate()
                        }
                    })
                    .build()
                context.imageLoader.enqueue(req)
            }
        }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), TgTheme.dp(86f))
    }

    override fun onDraw(canvas: Canvas) {
        val m = model ?: return
        val w = width.toFloat()
        val h = height.toFloat()

        namePaint.color = TgTheme.chatsName
        messagePaint.color = if (m.isTyping) TgTheme.windowBackgroundWhiteBlueText else TgTheme.chatsMessage
        prefixPaint.color = TgTheme.windowBackgroundWhiteBlueText
        timePaint.color = TgTheme.chatsDate
        badgeBgPaint.color = TgTheme.chatsUnreadCounter
        dividerPaint.color = TgTheme.divider
        onlineRingPaint.color = TgTheme.windowBackgroundWhite
        onlineDotPaint.color = TgTheme.chatsOnlineCircle

        val avSize = TgTheme.dp(54f)
        val avLeft = TgTheme.dp(10f)
        val avTop = TgTheme.dp(9f)
        val avCx = avLeft + avSize / 2f
        val avCy = avTop + avSize / 2f

        val imgInset = if (m.hasStory) TgTheme.dp(3.5f) else 0
        if (m.hasStory) {
            storyRingPaint.shader = if (m.hasUnseenStory) {
                LinearGradient(
                    avLeft.toFloat(), avTop.toFloat(),
                    (avLeft + avSize).toFloat(), (avTop + avSize).toFloat(),
                    TgTheme.storyRingStart, TgTheme.storyRingEnd, Shader.TileMode.CLAMP
                )
            } else null
            if (!m.hasUnseenStory) storyRingPaint.color = TgTheme.chatsUnreadCounterMuted
            canvas.drawCircle(avCx, avCy, avSize / 2f - TgTheme.dpf(1.2f), storyRingPaint)
        }

        avatarRect.set(avLeft + imgInset, avTop + imgInset, avLeft + avSize - imgInset, avTop + avSize - imgInset)
        val bmp = avatarBitmap
        if (bmp != null && !bmp.isRecycled) {
            canvas.drawBitmap(bmp, null, avatarRect, bmpPaint)
        } else {
            avatarDrawable?.bounds = avatarRect
            avatarDrawable?.draw(canvas)
        }

        if (m.isOnline) {
            val dotX = avLeft + avSize - TgTheme.dpf(7f)
            val dotY = avTop + avSize - TgTheme.dpf(7f)
            canvas.drawCircle(dotX, dotY, TgTheme.dpf(6.8f), onlineRingPaint)
            canvas.drawCircle(dotX, dotY, TgTheme.dpf(4.6f), onlineDotPaint)
        }

        val textLeft = TgTheme.dpf(76f)
        val rightPad = TgTheme.dpf(14f)

        val timeW = if (m.timeText.isNotEmpty()) timePaint.measureText(m.timeText) else 0f
        var row1Right = w - rightPad
        if (m.timeText.isNotEmpty()) {
            val timeX = row1Right - timeW
            canvas.drawText(m.timeText, timeX, TgTheme.dpf(29f), timePaint)
            row1Right = timeX - TgTheme.dpf(4f)
        }
        if (m.isFromMe && m.timeText.isNotEmpty()) {
            val checkDr = if (m.isRead) checkDrawable else halfCheckDrawable
            if (checkDr != null) {
                val cw = TgTheme.dp(18f)
                val ch = TgTheme.dp(12f)
                val cl = (row1Right - cw).toInt()
                val ct = TgTheme.dp(18.5f)
                checkDr.colorFilter = PorterDuffColorFilter(TgTheme.chatsSentCheck, PorterDuff.Mode.SRC_IN)
                checkDr.setBounds(cl, ct, cl + cw, ct + ch)
                checkDr.draw(canvas)
                row1Right -= cw + TgTheme.dpf(3f)
            }
        }

        val verifiedReserve = if (m.isVerified) TgTheme.dpf(21f) else 0f
        val maxNameW = maxOf(0f, row1Right - textLeft - verifiedReserve - TgTheme.dpf(6f))
        val ellName = TextUtils.ellipsize(m.name, namePaint, maxNameW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellName, textLeft, TgTheme.dpf(29.5f), namePaint)

        if (m.isVerified && verifiedArea != null && verifiedCheck != null) {
            val vx = (textLeft + namePaint.measureText(ellName) + TgTheme.dpf(4f)).toInt()
            val vy = TgTheme.dp(16f)
            val vs = TgTheme.dp(16f)
            verifiedArea.colorFilter = PorterDuffColorFilter(0xFF4CA9F8.toInt(), PorterDuff.Mode.SRC_IN)
            verifiedArea.setBounds(vx, vy, vx + vs, vy + vs)
            verifiedArea.draw(canvas)
            verifiedCheck.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
            verifiedCheck.setBounds(vx, vy, vx + vs, vy + vs)
            verifiedCheck.draw(canvas)
        }

        var row2Right = w - rightPad
        if (m.unreadCount > 0) {
            val badgeText = if (m.unreadCount > 99) "99+" else m.unreadCount.toString()
            val tw = countPaint.measureText(badgeText)
            val bw = maxOf(TgTheme.dpf(23f), tw + TgTheme.dpf(13f))
            val bh = TgTheme.dpf(23f)
            val bl = row2Right - bw
            val bt = TgTheme.dpf(38f)
            badgeRect.set(bl, bt, bl + bw, bt + bh)
            canvas.drawRoundRect(badgeRect, bh / 2f, bh / 2f, badgeBgPaint)
            val fm = countPaint.fontMetrics
            val ty = badgeRect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(badgeText, badgeRect.centerX(), ty, countPaint)
            row2Right = bl - TgTheme.dpf(8f)
        }

        val maxMsgW = maxOf(1f, row2Right - textLeft).toInt()
        val previewStr = if (m.isTyping) "typing..." else m.preview.replace('\n', ' ')
        val sb = android.text.SpannableStringBuilder()
        if (!m.isTyping && m.isFromMe && m.preview.isNotEmpty()) {
            sb.append("You: ")
            sb.setSpan(android.text.style.ForegroundColorSpan(TgTheme.windowBackgroundWhiteBlueText), 0, sb.length, 0)
        }
        sb.append(previewStr)
        val layout = android.text.StaticLayout.Builder.obtain(sb, 0, sb.length, messagePaint, maxMsgW)
            .setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f, 1f).build()
        canvas.save()
        canvas.translate(textLeft, TgTheme.dpf(37f))
        layout.draw(canvas)
        canvas.restore()

        if (m.useDivider) {
            canvas.drawLine(textLeft, h - dividerPaint.strokeWidth, w, h - dividerPaint.strokeWidth, dividerPaint)
        }
    }
}
