package com.example.util

import android.media.MediaMetadataRetriever
import com.example.model.ContentSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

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
    private val client = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 10
        })
        .connectionPool(ConnectionPool(8, 3, TimeUnit.MINUTES))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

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
                    .addHeader("Range", "bytes=0-1")
                    .get()
                    .build()
                client.newCall(rangeReq).execute().use { resp ->
                    val contentType = resp.header("Content-Type").orEmpty().substringBefore(";").trim().lowercase()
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

                    val isValidVideo = resp.isSuccessful && (
                        isHls ||
                            contentType.startsWith("video/") ||
                            contentType == "application/octet-stream" ||
                            contentType == "binary/octet-stream" ||
                            lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mkv") || lower.endsWith(".mov")
                        ) && !contentType.contains("text/html") && !contentType.contains("application/json")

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

                    LinkTestResult(
                        url = clean,
                        formatDetected = formatLabel,
                        isValidVideo = isValidVideo,
                        isSeekable = isSeekable,
                        corsOk = corsOk,
                        contentType = contentType.ifBlank { "unknown" },
                        durationSec = durationSec,
                        statusCode = resp.code,
                        error = if (!resp.isSuccessful) "HTTP ${resp.code}" else if (!isValidVideo) "Not a video ($contentType)" else null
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

    suspend fun warmUpUrl(url: String) = withContext(Dispatchers.IO) {
        if (!ContentSanitizer.isValidHttpUrl(url)) return@withContext
        runCatching {
            val req = Request.Builder()
                .url(url.trim())
                .header("User-Agent", USER_AGENT)
                .head()
                .build()
            client.newCall(req).execute().close()
        }
    }

    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
}
