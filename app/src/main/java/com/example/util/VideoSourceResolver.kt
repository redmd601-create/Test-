package com.example.util

import androidx.media3.common.MimeTypes
import com.example.model.ContentSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.net.URI
import java.util.concurrent.atomic.AtomicLong

enum class ResolvedMediaKind {
    DIRECT_PROGRESSIVE,
    HLS,
    DASH,
    EMBED_PAGE,
    UNKNOWN
}

data class ResolvedStreamInfo(
    val originalUrl: String,
    val resolvedUrl: String,
    val kind: ResolvedMediaKind,
    val mimeType: String,
    val contentType: String = "",
    val statusCode: Int = 0
)

/**
 * Thread-safe byte progress tracker shared between [OkHttpMediaDataSource] and the player UI
 * so slow-but-active streams are never falsely killed while bytes are still arriving.
 */
class StreamProgressMonitor {
    private val lastBytesElapsedMs = AtomicLong(0L)
    private val totalBytes = AtomicLong(0L)

    fun reset(nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()) {
        lastBytesElapsedMs.set(nowElapsedMs)
        totalBytes.set(0L)
    }

    fun recordBytes(bytes: Int, nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()) {
        if (bytes > 0) {
            totalBytes.addAndGet(bytes.toLong())
            lastBytesElapsedMs.set(nowElapsedMs)
        }
    }

    fun snapshotTotalBytes(): Long = totalBytes.get()

    fun msSinceLastBytes(nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()): Long {
        val last = lastBytesElapsedMs.get()
        if (last <= 0L) return 0L
        return (nowElapsedMs - last).coerceAtLeast(0L)
    }
}

object VideoSourceResolver {
    private val directMediaExtensions = listOf(
        ".mp4", ".m3u8", ".mkv", ".webm", ".mov", ".m4v", ".ts", ".mpd", ".flv", ".3gp"
    )
    private val pixeldrainViewRegex = Regex("^https?://(?:www\\.)?pixeldrain\\.com/u/([A-Za-z0-9_-]+).*")
    private val gDriveFileRegex = Regex("""^https?://(?:drive|docs)\.google\.com/file/d/([a-zA-Z0-9_-]+)""")
    private val gDriveOpenRegex = Regex("""^https?://(?:drive|docs)\.google\.com/open\?id=([a-zA-Z0-9_-]+)""")
    private val gDriveUcRegex = Regex("""^https?://(?:drive|docs)\.google\.com/uc\?id=([a-zA-Z0-9_-]+)""")

    private val gDriveConfirmRegex = Regex(
        """href=["'](/uc\?export=download[^"']+|https?://drive\.(?:usercontent\.)?google\.com/[^"']+)["']""",
        RegexOption.IGNORE_CASE
    )

    private val mediaSrcInHtmlRegex = Regex(
        """(?:src|file|video_url|stream_url|source)\s*[:=]\s*["'](https?://[^"']+\.(?:m3u8|mp4|mkv|webm|mov|ts)(?:\?[^"']*)?)["']""",
        RegexOption.IGNORE_CASE
    )

    private val videoTagSrcRegex = Regex(
        """<(?:video|source)[^>]+src=["'](https?://[^"']+)["']""",
        RegexOption.IGNORE_CASE
    )

    private val jsonVideoUrlRegex = Regex(
        """"(?:file|url|source|src)":\s*"(https?:\\?/\\?/[^"\\]+(?:\.[a-zA-Z0-9]+)?(?:\?[^"\\]*)?)"""",
        RegexOption.IGNORE_CASE
    )

    fun hasExplicitMediaExtension(url: String): Boolean {
        val lower = url.trim().lowercase().substringBefore("?").substringBefore("#")
        return directMediaExtensions.any { lower.endsWith(it) || lower.contains("$it/") }
    }

    fun normalizeDirectUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        if (!ContentSanitizer.isValidHttpUrl(clean)) return clean

        pixeldrainViewRegex.matchEntire(clean)?.let { match ->
            return "https://pixeldrain.com/api/file/${match.groupValues[1]}"
        }

        gDriveFileRegex.find(clean)?.let { match ->
            return "https://drive.google.com/uc?export=download&id=${match.groupValues[1]}"
        }
        gDriveOpenRegex.find(clean)?.let { match ->
            return "https://drive.google.com/uc?export=download&id=${match.groupValues[1]}"
        }
        gDriveUcRegex.find(clean)?.let { match ->
            return "https://drive.google.com/uc?export=download&id=${match.groupValues[1]}"
        }

        if (clean.contains("dropbox.com", ignoreCase = true)) {
            return when {
                clean.contains("dl=0") -> clean.replace("dl=0", "raw=1")
                clean.contains("raw=1") -> clean
                clean.contains("?") -> "$clean&raw=1"
                else -> "$clean?raw=1"
            }
        }

