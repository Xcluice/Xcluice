package com.xcluice.app.tg

import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.net.Uri
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.xcluice.app.R
import com.xcluice.app.data.Msg

class TgChatActivityEnterView(ctx: Context) : LinearLayout(ctx) {

    interface Delegate {
        fun onSendText(text: String)
        fun onTyping()
        fun onPickMedia()
        fun onReceiveRichMedia(uri: Uri)
        fun onClearReply()
        fun onStartVoice()
        fun onStopVoice(send: Boolean)
    }

    var delegate: Delegate? = null

    private val topShadow = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.FIT_XY
        setImageResource(R.drawable.compose_panel_shadow)
    }

    private val replyRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(TgTheme.dp(12f), TgTheme.dp(6f), TgTheme.dp(6f), TgTheme.dp(6f))
        visibility = View.GONE
    }
    private val replyIcon = ImageView(ctx).apply {
        setImageResource(R.drawable.msg_reply_small)
        scaleType = ImageView.ScaleType.CENTER
    }
    private val replyLine = View(ctx)
    private val replyCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val replyTitle = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val replySub = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val replyClose = ImageView(ctx).apply {
        setImageResource(R.drawable.ic_close_white)
        scaleType = ImageView.ScaleType.CENTER
        background = TgTheme.createSelectorDrawable(maskType = 1)
    }

    private val inputRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.BOTTOM
        minimumHeight = TgTheme.dp(50f)
    }
    private val smileBtn = ImageView(ctx).apply {
        setImageResource(R.drawable.input_smile)
        scaleType = ImageView.ScaleType.CENTER
        background = TgTheme.createSelectorDrawable(maskType = 1)
    }
    val editText = EditText(ctx).apply {
        hint = "Message"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        background = null
        maxLines = 5
        setPadding(TgTheme.dp(4f), TgTheme.dp(12f), TgTheme.dp(4f), TgTheme.dp(12f))
    }
    private val attachBtn = ImageView(ctx).apply {
        setImageResource(R.drawable.msg_input_attach2)
        scaleType = ImageView.ScaleType.CENTER
        background = TgTheme.createSelectorDrawable(maskType = 1)
    }
    private val sendMicBox = FrameLayout(ctx).apply {
        background = TgTheme.createSelectorDrawable(maskType = 1)
    }
    private val micIcon = ImageView(ctx).apply {
        setImageResource(R.drawable.input_mic)
        scaleType = ImageView.ScaleType.CENTER
    }
    private val sendIcon = ImageView(ctx).apply {
        setImageResource(R.drawable.send_plane_24)
        scaleType = ImageView.ScaleType.CENTER
        alpha = 0f
        scaleX = 0.2f
        scaleY = 0.2f
        visibility = View.GONE
    }

    private val recBanner = TextView(ctx).apply {
        text = "Recording voice... release to send"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER_VERTICAL
        setPadding(TgTheme.dp(16f), TgTheme.dp(12f), TgTheme.dp(16f), TgTheme.dp(12f))
        visibility = View.GONE
    }

    private var hasText = false
    private var recording = false
    private var lastTypingMs = 0L

    init {
        orientation = VERTICAL
        addView(topShadow, LayoutParams(LayoutParams.MATCH_PARENT, TgTheme.dp(2f)))

        replyRow.addView(replyIcon, LayoutParams(TgTheme.dp(24f), TgTheme.dp(24f)))
        replyRow.addView(replyLine, LayoutParams(TgTheme.dp(2.5f), TgTheme.dp(34f)).apply {
            marginStart = TgTheme.dp(10f)
            marginEnd = TgTheme.dp(8f)
        })
        replyCol.addView(replyTitle)
        replyCol.addView(replySub)
        replyRow.addView(replyCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        replyClose.setOnClickListener { delegate?.onClearReply() }
        replyRow.addView(replyClose, LayoutParams(TgTheme.dp(36f), TgTheme.dp(36f)))
        addView(replyRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        smileBtn.setOnClickListener {
            editText.requestFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
        }
        inputRow.addView(smileBtn, LayoutParams(TgTheme.dp(48f), TgTheme.dp(50f)))
        inputRow.addView(editText, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        inputRow.addView(recBanner, LayoutParams(0, TgTheme.dp(50f), 1f))

        attachBtn.setOnClickListener { delegate?.onPickMedia() }
        inputRow.addView(attachBtn, LayoutParams(TgTheme.dp(46f), TgTheme.dp(50f)))

        sendMicBox.addView(micIcon, FrameLayout.LayoutParams(TgTheme.dp(24f), TgTheme.dp(24f), Gravity.CENTER))
        sendMicBox.addView(sendIcon, FrameLayout.LayoutParams(TgTheme.dp(24f), TgTheme.dp(24f), Gravity.CENTER))
        inputRow.addView(sendMicBox, LayoutParams(TgTheme.dp(48f), TgTheme.dp(50f)))

        addView(inputRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        ViewCompat.setOnReceiveContentListener(editText, arrayOf("image/*")) { _, payload ->
            val clip = payload.clip
            if (clip.itemCount > 0) {
                val uri = clip.getItemAt(0).uri
                if (uri != null) {
                    delegate?.onReceiveRichMedia(uri)
                    return@setOnReceiveContentListener null
                }
            }
            payload
        }

        editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val nonEmpty = !s.isNullOrBlank()
                if (nonEmpty != hasText) {
                    hasText = nonEmpty
                    animateSendMorph(nonEmpty)
                }
                val now = System.currentTimeMillis()
                if (nonEmpty && now - lastTypingMs > 2200L) {
                    lastTypingMs = now
                    delegate?.onTyping()
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        sendMicBox.setOnClickListener {
            if (hasText) {
                val txt = editText.text.toString().trim()
                if (txt.isNotEmpty()) {
                    editText.setText("")
                    delegate?.onSendText(txt)
                }
            }
        }

        sendMicBox.setOnTouchListener { _, ev ->
            if (hasText) return@setOnTouchListener false
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    recording = true
                    editText.visibility = View.GONE
                    attachBtn.visibility = View.GONE
                    recBanner.visibility = View.VISIBLE
                    micIcon.colorFilter = PorterDuffColorFilter(TgTheme.textRed, PorterDuff.Mode.SRC_IN)
                    delegate?.onStartVoice()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (recording) {
                        recording = false
                        editText.visibility = View.VISIBLE
                        attachBtn.visibility = View.VISIBLE
                        recBanner.visibility = View.GONE
                        micIcon.colorFilter = PorterDuffColorFilter(TgTheme.chatMessagePanelIcons, PorterDuff.Mode.SRC_IN)
                        val cancel = ev.action == MotionEvent.ACTION_CANCEL || ev.x < -TgTheme.dpf(60f)
                        delegate?.onStopVoice(!cancel)
                    }
                    true
                }
                else -> false
            }
        }

        applyTheme()
    }

    private fun animateSendMorph(showSend: Boolean) {
        if (showSend) {
            attachBtn.animate().alpha(0f).scaleX(0.5f).scaleY(0.5f).setDuration(140).withEndAction {
                attachBtn.visibility = View.GONE
            }.start()
            micIcon.animate().alpha(0f).scaleX(0.2f).scaleY(0.2f).setDuration(140).withEndAction {
                micIcon.visibility = View.GONE
            }.start()
            sendIcon.visibility = View.VISIBLE
            sendIcon.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start()
        } else {
            sendIcon.animate().alpha(0f).scaleX(0.2f).scaleY(0.2f).setDuration(140).withEndAction {
                sendIcon.visibility = View.GONE
            }.start()
            micIcon.visibility = View.VISIBLE
            micIcon.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start()
            attachBtn.visibility = View.VISIBLE
            attachBtn.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start()
        }
    }

    fun setReply(msg: Msg?) {
        if (msg == null) {
            replyRow.visibility = View.GONE
        } else {
            replyRow.visibility = View.VISIBLE
            replyTitle.text = "Reply to ${msg.name.ifBlank { "Message" }}"
            replySub.text = msg.preview
        }
    }

    fun applyTheme() {
        replyRow.setBackgroundColor(TgTheme.chatMessagePanelBackground)
        inputRow.setBackgroundColor(TgTheme.chatMessagePanelBackground)
        replyIcon.colorFilter = PorterDuffColorFilter(TgTheme.windowBackgroundWhiteBlueText, PorterDuff.Mode.SRC_IN)
        replyLine.setBackgroundColor(TgTheme.windowBackgroundWhiteBlueText)
        replyTitle.setTextColor(TgTheme.windowBackgroundWhiteBlueText)
        replySub.setTextColor(TgTheme.chatsMessage)
        replyClose.colorFilter = PorterDuffColorFilter(TgTheme.chatMessagePanelIcons, PorterDuff.Mode.SRC_IN)
        smileBtn.colorFilter = PorterDuffColorFilter(TgTheme.chatMessagePanelIcons, PorterDuff.Mode.SRC_IN)
        attachBtn.colorFilter = PorterDuffColorFilter(TgTheme.chatMessagePanelIcons, PorterDuff.Mode.SRC_IN)
        micIcon.colorFilter = PorterDuffColorFilter(TgTheme.chatMessagePanelIcons, PorterDuff.Mode.SRC_IN)
        sendIcon.colorFilter = PorterDuffColorFilter(TgTheme.chatMessagePanelSend, PorterDuff.Mode.SRC_IN)
        editText.setTextColor(Color.WHITE)
        editText.setHintTextColor(TgTheme.chatMessagePanelHint)
        recBanner.setTextColor(TgTheme.textRed)
    }
}
