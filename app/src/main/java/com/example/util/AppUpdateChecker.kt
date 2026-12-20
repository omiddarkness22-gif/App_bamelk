package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Serializable
data class AppUpdateInfo(
    val tag: String,
    val versionName: String,
    val versionCode: Int? = null,
    val title: String = "",
    val changelog: String = "",
    val downloadUrl: String,
    val releaseUrl: String = "",
    val publishedAt: String = "",
    val mandatory: Boolean = false
)

sealed interface AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult
    data object UpToDate : AppUpdateCheckResult
    data class Error(val message: String) : AppUpdateCheckResult
}

object AppUpdateChecker {
    private const val GITHUB_LATEST_RELEASE_URL =
        "https://api.github.com/repos/omiddarkness22-gif/App_bamelk/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkForUpdate(
        cloudflareBaseUrl: String,
        bypassCache: Boolean = false
    ): AppUpdateCheckResult =
        withContext(Dispatchers.IO) {
            val workerUrl = cloudflareBaseUrl.trim().trimEnd('/')
            val candidates = buildList {
                if (workerUrl.startsWith("https://")) {
                    val endpoint = if (bypassCache) {
                        "$workerUrl/api/app-version?t=${System.currentTimeMillis()}"
                    } else {
                        "$workerUrl/api/app-version"
                    }
                    add(endpoint to true)
                }
                add(GITHUB_LATEST_RELEASE_URL to false)
            }

            var lastError: String? = null
            var gotValidResponse = false
            for ((url, isWorkerEndpoint) in candidates) {
                val parsed = fetchReleaseInfo(url, isWorkerEndpoint, bypassCache)
                if (parsed.isSuccess) {
                    val info = parsed.getOrNull()
                    if (info != null) {
                        gotValidResponse = true
                        if (isNewerVersion(info)) {
                            return@withContext AppUpdateCheckResult.UpdateAvailable(info)
                        }
                        return@withContext AppUpdateCheckResult.UpToDate
                    }
                } else {
                    lastError = parsed.exceptionOrNull()?.localizedMessage
                }
            }

            if (gotValidResponse) {
                return@withContext AppUpdateCheckResult.UpToDate
            }

            AppUpdateCheckResult.Error(
                lastError ?: "خطا در بررسی نسخه جدید برنامه. لطفاً اتصال اینترنت را بررسی کنید."
            )
        }

    private fun fetchReleaseInfo(
        url: String,
        isWorkerEndpoint: Boolean,
        bypassCache: Boolean
    ): Result<AppUpdateInfo?> =
        runCatching {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Accept", if (isWorkerEndpoint) "application/json" else "application/vnd.github+json")
                .header("User-Agent", "Bamelk-Android/${BuildConfig.VERSION_NAME}")
                .apply {
                    if (bypassCache) {
                        header("Cache-Control", "no-cache")
                    }
                }
                .get()

            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val obj = json.parseToJsonElement(body).jsonObject
                if (isWorkerEndpoint) parseWorkerResponse(obj) else parseGitHubRelease(obj)
            }
        }

    private fun parseWorkerResponse(obj: JsonObject): AppUpdateInfo? {
        val tag = obj["tag"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val rawVersion = obj["version"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val version = normalizeVersionLabel(rawVersion.ifBlank { tag })
        val downloadUrl = obj["downloadUrl"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val releaseUrl = obj["releaseUrl"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val targetUrl = pickSafeHttpsUrl(downloadUrl, releaseUrl) ?: return null

        val rawTitle = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val rawChangelog = obj["changelog"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val serverMandatory = obj["mandatory"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
        val isMandatory = serverMandatory || hasMandatoryMarker(rawTitle, rawChangelog)

        return AppUpdateInfo(
            tag = tag.ifBlank { version },
            versionName = version.ifBlank { tag },
            versionCode = obj["versionCode"]?.jsonPrimitive?.intOrNull,
            title = stripMandatoryMarkers(rawTitle),
            changelog = stripMandatoryMarkers(rawChangelog),
            downloadUrl = targetUrl,
            releaseUrl = pickSafeHttpsUrl(releaseUrl).orEmpty(),
            publishedAt = obj["publishedAt"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            mandatory = isMandatory
        )
    }

    private fun parseGitHubRelease(obj: JsonObject): AppUpdateInfo? {
        val isDraft = obj["draft"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
        if (isDraft) return null

        val tag = obj["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (tag.isBlank()) return null

        val htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val assets = (obj["assets"] as? JsonArray) ?: runCatching { obj["assets"]?.jsonArray }.getOrNull()
        val apkAssetUrl = assets
            ?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }
            ?.firstOrNull { asset ->
                val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
                name.endsWith(".apk")
            }
            ?.get("browser_download_url")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            .orEmpty()

        val targetUrl = pickSafeHttpsUrl(apkAssetUrl, htmlUrl) ?: return null
        val rawTitle = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val rawChangelog = obj["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val isMandatory = hasMandatoryMarker(rawTitle, rawChangelog)

        return AppUpdateInfo(
            tag = tag,
            versionName = normalizeVersionLabel(tag),
            versionCode = null,
            title = stripMandatoryMarkers(rawTitle),
            changelog = stripMandatoryMarkers(rawChangelog),
            downloadUrl = targetUrl,
            releaseUrl = pickSafeHttpsUrl(htmlUrl).orEmpty(),
            publishedAt = obj["published_at"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            mandatory = isMandatory
        )
    }

    private val mandatoryRegex = Regex(
        """(?i)(\[\s*(?:mandatory|force|required|اجباری|الزامی)\s*\]|#(mandatory|force|اجباری|الزامی))"""
    )

    private fun hasMandatoryMarker(title: String, changelog: String): Boolean {
        return mandatoryRegex.containsMatchIn(title) || mandatoryRegex.containsMatchIn(changelog)
    }

    private fun stripMandatoryMarkers(text: String): String {
        return text
            .replace(mandatoryRegex, "")
            .replace(Regex("""[ \t]{2,}"""), " ")
            .trim()
    }

    private fun pickSafeHttpsUrl(vararg candidates: String): String? {
        return candidates.firstOrNull { candidate ->
            val trimmed = candidate.trim()
            if (!trimmed.startsWith("https://")) return@firstOrNull false
            runCatching {
                val uri = Uri.parse(trimmed)
                uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
            }.getOrDefault(false)
        }?.trim()
    }

    private fun normalizeVersionLabel(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V").trim()
    }

    internal fun isNewerVersion(
        info: AppUpdateInfo,
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): Boolean {
        val remoteCode = info.versionCode
        if (remoteCode != null && remoteCode > 0) {
            return remoteCode > currentVersionCode
        }

        val remoteParts = parseNumericParts(info.versionName.ifBlank { info.tag })
        val currentParts = parseNumericParts(currentVersionName)
        if (remoteParts.isEmpty()) return false

        // Bare integer tags like "V3" or "V4" are compared against currentVersionCode when current is e.g. 3.0 / code 3
        if (remoteParts.size == 1 && currentParts.size > 1 && currentParts.drop(1).all { it == 0 }) {
            return remoteParts[0] > currentVersionCode
        }

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseNumericParts(raw: String): List<Int> {
        val cleaned = normalizeVersionLabel(raw)
        val match = Regex("""\d+(?:\.\d+)*""").find(cleaned) ?: return emptyList()
        return match.value.split(".").mapNotNull { it.toIntOrNull() }
    }

    fun openDownloadInBrowser(context: Context, url: String): Boolean {
        val safeUrl = pickSafeHttpsUrl(url) ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
