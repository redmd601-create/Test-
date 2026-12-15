package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AnimeItem
import com.example.model.AppSettings
import com.example.model.BannerItem
import com.example.model.Category
import com.example.model.DownloadedEpisode
import com.example.model.Season
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "anime_galaxy_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val AUTO_DOWNLOAD = booleanPreferencesKey("auto_download")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val MAX_STORAGE_MB = intPreferencesKey("max_storage_mb")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_json")
        val DOWNLOADED_EPISODES = stringPreferencesKey("downloaded_episodes_json")
        val CACHED_ANIME_JSON = stringPreferencesKey("cached_anime_json")
        val CACHED_CATEGORIES_JSON = stringPreferencesKey("cached_categories_json")
        val CACHED_BANNERS_JSON = stringPreferencesKey("cached_banners_json")
        val NOTIF_PROMPT_DECISION = stringPreferencesKey("notif_prompt_decision")
        val NOTIF_PROMPT_DISMISSED_AT = longPreferencesKey("notif_prompt_dismissed_at")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            language = prefs[Keys.LANGUAGE] ?: "en",
            autoDownloadEnabled = prefs[Keys.AUTO_DOWNLOAD] ?: false,
            wifiOnlyDownload = prefs[Keys.WIFI_ONLY] ?: true,
            maxAutoDownloadMb = prefs[Keys.MAX_STORAGE_MB] ?: 2048
        )
    }

    val recentSearchesFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        parseStringList(prefs[Keys.RECENT_SEARCHES])
    }.flowOn(Dispatchers.Default)

    val downloadedEpisodesFlow: Flow<List<DownloadedEpisode>> = context.dataStore.data.map { prefs ->
        parseDownloadedEpisodes(prefs[Keys.DOWNLOADED_EPISODES])
    }.flowOn(Dispatchers.Default)

    val cachedAnimeFlow: Flow<List<AnimeItem>> = context.dataStore.data.map { prefs ->
        parseCachedAnime(prefs[Keys.CACHED_ANIME_JSON])
    }.flowOn(Dispatchers.Default)

    val cachedCategoriesFlow: Flow<List<Category>> = context.dataStore.data.map { prefs ->
        parseCachedCategories(prefs[Keys.CACHED_CATEGORIES_JSON])
    }.flowOn(Dispatchers.Default)

    val cachedBannersFlow: Flow<List<BannerItem>> = context.dataStore.data.map { prefs ->
        parseCachedBanners(prefs[Keys.CACHED_BANNERS_JSON])
    }.flowOn(Dispatchers.Default)

    val notifPromptStateFlow: Flow<Pair<String, Long>> = context.dataStore.data.map { prefs ->
        val decision = prefs[Keys.NOTIF_PROMPT_DECISION] ?: "none"
        val dismissedAt = prefs[Keys.NOTIF_PROMPT_DISMISSED_AT] ?: 0L
        decision to dismissedAt
    }

    suspend fun setNotificationPromptDecision(decision: String, dismissedAtMs: Long = 0L) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_PROMPT_DECISION] = decision
            prefs[Keys.NOTIF_PROMPT_DISMISSED_AT] = dismissedAtMs
        }
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setAutoDownload(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DOWNLOAD] = enabled }
    }

    suspend fun setWifiOnly(wifiOnly: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY] = wifiOnly }
    }

    suspend fun setMaxStorageMb(mb: Int) {
        context.dataStore.edit { it[Keys.MAX_STORAGE_MB] = mb }
    }

    suspend fun cacheCatalogSnapshot(
        animeList: List<AnimeItem>? = null,
        categories: List<Category>? = null,
        banners: List<BannerItem>? = null,
        maxAnimeItems: Int = 100
    ) {
        val (encodedAnime, encodedCats, encodedBans) = withContext(Dispatchers.Default) {
            Triple(
                animeList?.let { encodeAnimeList(it, maxAnimeItems) },
                categories?.let { encodeCategories(it) },
                banners?.let { encodeBanners(it) }
            )
        }
        context.dataStore.edit { prefs ->
            if (encodedAnime != null) prefs[Keys.CACHED_ANIME_JSON] = encodedAnime
            if (encodedCats != null) prefs[Keys.CACHED_CATEGORIES_JSON] = encodedCats
            if (encodedBans != null) prefs[Keys.CACHED_BANNERS_JSON] = encodedBans
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = parseStringList(prefs[Keys.RECENT_SEARCHES]).toMutableList()
            current.removeAll { it.equals(clean, ignoreCase = true) }
            current.add(0, clean)
            val trimmed = current.take(10)
            prefs[Keys.RECENT_SEARCHES] = JSONArray(trimmed).toString()
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { it[Keys.RECENT_SEARCHES] = "[]" }
    }

    suspend fun saveDownloadedEpisode(episode: DownloadedEpisode) {
        context.dataStore.edit { prefs ->
            val list = parseDownloadedEpisodes(prefs[Keys.DOWNLOADED_EPISODES]).toMutableList()
            list.removeAll { it.episodeId == episode.episodeId }
            list.add(0, episode)
            prefs[Keys.DOWNLOADED_EPISODES] = encodeDownloadedEpisodes(list)
        }
    }

    suspend fun removeDownloadedEpisode(episodeId: String) {
        context.dataStore.edit { prefs ->
            val list = parseDownloadedEpisodes(prefs[Keys.DOWNLOADED_EPISODES])
                .filterNot { it.episodeId == episodeId }
            prefs[Keys.DOWNLOADED_EPISODES] = encodeDownloadedEpisodes(list)
        }
    }

    private fun parseStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList { for (i in 0 until arr.length()) add(arr.getString(i)) }
        }.getOrDefault(emptyList())
    }

    private fun parseDownloadedEpisodes(raw: String?): List<DownloadedEpisode> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val partPathsArr = obj.optJSONArray("partPaths")
                    val partPaths = if (partPathsArr != null) {
                        (0 until partPathsArr.length()).mapNotNull { partPathsArr.optString(it).takeIf(String::isNotBlank) }
                    } else emptyList()
                    add(
                        DownloadedEpisode(
                            episodeId = obj.optString("episodeId"),
                            animeId = obj.optString("animeId"),
                            seasonId = obj.optString("seasonId"),
                            animeTitle = obj.optString("animeTitle"),
                            seasonName = obj.optString("seasonName"),
                            episodeTitle = obj.optString("episodeTitle"),
                            posterUrl = obj.optString("posterUrl"),
                            thumbnailUrl = obj.optString("thumbnailUrl"),
                            quality = obj.optString("quality", "Auto"),
                            filePath = obj.optString("filePath"),
                            fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                            expectedSizeBytes = obj.optLong("expectedSizeBytes", 0L),
                            mimeType = obj.optString("mimeType", "video/mp4"),
                            verified = obj.optBoolean("verified", true),
                            downloadedAt = obj.optLong("downloadedAt", 0L),
                            partPaths = partPaths
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeDownloadedEpisodes(list: List<DownloadedEpisode>): String {
        val arr = JSONArray()
        list.forEach { ep ->
            arr.put(
                JSONObject().apply {
                    put("episodeId", ep.episodeId)
                    put("animeId", ep.animeId)
                    put("seasonId", ep.seasonId)
                    put("animeTitle", ep.animeTitle)
                    put("seasonName", ep.seasonName)
                    put("episodeTitle", ep.episodeTitle)
                    put("posterUrl", ep.posterUrl)
                    put("thumbnailUrl", ep.thumbnailUrl)
                    put("quality", ep.quality)
                    put("filePath", ep.filePath)
                    put("fileSizeBytes", ep.fileSizeBytes)
                    put("expectedSizeBytes", ep.expectedSizeBytes)
                    put("mimeType", ep.mimeType)
                    put("verified", ep.verified)
                    put("downloadedAt", ep.downloadedAt)
                    if (ep.partPaths.isNotEmpty()) {
                        put("partPaths", JSONArray(ep.partPaths))
                    }
                }
            )
        }
        return arr.toString()
    }

    private fun encodeAnimeList(list: List<AnimeItem>, maxItems: Int = 100): String {
        val arr = JSONArray()
        list.take(maxItems).forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("posterUrl", a.posterUrl)
                    put("description", a.description)
                    put("rating", a.rating)
                    put("year", a.year)
                    put("status", a.status)
                    put("genres", JSONArray(a.genres))
                    put("categoryIds", JSONArray(a.categoryIds))
                    put("type", a.type)
                    put("badgeTag", a.badgeTag)
                    put("createdAt", a.createdAt)
                    put("updatedAt", a.updatedAt)
                    put("seasons", JSONArray().apply {
                        a.seasons.forEach { s ->
                            put(JSONObject().apply {
                                put("id", s.id)
                                put("name", s.name)
                                put("order", s.order)
                            })
                        }
                    })
                }
            )
        }
        return arr.toString()
    }

    private fun parseCachedAnime(raw: String?): List<AnimeItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val gArr = o.optJSONArray("genres") ?: JSONArray()
                    val cArr = o.optJSONArray("categoryIds") ?: JSONArray()
                    val sArr = o.optJSONArray("seasons") ?: JSONArray()
                    add(
                        AnimeItem(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            posterUrl = o.optString("posterUrl"),
                            description = o.optString("description"),
                            rating = o.optDouble("rating", 0.0),
                            year = o.optInt("year", 2025),
                            status = o.optString("status", "Ongoing"),
                            genres = List(gArr.length()) { idx -> gArr.getString(idx) },
                            categoryIds = List(cArr.length()) { idx -> cArr.getString(idx) },
                            type = o.optString("type", "anime"),
                            badgeTag = o.optString("badgeTag", ""),
                            createdAt = o.optLong("createdAt", 0L),
                            updatedAt = o.optLong("updatedAt", 0L),
                            seasons = List(sArr.length()) { idx ->
                                val so = sArr.getJSONObject(idx)
                                Season(so.optString("id"), so.optString("name"), so.optInt("order", 1))
                            }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCategories(list: List<Category>): String {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("order", c.order)
            })
        }
        return arr.toString()
    }

    private fun parseCachedCategories(raw: String?): List<Category> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Category(o.optString("id"), o.optString("name"), o.optInt("order", 0))
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeBanners(list: List<BannerItem>): String {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("imageUrl", b.imageUrl)
                put("title", b.title)
                put("order", b.order)
                put("actionType", b.actionType)
                put("animeId", b.animeId)
                put("linkUrl", b.linkUrl)
                put("buttonText", b.buttonText)
            })
        }
        return arr.toString()
    }

    private fun parseCachedBanners(raw: String?): List<BannerItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                BannerItem(
                    id = o.optString("id"),
                    imageUrl = o.optString("imageUrl"),
                    title = o.optString("title"),
                    order = o.optInt("order", 0),
                    actionType = o.optString("actionType", "anime"),
                    animeId = o.optString("animeId"),
                    linkUrl = o.optString("linkUrl"),
                    buttonText = o.optString("buttonText")
                )
            }
        }.getOrDefault(emptyList())
    }
}
