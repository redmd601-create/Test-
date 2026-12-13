package com.example.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.StatFs
import com.example.model.ActiveDownload
import com.example.model.AnimeItem
import com.example.model.ContentSanitizer
import com.example.model.DownloadStatus
import com.example.model.DownloadedEpisode
import com.example.model.Episode
import com.example.model.VideoSource
import com.example.util.NetworkRangeChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

data class OfflineFileDiagnostics(
    val exists: Boolean,
    val fileSizeBytes: Long,
    val mimeType: String,
    val isPlayable: Boolean,
    val durationMs: Long,
    val resolution: String,
    val error: String? = null
)

class EpisodeDownloadManager(
    private val context: Context,
    private val prefsRepo: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadsDir: File by lazy {
        File(context.filesDir, "downloads").apply { if (!exists()) mkdirs() }
    }

    private val activeJobs = mutableMapOf<String, Job>()
    private val pausedRequests = mutableMapOf<String, PendingDownloadRequest>()

    private val _activeDownloads = MutableStateFlow<Map<String, ActiveDownload>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, ActiveDownload>> = _activeDownloads.asStateFlow()

    data class PendingDownloadRequest(
        val anime: AnimeItem,
        val seasonName: String,
        val episode: Episode,
        val source: VideoSource
    )

    init {
        restoreIncompleteDownloads()
    }

    private fun restoreIncompleteDownloads() {
        scope.launch {
            val completedIds = prefsRepo.downloadedEpisodesFlow.first().map { it.episodeId }.toSet()
            val metaFiles = downloadsDir.listFiles { f -> f.name.endsWith(".meta") } ?: return@launch
            metaFiles.forEach { metaFile ->
                val epId = metaFile.name.removeSuffix(".meta")
                val partFile = File(downloadsDir, "$epId.part")
                if (completedIds.contains(epId) || !partFile.exists()) {
                    metaFile.delete()
                    return@forEach
                }
                runCatching {
                    val obj = JSONObject(metaFile.readText())
                    val animeTitle = obj.optString("animeTitle")
                    val epTitle = obj.optString("episodeTitle")
                    val quality = obj.optString("quality", "Auto")
                    val sourceUrl = obj.optString("sourceUrl")
                    val expected = obj.optLong("expectedBytes", 0L)
                    val downloaded = partFile.length()
                    if (sourceUrl.isBlank()) {
                        metaFile.delete()
                        partFile.delete()
                        return@forEach
                    }
                    pausedRequests[epId] = PendingDownloadRequest(
                        anime = AnimeItem(
                            id = obj.optString("animeId"),
                            title = animeTitle,
                            posterUrl = obj.optString("posterUrl")
                        ),
                        seasonName = obj.optString("seasonName", "Season 1"),
                        episode = Episode(
                            id = epId,
                            animeId = obj.optString("animeId"),
                            seasonId = obj.optString("seasonId"),
                            title = epTitle,
                            thumbnailUrl = obj.optString("thumbnailUrl"),
                            sources = listOf(VideoSource(quality, sourceUrl, "direct"))
                        ),
                        source = VideoSource(quality, sourceUrl, "direct")
                    )
                    val pct = if (expected > 0L) ((downloaded * 100L) / expected).toInt().coerceIn(0, 99) else 0
                    _activeDownloads.update { map ->
                        map + (epId to ActiveDownload(
                            episodeId = epId,
                            animeTitle = animeTitle,
                            episodeTitle = epTitle,
                            quality = quality,
                            progressPercent = pct,
                            downloadedBytes = downloaded,
                            totalBytes = expected,
                            status = DownloadStatus.PAUSED,
                            errorMessage = null
                        ))
                    }
                }
            }
        }
    }

    fun startDownload(
        anime: AnimeItem,
        seasonName: String,
        episode: Episode,
        source: VideoSource,
        onRequireBrowserFallback: (String) -> Unit = {}
    ) {
        if (activeJobs[episode.id]?.isActive == true) return

        val lowerUrl = source.url.trim().lowercase()
        if (lowerUrl.contains(".m3u8")) {
            _activeDownloads.update { map ->
                map + (episode.id to ActiveDownload(
                    episodeId = episode.id,
                    animeTitle = anime.title,
                    episodeTitle = episode.title,
                    quality = source.quality,
                    status = DownloadStatus.FAILED,
                    errorMessage = "Offline download is not available for HLS (.m3u8) streams."
                ))
            }
            return
        }

        val requestData = PendingDownloadRequest(anime, seasonName, episode, source)
        pausedRequests[episode.id] = requestData

        val job = scope.launch {
            val tempFile = File(downloadsDir, "${episode.id}.part")
            val metaFile = File(downloadsDir, "${episode.id}.meta")
            val existingBytes = if (tempFile.exists()) tempFile.length() else 0L

            _activeDownloads.update { map ->
                map + (episode.id to ActiveDownload(
                    episodeId = episode.id,
                    animeTitle = anime.title,
                    episodeTitle = episode.title,
                    quality = source.quality,
                    progressPercent = 0,
                    downloadedBytes = existingBytes,
                    status = DownloadStatus.DOWNLOADING
                ))
            }

            try {
                // Check available storage before starting (minimum 32 MB free)
                val freeBytes = StatFs(downloadsDir.absolutePath).availableBytes
                if (freeBytes < 32L * 1024L * 1024L) {
                    throw IllegalStateException("Not enough storage space. Free up space and retry.")
                }

                val requestBuilder = Request.Builder()
                    .url(source.url.trim())
                    .header("User-Agent", NetworkRangeChecker.USER_AGENT)
                if (existingBytes > 0L) {
                    requestBuilder.addHeader("Range", "bytes=$existingBytes-")
                }

                val response = okHttp.newCall(requestBuilder.build()).execute()
                response.use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) {
                        throw IllegalStateException("HTTP ${resp.code}")
                    }
                    val body = resp.body ?: throw IllegalStateException("Empty response")
                    val contentType = resp.header("Content-Type").orEmpty().substringBefore(";").trim().lowercase()

                    if (contentType.contains("mpegurl") || contentType.contains("x-mpegurl")) {
                        cleanupPartial(episode.id)
                        pausedRequests.remove(episode.id)
                        throw IllegalStateException("Offline download is not available for this link type")
                    }

                    val looksVideoByExt = lowerUrl.substringBefore("?").substringBefore("#").let { u ->
                        u.endsWith(".mp4") || u.endsWith(".webm") || u.endsWith(".mkv") || u.endsWith(".mov") || u.endsWith(".m4v")
                    }
                    val isAcceptableMime = contentType.startsWith("video/") ||
                        contentType == "application/octet-stream" ||
                        contentType == "binary/octet-stream" ||
                        (contentType.isBlank() && looksVideoByExt)

                    if (!isAcceptableMime || contentType.contains("text/html") || contentType.contains("application/json")) {
                        cleanupPartial(episode.id)
                        pausedRequests.remove(episode.id)
                        if (contentType.contains("text/html")) {
                            onRequireBrowserFallback(source.url)
                        }
                        throw IllegalStateException("This link is not a direct video file")
                    }

                    val mimeType = ContentSanitizer.detectMimeType(source.url, contentType)
                    val ext = ContentSanitizer.detectFileExtension(mimeType, source.url)
                    val outFile = File(downloadsDir, "${episode.id}.$ext")

                    val isResumed = resp.code == 206 && existingBytes > 0L
                    val expectedRemaining = body.contentLength()
                    val totalBytes = if (expectedRemaining > 0L) {
                        if (isResumed) existingBytes + expectedRemaining else expectedRemaining
                    } else {
                        -1L
                    }

                    if (totalBytes > 0L && (totalBytes - existingBytes) > freeBytes) {
                        throw IllegalStateException("Not enough storage space for this episode.")
                    }

                    if (!isResumed && tempFile.exists()) {
                        tempFile.delete()
                    }

                    // Persist metadata so mid-download kill can show Resume/Retry on restart
                    saveMeta(metaFile, anime, seasonName, episode, source, totalBytes.coerceAtLeast(0L), mimeType)

                    var downloaded = if (isResumed) existingBytes else 0L
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile, isResumed).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            var lastUiUpdate = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastUiUpdate > 250L) {
                                    lastUiUpdate = now
                                    val pct = if (totalBytes > 0L) {
                                        ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                    } else {
                                        0
                                    }
                                    _activeDownloads.update { map ->
                                        map + (episode.id to ActiveDownload(
                                            episodeId = episode.id,
                                            animeTitle = anime.title,
                                            episodeTitle = episode.title,
                                            quality = source.quality,
                                            progressPercent = pct,
                                            downloadedBytes = downloaded,
                                            totalBytes = totalBytes.coerceAtLeast(0L),
                                            status = DownloadStatus.DOWNLOADING
                                        ))
                                    }
                                }
                            }
                        }
                    }

                    // Strict post-download verification: byte size + minimum size (>100 KB) + media header check
                    val actualSize = tempFile.length()
                    val sizeMatches = totalBytes <= 0L || actualSize == totalBytes
                    val minValidSize = actualSize >= MIN_VALID_VIDEO_BYTES
                    val mediaPlayable = verifyVideoFilePlayable(tempFile)

                    if (!sizeMatches || !minValidSize || !mediaPlayable) {
                        cleanupPartial(episode.id)
                        throw IllegalStateException("Download failed, retry")
                    }

                    // Remove any older extension files for this episodeId
                    downloadsDir.listFiles { f ->
                        f.name.startsWith("${episode.id}.") && f.name != outFile.name && f.name != metaFile.name && f.name != tempFile.name
                    }?.forEach { it.delete() }

                    if (outFile.exists()) outFile.delete()
                    if (!tempFile.renameTo(outFile)) {
                        tempFile.copyTo(outFile, overwrite = true)
                        tempFile.delete()
                    }
                    metaFile.delete()

                    prefsRepo.saveDownloadedEpisode(
                        DownloadedEpisode(
                            episodeId = episode.id,
                            animeId = anime.id,
                            seasonId = episode.seasonId,
                            animeTitle = anime.title,
                            seasonName = seasonName,
                            episodeTitle = episode.title,
                            posterUrl = anime.posterUrl,
                            thumbnailUrl = episode.thumbnailUrl.ifBlank { anime.posterUrl },
                            quality = source.quality,
                            filePath = outFile.absolutePath,
                            fileSizeBytes = outFile.length(),
                            expectedSizeBytes = totalBytes.coerceAtLeast(0L),
                            mimeType = mimeType,
                            verified = true,
                            downloadedAt = System.currentTimeMillis()
                        )
                    )
                    pausedRequests.remove(episode.id)
                    _activeDownloads.update { it - episode.id }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: IOException) {
                val msg = if (e.message?.contains("ENOSPC", ignoreCase = true) == true) {
                    "Not enough storage space. Free up space and retry."
                } else {
                    e.localizedMessage ?: "Download failed, retry"
                }
                _activeDownloads.update { map ->
                    val existing = map[episode.id]
                    if (existing != null) {
                        map + (episode.id to existing.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = msg
                        ))
                    } else map
                }
            } catch (e: Exception) {
                _activeDownloads.update { map ->
                    val existing = map[episode.id]
                    if (existing != null) {
                        map + (episode.id to existing.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = e.message ?: "Download failed, retry"
                        ))
                    } else map
                }
            }
        }
        activeJobs[episode.id] = job
    }

    fun pauseDownload(episodeId: String) {
        activeJobs[episodeId]?.cancel()
        activeJobs.remove(episodeId)
        _activeDownloads.update { map ->
            val current = map[episodeId] ?: return@update map
            map + (episodeId to current.copy(status = DownloadStatus.PAUSED))
        }
    }

    fun resumeDownload(episodeId: String, onRequireBrowserFallback: (String) -> Unit = {}) {
        val pending = pausedRequests[episodeId] ?: return
        startDownload(
            anime = pending.anime,
            seasonName = pending.seasonName,
            episode = pending.episode,
            source = pending.source,
            onRequireBrowserFallback = onRequireBrowserFallback
        )
    }

    fun cancelDownload(episodeId: String) {
        activeJobs[episodeId]?.cancel()
        activeJobs.remove(episodeId)
        pausedRequests.remove(episodeId)
        cleanupPartial(episodeId)
        _activeDownloads.update { it - episodeId }
    }

    suspend fun deleteDownloaded(episode: DownloadedEpisode) {
        runCatching { File(episode.filePath).delete() }
        cleanupPartial(episode.episodeId)
        prefsRepo.removeDownloadedEpisode(episode.episodeId)
    }

    suspend fun deleteDownloadedById(episodeId: String, filePath: String?) {
        if (!filePath.isNullOrBlank()) {
            runCatching { File(filePath).delete() }
        }
        cleanupPartial(episodeId)
        prefsRepo.removeDownloadedEpisode(episodeId)
    }

    fun inspectOfflineFile(dl: DownloadedEpisode?): OfflineFileDiagnostics {
        if (dl == null || dl.filePath.isBlank()) {
            return OfflineFileDiagnostics(
                exists = false,
                fileSizeBytes = 0L,
                mimeType = "-",
                isPlayable = false,
                durationMs = 0L,
                resolution = "-",
                error = "Not downloaded"
            )
        }
        val file = File(dl.filePath)
        if (!file.exists() || file.length() < MIN_VALID_VIDEO_BYTES) {
            return OfflineFileDiagnostics(
                exists = file.exists(),
                fileSizeBytes = if (file.exists()) file.length() else 0L,
                mimeType = dl.mimeType,
                isPlayable = false,
                durationMs = 0L,
                resolution = "-",
                error = if (!file.exists()) "File missing on disk" else "File smaller than 100 KB"
            )
        }
        return runCatching {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(file.absolutePath)
            val hasVideo = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            val durMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).orEmpty()
            val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).orEmpty()
            mmr.release()
            val playable = hasVideo == "yes" || durMs > 0L
            OfflineFileDiagnostics(
                exists = true,
                fileSizeBytes = file.length(),
                mimeType = dl.mimeType,
                isPlayable = playable,
                durationMs = durMs,
                resolution = if (w.isNotBlank() && h.isNotBlank()) "${w}x${h}" else "unknown",
                error = if (!playable) "No playable video track" else null
            )
        }.getOrElse { err ->
            OfflineFileDiagnostics(
                exists = true,
                fileSizeBytes = file.length(),
                mimeType = dl.mimeType,
                isPlayable = false,
                durationMs = 0L,
                resolution = "-",
                error = err.localizedMessage ?: "Damaged media container"
            )
        }
    }

    fun openInBrowser(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun verifyVideoFilePlayable(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_VALID_VIDEO_BYTES) return false
        return runCatching {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(file.absolutePath)
            val hasVideo = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            val durMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            mmr.release()
            hasVideo == "yes" || durMs > 0L
        }.getOrDefault(false)
    }

    private fun saveMeta(
        metaFile: File,
        anime: AnimeItem,
        seasonName: String,
        episode: Episode,
        source: VideoSource,
        expectedBytes: Long,
        mimeType: String
    ) {
        runCatching {
            metaFile.writeText(
                JSONObject().apply {
                    put("animeId", anime.id)
                    put("animeTitle", anime.title)
                    put("posterUrl", anime.posterUrl)
                    put("seasonId", episode.seasonId)
                    put("seasonName", seasonName)
                    put("episodeTitle", episode.title)
                    put("thumbnailUrl", episode.thumbnailUrl)
                    put("quality", source.quality)
                    put("sourceUrl", source.url)
                    put("expectedBytes", expectedBytes)
                    put("mimeType", mimeType)
                }.toString()
            )
        }
    }

    private fun cleanupPartial(episodeId: String) {
        File(downloadsDir, "$episodeId.part").delete()
        File(downloadsDir, "$episodeId.meta").delete()
    }

    companion object {
        const val MIN_VALID_VIDEO_BYTES = 100L * 1024L // 100 KB
    }
}
