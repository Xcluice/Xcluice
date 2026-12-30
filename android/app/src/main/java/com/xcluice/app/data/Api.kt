package com.xcluice.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.buffer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class AuthRes(val ok: Boolean, val msg: String = "", val userId: String? = null)
data class ReleaseInfo(val build: Int, val notes: String)

fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k)

object Api {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .connectionPool(okhttp3.ConnectionPool(16, 10, TimeUnit.MINUTES))
        .dispatcher(okhttp3.Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = 20 })
        .build()

    private val JSON_T = "application/json".toMediaType()
    private val lock = Mutex()

    @Volatile var token: String? = null
    @Volatile var refreshToken: String? = null
    @Volatile var expiresAt: Long = 0L
    var onSession: (() -> Unit)? = null

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun req(path: String): Request.Builder {
        val b = Request.Builder().url(Cfg.SB + path).header("apikey", Cfg.KEY)
        token?.let { b.header("Authorization", "Bearer $it") }
        return b
    }

    private suspend fun refreshIfNeeded(force: Boolean = false) {
        val rt = refreshToken ?: return
        if (!force && System.currentTimeMillis() < expiresAt - 60_000) return
        lock.withLock {
            if (!force && System.currentTimeMillis() < expiresAt - 60_000) return
            val body = JSONObject().put("refresh_token", rt).toString().toRequestBody(JSON_T)
            val r = Request.Builder().url(Cfg.SB + "/auth/v1/token?grant_type=refresh_token")
                .header("apikey", Cfg.KEY).post(body).build()
            val res = withContext(Dispatchers.IO) {
                try { http.newCall(r).execute().use { it.code to (it.body?.string() ?: "") } }
                catch (e: Exception) { -1 to "" }
            }
            if (res.first in 200..299) { runCatching { applySession(JSONObject(res.second)) } }
            else if (res.first == 400 || res.first == 401) { token = null; refreshToken = null; onSession?.invoke() }
            Unit
        }
    }

    /** Refresh the access token ahead of time so sends never wait on a token round-trip. */
    suspend fun keepFresh() {
        if (refreshToken != null && System.currentTimeMillis() > expiresAt - 600_000) refreshIfNeeded(true)
    }

    private fun applySession(o: JSONObject) {
        token = o.str("access_token")
        refreshToken = o.str("refresh_token") ?: refreshToken
        val exp = o.optLong("expires_in", 3600)
        expiresAt = System.currentTimeMillis() + exp * 1000
        onSession?.invoke()
    }

    private suspend fun call(build: () -> Request.Builder): Pair<Int, String> {
        refreshIfNeeded()
        var res = run(build)
        if (res.first == 401 && refreshToken != null) {
            refreshIfNeeded(true)
            res = run(build)
        }
        return res
    }

    @Volatile var offline = false

    private suspend fun run(build: () -> Request.Builder): Pair<Int, String> = withContext(Dispatchers.IO) {
        try {
            http.newCall(build().build()).execute().use { offline = false; it.code to (it.body?.string() ?: "") }
        } catch (e: Exception) {
            offline = true
            -1 to ""
        }
    }

    private suspend fun getArr(path: String): JSONArray? {
        val (c, b) = call { req(path).get() }
        if (c !in 200..299) return null
        return try { JSONArray(b) } catch (e: Exception) { null }
    }

    private fun jsonBody(o: Any) = o.toString().toRequestBody(JSON_T)

    // ---------- auth ----------
    suspend fun signIn(email: String, pass: String): AuthRes {
        val body = JSONObject().put("email", email).put("password", pass)
        val r = Request.Builder().url(Cfg.SB + "/auth/v1/token?grant_type=password")
            .header("apikey", Cfg.KEY).post(jsonBody(body)).build()
        val res = withContext(Dispatchers.IO) {
            try { http.newCall(r).execute().use { it.code to (it.body?.string() ?: "") } }
            catch (e: Exception) { -1 to "" }
        }
        if (res.first == -1) return AuthRes(false, "No connection")
        if (res.first !in 200..299) return AuthRes(false, "Invalid credentials")
        val o = runCatching { JSONObject(res.second) }.getOrNull() ?: return AuthRes(false, "Unexpected server response")
        applySession(o)
        return AuthRes(true, "", o.optJSONObject("user")?.str("id"))
    }

    suspend fun signUp(email: String, pass: String, username: String, display: String): AuthRes {
        val body = JSONObject().put("email", email).put("password", pass)
            .put("data", JSONObject().put("username", username).put("display_name", display))
        val r = Request.Builder().url(Cfg.SB + "/auth/v1/signup")
            .header("apikey", Cfg.KEY).post(jsonBody(body)).build()
        val res = withContext(Dispatchers.IO) {
            try { http.newCall(r).execute().use { it.code to (it.body?.string() ?: "") } }
            catch (e: Exception) { -1 to "" }
        }
        if (res.first == -1) return AuthRes(false, "No connection")
        if (res.first !in 200..299) {
            val m = runCatching { JSONObject(res.second).let { it.str("msg") ?: it.str("error_description") ?: "" } }.getOrDefault("")
            return AuthRes(false, if (m.contains("already", true)) "Username already taken" else m.ifBlank { "Couldn't create account" })
        }
        val o = runCatching { JSONObject(res.second) }.getOrNull() ?: return AuthRes(false, "Unexpected server response")
        if (o.str("access_token") == null) return AuthRes(false, "Email confirmation is on for this project")
        applySession(o)
        return AuthRes(true, "", o.optJSONObject("user")?.str("id"))
    }

    fun clearSession() { token = null; refreshToken = null; expiresAt = 0L }

    suspend fun profile(id: String): User? {
        for (i in 0 until 4) {
            val a = getArr("/rest/v1/fosthub_users?id=eq.$id&select=id,username,email,display_name,role,avatar_url,verified")
                ?: return null
            if (a.length() > 0) {
                val o = a.getJSONObject(0)
                return User(
                    id = o.optString("id"),
                    username = o.str("username") ?: "",
                    email = o.str("email") ?: "",
                    displayName = o.str("display_name") ?: o.str("username") ?: "User",
                    avatarUrl = o.str("avatar_url"),
                    verified = o.optBoolean("verified", false),
                    role = o.str("role") ?: ""
                )
            }
            kotlinx.coroutines.delay(300)
        }
        return null
    }

    suspend fun updateAvatar(user: User, url: String) {
        call { req("/rest/v1/fosthub_users?id=eq.${user.id}").header("Content-Type", "application/json").patch(jsonBody(JSONObject().put("avatar_url", url))) }
        call { req("/rest/v1/homework?author_email=eq.${enc(user.email)}").patch(jsonBody(JSONObject().put("author_photo", url))) }
        call { req("/rest/v1/chat_users?uid=eq.${user.id}").patch(jsonBody(JSONObject().put("photo", url))) }
    }

    suspend fun verified(): Pair<Set<String>, Set<String>> {
        val ids = HashSet<String>(); val emails = HashSet<String>()
        getArr("/rest/v1/fosthub_users?select=id&verified=eq.true")?.let { a ->
            for (i in 0 until a.length()) ids.add(a.getJSONObject(i).optString("id"))
        }
        val (c, b) = call { req("/rest/v1/rpc/verified_post_emails").post(jsonBody(JSONObject())) }
        if (c in 200..299) runCatching {
            val a = JSONArray(b)
            for (i in 0 until a.length()) emails.add(a.optString(i).lowercase())
        }
        return ids to emails
    }

    // ---------- posts ----------
    fun parsePostsPublic(a: JSONArray): List<Post> = parsePosts(a)
    @Volatile var lastPostsRaw: String? = null
    private const val POST_COLS = "id,title,subject,file_url,author_name,author_email,author_photo,created_at,likes,taps,pinned,link_url,thumb_url"
    private fun parsePosts(a: JSONArray): List<Post> {
        val out = ArrayList<Post>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val created = o.str("created_at") ?: ""
            out.add(
                Post(
                    id = o.optLong("id"),
                    title = o.str("title") ?: "",
                    subject = o.str("subject") ?: "",
                    fileUrl = o.str("file_url") ?: "",
                    authorName = o.str("author_name") ?: o.str("title") ?: "Anonymous",
                    authorEmail = o.str("author_email") ?: "",
                    authorPhoto = o.str("author_photo"),
                    createdAt = created,
                    createdMs = parseMs(created),
                    likes = o.optLong("likes", 0),
                    taps = o.optLong("taps", 0),
                    pinned = o.optBoolean("pinned", false),
                    linkUrl = o.str("link_url"),
                    thumbUrl = o.str("thumb_url")
                )
            )
        }
        return out
    }

    suspend fun posts(limit: Int, before: String? = null): List<Post>? {
        var p = "/rest/v1/homework?select=$POST_COLS&order=created_at.desc&limit=$limit"
        if (before != null) p += "&created_at=lt.${enc(before)}"
        return getArr(p)?.let { if (before == null) lastPostsRaw = it.toString(); parsePosts(it) }
    }

    suspend fun postsByAuthor(email: String): List<Post>? =
        getArr("/rest/v1/homework?select=$POST_COLS&author_email=ilike.${enc(email.replace("_", "\\_"))}&order=created_at.desc&limit=100")?.let { parsePosts(it) }

    suspend fun pinned(): List<Post> =
        getArr("/rest/v1/homework?select=$POST_COLS&order=created_at.desc&pinned=eq.true")?.let { parsePosts(it) } ?: emptyList()

    suspend fun createPost(user: User, title: String, subject: String, fileUrl: String, linkUrl: String?, thumbUrl: String?): Boolean {
        val o = JSONObject().put("title", title).put("subject", subject).put("file_url", fileUrl)
            .put("link_url", linkUrl ?: JSONObject.NULL).put("thumb_url", thumbUrl ?: JSONObject.NULL)
            .put("author_name", user.displayName).put("author_email", user.email)
            .put("author_photo", user.avatarUrl ?: JSONObject.NULL)
        val (c, _) = call { req("/rest/v1/homework").header("Content-Type", "application/json").header("Prefer", "return=minimal").post(jsonBody(o)) }
        return c in 200..299
    }

    suspend fun patchPost(id: Long, patch: JSONObject): Boolean {
        val (c, b) = call { req("/rest/v1/homework?id=eq.$id").header("Content-Type", "application/json").header("Prefer", "return=representation").patch(jsonBody(patch)) }
        return c in 200..299 && runCatching { JSONArray(b).length() > 0 }.getOrDefault(false)
    }

    suspend fun deletePost(id: Long): Boolean {
        val (c, b) = call { req("/rest/v1/homework?id=eq.$id").header("Prefer", "return=representation").delete() }
        return c in 200..299 && runCatching { JSONArray(b).length() > 0 }.getOrDefault(false)
    }

    suspend fun myLikes(uid: String): Set<Long> {
        val a = getArr("/rest/v1/post_likes?uid=eq.${enc(uid)}&select=post_id&limit=3000") ?: return emptySet()
        val s = HashSet<Long>()
        for (i in 0 until a.length()) s.add(a.getJSONObject(i).optLong("post_id"))
        return s
    }

    suspend fun like(postId: Long, uid: String): Boolean =
        call { req("/rest/v1/post_likes").header("Prefer", "return=minimal").post(jsonBody(JSONObject().put("post_id", postId).put("uid", uid))) }.first in 200..299

    suspend fun unlike(postId: Long, uid: String): Boolean =
        call { req("/rest/v1/post_likes?post_id=eq.$postId&uid=eq.${enc(uid)}").delete() }.first in 200..299

    suspend fun bumpTap(id: Long) {
        call { req("/rest/v1/rpc/bump_post_tap").post(jsonBody(JSONObject().put("p_id", id))) }
    }

    private class ProgressBody(private val d: okhttp3.RequestBody, private val cb: (Long) -> Unit) : okhttp3.RequestBody() {
        override fun contentType() = d.contentType()
        override fun contentLength() = d.contentLength()
        override fun writeTo(sink: okio.BufferedSink) {
            val fs = object : okio.ForwardingSink(sink) {
                var n = 0L
                override fun write(source: okio.Buffer, byteCount: Long) { super.write(source, byteCount); n += byteCount; cb(n) }
            }
            val bs = fs.buffer()
            d.writeTo(bs); bs.flush()
        }
    }

    private const val HEX = "0123456789abcdef"

    private fun toHex16(digest: ByteArray): String {
        val chars = CharArray(32)
        for (i in 0 until 16) {
            val v = digest[i].toInt() and 0xFF
            chars[i * 2] = HEX[v ushr 4]
            chars[i * 2 + 1] = HEX[v and 0x0F]
        }
        return String(chars)
    }

    /** 128-bit SHA-256 prefix for fast content-addressed storage deduplication. */
    fun sha256Hex(bytes: ByteArray): String =
        toHex16(java.security.MessageDigest.getInstance("SHA-256").digest(bytes))

    fun sha256Hex(file: java.io.File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(64 * 1024)
            var n = ins.read(buf)
            while (n > 0) {
                md.update(buf, 0, n)
                n = ins.read(buf)
            }
        }
        return toHex16(md.digest())
    }

    /** Returns the public storage URL if this content-addressed object already exists on the server (0 bytes uploaded). */
    suspend fun storageUrlIfExists(name: String): String? = withContext(Dispatchers.IO) {
        val url = "${Cfg.SB}/storage/v1/object/public/${Cfg.BUCKET}/$name"
        try {
            http.newCall(Request.Builder().url(url).head().build()).execute().use { r ->
                if (r.isSuccessful) url else null
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Streams a file to storage, reporting bytes sent. */
    suspend fun uploadFile(name: String, mime: String, file: java.io.File, onBytes: (Long) -> Unit): String? {
        val (c, b) = call {
            req("/storage/v1/object/${Cfg.BUCKET}/$name").post(ProgressBody(file.asRequestBody(mime.toMediaType()), onBytes))
        }
        val stored = c in 200..299 || b.contains("\"Duplicate\"")
        return if (stored) "${Cfg.SB}/storage/v1/object/public/${Cfg.BUCKET}/$name" else null
    }

    /** Reuses an existing server-side file if the same content was already uploaded; otherwise streams it once. */
    suspend fun uploadFileDedup(name: String, mime: String, file: java.io.File, onBytes: (Long) -> Unit): String? {
        if (file.length() >= 180 * 1024L) {
            storageUrlIfExists(name)?.let {
                onBytes(file.length())
                return it
            }
        }
        return uploadFile(name, mime, file, onBytes)
    }

    suspend fun upload(name: String, mime: String, bytes: ByteArray): String? {
        // No x-upsert: storage policies only allow inserting, so an upsert is rejected. Names are unique anyway.
        val (c, b) = call {
            req("/storage/v1/object/${Cfg.BUCKET}/$name").post(bytes.toRequestBody(mime.toMediaType()))
        }
        // "Duplicate" means an earlier try already stored it and only the reply got lost.
        val stored = c in 200..299 || b.contains("\"Duplicate\"")
        return if (stored) "${Cfg.SB}/storage/v1/object/public/${Cfg.BUCKET}/$name" else null
    }

    /**
     * Reuses an existing server-side object if already stored.
     * For small files (< 180 KB), skips the extra HEAD round-trip and posts in 1 request
     * (Supabase still deduplicates via "Duplicate" if another user already uploaded it).
     */
    suspend fun uploadDedup(name: String, mime: String, bytes: ByteArray): String? {
        if (bytes.size >= 180 * 1024) {
            storageUrlIfExists(name)?.let { return it }
        }
        return upload(name, mime, bytes)
    }

    // ---------- chat ----------
    suspend fun chatUsers(): List<ChatUser>? {
        val a = getArr("/rest/v1/chat_users?order=last_active.desc") ?: return null
        val out = ArrayList<ChatUser>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            out.add(ChatUser(o.optString("uid"), o.str("name") ?: "?", o.str("email") ?: "", o.str("photo"), o.str("last_active")))
        }
        return out
    }

    suspend fun presence(u: User) {
        val o = JSONObject().put("uid", u.id).put("name", u.displayName).put("email", u.email)
            .put("photo", u.avatarUrl ?: JSONObject.NULL)
            .put("last_active", java.time.Instant.now().toString())
        call { req("/rest/v1/chat_users").header("Content-Type", "application/json").header("Prefer", "resolution=merge-duplicates").post(jsonBody(o)) }
    }

    private fun parseMsgs(a: JSONArray): List<Msg> {
        val out = ArrayList<Msg>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val created = o.str("created_at") ?: ""
            out.add(
                Msg(
                    id = o.optLong("id"),
                    uid = o.str("uid") ?: "",
                    name = o.str("name") ?: "",
                    text = o.str("text") ?: "",
                    toUid = o.str("to_uid"),
                    replyTo = if (o.isNull("reply_to")) null else o.optLong("reply_to"),
                    createdAt = created,
                    createdMs = parseMs(created)
                )
            )
        }
        return out
    }

    /** afterId == null -> newest 100 (returned oldest first); else everything newer. null = request failed */
    suspend fun messages(afterId: Long?): List<Msg>? {
        val path = if (afterId != null) "/rest/v1/chat_messages?id=gt.$afterId&order=created_at.asc"
        else "/rest/v1/chat_messages?order=created_at.desc&limit=100"
        val a = getArr(path) ?: return null
        val l = parseMsgs(a)
        return if (afterId == null) l.reversed() else l
    }

    suspend fun sendMessage(uid: String, name: String, text: String, toUid: String?, replyTo: Long?): Msg? {
        val o = JSONObject().put("uid", uid).put("name", name).put("text", text)
            .put("to_uid", toUid ?: JSONObject.NULL)
        if (replyTo != null) o.put("reply_to", replyTo)
        val (c, b) = call { req("/rest/v1/chat_messages").header("Content-Type", "application/json").header("Prefer", "return=representation").post(jsonBody(o)) }
        if (c !in 200..299) return null
        return runCatching { parseMsgs(JSONArray(b)).firstOrNull() }.getOrNull()
    }

    /** Like sendMessage but also reports the HTTP code (-1 = network failure) so callers can retry. */
    suspend fun sendMessageEx(uid: String, name: String, text: String, toUid: String?, replyTo: Long?): Pair<Int, Msg?> {
        val o = JSONObject().put("uid", uid).put("name", name).put("text", text).put("to_uid", toUid ?: JSONObject.NULL)
        if (replyTo != null) o.put("reply_to", replyTo)
        val (c, b) = call { req("/rest/v1/chat_messages").header("Content-Type", "application/json").header("Prefer", "return=representation").post(jsonBody(o)) }
        if (c !in 200..299) return c to null
        return c to runCatching { parseMsgs(JSONArray(b)).firstOrNull() }.getOrNull()
    }

    /** A message that reached the server even though the response was lost (avoids duplicates on retry). */
    suspend fun findSent(uid: String, toUid: String, text: String, sinceIso: String): Msg? {
        val a = getArr("/rest/v1/chat_messages?uid=eq.${enc(uid)}&to_uid=eq.${enc(toUid)}&text=eq.${enc(text)}&created_at=gte.${enc(sinceIso)}&order=created_at.asc&limit=1") ?: return null
        return parseMsgs(a).firstOrNull()
    }

    /** Deletes the row for everyone, then verifies it is really gone (a blocked delete still returns 2xx). */
    suspend fun deleteMessage(id: Long): Boolean {
        val (c, _) = call { req("/rest/v1/chat_messages?id=eq.$id").delete() }
        if (c !in 200..299) return false
        val left = getArr("/rest/v1/chat_messages?select=id&id=eq.$id") ?: return false
        return left.length() == 0
    }

    suspend fun reactions(): List<Reaction>? {
        val a = getArr("/rest/v1/chat_reactions?select=message_id,uid,emoji&limit=2000") ?: return null
        val out = ArrayList<Reaction>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            out.add(Reaction(o.optLong("message_id"), o.optString("uid"), o.optString("emoji")))
        }
        return out
    }

    suspend fun liveMessageIds(): List<Long>? {
        val a = getArr("/rest/v1/chat_messages?select=id&order=id.desc&limit=400") ?: return null
        val out = ArrayList<Long>()
        for (i in 0 until a.length()) a.optJSONObject(i)?.let { out.add(it.optLong("id")) }
        return out
    }

    suspend fun setReaction(mid: Long, uid: String, emoji: String) {
        val o = JSONObject().put("message_id", mid).put("uid", uid).put("emoji", emoji)
        call { req("/rest/v1/chat_reactions?on_conflict=message_id,uid").header("Content-Type", "application/json").header("Prefer", "resolution=merge-duplicates,return=minimal").post(jsonBody(o)) }
    }

    suspend fun clearReaction(mid: Long, uid: String) {
        call { req("/rest/v1/chat_reactions?message_id=eq.$mid&uid=eq.${enc(uid)}").delete() }
    }

    // ---------- profiles / follows / stories ----------
    suspend fun profiles(withEmail: Boolean): List<Profile>? {
        val sel = "id,username,display_name," + (if (withEmail) "email," else "") + "avatar_url,role,created_at,verified,followers_override,bio,website"
        val a = getArr("/rest/v1/fosthub_users?select=$sel&limit=1000") ?: return null
        val out = ArrayList<Profile>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            out.add(Profile(
                o.optString("id"), o.str("username") ?: "", o.str("display_name") ?: "User", o.str("email") ?: "",
                o.str("avatar_url"), o.str("role") ?: "", o.str("created_at"), o.optBoolean("verified", false),
                if (o.isNull("followers_override")) null else o.optLong("followers_override"),
                o.str("bio") ?: "", o.str("website") ?: ""
            ))
        }
        return out
    }

    suspend fun follows(uid: String): List<Pair<String, String>>? {
        val a = getArr("/rest/v1/follows?select=follower,following&or=(follower.eq.${enc(uid)},following.eq.${enc(uid)})&limit=1000") ?: return null
        val out = ArrayList<Pair<String, String>>()
        for (i in 0 until a.length()) { val o = a.optJSONObject(i) ?: continue; out.add(o.optString("follower") to o.optString("following")) }
        return out
    }

    suspend fun followCount(col: String, id: String): Long? {
        refreshIfNeeded()
        return withContext(Dispatchers.IO) {
            try {
                http.newCall(req("/rest/v1/follows?select=follower&$col=eq.${enc(id)}").header("Prefer", "count=exact").head().build()).execute().use { r ->
                    Regex("/(\\d+)$").find(r.header("Content-Range") ?: "")?.groupValues?.get(1)?.toLong()
                }
            } catch (e: Exception) { null }
        }
    }

    suspend fun registerDevice(uid: String, token: String): Boolean =
        call { req("/rest/v1/device_tokens?on_conflict=token").header("Content-Type", "application/json").header("Prefer", "resolution=merge-duplicates,return=minimal").post(jsonBody(JSONObject().put("token", token).put("user_id", uid))) }.first in 200..299

    suspend fun unregisterDevice(token: String): Boolean =
        call { req("/rest/v1/device_tokens?token=eq.${enc(token)}").delete() }.first in 200..299

    suspend fun follow(me: String, other: String): Boolean =
        call { req("/rest/v1/follows").header("Content-Type", "application/json").header("Prefer", "resolution=ignore-duplicates,return=minimal").post(jsonBody(JSONObject().put("follower", me).put("following", other))) }.first in 200..299

    suspend fun unfollow(me: String, other: String): Boolean =
        call { req("/rest/v1/follows?follower=eq.${enc(me)}&following=eq.${enc(other)}").delete() }.first in 200..299

    suspend fun stories(): List<Story>? {
        val a = getArr("/rest/v1/stories?select=id,uid,media_url,kind,caption,created_at,expires_at&expires_at=gt.${enc(java.time.Instant.now().toString())}&order=created_at.asc&limit=500") ?: return null
        val out = ArrayList<Story>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            out.add(Story(o.optLong("id"), o.optString("uid"), o.optString("media_url"), o.str("kind") ?: "image", o.str("caption"), parseMs(o.str("created_at")), parseMs(o.str("expires_at"))))
        }
        return out
    }

    suspend fun createStory(uid: String, url: String, kind: String, caption: String?): Boolean =
        call { req("/rest/v1/stories").header("Content-Type", "application/json").header("Prefer", "return=minimal").post(jsonBody(JSONObject().put("uid", uid).put("media_url", url).put("kind", kind).put("caption", caption ?: JSONObject.NULL))) }.first in 200..299

    suspend fun deleteStory(id: Long): Boolean =
        call { req("/rest/v1/stories?id=eq.$id").delete() }.first in 200..299

    /** 0 ok, 1 username taken, 2 failed */
    suspend fun updateProfile(u: User, name: String, username: String, bio: String, site: String): Int {
        val body = JSONObject().put("display_name", name).put("username", username).put("bio", bio).put("website", if (site.isBlank()) JSONObject.NULL else site)
        val (c, b) = call { req("/rest/v1/fosthub_users?id=eq.${u.id}&select=id,username,display_name,bio,website").header("Content-Type", "application/json").header("Prefer", "return=representation").patch(jsonBody(body)) }
        if (c == 409) return 1
        if (c !in 200..299 || !runCatching { JSONArray(b).length() > 0 }.getOrDefault(false)) return 2
        call { req("/rest/v1/chat_users?uid=eq.${enc(u.id)}").header("Content-Type", "application/json").patch(jsonBody(JSONObject().put("name", name))) }
        if (u.email.isNotBlank()) call { req("/rest/v1/homework?author_email=eq.${enc(u.email)}").header("Content-Type", "application/json").patch(jsonBody(JSONObject().put("author_name", name))) }
        return 0
    }

    /** null = ok, otherwise an error message */
    suspend fun changePassword(email: String, old: String, new: String): String? {
        val chk = Request.Builder().url(Cfg.SB + "/auth/v1/token?grant_type=password").header("apikey", Cfg.KEY)
            .post(jsonBody(JSONObject().put("email", email).put("password", old))).build()
        val r1 = withContext(Dispatchers.IO) { try { http.newCall(chk).execute().use { it.code to (it.body?.string() ?: "") } } catch (e: Exception) { -1 to "" } }
        if (r1.first == -1) return "No connection"
        if (r1.first !in 200..299) return "Current password is incorrect."
        runCatching { applySession(JSONObject(r1.second)) }
        val (c, b) = call { Request.Builder().url(Cfg.SB + "/auth/v1/user").header("apikey", Cfg.KEY).apply { token?.let { header("Authorization", "Bearer $it") } }.put(jsonBody(JSONObject().put("password", new))) }
        if (c in 200..299) return null
        return runCatching { JSONObject(b).let { it.str("msg") ?: it.str("message") ?: it.str("error_description") } }.getOrNull() ?: "Couldn't change password."
    }

    /** Resolve the real sign-in email for a username (survives username changes). */
    suspend fun loginEmail(username: String): String? {
        val r = Request.Builder().url(Cfg.SB + "/rest/v1/rpc/login_email").header("apikey", Cfg.KEY)
            .post(jsonBody(JSONObject().put("u", username))).build()
        val res = withContext(Dispatchers.IO) { try { http.newCall(r).execute().use { it.code to (it.body?.string() ?: "") } } catch (e: Exception) { -1 to "" } }
        if (res.first !in 200..299) return null
        val t = res.second.trim().trim('"')
        return if (t.isBlank() || t == "null") null else t
    }

    /** Highest published android-build-N on GitHub along with its release notes. */
    suspend fun latestRelease(etag: String? = null, onEtag: (String) -> Unit = {}): ReleaseInfo? = withContext(Dispatchers.IO) {
        try {
            val r = Request.Builder().url("https://api.github.com/repos/Xcluice/Xcluice/releases?per_page=8")
                .header("Accept", "application/vnd.github+json")
                .apply { if (etag != null) header("If-None-Match", etag) }.build()
            http.newCall(r).execute().use { res ->
                if (!res.isSuccessful) return@use null
                res.header("ETag")?.let(onEtag)
                val a = JSONArray(res.body?.string() ?: "[]")
                var best: ReleaseInfo? = null
                for (i in 0 until a.length()) {
                    val o = a.optJSONObject(i) ?: continue
                    val n = o.optString("tag_name").removePrefix("android-build-")
                        .takeIf { t -> t.all(Char::isDigit) && t.isNotEmpty() }?.toIntOrNull() ?: continue
                    if (best == null || n > best.build) {
                        best = ReleaseInfo(n, o.optString("body", "").trim())
                    }
                }
                best
            }
        } catch (e: Exception) { null }
    }

    suspend fun latestBuild(): Int? = latestRelease()?.build

    /** (minVersionCode, apkUrl, message) or null when unreachable. */
    suspend fun updateConfig(): Triple<Int, String, String>? {
        val a = getArr("/rest/v1/app_update?id=eq.1&select=min_version_code,apk_url,message") ?: return null
        val o = a.optJSONObject(0) ?: return Triple(0, "", "")
        return Triple(o.optInt("min_version_code", 0), o.optString("apk_url", ""), o.optString("message", ""))
    }

    suspend fun blocks(uid: String): Map<String, Long>? {
        val a = getArr("/rest/v1/chat_blocks?uid=eq.${enc(uid)}&select=blocked_uid,created_at")
            ?: getArr("/rest/v1/chat_blocks?uid=eq.${enc(uid)}&select=blocked_uid")
            ?: return null
        val out = HashMap<String, Long>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val b = o.str("blocked_uid") ?: continue
            if (b.isNotBlank()) out[b] = parseMs(o.str("created_at"))
        }
        return out
    }

    suspend fun blockedBy(uid: String): Set<String>? {
        val a = getArr("/rest/v1/chat_blocks?blocked_uid=eq.${enc(uid)}&select=uid") ?: return null
        val out = HashSet<String>()
        for (i in 0 until a.length()) {
            val u = a.optJSONObject(i)?.str("uid")
            if (!u.isNullOrBlank()) out.add(u)
        }
        return out
    }

    suspend fun blockUser(uid: String, other: String): Boolean =
        call { req("/rest/v1/chat_blocks").header("Content-Type", "application/json").header("Prefer", "return=minimal,resolution=ignore-duplicates").post(jsonBody(JSONObject().put("uid", uid).put("blocked_uid", other))) }.first in 200..299

    suspend fun unblockUser(uid: String, other: String): Boolean =
        call { req("/rest/v1/chat_blocks?uid=eq.${enc(uid)}&blocked_uid=eq.${enc(other)}").delete() }.first in 200..299

    suspend fun download(url: String, dest: java.io.File): Boolean = withContext(Dispatchers.IO) {
        try {
            http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) return@withContext false
                r.body?.byteStream()?.use { ins -> dest.outputStream().use { ins.copyTo(it) } }
                true
            }
        } catch (e: Exception) { false }
    }

    suspend fun fetchText(url: String): String? = withContext(Dispatchers.IO) {
        try {
            http.newCall(Request.Builder().url(url).build()).execute().use { if (it.isSuccessful) it.body?.string() else null }
        } catch (e: Exception) { null }
    }
}
