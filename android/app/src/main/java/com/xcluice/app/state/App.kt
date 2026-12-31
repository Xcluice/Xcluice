package com.xcluice.app.state

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xcluice.app.data.Api
import com.xcluice.app.data.ChatUser
import com.xcluice.app.data.Cfg
import com.xcluice.app.data.FileType
import com.xcluice.app.data.Msg
import com.xcluice.app.data.Post
import com.xcluice.app.data.Reaction
import com.xcluice.app.data.Profile
import com.xcluice.app.data.Story
import com.xcluice.app.data.Av
import org.json.JSONArray
import com.xcluice.app.data.Realtime
import com.xcluice.app.data.User
import com.xcluice.app.data.parseMs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import com.xcluice.app.data.isImageUrl
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class Confirm(val msg: String, val ok: String, val danger: Boolean, val onOk: () -> Unit)

object App {
    private lateinit var prefs: SharedPreferences
    /** Non-secret caches (chat, posts, outbox): plain prefs avoid slow Keystore encryption on every write. */
    private lateinit var cache: SharedPreferences
    lateinit var appCtx: Context
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // ---- navigation / session ----
    var introDone by mutableStateOf(false)
    var user by mutableStateOf<User?>(null)
    var guest by mutableStateOf(false)
    var tab by mutableIntStateOf(0)
    var syncing by mutableStateOf(false)
    var settingsOpen by mutableStateOf(false)
    var nearbyOpen by mutableStateOf(false)
    var navHidden by mutableStateOf(false)
    var archived by mutableStateOf<Set<Long>>(emptySet())
        private set
    var phone by mutableStateOf("")
        private set
    fun toggleArchive(id: Long) {
        archived = if (id in archived) archived - id else archived + id
        cache.edit().putStringSet("archived", archived.map { it.toString() }.toSet()).apply()
    }
    fun savePhone(v: String) { phone = v; cache.edit().putString("phone_${user?.id}", v).apply() }
    var viewing by mutableStateOf<Post?>(null)
    var composing by mutableStateOf(false)
    var tick by mutableLongStateOf(0L)
    var editing by mutableStateOf<Post?>(null)
    var profile by mutableStateOf<com.xcluice.app.data.Who?>(null)
    var profiles by mutableStateOf<List<Profile>>(emptyList())
    var follows by mutableStateOf<List<Pair<String, String>>>(emptyList())
    val counts = mutableStateMapOf<String, Pair<Long?, Long?>>()
    var stories by mutableStateOf<List<Story>>(emptyList())
    var seen by mutableStateOf<Set<Long>>(emptySet())
    var storyQueue by mutableStateOf<List<String>?>(null)
    var storyU by mutableIntStateOf(0)
    var storyI by mutableIntStateOf(0)
    var storyDraft by mutableStateOf<android.net.Uri?>(null)
    var search by mutableStateOf("")
    var editingProfile by mutableStateOf(false)
    var ready by mutableStateOf(false)
    @Volatile var foreground = true
    private var firstOpen = true
    var confirm by mutableStateOf<Confirm?>(null)

    // ---- feed ----
    var posts by mutableStateOf<List<Post>>(emptyList())
    var postsLoading by mutableStateOf(false)
    var postsError by mutableStateOf<String?>(null)
    var showSkeleton by mutableStateOf(false)
    var upLabel by mutableStateOf<String?>(null)
    var upFrac by mutableStateOf(0f)
    private var upJob: Job? = null
    fun upStart(l: String) { upJob?.cancel(); upLabel = l; upFrac = 0f }
    fun upProgress(f: Float) { upFrac = f.coerceIn(0f, 1f) }
    fun upDone(msg: String) { upFrac = 1f; toast(msg); upJob = scope.launch { delay(600); upLabel = null } }
    fun upFail(msg: String) { toast(msg); upLabel = null }
    private fun netMsg() = if (Api.offline) "No internet connection" else "Server didn't respond. Try again"
    var postsMore by mutableStateOf(false)
    var filter by mutableIntStateOf(0)
    var liked by mutableStateOf<Set<Long>>(emptySet())
    var verifiedIds by mutableStateOf<Set<String>>(emptySet())
    var verifiedEmails by mutableStateOf<Set<String>>(emptySet())

    // ---- chat ----
    var chatUsers by mutableStateOf<List<ChatUser>>(emptyList())
    var chatUsersLoaded by mutableStateOf(false)
    var messages by mutableStateOf<List<Msg>>(emptyList())
    var reactions by mutableStateOf<List<Reaction>>(emptyList())
    var thread by mutableStateOf<ChatUser?>(null)
    var reply by mutableStateOf<Msg?>(null)
    var sheetMsg by mutableStateOf<Msg?>(null)
    var readMap by mutableStateOf<Map<String, Long>>(emptyMap())
    val typingFrom = mutableStateMapOf<String, Long>()
    val bursts = mutableStateMapOf<Long, Pair<Int, String>>()
    var flashId by mutableStateOf<Long?>(null)
    var toastMsg by mutableStateOf<String?>(null)

    var blocked by mutableStateOf<Set<String>>(emptySet())
    var blockedBy by mutableStateOf<Set<String>>(emptySet())
    var blockedAt by mutableStateOf<Map<String, Long>>(emptyMap())
    private var blockedByReadable = false

    fun isBlockedEither(uid: String): Boolean = uid in blocked || uid in blockedBy

    fun isBlockedMsg(m: Msg): Boolean {
        val me = user?.id ?: return false
        if (m.uid == me) return false
        if (m.uid in blocked) {
            val since = blockedAt[m.uid] ?: 0L
            if (since <= 0L || m.createdMs >= since - 2000L) return true
        }
        return false
    }

    private val seenIds: MutableSet<Long> = Collections.synchronizedSet(HashSet())
    val renderedIds: MutableSet<Long> = Collections.synchronizedSet(HashSet())
    private val mediaHashCache = ConcurrentHashMap<String, String>()
    private val prewarmCache = ConcurrentHashMap<String, Triple<ByteArray, String, String>>()
    private var lastId: Long? = null
    private var tempSeq = -1L
    private var reactionPending = 0
    private var lastTyping = 0L
    private var loopsOn = false
    private var backgrounded = false
    private var outboxResumed = false
    private var loopJob: Job? = null
    private var rt: Realtime? = null

