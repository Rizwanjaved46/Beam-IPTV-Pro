package com.example.data.network

import android.net.Uri
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val displayName: String,
    val changelog: String,
    val releasePageUrl: String,
    val downloadUrl: String?,
    val assetExtension: String?,
    val assetSizeMb: Double?,
    val publishedAt: String,
    val sha256: String? = null
) {
    /** Strictly prefers the validated HTTPS release asset (.apk or .zip), falling back to the GitHub release page. */
    val preferredOpenUrl: String
        get() = downloadUrl ?: releasePageUrl
}

sealed class UpdateCheckResult {
    data object Idle : UpdateCheckResult()
    data object Checking : UpdateCheckResult()
    data object NotConfigured : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class UpdateAvailable(val release: ReleaseInfo, val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Lightweight, Play-Protect-safe GitHub Releases update checker.
 * - Uses HTTPS only and validates repo slug strictly before calling api.github.com
 * - Never downloads or silently executes APKs; opens the verified GitHub link via browser/system
 */
class GitHubUpdateChecker(baseClient: OkHttpClient) {

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun checkLatestRelease(rawRepo: String, currentVersionName: String): UpdateCheckResult {
        val slug = normalizeRepoSlug(rawRepo)
            ?: return UpdateCheckResult.Error("Enter a valid GitHub repo (e.g. owner/beam-iptv).")

        val apiUrl = "https://api.github.com/repos/$slug/releases/latest"
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "BeamIPTV-Android/$currentVersionName")
            .get()
            .build()

        return try {
            client.newCall(request).execute().use { res ->
                when (res.code) {
                    404 -> return UpdateCheckResult.Error("No published GitHub release found for $slug.")
                    403, 429 -> return UpdateCheckResult.Error("GitHub rate limit reached. Try again shortly.")
                }
                if (!res.isSuccessful) {
                    throw IOException("HTTP ${res.code}")
                }
                val raw = res.body?.string().orEmpty()
                val json = JSONObject(raw)
                val tagName = json.optString("tag_name").trim()
                if (tagName.isBlank()) {
                    return UpdateCheckResult.Error("Latest release is missing a version tag.")
                }
                val releaseName = json.optString("name").trim().ifBlank { tagName }
                val body = json.optString("body").trim()
                val htmlUrl = sanitizeHttpsUrl(json.optString("html_url"))
                    ?: "https://github.com/$slug/releases/latest"
                val publishedAt = json.optString("published_at").take(10)

                var apkUrl: String? = null
                var apkSizeMb: Double? = null
                var zipUrl: String? = null
                var zipSizeMb: Double? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name").lowercase()
                        val candidate = sanitizeHttpsUrl(asset.optString("browser_download_url")) ?: continue
                        val bytes = asset.optLong("size", 0L)
                        val sizeMb = if (bytes > 0L) bytes / (1024.0 * 1024.0) else null
                        if (name.endsWith(".apk") && apkUrl == null) {
                            apkUrl = candidate
                            apkSizeMb = sizeMb
                            break
                        } else if (name.endsWith(".zip") && zipUrl == null) {
                            zipUrl = candidate
                            zipSizeMb = sizeMb
                        }
                    }
                }
                val chosenUrl = apkUrl ?: zipUrl
                val chosenExt = when {
                    apkUrl != null -> "APK"
                    zipUrl != null -> "ZIP"
                    else -> null
                }
                val chosenSizeMb = if (apkUrl != null) apkSizeMb else zipSizeMb

                val release = ReleaseInfo(
                    tagName = tagName,
                    displayName = releaseName,
                    changelog = body.ifBlank { "Bug fixes and performance improvements." },
                    releasePageUrl = htmlUrl,
                    downloadUrl = chosenUrl,
                    assetExtension = chosenExt,
                    assetSizeMb = chosenSizeMb,
                    publishedAt = publishedAt,
                    sha256 = extractSha256(body)
                )

                if (isNewerVersion(tagName, currentVersionName)) {
                    UpdateCheckResult.UpdateAvailable(release, currentVersionName)
                } else {
                    UpdateCheckResult.UpToDate(currentVersionName)
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("Could not check updates: ${e.message?.take(64) ?: "Network error"}")
        }
    }

    companion object {
        private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

        /**
         * Accepts "owner/repo" or "https://github.com/owner/repo(/releases...)" and returns "owner/repo".
         */
        fun normalizeRepoSlug(raw: String): String? {
            var cleaned = raw.trim()
            if (cleaned.isEmpty()) return null
            if (cleaned.startsWith("https://", ignoreCase = true) ||
                cleaned.startsWith("http://", ignoreCase = true)
            ) {
                val uri = runCatching { Uri.parse(cleaned) }.getOrNull() ?: return null
                val host = uri.host?.lowercase().orEmpty()
                if (host != "github.com" && host != "www.github.com") return null
                val segments = uri.pathSegments.filter { it.isNotBlank() }
                if (segments.size < 2) return null
                cleaned = "${segments[0]}/${segments[1]}"
            }
            cleaned = cleaned.removeSuffix("/").removeSuffix(".git")
            return cleaned.takeIf { REPO_SLUG_REGEX.matches(it) }
        }

        fun sanitizeHttpsUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return null
            val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
            val host = uri.host?.lowercase().orEmpty()
            // Only GitHub-owned hosts may serve update downloads/pages.
            val allowed = host == "github.com" || host == "www.github.com" ||
                host == "objects.githubusercontent.com" ||
                host.endsWith(".githubusercontent.com")
            return if (allowed && uri.scheme.equals("https", ignoreCase = true)) {
                trimmed
            } else {
                null
            }
        }

        /** First 64-hex-char SHA-256 mentioned in the release notes, if any. */
        fun extractSha256(releaseBody: String): String? =
            Regex("(?i)\\b[0-9a-f]{64}\\b").find(releaseBody)?.value?.lowercase()

        /**
         * Compares dotted numeric version strings (e.g. "v1.2.3" vs "1.0").
         */
        fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
            val remoteParts = extractNumericParts(remoteTag)
            val currentParts = extractNumericParts(currentVersion)
            if (remoteParts.isEmpty()) return false
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }

        private fun extractNumericParts(version: String): List<Int> {
            val match = Regex("""\d+(?:\.\d+)*""").find(version) ?: return emptyList()
            return match.value.split(".").mapNotNull { it.toIntOrNull() }
        }
    }
}
