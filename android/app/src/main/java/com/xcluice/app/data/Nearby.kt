package com.xcluice.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Phone-to-phone text chat over Bluetooth and Wi-Fi (Google Nearby Connections). No internet needed. */
object NearbyChat {
    enum class Link { FOUND, CONNECTING, ASKING, CONNECTED }

    data class Peer(val endpoint: String, val key: String, val link: Link, val code: String = "") {
        val name: String get() = key.substringBeforeLast('#').ifBlank { "Phone" }
    }

    data class Msg(val id: String, val text: String, val mine: Boolean, val at: Long, val sent: Boolean)

    const val MAX_TEXT = 2000
    private const val SERVICE = "com.xcluice.app.nearby"

    val peers = mutableStateMapOf<String, Peer>()
    val history = mutableStateMapOf<String, List<Msg>>()
    var running by mutableStateOf(false)
        private set
    var problem by mutableStateOf<String?>(null)
        private set

    private var client: ConnectionsClient? = null
    private lateinit var store: SharedPreferences
    private var me = ""
    private val inFlight = HashMap<Long, Pair<String, String>>() // payload id -> peer key, message id

    fun start(ctx: Context, displayName: String) {
        if (running) return
        val app = ctx.applicationContext
        store = app.getSharedPreferences("nearby", Context.MODE_PRIVATE)
        val install = store.getString("id", null)
            ?: UUID.randomUUID().toString().take(6).also { store.edit().putString("id", it).apply() }
        me = displayName.replace("#", "").take(30) + "#" + install
        val c = Nearby.getConnectionsClient(app)
        client = c
        running = true
        problem = null
        val strategy = Strategy.P2P_CLUSTER
        c.startAdvertising(me, SERVICE, lifecycle, AdvertisingOptions.Builder().setStrategy(strategy).build())
            .addOnFailureListener { fail(it) }
        c.startDiscovery(SERVICE, discovery, DiscoveryOptions.Builder().setStrategy(strategy).build())
            .addOnFailureListener { fail(it) }
    }

    fun stop() {
        if (!running) return
        running = false
        client?.stopAdvertising()
        client?.stopDiscovery()
        client?.stopAllEndpoints()
        peers.clear()
        inFlight.clear()
    }

    private fun fail(e: Exception) {
        problem = "Couldn't start. Turn on Bluetooth, Wi-Fi and Location, then try again. (${e.message})"
    }

    private fun load(key: String) {
        if (key in history) return
        val a = runCatching { JSONArray(store.getString("h_$key", "[]")) }.getOrDefault(JSONArray())
        history[key] = (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Msg(o.getString("i"), o.getString("t"), o.getBoolean("m"), o.getLong("a"), o.getBoolean("s"))
        }
    }

    private fun save(key: String, list: List<Msg>) {
        val keep = list.takeLast(200)
        history[key] = keep
        val a = JSONArray()
        keep.forEach { a.put(JSONObject().put("i", it.id).put("t", it.text).put("m", it.mine).put("a", it.at).put("s", it.sent)) }
        store.edit().putString("h_$key", a.toString()).apply()
    }

    fun connect(endpoint: String) {
        val p = peers[endpoint] ?: return
        peers[endpoint] = p.copy(link = Link.CONNECTING)
        client?.requestConnection(me, endpoint, lifecycle)
            ?.addOnFailureListener { peers[endpoint]?.let { peers[endpoint] = it.copy(link = Link.FOUND) } }
    }

    fun answer(endpoint: String, accept: Boolean) {
        val p = peers[endpoint] ?: return
        if (accept) {
            peers[endpoint] = p.copy(link = Link.CONNECTING)
            client?.acceptConnection(endpoint, payloads)
        } else {
            peers.remove(endpoint)
            client?.rejectConnection(endpoint)
        }
    }

    fun send(endpoint: String, text: String) {
        val p = peers[endpoint] ?: return
        val body = text.trim().take(MAX_TEXT)
        if (body.isEmpty() || p.link != Link.CONNECTED) return
        val id = UUID.randomUUID().toString()
        val payload = Payload.fromBytes(JSONObject().put("t", body).toString().toByteArray())
        load(p.key)
        save(p.key, history[p.key].orEmpty() + Msg(id, body, true, System.currentTimeMillis(), false))
        inFlight[payload.id] = p.key to id
        client?.sendPayload(endpoint, payload)
    }

    private val discovery = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpoint: String, info: DiscoveredEndpointInfo) {
            if (info.endpointName == me || endpoint in peers) return
            load(info.endpointName)
            peers[endpoint] = Peer(endpoint, info.endpointName, Link.FOUND)
        }

        override fun onEndpointLost(endpoint: String) {
            if (peers[endpoint]?.link == Link.FOUND) peers.remove(endpoint)
        }
    }

    private val lifecycle = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpoint: String, info: ConnectionInfo) {
            load(info.endpointName)
            // Both phones show the same code, so people can check who they are accepting.
            peers[endpoint] = Peer(endpoint, info.endpointName, Link.ASKING, info.authenticationDigits)
        }

        override fun onConnectionResult(endpoint: String, result: ConnectionResolution) {
            val p = peers[endpoint] ?: return
            peers[endpoint] = p.copy(link = if (result.status.isSuccess) Link.CONNECTED else Link.FOUND)
        }

        override fun onDisconnected(endpoint: String) {
            peers.remove(endpoint)
        }
    }

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(endpoint: String, payload: Payload) {
            val p = peers[endpoint] ?: return
            val bytes = payload.asBytes() ?: return
            val text = runCatching { JSONObject(String(bytes)).getString("t") }.getOrNull()?.take(MAX_TEXT) ?: return
            load(p.key)
            save(p.key, history[p.key].orEmpty() + Msg(UUID.randomUUID().toString(), text, false, System.currentTimeMillis(), true))
        }

        override fun onPayloadTransferUpdate(endpoint: String, update: PayloadTransferUpdate) {
            if (update.status != PayloadTransferUpdate.Status.SUCCESS) return
            val (key, id) = inFlight.remove(update.payloadId) ?: return
            save(key, history[key].orEmpty().map { if (it.id == id) it.copy(sent = true) else it })
        }
    }
}