    var updateRequired by mutableStateOf(false)
    var updateUrl by mutableStateOf("")
    var updateMsg by mutableStateOf("")
    var updateNotes by mutableStateOf("")
    var newBuild by mutableStateOf(0)
    var newBuildDismissed by mutableStateOf(false)
    /** Checks GitHub releases for newer builds; throttled to once per 5 minutes. */
    fun checkLatestRelease() {
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("rel_chk", 0L) < 5 * 60_000L) return
        scope.launch {
            var tag: String? = null
            val info = Api.latestRelease(prefs.getString("rel_etag", null)) { tag = it } ?: return@launch
            tag?.let { prefs.edit().putString("rel_etag", it).apply() }
            prefs.edit().putLong("rel_chk", System.currentTimeMillis()).putInt("rel_n", info.build).putString("rel_notes", info.notes).apply()
            applyRelease(info.build, info.notes)
        }
    }
    private var supaForce = false
    private var relForce = false
    private fun applyRelease(n: Int, notes: String = prefs.getString("rel_notes", "") ?: "") {
        newBuild = if (n > versionCode()) n else 0
        newBuildDismissed = prefs.getInt("rel_dismissed", 0) >= n
        // any newer published build is mandatory
        relForce = newBuild > 0
        if (relForce) {
            updateUrl = newBuildUrl()
            updateMsg = "A new version of Xchat is required to continue. Update now to keep chatting and posting."
            updateNotes = notes
        }
        updateRequired = supaForce || relForce
    }
    fun dismissNewBuild() { prefs.edit().putInt("rel_dismissed", newBuild).apply(); newBuildDismissed = true }
    fun newBuildUrl() = "https://github.com/Xcluice/Xcluice/releases/download/android-build-$newBuild/Xcluice.apk"
    private fun versionCode(): Long = runCatching {
        val pi = appCtx.packageManager.getPackageInfo(appCtx.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    }.getOrDefault(Long.MAX_VALUE)
    private fun applyUpdate(min: Int, url: String, msg: String) {
        if (!relForce) updateUrl = url.ifBlank { "https://github.com/Xcluice/Xcluice/releases/latest/download/Xcluice.apk" }
        if (msg.isNotBlank() && !relForce) updateMsg = msg
        supaForce = min > 0 && versionCode() < min
        updateRequired = supaForce || relForce
    }
    /** Fetches the remote minimum version; falls back to the last known config when offline so the gate can't be bypassed. */
    fun checkUpdate() {
        scope.launch {
            val r = Api.updateConfig()
            if (r != null) {
                prefs.edit().putInt("upd_min", r.first).putString("upd_url", r.second).putString("upd_msg", r.third).apply()
                applyUpdate(r.first, r.second, r.third)
            }
        }
    }

    @Volatile private var inited = false
    @Synchronized fun ensureInit(ctx: Context) { if (!inited) init(ctx) }

    @Volatile var svcRunning = false
    @Volatile var pushToken: String? = null
    fun markPushReady(t: String?) { if (t != null) markFcmSeen(); pushToken = t; prefs.edit().apply { if (t == null) remove("push_token") else putString("push_token", t) }.apply() }
    /** True once a real Firebase push has been received on this device; only then is the polling service retired. */
    fun fcmConfirmed(): Boolean = prefs.getBoolean("fcm_seen", false)
    fun markFcmSeen() { prefs.edit().putBoolean("fcm_seen", true).apply() }
    fun advanceMsgMark(id: Long): Boolean { val cur = prefs.getLong("n_msg", -1L); if (id > cur) { prefs.edit().putLong("n_msg", id).apply(); return true }; return false }
    fun advancePostMark(id: Long): Boolean { val cur = prefs.getLong("n_post", -1L); if (id > cur) { prefs.edit().putLong("n_post", id).apply(); return true }; return false }
    fun appContext(): Context = appCtx

    /** Session tokens are worth stealing, so they live in a Keystore-backed encrypted file
     *  instead of plain SharedPreferences — safe even if the device is rooted or a backup
     *  of app data is extracted. Falls back to a separate plain store only if the encrypted one is
     *  corrupt (e.g. after a Keystore wipe), so a bad state can't lock people out. */
    private fun securePrefs(ctx: Context): SharedPreferences = try {
        val key = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            ctx, "xcluice_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Throwable) {
        runCatching { ctx.deleteSharedPreferences("xcluice_secure") }
        ctx.getSharedPreferences("xcluice_fallback", Context.MODE_PRIVATE)
    }

    /** One-time move from the old plaintext "xcluice" file into the encrypted one, so people
     *  upgrading don't get signed out. Runs once; the old file is wiped either way. */
    private fun migrateLegacyPrefs(ctx: Context) {
        val legacy = ctx.getSharedPreferences("xcluice", Context.MODE_PRIVATE)
        if (prefs === legacy || legacy.all.isEmpty()) return
        if (prefs.getString("access", null) == null && prefs.getString("user", null) == null) {
            val e = prefs.edit()
            for ((k, v) in legacy.all) when (v) {
                is String -> e.putString(k, v)
                is Boolean -> e.putBoolean(k, v)
                is Long -> e.putLong(k, v)
                is Int -> e.putInt(k, v)
                is Float -> e.putFloat(k, v)
                else -> {}
            }
            e.apply()
        }
        legacy.edit().clear().apply()
    }

    @Synchronized fun init(ctx: Context) {
        if (inited) return
        appCtx = ctx.applicationContext
        prefs = securePrefs(appCtx)
        cache = appCtx.getSharedPreferences("xcache", Context.MODE_PRIVATE)
        // one-time move of existing encrypted caches
        if (!cache.contains("moved")) { cache.edit().apply { for (k in listOf("c_users","c_msgs","c_posts","outbox","blocks")) prefs.getString(k, null)?.let { putString(k, it) }; putBoolean("moved", true) }.apply() }
        migrateLegacyPrefs(appCtx)
        inited = true
        archived = cache.getStringSet("archived", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
        runCatching { val a = JSONArray(prefs.getString("seen", "[]")); seen = (0 until a.length()).map { a.getLong(it) }.toSet() }
        // sessions from a previous backend (e.g. the old Sydney project) are invalid here: force a fresh sign-in
        if (prefs.getString("backend", null) != Cfg.SB) {
            prefs.edit().remove("access").remove("refresh").remove("exp").remove("user").remove("rel_chk").remove("rel_etag").putString("backend", Cfg.SB).apply()
            cache.edit().clear().apply()
        }
        runCatching {
            val o = JSONObject(cache.getString("media_hashes", "{}") ?: "{}")
            o.keys().forEach { k -> o.optString(k).takeIf { it.isNotBlank() }?.let { mediaHashCache[k] = it } }
        }
        Api.token = prefs.getString("access", null)
        Api.refreshToken = prefs.getString("refresh", null)
        Api.expiresAt = prefs.getLong("exp", 0L)
        Api.onSession = { saveSession() }
        runCatching { readMap = JSONObject(prefs.getString("read", "{}") ?: "{}").let { o -> o.keys().asSequence().associateWith { k -> o.optLong(k) } } }
        prefs.getString("user", null)?.let { s ->
            runCatching {
                val o = JSONObject(s)
                user = User(o.getString("id"), o.optString("username"), o.optString("email"), o.optString("displayName"),
                    if (o.isNull("avatarUrl")) null else o.optString("avatarUrl"), o.optBoolean("verified"), o.optString("role"))
            }
        }
        if (Api.refreshToken == null) user = null
        if (user != null) {
            runCatching {
                blocked = JSONArray(cache.getString("blocks", "[]")).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                blockedBy = JSONArray(cache.getString("blocked_by", "[]")).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                blockedAt = JSONObject(cache.getString("blocks_at", "{}") ?: "{}").let { o -> o.keys().asSequence().associateWith { k -> o.optLong(k) } }
                JSONArray(cache.getString("c_users", "[]")).let { a ->
                    chatUsers = (0 until a.length()).map { val o = a.getJSONObject(it); ChatUser(o.optString("u"), o.optString("n"), o.optString("e"), if (o.isNull("p")) null else o.optString("p"), if (o.isNull("l")) null else o.optString("l")) }.distinctBy { it.uid }
                    if (chatUsers.isNotEmpty()) chatUsersLoaded = true
                }
                JSONArray(cache.getString("c_msgs", "[]")).let { a ->
                    val l = (0 until a.length()).map { val o = a.getJSONObject(it); Msg(o.getLong("i"), o.optString("u"), o.optString("n"), o.optString("t"), if (o.isNull("o")) null else o.optString("o"), if (o.isNull("r")) null else o.optLong("r"), o.optString("c"), o.optLong("m")) }.distinctBy { it.id }
                    if (l.isNotEmpty()) { messages = l; l.forEach { seenIds.add(it.id) }; lastId = l.maxOf { it.id } }
                }
            }
        }
        runCatching {
            cache.getString("c_posts", null)?.let { raw -> val l = Api.parsePostsPublic(JSONArray(raw)).distinctBy { it.id }; if (l.isNotEmpty()) { posts = l.sortedWith(compareByDescending<Post> { it.pinned }.thenByDescending { it.createdMs }); ready = true } }
        }
        applyUpdate(prefs.getInt("upd_min", 0), prefs.getString("upd_url", "") ?: "", prefs.getString("upd_msg", "") ?: "")
        applyRelease(prefs.getInt("rel_n", 0), prefs.getString("rel_notes", "") ?: "")
        checkLatestRelease()
        checkUpdate()
        guest = prefs.getBoolean("guest", false)
        scope.launch {
            val u = user
            if (u != null) launch {
                val fresh = Api.profile(u.id)
                if (fresh != null) { saveUser(fresh) }
                else if (Api.token == null) { user = null }
            }
            if (user != null) phone = cache.getString("phone_${user?.id}", "") ?: ""
            syncing = true
            try { bootData() } finally { syncing = false }
        }
    }

    private fun saveSession() {
        prefs.edit().putString("access", Api.token).putString("refresh", Api.refreshToken).putLong("exp", Api.expiresAt).apply()
    }

    private fun saveUser(u: User) {
        user = u
        phone = cache.getString("phone_${u.id}", "") ?: ""
        prefs.edit().putString("user", JSONObject().put("id", u.id).put("username", u.username).put("email", u.email)
            .put("displayName", u.displayName).put("avatarUrl", u.avatarUrl ?: JSONObject.NULL).put("verified", u.verified).put("role", u.role).toString()).apply()
    }

    private fun saveMediaHash(fname: String, url: String) {
        mediaHashCache[fname] = url
        scope.launch(Dispatchers.Default) {
            runCatching {
                val entries = mediaHashCache.entries.toList()
                val kept = if (entries.size > 400) entries.takeLast(400) else entries
                if (entries.size > 400) {
                    mediaHashCache.clear()
                    kept.forEach { mediaHashCache[it.key] = it.value }
                }
                val o = JSONObject()
                kept.forEach { o.put(it.key, it.value) }
                cache.edit().putString("media_hashes", o.toString()).apply()
            }
        }
    }

    /** Reuses already-uploaded media from local cache (0 ms) or Supabase Storage (0 bytes re-uploaded). */
    suspend fun uploadMediaDedup(fname: String, mime: String, bytes: ByteArray): String? {
        mediaHashCache[fname]?.let { return it }
        val url = Api.uploadDedup(fname, mime, bytes) ?: return null
        saveMediaHash(fname, url)
        return url
    }

    /** Reuses already-uploaded large files from local cache or Supabase Storage before streaming. */
    suspend fun uploadFileDedup(fname: String, mime: String, file: File, onBytes: (Long) -> Unit): String? {
        mediaHashCache[fname]?.let {
            onBytes(file.length())
            return it
        }
        val url = Api.uploadFileDedup(fname, mime, file, onBytes) ?: return null
        saveMediaHash(fname, url)
        return url
    }

    /** Prepares a chat photo/GIF/sticker on IO (fast JPEG for static photos, original bytes for GIFs/transparent stickers). */
    private suspend fun prepareChatImage(uri: android.net.Uri): Triple<ByteArray, String, String>? = withContext(Dispatchers.IO) {
        val isLocalFile = uri.scheme == "file" && uri.path != null
        if (isLocalFile) {
            val src = File(uri.path!!)
            if (!src.exists()) return@withContext null
            val ext0 = src.extension.lowercase().ifBlank { "gif" }
            val compressed = if (ext0 == "gif") null else Posting.compressFile(src, 960, 72)
            if (compressed != null) {
                Triple(compressed.bytes, compressed.mime, compressed.ext)
            } else {
                val raw = runCatching { src.readBytes() }.getOrNull() ?: return@withContext null
                val anim = Posting.isAnimatedBytes(raw)
                val mime = when {
                    ext0 == "gif" || (anim && raw.size >= 3 && raw[0] == 'G'.code.toByte()) -> "image/gif"
                    ext0 == "webp" -> "image/webp"
                    ext0 == "png" -> "image/png"
                    else -> "image/jpeg"
                }
                val ext = if (mime == "image/gif") "gif" else ext0
                Triple(raw, mime, ext)
            }
        } else {
            val compressed = Posting.compressImage(uri, 960, 72)
            if (compressed != null) {
                Triple(compressed.bytes, compressed.mime, compressed.ext)
            } else {
                val b = Posting.read(uri) ?: return@withContext null
                val anim = Posting.isAnimatedBytes(b.bytes)
                val ext = b.ext.lowercase().replace(Regex("[^a-z0-9]"), "").take(5).ifBlank { if (anim) "gif" else "jpg" }
                val mime = b.mime.ifBlank { if (anim) "image/gif" else "image/jpeg" }
                Triple(b.bytes, mime, ext)
            }
        }
    }

    /** Pre-compresses selected photos in the background while the preview/caption overlay is open. */
    fun prewarmImages(uris: List<android.net.Uri>) {
        if (prewarmCache.size > 12) prewarmCache.clear()
        uris.forEach { uri ->
            val key = uri.toString()
            if (!prewarmCache.containsKey(key)) {
                scope.launch(Dispatchers.IO) {
                    prepareChatImage(uri)?.let { prewarmCache[key] = it }
                }
            }
        }
    }

    fun toast(s: String) {
        scope.launch {
            toastMsg = s
            delay(2200)
            if (toastMsg == s) toastMsg = null
        }
    }

    // ---------------- auth ----------------
    suspend fun authenticate(rawUser: String, pass: String, register: Boolean, confirm: String): String? {
        val clean = rawUser.trim().lowercase().removeSuffix("@xcluice.io").removeSuffix("@mailinator.com")
            .removeSuffix("@fosthub.com").replace(Regex("[^a-z0-9_.]"), "")
        if (rawUser.isBlank() || pass.isEmpty()) return "Fields cannot be empty"
        if (clean.length < 3) return "Username min 3 characters"
        if (pass.length < 6) return "Password min 6 characters"
        if (register && pass != confirm) return "Passwords do not match"
        val email = if (register) "$clean@${Cfg.AUTH_DOMAIN}" else (Api.loginEmail(clean) ?: "$clean@${Cfg.AUTH_DOMAIN}")
        val res = if (register) Api.signUp(email, pass, clean, clean.replaceFirstChar { it.uppercase() })
        else Api.signIn(email, pass)
        if (!res.ok || res.userId == null) return res.msg.ifBlank { "Something went wrong" }
        val prof = Api.profile(res.userId) ?: User(res.userId, clean, email, clean.replaceFirstChar { it.uppercase() }, null, false)
        saveUser(prof)
        guest = false
        prefs.edit().putBoolean("guest", false).apply()
        bootData()
        return null
    }

    fun continueAsGuest() { guest = true; prefs.edit().putBoolean("guest", true).apply(); scope.launch { bootData() } }

    fun signOut() {
        loopsOn = false; outboxResumed = false; loopJob?.cancel(); rt?.stop(); rt = null
        com.xcluice.app.data.Push.unregister()
        com.xcluice.app.data.Fcm.unregister()
        scope.launch { Api.clearSession(); saveSession() }
        user = null; guest = false; thread = null; tab = 0; settingsOpen = false; nearbyOpen = false; phone = ""
        messages = emptyList(); reactions = emptyList(); chatUsers = emptyList(); chatUsersLoaded = false
        blocked = emptySet(); blockedBy = emptySet(); blockedAt = emptyMap(); blockedByReadable = false
        cache.edit().remove("c_users").remove("c_msgs").remove("blocks").remove("blocks_at").remove("blocked_by").apply()
        follows = emptyList(); stories = emptyList(); storyQueue = null; profile = null
        liked = emptySet(); seenIds.clear(); renderedIds.clear(); lastId = null
        prefs.edit().remove("user").putBoolean("guest", false).apply()
    }

    // ---------------- feed ----------------
    private var bootedFor: String? = null

    private suspend fun bootData() {
        resumeOutbox()
        val key = user?.id ?: "guest"
        if (bootedFor == key && posts.isNotEmpty()) { ready = true; return }
        bootedFor = key
        val jobs = mutableListOf<Job>()
        jobs += scope.launch { loadPosts() }
        jobs += scope.launch { Api.profiles(user != null)?.let { applyProfiles(it) }; Api.stories()?.let { stories = it } }
        jobs += scope.launch { val (a, b) = Api.verified(); verifiedIds = a; verifiedEmails = b }
        user?.let { u ->
            jobs += scope.launch { liked = Api.myLikes(u.id) }
            jobs += scope.launch { user?.let { x -> Api.follows(x.id)?.let { follows = it } } }
            jobs += scope.launch { fetchUsers() }
            startChat()
            com.xcluice.app.data.Push.register()
            com.xcluice.app.data.Fcm.register()
        }
        jobs.first().join()
        prefetchImages()
        ready = true
        jobs.forEach { it.join() }
    }

    /** Downloads the images of the next posts before they scroll into view. */
    fun prefetchImages(list: List<Post> = posts, from: Int = 0) {
        val loader = coil.Coil.imageLoader(appCtx)
        val ahead = list.drop(from).take(15)
        ahead.mapNotNull { p -> p.thumbUrl?.takeIf { it.isNotBlank() } ?: p.fileUrl.takeIf { isImageUrl(it) } }.distinct().forEach {
            loader.enqueue(com.xcluice.app.data.feedImage(appCtx, it))
        }
        ahead.mapNotNull { it.authorPhoto }.filter { it.isNotBlank() }.distinct().forEach {
            loader.enqueue(coil.request.ImageRequest.Builder(appCtx).data(it).size(160).build())
        }
    }

    private fun notifyFresh(fresh: List<Msg>) {
        val me = user?.id ?: return
        val base = prefs.getLong("n_msg", -1L)
        val max = fresh.maxOf { it.id }
        if (base < 0) { prefs.edit().putLong("n_msg", max).apply(); return }
        val mine = fresh.filter { it.id > base && it.uid != me && it.toUid == me && it.uid !in blocked }
        if (max > base) prefs.edit().putLong("n_msg", max).apply()
        if (!foreground) com.xcluice.app.data.Notifier.messages(appCtx, mine.map { it.name to it.preview })
    }

    /** Background check used by WorkManager (also safe to call while the process is alive). */
    suspend fun checkNotifications() {
        val me = user ?: return
        if (Api.token == null) return
        val base = prefs.getLong("n_msg", -1L)
        if (base < 0) { Api.messages(null)?.maxOfOrNull { it.id }?.let { prefs.edit().putLong("n_msg", it).apply() } }
        else {
            val rows = Api.messages(base)
            if (rows != null && rows.isNotEmpty()) {
                prefs.edit().putLong("n_msg", rows.maxOf { it.id }).apply()
                com.xcluice.app.data.Notifier.messages(appCtx, rows.filter { it.uid != me.id && it.toUid == me.id && it.uid !in blocked }.map { it.name to it.preview })
            }
        }
        val pb = prefs.getLong("n_post", -1L)
        val latest = Api.posts(10)
        if (latest != null && latest.isNotEmpty()) {
            val max = latest.maxOf { it.id }
            if (pb < 0) prefs.edit().putLong("n_post", max).apply()
            else if (max > pb) {
                prefs.edit().putLong("n_post", max).apply()
                com.xcluice.app.data.Notifier.posts(appCtx, latest.filter { it.id > pb && !it.authorEmail.equals(me.email, true) })
            }
        }
    }

    /** Called every time the app comes to the foreground. */
    fun onOpen() {
        checkUpdate()
        checkLatestRelease()
        if (firstOpen) { firstOpen = false; return }
        if (!ready) return
        scope.launch {
            syncing = true
            try { coroutineScope {
            launch { loadPosts() }
            loadSocial()
            if (user != null) {
                launch { loadBlocks() }
                launch { fetchMessages(); syncState() }
                launch { fetchUsers() }
                launch { user?.let { Api.presence(it) } }
            }
            } } finally { syncing = false }
        }
    }

    fun isVerified(uid: String?, email: String?): Boolean =
        (uid != null && uid in verifiedIds) || (!email.isNullOrBlank() && email.lowercase() in verifiedEmails)

    fun refresh() { if (showSkeleton) return; showSkeleton = true; scope.launch { loadPosts(); showSkeleton = false } }
    suspend fun loadPostsNow() { loadPosts() }

    suspend fun loadPosts() {
        postsLoading = true
        val (rows, pins) = kotlinx.coroutines.coroutineScope {
            val a = async { Api.posts(30) }; val b = async { Api.pinned() }
            a.await() to b.await()
        }
        if (rows == null) {
            postsError = netMsg()
            if (posts.isNotEmpty()) toast("Couldn't refresh posts \u00B7 " + netMsg())
        } else {
            postsError = null
            Api.lastPostsRaw?.let { r -> cache.edit().putString("c_posts", r).apply() }
            val seen = rows.map { it.id }.toSet()
            val all = (rows + pins.filter { it.id !in seen }).distinctBy { it.id }
            posts = all.sortedWith(compareByDescending<Post> { it.pinned }.thenByDescending { it.createdMs })
            postsMore = rows.size == 30
            if (foreground) rows.maxOfOrNull { it.id }?.let { m -> if (m > prefs.getLong("n_post", -1L)) prefs.edit().putLong("n_post", m).apply() }
        }
        postsLoading = false
    }

    fun loadMore() {
        if (postsLoading || !postsMore) return
        val last = posts.filter { !it.pinned }.minByOrNull { it.createdMs } ?: return
        scope.launch {
            postsLoading = true
            val rows = Api.posts(30, last.createdAt)
            if (rows == null) toast("Couldn't load more \u00B7 " + netMsg())
            if (rows != null) {
                val seen = posts.map { it.id }.toSet()
                posts = (posts + rows.filter { it.id !in seen }).distinctBy { it.id }.sortedWith(compareByDescending<Post> { it.pinned }.thenByDescending { it.createdMs })
                postsMore = rows.size == 30
            }
            postsLoading = false
        }
    }

    fun visiblePosts(): List<Post> {
        val q = search.trim().lowercase()
        return if (q.isEmpty()) posts else posts.filter { it.title.lowercase().contains(q) || it.subject.lowercase().contains(q) }
    }

    fun toggleLike(p: Post) {
        val u = user
        if (u == null) { toast("Sign in to like posts"); return }
        val was = p.id in liked
        liked = if (was) liked - p.id else liked + p.id
        posts = posts.map { if (it.id == p.id) it.copy(likes = maxOf(0, it.likes + if (was) -1 else 1)) else it }
        scope.launch { if (was) Api.unlike(p.id, u.id) else Api.like(p.id, u.id) }
    }

    fun open(p: Post, ctx: Context) {
        posts = posts.map { if (it.id == p.id) it.copy(taps = it.taps + 1) else it }
        scope.launch { Api.bumpTap(p.id) }
        val l = p.downloadLink ?: p.link?.takeIf { p.linkOnly }
        if (l != null) {
            runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(l)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else viewing = p
    }

    fun isAdmin(): Boolean {
        val u = user ?: return false
        return u.email.equals("momin@" + Cfg.AUTH_DOMAIN, true) || u.role.equals("Admin", true)
    }

    fun canEdit(p: Post): Boolean {
        val u = user ?: return false
        return isAdmin() || (p.authorEmail.isNotBlank() && u.email.equals(p.authorEmail, true))
    }

    fun togglePin(p: Post) {
        scope.launch {
            val next = !p.pinned
            if (Api.patchPost(p.id, JSONObject().put("pinned", next))) { toast(if (next) "Post pinned" else "Post unpinned"); loadPosts() } else toast("Couldn't update pin")
        }
    }

    fun deletePost(p: Post) {
        scope.launch {
            if (Api.deletePost(p.id)) { posts = posts.filter { it.id != p.id }; viewing = null; toast("Post deleted") } else toast("Delete failed: not allowed or already removed")
        }
    }

    fun openProfile(w: com.xcluice.app.data.Who) {
        if (user == null) { toast("Sign in to view profiles"); return }
        profile = w
    }

    fun ask(msg: String, ok: String, danger: Boolean, onOk: () -> Unit) { confirm = Confirm(msg, ok, danger, onOk) }

    // ---------------- profiles, follows, stories ----------------
    fun loadSocial() {
        scope.launch {
            Api.profiles(user != null)?.let { applyProfiles(it) }
            user?.let { u -> Api.follows(u.id)?.let { follows = it } }
            Api.stories()?.let { stories = it }
        }
    }

    private fun applyProfiles(list: List<Profile>) {
        profiles = list
        Av.rank = list.filter { it.email.isNotBlank() }
            .sortedBy { com.xcluice.app.data.parseMs(it.joined) }
            .mapIndexed { i, pr -> pr.email.lowercase() to i }.toMap()
    }

    fun resolve(w: com.xcluice.app.data.Who): Profile {
        profiles.firstOrNull { w.uid != null && it.id == w.uid }?.let { return it }
        if (w.email.isNotBlank()) profiles.firstOrNull { it.email.equals(w.email, true) }?.let { return it }
        chatUsers.firstOrNull { w.uid != null && it.uid == w.uid }?.let { return Profile(it.uid, "", it.name, it.email, it.photo, "", null, false, null, "", "") }
        return Profile(w.uid ?: "", "", w.name, w.email, w.photo, "", null, false, null, "", "")
    }

    fun loadCounts(id: String) {
        scope.launch {
            val a = async { Api.followCount("following", id) }
            val b = async { Api.followCount("follower", id) }
            counts[id] = a.await() to b.await()
        }
    }

    fun isFollowing(id: String): Boolean { val u = user ?: return false; return follows.any { it.first == u.id && it.second == id } }
    fun followersOf(id: String): Long = profiles.firstOrNull { it.id == id }?.fo ?: counts[id]?.first ?: follows.count { it.second == id }.toLong()
    fun followingOf(id: String): Long = counts[id]?.second ?: follows.count { it.first == id }.toLong()

    fun toggleFollow(id: String) {
        val u = user ?: return
        val was = isFollowing(id)
        follows = if (was) follows.filter { !(it.first == u.id && it.second == id) } else follows + (u.id to id)
        counts[id]?.let { c -> if (c.first != null) counts[id] = (c.first!! + if (was) -1 else 1) to c.second }
        scope.launch {
            val ok = if (was) Api.unfollow(u.id, id) else Api.follow(u.id, id)
            if (!ok) {
                follows = if (was) follows + (u.id to id) else follows.filter { !(it.first == u.id && it.second == id) }
                toast("Couldn't update follow")
            }
        }
    }

    fun storiesOf(uid: String): List<Story> = stories.filter { it.uid == uid && it.expiresMs > System.currentTimeMillis() }
    fun hasUnseen(uid: String): Boolean = storiesOf(uid).any { it.id !in seen }

    fun markSeen(id: Long) {
        if (id in seen) return
        seen = seen + id
        prefs.edit().putString("seen", JSONArray(seen.toList().takeLast(500)).toString()).apply()
    }

    fun trayOrder(): List<String> {
        val me = user?.id
        val ids = stories.map { it.uid }.distinct().filter { it != me && !isBlockedEither(it) && storiesOf(it).isNotEmpty() }
            .sortedBy { (if (hasUnseen(it)) 0 else 2) + (if (isFollowing(it)) 0 else 1) }
        return (if (me != null && storiesOf(me).isNotEmpty()) listOf(me) else emptyList()) + ids
    }

    fun openStories(queue: List<String>, u: Int, i: Int) {
        val q = queue.filter { storiesOf(it).isNotEmpty() }
        if (q.isEmpty()) return
        storyU = u.coerceIn(0, q.size - 1); storyI = i; storyQueue = q
    }

    fun closeStories() { storyQueue = null }

    fun shareStory(uri: android.net.Uri, caption: String, onDone: (Boolean) -> Unit) {
        val u = user ?: return onDone(false)
        scope.launch {
            val blob = com.xcluice.app.state.Posting.read(uri)
            if (blob == null) { toast("Couldn't read that file"); onDone(false); return@launch }
            val kind = if (blob.mime.startsWith("video/")) "video" else "image"
            val max = if (kind == "video") 40L * 1024 * 1024 else 10L * 1024 * 1024
            if (blob.bytes.size > max) { toast(if (kind == "video") "Video is too big (max 40 MB)" else "Photo is too big (max 10 MB)"); onDone(false); return@launch }
            val ext = blob.ext.lowercase().replace(Regex("[^a-z0-9]"), "").take(5).ifBlank { "bin" }
            val hash = withContext(Dispatchers.Default) { Api.sha256Hex(blob.bytes) }
            val url = uploadMediaDedup("story_h_$hash.$ext", blob.mime, blob.bytes)
            val ok = url != null && Api.createStory(u.id, url, kind, caption.trim().ifBlank { null })
            if (ok) { toast("Story shared"); Api.stories()?.let { stories = it } } else toast("Couldn't share story")
            onDone(ok)
        }
    }

    fun deleteStory(s: Story, after: () -> Unit) {
        scope.launch {
            if (Api.deleteStory(s.id)) { stories = stories.filter { it.id != s.id }; toast("Story deleted"); after() } else toast("Couldn't delete story")
        }
    }

    fun saveProfile(name: String, username: String, bio: String, site: String, onResult: (String?) -> Unit) {
        val u = user ?: return
        scope.launch {
            when (Api.updateProfile(u, name, username, bio, site)) {
                0 -> {
                    saveUser(u.copy(displayName = name, username = username))
                    profiles = profiles.map { if (it.id == u.id) it.copy(name = name, username = username, bio = bio, website = site) else it }
                    loadPosts(); toast("Profile updated"); onResult(null)
                }
                1 -> onResult("That username is taken.")
                else -> onResult("Couldn't save. Try again.")
            }
        }
    }

    fun changeAvatarFromUri(uri: android.net.Uri) {
        scope.launch {
            val blob = withContext(Dispatchers.IO) { Posting.compressImage(uri, 400, 82) }
            if (blob != null) { changeAvatar(blob.bytes, blob.mime, blob.ext); return@launch }
            val bytes = withContext(Dispatchers.IO) { runCatching { appCtx.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() } ?: run { toast("Couldn't read photo"); return@launch }
            val mime = appCtx.contentResolver.getType(uri) ?: "image/jpeg"
            val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
            changeAvatar(bytes, mime, ext)
        }
    }

    fun changeAvatar(bytes: ByteArray, mime: String, ext: String) {
        val u = user ?: return
        scope.launch {
            val hash = withContext(Dispatchers.Default) { Api.sha256Hex(bytes) }
            val cleanExt = ext.lowercase().replace(Regex("[^a-z0-9]"), "").take(5).ifBlank { "jpg" }
            val url = uploadMediaDedup("avatar_h_$hash.$cleanExt", mime, bytes)
            if (url == null) { toast("Upload failed"); return@launch }
            Api.updateAvatar(u, url)
            saveUser(u.copy(avatarUrl = url))
            Api.presence(user ?: u)
            toast("Photo updated")
        }
    }

    // ---------------- chat ----------------
    private suspend fun safeRun(block: suspend () -> Unit) {
        try { block() } catch (e: CancellationException) { throw e } catch (_: Throwable) {}
    }

    private fun startChat() {
        if (loopsOn) return
        loopsOn = true
        rt = Realtime(
            onTyping = { from, to ->
                val me = user?.id
                if (me != null && to == me && !isBlockedEither(from)) scope.launch { typingFrom[from] = System.currentTimeMillis() }
            },
            onChange = { table ->
                scope.launch {
                    when (table) {
                        "chat_messages" -> safeRun { fetchMessages() }
                        "chat_reactions" -> safeRun { syncState() }
                        "chat_blocks" -> safeRun { loadBlocks() }
                    }
                }
            },
            onMessage = { m -> scope.launch { onRealtimeMessage(m) } },
            onBlock = { from, target, isBlocked ->
                val me = user?.id
                if (me != null && target == me && from.isNotBlank()) {
                    scope.launch {
                        blockedBy = if (isBlocked) blockedBy + from else blockedBy - from
                        if (isBlocked) typingFrom.remove(from)
                        cache.edit().putString("blocked_by", JSONArray(blockedBy.toList()).toString()).apply()
                    }
                }
            }
        )
        rt?.start(Api.token)
        loopJob = scope.launch {
            coroutineScope {
                launch { safeRun { loadBlocks() } }
                launch { safeRun { fetchMessages() } }
                launch { safeRun { fetchUsers() } }
                launch { safeRun { syncState() } }
                launch { safeRun { user?.let { Api.presence(it) } } }
            }
            var t = 0
            while (loopsOn) {
                if (!foreground) { delay(4000); backgrounded = true; continue }
                if (backgrounded) { backgrounded = false; safeRun { loadBlocks() }; safeRun { fetchMessages() }; safeRun { syncState() } }
                delay(1000)
                t++
                tick = System.currentTimeMillis()
                if (t % 8 == 0) scope.launch { safeRun { fetchMessages() } }
                if (t % 20 == 0) scope.launch { safeRun { loadBlocks() } }
                if (t % 30 == 0) scope.launch { safeRun { syncState() } }
                if (t % 30 == 15) scope.launch { safeRun { Api.keepFresh() } }
                if (t % 25 == 0) scope.launch { safeRun { user?.let { Api.presence(it) } } }
                if (t % 15 == 0) scope.launch { safeRun { fetchUsers() } }
                if (t % 60 == 0) loadSocial()
            }
        }
    }

    private suspend fun fetchUsers() {
        Api.chatUsers()?.let { chatUsers = it.distinctBy { u -> u.uid }; chatUsersLoaded = true; cacheChat() }
    }

    private fun cacheChat() {
        val us = chatUsers; val ms = messages.filter { !it.temp }.takeLast(300)
        scope.launch(Dispatchers.Default) {
            runCatching {
                val ua = JSONArray(); us.forEach { ua.put(JSONObject().put("u", it.uid).put("n", it.name).put("e", it.email).put("p", it.photo ?: JSONObject.NULL).put("l", it.lastActive ?: JSONObject.NULL)) }
                val ma = JSONArray(); ms.forEach { ma.put(JSONObject().put("i", it.id).put("u", it.uid).put("n", it.name).put("t", it.text).put("o", it.toUid ?: JSONObject.NULL).put("r", it.replyTo ?: JSONObject.NULL).put("c", it.createdAt).put("m", it.createdMs)) }
                cache.edit().putString("c_users", ua.toString()).putString("c_msgs", ma.toString()).apply()
            }
        }
    }

    private fun saveBlocksCache() {
        val atObj = JSONObject()
        blockedAt.forEach { (k, v) -> atObj.put(k, v) }
        cache.edit()
            .putString("blocks", JSONArray(blocked.toList()).toString())
            .putString("blocks_at", atObj.toString())
            .putString("blocked_by", JSONArray(blockedBy.toList()).toString())
            .apply()
    }

    private suspend fun loadBlocks() {
        val me = user?.id ?: return
        Api.blocks(me)?.let { remote ->
            val mergedAt = HashMap(blockedAt)
            val now = System.currentTimeMillis()
            for ((uid, ts) in remote) {
                if (ts > 0L) mergedAt[uid] = ts
                else if (uid !in mergedAt) mergedAt[uid] = now
            }
            mergedAt.keys.retainAll(remote.keys)
            blocked = remote.keys.toSet()
            blockedAt = mergedAt
            saveBlocksCache()
        }
        Api.blockedBy(me)?.let { remoteBy ->
            if (remoteBy.isNotEmpty()) {
                blockedByReadable = true
                blockedBy = remoteBy
                saveBlocksCache()
            } else if (blockedByReadable) {
                blockedBy = emptySet()
                saveBlocksCache()
            }
        }
    }

    fun blockContact(uid: String, name: String) {
        val me = user?.id ?: return
        val prevBlocked = blocked
        val prevAt = blockedAt
        val now = System.currentTimeMillis()
        blocked = blocked + uid
        blockedAt = blockedAt + (uid to now)
        typingFrom.remove(uid)
        saveBlocksCache()
        rt?.sendBlockUpdate(me, uid, true)
        scope.launch {
            if (Api.blockUser(me, uid)) {
                toast("$name blocked")
            } else {
                blocked = prevBlocked
                blockedAt = prevAt
                saveBlocksCache()
                rt?.sendBlockUpdate(me, uid, false)
                toast("Couldn't block")
            }
        }
    }

    fun unblockContact(uid: String, name: String) {
        val me = user?.id ?: return
        val prevBlocked = blocked
        val prevAt = blockedAt
        blocked = blocked - uid
        blockedAt = blockedAt - uid
        saveBlocksCache()
        rt?.sendBlockUpdate(me, uid, false)
        scope.launch {
            if (Api.unblockUser(me, uid)) {
                toast("$name unblocked")
            } else {
                blocked = prevBlocked
                blockedAt = prevAt
                saveBlocksCache()
                rt?.sendBlockUpdate(me, uid, true)
                toast("Couldn't unblock")
            }
        }
    }

    private fun onRealtimeMessage(m: Msg) {
        val me = user?.id ?: return
        if (m.uid != me && m.toUid != me) return
        if (m.uid != me && m.uid in blocked) {
            if (m.id > 0L) {
                seenIds.add(m.id)
                val l = lastId
                if (l == null || m.id > l) lastId = m.id
            }
            return
        }
        // If someone who had us blocked sends us a message, they clearly unblocked us
        if (m.uid != me && m.uid in blockedBy) {
            blockedBy = blockedBy - m.uid
            saveBlocksCache()
        }
        if (m.id > 0L) {
            if (!seenIds.add(m.id)) return
            val keep = messages.filterNot { t -> t.temp && t.uid == m.uid && t.toUid == m.toUid && t.text == m.text }
            messages = (keep + m).distinctBy { it.id }
            val l = lastId
            if (l == null || m.id > l) lastId = m.id
            cacheChat()
            notifyFresh(listOf(m))
        } else {
            val dup = messages.any { it.uid == m.uid && it.toUid == m.toUid && it.text == m.text && kotlin.math.abs(it.createdMs - m.createdMs) < 15_000L }
            if (dup) return
            val local = m.copy(id = tempSeq--, temp = true)
            messages = messages + local
        }
    }

    private suspend fun fetchMessages() {
        val rows = Api.messages(lastId) ?: return
        if (rows.isEmpty()) { return }
        val fresh = rows.filter { seenIds.add(it.id) }
        if (fresh.isEmpty()) return
        val visible = fresh.filter { !isBlockedMsg(it) }
        val pending = messages.filter { t -> t.temp && visible.none { f -> f.uid == t.uid && f.toUid == t.toUid && f.text == t.text } }
        messages = (messages.filter { !it.temp } + visible + pending).distinctBy { it.id }
        lastId = rows.last().id
        cacheChat()
        notifyFresh(visible)
    }

    private suspend fun syncState() {
        if (Api.token == null) return
        if (reactionPending == 0) {
            Api.reactions()?.let { r ->
                fun sig(l: List<Reaction>) = l.map { "${it.messageId}:${it.uid}:${it.emoji}" }.sorted()
                if (sig(r) != sig(reactions)) reactions = r
            }
        }
        Api.liveMessageIds()?.let { ids ->
            if (ids.isNotEmpty()) {
                val set = ids.toSet(); val max = ids.first(); val min = if (ids.size >= 400) ids.last() else Long.MIN_VALUE
                val keep = messages.filter { it.temp || it.id > max || it.id < min || it.id in set }
                if (keep.size != messages.size) messages = keep
            }
        }
    }

    fun markRead(uid: String) {
        readMap = readMap + (uid to System.currentTimeMillis())
        prefs.edit().putString("read", JSONObject(readMap as Map<*, *>).toString()).apply()
    }

    fun openThread(u: ChatUser) { thread = u; reply = null; markRead(u.uid) }
    fun closeThread() { thread = null; reply = null; sheetMsg = null }

    fun threadMessages(): List<Msg> {
        val t = thread ?: return emptyList()
        val me = user?.id ?: return emptyList()
        return messages.filter {
            ((it.uid == me && it.toUid == t.uid) || (it.uid == t.uid && it.toUid == me)) && !isBlockedMsg(it)
        }
    }

    fun sendText(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        post(clean)
    }

    private fun post(text: String) {
        val u = user ?: return
        val to = thread?.uid ?: return
        if (isBlockedEither(to)) { toast("Can't send message"); return }
        val rep = reply; reply = null
        val tid = tempSeq--
        val local = Msg(tid, u.id, u.displayName, text, to, rep?.id, java.time.Instant.now().toString(), System.currentTimeMillis(), true)
        messages = messages + local
        rt?.sendChatBroadcast(local)
        scope.launch { deliver(u, tid, text, to, rep?.id) }
    }

    private fun outboxLoad(): JSONArray = runCatching { JSONArray(cache.getString("outbox", "[]")) }.getOrDefault(JSONArray())
    private fun outboxAdd(tid: Long, text: String, to: String, reply: Long?, startMs: Long) {
        val a = outboxLoad(); a.put(JSONObject().put("i", tid).put("t", text).put("to", to).put("r", reply ?: JSONObject.NULL).put("s", startMs))
        cache.edit().putString("outbox", a.toString()).apply()
    }
    private fun outboxRemove(tid: Long) {
        val a = outboxLoad(); val n = JSONArray()
        for (i in 0 until a.length()) if (a.getJSONObject(i).optLong("i") != tid) n.put(a.getJSONObject(i))
        cache.edit().putString("outbox", n.toString()).apply()
    }
    /** Re-sends anything still queued from a previous session (WhatsApp-style: messages wait for the network, never time out). */
    private fun resumeOutbox() {
        if (outboxResumed) return
        val u = user ?: return
        outboxResumed = true
        val a = outboxLoad(); if (a.length() == 0) return
        cache.edit().putString("outbox", "[]").apply()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val tid = tempSeq--; val to = o.optString("to"); val text = o.optString("t")
            val rep = if (o.isNull("r")) null else o.optLong("r")
            val start = o.optLong("s", System.currentTimeMillis())
            messages = messages + Msg(tid, u.id, u.displayName, text, to, rep, java.time.Instant.ofEpochMilli(start).toString(), start, true)
            scope.launch { deliver(u, tid, text, to, rep, start) }
        }
    }

    private suspend fun deliver(u: User, tid: Long, text: String, to: String, replyId: Long?, startMs: Long = System.currentTimeMillis()) {
        outboxAdd(tid, text, to, replyId, startMs)
        val since = java.time.Instant.ofEpochMilli(startMs - 5000).toString()
        var attempt = 0
        while (true) {
            if (user?.id != u.id) return
            if (attempt > 0) Api.findSent(u.id, to, text, since)?.let { finishSend(it, tid); return }
            val (code, saved) = Api.sendMessageEx(u.id, u.displayName, text, to, replyId?.takeIf { it > 0 })
            if (saved != null) { finishSend(saved, tid); return }
            // permanent rejection (not a network/server problem): give up
            if (code in 400..499 && code != 401 && code != 408 && code != 429) {
                outboxRemove(tid); messages = messages.filter { it.id != tid }; toast("Couldn't send message"); return
            }
            attempt++
            delay(minOf(1500L * attempt, 12_000L))
        }
    }

    private fun finishSend(saved: Msg, tid: Long) {
        outboxRemove(tid)
        seenIds.add(saved.id); renderedIds.add(saved.id)
        messages = if (messages.any { it.id == saved.id }) messages.filter { it.id != tid }
        else messages.map { if (it.id == tid) saved else it }
        val l = lastId
        if (l == null || saved.id > l) lastId = saved.id
        cacheChat()
        rt?.sendChatBroadcast(saved)
    }

    fun sendVoice(f: File, secs: Int) {
        val u = user ?: return
        val to = thread?.uid ?: return
        if (isBlockedEither(to)) { runCatching { f.delete() }; toast("Can't send message"); return }
        val rep = reply; reply = null
        val tid = tempSeq--
        val d = maxOf(1, secs)
        // show the bubble instantly, playable from the local file, then upload in the background
        messages = messages + Msg(tid, u.id, u.displayName, "[AUDIO::${f.absolutePath}#d=$d]", to, rep?.id, java.time.Instant.now().toString(), System.currentTimeMillis(), true)
        scope.launch {
            val bytes = withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { f.readBytes() }.getOrNull() }
            if (bytes == null) { messages = messages.filter { it.id != tid }; toast("Couldn't read recording"); return@launch }
            val hash = withContext(Dispatchers.Default) { Api.sha256Hex(bytes) }
            val fname = "voice_h_$hash.m4a"
            var url: String? = null; var tries = 0
            while (url == null) {
                if (user?.id != u.id) return@launch
                url = uploadMediaDedup(fname, "audio/mp4", bytes)
                if (url == null) { tries++; delay(minOf(2000L * tries, 15_000L)) }
            }
            runCatching { f.delete() }
            deliver(u, tid, "[AUDIO::$url#d=$d]", to, rep?.id)
        }
    }

    fun sendImages(uris: List<android.net.Uri>, caption: String) {
        val u = user ?: return
        val to = thread?.uid ?: return
        if (isBlockedEither(to)) { toast("Can't send message"); return }
        if (uris.isEmpty()) return
        val cap = caption.trim()
        val rep = reply; reply = null
        val nowMs = System.currentTimeMillis()
        val nowIso = java.time.Instant.ofEpochMilli(nowMs).toString()
        uris.forEachIndexed { idx, uri ->
            val msgCap = if (idx == uris.lastIndex) cap else ""
            val repId = if (idx == 0) rep?.id else null
            val tid = tempSeq--
            val isLocalFile = uri.scheme == "file" && uri.path != null
            val previewRef = if (isLocalFile) uri.path!! else uri.toString()
            val previewTag = if (previewRef.endsWith(".gif", true)) "GIF" else "IMG"
            val localText = if (msgCap.isNotBlank()) "[$previewTag::$previewRef]\n$msgCap" else "[$previewTag::$previewRef]"
            // Show bubble immediately (0 ms) before compression/upload
            messages = messages + Msg(tid, u.id, u.displayName, localText, to, repId, nowIso, nowMs + idx, true)

            scope.launch {
                val prepared = prewarmCache.remove(uri.toString()) ?: prepareChatImage(uri)
                if (prepared == null) {
                    messages = messages.filter { it.id != tid }
                    if (isLocalFile) runCatching { File(uri.path!!).delete() }
                    toast("Couldn't read image")
                    return@launch
                }
                val (bytes, mime, ext) = prepared
                if (bytes.size > 10 * 1024 * 1024) {
                    messages = messages.filter { it.id != tid }
                    if (isLocalFile) runCatching { File(uri.path!!).delete() }
                    toast("Image is too big (max 10 MB)")
                    return@launch
                }
                val hash = withContext(Dispatchers.Default) { Api.sha256Hex(bytes) }
                val isGif = mime == "image/gif" || ext == "gif"
                val prefix = if (isGif) "chat_gif_h_" else "chat_h_"
                val fname = "$prefix$hash.$ext"
                var url: String? = null; var tries = 0
                while (url == null) {
                    if (user?.id != u.id) {
                        if (isLocalFile) runCatching { File(uri.path!!).delete() }
                        return@launch
                    }
                    url = uploadMediaDedup(fname, mime, bytes)
                    if (url == null) { tries++; delay(minOf(1500L * tries, 10_000L)) }
                }
                if (isLocalFile) runCatching { File(uri.path!!).delete() }
                val tag = if (isGif) "GIF" else "IMG"
                val remoteText = if (msgCap.isNotBlank()) "[$tag::$url]\n$msgCap" else "[$tag::$url]"
                deliver(u, tid, remoteText, to, repId)
            }
        }
    }

    fun onTypingInput() {
        val u = user ?: return
        val t = thread ?: return
        if (isBlockedEither(t.uid)) return
        val now = System.currentTimeMillis()
        if (now - lastTyping < 1500) return
        lastTyping = now
        rt?.sendTyping(u.id, t.uid)
    }

    fun react(mid: Long, emoji: String) {
        val u = user ?: return
        val t = thread
        if (t != null && isBlockedEither(t.uid)) return
        if (mid <= 0) return
        val cur = reactions.firstOrNull { it.messageId == mid && it.uid == u.id }
        val same = cur != null && cur.emoji == emoji
        reactions = reactions.filter { !(it.messageId == mid && it.uid == u.id) } + if (same) emptyList<Reaction>() else listOf(Reaction(mid, u.id, emoji))
        if (!same) bursts[mid] = ((bursts[mid]?.first ?: 0) + 1) to emoji
        reactionPending++
        scope.launch {
            if (same) Api.clearReaction(mid, u.id) else Api.setReaction(mid, u.id, emoji)
            reactionPending--
        }
    }

    fun deleteMessage(m: Msg) = deleteMessages(listOf(m))

    fun deleteMessages(list: List<Msg>) {
        val u = user ?: return
        val targets = list.filter { it.uid == u.id && it.id > 0 }
        if (targets.isEmpty()) return
        val ids = targets.map { it.id }.toSet()
        val old = messages
        messages = messages.filter { it.id !in ids }
        reactions = reactions.filter { it.messageId !in ids }
        scope.launch {
            var failed = 0
            for (m in targets) {
                if (!Api.deleteMessage(m.id)) failed++
            }
            if (failed > 0) {
                messages = old
                toast("Couldn't delete some messages (not allowed)")
            }
        }
    }
}
