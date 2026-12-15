package com.primemonir.loader.core

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.primemonir.loader.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest

object UpdateChecker {

    const val EXPECTED_PACKAGE_ID = "com.primemonir.loader"

    const val TRUSTED_PUBLISHER_CERT_SHA256 =
        "38F63974FD13DA21F371EF32E38B3A20C10F822B13235F1E729AE57C20B6BFC3"

    val TRUSTED_PUBLISHER_CERTS_SHA256: Set<String> = setOf(TRUSTED_PUBLISHER_CERT_SHA256)

    const val MAX_REDIRECTS = 5
    const val MAX_API_JSON_BYTES = 512L * 1024L
    const val MAX_CHECKSUM_BYTES = 4096L
    const val MAX_APK_BYTES = 64L * 1024L * 1024L
    const val MIN_APK_BYTES = 100_000L

    val TRUSTED_OTA_HOSTS: Set<String> = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    private val strictSha256Regex = Regex("^[a-fA-F0-9]{64}$")

    fun normalizeHexDigest(raw: String): String =
        raw.replace(":", "").replace(Regex("\\s+"), "").uppercase()

    fun parseAndValidateSha256(rawChecksumFile: String): String? {
        val token = rawChecksumFile.trim().split(Regex("\\s+")).firstOrNull()?.trim().orEmpty()
        return if (strictSha256Regex.matches(token)) token.lowercase() else null
    }

    fun verifySha256Match(expectedHex: String?, actualHex: String): Boolean {
        if (expectedHex.isNullOrBlank() || !strictSha256Regex.matches(expectedHex)) return false
        if (!strictSha256Regex.matches(actualHex)) return false
        return expectedHex.equals(actualHex, ignoreCase = true)
    }

