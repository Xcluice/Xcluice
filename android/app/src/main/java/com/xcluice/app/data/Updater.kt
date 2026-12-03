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
import java.io.File

/** One-tap update: downloads the new APK inside the app (with progress) and opens the system installer. */
object Updater {
    /** 0f..1f while downloading, -1f idle, 2f = ready to install */
    var progress by mutableStateOf(-1f)
    var error by mutableStateOf<String?>(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile private var running = false
    @Volatile private var lastReport = 0L

    private fun reportProgress(p: Float, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastReport < 60L) return
        lastReport = now
        mainScope.launch { progress = p }
    }

    private fun reportError(msg: String?) {
        mainScope.launch { error = msg }
    }

    fun start(ctx: Context, url: String) {
        val app = ctx.applicationContext
        // Android asks once for "install unknown apps" permission; send the user there and resume on return
        if (android.os.Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            reportError("Allow Xcluice to install updates, then tap Update again")
            runCatching {
                app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return
        }
        if (running) return
        running = true; reportError(null); reportProgress(0f, true)
        scope.launch {
            try {
                val dir = File(app.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                val out = File(dir, "Xcluice.apk")
                if (tryPatch(app, url, out)) {
                    reportProgress(2f, true)
                    withContext(Dispatchers.Main.immediate) { install(app, out) }
                    return@launch
                }
                reportProgress(0f, true)
                Api.http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) throw RuntimeException("HTTP " + r.code)
                    val body = r.body ?: throw RuntimeException("empty")
                    val total = body.contentLength().coerceAtLeast(1L)
                    var got = 0L
                    body.byteStream().use { ins -> out.outputStream().use { os ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = ins.read(buf); if (n < 0) break
                            os.write(buf, 0, n); got += n
                            reportProgress((got.toFloat() / total).coerceIn(0f, 0.99f))
                        }
                    } }
                }
                reportProgress(2f, true)
                withContext(Dispatchers.Main.immediate) { install(app, out) }
            } catch (e: Exception) {
                reportError("Download failed. Check your connection and tap Update again")
                reportProgress(-1f, true)
            } finally { running = false }
        }
    }

    /** Incremental update: fetch patch-from-<installed build> (a few hundred KB), apply to the installed APK. */
    private fun tryPatch(app: Context, url: String, out: File): Boolean = try {
        val pi = app.packageManager.getPackageInfo(app.packageName, 0)
        val cur = if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else @Suppress("DEPRECATION") pi.versionCode
        val purl = url.substringBeforeLast('/') + "/patch-from-$cur.bin"
        val data = Api.http.newCall(Request.Builder().url(purl).build()).execute().use { r ->
            if (!r.isSuccessful) return@use null
            val body = r.body ?: return@use null
            val total = body.contentLength().coerceAtLeast(1L)
            val bo = java.io.ByteArrayOutputStream()
            body.byteStream().use { ins ->
                val buf = ByteArray(32 * 1024); var got = 0L
                while (true) {
                    val n = ins.read(buf); if (n < 0) break
                    bo.write(buf, 0, n); got += n
                    reportProgress((got.toFloat() / total * 0.9f).coerceIn(0f, 0.9f))
                }
            }
            bo.toByteArray()
        }
        if (data == null) false else {
            BsPatch.apply(File(app.applicationInfo.sourceDir), data, out)
            true
        }
    } catch (e: Throwable) { out.delete(); false }

    fun install(app: Context, f: File) {
        try {
            val uri = FileProvider.getUriForFile(app, app.packageName + ".fileprovider", f)
            app.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: Exception) {
            reportError("Couldn't open installer. Tap Install again")
        }
    }

    fun reinstall(app: Context) {
        val f = File(File(app.cacheDir, "updates"), "Xcluice.apk")
        if (f.exists() && f.length() > 0) install(app, f) else reportError("Update file missing. Tap Update again")
    }
}