        if (clean.contains("github.com/", ignoreCase = true) && clean.contains("/blob/")) {
            return clean.replace("https://github.com/", "https://raw.githubusercontent.com/")
                .replace("/blob/", "/")
        }

        return clean
    }

    fun originForUrl(url: String): String? = runCatching {
        val uri = URI(url.trim())
        val scheme = uri.scheme?.takeIf { it.isNotBlank() } ?: return@runCatching null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return@runCatching null
        val portPart = if (uri.port > 0) ":${uri.port}" else ""
        "$scheme://$host$portPart/"
    }.getOrNull()

    fun classifySample(
        originalUrl: String,
        finalUrl: String,
        contentTypeHeader: String,
        sampleBytes: ByteArray,
        sampleLength: Int,
        statusCode: Int
    ): ResolvedStreamInfo {
        val contentType = contentTypeHeader.substringBefore(";").trim().lowercase()
        val finalLower = finalUrl.lowercase().substringBefore("?").substringBefore("#")
        val textPreview = if (sampleLength > 0) {
            String(sampleBytes, 0, minOf(sampleLength, 65536), Charsets.UTF_8).trimStart()
        } else ""
        val textLower = textPreview.lowercase()

        // 1. Check HLS playlists by URL, Content-Type, or #EXTM3U header
        val isHls = finalLower.endsWith(".m3u8") ||
            finalLower.contains(".m3u8/") ||
            contentType.contains("mpegurl") ||
            contentType.contains("x-mpegurl") ||
            textPreview.startsWith("#EXTM3U")
        if (isHls) {
            return ResolvedStreamInfo(
                originalUrl = originalUrl,
                resolvedUrl = finalUrl,
                kind = ResolvedMediaKind.HLS,
                mimeType = MimeTypes.APPLICATION_M3U8,
                contentType = contentType,
                statusCode = statusCode
            )
        }

        // 2. Check DASH manifests
        val isDash = finalLower.endsWith(".mpd") ||
            contentType.contains("dash+xml") ||
            textLower.contains("<mpd")
        if (isDash) {
            return ResolvedStreamInfo(
                originalUrl = originalUrl,
                resolvedUrl = finalUrl,
                kind = ResolvedMediaKind.DASH,
                mimeType = MimeTypes.APPLICATION_MPD,
                contentType = contentType,
                statusCode = statusCode
            )
        }

        // 3. Check HTML pages (try extracting an embedded <video src> / m3u8 / mp4 first; otherwise treat as WebView embed)
        val isHtml = contentType.startsWith("text/html") ||
            contentType.contains("application/xhtml") ||
            textLower.startsWith("<!doctype html") ||
            textLower.startsWith("<html")
        if (isHtml) {
            // Google Drive confirmation page check (large files trigger a download confirmation page)
            val gDriveConfirm = gDriveConfirmRegex.find(textPreview)?.groupValues?.getOrNull(1)?.replace("&amp;", "&")
            if (!gDriveConfirm.isNullOrBlank()) {
                val fullUrl = if (gDriveConfirm.startsWith("/")) "https://drive.google.com$gDriveConfirm" else gDriveConfirm
                return ResolvedStreamInfo(
                    originalUrl = originalUrl,
                    resolvedUrl = fullUrl,
                    kind = ResolvedMediaKind.DIRECT_PROGRESSIVE,
                    mimeType = MimeTypes.VIDEO_MP4,
                    contentType = "video/mp4",
                    statusCode = statusCode
                )
            }

            val extractedMedia = mediaSrcInHtmlRegex.find(textPreview)?.groupValues?.getOrNull(1)?.trim()
                ?: videoTagSrcRegex.find(textPreview)?.groupValues?.getOrNull(1)?.trim()
                ?: jsonVideoUrlRegex.find(textPreview)?.groupValues?.getOrNull(1)?.replace("\\/", "/")?.trim()

            if (!extractedMedia.isNullOrBlank() && ContentSanitizer.isValidHttpUrl(extractedMedia)) {
                val extractedHls = extractedMedia.lowercase().contains(".m3u8")
                val extractedDash = extractedMedia.lowercase().contains(".mpd")
                return ResolvedStreamInfo(
                    originalUrl = originalUrl,
                    resolvedUrl = extractedMedia,
                    kind = when {
                        extractedHls -> ResolvedMediaKind.HLS
                        extractedDash -> ResolvedMediaKind.DASH
                        else -> ResolvedMediaKind.DIRECT_PROGRESSIVE
                    },
                    mimeType = when {
                        extractedHls -> MimeTypes.APPLICATION_M3U8
                        extractedDash -> MimeTypes.APPLICATION_MPD
                        else -> ContentSanitizer.detectMimeType(extractedMedia)
                    },
                    contentType = contentType,
                    statusCode = statusCode
                )
            }
            return ResolvedStreamInfo(
                originalUrl = originalUrl,
                resolvedUrl = finalUrl,
                kind = ResolvedMediaKind.EMBED_PAGE,
                mimeType = "text/html",
                contentType = contentType,
                statusCode = statusCode
            )
        }

        // 4. Sniff binary media magic bytes or binary/video Content-Type
        val hasMp4Magic = sampleLength >= 8 && (
            (sampleBytes[4] == 'f'.code.toByte() && sampleBytes[5] == 't'.code.toByte() &&
                sampleBytes[6] == 'y'.code.toByte() && sampleBytes[7] == 'p'.code.toByte()) ||
                (sampleBytes[4] == 'm'.code.toByte() && sampleBytes[5] == 'o'.code.toByte() &&
                    sampleBytes[6] == 'o'.code.toByte() && sampleBytes[7] == 'v'.code.toByte()) ||
                (sampleBytes[4] == 'm'.code.toByte() && sampleBytes[5] == 'd'.code.toByte() &&
                    sampleBytes[6] == 'a'.code.toByte() && sampleBytes[7] == 't'.code.toByte())
            )
        val hasEbmlMagic = sampleLength >= 4 &&
            sampleBytes[0] == 0x1A.toByte() && sampleBytes[1] == 0x45.toByte() &&
            sampleBytes[2] == 0xDF.toByte() && sampleBytes[3] == 0xA3.toByte()

        val inferredMime = when {
            contentType.startsWith("video/") -> contentType
            hasEbmlMagic -> if (finalLower.endsWith(".webm")) MimeTypes.VIDEO_WEBM else MimeTypes.VIDEO_MATROSKA
            hasMp4Magic -> MimeTypes.VIDEO_MP4
            else -> ContentSanitizer.detectMimeType(finalUrl, contentType)
        }

        val isKnownVideo = hasMp4Magic ||
            hasEbmlMagic ||
            contentType.startsWith("video/") ||
            contentType == "application/octet-stream" ||
            contentType == "binary/octet-stream" ||
            contentType == "application/mp4" ||
            hasExplicitMediaExtension(finalUrl)

        return ResolvedStreamInfo(
            originalUrl = originalUrl,
            resolvedUrl = finalUrl,
            kind = if (isKnownVideo || statusCode in 200..299) {
                ResolvedMediaKind.DIRECT_PROGRESSIVE
            } else {
                ResolvedMediaKind.UNKNOWN
            },
            mimeType = inferredMime,
            contentType = contentType,
            statusCode = statusCode
        )
    }

    suspend fun inspectStream(rawUrl: String): ResolvedStreamInfo = withContext(Dispatchers.IO) {
        val clean = normalizeDirectUrl(rawUrl)
        if (!ContentSanitizer.isValidHttpUrl(clean)) {
            return@withContext ResolvedStreamInfo(
                originalUrl = rawUrl,
                resolvedUrl = clean,
                kind = ResolvedMediaKind.UNKNOWN,
                mimeType = ""
            )
        }
        val origin = originForUrl(clean)

        fun executeInspect(withRange: Boolean): ResolvedStreamInfo? {
            val reqBuilder = Request.Builder()
                .url(clean)
                .header("User-Agent", NetworkRangeChecker.USER_AGENT)
                .header("Accept", "*/*")
                .header("Accept-Encoding", "identity")
            if (origin != null) {
                reqBuilder.header("Referer", origin)
            }
            if (withRange) {
                reqBuilder.header("Range", "bytes=0-65535")
            }
            return runCatching {
                SharedHttpClients.probeClient.newCall(reqBuilder.get().build()).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    val ct = resp.header("Content-Type").orEmpty()
                    val buf = ByteArray(65536)
                    var readLen = 0
                    val stream = resp.body?.byteStream()
                    if (stream != null) {
                        while (readLen < buf.size) {
                            val n = stream.read(buf, readLen, buf.size - readLen)
                            if (n <= 0) break
                            readLen += n
                        }
                    }
                    classifySample(
                        originalUrl = rawUrl,
                        finalUrl = finalUrl,
                        contentTypeHeader = ct,
                        sampleBytes = buf,
                        sampleLength = readLen,
                        statusCode = resp.code
                    )
                }
            }.getOrNull()
        }

        val first = executeInspect(withRange = true)
        if (first != null && (first.statusCode in 200..299 || first.kind == ResolvedMediaKind.EMBED_PAGE)) {
            return@withContext first
        }
        // Some CDNs block Range requests with 403/405/501 — retry without Range header
        val second = executeInspect(withRange = false)
        second ?: first ?: ResolvedStreamInfo(
            originalUrl = rawUrl,
            resolvedUrl = clean,
            kind = ResolvedMediaKind.UNKNOWN,
            mimeType = ContentSanitizer.detectMimeType(clean)
        )
    }
}
