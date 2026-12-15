package com.example.util

import com.example.model.AnimeItem
import com.example.model.AnimeSearchStat
import com.example.model.Category
import com.example.model.ContentSanitizer
import com.example.model.SearchSortOption
import com.example.model.SearchStat
import java.util.Locale

data class SearchIndexEntry(
    val anime: AnimeItem,
    val normalizedTitle: String,
    val titleWords: List<String>,
    val normalizedGenres: List<String>,
    val displayGenres: List<String>,
    val normalizedCategories: List<String>,
    val displayCategories: List<String>,
    val normalizedType: String,
    val normalizedDescription: String,
    val combinedIndex: String
)

data class SearchIndex(
    val entries: List<SearchIndexEntry> = emptyList(),
    val entriesById: Map<String, SearchIndexEntry> = emptyMap(),
    val popularGenres: List<Pair<String, Int>> = emptyList(),
    val popularCategories: List<String> = emptyList()
)

sealed interface LiveSearchSuggestion {
    data class AnimeSuggestion(
        val anime: AnimeItem,
        val matchTier: Int // 0 = title startsWith, 1 = title contains/word start, 2 = genre/category/keyword
    ) : LiveSearchSuggestion

    data class TaxonomySuggestion(
        val label: String,
        val isGenre: Boolean,
        val matchCount: Int
    ) : LiveSearchSuggestion
}

data class SearchQueryResults(
    val items: List<AnimeItem> = emptyList(),
    val availableGenres: List<String> = emptyList()
)

object SearchEngine {
    private val punctuationRegex = Regex("[\\p{Punct}]+")
    private val multiSpaceRegex = Regex("\\s+")
    private val firebaseInvalidKeyRegex = Regex("[.#$\\[\\]/]")

