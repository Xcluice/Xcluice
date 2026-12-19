package com.xcluice.app.tg

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.widget.EditText
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.transform.CircleCropTransformation
import com.xcluice.app.R
import com.xcluice.app.data.ChatUser
import com.xcluice.app.state.App

class TgChatListView(ctx: Context) : FrameLayout(ctx) {

    interface Callbacks {
        fun onOpenChat(user: ChatUser)
        fun onOpenStories(queue: List<String>, idx: Int)
        fun onAddStory()
        fun onNewChat()
        fun onNavigateTab(tab: Int)
        fun onSignOut()
    }

    var callbacks: Callbacks? = null

    private val mainCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    val actionBar = TgActionBar(ctx)
    private val storyScroll = HorizontalScrollView(ctx).apply {
        isHorizontalScrollBarEnabled = false
        visibility = View.GONE
    }
    private val storyRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(TgTheme.dp(10f), TgTheme.dp(8f), TgTheme.dp(10f), TgTheme.dp(8f))
    }
    private val storyDivider = View(ctx)
    private val recycler = RecyclerView(ctx).apply {
        layoutManager = LinearLayoutManager(ctx)
        clipToPadding = false
        setPadding(0, 0, 0, TgTheme.dp(92f))
        itemAnimator = null
    }
    private val emptyView = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(TgTheme.dp(32f), TgTheme.dp(48f), TgTheme.dp(32f), TgTheme.dp(96f))
    }
    private val emptyTitle = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER
    }
    private val emptySub = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        gravity = Gravity.CENTER
    }
    private val fab = FrameLayout(ctx).apply {
        elevation = TgTheme.dpf(6f)
        isClickable = true
        isFocusable = true
    }
    private val fabIcon = ImageView(ctx).apply {
        setImageResource(R.drawable.floating_pencil)
        colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        scaleType = ImageView.ScaleType.CENTER
    }

    private val drawerScrim = View(ctx).apply {
        setBackgroundColor(0x99000000.toInt())
        visibility = View.GONE
        alpha = 0f
    }
    private val drawerPanel = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        elevation = TgTheme.dpf(16f)
    }
    private val drawerHeader = FrameLayout(ctx)
    private val drawerAvatar = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    private val drawerName = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(Color.WHITE)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val drawerHandle = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val drawerThemeBtn = ImageView(ctx).apply {
        setImageResource(R.drawable.msg_theme)
        colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        scaleType = ImageView.ScaleType.CENTER
        background = TgTheme.createSelectorDrawable(maskType = 1)
    }
    private val drawerMenuList = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

    var isDrawerOpen = false
        private set

    private var searchQuery = ""
    private val searchWrap = FrameLayout(ctx)
    private val searchIcon = ImageView(ctx).apply { setImageResource(R.drawable.msg_search) }
    private val searchEdit = EditText(ctx).apply {
        hint = "Search Chats"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        maxLines = 1; isSingleLine = true
        setPadding(TgTheme.dp(54f), 0, TgTheme.dp(16f), 0)
        imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
    }
    private var allItems: List<Pair<TgDialogCell.Model, ChatUser>> = emptyList()
    private val adapter = DialogAdapter()

    init {
        actionBar.setTitle("Xcluice")
        actionBar.setLeftMenu { openDrawer() }
        mainCol.addView(actionBar, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        // permanent rounded search pill under the title (Telegram "Search Chats")
        searchWrap.addView(searchEdit, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, TgTheme.dp(46f)).apply { gravity = Gravity.CENTER_VERTICAL })
        searchWrap.addView(searchIcon, FrameLayout.LayoutParams(TgTheme.dp(22f), TgTheme.dp(22f), Gravity.CENTER_VERTICAL or Gravity.START).apply { marginStart = TgTheme.dp(16f) })
        searchEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { searchQuery = s?.toString() ?: ""; applyFilter() }
            override fun afterTextChanged(s: Editable?) {}
        })
        mainCol.addView(searchWrap, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, TgTheme.dp(56f)).apply {
            marginStart = TgTheme.dp(10f); marginEnd = TgTheme.dp(10f)
        })

        storyScroll.addView(storyRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        mainCol.addView(storyScroll, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        mainCol.addView(storyDivider, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, maxOf(1, TgTheme.dp(0.5f))))

        val listBox = FrameLayout(ctx)
        recycler.adapter = adapter
        listBox.addView(recycler, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        emptyView.addView(emptyTitle)
        emptyView.addView(emptySub, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = TgTheme.dp(6f)
        })
        listBox.addView(emptyView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        mainCol.addView(listBox, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        addView(mainCol, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        fab.addView(fabIcon, LayoutParams(TgTheme.dp(24f), TgTheme.dp(24f), Gravity.CENTER))
        fab.setOnClickListener { callbacks?.onNewChat() }
        addView(fab, LayoutParams(TgTheme.dp(56f), TgTheme.dp(56f), Gravity.BOTTOM or Gravity.END).apply {
            marginEnd = TgTheme.dp(16f)
            bottomMargin = TgTheme.dp(88f)
        })

        drawerScrim.setOnClickListener { closeDrawer() }
        addView(drawerScrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        buildDrawer()
        val drawerW = TgTheme.dp(300f)
        addView(drawerPanel, LayoutParams(drawerW, LayoutParams.MATCH_PARENT, Gravity.START))

        applyTheme()
    }

    private fun buildDrawer() {
        val statusH = TgActionBar.getStatusBarHeight(context)
        drawerHeader.setPadding(TgTheme.dp(16f), statusH + TgTheme.dp(16f), TgTheme.dp(12f), TgTheme.dp(14f))

        val headerInner = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(drawerAvatar, LinearLayout.LayoutParams(TgTheme.dp(60f), TgTheme.dp(60f)))
        topRow.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        drawerThemeBtn.setOnClickListener {
            TgTheme.toggleMode(context)
            applyTheme()
        }
        topRow.addView(drawerThemeBtn, LinearLayout.LayoutParams(TgTheme.dp(42f), TgTheme.dp(42f)))
        headerInner.addView(topRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        headerInner.addView(drawerName, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = TgTheme.dp(14f)
        })
        headerInner.addView(drawerHandle, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = TgTheme.dp(2f)
        })
        drawerHeader.addView(headerInner, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        drawerPanel.addView(drawerHeader, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        drawerPanel.addView(drawerMenuList, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = TgTheme.dp(8f)
        })
        rebuildDrawerItems()
    }

    private fun rebuildDrawerItems() {
        drawerMenuList.removeAllViews()
        addDrawerItem(R.drawable.msg_contacts, "New Message") { closeDrawer(); callbacks?.onNewChat() }
        addDrawerItem(R.drawable.msg_channel, "Feed Channel") { closeDrawer(); callbacks?.onNavigateTab(0) }
        addDrawerItem(R.drawable.msg_stories_add, "Post Story") { closeDrawer(); callbacks?.onAddStory() }
        addDrawerItem(R.drawable.msg_settings, "Settings") { closeDrawer(); callbacks?.onNavigateTab(2) }
        addDrawerItem(R.drawable.msg_theme, if (TgTheme.isNight) "Switch to Dark Blue" else "Switch to Night") {
            TgTheme.toggleMode(context)
            applyTheme()
            rebuildDrawerItems()
        }
        val sep = View(context).apply { setBackgroundColor(TgTheme.divider) }
        drawerMenuList.addView(sep, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, maxOf(1, TgTheme.dp(0.5f))).apply {
            topMargin = TgTheme.dp(8f)
            bottomMargin = TgTheme.dp(8f)
        })
        addDrawerItem(R.drawable.msg_leave, "Sign Out", isDanger = true) { closeDrawer(); callbacks?.onSignOut() }
    }

    private fun addDrawerItem(iconRes: Int, label: String, isDanger: Boolean = false, onClick: () -> Unit) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(TgTheme.dp(18f), 0, TgTheme.dp(18f), 0)
            background = TgTheme.createSelectorDrawable(maskType = 2)
            setOnClickListener { onClick() }
        }
        val iv = ImageView(context).apply {
            setImageResource(iconRes)
            colorFilter = PorterDuffColorFilter(if (isDanger) TgTheme.textRed else TgTheme.chatsMenuItemIcon, PorterDuff.Mode.SRC_IN)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
        val tv = TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (isDanger) TgTheme.textRed else TgTheme.chatsMenuItemText)
        }
        row.addView(iv, LinearLayout.LayoutParams(TgTheme.dp(24f), TgTheme.dp(24f)))
        row.addView(tv, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            marginStart = TgTheme.dp(24f)
        })
        drawerMenuList.addView(row, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, TgTheme.dp(48f)))
    }

    fun openDrawer() {
        if (isDrawerOpen) return
        isDrawerOpen = true
        updateDrawerUser()
        drawerScrim.visibility = View.VISIBLE
        drawerPanel.visibility = View.VISIBLE
        val w = TgTheme.dpf(300f)
        drawerPanel.translationX = -w
        drawerScrim.alpha = 0f
        drawerScrim.animate().alpha(1f).setDuration(220).start()
        drawerPanel.animate().translationX(0f).setDuration(240).start()
    }

    fun closeDrawer() {
        if (!isDrawerOpen) return
        isDrawerOpen = false
        val w = TgTheme.dpf(300f)
        drawerScrim.animate().alpha(0f).setDuration(180).setListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) { drawerScrim.visibility = View.GONE }
        }).start()
        drawerPanel.animate().translationX(-w).setDuration(200).setListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) { drawerPanel.visibility = View.GONE }
        }).start()
    }

    private fun updateDrawerUser() {
        val me = App.user
        val name = me?.displayName?.ifBlank { me.username } ?: "Guest"
        drawerName.text = name
        drawerHandle.text = if (me != null) "@${me.username}" else "Tap Settings to sign in"
        val fallback = TgAvatarDrawable(name, me?.id ?: "guest")
        if (!me?.avatarUrl.isNullOrBlank()) {
            drawerAvatar.load(me?.avatarUrl) {
                crossfade(true)
                transformations(CircleCropTransformation())
                placeholder(fallback)
                error(fallback)
            }
        } else {
            drawerAvatar.setImageDrawable(fallback)
        }
    }

    fun applyTheme() {
        setBackgroundColor(TgTheme.windowBackgroundWhite)
        actionBar.applyTheme()
        actionBar.setBackgroundColor(TgTheme.windowBackgroundWhite)
        searchEdit.background = GradientDrawable().apply { cornerRadius = TgTheme.dpf(23f); setColor(0xFF262628.toInt()) }
        searchEdit.setTextColor(Color.WHITE)
        searchEdit.setHintTextColor(TgTheme.chatsMessage)
        searchIcon.colorFilter = PorterDuffColorFilter(0xFF8B8D8F.toInt(), PorterDuff.Mode.SRC_IN)
        storyScroll.setBackgroundColor(TgTheme.windowBackgroundWhite)
        storyDivider.setBackgroundColor(TgTheme.divider)
        emptyTitle.setTextColor(TgTheme.chatsName)
        emptySub.setTextColor(TgTheme.chatsMessage)
        fab.background = TgTheme.createCircleDrawable(TgTheme.chatsActionBackground)
        drawerPanel.setBackgroundColor(TgTheme.chatsMenuBackground)
        drawerHeader.setBackgroundColor(TgTheme.chatsMenuHeader)
        drawerHandle.setTextColor(TgTheme.actionBarDefaultSubtitle)
        rebuildDrawerItems()
        recycler.invalidate()
        for (i in 0 until recycler.childCount) recycler.getChildAt(i).invalidate()
    }

    fun updateData(
        items: List<Pair<TgDialogCell.Model, ChatUser>>,
        storyQueue: List<String>,
        myUid: String?
    ) {
        allItems = items
        applyFilter()
        updateStoryTray(storyQueue, myUid)
        updateDrawerUser()
    }

    private fun applyFilter() {
        val q = searchQuery.trim().lowercase()
        val shown = if (q.isEmpty()) allItems else allItems.filter { (m, u) ->
            m.name.lowercase().contains(q) || m.preview.lowercase().contains(q) || u.email.lowercase().contains(q)
        }
        adapter.submit(shown)
        if (shown.isEmpty()) {
            emptyView.visibility = View.VISIBLE
            emptyTitle.text = if (q.isEmpty()) "No chats yet" else "No results"
            emptySub.text = if (q.isEmpty()) "Tap the pencil button to start messaging" else "Try a different search"
        } else {
            emptyView.visibility = View.GONE
        }
    }

    private fun updateStoryTray(queue: List<String>, myUid: String?) {
        if (queue.isEmpty() && myUid == null) {
            storyScroll.visibility = View.GONE
            storyDivider.visibility = View.GONE
            return
        }
        storyScroll.visibility = View.VISIBLE
        storyDivider.visibility = View.VISIBLE
        storyRow.removeAllViews()

        if (myUid != null) {
            val me = App.user
            val hasMine = App.storiesOf(myUid).isNotEmpty()
            val cell = buildStoryItem(
                name = "My Story",
                uid = myUid,
                photo = me?.avatarUrl,
                hasRing = hasMine,
                unseen = App.hasUnseen(myUid),
                isAdd = !hasMine
            ) {
                if (hasMine) {
                    val idx = queue.indexOf(myUid).coerceAtLeast(0)
                    callbacks?.onOpenStories(queue, idx)
                } else {
                    callbacks?.onAddStory()
                }
            }
            storyRow.addView(cell)
        }

        queue.forEachIndexed { idx, uid ->
            if (uid == myUid) return@forEachIndexed
            val cu = App.chatUsers.firstOrNull { it.uid == uid }
            val pr = App.profiles.firstOrNull { it.id == uid }
            val name = cu?.name ?: pr?.name ?: "User"
            val photo = cu?.photo ?: pr?.photo
            val cell = buildStoryItem(
                name = name.substringBefore(" "),
                uid = uid,
                photo = photo,
                hasRing = true,
                unseen = App.hasUnseen(uid),
                isAdd = false
            ) {
                callbacks?.onOpenStories(queue, idx)
            }
            storyRow.addView(cell)
        }
    }

    private fun buildStoryItem(
        name: String,
        uid: String,
        photo: String?,
        hasRing: Boolean,
        unseen: Boolean,
        isAdd: Boolean,
        onClick: () -> Unit
    ): View {
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(TgTheme.dp(6f), 0, TgTheme.dp(6f), 0)
            setOnClickListener { onClick() }
        }
        val ringBox = FrameLayout(context)
        if (hasRing) {
            val ringBg = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (unseen) intArrayOf(TgTheme.storyRingStart, TgTheme.storyRingEnd)
                else intArrayOf(TgTheme.chatsUnreadCounterMuted, TgTheme.chatsUnreadCounterMuted)
            ).apply {
                shape = GradientDrawable.OVAL
            }
            ringBox.background = ringBg
            ringBox.setPadding(TgTheme.dp(2.5f), TgTheme.dp(2.5f), TgTheme.dp(2.5f), TgTheme.dp(2.5f))
        }
        val av = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val fallback = TgAvatarDrawable(name, uid)
        if (!photo.isNullOrBlank()) {
            av.load(photo) {
                crossfade(true)
                transformations(CircleCropTransformation())
                placeholder(fallback)
                error(fallback)
            }
        } else {
            av.setImageDrawable(fallback)
        }
        ringBox.addView(av, LayoutParams(TgTheme.dp(50f), TgTheme.dp(50f), Gravity.CENTER))
        if (isAdd) {
            val plus = ImageView(context).apply {
                setImageResource(R.drawable.msg_add)
                colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
                background = TgTheme.createCircleDrawable(TgTheme.chatMessagePanelSend)
                setPadding(TgTheme.dp(4f), TgTheme.dp(4f), TgTheme.dp(4f), TgTheme.dp(4f))
            }
            ringBox.addView(plus, LayoutParams(TgTheme.dp(18f), TgTheme.dp(18f), Gravity.BOTTOM or Gravity.END))
        }
        col.addView(ringBox, LinearLayout.LayoutParams(TgTheme.dp(56f), TgTheme.dp(56f)))

        val tv = TextView(context).apply {
            text = name
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(TgTheme.chatsName)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
        }
        col.addView(tv, LinearLayout.LayoutParams(TgTheme.dp(62f), LayoutParams.WRAP_CONTENT).apply {
            topMargin = TgTheme.dp(4f)
        })
        return col
    }

    private inner class DialogAdapter : RecyclerView.Adapter<DialogVH>() {
        private var data: List<Pair<TgDialogCell.Model, ChatUser>> = emptyList()

        fun submit(newList: List<Pair<TgDialogCell.Model, ChatUser>>) {
            data = newList
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DialogVH =
            DialogVH(TgDialogCell(parent.context))

        override fun onBindViewHolder(holder: DialogVH, position: Int) {
            val (model, user) = data[position]
            holder.cell.bind(model)
            holder.cell.setOnClickListener { callbacks?.onOpenChat(user) }
        }

        override fun getItemCount(): Int = data.size
    }

    private class DialogVH(val cell: TgDialogCell) : RecyclerView.ViewHolder(cell)
}
