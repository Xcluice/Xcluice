package com.xcluice.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

/**
 * One-tap delta updater:
 *  1) Checks patch-manifest.json on the target GitHub Release.
 *  2) Matches the installed base.apk SHA-256 to a small XPT1 bsdiff patch (typically tens of KB).
 *  3) Downloads only the patch, reconstructs the exact signed APK via BsPatch (SHA-256 verified),
 *     and launches the system installer.
 *  4) Falls back transparently to full APK download if no matching patch is available.
 */
object Updater {
    /** 0f..1f while downloading/patching, -1f idle, 2f = ready to install */
    var progress by mutableStateOf(-1f)
    var status by mutableStateOf("")
    var error by mutableStateOf<String?>(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile private var running = false
    @Volatile private var lastReport = 0L

    private fun reportProgress(p: Float, label: String? = null, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastReport < 60L) return
        lastReport = now
        mainScope.launch {
            progress = p
            if (label != null) status = label
        }
    }

    private fun reportError(msg: String?) {
        mainScope.launch { error = msg }
    }

    private fun sha256Full(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sha256Full(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1_048_576L -> "%.2f MB".format(bytes / 1_048_576.0)
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }

    private fun tryDeltaPatch(app: Context, apkUrl: String, out: File): Boolean {
        val base = apkUrl.substringBeforeLast('/', "")
        if (base.isEmpty() || !apkUrl.endsWith(".apk", ignoreCase = true)) return false
        val installed = runCatching { File(app.applicationInfo.sourceDir) }.getOrNull() ?: return false
        if (!installed.exists() || !installed.canRead()) return false

        reportProgress(0.02f, "Checking for smart patch…", true)
        val manifestText = runCatching {
            Api.http.newCall(Request.Builder().url("$base/patch-manifest.json").build()).execute().use { r ->
                if (r.isSuccessful) r.body?.string() else null
            }
        }.getOrNull() ?: return false

        val manifest = runCatching { JSONObject(manifestText) }.getOrNull() ?: return false
        if (manifest.optString("format") != "XPT1") return false
        val toSha = manifest.optString("toSha256").lowercase()
        val fullSize = manifest.optLong("fullSize", 0L)
        val patches = manifest.optJSONArray("patches") ?: return false

        val installedSha = runCatching { sha256Full(installed) }.getOrNull()?.lowercase() ?: return false
        var chosenFile: String? = null
        var chosenSize = 0L
        var chosenSha = ""
        for (i in 0 until patches.length()) {
            val o = patches.optJSONObject(i) ?: continue
            if (o.optString("fromSha256").equals(installedSha, ignoreCase = true)) {
                val sz = o.optLong("size", 0L)
                if (sz > 0L && (fullSize <= 0L || sz < (fullSize * 0.85).toLong())) {
                    chosenFile = o.optString("file").takeIf { it.isNotBlank() }
                    chosenSize = sz
                    chosenSha = o.optString("sha256").lowercase()
                    break
                }
            }
        }
        val patchName = chosenFile ?: return false
        val sizeText = formatSize(chosenSize)
        reportProgress(0.05f, "Downloading patch ($sizeText)…", true)

        val patchBytes = runCatching {
            Api.http.newCall(Request.Builder().url("$base/$patchName").build()).execute().use { r ->
                if (!r.isSuccessful) return@use null
                val body = r.body ?: return@use null
                val total = body.contentLength().coerceAtLeast(chosenSize.coerceAtLeast(1L))
                val baos = ByteArrayOutputStream(minOf(total.toInt(), 512 * 1024))
                var got = 0L
                body.byteStream().use { ins ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        baos.write(buf, 0, n)
                        got += n
                        val frac = 0.05f + 0.70f * (got.toFloat() / total).coerceIn(0f, 1f)
                        reportProgress(frac, "Downloading patch (${formatSize(got)} / $sizeText)…")
                    }
                }
                baos.toByteArray()
            }
        }.getOrNull() ?: return false

        if (chosenSha.isNotEmpty() && !sha256Full(patchBytes).equals(chosenSha, ignoreCase = true)) {
            return false
        }

        reportProgress(0.82f, "Applying $sizeText patch…", true)
        return runCatching {
            BsPatch.apply(installed, patchBytes, out)
            if (toSha.isNotEmpty() && !sha256Full(out).equals(toSha, ignoreCase = true)) {
                out.delete()
                false
            } else {
                reportProgress(0.99f, "Patch verified ($sizeText saved download)", true)
                true
            }
        }.onFailure {
            runCatching { out.delete() }
        }.getOrDefault(false)
    }

    fun start(ctx: Context, url: String) {
        val app = ctx.applicationContext
        if (android.os.Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            reportError("Allow Xcluice to install updates, then tap Update again")
            runCatching {
                app.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return
        }
        if (running) return
        running = true
        reportError(null)
        reportProgress(0f, "Preparing update…", true)
        scope.launch {
            try {
                val dir = File(app.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                val out = File(dir, "Xcluice.apk")

                // Tier 1: Tiny XPT1 binary delta patch (a few KB for small updates)
                val patched = tryDeltaPatch(app, url, out)

                // Tier 2: Full APK fallback (first upgrade after patch enablement or skipped versions)
                if (!patched) {
                    reportProgress(0.05f, "Downloading full update…", true)
                    Api.http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                        if (!r.isSuccessful) throw RuntimeException("HTTP " + r.code)
                        val body = r.body ?: throw RuntimeException("empty")
                        val total = body.contentLength().coerceAtLeast(1L)
                        var got = 0L
                        body.byteStream().use { ins ->
                            out.outputStream().use { os ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val n = ins.read(buf)
                                    if (n < 0) break
                                    os.write(buf, 0, n)
                                    got += n
                                    reportProgress(
                                        (got.toFloat() / total).coerceIn(0f, 0.99f),
                                        "Downloading (${formatSize(got)} / ${formatSize(total)})…"
                                    )
                                }
                            }
                        }
                    }
                }
                reportProgress(2f, "Ready to install", true)
                withContext(Dispatchers.Main.immediate) { install(app, out) }
            } catch (e: Exception) {
                reportError("Download failed. Check your connection and tap Update again")
                reportProgress(-1f, "", true)
            } finally {
                running = false
            }
        }
    }

    fun install(app: Context, f: File) {
        try {
            val uri = FileProvider.getUriForFile(app, app.packageName + ".fileprovider", f)
            app.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (e: Exception) {
            reportError("Couldn't open installer. Tap Install again")
        }
    }

    fun reinstall(app: Context) {
        val f = File(File(app.cacheDir, "updates"), "Xcluice.apk")
        if (f.exists() && f.length() > 0) install(app, f)
        else reportError("Update file missing. Tap Update again")
    }
}
