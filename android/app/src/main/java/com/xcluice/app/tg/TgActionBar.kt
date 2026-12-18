package com.xcluice.app.tg

import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import coil.load
import coil.transform.CircleCropTransformation
import com.xcluice.app.R

class TgActionBar(ctx: Context) : FrameLayout(ctx) {
    private val barRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val leftBtn = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.CENTER
        background = TgTheme.createSelectorDrawable(maskType = 1)
    }
    private val avatarView = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        visibility = View.GONE
    }
    private val titleContainer = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val titleRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val titleText = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val verifiedBadge = FrameLayout(ctx).apply { visibility = View.GONE }
    private val subtitleText = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        visibility = View.GONE
    }
    private val searchField = EditText(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        background = null
        setSingleLine(true)
        hint = "Search"
        visibility = View.GONE
    }
    private val rightContainer = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val shadowView = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.FIT_XY
        setImageResource(R.drawable.header_shadow)
    }

    var isSearchOpen = false
        private set
    private var onSearchChange: ((String) -> Unit)? = null
    private var onLeftClick: (() -> Unit)? = null
    private var baseLeftDrawable: Drawable? = null

    init {
        val barH = TgTheme.dp(56f)
        val statusH = getStatusBarHeight(ctx)
        setPadding(0, statusH, 0, 0)
        setBackgroundColor(TgTheme.actionBarDefault)

        val vArea = ImageView(ctx).apply {
            setImageResource(R.drawable.verified_area)
            colorFilter = PorterDuffColorFilter(0xFF4CA9F8.toInt(), PorterDuff.Mode.SRC_IN)
        }
        val vCheck = ImageView(ctx).apply {
            setImageResource(R.drawable.verified_check)
            colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        }
        verifiedBadge.addView(vArea, LayoutParams(TgTheme.dp(17f), TgTheme.dp(17f), Gravity.CENTER))
        verifiedBadge.addView(vCheck, LayoutParams(TgTheme.dp(17f), TgTheme.dp(17f), Gravity.CENTER))

        leftBtn.setOnClickListener {
            if (isSearchOpen) closeSearch() else onLeftClick?.invoke()
        }
        barRow.addView(leftBtn, LinearLayout.LayoutParams(TgTheme.dp(54f), barH))

        barRow.addView(avatarView, LinearLayout.LayoutParams(TgTheme.dp(42f), TgTheme.dp(42f)).apply {
            marginEnd = TgTheme.dp(12f)
        })

        titleRow.addView(titleText, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, 0f))
        titleRow.addView(verifiedBadge, LinearLayout.LayoutParams(TgTheme.dp(18f), TgTheme.dp(18f)).apply {
            marginStart = TgTheme.dp(5f)
        })
        titleContainer.addView(titleRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        titleContainer.addView(subtitleText, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val centerHolder = FrameLayout(ctx)
        centerHolder.addView(titleContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        centerHolder.addView(searchField, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        barRow.addView(centerHolder, LinearLayout.LayoutParams(0, barH, 1f).apply {
            marginStart = TgTheme.dp(4f)
        })

        barRow.addView(rightContainer, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, barH))
        addView(barRow, LayoutParams(LayoutParams.MATCH_PARENT, barH))

        addView(shadowView, LayoutParams(LayoutParams.MATCH_PARENT, TgTheme.dp(3f), Gravity.BOTTOM))

        searchField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                onSearchChange?.invoke(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        applyTheme()
    }

    fun applyTheme() {
        setBackgroundColor(TgTheme.actionBarDefault)
        titleText.setTextColor(TgTheme.actionBarDefaultTitle)
        searchField.setTextColor(TgTheme.actionBarDefaultTitle)
        searchField.setHintTextColor(TgTheme.actionBarDefaultSubtitle)
        for (i in 0 until rightContainer.childCount) {
            (rightContainer.getChildAt(i) as? ImageView)?.colorFilter =
                PorterDuffColorFilter(TgTheme.actionBarDefaultIcon, PorterDuff.Mode.SRC_IN)
        }
    }

    fun setLeftMenu(onClick: () -> Unit) {
        baseLeftDrawable = TgMenuDrawable()
        if (!isSearchOpen) leftBtn.setImageDrawable(baseLeftDrawable)
        onLeftClick = onClick
    }

    fun setLeftBack(onClick: () -> Unit) {
        baseLeftDrawable = TgBackDrawable(false)
        if (!isSearchOpen) leftBtn.setImageDrawable(baseLeftDrawable)
        onLeftClick = onClick
    }

    fun setTitle(title: String, verified: Boolean = false) {
        titleText.text = title
        verifiedBadge.visibility = if (verified) View.VISIBLE else View.GONE
    }

    fun setSubtitle(sub: String?, isOnlineOrTyping: Boolean = false) {
        if (sub.isNullOrBlank()) {
            subtitleText.visibility = View.GONE
            titleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        } else {
            subtitleText.visibility = View.VISIBLE
            subtitleText.text = sub
            subtitleText.setTextColor(if (isOnlineOrTyping) TgTheme.windowBackgroundWhiteBlueText else TgTheme.actionBarDefaultSubtitle)
            titleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        }
    }

    fun setAvatar(url: String?, name: String, key: String, onClick: (() -> Unit)? = null) {
        avatarView.visibility = View.VISIBLE
        val fallback = TgAvatarDrawable(name, key)
        if (!url.isNullOrBlank()) {
            avatarView.load(url) {
                crossfade(true)
                transformations(CircleCropTransformation())
                placeholder(fallback)
                error(fallback)
            }
        } else {
            avatarView.setImageDrawable(fallback)
        }
        avatarView.setOnClickListener { onClick?.invoke() }
        titleContainer.setOnClickListener { onClick?.invoke() }
    }

    fun clearActions() {
        rightContainer.removeAllViews()
    }

    fun addAction(resId: Int, contentDesc: String, onClick: (View) -> Unit): ImageView {
        val iv = ImageView(context).apply {
            setImageDrawable(ContextCompat.getDrawable(context, resId)?.mutate())
            colorFilter = PorterDuffColorFilter(TgTheme.actionBarDefaultIcon, PorterDuff.Mode.SRC_IN)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = contentDesc
            background = TgTheme.createSelectorDrawable(maskType = 1)
            setOnClickListener { onClick(this) }
        }
        rightContainer.addView(iv, LinearLayout.LayoutParams(TgTheme.dp(48f), TgTheme.dp(56f)))
        return iv
    }

    fun enableSearch(onChange: (String) -> Unit) {
        onSearchChange = onChange
        addAction(R.drawable.msg_search, "Search") { _ ->
            if (isSearchOpen) {
                if (searchField.text.isNotEmpty()) searchField.setText("") else closeSearch()
            } else {
                openSearch()
            }
        }
    }

    fun openSearch() {
        isSearchOpen = true
        titleContainer.visibility = View.GONE
        searchField.visibility = View.VISIBLE
        leftBtn.setImageDrawable(TgBackDrawable(false))
        searchField.requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(searchField, InputMethodManager.SHOW_IMPLICIT)
    }

    fun closeSearch() {
        if (!isSearchOpen) return
        isSearchOpen = false
        searchField.setText("")
        searchField.visibility = View.GONE
        titleContainer.visibility = View.VISIBLE
        leftBtn.setImageDrawable(baseLeftDrawable)
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(searchField.windowToken, 0)
        onSearchChange?.invoke("")
    }

    companion object {
        fun getStatusBarHeight(ctx: Context): Int {
            val resId = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
            return if (resId > 0) ctx.resources.getDimensionPixelSize(resId) else TgTheme.dp(24f)
        }
    }
}