    fun normalizeQuery(raw: String): String {
        return raw
            .trim()
            .lowercase(Locale.US)
            .replace(punctuationRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    fun normalizeStatKey(raw: String): String {
        val cleaned = normalizeQuery(raw)
            .replace(firebaseInvalidKeyRegex, "")
            .replace(' ', '_')
            .take(64)
            .trim('_')
        return cleaned
    }

    fun buildIndex(
        animeList: List<AnimeItem>,
        categories: List<Category>
    ): SearchIndex {
        if (animeList.isEmpty()) return SearchIndex()
        val catNameById = categories.associate { it.id to it.name }
        val genreCounts = LinkedHashMap<String, Pair<String, Int>>()
        val catNamesSet = LinkedHashSet<String>()

        val entries = animeList.map { anime ->
            val normTitle = normalizeQuery(anime.title)
            val titleWords = if (normTitle.isBlank()) emptyList() else normTitle.split(' ')
            val cleanGenres = ContentSanitizer.sanitizeGenresList(anime.genres)
            val normGenres = cleanGenres.map { normalizeQuery(it) }.filter { it.isNotBlank() }
            cleanGenres.forEach { g ->
                val key = normalizeQuery(g)
                if (key.isNotBlank()) {
                    val prev = genreCounts[key]
                    genreCounts[key] = if (prev == null) g to 1 else prev.first to (prev.second + 1)
                }
            }
            val dispCats = anime.categoryIds.mapNotNull { catNameById[it]?.takeIf(String::isNotBlank) }
            dispCats.forEach { catNamesSet.add(it) }
            val normCats = dispCats.map { normalizeQuery(it) }.filter { it.isNotBlank() }
            val normType = normalizeQuery(anime.type)
            val normDesc = normalizeQuery(anime.description)
            val combined = buildString {
                append(normTitle).append(' ')
                normGenres.forEach { append(it).append(' ') }
                normCats.forEach { append(it).append(' ') }
                append(normType).append(' ')
                append(normDesc)
            }.trim()
            SearchIndexEntry(
                anime = anime,
                normalizedTitle = normTitle,
                titleWords = titleWords,
                normalizedGenres = normGenres,
                displayGenres = cleanGenres,
                normalizedCategories = normCats,
                displayCategories = dispCats,
                normalizedType = normType,
                normalizedDescription = normDesc,
                combinedIndex = combined
            )
        }

        val popularGenres = genreCounts.values
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
            .map { it.first to it.second }

        return SearchIndex(
            entries = entries,
            entriesById = entries.associateBy { it.anime.id },
            popularGenres = popularGenres,
            popularCategories = catNamesSet.toList()
        )
    }

    /**
     * Builds ordered real-time suggestions:
     * 1) Titles starting with query
     * 2) Titles containing query
     * 3) Matching genres and categories
     */
    fun buildLiveSuggestions(
        index: SearchIndex,
        rawQuery: String,
        maxAnime: Int = 8,
        maxTaxonomy: Int = 5
    ): List<LiveSearchSuggestion> {
        val q = normalizeQuery(rawQuery)
        if (q.isBlank() || index.entries.isEmpty()) return emptyList()

        val startsWithMatches = ArrayList<LiveSearchSuggestion.AnimeSuggestion>()
        val containsMatches = ArrayList<LiveSearchSuggestion.AnimeSuggestion>()
        val seenIds = HashSet<String>()

        for (entry in index.entries) {
            if (entry.normalizedTitle.startsWith(q)) {
                seenIds.add(entry.anime.id)
                startsWithMatches.add(LiveSearchSuggestion.AnimeSuggestion(entry.anime, matchTier = 0))
            }
        }
        for (entry in index.entries) {
            if (seenIds.contains(entry.anime.id)) continue
            if (entry.normalizedTitle.contains(q) || entry.titleWords.any { it.startsWith(q) }) {
                seenIds.add(entry.anime.id)
                containsMatches.add(LiveSearchSuggestion.AnimeSuggestion(entry.anime, matchTier = 1))
            }
        }

        val animeResults = (startsWithMatches + containsMatches).take(maxAnime)

        val taxonomySuggestions = ArrayList<LiveSearchSuggestion.TaxonomySuggestion>()
        val seenTax = HashSet<String>()
        for ((genreName, count) in index.popularGenres) {
            val normGenre = normalizeQuery(genreName)
            if (normGenre.startsWith(q) || normGenre.contains(q)) {
                val key = "g_$normGenre"
                if (seenTax.add(key)) {
                    taxonomySuggestions.add(
                        LiveSearchSuggestion.TaxonomySuggestion(
                            label = genreName,
                            isGenre = true,
                            matchCount = count
                        )
                    )
                }
            }
            if (taxonomySuggestions.size >= maxTaxonomy) break
        }
        if (taxonomySuggestions.size < maxTaxonomy) {
            for (catName in index.popularCategories) {
                val normCat = normalizeQuery(catName)
                if (normCat.startsWith(q) || normCat.contains(q)) {
                    val key = "c_$normCat"
                    if (seenTax.add(key)) {
                        val cnt = index.entries.count { e -> e.normalizedCategories.any { it == normCat } }
                        taxonomySuggestions.add(
                            LiveSearchSuggestion.TaxonomySuggestion(
                                label = catName,
                                isGenre = false,
                                matchCount = cnt
                            )
                        )
                    }
                }
                if (taxonomySuggestions.size >= maxTaxonomy) break
            }
        }

        return animeResults + taxonomySuggestions
    }

    /**
     * Full search matching title, genre, category, type, and description keywords.
     * Supports case-insensitive, trimmed, punctuation-stripped, and partial word matching.
     */
    fun searchResults(
        index: SearchIndex,
        rawQuery: String,
        genreFilter: String? = null,
        sortOption: SearchSortOption = SearchSortOption.RELEVANCE
    ): SearchQueryResults {
        val q = normalizeQuery(rawQuery)
        if (q.isBlank() || index.entries.isEmpty()) return SearchQueryResults()

        val tokens = q.split(' ').filter { it.isNotBlank() }
        val scored = ArrayList<Pair<SearchIndexEntry, Int>>()

        for (entry in index.entries) {
            val score = computeRelevanceScore(entry, q, tokens)
            if (score > 0) {
                scored.add(entry to score)
            }
        }

        val genreCounts = LinkedHashMap<String, Pair<String, Int>>()
        for ((entry, _) in scored) {
            entry.displayGenres.forEach { g ->
                val gk = normalizeQuery(g)
                if (gk.isNotBlank()) {
                    val prev = genreCounts[gk]
                    genreCounts[gk] = if (prev == null) g to 1 else prev.first to (prev.second + 1)
                }
            }
        }
        val availableGenres = genreCounts.values
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
            .map { it.first }

        val normGenreFilter = genreFilter?.let { normalizeQuery(it) }?.takeIf { it.isNotBlank() }
        val filtered = if (normGenreFilter == null) {
            scored
        } else {
            scored.filter { (entry, _) ->
                entry.normalizedGenres.any { it == normGenreFilter || it.contains(normGenreFilter) }
            }
        }

        val sorted = when (sortOption) {
            SearchSortOption.RELEVANCE -> filtered.sortedWith(
                compareByDescending<Pair<SearchIndexEntry, Int>> { it.second }
                    .thenByDescending { it.first.anime.rating }
                    .thenByDescending { it.first.anime.createdAt }
            )
            SearchSortOption.NEWEST -> filtered.sortedWith(
                compareByDescending<Pair<SearchIndexEntry, Int>> { it.first.anime.createdAt }
                    .thenByDescending { it.second }
            )
            SearchSortOption.TOP_RATED -> filtered.sortedWith(
                compareByDescending<Pair<SearchIndexEntry, Int>> { it.first.anime.rating }
                    .thenByDescending { it.second }
            )
        }

        return SearchQueryResults(
            items = sorted.map { it.first.anime },
            availableGenres = availableGenres
        )
    }

    private fun computeRelevanceScore(
        entry: SearchIndexEntry,
        fullQuery: String,
        tokens: List<String>
    ): Int {
        var score = 0
        if (entry.normalizedTitle == fullQuery) score += 200
        else if (entry.normalizedTitle.startsWith(fullQuery)) score += 140
        else if (entry.titleWords.any { it.startsWith(fullQuery) }) score += 110
        else if (entry.normalizedTitle.contains(fullQuery)) score += 90

        if (entry.normalizedGenres.any { it == fullQuery }) score += 85
        else if (entry.normalizedGenres.any { it.startsWith(fullQuery) || it.contains(fullQuery) }) score += 70

        if (entry.normalizedCategories.any { it == fullQuery }) score += 65
        else if (entry.normalizedCategories.any { it.contains(fullQuery) }) score += 50

        if (entry.normalizedType == fullQuery || entry.normalizedType.contains(fullQuery)) score += 45

        if (score == 0 && entry.normalizedDescription.contains(fullQuery)) {
            score += 25
        }

        // Multi-word / partial word matching across combined index
        if (score == 0 && tokens.isNotEmpty()) {
            val allTokensMatch = tokens.all { token ->
                entry.combinedIndex.contains(token)
            }
            if (allTokensMatch) {
                score = 20 + tokens.count { t -> entry.normalizedTitle.contains(t) } * 15
            }
        }
        return score
    }

    /**
     * Merges Firebase trending search stats with top-rated/recent titles as fallback
     * so Trending Searches never looks empty on new installs.
     */
    fun buildTrendingTerms(
        stats: List<SearchStat>,
        animeList: List<AnimeItem>,
        limit: Int = 10
    ): List<String> {
        val out = ArrayList<String>(limit)
        val seen = HashSet<String>()

        stats.sortedByDescending { it.count }.forEach { stat ->
            val label = stat.displayTerm.trim().ifBlank { stat.termKey.replace('_', ' ') }
            val key = normalizeQuery(label)
            if (key.isNotBlank() && seen.add(key)) {
                out.add(label)
            }
            if (out.size >= limit) return out
        }

        val fallbackTitles = (animeList.sortedByDescending { it.rating }.take(6) +
            animeList.sortedByDescending { it.createdAt }.take(6))
        for (anime in fallbackTitles) {
            val key = normalizeQuery(anime.title)
            if (key.isNotBlank() && seen.add(key)) {
                out.add(anime.title)
            }
            if (out.size >= limit) break
        }
        return out
    }

    /**
     * Merges Firebase /animeStats search counts with top-rated/recent anime fallback
     * so Most Searched always has a clean ranked list.
     */
    fun buildMostSearchedAnime(
        animeStats: List<AnimeSearchStat>,
        animeList: List<AnimeItem>,
        limit: Int = 8
    ): List<AnimeItem> {
        if (animeList.isEmpty()) return emptyList()
        val byId = animeList.associateBy { it.id }
        val out = ArrayList<AnimeItem>(limit)
        val seen = HashSet<String>()

        animeStats.sortedByDescending { it.searchCount }.forEach { stat ->
            val anime = byId[stat.animeId]
            if (anime != null && seen.add(anime.id)) {
                out.add(anime)
            }
            if (out.size >= limit) return out
        }

        val fallback = animeList.sortedWith(
            compareByDescending<AnimeItem> { it.rating }.thenByDescending { it.createdAt }
        )
        for (anime in fallback) {
            if (seen.add(anime.id)) {
                out.add(anime)
            }
            if (out.size >= limit) break
        }
        return out
    }
}
