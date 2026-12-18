package com.xcluice.app.tg

import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.xcluice.app.R
import com.xcluice.app.data.ChatUser
import com.xcluice.app.data.Msg
import com.xcluice.app.data.Reaction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class TgChatView(ctx: Context) : FrameLayout(ctx) {

    interface Callbacks {
        fun onBack()
        fun onOpenPeerProfile()
        fun onToggleBlock()
        fun onMessageLongPress(m: Msg)
        fun onMessageReply(m: Msg)
        fun onOpenImage(url: String)
        fun onToggleAudio(m: Msg)
        fun onReact(m: Msg, emoji: String)
    }

    var callbacks: Callbacks? = null

    private val wallpaper = TgChatWallpaperView(ctx)
    private val mainCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    val actionBar = TgActionBar(ctx)
    private val listBox = FrameLayout(ctx)
    private val layoutManager = LinearLayoutManager(ctx).apply { stackFromEnd = true }
    private val recycler = RecyclerView(ctx).apply {
        layoutManager = this@TgChatView.layoutManager
        clipToPadding = false
        setPadding(0, TgTheme.dp(8f), 0, TgTheme.dp(8f))
        itemAnimator = null
    }
    private val goDownBtn = FrameLayout(ctx).apply {
        elevation = TgTheme.dpf(4f)
        visibility = View.GONE
        isClickable = true
        isFocusable = true
    }
    private val goDownIcon = ImageView(ctx).apply {
        setImageResource(R.drawable.msg_go_down)
        scaleType = ImageView.ScaleType.CENTER
    }
    val enterView = TgChatActivityEnterView(ctx)

    private var isPeerBlocked = false
    private val adapter = ChatAdapter()
    private var lastCount = 0

    init {
        addView(wallpaper, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        actionBar.setLeftBack { callbacks?.onBack() }
        actionBar.addAction(R.drawable.ic_ab_other, "More") { anchor ->
            val pop = PopupMenu(context, anchor)
            pop.menu.add(0, 1, 0, "View Profile")
            pop.menu.add(0, 2, 1, if (isPeerBlocked) "Unblock User" else "Block User")
            pop.menu.add(0, 3, 2, if (TgTheme.isNight) "Dark Blue Theme" else "Night Theme")
            pop.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> callbacks?.onOpenPeerProfile()
                    2 -> callbacks?.onToggleBlock()
                    3 -> { TgTheme.toggleMode(context); applyTheme() }
                }
                true
            }
            pop.show()
        }
        mainCol.addView(actionBar, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        recycler.adapter = adapter
        recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                val lastVisible = layoutManager.findLastVisibleItemPosition()
                val total = adapter.itemCount
                goDownBtn.visibility = if (total > 0 && lastVisible < total - 3) View.VISIBLE else View.GONE
            }
        })
        listBox.addView(recycler, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        goDownBtn.addView(goDownIcon, LayoutParams(TgTheme.dp(22f), TgTheme.dp(22f), Gravity.CENTER))
        goDownBtn.setOnClickListener {
            if (adapter.itemCount > 0) recycler.smoothScrollToPosition(adapter.itemCount - 1)
        }
        listBox.addView(goDownBtn, LayoutParams(TgTheme.dp(42f), TgTheme.dp(42f), Gravity.BOTTOM or Gravity.END).apply {
            marginEnd = TgTheme.dp(12f)
            bottomMargin = TgTheme.dp(12f)
        })

        mainCol.addView(listBox, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        mainCol.addView(enterView, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        addView(mainCol, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        applyTheme()
    }

    fun applyTheme() {
        wallpaper.invalidate()
        actionBar.applyTheme()
        enterView.applyTheme()
        goDownBtn.background = TgTheme.createCircleDrawable(TgTheme.chatGoDownButton)
        goDownIcon.colorFilter = PorterDuffColorFilter(TgTheme.actionBarDefaultIcon, PorterDuff.Mode.SRC_IN)
        adapter.notifyDataSetChanged()
    }

    fun bindPeer(
        peer: ChatUser,
        verified: Boolean,
        subtitle: String,
        isOnlineOrTyping: Boolean,
        blocked: Boolean
    ) {
        isPeerBlocked = blocked
        actionBar.setTitle(peer.name, verified)
        actionBar.setSubtitle(subtitle, isOnlineOrTyping)
        actionBar.setAvatar(peer.photo, peer.name, peer.uid) { callbacks?.onOpenPeerProfile() }
    }

    fun updateMessages(
        msgs: List<Msg>,
        myUid: String,
        peerReadMs: Long,
        allReactions: List<Reaction>,
        playingAudioId: Long?
    ) {
        val byId = msgs.associateBy { it.id }
        val reactMap = allReactions.groupBy { it.messageId }
        val rows = ArrayList<Row>(msgs.size + 8)
        var lastDay = ""
        val dayFmt = SimpleDateFormat("MMMM d", Locale.getDefault())
        val today = dayKey(System.currentTimeMillis())
        val yesterday = dayKey(System.currentTimeMillis() - 86_400_000L)

        msgs.forEachIndexed { idx, m ->
            val dk = dayKey(m.createdMs)
            if (dk != lastDay) {
                lastDay = dk
                val label = when (dk) {
                    today -> "Today"
                    yesterday -> "Yesterday"
                    else -> if (m.createdMs > 0L) dayFmt.format(Date(m.createdMs)) else ""
                }
                if (label.isNotEmpty()) rows.add(Row.DateHeader(label))
            }
            val next = msgs.getOrNull(idx + 1)
            val isOut = m.uid == myUid
            val hasTail = next == null || next.uid != m.uid || dayKey(next.createdMs) != dk || (next.createdMs - m.createdMs) > 300_000L
            val isRead = isOut && !m.temp && m.createdMs <= peerReadMs
            val replyMsg = m.replyTo?.let { byId[it] }
            rows.add(Row.Message(m, isOut, hasTail, isRead, replyMsg, reactMap[m.id].orEmpty(), playingAudioId))
        }

        val wasAtBottom = lastCount == 0 || layoutManager.findLastVisibleItemPosition() >= lastCount - 2
        val grew = rows.size > lastCount
        lastCount = rows.size
        adapter.submit(rows)
        if (rows.isNotEmpty() && (wasAtBottom || grew)) {
            recycler.scrollToPosition(rows.size - 1)
        }
    }

    private fun dayKey(ms: Long): String {
        if (ms <= 0L) return ""
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}"
    }

    private sealed class Row {
        data class DateHeader(val label: String) : Row()
        data class Message(
            val msg: Msg,
            val isOut: Boolean,
            val hasTail: Boolean,
            val isRead: Boolean,
            val replyMsg: Msg?,
            val reactions: List<Reaction>,
            val playingAudioId: Long?
        ) : Row()
    }

    private inner class ChatAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private var rows: List<Row> = emptyList()

        fun submit(newRows: List<Row>) {
            rows = newRows
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int = when (rows[position]) {
            is Row.DateHeader -> 0
            is Row.Message -> 1
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            return if (viewType == 0) {
                val box = FrameLayout(parent.context).apply {
                    layoutParams = RecyclerView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                    setPadding(0, TgTheme.dp(8f), 0, TgTheme.dp(6f))
                }
                val tv = TextView(parent.context).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(Color.WHITE)
                    setPadding(TgTheme.dp(12f), TgTheme.dp(4f), TgTheme.dp(12f), TgTheme.dp(4f))
                }
                box.addView(tv, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
                DateVH(box, tv)
            } else {
                val cell = TgChatMessageCell(parent.context).apply {
                    layoutParams = RecyclerView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                }
                MsgVH(cell)
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val r = rows[position]) {
                is Row.DateHeader -> {
                    val h = holder as DateVH
                    h.tv.text = r.label
                    h.tv.background = TgTheme.createRoundRectDrawable(TgTheme.dpf(14f), TgTheme.chatServiceBackground)
                }
                is Row.Message -> {
                    val h = holder as MsgVH
                    h.cell.bind(
                        msg = r.msg,
                        isOut = r.isOut,
                        hasTail = r.hasTail,
                        isRead = r.isRead,
                        replyMsg = r.replyMsg,
                        reactions = r.reactions,
                        playingAudioId = r.playingAudioId,
                        listener = object : TgChatMessageCell.Listener {
                            override fun onLongPress(m: Msg) { callbacks?.onMessageLongPress(m) }
                            override fun onReply(m: Msg) { callbacks?.onMessageReply(m) }
                            override fun onOpenImage(url: String) { callbacks?.onOpenImage(url) }
                            override fun onToggleAudio(m: Msg) { callbacks?.onToggleAudio(m) }
                            override fun onReact(m: Msg, emoji: String) { callbacks?.onReact(m, emoji) }
                        }
                    )
                }
            }
        }

        override fun getItemCount(): Int = rows.size
    }

    private class DateVH(v: View, val tv: TextView) : RecyclerView.ViewHolder(v)
    private class MsgVH(val cell: TgChatMessageCell) : RecyclerView.ViewHolder(cell)
}