    fun validateTrustedOtaUrl(rawUrl: String, allowedHosts: Set<String> = TRUSTED_OTA_HOSTS): Pair<Boolean, String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false to "Empty OTA URL."
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false to "Malformed OTA URL."
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "https") return false to "Insecure URL scheme '$scheme' rejected (HTTPS required)."
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank() || host !in allowedHosts) {
            return false to "Untrusted OTA host '$host' rejected."
        }
        if (uri.userInfo != null) return false to "URL userInfo credentials rejected."
        return true to host
    }

    fun resolveAndValidateRedirect(
        currentUrl: String,
        locationHeader: String?,
        redirectCount: Int,
        allowedHosts: Set<String> = TRUSTED_OTA_HOSTS
    ): Pair<String?, String> {
        if (redirectCount >= MAX_REDIRECTS) {
            return null to "Exceeded maximum redirect limit ($MAX_REDIRECTS)."
        }
        val loc = locationHeader?.trim().orEmpty()
        if (loc.isBlank()) return null to "Redirect response missing Location header."
        val resolved = runCatching { URI(currentUrl).resolve(loc).toString() }.getOrNull()
            ?: return null to "Malformed redirect Location '$loc'."
        val (ok, reason) = validateTrustedOtaUrl(resolved, allowedHosts)
        return if (ok) resolved to "" else null to "Redirect blocked: $reason"
    }

    suspend fun copyBoundedStream(
        input: InputStream,
        maxBytes: Long,
        onChunk: (bytes: ByteArray, length: Int, totalSoFar: Long) -> Unit
    ): Pair<Long, String?> {
        val buf = ByteArray(16384)
        var total = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buf)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                return total to "Download exceeded maximum allowed size (${maxBytes / (1024 * 1024)} MB limit)."
            }
            onChunk(buf, read, total)
        }
        return total to null
    }

    fun validateApkMetadataAndSignature(
        apkPackageName: String,
        expectedPackageName: String,
        apkVersionCode: Long,
        installedVersionCode: Long,
        apkVersionName: String,
        downloadedApkCertsSha256: Set<String>,
        installedAppCertsSha256: Set<String>,
        trustedPublisherPins: Set<String> = TRUSTED_PUBLISHER_CERTS_SHA256
    ): Pair<Boolean, String> {
        if (apkPackageName.isBlank() || apkPackageName != expectedPackageName) {
            return false to "Package identity mismatch: APK is '$apkPackageName', expected '$expectedPackageName'."
        }
        if (apkVersionCode <= installedVersionCode) {
            return false to "Version downgrade or duplicate blocked: APK versionCode ($apkVersionCode) <= installed ($installedVersionCode)."
        }
        if (apkVersionName.isBlank()) {
            return false to "APK versionName is blank — update rejected."
        }
        return verifySigningContinuity(downloadedApkCertsSha256, installedAppCertsSha256, trustedPublisherPins)
    }

    fun verifySigningContinuity(
        downloadedApkCertsSha256: Set<String>,
        installedAppCertsSha256: Set<String>,
        trustedPublisherPins: Set<String> = TRUSTED_PUBLISHER_CERTS_SHA256
    ): Pair<Boolean, String> {
        val normApk = downloadedApkCertsSha256.map(::normalizeHexDigest).filter { strictSha256Regex.matches(it) }.toSet()
        val normInstalled = installedAppCertsSha256.map(::normalizeHexDigest).filter { strictSha256Regex.matches(it) }.toSet()
        val normTrusted = trustedPublisherPins.map(::normalizeHexDigest).filter { strictSha256Regex.matches(it) }.toSet()

        if (normApk.isEmpty()) return false to "Downloaded APK has no readable signing certificate — installation rejected."
        if (normTrusted.isEmpty() || normApk.intersect(normTrusted).isEmpty()) {
            return false to "Untrusted publisher signature! APK certificate does not match pinned PRIME MÔNÎR signing key."
        }
        if (normInstalled.isEmpty()) return false to "Could not verify installed package signing certificate for continuity."
        if (normApk.intersect(normInstalled).isEmpty()) {
            return false to "Signing certificate continuity mismatch with installed app — update blocked."
        }
        return true to "Package identity, version upgrade & signing certificate continuity verified."
    }

    fun verifySigningContinuity(
        downloadedApkCertsSha256: Set<String>,
        installedAppCertsSha256: Set<String>,
        trustedPublisherSha256: String
    ): Pair<Boolean, String> = verifySigningContinuity(
        downloadedApkCertsSha256,
        installedAppCertsSha256,
        if (trustedPublisherSha256.isBlank()) emptySet() else setOf(trustedPublisherSha256)
    )

    private suspend fun openTrustedConnection(
        initialUrl: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        acceptHeader: String? = null
    ): Pair<HttpURLConnection?, String> {
        var current = initialUrl
        var redirects = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val (okUrl, urlErr) = validateTrustedOtaUrl(current)
            if (!okUrl) return null to urlErr

            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", "PrimeLoader/${BuildConfig.VERSION_NAME}")
                if (acceptHeader != null) setRequestProperty("Accept", acceptHeader)
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                val (nextUrl, redirErr) = resolveAndValidateRedirect(current, loc, redirects)
                if (nextUrl == null) return null to redirErr
                current = nextUrl
                redirects++
                continue
            }
            return conn to ""
        }
    }

    suspend fun checkLatestRelease(): UpdateStatus = withContext(Dispatchers.IO) {
        val currentVersion = BuildConfig.VERSION_NAME
        val endpoint = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest"
        var conn: HttpURLConnection? = null
        try {
            val (opened, err) = openTrustedConnection(endpoint, 7000, 7000, "application/vnd.github+json")
            if (opened == null) {
                return@withContext UpdateStatus(
                    checking = false, checked = true, hasUpdate = false, isOfflineOrError = true,
                    latestTag = "v$currentVersion", message = "Update check blocked: $err"
                )
            }
            conn = opened
            val code = conn.responseCode
            if (code == 404) {
                return@withContext UpdateStatus(
                    checking = false, checked = true, hasUpdate = false, isOfflineOrError = false,
                    latestTag = "v$currentVersion", message = "Running latest release (v$currentVersion)."
                )
            }
            if (code != 200) {
                return@withContext UpdateStatus(
                    checking = false, checked = true, hasUpdate = false, isOfflineOrError = true,
                    latestTag = "v$currentVersion", message = "GitHub API returned HTTP $code."
                )
            }
            val baos = ByteArrayOutputStream()
            val (_, sizeErr) = conn.inputStream.use { ins ->
                copyBoundedStream(ins, MAX_API_JSON_BYTES) { b, len, _ -> baos.write(b, 0, len) }
            }
            if (sizeErr != null) {
                return@withContext UpdateStatus(
                    checking = false, checked = true, hasUpdate = false, isOfflineOrError = true,
                    latestTag = "v$currentVersion", message = "GitHub API response rejected: $sizeErr"
                )
            }

            val json = JSONObject(baos.toString(Charsets.UTF_8.name()))
            val tag = json.optString("tag_name", "v$currentVersion")
            val notes = json.optString("body", "").take(360)
            val defaultRelUrl = "https://github.com/${BuildConfig.GITHUB_REPO}/releases"
            val rawHtmlUrl = json.optString("html_url", defaultRelUrl)
            val htmlUrl = if (validateTrustedOtaUrl(rawHtmlUrl).first) rawHtmlUrl else defaultRelUrl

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
            val missingChecksum = isNewer && shaUrl.isBlank()
            UpdateStatus(
                checking = false, checked = true, hasUpdate = isNewer, isOfflineOrError = false,
                latestTag = tag, releaseNotes = notes, releaseUrl = htmlUrl,
                apkDownloadUrl = apkUrl, sha256Url = shaUrl,
                message = when {
                    missingChecksum -> "Release $tag is missing mandatory .apk.sha256 checksum — auto-install blocked."
                    isNewer -> "New release $tag available (SHA-256 + package/version/signature verified)."
                    else -> "You are using the latest version (v$currentVersion)."
                }
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            UpdateStatus(
                checking = false, checked = true, hasUpdate = false, isOfflineOrError = true,
                latestTag = "v$currentVersion",
                message = "Unable to reach GitHub: ${e.localizedMessage ?: "No internet connection"}"
            )
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadAndInstallWithRoot(
        context: Context,
        apkUrl: String,
        sha256Url: String = "",
        onProgress: (Int) -> Unit
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (apkUrl.isBlank()) return@withContext false to "No APK asset attached to release."
        if (sha256Url.isBlank()) return@withContext false to "Mandatory .apk.sha256 checksum asset is missing — update rejected."

        val (okApkUrl, apkUrlErr) = validateTrustedOtaUrl(apkUrl)
        if (!okApkUrl) return@withContext false to "APK URL rejected: $apkUrlErr"
        val (okShaUrl, shaUrlErr) = validateTrustedOtaUrl(sha256Url)
        if (!okShaUrl) return@withContext false to "Checksum URL rejected: $shaUrlErr"

        val expectedHash = fetchExpectedSha256(sha256Url)
            ?: return@withContext false to "Mandatory SHA-256 checksum could not be fetched or is malformed — update rejected."

        val localApk = File(context.cacheDir, "prime_loader_update.apk")
        val tmpApk = "/data/local/tmp/prime_loader_update.apk"
        var conn: HttpURLConnection? = null
        try {
            val (opened, openErr) = openTrustedConnection(apkUrl, 15000, 30000)
            if (opened == null) return@withContext false to "Download blocked: $openErr"
            conn = opened

            if (conn.responseCode !in 200..299) return@withContext false to "Download failed (HTTP ${conn.responseCode})."
            val declaredLen = conn.contentLengthLong
            if (declaredLen > MAX_APK_BYTES) {
                return@withContext false to "APK Content-Length ($declaredLen bytes) exceeds 64 MB safety cap."
            }
            val (downloadedBytes, sizeErr) = conn.inputStream.use { input ->
                localApk.outputStream().buffered().use { out ->
                    copyBoundedStream(input, MAX_APK_BYTES) { buf, len, soFar ->
                        out.write(buf, 0, len)
                        onProgress(computeDownloadProgressPercent(soFar, declaredLen))
                    }
                }
            }
            if (sizeErr != null) return@withContext false to sizeErr
            if (!localApk.exists() || downloadedBytes < MIN_APK_BYTES) {
                return@withContext false to "Downloaded APK is incomplete ($downloadedBytes bytes)."
            }

            val actualHash = computeFileSha256(localApk)
            if (!verifySha256Match(expectedHash, actualHash)) {
                return@withContext false to "SHA-256 checksum mismatch! Update aborted."
            }

            val apkPkgInfo = readApkPackageInfo(context, localApk.absolutePath)
                ?: return@withContext false to "Could not parse downloaded APK package metadata — update rejected."
            val installedPkgInfo = readInstalledPackageInfo(context, context.packageName)
                ?: return@withContext false to "Could not read installed package metadata — update rejected."

            val (validOk, validMsg) = validateApkMetadataAndSignature(
                apkPackageName = apkPkgInfo.packageName.orEmpty(),
                expectedPackageName = context.packageName,
                apkVersionCode = getLongVersionCode(apkPkgInfo),
                installedVersionCode = getLongVersionCode(installedPkgInfo),
                apkVersionName = apkPkgInfo.versionName.orEmpty(),
                downloadedApkCertsSha256 = extractCertDigests(apkPkgInfo),
                installedAppCertsSha256 = extractCertDigests(installedPkgInfo)
            )
            if (!validOk) return@withContext false to validMsg

            onProgress(100)
            val stageRes = UniversalRootAdapter.exec(
                "cat '${localApk.absolutePath}' > '$tmpApk' && chmod 644 '$tmpApk'",
                timeoutMs = 15_000L
            )
            if (!stageRes.succeeded) {
                UniversalRootAdapter.exec("rm -f '$tmpApk'", timeoutMs = 3000L)
                return@withContext false to "Failed to stage verified APK: ${stageRes.combinedOutput.joinToString(" ")}"
            }

            val pkg = context.packageName
            val detachedInstaller = buildString {
                append("nohup sh -c '")
                append("pm install -r \"$tmpApk\" >/dev/null 2>&1; ")
                append("RC=\$?; ")
                append("rm -f \"$tmpApk\"; ")
                append("if [ \$RC -eq 0 ]; then ")
                append("sleep 1; ")
                append("am start -n $pkg/.MainActivity >/dev/null 2>&1 || monkey -p $pkg -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; ")
                append("fi")
                append("' >/dev/null 2>&1 &")
            }
            val launchRes = UniversalRootAdapter.exec(detachedInstaller, timeoutMs = 8_000L)
            if (launchRes.succeeded) true to "Verified package, version, SHA-256 & signing continuity — installing via Root!"
            else {
                UniversalRootAdapter.exec("rm -f '$tmpApk'", timeoutMs = 3000L)
                false to "Installer launch failed: ${launchRes.combinedOutput.joinToString(" ")}"
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            false to "Auto-update error: ${e.localizedMessage ?: "Unknown"}"
        } finally {
            conn?.disconnect()
            runCatching { if (localApk.exists()) localApk.delete() }
        }
    }

    private fun readApkPackageInfo(context: Context, apkPath: String): PackageInfo? = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
        }
    }.getOrNull()

    private fun readInstalledPackageInfo(context: Context, packageName: String): PackageInfo? = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
        }
    }.getOrNull()

    private fun getLongVersionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()

    private fun extractCertDigests(pkgInfo: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val si = pkgInfo.signingInfo
            when {
                si == null -> emptyArray()
                si.hasMultipleSigners() -> si.apkContentsSigners
                else -> si.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures ?: emptyArray()
        }
        return sigs.map { sig ->
            val md = MessageDigest.getInstance("SHA-256")
            md.digest(sig.toByteArray()).joinToString("") { "%02X".format(it) }
        }.toSet()
    }

    private suspend fun fetchExpectedSha256(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val (opened, _) = openTrustedConnection(url, 7000, 7000)
            conn = opened ?: return null
            if (conn.responseCode !in 200..299) return null
            val baos = ByteArrayOutputStream()
            val (_, err) = conn.inputStream.use { ins ->
                copyBoundedStream(ins, MAX_CHECKSUM_BYTES) { b, len, _ -> baos.write(b, 0, len) }
            }
            if (err != null) null else parseAndValidateSha256(baos.toString(Charsets.UTF_8.name()))
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun computeFileSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16384)
            var r: Int
            while (input.read(buf).also { r = it } != -1) md.update(buf, 0, r)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    internal fun computeDownloadProgressPercent(downloadedBytes: Long, declaredContentLength: Long): Int =
        if (declaredContentLength > 0L) {
            ((downloadedBytes * 95L) / declaredContentLength).toInt().coerceIn(0, 95)
        } else {
            // Unknown chunked length: report bounded monotonic progress without jumping to 95% on chunk 1
            ((downloadedBytes * 90L) / (12L * 1024L * 1024L)).toInt().coerceIn(1, 90)
        }

    fun compareSemVer(remote: String, local: String): Int {
        val r = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val l = local.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val rv = r.getOrElse(i) { 0 }; val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }
}
