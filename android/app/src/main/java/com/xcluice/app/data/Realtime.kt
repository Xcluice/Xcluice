package com.xcluice.app.data

import com.xcluice.app.state.App
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/** Minimal Supabase Realtime (Phoenix) client for instant chat broadcast, typing, block sync, and postgres_changes. */
class Realtime(
    private val onTyping: (fromUid: String, toUid: String) -> Unit,
    private val onChange: (table: String) -> Unit = {},
    private val onMessage: (Msg) -> Unit = {},
    private val onBlock: (fromUid: String, targetUid: String, blocked: Boolean) -> Unit = { _, _, _ -> }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var ws: WebSocket? = null
    private var job: Job? = null
    private val ref = AtomicInteger(1)
    @Volatile private var alive = false
    private val topic = "realtime:xc-typing"

    private fun nextRef(): String = ref.incrementAndGet().toString()

    fun start(accessToken: String?) {
        stop()
        alive = true
        job = scope.launch {
            var backoff = 2000L
            while (isActive && alive) {
                if (!App.foreground) { delay(2000); continue }
                val opened = connect(Api.token ?: accessToken)
                backoff = if (opened) 2000L else (backoff * 2).coerceAtMost(20_000L)
                delay(backoff)
            }
        }
    }

    fun stop() {
        alive = false
        job?.cancel(); job = null
        runCatching { ws?.close(1000, "bye") }
        ws = null
    }

    private fun parseRecord(o: JSONObject, temp: Boolean = false): Msg? {
        val uid = o.str("uid") ?: return null
        val text = o.str("text") ?: return null
        val created = o.str("created_at") ?: java.time.Instant.now().toString()
        val ms = parseMs(created).let { if (it > 0L) it else System.currentTimeMillis() }
        return Msg(
            id = o.optLong("id", 0L),
            uid = uid,
            name = o.str("name") ?: "",
            text = text,
            toUid = o.str("to_uid"),
            replyTo = if (o.isNull("reply_to")) null else o.optLong("reply_to"),
            createdAt = created,
            createdMs = ms,
            temp = temp
        )
    }

    private suspend fun connect(accessToken: String?): Boolean {
        val url = "wss://wwtuuhugmgvopmlrgery.supabase.co/realtime/v1/websocket?apikey=${Cfg.KEY}&vsn=1.0.0"
        val closed = kotlinx.coroutines.CompletableDeferred<Unit>()
        var opened = false
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened = true
                val cfg = JSONObject()
                    .put("config", JSONObject()
                        .put("broadcast", JSONObject().put("self", false))
                        .put("presence", JSONObject().put("key", ""))
                        .put("postgres_changes", org.json.JSONArray()
                            .put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "chat_messages"))
                            .put(JSONObject().put("event", "*").put("schema", "public").put("table", "chat_reactions"))
                            .put(JSONObject().put("event", "*").put("schema", "public").put("table", "chat_blocks"))))
                if (accessToken != null) cfg.put("access_token", accessToken)
                val msg = JSONObject().put("topic", topic).put("event", "phx_join")
                    .put("payload", cfg).put("ref", "1").put("join_ref", "1")
                webSocket.send(msg.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val o = JSONObject(text)
                    val ev = o.optString("event")
                    if (ev == "postgres_changes") {
                        val data = o.optJSONObject("payload")?.optJSONObject("data") ?: return
                        val tbl = data.optString("table")
                        if (tbl == "chat_messages") {
                            val rec = data.optJSONObject("record")
                            val parsed = rec?.let { parseRecord(it, temp = false) }
                            if (parsed != null && parsed.id > 0L) onMessage(parsed)
                            else onChange(tbl)
                        } else if (tbl.isNotEmpty()) {
                            onChange(tbl)
                        }
                    } else if (ev == "broadcast") {
                        val p = o.optJSONObject("payload") ?: return
                        val bev = p.optString("event")
                        val d = p.optJSONObject("payload") ?: return
                        if (bev == "typing") {
                            onTyping(d.optString("uid"), d.optString("to_uid"))
                        } else if (bev == "chat_msg") {
                            val id = d.optLong("id", 0L)
                            parseRecord(d, temp = id <= 0L)?.let { onMessage(it) }
                        } else if (bev == "block_update") {
                            onBlock(d.optString("uid"), d.optString("target"), d.optBoolean("blocked", true))
                        }
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { closed.complete(Unit) }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { closed.complete(Unit) }
        }
        val sock = Api.http.newWebSocket(Request.Builder().url(url).build(), listener)
        ws = sock
        val hb = scope.launch {
            while (isActive) {
                delay(25000)
                val m = JSONObject().put("topic", "phoenix").put("event", "heartbeat")
                    .put("payload", JSONObject()).put("ref", nextRef())
                sock.send(m.toString())
            }
        }
        val renew = scope.launch { delay(50 * 60_000L); runCatching { sock.close(1000, "renew") }; closed.complete(Unit) }
        try {
            closed.await()
        } finally {
            renew.cancel()
            hb.cancel()
            runCatching { sock.close(1000, "done") }
            if (ws === sock) ws = null
        }
        return opened
    }

    fun sendTyping(fromUid: String, toUid: String) {
        val inner = JSONObject().put("type", "broadcast").put("event", "typing")
            .put("payload", JSONObject().put("uid", fromUid).put("to_uid", toUid))
        val m = JSONObject().put("topic", topic).put("event", "broadcast")
            .put("payload", inner).put("ref", nextRef())
        runCatching { ws?.send(m.toString()) }
    }

    fun sendBlockUpdate(fromUid: String, targetUid: String, blocked: Boolean) {
        val inner = JSONObject().put("type", "broadcast").put("event", "block_update")
            .put("payload", JSONObject().put("uid", fromUid).put("target", targetUid).put("blocked", blocked))
        val m = JSONObject().put("topic", topic).put("event", "broadcast")
            .put("payload", inner).put("ref", nextRef())
        runCatching { ws?.send(m.toString()) }
    }

    /** Push a chat message immediately over the open WebSocket so the peer sees it in ~50-100ms. */
    fun sendChatBroadcast(msg: Msg) {
        val payload = JSONObject()
            .put("id", if (msg.temp) 0L else msg.id)
            .put("uid", msg.uid)
            .put("name", msg.name)
            .put("text", msg.text)
            .put("to_uid", msg.toUid ?: JSONObject.NULL)
            .put("reply_to", msg.replyTo ?: JSONObject.NULL)
            .put("created_at", msg.createdAt)
        val inner = JSONObject().put("type", "broadcast").put("event", "chat_msg").put("payload", payload)
        val m = JSONObject().put("topic", topic).put("event", "broadcast")
            .put("payload", inner).put("ref", nextRef())
        runCatching { ws?.send(m.toString()) }
    }
}
