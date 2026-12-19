package com.xcluice.app.tg

import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ReplacementSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import coil.load
import coil.transform.RoundedCornersTransformation
import com.xcluice.app.R
import com.xcluice.app.data.Msg
import com.xcluice.app.data.Reaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TgChatMessageCell(ctx: Context) : LinearLayout(ctx) {

    interface Listener {
        fun onLongPress(m: Msg)
        fun onReply(m: Msg)
        fun onOpenImage(url: String)
        fun onToggleAudio(m: Msg)
        fun onReact(m: Msg, emoji: String)
    }

    private val bubbleHolder = FrameLayout(ctx)
    private val bubbleContent = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val bubbleDrawable = TgMessageDrawable(isOut = true, hasTail = true)

    private val replyBox = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
    }
    private val replyBar = View(ctx)
    private val replyCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val replyName = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val replyText = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    private val mediaBox = FrameLayout(ctx).apply { visibility = View.GONE }
    private val mediaImage = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    private val mediaTimePill = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(TgTheme.dp(6f), TgTheme.dp(2f), TgTheme.dp(6f), TgTheme.dp(2f))
    }
    private val mediaTimeText = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        setTextColor(Color.WHITE)
    }
    private val mediaCheckIcon = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER }

    private val voiceRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
    }
    private val voiceBtn = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER }
    private val voiceCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val voiceBars = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val voiceDur = TextView(ctx).apply { setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f) }

    private val textOverlay = FrameLayout(ctx).apply { visibility = View.GONE }
    private val bodyText = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
        setLineSpacing(TgTheme.dpf(2f), 1f)
    }
    private val timeRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val timeText = TextView(ctx).apply { setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f) }
    private val checkIcon = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER }

    private val reactionsRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        visibility = View.GONE
    }

    private val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

    init {
        orientation = LinearLayout.VERTICAL
        setPadding(TgTheme.dp(8f), TgTheme.dp(1.5f), TgTheme.dp(8f), TgTheme.dp(1.5f))

        replyBox.addView(replyBar, LayoutParams(TgTheme.dp(2.5f), LayoutParams.MATCH_PARENT))
        replyCol.setPadding(TgTheme.dp(7f), TgTheme.dp(2f), TgTheme.dp(6f), TgTheme.dp(2f))
        replyCol.addView(replyName)
        replyCol.addView(replyText)
        replyBox.addView(replyCol, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        bubbleContent.addView(replyBox, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = TgTheme.dp(4f)
        })

        mediaBox.addView(mediaImage, FrameLayout.LayoutParams(TgTheme.dp(230f), TgTheme.dp(210f)))
        mediaTimePill.background = TgTheme.createRoundRectDrawable(TgTheme.dpf(10f), 0x7A000000)
        mediaTimePill.addView(mediaTimeText)
        mediaTimePill.addView(mediaCheckIcon, LayoutParams(TgTheme.dp(15f), TgTheme.dp(11f)).apply {
            marginStart = TgTheme.dp(3f)
        })
        mediaBox.addView(mediaTimePill, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
            marginEnd = TgTheme.dp(6f)
            bottomMargin = TgTheme.dp(6f)
        })
        bubbleContent.addView(mediaBox, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        voiceRow.addView(voiceBtn, LayoutParams(TgTheme.dp(42f), TgTheme.dp(42f)))
        voiceCol.addView(voiceBars, LayoutParams(TgTheme.dp(140f), TgTheme.dp(22f)))
        voiceCol.addView(voiceDur, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = TgTheme.dp(2f)
        })
        voiceRow.addView(voiceCol, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            marginStart = TgTheme.dp(10f)
        })
        bubbleContent.addView(voiceRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        textOverlay.addView(bodyText, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        timeRow.addView(timeText)
        timeRow.addView(checkIcon, LayoutParams(TgTheme.dp(15f), TgTheme.dp(11f)).apply {
            marginStart = TgTheme.dp(3f)
        })
        textOverlay.addView(timeRow, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END))
        bubbleContent.addView(textOverlay, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        bubbleHolder.background = bubbleDrawable
        bubbleHolder.addView(bubbleContent, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        addView(bubbleHolder, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        addView(reactionsRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = TgTheme.dp(3f)
        })
    }

    fun bind(
        msg: Msg,
        isOut: Boolean,
        hasTail: Boolean,
        isRead: Boolean,
        replyMsg: Msg?,
        reactions: List<Reaction>,
        playingAudioId: Long?,
        listener: Listener
    ) {
        val align = if (isOut) Gravity.END else Gravity.START
        (bubbleHolder.layoutParams as LayoutParams).gravity = align
        (reactionsRow.layoutParams as LayoutParams).gravity = align
        (bubbleHolder.layoutParams as LayoutParams).apply {
            topMargin = TgTheme.dp(1f)
            bottomMargin = if (hasTail) TgTheme.dp(4f) else TgTheme.dp(1f)
        }

        bubbleDrawable.isOut = isOut
        bubbleDrawable.hasTail = hasTail
        bubbleDrawable.isSelected = false
        bubbleHolder.invalidate()

        val maxBubbleW = (context.resources.displayMetrics.widthPixels * 0.78f).toInt()
        bodyText.maxWidth = maxBubbleW - TgTheme.dp(30f)

        val tailPadL = if (!isOut) TgTheme.dp(16f) else TgTheme.dp(10f)
        val tailPadR = if (isOut) TgTheme.dp(16f) else TgTheme.dp(10f)

        val timeStr = if (msg.createdMs > 0L) timeFmt.format(Date(msg.createdMs)) else ""
        val timeCol = if (isOut) TgTheme.chatOutTimeText else TgTheme.chatInTimeText
        val checkTint = TgTheme.chatOutSentCheck
        val checkRes = when {
            msg.temp -> R.drawable.msg_halfcheck_s
            isRead -> R.drawable.msg_check_s
            else -> R.drawable.msg_halfcheck_s
        }

        if (replyMsg != null) {
            replyBox.visibility = View.VISIBLE
            val rColor = if (isOut) TgTheme.chatOutReplyLine else TgTheme.chatInReplyLine
            replyBar.setBackgroundColor(rColor)
            replyBox.background = TgTheme.createRoundRectDrawable(TgTheme.dpf(6f), (rColor and 0x00FFFFFF) or 0x22000000)
            replyName.text = replyMsg.name.ifBlank { "Message" }
            replyName.setTextColor(rColor)
            replyText.text = replyMsg.preview
            replyText.setTextColor(if (isOut) 0xDDFFFFFF.toInt() else TgTheme.chatsName)
            replyText.maxWidth = maxBubbleW - TgTheme.dp(50f)
        } else {
            replyBox.visibility = View.GONE
        }

        if (msg.isImage) {
            mediaBox.visibility = View.VISIBLE
            voiceRow.visibility = View.GONE
            val caption = msg.imageCaption
            bubbleContent.setPadding(
                if (!isOut) TgTheme.dp(9f) else TgTheme.dp(3f),
                TgTheme.dp(3f),
                if (isOut) TgTheme.dp(9f) else TgTheme.dp(3f),
                TgTheme.dp(3f)
            )
            mediaImage.load(msg.imageUrl) {
                crossfade(true)
                transformations(RoundedCornersTransformation(TgTheme.dpf(14f)))
            }
            mediaImage.setOnClickListener { listener.onOpenImage(msg.imageUrl) }

            if (caption.isBlank()) {
                textOverlay.visibility = View.GONE
                mediaTimePill.visibility = View.VISIBLE
                mediaTimeText.text = timeStr
                if (isOut) {
                    mediaCheckIcon.visibility = View.VISIBLE
                    mediaCheckIcon.setImageResource(checkRes)
                    mediaCheckIcon.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
                } else {
                    mediaCheckIcon.visibility = View.GONE
                }
            } else {
                mediaTimePill.visibility = View.GONE
                textOverlay.visibility = View.VISIBLE
                textOverlay.setPadding(TgTheme.dp(7f), TgTheme.dp(5f), TgTheme.dp(7f), TgTheme.dp(4f))
                bindTextWithInlineTime(caption, timeStr, isOut, timeCol, checkRes, checkTint)
            }
        } else if (msg.isAudio) {
            mediaBox.visibility = View.GONE
            voiceRow.visibility = View.VISIBLE
            textOverlay.visibility = View.VISIBLE
            bubbleContent.setPadding(tailPadL, TgTheme.dp(7f), tailPadR, TgTheme.dp(6f))
            val playing = playingAudioId == msg.id
            voiceBtn.background = TgTheme.createCircleDrawable(if (isOut) 0xFFF06BA5.toInt() else TgTheme.chatMessagePanelSend)
            voiceBtn.setImageResource(if (playing) R.drawable.msg_round_pause_m else R.drawable.msg_round_play_m)
            voiceBtn.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
            voiceBtn.setOnClickListener { listener.onToggleAudio(msg) }

            voiceBars.removeAllViews()
            val seed = (msg.id % 97).toInt()
            for (i in 0 until 24) {
                val frac = 0.25f + (((i * 17 + seed * 7) % 10) / 13f)
                val bar = View(context).apply {
                    background = TgTheme.createRoundRectDrawable(
                        TgTheme.dpf(1.5f),
                        if (isOut) 0xAAFFFFFF.toInt() else TgTheme.windowBackgroundWhiteBlueText
                    )
                }
                voiceBars.addView(bar, LayoutParams(TgTheme.dp(3f), TgTheme.dp(20f * frac)).apply {
                    marginEnd = TgTheme.dp(2.5f)
                })
            }
            val d = msg.audioDur
            voiceDur.text = String.format(Locale.US, "%d:%02d", d / 60, d % 60)
            voiceDur.setTextColor(timeCol)
            textOverlay.setPadding(0, TgTheme.dp(2f), 0, 0)
            bindTextWithInlineTime("", timeStr, isOut, timeCol, checkRes, checkTint)
        } else {
            mediaBox.visibility = View.GONE
            voiceRow.visibility = View.GONE
            textOverlay.visibility = View.VISIBLE
            textOverlay.setPadding(0, 0, 0, 0)
            bubbleContent.setPadding(tailPadL, TgTheme.dp(6.5f), tailPadR, TgTheme.dp(6.5f))
            bindTextWithInlineTime(msg.text, timeStr, isOut, timeCol, checkRes, checkTint)
        }

        if (reactions.isNotEmpty()) {
            reactionsRow.visibility = View.VISIBLE
            reactionsRow.removeAllViews()
            val grouped = reactions.groupBy { it.emoji }
            for ((emoji, list) in grouped) {
                val pill = TextView(context).apply {
                    text = if (list.size > 1) "$emoji ${list.size}" else emoji
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTextColor(Color.WHITE)
                    setPadding(TgTheme.dp(8f), TgTheme.dp(3f), TgTheme.dp(8f), TgTheme.dp(3f))
                    background = TgTheme.createRoundRectDrawable(TgTheme.dpf(12f), TgTheme.chatServiceBackground)
                    setOnClickListener { listener.onReact(msg, emoji) }
                }
                reactionsRow.addView(pill, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = TgTheme.dp(4f)
                })
            }
        } else {
            reactionsRow.visibility = View.GONE
        }

        bubbleHolder.setOnLongClickListener {
            listener.onLongPress(msg)
            true
        }
        bubbleHolder.setOnClickListener {
            if (msg.isImage) listener.onOpenImage(msg.imageUrl)
            else if (msg.isAudio) listener.onToggleAudio(msg)
            else listener.onLongPress(msg)
        }
    }

    private fun bindTextWithInlineTime(
        text: String,
        timeStr: String,
        isOut: Boolean,
        timeColor: Int,
        checkRes: Int,
        checkTint: Int
    ) {
        bodyText.setTextColor(if (isOut) TgTheme.chatMessageTextOut else TgTheme.chatMessageTextIn)
        timeText.text = timeStr
        timeText.setTextColor(timeColor)
        if (isOut) {
            checkIcon.visibility = View.VISIBLE
            checkIcon.setImageResource(checkRes)
            checkIcon.colorFilter = PorterDuffColorFilter(checkTint, PorterDuff.Mode.SRC_IN)
        } else {
            checkIcon.visibility = View.GONE
        }

        if (text.isEmpty()) {
            bodyText.text = ""
            bodyText.visibility = View.GONE
            return
        }
        bodyText.visibility = View.VISIBLE
        val reservePx = TgTheme.dp(if (isOut) 76f else 58f)
        val sb = SpannableStringBuilder(text)
        sb.append(" ")
        val start = sb.length
        sb.append("\u00A0")
        sb.setSpan(InlineSpacerSpan(reservePx), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        bodyText.text = sb
    }

    private class InlineSpacerSpan(private val widthPx: Int) : ReplacementSpan() {
        override fun getSize(paint: android.graphics.Paint, text: CharSequence?, start: Int, end: Int, fm: android.graphics.Paint.FontMetricsInt?): Int = widthPx
        override fun draw(canvas: android.graphics.Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: android.graphics.Paint) {}
    }
}
