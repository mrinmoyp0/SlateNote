package com.slatenote.app.update

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.slatenote.app.model.PenWorkspaceConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

const val GITHUB_REPO_OWNER = "mrinmoyp0"
const val GITHUB_REPO_NAME = "SlateNote"
const val GITHUB_LATEST_RELEASE_API =
    "https://api.github.com/repos/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest"
const val GITHUB_RELEASES_WEB_URL =
    "https://github.com/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest"

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = GITHUB_RELEASES_WEB_URL,
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    @SerialName("published_at") val publishedAt: String = "",
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

@Serializable
data class GitHubReleaseAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

data class AppUpdateRelease(
    val tagName: String,
    val normalizedVersion: String,
    val title: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkAssetName: String?,
    val apkSizeBytes: Long,
    val publishedAt: String
)

enum class InstallLaunchOutcome {
    LAUNCHED_INSTALLER,
    NEEDS_UNKNOWN_SOURCES_PERMISSION
}

object AppUpdateManager {

    private val json = Json {
        ignoreUnknownKeys = true
    }

    private data class ParsedSemVer(
        val parts: List<Int>,
        val hasPreRelease: Boolean
    )

    fun normalizeVersion(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().removePrefix("v").removePrefix("V")
    }

    private fun parseSemVer(raw: String?): ParsedSemVer? {
        val cleaned = normalizeVersion(raw)
        if (cleaned.isEmpty()) return null
        val noBuild = cleaned.substringBefore('+')
        val hasPre = noBuild.contains('-')
        val core = noBuild.substringBefore('-')
        val segments = core.split('.')
        val nums = mutableListOf<Int>()
        for (seg in segments) {
            val digits = seg.takeWhile { it.isDigit() }
            val value = digits.toIntOrNull() ?: return null
            nums.add(value)
        }
        return if (nums.isEmpty()) null else ParsedSemVer(nums, hasPre)
    }

    /**
     * Returns true strictly when [remoteRaw] represents a higher semantic version
     * than [currentRaw] (ignoring optional leading 'v' prefix).
     */
    fun isRemoteVersionNewer(remoteRaw: String?, currentRaw: String?): Boolean {
        val remote = parseSemVer(remoteRaw) ?: return false
        val current = parseSemVer(currentRaw) ?: return false
        val count = maxOf(remote.parts.size, current.parts.size)
        for (i in 0 until count) {
            val r = remote.parts.getOrElse(i) { 0 }
            val c = current.parts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        // Equal numeric tuples: stable > pre-release
        return !remote.hasPreRelease && current.hasPreRelease
    }

    fun shouldAutoCheckOnLaunch(config: PenWorkspaceConfig, todayIsoDate: String): Boolean {
        if (!config.autoCheckUpdates) return false
        if (config.lastUpdatePromptDate == todayIsoDate) return false
        if (config.lastUpdateCheckDate == todayIsoDate) return false
        return true
    }

    fun shouldAutoPromptRelease(
        release: AppUpdateRelease,
        currentVersion: String,
        config: PenWorkspaceConfig,
        todayIsoDate: String
    ): Boolean {
        if (!config.autoCheckUpdates) return false
        if (config.lastUpdatePromptDate == todayIsoDate) return false
        if (!isRemoteVersionNewer(release.normalizedVersion, currentVersion)) return false
        val skipped = normalizeVersion(config.skippedUpdateVersion)
        if (skipped.isNotEmpty() && skipped.equals(release.normalizedVersion, ignoreCase = true)) {
            return false
        }
        return true
    }

    fun parseLatestReleaseJson(rawJson: String): AppUpdateRelease? {
        val dto = json.decodeFromString<GitHubReleaseDto>(rawJson)
        if (dto.draft || dto.prerelease) return null
        val normalized = normalizeVersion(dto.tagName)
        if (normalized.isEmpty()) return null

        val apkCandidates = dto.assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                asset.browserDownloadUrl.startsWith("https://", ignoreCase = true)
        }
        val bestApk = apkCandidates.firstOrNull {
            it.name.equals("SlateNote.apk", ignoreCase = true)
        } ?: apkCandidates.firstOrNull()

        return AppUpdateRelease(
            tagName = dto.tagName.ifBlank { "v$normalized" },
            normalizedVersion = normalized,
            title = dto.name.ifBlank { "SlateNote v$normalized" },
            releaseNotes = dto.body.trim(),
            releasePageUrl = dto.htmlUrl.ifBlank { GITHUB_RELEASES_WEB_URL },
            apkDownloadUrl = bestApk?.browserDownloadUrl,
            apkAssetName = bestApk?.name,
            apkSizeBytes = bestApk?.size ?: 0L,
            publishedAt = dto.publishedAt
        )
    }

