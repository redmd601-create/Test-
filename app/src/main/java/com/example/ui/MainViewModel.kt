package com.example.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.BannedUserException
import com.example.data.EpisodeDownloadManager
import com.example.data.FirebaseService
import com.example.data.PreferencesRepository
import com.example.i18n.AppStrings
import com.example.i18n.stringsFor
import com.example.model.ActiveDownload
import com.example.model.AnimeItem
import com.example.model.AppSettings
import com.example.model.BannerItem
import com.example.model.BrokenLinkReport
import com.example.model.Category
import com.example.model.ContentSanitizer
import com.example.model.DownloadBannerState
import com.example.model.DownloadedEpisode
import com.example.model.Episode
import com.example.model.SearchSortOption
import com.example.model.Season
import com.example.model.UserProfile
import com.example.model.VideoSource
import com.example.model.WatchHistoryItem
import com.example.util.DeviceCapability
import com.example.util.DeviceCapabilityDetector
import com.example.util.LiveSearchSuggestion
import com.example.util.NetworkMonitor
import com.example.util.NetworkStatus
import com.example.util.SearchEngine
import com.example.util.SearchIndex
import com.example.util.SearchQueryResults
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val firebase = FirebaseService(application)
    private val prefs = PreferencesRepository(application)
    val downloadManager = EpisodeDownloadManager(application, prefs)
    private val networkMonitor = NetworkMonitor(application)
    val deviceCapability: DeviceCapability = DeviceCapabilityDetector.detect(application)

    private val _splashFinished = MutableStateFlow(false)
    val splashFinished: StateFlow<Boolean> = _splashFinished.asStateFlow()

    private val _postFirstPaintReady = MutableStateFlow(false)
    private val _fatalErrorMessage = MutableStateFlow<String?>(null)
    val fatalErrorMessage: StateFlow<String?> = _fatalErrorMessage.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _selectedAnimeId = MutableStateFlow<String?>(null)
    private val _animeFetchLimit = MutableStateFlow(100)

    // Bounded in-memory LRU cache (max 10 anime) so episode details open instantly without memory bloat
    private val episodeCacheLock = Any()
    private val episodeCache = object : LinkedHashMap<String, Map<String, List<Episode>>>(12, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Map<String, List<Episode>>>?): Boolean {
            return size > 10
        }
    }
    private val prefetchedIds = mutableSetOf<String>()
    private val prewarmedImageKeys = mutableSetOf<String>()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _browserFallbackEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val browserFallbackEvents: SharedFlow<String> = _browserFallbackEvents.asSharedFlow()

    private val signUpAttemptTimestamps = mutableListOf<Long>()

    val settings: StateFlow<AppSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val strings: StateFlow<AppStrings> = settings
        .map { stringsFor(it.language) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, stringsFor("en"))

    val networkStatus: StateFlow<NetworkStatus> = networkMonitor.status

    val recentSearches: StateFlow<List<String>> = prefs.recentSearchesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedEpisodes: StateFlow<List<DownloadedEpisode>> = prefs.downloadedEpisodesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeDownloads: StateFlow<Map<String, ActiveDownload>> = downloadManager.activeDownloads
    val downloadBannerState: StateFlow<DownloadBannerState?> = downloadManager.downloadBannerState

    val notifPromptState: StateFlow<Pair<String, Long>> = prefs.notifPromptStateFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "none" to 0L)

    private val authUserFlow = firebase.authStateFlow()

    val currentUser: StateFlow<UserProfile?> = authUserFlow
        .flatMapLatest { fbUser ->
            if (fbUser == null) flowOf(null) else firebase.observeUserProfile(fbUser.uid)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _banners = MutableStateFlow<List<BannerItem>>(emptyList())
    val banners: StateFlow<List<BannerItem>> = _banners.asStateFlow()

    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories: StateFlow<List<Category>> = _categories.asStateFlow()

    private val _animeList = MutableStateFlow<List<AnimeItem>>(emptyList())
    val animeList: StateFlow<List<AnimeItem>> = _animeList.asStateFlow()

    private val _isInitialCatalogLoading = MutableStateFlow(true)
    val isInitialCatalogLoading: StateFlow<Boolean> = _isInitialCatalogLoading.asStateFlow()

    val trendingAnime: StateFlow<List<AnimeItem>> = animeList
        .map { list -> list.sortedByDescending { it.rating }.take(12) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentAnime: StateFlow<List<AnimeItem>> = animeList
        .map { list -> list.sortedByDescending { it.createdAt }.take(12) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categoryAnimeMap: StateFlow<Map<String, List<AnimeItem>>> = combine(animeList, categories) { list, cats ->
        cats.associate { cat ->
            cat.id to list.filter { it.categoryIds.contains(cat.id) }.take(12)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val newAnimeIds: StateFlow<Set<String>> = animeList
        .map { list ->
            val now = System.currentTimeMillis()
            list.asSequence()
                .filter { ContentSanitizer.isRecentlyUpdated(it, now) }
                .map { it.id }
                .toSet()
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val allKnownGenres: StateFlow<List<String>> = animeList
        .map { list ->
            list.flatMap { it.genres }
                .map { ContentSanitizer.formatGenreDisplay(it) }
                .filter { it.isNotBlank() }
                .distinctBy { ContentSanitizer.normalizeGenreKey(it) }
                .sorted()
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchIndex: StateFlow<SearchIndex> = combine(animeList, categories) { list, cats ->
        SearchEngine.buildIndex(list, cats)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchIndex())

    private val rawTrendingSearchStats = _postFirstPaintReady
        .flatMapLatest { ready ->
            if (ready) firebase.observeTrendingSearchStats(limit = 10) else flowOf(emptyList())
        }

    private val rawMostSearchedAnimeStats = _postFirstPaintReady
        .flatMapLatest { ready ->
            if (ready) firebase.observeMostSearchedAnimeStats(limit = 10) else flowOf(emptyList())
        }

    val trendingSearchTerms: StateFlow<List<String>> = combine(rawTrendingSearchStats, animeList) { stats, list ->
        SearchEngine.buildTrendingTerms(stats, list, limit = 10)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mostSearchedAnime: StateFlow<List<AnimeItem>> = combine(rawMostSearchedAnimeStats, animeList) { stats, list ->
        SearchEngine.buildMostSearchedAnime(stats, list, limit = 8)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myListIds: StateFlow<Set<String>> = combine(authUserFlow, _postFirstPaintReady) { fbUser, ready ->
        if (ready) fbUser else null
    }.flatMapLatest { fbUser ->
        if (fbUser == null) flowOf(emptySet()) else firebase.observeMyList(fbUser.uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val myListAnime: StateFlow<List<AnimeItem>> = combine(animeList, myListIds) { list, ids ->
        if (ids.isEmpty()) emptyList() else list.filter { ids.contains(it.id) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<WatchHistoryItem>> = combine(authUserFlow, _postFirstPaintReady) { fbUser, ready ->
        if (ready) fbUser else null
    }.flatMapLatest { fbUser ->
        if (fbUser == null) flowOf(emptyList()) else firebase.observeHistory(fbUser.uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Listen ONLY to the currently opened anime's episodes; seed immediately from LRU cache while syncing
    val selectedAnimeEpisodes: StateFlow<Map<String, List<Episode>>> = _selectedAnimeId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) {
                flowOf(emptyMap())
            } else {
                val cached = synchronized(episodeCacheLock) { episodeCache[id] }
                firebase.observeEpisodesForAnime(id).map { live ->
                    if (live.isNotEmpty()) {
                        synchronized(episodeCacheLock) { episodeCache[id] = live }
                        live
                    } else {
                        cached ?: emptyMap()
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Admin-only streams & on-demand count
    val allUsers: StateFlow<List<UserProfile>> = currentUser
        .flatMapLatest { user ->
            if (user?.isAdmin == true) firebase.observeAllUsers() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _totalEpisodesCount = MutableStateFlow(0)
    val totalEpisodesCount: StateFlow<Int> = _totalEpisodesCount.asStateFlow()

    val reports: StateFlow<List<BrokenLinkReport>> = currentUser
        .flatMapLatest { user ->
            if (user?.isAdmin == true) firebase.observeReports() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Hydrate cached catalog + prewarm hero/top poster images while Splash animates smoothly
        viewModelScope.launch {
            val splashStartMs = SystemClock.elapsedRealtime()
            var hadCachedData = false
            runCatching {
                coroutineScope {
                    val animeDeferred = async(Dispatchers.Default) { prefs.cachedAnimeFlow.first() }
                    val catsDeferred = async(Dispatchers.Default) { prefs.cachedCategoriesFlow.first() }
                    val bansDeferred = async(Dispatchers.Default) { prefs.cachedBannersFlow.first() }
                    val cachedAnime = animeDeferred.await()
                    val cachedCats = catsDeferred.await()
                    val cachedBans = bansDeferred.await()
                    if (cachedAnime.isNotEmpty()) {
                        _animeList.value = cachedAnime
                        _isInitialCatalogLoading.value = false
                        hadCachedData = true
                    }
                    if (cachedCats.isNotEmpty()) _categories.value = cachedCats
                    if (cachedBans.isNotEmpty()) {
                        _banners.value = cachedBans
                        hadCachedData = true
                    }
                }
            }.onFailure { err ->
                _fatalErrorMessage.value = err.localizedMessage
            }
            prefs.setAutoDownload(false)

            // On fresh install or cleared cache, wait briefly for Firebase catalog so Splash can prewarm first screen images
            if (!hadCachedData) {
                withTimeoutOrNull(1000L) {
                    _animeList.first { it.isNotEmpty() }
                }
            }

            // Prewarm banners & top visible posters synchronously (bounded to 1200ms) before opening Home
            withTimeoutOrNull(1200L) {
                prewarmSplashImageBatch(_banners.value, _animeList.value)
            }

            // Ensure splash feels calm & intentional for at least 650ms total without delaying cached launches excessively
            val elapsed = SystemClock.elapsedRealtime() - splashStartMs
            if (elapsed < 650L) {
                delay(650L - elapsed)
            }
            _splashFinished.value = true
        }

        // Hard 1800ms safety cap so Splash never blocks Home even offline or on stalled networks
        viewModelScope.launch {
            delay(1800L)
            _splashFinished.value = true
        }

        // Defer secondary listeners (My List, Watch History) until after initial Home paint
        viewModelScope.launch {
            delay(450L)
            _postFirstPaintReady.value = true
        }

        viewModelScope.launch {
            firebase.observeBanners().collectLatest { list ->
                if (_banners.value != list) {
                    _banners.value = list
                    prefs.cacheCatalogSnapshot(banners = list)
                    prewarmBannerImages(list)
                }
            }
        }

        viewModelScope.launch {
            firebase.observeCategories().collectLatest { list ->
                if (_categories.value != list) {
                    _categories.value = list
                    prefs.cacheCatalogSnapshot(categories = list)
                }
            }
        }

        viewModelScope.launch {
            _animeFetchLimit.flatMapLatest { limit ->
                firebase.observeAnimeList(limit)
            }.collectLatest { list ->
                val changed = _animeList.value != list
                if (changed) {
                    _animeList.value = list
                }
                _isInitialCatalogLoading.value = false
                if (changed) {
                    prefs.cacheCatalogSnapshot(animeList = list, maxAnimeItems = 100)
                    prewarmPosterImages(list)
                }
            }
        }

        viewModelScope.launch {
            currentUser.collectLatest { user ->
                if (user != null && user.banned) {
                    firebase.signOut()
                    emitToast(strings.value.bannedMessage)
                }
            }
        }
    }

    fun reportFatalError(error: Throwable) {
        _fatalErrorMessage.value = error.localizedMessage ?: "Unexpected error"
    }

    fun clearFatalError() {
        _fatalErrorMessage.value = null
    }

    fun loadMoreAnimeIfAvailable() {
        val current = _animeFetchLimit.value
        if (_animeList.value.size >= current) {
            _animeFetchLimit.value = current + 60
        }
    }

    fun refreshAdminDashboardStats() {
        if (currentUser.value?.isAdmin != true) return
        viewModelScope.launch {
            _totalEpisodesCount.value = firebase.fetchTotalEpisodesCount()
        }
    }

    fun selectAnimeForDetail(animeId: String) {
        if (_selectedAnimeId.value != animeId) {
            _selectedAnimeId.value = animeId
        }
    }

    fun prefetchAnimeEpisodes(animeId: String) {
        if (animeId.isBlank()) return
        synchronized(episodeCacheLock) {
            if (episodeCache.containsKey(animeId) || !prefetchedIds.add(animeId)) return
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val map = firebase.observeEpisodesForAnime(animeId).first()
                if (map.isNotEmpty()) {
                    synchronized(episodeCacheLock) {
                        episodeCache[animeId] = map
                    }
                }
            }
        }
    }

    private fun collectTopPosterUrls(animeList: List<AnimeItem>, limit: Int): List<String> {
        if (animeList.isEmpty()) return emptyList()
        val seen = LinkedHashSet<String>(limit)
        for (item in animeList.sortedByDescending { it.rating }.take(10)) {
            val u = item.posterUrl.trim()
            if (u.isNotBlank()) seen.add(u)
            if (seen.size >= limit) return seen.toList()
        }
        for (item in animeList.sortedByDescending { it.createdAt }.take(12)) {
            val u = item.posterUrl.trim()
            if (u.isNotBlank()) seen.add(u)
            if (seen.size >= limit) return seen.toList()
        }
        for (item in animeList) {
            val u = item.posterUrl.trim()
            if (u.isNotBlank()) seen.add(u)
            if (seen.size >= limit) break
        }
        return seen.toList()
    }

    private suspend fun executePrewarmUrls(
        urls: List<String>,
        widthPx: Int,
        heightPx: Int,
        maxConcurrency: Int
    ) {
        if (urls.isEmpty()) return
        val app = getApplication<Application>()
        val loader = Coil.imageLoader(app)
        val gate = Semaphore(maxConcurrency)
        coroutineScope {
            urls.mapNotNull { rawUrl ->
                val url = rawUrl.trim()
                if (!ContentSanitizer.isValidHttpUrl(url)) return@mapNotNull null
                val cacheKey = "${widthPx}x${heightPx}_$url"
                val shouldLoad = synchronized(prewarmedImageKeys) {
                    if (prewarmedImageKeys.size >= 220) false
                    else prewarmedImageKeys.add(cacheKey)
                }
                if (!shouldLoad) return@mapNotNull null
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val req = ImageRequest.Builder(app)
                            .data(url)
                            .size(widthPx, heightPx)
                            .precision(Precision.INEXACT)
                            .allowRgb565(true)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .build()
                        runCatching { loader.execute(req) }
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun prewarmSplashImageBatch(
        banners: List<BannerItem>,
        animeList: List<AnimeItem>
    ) {
        val bannerUrls = banners.take(6).mapNotNull { it.imageUrl.trim().takeIf(String::isNotBlank) }
        val posterUrls = collectTopPosterUrls(animeList, limit = 18)
        coroutineScope {
            val bJob = async { executePrewarmUrls(bannerUrls, widthPx = 560, heightPx = 315, maxConcurrency = 4) }
            val pJob = async { executePrewarmUrls(posterUrls, widthPx = 220, heightPx = 330, maxConcurrency = 4) }
            bJob.await()
            pJob.await()
        }
    }

    private fun prewarmBannerImages(banners: List<BannerItem>) {
        if (banners.isEmpty()) return
        val urls = banners.take(8).mapNotNull { it.imageUrl.trim().takeIf(String::isNotBlank) }
        enqueueImagePrewarm(urls, widthPx = 560, heightPx = 315, initialDelayMs = 0L)
    }

    private fun prewarmPosterImages(animeList: List<AnimeItem>) {
        if (animeList.isEmpty()) return
        val topUrls = collectTopPosterUrls(animeList, limit = 40)
        enqueueImagePrewarm(topUrls.take(20), widthPx = 220, heightPx = 330, initialDelayMs = 0L)
        if (topUrls.size > 20) {
            enqueueImagePrewarm(topUrls.drop(20), widthPx = 220, heightPx = 330, initialDelayMs = 600L)
        }
    }

    private fun enqueueImagePrewarm(
        urls: List<String>,
        widthPx: Int,
        heightPx: Int,
        initialDelayMs: Long
    ) {
        if (urls.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            if (initialDelayMs > 0L) delay(initialDelayMs)
            executePrewarmUrls(urls, widthPx = widthPx, heightPx = heightPx, maxConcurrency = 4)
        }
    }

    fun refreshFeed() {
        viewModelScope.launch {
            _isRefreshing.value = true
            networkMonitor.refresh()
            delay(500L)
            _isRefreshing.value = false
        }
    }

    fun searchAnime(query: String): List<AnimeItem> = filterAndRankSearch(animeList.value, query)

    fun buildLiveSearchSuggestions(query: String): List<LiveSearchSuggestion> =
        SearchEngine.buildLiveSuggestions(searchIndex.value, query)

    fun searchCatalog(
        query: String,
        genreFilter: String? = null,
        sortOption: SearchSortOption = SearchSortOption.RELEVANCE
    ): SearchQueryResults = SearchEngine.searchResults(
        index = searchIndex.value,
        rawQuery = query,
        genreFilter = genreFilter,
        sortOption = sortOption
    )

    fun computeRelatedAnime(current: AnimeItem, limit: Int = 10): List<AnimeItem> =
        rankRelatedAnime(current, animeList.value, limit)

    fun recordRecentSearch(query: String) {
        val clean = ContentSanitizer.sanitizeText(query)
        if (clean.isBlank()) return
        viewModelScope.launch {
            prefs.addRecentSearch(clean)
        }
        firebase.incrementSearchStat(clean)
    }

    fun recordAnimeOpenedFromSearch(anime: AnimeItem, typedQuery: String = "") {
        val statTerm = ContentSanitizer.sanitizeText(typedQuery).ifBlank { anime.title }
        viewModelScope.launch {
            prefs.addRecentSearch(statTerm)
        }
        firebase.incrementSearchStat(statTerm)
        firebase.incrementAnimeSearchCount(anime.id)
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            prefs.clearRecentSearches()
        }
    }

    fun saveNotificationPromptDecision(decision: String, dismissedAtMs: Long = 0L) {
        viewModelScope.launch {
            prefs.setNotificationPromptDecision(decision, dismissedAtMs)
        }
    }

    fun probeNetworkReachability(targetUrl: String = "") {
        viewModelScope.launch {
            networkMonitor.probeReachability(targetUrl)
        }
    }

    // --- AUTH ---

    fun signIn(email: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            _authLoading.value = true
            val res = firebase.signIn(email, password)
            _authLoading.value = false
            res.onSuccess { onSuccess() }
                .onFailure { err -> onError(mapFirebaseAuthError(err)) }
        }
    }

    fun signUp(
        name: String,
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val now = System.currentTimeMillis()
        signUpAttemptTimestamps.removeAll { now - it > 60_000L }
        if (signUpAttemptTimestamps.size >= 3) {
            onError(strings.value.rateLimitSignUp)
            return
        }
        signUpAttemptTimestamps.add(now)

        viewModelScope.launch {
            _authLoading.value = true
            val res = firebase.signUp(name, email, password)
            _authLoading.value = false
            res.onSuccess { onSuccess() }
                .onFailure { err -> onError(mapFirebaseAuthError(err)) }
        }
    }

    fun sendPasswordReset(email: String, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _authLoading.value = true
            val res = firebase.sendPasswordReset(email)
            _authLoading.value = false
            res.onSuccess { onDone(true, strings.value.resetEmailSent) }
                .onFailure { err -> onDone(false, mapFirebaseAuthError(err)) }
        }
    }

    fun signOut() {
        firebase.signOut()
    }

    private fun mapFirebaseAuthError(err: Throwable): String {
        val isBn = settings.value.language == "bn"
        return when (err) {
            is BannedUserException -> strings.value.bannedMessage
            is FirebaseAuthInvalidUserException ->
                if (isBn) "এই ইমেইলে কোনো অ্যাকাউন্ট খুঁজে পাওয়া যায়নি।" else "No account found with this email."
            is FirebaseAuthInvalidCredentialsException ->
                if (isBn) "ইমেইল বা পাসওয়ার্ড সঠিক নয়।" else "Incorrect email or password."
            is FirebaseAuthUserCollisionException ->
                if (isBn) "এই ইমেইল দিয়ে আগেই অ্যাকাউন্ট খোলা হয়েছে।" else "An account with this email already exists."
            is FirebaseAuthWeakPasswordException ->
                if (isBn) "পাসওয়ার্ডটি কমপক্ষে ৬ অক্ষরের হতে হবে।" else "Password must be at least 6 characters."
            is FirebaseNetworkException ->
                if (isBn) "নেটওয়ার্ক সংযোগ নেই। আবার চেষ্টা করুন।" else "Network error. Check your internet connection."
            else -> err.localizedMessage ?: if (isBn) "সমস্যা হয়েছে, আবার চেষ্টা করুন।" else "Something went wrong. Please try again."
        }
    }

    // --- USER ACTIONS ---

    fun toggleMyList(animeId: String, onRequireLogin: () -> Unit) {
        val uid = currentUser.value?.uid ?: firebase.currentUser()?.uid
        if (uid == null) {
            onRequireLogin()
            return
        }
        val currentlyInList = myListIds.value.contains(animeId)
        viewModelScope.launch {
            firebase.setMyList(uid, animeId, !currentlyInList)
        }
    }

    fun saveWatchProgress(
        anime: AnimeItem,
        episode: Episode,
        progressSec: Long,
        durationSec: Long
    ) {
        val uid = currentUser.value?.uid ?: firebase.currentUser()?.uid ?: return
        viewModelScope.launch {
            firebase.saveWatchProgress(
                uid,
                WatchHistoryItem(
                    episodeId = episode.id,
                    animeId = anime.id,
                    seasonId = episode.seasonId,
                    episodeTitle = episode.title,
                    animeTitle = anime.title,
                    posterUrl = anime.posterUrl,
                    progressSec = progressSec,
                    durationSec = durationSec
                )
            )
        }
    }

    fun removeWatchHistoryEpisode(episodeId: String) {
        val uid = currentUser.value?.uid ?: firebase.currentUser()?.uid ?: return
        viewModelScope.launch {
            firebase.removeWatchHistoryItem(uid, episodeId)
        }
    }

    fun clearAllWatchHistory() {
        val uid = currentUser.value?.uid ?: firebase.currentUser()?.uid ?: return
        viewModelScope.launch {
            firebase.clearWatchHistory(uid)
                .onSuccess { emitToast(strings.value.historyCleared) }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun maybeAutoDownloadNextEpisode(
        anime: AnimeItem,
        seasonName: String,
        nextEpisode: Episode?
    ) {
        // Disabled: episodes must never download automatically in the background unless user taps Download.
    }

    fun startEpisodeDownload(
        anime: AnimeItem,
        seasonName: String,
        episode: Episode,
        source: VideoSource
    ) {
        if (source.url.lowercase().contains(".m3u8")) {
            emitToast(strings.value.offlineHlsUnavailable)
            return
        }
        if (ContentSanitizer.detectSourceType(source.url, source.type) == "embed") {
            _browserFallbackEvents.tryEmit(source.url)
            emitToast(strings.value.corsDownloadHint)
            return
        }
        downloadManager.startDownload(
            anime = anime,
            seasonName = seasonName,
            episode = episode,
            source = source,
            onRequireBrowserFallback = { url ->
                _browserFallbackEvents.tryEmit(url)
                emitToast(strings.value.corsDownloadHint)
            }
        )
    }

    fun inspectDownloadedFile(dl: DownloadedEpisode?) = downloadManager.inspectOfflineFile(dl)

    fun removeDamagedDownload(dl: DownloadedEpisode) {
        viewModelScope.launch {
            downloadManager.deleteDownloadedById(dl.episodeId, dl.filePath)
            emitToast(strings.value.downloadDamaged)
        }
    }

    fun deleteDownloadedEpisode(episode: DownloadedEpisode) {
        viewModelScope.launch {
            downloadManager.deleteDownloaded(episode)
        }
    }

    fun submitBrokenLinkReport(
        anime: AnimeItem,
        episode: Episode,
        sourceUrl: String,
        reason: String
    ) {
        val reporter = currentUser.value?.email ?: "guest"
        viewModelScope.launch {
            val res = firebase.submitBrokenLinkReport(
                BrokenLinkReport(
                    animeId = anime.id,
                    animeTitle = anime.title,
                    seasonId = episode.seasonId,
                    episodeId = episode.id,
                    episodeTitle = episode.title,
                    sourceUrl = sourceUrl,
                    reason = reason.ifBlank { "Broken or unavailable stream" },
                    reportedBy = reporter
                )
            )
            if (res.isSuccess) {
                emitToast(strings.value.reportSubmitted)
            }
        }
    }

    // --- SETTINGS ---

    fun setLanguage(lang: String) {
        viewModelScope.launch { prefs.setLanguage(lang) }
    }

    fun setAutoDownload(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoDownload(enabled) }
    }

    fun setWifiOnlyDownload(wifiOnly: Boolean) {
        viewModelScope.launch { prefs.setWifiOnly(wifiOnly) }
    }

    fun setMaxStorageMb(mb: Int) {
        viewModelScope.launch { prefs.setMaxStorageMb(mb) }
    }

    fun clearAppCache() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            synchronized(episodeCacheLock) {
                episodeCache.clear()
                prefetchedIds.clear()
            }
            runCatching {
                val imageLoader = Coil.imageLoader(app)
                imageLoader.memoryCache?.clear()
                imageLoader.diskCache?.clear()
                app.cacheDir?.deleteRecursively()
                app.externalCacheDir?.deleteRecursively()
                File(app.cacheDir, "image_cache").mkdirs()
            }
            emitToast(strings.value.cacheCleared)
        }
    }

    // --- ADMIN OPERATIONS (Guarded) ---

    private fun requireAdmin(): Boolean {
        if (currentUser.value?.isAdmin != true) {
            emitToast("Admin access required.")
            return false
        }
        return true
    }

    fun adminSaveBanner(banner: BannerItem) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.saveBanner(banner)
                .onSuccess { emitToast("Banner saved") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to save banner") }
        }
    }

    fun adminDeleteBanner(id: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.deleteBanner(id).onSuccess { emitToast("Banner deleted") }
        }
    }

    fun adminReorderBanners(banners: List<BannerItem>) {
        if (!requireAdmin()) return
        viewModelScope.launch { firebase.reorderBanners(banners) }
    }

    fun adminSaveCategory(category: Category) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.saveCategory(category)
                .onSuccess { emitToast("Category saved") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed") }
        }
    }

    fun adminDeleteCategory(id: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.deleteCategory(id).onSuccess { emitToast("Category deleted") }
        }
    }

    fun adminReorderCategories(categories: List<Category>) {
        if (!requireAdmin()) return
        viewModelScope.launch { firebase.reorderCategories(categories) }
    }

    fun adminSaveAnime(anime: AnimeItem) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.saveAnime(anime)
                .onSuccess { emitToast("Anime saved") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to save anime") }
        }
    }

    fun adminDeleteAnime(animeId: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.deleteAnime(animeId).onSuccess { emitToast("Anime deleted") }
        }
    }

    fun adminSaveSeason(animeId: String, season: Season) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.saveSeason(animeId, season).onSuccess { emitToast("Season saved") }
        }
    }

    fun adminDeleteSeason(animeId: String, seasonId: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.deleteSeason(animeId, seasonId).onSuccess { emitToast("Season deleted") }
        }
    }

    fun adminSaveEpisode(episode: Episode) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.saveEpisode(episode)
                .onSuccess {
                    emitToast("Episode saved")
                    refreshAdminDashboardStats()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to save episode") }
        }
    }

    fun adminBulkAddEpisodes(
        animeId: String,
        seasonId: String,
        rawText: String,
        startingOrder: Int
    ) {
        if (!requireAdmin()) return
        val entries = rawText.lines().mapNotNull { line ->
            val trimmed = line.trim()
            if (!trimmed.contains("|")) return@mapNotNull null
            val parts = trimmed.split("|", limit = 2)
            val title = parts[0].trim()
            val url = parts[1].trim()
            if (title.isBlank() || !ContentSanitizer.isValidHttpUrl(url)) null else (title to url)
        }
        if (entries.isEmpty()) {
            emitToast("No valid lines found. Format: Title | https://...")
            return
        }
        viewModelScope.launch {
            firebase.bulkAddEpisodes(animeId, seasonId, entries, startingOrder)
                .onSuccess { count ->
                    emitToast("Added $count episodes")
                    refreshAdminDashboardStats()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Bulk add failed") }
        }
    }

    fun adminDeleteEpisode(animeId: String, seasonId: String, episodeId: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.deleteEpisode(animeId, seasonId, episodeId)
                .onSuccess {
                    emitToast("Episode deleted")
                    refreshAdminDashboardStats()
                }
        }
    }

    fun adminReorderEpisodes(animeId: String, seasonId: String, episodes: List<Episode>) {
        if (!requireAdmin()) return
        viewModelScope.launch { firebase.reorderEpisodes(animeId, seasonId, episodes) }
    }

    fun adminToggleUserRole(target: UserProfile) {
        if (!requireAdmin()) return
        val me = currentUser.value ?: return
        if (target.uid == me.uid) {
            emitToast("You cannot demote yourself.")
            return
        }
        val adminCount = allUsers.value.count { it.isAdmin }
        if (target.isAdmin && adminCount <= 1) {
            emitToast("Cannot demote the last remaining admin.")
            return
        }
        val newRole = if (target.isAdmin) "user" else "admin"
        viewModelScope.launch {
            firebase.updateUserRole(target.uid, newRole)
                .onSuccess { emitToast("${target.name} is now $newRole") }
        }
    }

    fun adminToggleBanUser(target: UserProfile) {
        if (!requireAdmin()) return
        val me = currentUser.value ?: return
        if (target.uid == me.uid) {
            emitToast("You cannot ban yourself.")
            return
        }
        viewModelScope.launch {
            firebase.updateUserBan(target.uid, !target.banned)
                .onSuccess { emitToast(if (!target.banned) "User banned" else "User unbanned") }
        }
    }

    fun adminDeleteReport(reportId: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            firebase.deleteReport(reportId).onSuccess { emitToast("Report dismissed") }
        }
    }

    fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        networkMonitor.unregister()
    }
}

internal fun filterAndRankSearch(allAnime: List<AnimeItem>, query: String): List<AnimeItem> {
    val clean = query.trim().lowercase()
    if (clean.isBlank()) return emptyList()
    val prefixMatches = allAnime.filter { anime ->
        anime.title.lowercase().startsWith(clean) ||
            anime.genres.any { ContentSanitizer.normalizeGenreKey(it).startsWith(clean) }
    }
    val prefixSet = prefixMatches.map { it.id }.toSet()
    val containsMatches = allAnime.filter { anime ->
        !prefixSet.contains(anime.id) &&
            (anime.title.lowercase().contains(clean) ||
                anime.genres.any { ContentSanitizer.normalizeGenreKey(it).contains(clean) })
    }
    return prefixMatches + containsMatches
}

internal fun rankRelatedAnime(
    current: AnimeItem,
    allAnime: List<AnimeItem>,
    limit: Int = 10
): List<AnimeItem> {
    val myGenres = current.genres.map { ContentSanitizer.normalizeGenreKey(it) }.toSet()
    val myCats = current.categoryIds.toSet()
    val candidates = allAnime.filter { it.id != current.id }
    if (candidates.isEmpty()) return emptyList()

    val scored = candidates.map { other ->
        val otherGenres = other.genres.map { ContentSanitizer.normalizeGenreKey(it) }.toSet()
        val sharedGenres = myGenres.intersect(otherGenres).size
        val sharedCats = myCats.intersect(other.categoryIds.toSet()).size
        val score = (sharedGenres * 10) + sharedCats
        other to score
    }

    val matched = scored.filter { it.second > 0 }
    return if (matched.isNotEmpty()) {
        matched
            .groupBy { it.second }
            .toSortedMap(compareByDescending { it })
            .values
            .flatMap { group -> group.map { it.first }.shuffled() }
            .take(limit)
    } else {
        candidates.sortedByDescending { it.rating }.take(limit)
    }
}

