package com.primemonir.loader.core

import android.content.Context
import com.primemonir.loader.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object UpdateChecker {

    suspend fun checkLatestRelease(): UpdateStatus = withContext(Dispatchers.IO) {
        val currentVersion = BuildConfig.VERSION_NAME
        val endpoint = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest"
        try {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "PrimeLoader/$currentVersion")
            }
            val code = conn.responseCode
            if (code == 404) {
                return@withContext UpdateStatus(
                    checking = false, checked = true, hasUpdate = false, isOfflineOrError = false,
                    latestTag = "v$currentVersion",
                    message = "You are already on the latest version (v$currentVersion)."
                )
            }
            if (code != 200) {
                return@withContext UpdateStatus(
                    checking = false, checked = true, hasUpdate = false, isOfflineOrError = true,
                    latestTag = "v$currentVersion",
                    message = "GitHub API returned HTTP $code. Please try again shortly."
                )
            }
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val tag = json.optString("tag_name", "v$currentVersion")
            val notes = json.optString("body", "").take(360)
            val htmlUrl = json.optString("html_url", "https://github.com/${BuildConfig.GITHUB_REPO}/releases")

            var apkUrl = ""
            var shaUrl = ""
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val item = assets.optJSONObject(i) ?: continue
                    val name = item.optString("name", "")
                    val url = item.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && apkUrl.isBlank()) apkUrl = url
                    if (name.endsWith(".apk.sha256", ignoreCase = true) && shaUrl.isBlank()) shaUrl = url
                }
            }

            val isNewer = compareSemVer(tag.removePrefix("v").trim(), currentVersion) > 0
            UpdateStatus(
                checking = false, checked = true, hasUpdate = isNewer, isOfflineOrError = false,
                latestTag = tag, releaseNotes = notes, releaseUrl = htmlUrl,
                apkDownloadUrl = apkUrl, sha256Url = shaUrl,
                message = if (isNewer) "New version $tag is ready to install via Root."
                else "You are using the latest version (v$currentVersion)."
            )
        } catch (e: Exception) {
            UpdateStatus(
                checking = false, checked = true, hasUpdate = false, isOfflineOrError = true,
                latestTag = "v$currentVersion",
                message = "Unable to reach GitHub: ${e.localizedMessage ?: "No internet connection"}"
            )
        }
    }

    suspend fun downloadAndInstallWithRoot(
        context: Context,
        apkUrl: String,
        sha256Url: String = "",
        onProgress: (Int) -> Unit
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (apkUrl.isBlank()) return@withContext false to "No APK asset attached to release."
        val localApk = File(context.cacheDir, "prime_loader_update.apk")
        val tmpApk = "/data/local/tmp/prime_loader_update.apk"
        try {
            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "PrimeLoader/${BuildConfig.VERSION_NAME}")
            }
            if (conn.responseCode !in 200..299) return@withContext false to "Download failed (HTTP ${conn.responseCode})."
            val total = conn.contentLengthLong.coerceAtLeast(1L)
            var downloaded = 0L
            conn.inputStream.use { input ->
                localApk.outputStream().use { out ->
                    val buf = ByteArray(16384)
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        out.write(buf, 0, read)
                        downloaded += read
                        onProgress(((downloaded * 100L) / total).toInt().coerceIn(0, 99))
                    }
                    out.flush()
                }
            }
            if (!localApk.exists() || localApk.length() < 100_000L) return@withContext false to "Downloaded APK incomplete."

            if (sha256Url.isNotBlank()) {
                val expectedHash = fetchExpectedSha256(sha256Url)
                if (expectedHash.length == 64) {
                    val actualHash = computeFileSha256(localApk)
                    if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                        localApk.delete()
                        return@withContext false to "SHA-256 mismatch! Download aborted for safety."
                    }
                }
            }

            onProgress(100)
            val (stageCode, stageOut) = RootShellManager.runDirectSuCommand(
                "cat '${localApk.absolutePath}' > '$tmpApk' && chmod 644 '$tmpApk'"
            )
            localApk.delete()
            if (stageCode != 0) return@withContext false to "Failed to stage APK: ${stageOut.joinToString(" ")}"

            val pkg = context.packageName
            val detachedInstaller = buildString {
                append("nohup sh -c '")
                append("pm install -r -d \"$tmpApk\" >/dev/null 2>&1; ")
                append("RC=\$?; ")
                append("rm -f \"$tmpApk\"; ")
                append("if [ \$RC -eq 0 ]; then ")
                append("sleep 1; ")
                append("am start -n $pkg/.MainActivity >/dev/null 2>&1 || monkey -p $pkg -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; ")
                append("fi")
                append("' >/dev/null 2>&1 &")
            }
            val (launchCode, launchOut) = RootShellManager.runDirectSuCommand(detachedInstaller)
            if (launchCode == 0) true to "Installing verified update via Root — app will relaunch automatically!"
            else false to "Installer launch failed: ${launchOut.joinToString(" ")}"
        } catch (e: Exception) {
            localApk.delete()
            false to "Auto-update error: ${e.localizedMessage ?: "Unknown"}"
        }
    }

    private fun fetchExpectedSha256(url: String): String = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 6000
            readTimeout = 6000
            setRequestProperty("User-Agent", "PrimeLoader/${BuildConfig.VERSION_NAME}")
        }
        if (conn.responseCode in 200..299) {
            conn.inputStream.bufferedReader().readText().trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        } else ""
    }.getOrDefault("")

    private fun computeFileSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16384)
            var r: Int
            while (input.read(buf).also { r = it } != -1) md.update(buf, 0, r)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun compareSemVer(remote: String, local: String): Int {
        val r = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val l = local.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val rv = r.getOrElse(i) { 0 }; val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }
}
