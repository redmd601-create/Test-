package com.example.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.StatFs
import com.example.model.ActiveDownload
import com.example.model.AnimeItem
import com.example.model.ContentSanitizer
import com.example.model.DownloadBannerState
import com.example.model.DownloadStatus
import com.example.model.DownloadedEpisode
import com.example.model.Episode
import com.example.model.VideoSource
import com.example.util.DownloadNotificationHelper
import com.example.util.NetworkRangeChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
    private val prefsRepo: PreferencesRepository,
    val notificationHelper: DownloadNotificationHelper = DownloadNotificationHelper(context)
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

    private val queueLock = Any()
    private val activeJobs = mutableMapOf<String, Job>()
    private val queuedEpisodeIds = ArrayDeque<String>()
    private val pausedRequests = mutableMapOf<String, PendingDownloadRequest>()
    private var completionHideJob: Job? = null

    private val _activeDownloads = MutableStateFlow<Map<String, ActiveDownload>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, ActiveDownload>> = _activeDownloads.asStateFlow()

    private val _downloadBannerState = MutableStateFlow<DownloadBannerState?>(null)
    val downloadBannerState: StateFlow<DownloadBannerState?> = _downloadBannerState.asStateFlow()

    data class PendingDownloadRequest(
        val anime: AnimeItem,
        val seasonName: String,
        val episode: Episode,
        val source: VideoSource,
        val onRequireBrowserFallback: (String) -> Unit = {}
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
                    synchronized(queueLock) {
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
                    }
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
            refreshActiveBannerState()
            return
        }

        val requestData = PendingDownloadRequest(anime, seasonName, episode, source, onRequireBrowserFallback)
        val shouldStartNow: Boolean
        synchronized(queueLock) {
            if (activeJobs[episode.id]?.isActive == true || queuedEpisodeIds.contains(episode.id)) {
                return
            }
            pausedRequests[episode.id] = requestData
            val runningCount = activeJobs.count { it.value.isActive }
            if (runningCount >= MAX_CONCURRENT_DOWNLOADS) {
                queuedEpisodeIds.addLast(episode.id)
                shouldStartNow = false
            } else {
                shouldStartNow = true
            }
        }

        if (!shouldStartNow) {
            val existingBytes = File(downloadsDir, "${episode.id}.part").let { if (it.exists()) it.length() else 0L }
            _activeDownloads.update { map ->
                map + (episode.id to ActiveDownload(
                    episodeId = episode.id,
                    animeTitle = anime.title,
                    episodeTitle = episode.title,
                    quality = source.quality,
                    progressPercent = 0,
                    downloadedBytes = existingBytes,
                    status = DownloadStatus.QUEUED
                ))
            }
            refreshActiveBannerState()
            return
        }

        launchDownloadJob(requestData)
    }

    private fun launchDownloadJob(requestData: PendingDownloadRequest) {
        val anime = requestData.anime
        val seasonName = requestData.seasonName
        val episode = requestData.episode
        val source = requestData.source
        val onRequireBrowserFallback = requestData.onRequireBrowserFallback
        val lowerUrl = source.url.trim().lowercase()

        val job = scope.launch {
            val tempFile = File(downloadsDir, "${episode.id}.part")
            val metaFile = File(downloadsDir, "${episode.id}.meta")
            val existingBytes = if (tempFile.exists()) tempFile.length() else 0L

            completionHideJob?.cancel()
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
            refreshActiveBannerState()
            notificationHelper.showDownloading(
                episodeId = episode.id,
                animeTitle = anime.title,
                episodeTitle = episode.title,
                percent = 0,
                forceImmediate = true
            )

            try {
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
                        synchronized(queueLock) { pausedRequests.remove(episode.id) }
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
                        synchronized(queueLock) { pausedRequests.remove(episode.id) }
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
                                if (now - lastUiUpdate > 300L) {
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
                                    refreshActiveBannerState()
                                    notificationHelper.showDownloading(
                                        episodeId = episode.id,
                                        animeTitle = anime.title,
                                        episodeTitle = episode.title,
                                        percent = pct
                                    )
                                }
                            }
                        }
                    }

                    val actualSize = tempFile.length()
                    val sizeMatches = totalBytes <= 0L || actualSize == totalBytes
                    val minValidSize = actualSize >= MIN_VALID_VIDEO_BYTES
                    val mediaPlayable = verifyVideoFilePlayable(tempFile)

                    if (!sizeMatches || !minValidSize || !mediaPlayable) {
                        cleanupPartial(episode.id)
                        throw IllegalStateException("Download failed, retry")
                    }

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
                    synchronized(queueLock) {
                        pausedRequests.remove(episode.id)
                        activeJobs.remove(episode.id)
                    }
                    _activeDownloads.update { it - episode.id }
                    notificationHelper.showCompleted(episode.id, anime.title, episode.title)
                    showCompletionBanner("${anime.title} • ${episode.title}")
                    startNextQueuedIfAvailable()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                synchronized(queueLock) { activeJobs.remove(episode.id) }
                refreshActiveBannerState()
                startNextQueuedIfAvailable()
                throw e
            } catch (e: IOException) {
                val msg = if (e.message?.contains("ENOSPC", ignoreCase = true) == true) {
                    "Not enough storage space. Free up space and retry."
                } else {
                    e.localizedMessage ?: "Download failed, retry"
                }
                synchronized(queueLock) { activeJobs.remove(episode.id) }
                _activeDownloads.update { map ->
                    val existing = map[episode.id]
                    if (existing != null) {
                        map + (episode.id to existing.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = msg
                        ))
                    } else map
                }
                notificationHelper.showFailed(episode.id, anime.title, episode.title)
                refreshActiveBannerState()
                startNextQueuedIfAvailable()
            } catch (e: Exception) {
                synchronized(queueLock) { activeJobs.remove(episode.id) }
                _activeDownloads.update { map ->
                    val existing = map[episode.id]
                    if (existing != null) {
                        map + (episode.id to existing.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = e.message ?: "Download failed, retry"
                        ))
                    } else map
                }
                notificationHelper.showFailed(episode.id, anime.title, episode.title)
                refreshActiveBannerState()
                startNextQueuedIfAvailable()
            }
        }
        synchronized(queueLock) {
            activeJobs[episode.id] = job
        }
    }

    private fun startNextQueuedIfAvailable() {
        val nextReq: PendingDownloadRequest? = synchronized(queueLock) {
            val runningCount = activeJobs.count { it.value.isActive }
            if (runningCount >= MAX_CONCURRENT_DOWNLOADS || queuedEpisodeIds.isEmpty()) {
                null
            } else {
                var found: PendingDownloadRequest? = null
                while (queuedEpisodeIds.isNotEmpty() && found == null) {
                    val nextId = queuedEpisodeIds.removeFirst()
                    found = pausedRequests[nextId]
                }
                found
            }
        }
        if (nextReq != null) {
            launchDownloadJob(nextReq)
        }
    }

    private fun refreshActiveBannerState() {
        val map = _activeDownloads.value
        val activeList = map.values.filter { it.status == DownloadStatus.DOWNLOADING }
        val queuedCount = map.values.count { it.status == DownloadStatus.QUEUED }
        if (activeList.isNotEmpty()) {
            completionHideJob?.cancel()
            val primary = activeList.first()
            _downloadBannerState.value = DownloadBannerState(
                isCompleted = false,
                title = "${primary.animeTitle} • ${primary.episodeTitle}",
                progressPercent = primary.progressPercent,
                activeCount = activeList.size,
                queuedCount = queuedCount
            )
        } else if (queuedCount > 0) {
            completionHideJob?.cancel()
            val firstQueued = map.values.first { it.status == DownloadStatus.QUEUED }
            _downloadBannerState.value = DownloadBannerState(
                isCompleted = false,
                title = "${firstQueued.animeTitle} • ${firstQueued.episodeTitle}",
                progressPercent = 0,
                activeCount = 0,
                queuedCount = queuedCount
            )
        } else if (_downloadBannerState.value?.isCompleted != true) {
            _downloadBannerState.value = null
        }
    }

    private fun showCompletionBanner(title: String) {
        val stillActive = _activeDownloads.value.values.any {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
        }
        if (stillActive) {
            refreshActiveBannerState()
            return
        }
        _downloadBannerState.value = DownloadBannerState(
            isCompleted = true,
            title = title,
            progressPercent = 100
        )
        completionHideJob?.cancel()
        completionHideJob = scope.launch {
            delay(3000L)
            val hasRunning = _activeDownloads.value.values.any {
                it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
            }
            if (!hasRunning && _downloadBannerState.value?.isCompleted == true) {
                _downloadBannerState.value = null
            }
        }
    }

    fun pauseDownload(episodeId: String) {
        synchronized(queueLock) {
            queuedEpisodeIds.remove(episodeId)
            activeJobs[episodeId]?.cancel()
            activeJobs.remove(episodeId)
        }
        notificationHelper.cancelNotification(episodeId)
        _activeDownloads.update { map ->
            val current = map[episodeId] ?: return@update map
            map + (episodeId to current.copy(status = DownloadStatus.PAUSED))
        }
        refreshActiveBannerState()
        startNextQueuedIfAvailable()
    }

    fun resumeDownload(episodeId: String, onRequireBrowserFallback: (String) -> Unit = {}) {
        val pending = synchronized(queueLock) { pausedRequests[episodeId] } ?: return
        startDownload(
            anime = pending.anime,
            seasonName = pending.seasonName,
            episode = pending.episode,
            source = pending.source,
            onRequireBrowserFallback = onRequireBrowserFallback
        )
    }

    fun cancelDownload(episodeId: String) {
        synchronized(queueLock) {
            queuedEpisodeIds.remove(episodeId)
            activeJobs[episodeId]?.cancel()
            activeJobs.remove(episodeId)
            pausedRequests.remove(episodeId)
        }
        notificationHelper.cancelNotification(episodeId)
        cleanupPartial(episodeId)
        _activeDownloads.update { it - episodeId }
        refreshActiveBannerState()
        startNextQueuedIfAvailable()
    }

    suspend fun deleteDownloaded(episode: DownloadedEpisode) {
        runCatching { File(episode.filePath).delete() }
        cleanupPartial(episode.episodeId)
        notificationHelper.cancelNotification(episode.episodeId)
        prefsRepo.removeDownloadedEpisode(episode.episodeId)
    }

    suspend fun deleteDownloadedById(episodeId: String, filePath: String?) {
        if (!filePath.isNullOrBlank()) {
            runCatching { File(filePath).delete() }
        }
        cleanupPartial(episodeId)
        notificationHelper.cancelNotification(episodeId)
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
        const val MAX_CONCURRENT_DOWNLOADS = 2
    }
}
