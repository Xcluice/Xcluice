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

/** Minimal Supabase Realtime (Phoenix) client for typing broadcasts and chat_messages/chat_reactions changes. */
class Realtime(private val onTyping: (fromUid: String, toUid: String) -> Unit, private val onChange: (table: String) -> Unit = {}) {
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
                            .put(JSONObject().put("event", "*").put("schema", "public").put("table", "chat_reactions"))))
                if (accessToken != null) cfg.put("access_token", accessToken)
                val msg = JSONObject().put("topic", topic).put("event", "phx_join")
                    .put("payload", cfg).put("ref", "1").put("join_ref", "1")
                webSocket.send(msg.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val o = JSONObject(text)
                    if (o.optString("event") == "postgres_changes") {
                        val tbl = o.optJSONObject("payload")?.optJSONObject("data")?.optString("table") ?: ""
                        if (tbl.isNotEmpty()) onChange(tbl)
                    }
                    if (o.optString("event") == "broadcast") {
                        val p = o.optJSONObject("payload") ?: return
                        if (p.optString("event") == "typing") {
                            val d = p.optJSONObject("payload") ?: return
                            onTyping(d.optString("uid"), d.optString("to_uid"))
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
}
