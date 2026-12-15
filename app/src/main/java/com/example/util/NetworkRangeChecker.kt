package com.example.util

import android.media.MediaMetadataRetriever
import android.os.SystemClock
import com.example.model.ContentSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.Response
import java.util.concurrent.ConcurrentHashMap

data class LinkTestResult(
    val url: String,
    val formatDetected: String,
    val isValidVideo: Boolean,
    val isSeekable: Boolean,
    val corsOk: Boolean,
    val contentType: String,
    val durationSec: Int?,
    val statusCode: Int,
    val error: String? = null
)

object NetworkRangeChecker {
    private val warmUpTimestamps = ConcurrentHashMap<String, Long>()

    suspend fun checkLink(
        url: String,
        explicitType: String? = null,
        fetchDuration: Boolean = true
    ): LinkTestResult =
        withContext(Dispatchers.IO) {
            val clean = url.trim()
            val detectedType = ContentSanitizer.detectSourceType(clean, explicitType)
            val lower = clean.lowercase().substringBefore("?").substringBefore("#")
            val formatLabel = when {
                lower.endsWith(".m3u8") || lower.contains(".m3u8") -> "HLS (.m3u8)"
                lower.endsWith(".mp4") -> "MP4"
                lower.endsWith(".mkv") -> "MKV"
                lower.endsWith(".webm") -> "WebM"
                lower.endsWith(".mov") -> "MOV"
                lower.endsWith(".m4v") -> "M4V"
                detectedType == "embed" -> "Embed Page"
                else -> "Direct Stream"
            }

            if (detectedType == "embed") {
                return@withContext LinkTestResult(
                    url = clean,
                    formatDetected = formatLabel,
                    isValidVideo = false,
                    isSeekable = true,
                    corsOk = false,
                    contentType = "text/html",
                    durationSec = null,
                    statusCode = 200
                )
            }

            runCatching {
                val rangeReq = Request.Builder()
                    .url(clean)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "*/*")
                    .header("Accept-Encoding", "identity")
                    .header("Range", "bytes=0-1")
                    .get()
                    .build()

                var primaryResp = SharedHttpClients.probeClient.newCall(rangeReq).execute()
                if (!primaryResp.isSuccessful && primaryResp.code != 206 &&
                    (primaryResp.code == 403 || primaryResp.code == 405 || primaryResp.code == 416)
                ) {
                    primaryResp.close()
                    val headReq = Request.Builder()
                        .url(clean)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "*/*")
                        .header("Accept-Encoding", "identity")
                        .head()
                        .build()
                    primaryResp = SharedHttpClients.probeClient.newCall(headReq).execute()
                }

                primaryResp.use { resp ->
                    evaluateResponse(
                        resp = resp,
                        clean = clean,
                        lower = lower,
                        formatLabel = formatLabel,
                        fetchDuration = fetchDuration
                    )
                }
            }.getOrElse { err ->
                LinkTestResult(
                    url = clean,
                    formatDetected = formatLabel,
                    isValidVideo = false,
                    isSeekable = false,
                    corsOk = false,
                    contentType = "error",
                    durationSec = null,
                    statusCode = 0,
                    error = err.localizedMessage ?: "Request failed"
                )
            }
        }

    private fun evaluateResponse(
        resp: Response,
        clean: String,
        lower: String,
        formatLabel: String,
        fetchDuration: Boolean
    ): LinkTestResult {
        val contentType = resp.header("Content-Type").orEmpty().substringBefore(";").trim().lowercase()
        val contentDisposition = resp.header("Content-Disposition").orEmpty().lowercase()
        val acceptRanges = resp.header("Accept-Ranges").orEmpty().lowercase()
        val contentRange = resp.header("Content-Range").orEmpty()
        val allowOrigin = resp.header("Access-Control-Allow-Origin").orEmpty()
        val corsOk = allowOrigin.isNotBlank()

        val isHls = lower.contains(".m3u8") ||
            contentType.contains("mpegurl") ||
            contentType.contains("x-mpegurl")

        val isSeekable = isHls ||
            resp.code == 206 ||
            acceptRanges.contains("bytes") ||
            contentRange.startsWith("bytes", ignoreCase = true)

        val isDisallowedDoc = contentType.contains("text/html") ||
            contentType.contains("application/json") ||
            contentType.contains("application/xml") ||
            contentType.contains("text/xml")

        val hasVideoExt = lower.endsWith(".mp4") || lower.endsWith(".webm") ||
            lower.endsWith(".mkv") || lower.endsWith(".mov") || lower.endsWith(".m4v") ||
            contentDisposition.contains(".mp4") || contentDisposition.contains(".mkv") ||
            contentDisposition.contains(".webm") || contentDisposition.contains(".mov")

        val isAcceptableBinaryOrVideo = isHls ||
            contentType.startsWith("video/") ||
            contentType == "application/octet-stream" ||
            contentType == "binary/octet-stream" ||
            contentType == "application/mp4" ||
            contentType == "application/x-mp4" ||
            contentType == "application/force-download" ||
            contentType == "application/x-download" ||
            contentType == "application/download" ||
            hasVideoExt ||
            (contentType.isBlank() && !isDisallowedDoc)

        val isValidVideo = (resp.isSuccessful || resp.code == 206) &&
            isAcceptableBinaryOrVideo &&
            !isDisallowedDoc

        val durationSec = if (fetchDuration && !isHls && isValidVideo) {
            runCatching {
                val mmr = MediaMetadataRetriever()
                mmr.setDataSource(clean, mapOf("User-Agent" to USER_AGENT))
                val durMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                mmr.release()
                durMs?.let { (it / 1000L).toInt() }?.takeIf { it > 0 }
            }.getOrNull()
        } else null

        return LinkTestResult(
            url = clean,
            formatDetected = formatLabel,
            isValidVideo = isValidVideo,
            isSeekable = isSeekable,
            corsOk = corsOk,
            contentType = contentType.ifBlank { "unknown" },
            durationSec = durationSec,
            statusCode = resp.code,
            error = if (!resp.isSuccessful && resp.code != 206) {
                "HTTP ${resp.code}"
            } else if (!isValidVideo) {
                "Not a video ($contentType)"
            } else null
        )
    }

    /**
     * Pre-resolves DNS and warms up a persistent TCP/TLS/HTTP2 socket in [SharedHttpClients.videoClient]
     * without downloading video payload, so tapping Play or Download starts immediately.
     */
    suspend fun warmUpUrl(url: String) = withContext(Dispatchers.IO) {
        if (!ContentSanitizer.isValidHttpUrl(url)) return@withContext
        val clean = url.trim()
        val key = clean.substringBefore("?")
        val now = SystemClock.elapsedRealtime()
        val last = warmUpTimestamps[key]
        if (last != null && now - last < 15_000L) return@withContext
        warmUpTimestamps[key] = now

        runCatching {
            val req = Request.Builder()
                .url(clean)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "*/*")
                .header("Accept-Encoding", "identity")
                .head()
                .build()
            SharedHttpClients.probeClient.newCall(req).execute().use { }
        }
    }

    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
}