    suspend fun fetchLatestRelease(apiUrl: String = GITHUB_LATEST_RELEASE_API): AppUpdateRelease? =
        withContext(Dispatchers.IO) {
            val conn = openHttpConnectionWithRedirects(
                urlString = apiUrl,
                headers = mapOf(
                    "Accept" to "application/vnd.github+json",
                    "X-GitHub-Api-Version" to "2022-11-28",
                    "User-Agent" to "SlateNote-Android"
                )
            )
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IOException("GitHub returned HTTP $code")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseLatestReleaseJson(body)
            } finally {
                conn.disconnect()
            }
        }

    suspend fun downloadApk(
        context: Context,
        release: AppUpdateRelease,
        onProgress: (Float?) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val url = release.apkDownloadUrl
            ?: throw IOException("Release ${release.tagName} has no APK download asset.")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Keep only the latest pending APK in cache so storage never grows across releases
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile) old.delete()
        }
        val safeVer = release.normalizedVersion.replace(Regex("[^a-zA-Z0-9._-]+"), "_")
        val tempFile = File(updatesDir, "SlateNote-$safeVer.apk.tmp")
        val targetFile = File(updatesDir, "SlateNote-$safeVer.apk")

        val conn = openHttpConnectionWithRedirects(
            urlString = url,
            headers = mapOf(
                "Accept" to "application/octet-stream",
                "User-Agent" to "SlateNote-Android"
            ),
            readTimeoutMs = 45_000
        )
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("Download failed with HTTP $code")
            }
            val expectedLen = conn.contentLengthLong.takeIf { it > 0L }
                ?: release.apkSizeBytes.takeIf { it > 0L }
            var totalRead = 0L
            var lastReportedPct = -1

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        output.write(buf, 0, read)
                        totalRead += read
                        if (expectedLen != null && expectedLen > 0L) {
                            val pct = ((totalRead * 100L) / expectedLen).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress((totalRead.toFloat() / expectedLen.toFloat()).coerceIn(0f, 1f))
                            }
                        } else if (lastReportedPct == -1) {
                            lastReportedPct = 0
                            onProgress(null)
                        }
                    }
                    output.fd.sync()
                }
            }

            if (totalRead < 1024L || !hasValidZipHeader(tempFile)) {
                tempFile.delete()
                throw IOException("Downloaded file is not a valid Android APK package.")
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        } finally {
            conn.disconnect()
        }
    }

    fun hasInstallPermission(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri()
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun launchApkInstallerOrPermission(context: Context, apkFile: File): InstallLaunchOutcome {
        if (!hasInstallPermission(context)) {
            context.startActivity(buildUnknownSourcesSettingsIntent(context))
            return InstallLaunchOutcome.NEEDS_UNKNOWN_SOURCES_PERMISSION
        }
        context.startActivity(buildInstallIntent(context, apkFile))
        return InstallLaunchOutcome.LAUNCHED_INSTALLER
    }

    private fun hasValidZipHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            file.inputStream().use { ins ->
                val b0 = ins.read()
                val b1 = ins.read()
                b0 == 0x50 && b1 == 0x4B // 'PK' zip/APK header
            }
        }.getOrDefault(false)
    }

    private fun openHttpConnectionWithRedirects(
        urlString: String,
        headers: Map<String, String>,
        connectTimeoutMs: Int = 10_000,
        readTimeoutMs: Int = 15_000
    ): HttpURLConnection {
        var currentUrl = urlString
        for (hop in 0 until 6) {
            val url = URL(currentUrl)
            if (!url.protocol.equals("https", ignoreCase = true)) {
                throw IOException("Refusing non-HTTPS update URL: ${url.protocol}")
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = conn.responseCode
            if (code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) {
                    throw IOException("Redirect without Location header (HTTP $code)")
                }
                currentUrl = URL(url, loc).toString()
                continue
            }
            return conn
        }
        throw IOException("Too many redirects while contacting update server.")
    }
}
