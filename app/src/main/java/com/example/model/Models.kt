package com.example.model

import androidx.compose.runtime.Immutable

enum class ContentType(val raw: String) {
    ANIME("anime"),
    SERIES("series");

    companion object {
        fun fromRaw(raw: String?): ContentType =
            if (raw.equals("series", ignoreCase = true)) SERIES else ANIME
    }
}

@Immutable
data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "user", // "admin" | "user"
    val createdAt: Long = 0L,
    val banned: Boolean = false
) {
    val isAdmin: Boolean get() = role == "admin"
}

@Immutable
data class Category(
    val id: String = "",
    val name: String = "",
    val order: Int = 0
)

@Immutable
data class Season(
    val id: String = "",
    val name: String = "",
    val order: Int = 0
)

@Immutable
data class AnimeItem(
    val id: String = "",
    val title: String = "",
    val posterUrl: String = "",
    val description: String = "",
    val rating: Double = 0.0,
    val year: Int = 2025,
    val status: String = "Ongoing",
    val genres: List<String> = emptyList(),
    val categoryIds: List<String> = emptyList(),
    val type: String = "anime",
    val badgeTag: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val seasons: List<Season> = emptyList()
)

@Immutable
data class VideoSource(
    val quality: String = "Auto", // "360p"|"480p"|"720p"|"1080p"|"Auto"
    val url: String = "",
    val type: String = "direct", // "direct"|"embed"
    val parts: List<String> = emptyList()
) {
    val allUrls: List<String>
        get() = if (parts.isNotEmpty()) {
            parts.map { it.trim() }.filter { it.isNotBlank() }
        } else if (url.contains("\n")) {
            url.lines().map { it.trim() }.filter { it.isNotBlank() }
        } else if (url.isNotBlank()) {
            listOf(url.trim())
        } else {
            emptyList()
        }
}

@Immutable
data class Episode(
    val id: String = "",
    val animeId: String = "",
    val seasonId: String = "",
    val title: String = "",
    val thumbnailUrl: String = "",
    val order: Int = 1,
    val durationSec: Int = 0,
    val createdAt: Long = 0L,
    val sources: List<VideoSource> = emptyList()
)

@Immutable
data class BannerItem(
    val id: String = "",
    val imageUrl: String = "",
    val title: String = "",
    val order: Int = 0,
    val actionType: String = "anime", // "anime"|"link"
    val animeId: String = "",
    val linkUrl: String = "",
    val buttonText: String = ""
)

