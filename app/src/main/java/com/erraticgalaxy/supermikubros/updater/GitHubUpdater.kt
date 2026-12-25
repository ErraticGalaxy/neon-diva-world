package com.erraticgalaxy.supermikubros.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.erraticgalaxy.supermikubros.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val isPrerelease: Boolean,
    val apkDownloadUrl: String?,
    val apkApiAssetUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo, val currentVersion: String) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * GitHub Releases Auto-Updater for Android APKs.
 * Supports both stable releases (/releases/latest) and pre-alpha/alpha pre-releases (/releases),
 * compares semantic versions including pre-release tags, downloads the .apk asset with progress,
 * and launches Android's PackageInstaller via FileProvider.
 */
object GitHubUpdater {

    @Volatile
    var cachedAvailableUpdate: ReleaseInfo? = null

    fun parseReleaseObject(obj: JSONObject): ReleaseInfo {
        val tag = obj.optString("tag_name", "").trim()
        val version = normalizeVersion(tag)
        val title = obj.optString("name", "").ifBlank { "Release $tag" }
        val body = obj.optString("body", "").ifBlank { "Bug fixes and improvements." }
        val htmlUrl = obj.optString("html_url", "")
        val isPre = obj.optBoolean("prerelease", false)

        var bestApkUrl: String? = null
        var bestApiAssetUrl: String? = null
        var bestApkName: String? = null
        var bestApkSize = 0L

        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val dlUrl = asset.optString("browser_download_url", "")
                val apiUrl = asset.optString("url", "")
                if (name.endsWith(".apk", ignoreCase = true) && dlUrl.isNotBlank()) {
                    val isPreferred = name.contains("release", ignoreCase = true) ||
                        name.contains("universal", ignoreCase = true)
                    if (bestApkUrl == null || isPreferred) {
                        bestApkUrl = dlUrl
                        bestApiAssetUrl = apiUrl.ifBlank { null }
                        bestApkName = name
                        bestApkSize = asset.optLong("size", 0L)
                        if (isPreferred) break
                    }
                }
            }
        }

        return ReleaseInfo(
            tagName = tag,
            versionName = version,
            releaseTitle = title,
            releaseNotes = body,
            htmlUrl = htmlUrl,
            isPrerelease = isPre,
            apkDownloadUrl = bestApkUrl,
            apkApiAssetUrl = bestApiAssetUrl,
            apkFileName = bestApkName,
            apkSizeBytes = bestApkSize
        )
    }

    /**
     * Parses a single GitHub Release JSON object (/releases/latest).
     */
    fun parseLatestReleaseJson(jsonText: String): ReleaseInfo {
        return parseReleaseObject(JSONObject(jsonText))
    }

    /**
     * Parses a GitHub Releases JSON array (/releases) and returns the newest non-draft release
     * (optionally including pre-releases for pre-alpha / alpha testing).
     */
    fun parseReleasesListJson(jsonText: String, includePrereleases: Boolean): ReleaseInfo? {
        val arr = JSONArray(jsonText)
        val candidates = mutableListOf<ReleaseInfo>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            val isPre = obj.optBoolean("prerelease", false)
            if (isPre && !includePrereleases) continue
            candidates += parseReleaseObject(obj)
        }
        return candidates.maxWithOrNull { a, b -> compareVersions(a.versionName, b.versionName) }
    }

    fun normalizeVersion(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V")
    }

    private fun prereleaseRank(tag: String): Int {
        val lower = tag.lowercase()
        return when {
            lower.isEmpty() -> 100 // Stable release beats all pre-releases
            lower.startsWith("rc") -> 80
            lower.startsWith("beta") -> 60
            lower.startsWith("alpha") -> 40
            lower.startsWith("prealpha") || lower.startsWith("pre-alpha") -> 20
            else -> 10
        }
    }

    /**
     * Returns > 0 if candidateVersion is newer than currentVersion, 0 if equal, < 0 if older.
     * Supports pre-alpha, alpha, beta, rc, and stable semver:
     *   0.1.0-prealpha < 0.1.0-prealpha.2 < 0.1.0-alpha.1 < 0.1.0-beta.1 < 0.1.0 < 1.0.0
     */
    fun compareVersions(candidateVersion: String, currentVersion: String): Int {
        val cNorm = normalizeVersion(candidateVersion)
        val curNorm = normalizeVersion(currentVersion)

        val cCore = cNorm.substringBefore("-").split(".")
        val curCore = curNorm.substringBefore("-").split(".")
        val maxLen = maxOf(cCore.size, curCore.size)
        for (i in 0 until maxLen) {
            val a = cCore.getOrNull(i)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
            val b = curCore.getOrNull(i)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
            if (a != b) return a.compareTo(b)
        }

        val cPre = if (cNorm.contains("-")) cNorm.substringAfter("-") else ""
        val curPre = if (curNorm.contains("-")) curNorm.substringAfter("-") else ""
        if (cPre == curPre) return 0

        val rankCmp = prereleaseRank(cPre).compareTo(prereleaseRank(curPre))
        if (rankCmp != 0) return rankCmp

        // Same stage (e.g. prealpha.2 vs prealpha.1, or alpha.2 vs alpha.1)
        val cNum = cPre.filter { it.isDigit() }.toIntOrNull() ?: 0
        val curNum = curPre.filter { it.isDigit() }.toIntOrNull() ?: 0
        if (cNum != curNum) return cNum.compareTo(curNum)

        return cPre.compareTo(curPre, ignoreCase = true)
    }

    /**
     * Synchronously checks GitHub Releases for a newer version. Call from a background thread.
     */
    fun checkForUpdate(
        owner: String,
        repo: String,
        currentVersion: String = BuildConfig.VERSION_NAME,
        includePrereleases: Boolean = true,
        authToken: String = ""
    ): UpdateCheckResult {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        if (cleanOwner.isEmpty() || cleanRepo.isEmpty()) {
            return UpdateCheckResult.Error("GitHub owner/repo is not configured.")
        }

        val apiUrl = if (includePrereleases) {
            "https://api.github.com/repos/$cleanOwner/$cleanRepo/releases?per_page=10"
        } else {
            "https://api.github.com/repos/$cleanOwner/$cleanRepo/releases/latest"
        }

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9000
                readTimeout = 9000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SuperMikuBros-Android/${currentVersion}")
                if (authToken.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${authToken.trim()}")
                }
            }

            val code = conn.responseCode
            when (code) {
                200 -> {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val release = if (includePrereleases) {
                        parseReleasesListJson(body, includePrereleases = true)
                    } else {
                        parseLatestReleaseJson(body)
                    }
                    if (release == null) {
                        UpdateCheckResult.Error("No releases found yet for $cleanOwner/$cleanRepo.")
                    } else if (compareVersions(release.versionName, currentVersion) > 0) {
                        cachedAvailableUpdate = release
                        UpdateCheckResult.UpdateAvailable(release, currentVersion)
                    } else {
                        cachedAvailableUpdate = null
                        UpdateCheckResult.UpToDate(currentVersion, release.versionName)
                    }
                }
                404 -> UpdateCheckResult.Error(
                    "No accessible releases found for $cleanOwner/$cleanRepo (if private, add a GitHub token in Settings or make repo public)."
                )
                401 -> UpdateCheckResult.Error("GitHub token is invalid or expired.")
                403 -> UpdateCheckResult.Error("GitHub API rate limit reached. Try again shortly.")
                else -> UpdateCheckResult.Error("GitHub returned HTTP $code.")
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("Could not reach GitHub: ${e.localizedMessage ?: "Network error"}")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Downloads an APK from GitHub Releases into cache/updates with progress updates.
     */
    fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        authToken: String = "",
        isCancelled: () -> Boolean,
        onProgress: (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): Result<File> {
        // Private repo assets must be downloaded via the API asset URL with octet-stream + Bearer token
        val downloadUrl = if (authToken.isNotBlank() && release.apkApiAssetUrl != null) {
            release.apkApiAssetUrl
        } else {
            release.apkDownloadUrl
        } ?: return Result.failure(IllegalStateException("This GitHub Release does not contain an .apk asset."))

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }

        val safeFileName = (release.apkFileName ?: "super-miku-bros-${release.versionName}.apk")
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val outFile = File(updatesDir, safeFileName)

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 12000
                readTimeout = 20000
                setRequestProperty("User-Agent", "SuperMikuBros-Android/${BuildConfig.VERSION_NAME}")
                if (authToken.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${authToken.trim()}")
                    setRequestProperty("Accept", "application/octet-stream")
                }
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                return Result.failure(IllegalStateException("APK download failed with HTTP $code"))
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloadedBytes = 0L

            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        if (isCancelled()) {
                            outFile.delete()
                            return Result.failure(IllegalStateException("Download cancelled."))
                        }
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloadedBytes += read
                        val pct = if (totalBytes > 0L) ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else -1
                        onProgress(downloadedBytes, totalBytes, pct)
                    }
                    output.flush()
                }
            }

            if (downloadedBytes < 1024L || outFile.length() < 1024L) {
                outFile.delete()
                return Result.failure(IllegalStateException("Downloaded APK file appears corrupted or empty."))
            }

            Result.success(outFile)
        } catch (e: Exception) {
            outFile.delete()
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildInstallPermissionIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
