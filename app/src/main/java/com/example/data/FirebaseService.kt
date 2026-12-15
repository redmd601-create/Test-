package com.example.data

import android.content.Context
import com.example.config.AppConfig
import com.example.model.AnimeItem
import com.example.model.AnimeSearchStat
import com.example.model.BannerItem
import com.example.model.BrokenLinkReport
import com.example.model.Category
import com.example.model.ContentSanitizer
import com.example.model.Episode
import com.example.model.SearchStat
import com.example.model.Season
import com.example.model.UserProfile
import com.example.model.VideoSource
import com.example.model.WatchHistoryItem
import com.example.util.SearchEngine
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class FirebaseService(context: Context) {

    private val firebaseApp: FirebaseApp = run {
        val existing = FirebaseApp.getApps(context).firstOrNull { it.name == APP_INSTANCE_NAME }
        existing ?: FirebaseApp.initializeApp(
            context.applicationContext,
            FirebaseOptions.Builder()
                .setApiKey(AppConfig.FIREBASE_API_KEY)
                .setApplicationId(AppConfig.FIREBASE_APP_ID)
                .setDatabaseUrl(AppConfig.FIREBASE_DATABASE_URL)
                .setProjectId(AppConfig.FIREBASE_PROJECT_ID)
                .setStorageBucket(AppConfig.FIREBASE_STORAGE_BUCKET)
                .setGcmSenderId(AppConfig.FIREBASE_MESSAGING_SENDER_ID)
                .build(),
            APP_INSTANCE_NAME
        )
    }

    val auth: FirebaseAuth = FirebaseAuth.getInstance(firebaseApp)

    val db: FirebaseDatabase = FirebaseDatabase.getInstance(firebaseApp, AppConfig.FIREBASE_DATABASE_URL).apply {
        runCatching { setPersistenceEnabled(true) }
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        val ref = db.getReference("users/$uid")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.toUserProfile(uid))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeBanners(): Flow<List<BannerItem>> = callbackFlow<DataSnapshot?> {
        val ref = db.getReference("banners")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }.map { snapshot ->
        if (snapshot == null) emptyList()
        else snapshot.children.mapNotNull { child ->
            val id = child.key ?: return@mapNotNull null
            BannerItem(
                id = id,
                imageUrl = child.child("imageUrl").getValue(String::class.java).orEmpty(),
                title = child.child("title").getValue(String::class.java).orEmpty(),
                order = child.child("order").getValue(Int::class.java) ?: 0,
                actionType = child.child("actionType").getValue(String::class.java) ?: "anime",
                animeId = child.child("animeId").getValue(String::class.java).orEmpty(),
                linkUrl = child.child("linkUrl").getValue(String::class.java).orEmpty(),
                buttonText = child.child("buttonText").getValue(String::class.java).orEmpty()
            )
        }.sortedBy { it.order }
    }.flowOn(Dispatchers.Default)

    fun observeCategories(): Flow<List<Category>> = callbackFlow<DataSnapshot?> {
        val ref = db.getReference("categories")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }.map { snapshot ->
        if (snapshot == null) emptyList()
        else snapshot.children.mapNotNull { child ->
            val id = child.key ?: return@mapNotNull null
            Category(
                id = id,
                name = child.child("name").getValue(String::class.java).orEmpty(),
                order = child.child("order").getValue(Int::class.java) ?: 0
            )
        }.sortedBy { it.order }
    }.flowOn(Dispatchers.Default)

    fun observeAnimeList(limit: Int = 120): Flow<List<AnimeItem>> = callbackFlow<DataSnapshot?> {
        val query = db.getReference("anime").orderByChild("createdAt").limitToLast(limit)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }.map { snapshot ->
        if (snapshot == null) emptyList()
        else snapshot.children.mapNotNull { child ->
            child.toAnimeItem()
        }.sortedByDescending { it.createdAt }
    }.flowOn(Dispatchers.Default)

    fun observeEpisodesForAnime(animeId: String): Flow<Map<String, List<Episode>>> = callbackFlow<DataSnapshot?> {
        val ref = db.getReference("episodes/$animeId")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }.map { snapshot ->
        if (snapshot == null) {
            emptyMap()
        } else {
            val result = mutableMapOf<String, List<Episode>>()
            for (seasonSnap in snapshot.children) {
                val seasonId = seasonSnap.key ?: continue
                val eps = seasonSnap.children.mapNotNull { epSnap ->
                    epSnap.toEpisode(animeId, seasonId)
                }.sortedWith(compareBy<Episode> { it.order }.thenBy { it.createdAt })
                result[seasonId] = eps
            }
            result
        }
    }.flowOn(Dispatchers.Default)

    suspend fun fetchTotalEpisodesCount(): Int = suspendCancellableCoroutine { cont ->
        db.getReference("episodes").get()
            .addOnSuccessListener { snapshot ->
                var count = 0
                for (animeSnap in snapshot.children) {
                    for (seasonSnap in animeSnap.children) {
                        count += seasonSnap.childrenCount.toInt()
                    }
                }
                if (cont.isActive) cont.resume(count)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(0)
            }
    }

    fun observeMyList(uid: String): Flow<Set<String>> = callbackFlow {
        val ref = db.getReference("userData/$uid/mylist")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val ids = snapshot.children.mapNotNull { child ->
                    val enabled = child.getValue(Boolean::class.java) ?: false
                    if (enabled) child.key else null
                }.toSet()
                trySend(ids)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptySet())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeHistory(uid: String): Flow<List<WatchHistoryItem>> = callbackFlow<DataSnapshot?> {
        val ref = db.getReference("userData/$uid/history")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }.map { snapshot ->
        if (snapshot == null) emptyList()
        else snapshot.children.mapNotNull { child ->
            val epId = child.key ?: return@mapNotNull null
            WatchHistoryItem(
                episodeId = epId,
                animeId = child.child("animeId").getValue(String::class.java).orEmpty(),
                seasonId = child.child("seasonId").getValue(String::class.java).orEmpty(),
                episodeTitle = child.child("episodeTitle").getValue(String::class.java).orEmpty(),
                animeTitle = child.child("animeTitle").getValue(String::class.java).orEmpty(),
                posterUrl = child.child("posterUrl").getValue(String::class.java).orEmpty(),
                progressSec = child.child("progressSec").getValue(Long::class.java) ?: 0L,
                durationSec = child.child("durationSec").getValue(Long::class.java) ?: 0L,
                updatedAt = child.child("updatedAt").getValue(Long::class.java) ?: 0L
            )
        }.sortedByDescending { it.updatedAt }
    }.flowOn(Dispatchers.Default)

    fun observeAllUsers(): Flow<List<UserProfile>> = callbackFlow<DataSnapshot?> {
        val ref = db.getReference("users")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }.map { snapshot ->
        if (snapshot == null) emptyList()
        else snapshot.children.mapNotNull { child ->
            val uid = child.key ?: return@mapNotNull null
            child.toUserProfile(uid)
        }.sortedByDescending { it.createdAt }
    }.flowOn(Dispatchers.Default)

    fun observeReports(): Flow<List<BrokenLinkReport>> = callbackFlow<DataSnapshot?> {
        val ref = db.getReference("reports")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }.map { snapshot ->
        if (snapshot == null) emptyList()
        else snapshot.children.mapNotNull { child ->
            val id = child.key ?: return@mapNotNull null
            BrokenLinkReport(
                id = id,
                animeId = child.child("animeId").getValue(String::class.java).orEmpty(),
                animeTitle = child.child("animeTitle").getValue(String::class.java).orEmpty(),
                seasonId = child.child("seasonId").getValue(String::class.java).orEmpty(),
                episodeId = child.child("episodeId").getValue(String::class.java).orEmpty(),
                episodeTitle = child.child("episodeTitle").getValue(String::class.java).orEmpty(),
                sourceUrl = child.child("sourceUrl").getValue(String::class.java).orEmpty(),
                reason = child.child("reason").getValue(String::class.java).orEmpty(),
                reportedBy = child.child("reportedBy").getValue(String::class.java).orEmpty(),
                createdAt = child.child("createdAt").getValue(Long::class.java) ?: 0L
            )
        }.sortedByDescending { it.createdAt }
    }.flowOn(Dispatchers.Default)

    suspend fun signIn(email: String, password: String): Result<UserProfile> =
        suspendCancellableCoroutine { cont ->
            auth.signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener { result ->
                    val uid = result.user?.uid.orEmpty()
                    db.getReference("users/$uid").get()
                        .addOnSuccessListener { snap ->
                            val profile = snap.toUserProfile(uid) ?: UserProfile(
                                uid = uid,
                                name = email.substringBefore("@"),
                                email = email.trim(),
                                role = "user",
                                createdAt = System.currentTimeMillis()
                            )
                            if (profile.banned) {
                                auth.signOut()
                                if (cont.isActive) {
                                    cont.resume(Result.failure(BannedUserException()))
                                }
                            } else {
                                if (cont.isActive) cont.resume(Result.success(profile))
                            }
                        }
                        .addOnFailureListener { e ->
                            if (cont.isActive) cont.resume(Result.failure(e))
                        }
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resume(Result.failure(e))
                }
        }

    suspend fun signUp(name: String, email: String, password: String): Result<UserProfile> {
        val cleanName = ContentSanitizer.sanitizeText(name)
        val cleanEmail = email.trim()
        val user = suspendCancellableCoroutine<Result<FirebaseUser>> { cont ->
            auth.createUserWithEmailAndPassword(cleanEmail, password)
                .addOnSuccessListener { res ->
                    val created = res.user
                    if (created != null) {
                        if (cont.isActive) cont.resume(Result.success(created))
                    } else {
                        if (cont.isActive) cont.resume(Result.failure(IllegalStateException("User creation failed")))
                    }
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resume(Result.failure(e))
                }
        }.getOrElse { return Result.failure(it) }

        val becameFirstAdmin = claimFirstAdminIfAvailable()
        val role = if (becameFirstAdmin) "admin" else "user"
        val now = System.currentTimeMillis()
        val profile = UserProfile(
            uid = user.uid,
            name = cleanName,
            email = cleanEmail,
            role = role,
            createdAt = now,
            banned = false
        )
        val payload = mapOf(
            "name" to profile.name,
            "email" to profile.email,
            "role" to profile.role,
            "createdAt" to profile.createdAt,
            "banned" to false
        )
        return setNode("users/${user.uid}", payload).map { profile }
    }

    private suspend fun claimFirstAdminIfAvailable(): Boolean = suspendCancellableCoroutine { cont ->
        var claimedByMe = false
        db.getReference("meta/adminCreated").runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val alreadyCreated = currentData.getValue(Boolean::class.java) == true
                if (!alreadyCreated) {
                    currentData.value = true
                    claimedByMe = true
                } else {
                    claimedByMe = false
                }
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (cont.isActive) {
                    cont.resume(error == null && committed && claimedByMe)
                }
            }
        })
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            auth.sendPasswordResetEmail(email.trim())
                .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
                .addOnFailureListener { e -> if (cont.isActive) cont.resume(Result.failure(e)) }
        }

    fun signOut() {
        auth.signOut()
    }

    suspend fun setMyList(uid: String, animeId: String, add: Boolean): Result<Unit> {
        val path = "userData/$uid/mylist/$animeId"
        return if (add) setNode(path, true) else removeNode(path)
    }

    suspend fun saveWatchProgress(uid: String, item: WatchHistoryItem): Result<Unit> {
        val payload = mapOf(
            "animeId" to item.animeId,
            "seasonId" to item.seasonId,
            "episodeTitle" to ContentSanitizer.sanitizeText(item.episodeTitle),
            "animeTitle" to ContentSanitizer.sanitizeText(item.animeTitle),
            "posterUrl" to item.posterUrl,
            "progressSec" to item.progressSec,
            "durationSec" to item.durationSec,
            "updatedAt" to System.currentTimeMillis()
        )
        return setNode("userData/$uid/history/${item.episodeId}", payload)
    }

    suspend fun removeWatchHistoryItem(uid: String, episodeId: String): Result<Unit> {
        if (uid.isBlank() || episodeId.isBlank()) return Result.success(Unit)
        return removeNode("userData/$uid/history/$episodeId")
    }

    suspend fun clearWatchHistory(uid: String): Result<Unit> {
        if (uid.isBlank()) return Result.success(Unit)
        return removeNode("userData/$uid/history")
    }

    suspend fun submitBrokenLinkReport(report: BrokenLinkReport): Result<Unit> {
        val ref = db.getReference("reports").push()
        val payload = mapOf(
            "animeId" to report.animeId,
            "animeTitle" to ContentSanitizer.sanitizeText(report.animeTitle),
            "seasonId" to report.seasonId,
            "episodeId" to report.episodeId,
            "episodeTitle" to ContentSanitizer.sanitizeText(report.episodeTitle),
            "sourceUrl" to report.sourceUrl.trim(),
            "reason" to ContentSanitizer.sanitizeText(report.reason),
            "reportedBy" to ContentSanitizer.sanitizeText(report.reportedBy),
            "createdAt" to System.currentTimeMillis()
        )
        return setNode("reports/${ref.key}", payload)
    }

    // --- SEARCH STATS (Public read + atomic increment) ---

    fun observeTrendingSearchStats(limit: Int = 10): Flow<List<SearchStat>> = callbackFlow<DataSnapshot?> {
        val query = db.getReference("searchStats").orderByChild("count").limitToLast(limit)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyListSnapshot())
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }.map { snapshot ->
        if (snapshot == null) emptyList()
        else snapshot.children.mapNotNull { child ->
            val key = child.key ?: return@mapNotNull null
            val cnt = (child.child("count").value as? Number)?.toLong() ?: 0L
            val lastAt = (child.child("lastSearchedAt").value as? Number)?.toLong() ?: 0L
            val term = child.child("term").getValue(String::class.java).orEmpty()
                .ifBlank { key.replace('_', ' ') }
            SearchStat(
                termKey = key,
                displayTerm = term,
                count = cnt,
                lastSearchedAt = lastAt
            )
        }.sortedWith(compareByDescending<SearchStat> { it.count }.thenByDescending { it.lastSearchedAt })
    }.flowOn(Dispatchers.Default)

    fun observeMostSearchedAnimeStats(limit: Int = 10): Flow<List<AnimeSearchStat>> = callbackFlow<DataSnapshot?> {
        val query = db.getReference("animeStats").orderByChild("searchCount").limitToLast(limit)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyListSnapshot())
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }.map { snapshot ->
        if (snapshot == null) emptyList()
        else snapshot.children.mapNotNull { child ->
            val animeId = child.key ?: return@mapNotNull null
            val cnt = (child.child("searchCount").value as? Number)?.toLong() ?: 0L
            val lastAt = (child.child("lastSearchedAt").value as? Number)?.toLong() ?: 0L
            AnimeSearchStat(
                animeId = animeId,
                searchCount = cnt,
                lastSearchedAt = lastAt
            )
        }.sortedWith(compareByDescending<AnimeSearchStat> { it.searchCount }.thenByDescending { it.lastSearchedAt })
    }.flowOn(Dispatchers.Default)

    private fun emptyListSnapshot(): DataSnapshot? = null

    fun incrementSearchStat(rawQuery: String) {
        val display = ContentSanitizer.sanitizeText(rawQuery)
        val key = SearchEngine.normalizeStatKey(display)
        if (key.isBlank()) return
        val now = System.currentTimeMillis()
        runCatching {
            db.getReference("searchStats/$key").runTransaction(object : Transaction.Handler {
                override fun doTransaction(currentData: MutableData): Transaction.Result {
                    val existingCount = (currentData.child("count").value as? Number)?.toLong() ?: 0L
                    val existingTerm = currentData.child("term").value as? String
                    currentData.child("count").value = existingCount + 1L
                    currentData.child("lastSearchedAt").value = now
                    if (existingTerm.isNullOrBlank()) {
                        currentData.child("term").value = display
                    }
                    return Transaction.success(currentData)
                }

                override fun onComplete(
                    error: DatabaseError?,
                    committed: Boolean,
                    currentData: DataSnapshot?
                ) = Unit
            })
        }
    }

    fun incrementAnimeSearchCount(animeId: String) {
        if (animeId.isBlank()) return
        val now = System.currentTimeMillis()
        runCatching {
            db.getReference("animeStats/$animeId").runTransaction(object : Transaction.Handler {
                override fun doTransaction(currentData: MutableData): Transaction.Result {
                    val existingCount = (currentData.child("searchCount").value as? Number)?.toLong() ?: 0L
                    currentData.child("searchCount").value = existingCount + 1L
                    currentData.child("lastSearchedAt").value = now
                    return Transaction.success(currentData)
                }

                override fun onComplete(
                    error: DatabaseError?,
                    committed: Boolean,
                    currentData: DataSnapshot?
                ) = Unit
            })
        }
    }

    // --- ADMIN CRUD ---

    suspend fun saveBanner(banner: BannerItem): Result<Unit> {
        val ref = if (banner.id.isBlank()) db.getReference("banners").push() else db.getReference("banners/${banner.id}")
        val payload = mapOf(
            "imageUrl" to banner.imageUrl.trim(),
            "title" to ContentSanitizer.sanitizeText(banner.title),
            "order" to banner.order,
            "actionType" to banner.actionType,
            "animeId" to banner.animeId,
            "linkUrl" to banner.linkUrl.trim(),
            "buttonText" to ContentSanitizer.sanitizeText(banner.buttonText)
        )
        return setNode("banners/${ref.key}", payload)
    }

    suspend fun deleteBanner(id: String): Result<Unit> = removeNode("banners/$id")

    suspend fun reorderBanners(banners: List<BannerItem>): Result<Unit> {
        val updates = mutableMapOf<String, Any?>()
        banners.forEachIndexed { idx, item ->
            updates["banners/${item.id}/order"] = idx
        }
        return updateChildren(updates)
    }

    suspend fun saveCategory(category: Category): Result<Unit> {
        val ref = if (category.id.isBlank()) db.getReference("categories").push() else db.getReference("categories/${category.id}")
        val payload = mapOf(
            "name" to ContentSanitizer.sanitizeText(category.name),
            "order" to category.order
        )
        return setNode("categories/${ref.key}", payload)
    }

    suspend fun deleteCategory(id: String): Result<Unit> = removeNode("categories/$id")

    suspend fun reorderCategories(categories: List<Category>): Result<Unit> {
        val updates = mutableMapOf<String, Any?>()
        categories.forEachIndexed { idx, item ->
            updates["categories/${item.id}/order"] = idx
        }
        return updateChildren(updates)
    }

    suspend fun saveAnime(anime: AnimeItem): Result<String> {
        val isNew = anime.id.isBlank()
        val ref = if (isNew) db.getReference("anime").push() else db.getReference("anime/${anime.id}")
        val id = ref.key ?: return Result.failure(IllegalStateException("Missing key"))
        val now = System.currentTimeMillis()
        val seasonsMap = mutableMapOf<String, Any>()
        if (isNew && anime.seasons.isEmpty()) {
            val defaultSeasonKey = db.getReference("anime/$id/seasons").push().key ?: "s1"
            seasonsMap[defaultSeasonKey] = mapOf("name" to "Season 1", "order" to 1)
        } else {
            anime.seasons.forEach { s ->
                val sId = s.id.ifBlank { db.getReference("anime/$id/seasons").push().key ?: "s_${s.order}" }
                seasonsMap[sId] = mapOf("name" to ContentSanitizer.sanitizeText(s.name), "order" to s.order)
            }
        }
        val payload = mutableMapOf<String, Any>(
            "title" to ContentSanitizer.sanitizeText(anime.title),
            "posterUrl" to anime.posterUrl.trim(),
            "description" to ContentSanitizer.sanitizeText(anime.description),
            "rating" to anime.rating.coerceIn(0.0, 10.0),
            "year" to anime.year,
            "status" to ContentSanitizer.sanitizeText(anime.status),
            "genres" to ContentSanitizer.sanitizeGenresList(anime.genres),
            "categoryIds" to anime.categoryIds,
            "type" to anime.type,
            "badgeTag" to ContentSanitizer.sanitizeBadgeTag(anime.badgeTag),
            "createdAt" to (if (anime.createdAt > 0L) anime.createdAt else now),
            "updatedAt" to now,
            "seasons" to seasonsMap
        )
        return setNode("anime/$id", payload).map { id }
    }

    suspend fun deleteAnime(animeId: String): Result<Unit> {
        val updates = mapOf<String, Any?>(
            "anime/$animeId" to null,
            "episodes/$animeId" to null
        )
        return updateChildren(updates)
    }

    suspend fun saveSeason(animeId: String, season: Season): Result<Unit> {
        val ref = if (season.id.isBlank()) {
            db.getReference("anime/$animeId/seasons").push()
        } else {
            db.getReference("anime/$animeId/seasons/${season.id}")
        }
        val payload = mapOf(
            "name" to ContentSanitizer.sanitizeText(season.name),
            "order" to season.order
        )
        return setNode("anime/$animeId/seasons/${ref.key}", payload)
    }

    suspend fun deleteSeason(animeId: String, seasonId: String): Result<Unit> {
        val updates = mapOf<String, Any?>(
            "anime/$animeId/seasons/$seasonId" to null,
            "episodes/$animeId/$seasonId" to null
        )
        return updateChildren(updates)
    }

    suspend fun saveEpisode(episode: Episode): Result<Unit> {
        val isNew = episode.id.isBlank()
        val ref = if (isNew) {
            db.getReference("episodes/${episode.animeId}/${episode.seasonId}").push()
        } else {
            db.getReference("episodes/${episode.animeId}/${episode.seasonId}/${episode.id}")
        }
        val epId = ref.key ?: return Result.failure(IllegalStateException("Missing episode key"))
        val now = System.currentTimeMillis()
        val sourcesList = episode.sources.map { src ->
            val cleanParts = if (src.parts.isNotEmpty()) {
                src.parts.map { it.trim() }.filter { it.isNotBlank() }
            } else if (src.url.contains("\n")) {
                src.url.lines().map { it.trim() }.filter { it.isNotBlank() }
            } else if (src.url.isNotBlank()) {
                listOf(src.url.trim())
            } else {
                emptyList()
            }
            val mainUrl = cleanParts.firstOrNull() ?: src.url.trim()
            val detectedType = ContentSanitizer.detectSourceType(mainUrl, src.type)
            val map = mutableMapOf<String, Any>(
                "quality" to src.quality,
                "url" to mainUrl,
                "type" to detectedType
            )
            if (cleanParts.size > 1) {
                map["parts"] = cleanParts
            }
            map
        }
        val payload = mapOf(
            "title" to ContentSanitizer.sanitizeText(episode.title),
            "thumbnailUrl" to episode.thumbnailUrl.trim(),
            "order" to episode.order,
            "durationSec" to episode.durationSec.coerceAtLeast(0),
            "createdAt" to (if (episode.createdAt > 0L) episode.createdAt else now),
            "sources" to sourcesList
        )
        val updates = mapOf<String, Any?>(
            "episodes/${episode.animeId}/${episode.seasonId}/$epId" to payload,
            "anime/${episode.animeId}/updatedAt" to now
        )
        return updateChildren(updates)
    }

    suspend fun bulkAddEpisodes(
        animeId: String,
        seasonId: String,
        entries: List<Pair<String, String>>,
        startingOrder: Int
    ): Result<Int> {
        val now = System.currentTimeMillis()
        val updates = mutableMapOf<String, Any?>()
        entries.forEachIndexed { index, (title, url) ->
            val key = db.getReference("episodes/$animeId/$seasonId").push().key ?: return@forEachIndexed
            val cleanUrl = url.trim()
            val detectedType = ContentSanitizer.detectSourceType(cleanUrl, null)
            updates["episodes/$animeId/$seasonId/$key"] = mapOf(
                "title" to ContentSanitizer.sanitizeText(title),
                "thumbnailUrl" to "",
                "order" to (startingOrder + index),
                "createdAt" to (now + index),
                "sources" to listOf(
                    mapOf(
                        "quality" to "Auto",
                        "url" to cleanUrl,
                        "type" to detectedType
                    )
                )
            )
        }
        updates["anime/$animeId/updatedAt"] = now
        return updateChildren(updates).map { entries.size }
    }

    suspend fun deleteEpisode(animeId: String, seasonId: String, episodeId: String): Result<Unit> =
        removeNode("episodes/$animeId/$seasonId/$episodeId")

    suspend fun reorderEpisodes(animeId: String, seasonId: String, episodes: List<Episode>): Result<Unit> {
        val updates = mutableMapOf<String, Any?>()
        episodes.forEachIndexed { idx, ep ->
            updates["episodes/$animeId/$seasonId/${ep.id}/order"] = idx + 1
        }
        return updateChildren(updates)
    }

    suspend fun updateUserRole(uid: String, role: String): Result<Unit> =
        setNode("users/$uid/role", role)

    suspend fun updateUserBan(uid: String, banned: Boolean): Result<Unit> =
        setNode("users/$uid/banned", banned)

    suspend fun deleteReport(reportId: String): Result<Unit> =
        removeNode("reports/$reportId")

    // --- Helpers ---

    private suspend fun setNode(path: String, value: Any): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            db.getReference(path).setValue(value)
                .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
                .addOnFailureListener { e -> if (cont.isActive) cont.resume(Result.failure(e)) }
        }

    private suspend fun removeNode(path: String): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            db.getReference(path).removeValue()
                .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
                .addOnFailureListener { e -> if (cont.isActive) cont.resume(Result.failure(e)) }
        }

    private suspend fun updateChildren(updates: Map<String, Any?>): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            db.reference.updateChildren(updates)
                .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
                .addOnFailureListener { e -> if (cont.isActive) cont.resume(Result.failure(e)) }
        }

    private fun DataSnapshot.toUserProfile(uid: String): UserProfile? {
        if (!exists()) return null
        return UserProfile(
            uid = uid,
            name = child("name").getValue(String::class.java).orEmpty(),
            email = child("email").getValue(String::class.java).orEmpty(),
            role = child("role").getValue(String::class.java) ?: "user",
            createdAt = child("createdAt").getValue(Long::class.java) ?: 0L,
            banned = child("banned").getValue(Boolean::class.java) ?: false
        )
    }

    private fun DataSnapshot.toAnimeItem(): AnimeItem? {
        val id = key ?: return null
        val genres = child("genres").children.mapNotNull { it.getValue(String::class.java) }
        val categoryIds = child("categoryIds").children.mapNotNull { it.getValue(String::class.java) }
        val seasons = child("seasons").children.mapNotNull { s ->
            val sId = s.key ?: return@mapNotNull null
            Season(
                id = sId,
                name = s.child("name").getValue(String::class.java) ?: "Season",
                order = s.child("order").getValue(Int::class.java) ?: 1
            )
        }.sortedBy { it.order }

        val ratingDouble = when (val raw = child("rating").value) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
        val yearInt = when (val raw = child("year").value) {
            is Number -> raw.toInt()
            is String -> raw.toIntOrNull() ?: 2025
            else -> 2025
        }
        return AnimeItem(
            id = id,
            title = child("title").getValue(String::class.java).orEmpty(),
            posterUrl = child("posterUrl").getValue(String::class.java).orEmpty(),
            description = child("description").getValue(String::class.java).orEmpty(),
            rating = ratingDouble,
            year = yearInt,
            status = child("status").getValue(String::class.java) ?: "Ongoing",
            genres = genres,
            categoryIds = categoryIds,
            type = child("type").getValue(String::class.java) ?: "anime",
            badgeTag = child("badgeTag").getValue(String::class.java).orEmpty(),
            createdAt = child("createdAt").getValue(Long::class.java) ?: 0L,
            updatedAt = child("updatedAt").getValue(Long::class.java) ?: 0L,
            seasons = seasons
        )
    }

    private fun DataSnapshot.toEpisode(animeId: String, seasonId: String): Episode? {
        val id = key ?: return null
        val sources = child("sources").children.mapNotNull { src ->
            val rawParts = src.child("parts").children.mapNotNull { it.getValue(String::class.java)?.trim() }.filter { it.isNotBlank() }
            val rawUrl = src.child("url").getValue(String::class.java).orEmpty().trim()
            val resolvedParts = if (rawParts.isNotEmpty()) {
                rawParts
            } else if (rawUrl.contains("\n")) {
                rawUrl.lines().map { it.trim() }.filter { it.isNotBlank() }
            } else if (rawUrl.isNotBlank()) {
                listOf(rawUrl)
            } else {
                emptyList()
            }
            val mainUrl = resolvedParts.firstOrNull() ?: rawUrl
            if (mainUrl.isBlank()) return@mapNotNull null
            val explicitType = src.child("type").getValue(String::class.java)
            VideoSource(
                quality = src.child("quality").getValue(String::class.java) ?: "Auto",
                url = mainUrl,
                type = ContentSanitizer.detectSourceType(mainUrl, explicitType),
                parts = resolvedParts
            )
        }
        val durSec = when (val raw = child("durationSec").value) {
            is Number -> raw.toInt()
            is String -> raw.toIntOrNull() ?: 0
            else -> 0
        }
        return Episode(
            id = id,
            animeId = animeId,
            seasonId = seasonId,
            title = child("title").getValue(String::class.java).orEmpty(),
            thumbnailUrl = child("thumbnailUrl").getValue(String::class.java).orEmpty(),
            order = child("order").getValue(Int::class.java) ?: 1,
            durationSec = durSec,
            createdAt = child("createdAt").getValue(Long::class.java) ?: 0L,
            sources = sources
        )
    }

    companion object {
        private const val APP_INSTANCE_NAME = "anime_galaxy_network_app"
    }
}

class BannedUserException : Exception("User is banned")
