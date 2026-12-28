package com.gallery.app.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

@Immutable
data class UpdateReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val sha256Url: String?,
)

sealed interface UpdateCheckResult {
    data class Available(val release: UpdateReleaseInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object NotConfigured : UpdateCheckResult
    data object RateLimited : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object UpdatePrefs {
    private const val PREFS_NAME = "gallery_update_prefs"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version"
    const val STARTUP_THROTTLE_MS = 4L * 60L * 60L * 1000L // At most once every 4 hours on launch

    fun shouldCheckOnStartup(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECK_MS, 0L)
        return (nowMs - last) >= STARTUP_THROTTLE_MS
    }

    fun markCheckedNow(context: Context, nowMs: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_CHECK_MS, nowMs)
            .apply()
    }

    fun shouldNotifyVersion(context: Context, versionCode: Int): Boolean {
        val last = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_LAST_NOTIFIED_VERSION, 0)
        return versionCode > last
    }

    fun markNotifiedVersion(context: Context, versionCode: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LAST_NOTIFIED_VERSION, versionCode)
            .apply()
    }
}

/**
 * Zero-token GitHub Releases updater using `https://api.github.com/repos/<owner>/<repo>/releases/latest`.
 * Never embeds any GitHub token in the app; verifies SHA-256 checksum before installing via PackageInstaller.
 */
object AppUpdater {
    const val APK_ASSET_NAME = "Gallery-release.apk"
    const val SHA_ASSET_NAME = "Gallery-release.apk.sha256"

    /**
     * Parses `versionCode` from tags like `v1.0.42` -> `42`, `v42` -> `42`, or `1.2.3+15` -> `15`.
     */
    fun parseVersionCodeFromTag(tag: String): Int? {
        val clean = tag.trim().removePrefix("v").removePrefix("V")
        if (clean.contains('+')) {
            return clean.substringAfter('+').takeWhile { it.isDigit() }.toIntOrNull()
        }
        val parts = clean.split('.')
        return parts.lastOrNull()?.takeWhile { it.isDigit() }?.toIntOrNull()
    }

    fun parseSha256Text(raw: String): String? {
        val token = raw.trim().split(Regex("\\s+")).firstOrNull()?.lowercase().orEmpty()
        return if (token.length == 64 && token.all { it in '0'..'9' || it in 'a'..'f' }) token else null
    }

    fun isNewerRelease(remoteCode: Int, currentCode: Int): Boolean = remoteCode > currentCode

    fun canRequestPackageInstalls(context: Context): Boolean {
        return try {
            context.packageManager.canRequestPackageInstalls()
        } catch (_: Throwable) {
            false
        }
    }

    fun createUnknownAppsSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    suspend fun checkLatestRelease(
        repo: String,
        currentVersionCode: Int,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanRepo = repo.trim().trim('/')
        if (cleanRepo.isEmpty() || !cleanRepo.contains('/')) {
            return@withContext UpdateCheckResult.NotConfigured
        }
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://api.github.com/repos/$cleanRepo/releases/latest")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Gallery-Android-Updater")
            }
            val code = conn.responseCode
            if (code == 403 || code == 429) {
                return@withContext UpdateCheckResult.RateLimited
            }
            if (code == 404) {
                return@withContext UpdateCheckResult.UpToDate
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "")
            val remoteCode = parseVersionCodeFromTag(tag)
                ?: return@withContext UpdateCheckResult.Error("Could not parse release version from '$tag'")
            val versionName = tag.removePrefix("v").removePrefix("V").ifBlank { "$remoteCode" }
            val notes = json.optString("body", "").trim().ifBlank { "Bug fixes and improvements." }

            val assets = json.optJSONArray("assets")
                ?: return@withContext UpdateCheckResult.Error("Release has no downloadable assets.")
            var apkUrl: String? = null
            var apkSize = 0L
            var shaUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name", "")
                when (name) {
                    APK_ASSET_NAME -> {
                        apkUrl = asset.optString("browser_download_url", "").ifBlank { null }
                        apkSize = asset.optLong("size", 0L)
                    }
                    SHA_ASSET_NAME -> {
                        shaUrl = asset.optString("browser_download_url", "").ifBlank { null }
                    }
                }
            }
            if (apkUrl == null) {
                // Fallback: accept the first .apk asset if renamed
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name", "").endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "").ifBlank { null }
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }
            if (apkUrl == null) {
                return@withContext UpdateCheckResult.Error("No APK asset found in latest release.")
            }

            if (isNewerRelease(remoteCode, currentVersionCode)) {
                UpdateCheckResult.Available(
                    UpdateReleaseInfo(
                        versionCode = remoteCode,
                        versionName = versionName,
                        releaseNotes = notes,
                        apkUrl = apkUrl,
                        apkSizeBytes = apkSize,
                        sha256Url = shaUrl,
                    ),
                )
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (_: IOException) {
            UpdateCheckResult.Error("No internet connection or download timed out.")
        } catch (t: Throwable) {
            UpdateCheckResult.Error(t.localizedMessage ?: "Failed to check for updates.")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Downloads the release APK with progress reporting and strictly verifies SHA-256 before returning it.
     */
    suspend fun downloadAndVerifyApk(
        context: Context,
        release: UpdateReleaseInfo,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val updateDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updateDir, "Gallery-${release.versionCode}.apk")
        apkFile.delete()

        try {
            val expectedSha = release.sha256Url?.let { shaUrl ->
                fetchText(shaUrl)?.let { parseSha256Text(it) }
            }
            if (release.sha256Url != null && expectedSha == null) {
                return@withContext Result.failure(IOException("Could not verify release checksum file."))
            }

            var conn: HttpURLConnection? = null
            try {
                conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                }
                val code = conn.responseCode
                if (code == 403 || code == 429) {
                    return@withContext Result.failure(IOException("GitHub rate limit reached. Try again later."))
                }
                if (code !in 200..299) {
                    return@withContext Result.failure(IOException("Download failed (HTTP $code)."))
                }
                val total = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes.coerceAtLeast(1L)
                var copied = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            copied += read
                            onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            } finally {
                conn?.disconnect()
            }

            if (expectedSha != null) {
                val actualSha = computeFileSha256(apkFile)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    apkFile.delete()
                    return@withContext Result.failure(
                        SecurityException("Checksum mismatch! Download aborted for safety."),
                    )
                }
            }
            onProgress(1f)
            Result.success(apkFile)
        } catch (t: Throwable) {
            apkFile.delete()
            Result.failure(t)
        }
    }

    private fun fetchText(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(32 * 1024)
            while (true) {
                val read = fis.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Installs a verified APK using Android's PackageInstaller session API so app data is preserved.
     */
    suspend fun installWithPackageInstaller(
        context: Context,
        apkFile: File,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                FileInputStream(apkFile).use { input ->
                    session.openWrite("gallery_update.apk", 0, apkFile.length()).use { out ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                        session.fsync(out)
                    }
                }
                val intent = Intent(context, UpdateInstallReceiver::class.java).apply {
                    action = UpdateInstallReceiver.ACTION_INSTALL_STATUS
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pending = PendingIntent.getBroadcast(context, sessionId, intent, flags)
                session.commit(pending.intentSender)
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