@Immutable
data class WatchHistoryItem(
    val episodeId: String = "",
    val animeId: String = "",
    val seasonId: String = "",
    val episodeTitle: String = "",
    val animeTitle: String = "",
    val posterUrl: String = "",
    val progressSec: Long = 0L,
    val durationSec: Long = 0L,
    val updatedAt: Long = 0L
) {
    val progressFraction: Float
        get() = if (durationSec > 0L) (progressSec.toFloat() / durationSec.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class BrokenLinkReport(
    val id: String = "",
    val animeId: String = "",
    val animeTitle: String = "",
    val seasonId: String = "",
    val episodeId: String = "",
    val episodeTitle: String = "",
    val sourceUrl: String = "",
    val reason: String = "",
    val reportedBy: String = "",
    val createdAt: Long = 0L
)

@Immutable
data class DownloadedEpisode(
    val episodeId: String = "",
    val animeId: String = "",
    val seasonId: String = "",
    val animeTitle: String = "",
    val seasonName: String = "",
    val episodeTitle: String = "",
    val posterUrl: String = "",
    val thumbnailUrl: String = "",
    val quality: String = "Auto",
    val filePath: String = "",
    val fileSizeBytes: Long = 0L,
    val expectedSizeBytes: Long = 0L,
    val mimeType: String = "video/mp4",
    val verified: Boolean = true,
    val downloadedAt: Long = 0L,
    val partPaths: List<String> = emptyList()
) {
    val allFilePaths: List<String>
        get() = if (partPaths.isNotEmpty()) partPaths else if (filePath.isNotBlank()) listOf(filePath) else emptyList()
}

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    FAILED
}

@Immutable
data class ActiveDownload(
    val episodeId: String,
    val animeTitle: String,
    val episodeTitle: String,
    val quality: String,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.DOWNLOADING,
    val errorMessage: String? = null
)

@Immutable
data class DownloadBannerState(
    val isCompleted: Boolean = false,
    val title: String = "",
    val progressPercent: Int = 0,
    val activeCount: Int = 0,
    val queuedCount: Int = 0
)

@Immutable
data class SearchStat(
    val termKey: String = "",
    val displayTerm: String = "",
    val count: Long = 0L,
    val lastSearchedAt: Long = 0L
)

@Immutable
data class AnimeSearchStat(
    val animeId: String = "",
    val searchCount: Long = 0L,
    val lastSearchedAt: Long = 0L
)

enum class SearchSortOption {
    RELEVANCE,
    NEWEST,
    TOP_RATED
}

@Immutable
data class AppSettings(
    val language: String = "en", // "en" | "bn"
    val autoDownloadEnabled: Boolean = false,
    val wifiOnlyDownload: Boolean = true,
    val maxAutoDownloadMb: Int = 2048
)

object ContentSanitizer {
    private val htmlTagRegex = Regex("<[^>]*>")
    private val controlCharRegex = Regex("[\\p{Cntrl}&&[^\n\t]]")

    const val MAX_GENRE_LENGTH = 30

    fun sanitizeText(input: String): String {
        return input
            .replace(htmlTagRegex, "")
            .replace(controlCharRegex, "")
            .trim()
    }

    fun isValidHttpUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("https://") || trimmed.startsWith("http://")
    }

    fun formatGenreDisplay(raw: String): String {
        val clean = sanitizeText(raw).lowercase()
        if (clean.isBlank()) return ""
        return clean.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch -> ch.titlecase() }
            }
    }

    fun normalizeGenreKey(raw: String): String = sanitizeText(raw).lowercase()

    fun hasInvalidLegacyGenres(raw: List<String>): Boolean =
        raw.any { sanitizeText(it).length > MAX_GENRE_LENGTH }

    fun sanitizeGenresList(raw: List<String>): List<String> {
        return raw.mapNotNull { item ->
            val cleaned = sanitizeText(item)
            if (cleaned.isBlank() || cleaned.length > MAX_GENRE_LENGTH || cleaned.contains("\n")) {
                null
            } else {
                formatGenreDisplay(cleaned)
            }
        }
            .filter { it.isNotBlank() }
            .distinctBy { normalizeGenreKey(it) }
    }

    fun detectSourceType(url: String, explicitType: String? = null): String {
        val lower = url.trim().lowercase().substringBefore("?").substringBefore("#")
        val directExtensions = listOf(".mp4", ".m3u8", ".mkv", ".webm", ".mov", ".m4v", ".ts")
        if (directExtensions.any { lower.endsWith(it) || lower.contains("$it/") }) return "direct"
        if (lower.contains("youtube.com") || lower.contains("youtu.be") ||
            lower.contains("vimeo.com") || lower.contains("dailymotion") || lower.contains("embed")
        ) {
            return "embed"
        }
        if (explicitType == "embed") return "embed"
        // Default unknown HTTP URLs to "direct" so ExoPlayer attempts playback first
        return "direct"
    }

    fun detectMimeType(url: String, contentTypeHeader: String? = null): String {
        val header = contentTypeHeader.orEmpty().substringBefore(";").trim().lowercase()
        if (header.startsWith("video/")) {
            return if (header == "video/x-matroska" || header == "video/mkv") "video/x-matroska" else header
        }
        if (header == "application/vnd.apple.mpegurl" || header == "application/x-mpegurl") {
            return header
        }
        val lower = url.trim().lowercase().substringBefore("?").substringBefore("#")
        return when {
            lower.endsWith(".m3u8") -> "application/vnd.apple.mpegurl"
            lower.endsWith(".webm") -> "video/webm"
            lower.endsWith(".mkv") -> "video/x-matroska"
            lower.endsWith(".mov") -> "video/quicktime"
            else -> "video/mp4"
        }
    }

    fun detectFileExtension(mimeType: String, url: String): String {
        val lowerUrl = url.trim().lowercase().substringBefore("?").substringBefore("#")
        return when {
            mimeType.contains("webm") || lowerUrl.endsWith(".webm") -> "webm"
            mimeType.contains("matroska") || lowerUrl.endsWith(".mkv") -> "mkv"
            mimeType.contains("quicktime") || lowerUrl.endsWith(".mov") -> "mov"
            else -> "mp4"
        }
    }

    const val MAX_BADGE_LENGTH = 16

    fun sanitizeBadgeTag(raw: String): String {
        return sanitizeText(raw)
            .replace("\n", " ")
            .replace("\t", " ")
            .trim()
            .take(MAX_BADGE_LENGTH)
    }

    fun resolvePosterBadgeText(badgeTag: String, localizedNewLabel: String): String {
        val clean = sanitizeBadgeTag(badgeTag)
        return when {
            clean.isBlank() -> ""
            clean.equals("NEW", ignoreCase = true) -> localizedNewLabel
            else -> clean
        }
    }

    fun isRecentlyUpdated(anime: AnimeItem, nowMs: Long = System.currentTimeMillis()): Boolean {
        val ref = maxOf(anime.updatedAt, anime.createdAt)
        if (ref <= 0L) return false
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        return (nowMs - ref) <= sevenDaysMs
    }
}
