package com.example.vegamovies.data

import androidx.compose.runtime.Immutable
import com.example.vegamovies.data.cache.CatalogDiskCache
import com.example.vegamovies.data.config.SiteConfig
import com.example.vegamovies.data.model.CachedCatalog
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaSource
import com.example.vegamovies.data.model.ResolvedMirror
import com.example.vegamovies.data.model.VegaCategories
import com.example.vegamovies.data.network.VegaApiClient
import com.example.vegamovies.data.taste.RecommendedItem
import com.example.vegamovies.data.taste.TasteRecommendationEngine
import com.example.vegamovies.data.taste.TasteSummary
import com.example.vegamovies.data.taste.UserTasteData
import com.example.vegamovies.data.taste.UserTasteStore
import com.example.vegamovies.data.update.AppUpdateChecker
import com.example.vegamovies.data.update.AppUpdateInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Immutable
data class CatalogUiState(
  val isInitialLoading: Boolean = true,
  val isRefreshing: Boolean = false,
  val newReleases: List<MediaItem> = emptyList(),
  val trending: List<MediaItem> = emptyList(),
  val dualAudioMovies: List<MediaItem> = emptyList(),
  val series: List<MediaItem> = emptyList(),
  val anime: List<MediaItem> = emptyList(),
  val netflix: List<MediaItem> = emptyList(),
  val primeVideo: List<MediaItem> = emptyList(),
  val kdrama: List<MediaItem> = emptyList(),
  val cdrama: List<MediaItem> = emptyList(),
  val bollywoodHindi: List<MediaItem> = emptyList(),
  val disneyHotstar: List<MediaItem> = emptyList(),
  val appleTv: List<MediaItem> = emptyList(),
  val ultraHd4k: List<MediaItem> = emptyList(),
  val extraTastePool: List<MediaItem> = emptyList(),
  val newlyDetectedCount: Int = 0,
  val lastSyncedEpochMs: Long = 0L,
  val errorMessage: String? = null,
)

@Immutable
data class SearchUiSnapshot(
  val results: List<MediaItem> = emptyList(),
  val pendingSources: Set<MediaSource> = emptySet(),
  val completedSources: Set<MediaSource> = emptySet(),
)

class VegaRepository(
  private val api: VegaApiClient,
  private val diskCache: CatalogDiskCache,
  val tasteStore: UserTasteStore,
  val appVersionName: String = "1.2",
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _catalog = MutableStateFlow(CatalogUiState())
  val catalog: StateFlow<CatalogUiState> = _catalog.asStateFlow()

  private val _appUpdateInfo = MutableStateFlow<AppUpdateInfo?>(null)
  val appUpdateInfo: StateFlow<AppUpdateInfo?> = _appUpdateInfo.asStateFlow()

  private val _isCheckingUpdate = MutableStateFlow(false)
  val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

  private val _itemIndex = MutableStateFlow<Map<Long, MediaItem>>(emptyMap())

  val tasteData: StateFlow<UserTasteData> = tasteStore.tasteData

  val tasteSummary: StateFlow<TasteSummary> =
    tasteData
      .map { TasteRecommendationEngine.buildSummary(it) }
      .stateIn(scope, SharingStarted.Eagerly, TasteSummary(0, 0.0, emptyList(), emptyList(), null, emptyList()))

  val recommendations: StateFlow<List<RecommendedItem>> =
    combine(_catalog, tasteData) { cat, taste ->
      val pool =
        buildList {
          addAll(cat.extraTastePool)
          addAll(cat.newReleases)
          addAll(cat.trending)
          addAll(cat.dualAudioMovies)
          addAll(cat.series)
          addAll(cat.anime)
          addAll(cat.netflix)
          addAll(cat.primeVideo)
          addAll(cat.kdrama)
          addAll(cat.cdrama)
          addAll(cat.bollywoodHindi)
          addAll(cat.disneyHotstar)
          addAll(cat.appleTv)
          addAll(cat.ultraHd4k)
        }
      TasteRecommendationEngine.recommend(candidates = pool, data = taste, limit = 30)
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

  private var initialized = false

  fun initialize() {
    if (initialized) return
    initialized = true

    scope.launch {
      val cached = diskCache.read()
      if (cached != null && (cached.newReleases.isNotEmpty() || cached.trending.isNotEmpty())) {
        if (cached.gokuSitemapCatalog.isNotEmpty()) {
          api.seedGokuSitemapCache(cached.gokuSitemapCatalog)
          indexItems(cached.gokuSitemapCatalog)
        }
        val initial =
          CatalogUiState(
            isInitialLoading = false,
            isRefreshing = true,
            newReleases = sanitize(cached.newReleases),
            trending = sanitize(cached.trending),
            dualAudioMovies = sanitize(cached.dualAudioMovies),
            series = sanitize(cached.series),
            anime = sanitize(cached.anime),
            netflix = sanitize(cached.netflix),
            primeVideo = sanitize(cached.primeVideo),
            kdrama = sanitize(cached.kdrama),
            cdrama = sanitize(cached.cdrama),
            bollywoodHindi = sanitize(cached.bollywoodHindi),
            disneyHotstar = sanitize(cached.disneyHotstar),
            appleTv = sanitize(cached.appleTv),
            ultraHd4k = sanitize(cached.ultraHd4k),
            lastSyncedEpochMs = cached.latestSyncEpochMs,
          )
        _catalog.value = initial
        indexAll(initial)
      }

      refreshAll(silent = cached != null)
      scope.launch { checkForAppUpdate() }

      while (isActive) {
        delay(150_000L)
        checkForNewReleases()
      }
    }
  }

  private fun sanitize(items: List<MediaItem>): List<MediaItem> =
    items.filterNot {
      it.rawTitle.contains("xprime", ignoreCase = true) ||
        it.postUrl.contains("xprime", ignoreCase = true)
    }

  suspend fun refreshAll(silent: Boolean = false) {
    _catalog.value = _catalog.value.copy(isRefreshing = true, errorMessage = null)
    try {
      val prevTopIds = _catalog.value.newReleases.map { it.id }.toSet()
      val (results, gokuSitemap) =
        coroutineScope {
          val dVegaNew = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 18, markAsNew = true) }
          val dRogNew = async { fetchSafe(source = MediaSource.ROGMOVIES, perPage = 10, markAsNew = true) }
          val dTrend = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 16, categoryId = VegaCategories.TRENDING) }
          val dMovies = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 16, categoryId = VegaCategories.DUAL_AUDIO_MOVIES) }
          val dSeries = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 16, categoryId = VegaCategories.DUAL_AUDIO_SERIES) }
          val dAnime = async { fetchSafe(source = MediaSource.GOKUHD, perPage = 16, pathSuffix = SiteConfig.GOKUHD_PATH_HOME, markAsNew = true) }
          val dNfx = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 14, categoryId = VegaCategories.NETFLIX) }
          val dAmzn = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 14, categoryId = VegaCategories.AMAZON_PRIME) }
          val dKdrama = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 14, categoryId = VegaCategories.KOREAN_SERIES) }
          val dCdrama = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 14, categoryId = VegaCategories.CHINESE_SERIES) }
          val dBollywood = async { fetchSafe(source = MediaSource.ROGMOVIES, perPage = 16, categoryId = SiteConfig.ROGMOVIES_CAT_BOLLYWOOD) }
          val dDisney = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 14, categoryId = VegaCategories.JIOHOTSTAR) }
          val dApple = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 14, categoryId = VegaCategories.APPLE_TV) }
          val dUhd = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 14, categoryId = VegaCategories.ULTRA_HD_4K) }
          val affinityCats = TasteRecommendationEngine.topAffinityCategoryIds(tasteData.value)
          val dTaste =
            async {
              if (affinityCats.isEmpty()) emptyList()
              else {
                affinityCats
                  .map { catId -> async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 12, categoryId = catId) } }
                  .awaitAll()
                  .flatten()
              }
            }
          val dGokuSitemap =
            async {
              runCatching { api.getOrFetchGokuSitemapCatalog() }.getOrDefault(emptyList())
            }

          val list =
            listOf(
              dVegaNew, dRogNew, dTrend, dMovies, dSeries, dAnime, dNfx, dAmzn,
              dKdrama, dCdrama, dBollywood, dDisney, dApple, dUhd, dTaste,
            ).awaitAll()
          list to dGokuSitemap.await()
        }

      val vegaNew = results[0]
      val rogNew = results[1]
      val animeList = results[5]
      val blendedNew = interleaveNewReleases(vegaNew, rogNew, animeList)

      if (blendedNew.isEmpty() && _catalog.value.newReleases.isEmpty()) {
        _catalog.value =
          _catalog.value.copy(
            isInitialLoading = false,
            isRefreshing = false,
            errorMessage = "Unable to reach streaming sources. Check connection and retry.",
          )
        return
      }

      val newlyDetected = if (prevTopIds.isEmpty()) 0 else blendedNew.count { it.id !in prevTopIds }
      val now = System.currentTimeMillis()
      val updated =
        _catalog.value.copy(
          isInitialLoading = false,
          isRefreshing = false,
          newReleases = blendedNew.ifEmpty { _catalog.value.newReleases },
          trending = results[2].ifEmpty { _catalog.value.trending },
          dualAudioMovies = results[3].ifEmpty { _catalog.value.dualAudioMovies },
          series = results[4].ifEmpty { _catalog.value.series },
          anime = animeList.ifEmpty { _catalog.value.anime },
          netflix = results[6].ifEmpty { _catalog.value.netflix },
          primeVideo = results[7].ifEmpty { _catalog.value.primeVideo },
          kdrama = results[8].ifEmpty { _catalog.value.kdrama },
          cdrama = results[9].ifEmpty { _catalog.value.cdrama },
          bollywoodHindi = results[10].ifEmpty { _catalog.value.bollywoodHindi },
          disneyHotstar = results[11].ifEmpty { _catalog.value.disneyHotstar },
          appleTv = results[12].ifEmpty { _catalog.value.appleTv },
          ultraHd4k = results[13].ifEmpty { _catalog.value.ultraHd4k },
          extraTastePool = results[14].ifEmpty { _catalog.value.extraTastePool },
          newlyDetectedCount = if (newlyDetected > 0) newlyDetected else _catalog.value.newlyDetectedCount,
          lastSyncedEpochMs = now,
          errorMessage = null,
        )
      _catalog.value = updated
      if (gokuSitemap.isNotEmpty()) indexItems(gokuSitemap)
      indexAll(updated)

      diskCache.write(
        CachedCatalog(
          latestSyncEpochMs = now,
          latestPublishedIso = updated.newReleases.firstOrNull()?.publishedAt.orEmpty(),
          newReleases = updated.newReleases,
          trending = updated.trending,
          dualAudioMovies = updated.dualAudioMovies,
          series = updated.series,
          anime = updated.anime,
          netflix = updated.netflix,
          primeVideo = updated.primeVideo,
          kdrama = updated.kdrama,
          cdrama = updated.cdrama,
          bollywoodHindi = updated.bollywoodHindi,
          disneyHotstar = updated.disneyHotstar,
          appleTv = updated.appleTv,
          ultraHd4k = updated.ultraHd4k,
          gokuSitemapCatalog = gokuSitemap.take(500),
        )
      )
    } catch (e: Exception) {
      _catalog.value =
        _catalog.value.copy(
          isInitialLoading = false,
          isRefreshing = false,
          errorMessage = if (silent && _catalog.value.newReleases.isNotEmpty()) null else e.message,
        )
    }
  }

  private fun interleaveNewReleases(
    vega: List<MediaItem>,
    rog: List<MediaItem>,
    anime: List<MediaItem>,
  ): List<MediaItem> {
    val maxLen = maxOf(vega.size, rog.size, anime.size)
    val merged = ArrayList<MediaItem>(vega.size + rog.size + anime.size)
    for (i in 0 until maxLen) {
      if (i < vega.size) merged.add(vega[i])
      if (i < rog.size) merged.add(rog[i])
      if (i < anime.size && i < 6) merged.add(anime[i])
    }
    return merged.distinctBy { it.id }.take(36)
  }

  private suspend fun fetchSafe(
    source: MediaSource = MediaSource.VEGAMOVIES,
    perPage: Int,
    categoryId: Int? = null,
    pathSuffix: String? = null,
    markAsNew: Boolean = false,
  ): List<MediaItem> =
    runCatching {
      sanitize(
        api.fetchPosts(
          source = source,
          page = 1,
          perPage = perPage,
          categoryId = categoryId,
          pathSuffix = pathSuffix,
          markAsNew = markAsNew,
        )
      )
    }.getOrDefault(emptyList())

  suspend fun checkForNewReleases(): Int {
    return runCatching {
      val (latestVega, latestRog, latestAnime) =
        coroutineScope {
          val a = async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 18, markAsNew = true) }
          val b = async { fetchSafe(source = MediaSource.ROGMOVIES, perPage = 10, markAsNew = true) }
          val c = async { fetchSafe(source = MediaSource.GOKUHD, perPage = 10, pathSuffix = SiteConfig.GOKUHD_PATH_HOME, markAsNew = true) }
          Triple(a.await(), b.await(), c.await())
        }
      val latest = interleaveNewReleases(latestVega, latestRog, latestAnime)
      if (latest.isEmpty()) return@runCatching 0
      val existingIds = _catalog.value.newReleases.map { it.id }.toSet()
      val fresh = latest.filter { it.id !in existingIds }
      val merged = (latest + _catalog.value.newReleases).distinctBy { it.id }.take(60)
      val now = System.currentTimeMillis()
      _catalog.value =
        _catalog.value.copy(
          newReleases = merged,
          newlyDetectedCount = if (fresh.isNotEmpty()) fresh.size else _catalog.value.newlyDetectedCount,
          lastSyncedEpochMs = now,
        )
      indexItems(merged)
      fresh.size
    }.getOrDefault(0)
  }

  fun dismissNewReleaseBanner() {
    _catalog.value = _catalog.value.copy(newlyDetectedCount = 0)
  }

  suspend fun checkForAppUpdate(): AppUpdateInfo? {
    _isCheckingUpdate.value = true
    return try {
      val info = AppUpdateChecker.checkLatestRelease(api, appVersionName)
      if (info != null) {
        _appUpdateInfo.value = info
      }
      info
    } finally {
      _isCheckingUpdate.value = false
    }
  }

  suspend fun fetchPage(
    page: Int,
    source: MediaSource = MediaSource.VEGAMOVIES,
    categoryId: Int? = null,
    pathSuffix: String? = null,
    searchQuery: String? = null,
    markAsNew: Boolean = false,
  ): List<MediaItem> {
    val items =
      sanitize(
        api.fetchPosts(
          source = source,
          page = page,
          perPage = 20,
          categoryId = categoryId,
          pathSuffix = pathSuffix,
          searchQuery = searchQuery,
          markAsNew = markAsNew,
        )
      )
    indexItems(items)
    return items
  }

  /**
   * Emits search results progressively as each site responds.
   *
   * - Emits 0ms local + cached GokuHD sitemap hits immediately so there is no perceived lag.
   * - If [sourceScope] == null (Universal Search), queries Vegamovies, Rogmovies, and GokuHD concurrently
   *   and streams merged results the instant each backend returns (~10ms Anime, ~1.5s Bollywood, ~2.5s Vegamovies).
   * - If [sourceScope] != null (Group-wise Scoped Search), queries ONLY the selected site for fastest focused results.
   */
  fun searchProgressive(query: String, sourceScope: MediaSource? = null): Flow<SearchUiSnapshot> = channelFlow {
    val cleanQuery = query.trim()
    if (cleanQuery.isBlank()) {
      send(SearchUiSnapshot())
      return@channelFlow
    }
    tasteStore.addSearchQuery(cleanQuery)

    val targets = sourceScope?.let { setOf(it) } ?: MediaSource.entries.toSet()
    val mutex = Mutex()
    val collected = mutableListOf<MediaItem>()
    val completed = mutableSetOf<MediaSource>()

    // 0ms immediate local/cached pass across indexed items & GokuHD sitemap cache
    val instantHits = matchLocalCatalog(cleanQuery, targets)
    if (instantHits.isNotEmpty()) {
      collected.addAll(instantHits)
      send(
        SearchUiSnapshot(
          results = rankSearchResults(collected, cleanQuery),
          pendingSources = targets,
          completedSources = emptySet(),
        )
      )
    } else {
      send(SearchUiSnapshot(results = emptyList(), pendingSources = targets, completedSources = emptySet()))
    }

    coroutineScope {
      targets.forEach { src ->
        launch {
          val liveHits =
            runCatching {
              sanitize(
                api.fetchPosts(
                  source = src,
                  page = 1,
                  perPage = 20,
                  searchQuery = cleanQuery,
                )
              )
            }.getOrDefault(emptyList())

          if (liveHits.isNotEmpty()) {
            indexItems(liveHits)
          }

          val snapshot =
            mutex.withLock {
              collected.addAll(liveHits)
              completed.add(src)
              val deduped = rankSearchResults(collected, cleanQuery)
              SearchUiSnapshot(
                results = deduped,
                pendingSources = targets - completed,
                completedSources = completed.toSet(),
              )
            }
          send(snapshot)
        }
      }
    }
  }

  private fun matchLocalCatalog(query: String, allowedSources: Set<MediaSource>): List<MediaItem> {
    val tokens = query.lowercase().split(Regex("""\s+""")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return emptyList()
    val candidates = (_itemIndex.value.values + api.getCachedGokuSitemap()).filter { it.source in allowedSources }
    return candidates
      .filter { item ->
        val haystack = "${item.title} ${item.rawTitle}".lowercase()
        tokens.all { haystack.contains(it) }
      }
      .distinctBy { it.postUrl.trimEnd('/').lowercase() }
      .take(24)
  }

  private fun rankSearchResults(items: List<MediaItem>, query: String): List<MediaItem> {
    val q = query.lowercase()
    return items
      .distinctBy { it.postUrl.trimEnd('/').lowercase() }
      .sortedByDescending { item ->
        val title = item.title.lowercase()
        val hasLinksBonus = if (item.downloadGroups.isNotEmpty() || item.watchOnlineUrl != null) 1 else 0
        when {
          title == q -> 10 + hasLinksBonus
          title.startsWith(q) -> 6 + hasLinksBonus
          title.contains(q) -> 4 + hasLinksBonus
          else -> 1 + hasLinksBonus
        }
      }
  }

  suspend fun search(query: String, page: Int = 1, sourceScope: MediaSource? = null): List<MediaItem> {
    if (query.isBlank()) return emptyList()
    tasteStore.addSearchQuery(query)
    val targets = sourceScope?.let { listOf(it) } ?: MediaSource.entries
    val results =
      coroutineScope {
        targets
          .map { src ->
            async {
              runCatching {
                sanitize(api.fetchPosts(source = src, page = page, perPage = 20, searchQuery = query))
              }.getOrDefault(emptyList())
            }
          }
          .awaitAll()
          .flatten()
      }
    indexItems(results)
    return rankSearchResults(results, query)
  }

  fun observeItem(id: Long): Flow<MediaItem?> =
    _itemIndex.map { map ->
      map[id] ?: tasteData.value.watchlist[id] ?: tasteData.value.history.firstOrNull { it.id == id }
    }

  fun getItemSync(id: Long): MediaItem? =
    _itemIndex.value[id] ?: tasteData.value.watchlist[id] ?: tasteData.value.history.firstOrNull { it.id == id }

  suspend fun loadItemById(id: Long): MediaItem? {
    getItemSync(id)?.let { return it }
    val guessedSource =
      when {
        id >= 2_000_000_000L -> MediaSource.GOKUHD
        id >= 1_000_000_000L -> MediaSource.ROGMOVIES
        else -> MediaSource.VEGAMOVIES
      }
    val rawId =
      when (guessedSource) {
        MediaSource.ROGMOVIES -> id - 1_000_000_000L
        else -> id
      }
    val fetched = api.fetchPostById(rawId, source = guessedSource) ?: return null
    val clean = sanitize(listOf(fetched)).firstOrNull() ?: return null
    indexItems(listOf(clean))
    return clean
  }

  /**
   * Fetches full download groups, watch links, synopsis, and screenshots when opening shallow
   * HTML/sitemap cards (used for GokuHD anime entries).
   */
  suspend fun enrichItemDetailsIfNeeded(item: MediaItem): MediaItem {
    if (item.downloadGroups.isNotEmpty() || item.watchOnlineUrl != null) return item
    val enriched = runCatching { api.enrichPostDetails(item) }.getOrNull() ?: return item
    indexItems(listOf(enriched))
    return enriched
  }

  fun prefetchMirrorsForItem(item: MediaItem) {
    scope.launch {
      item.downloadGroups
        .flatMap { it.links }
        .take(3)
        .forEach { link ->
          if (link.url.contains("nexdrive", ignoreCase = true) && api.getCachedMirrors(link.url) == null) {
            runCatching { api.resolveMirrors(link.url) }
          }
        }
    }
  }

  suspend fun resolveMirrors(url: String): List<ResolvedMirror> = api.resolveMirrors(url)

  fun getCachedMirrors(url: String): List<ResolvedMirror>? = api.getCachedMirrors(url)

  fun rateItem(item: MediaItem, stars: Int) {
    scope.launch {
      tasteStore.rateItem(item, stars)
      refreshTastePoolIfNeeded()
    }
  }

  fun rateEntry(entry: com.example.vegamovies.data.taste.UserRatingEntry, stars: Int) {
    scope.launch {
      tasteStore.rateEntry(entry, stars)
      refreshTastePoolIfNeeded()
    }
  }

  fun clearRating(movieId: Long) {
    scope.launch { tasteStore.clearRating(movieId) }
  }

  fun toggleWatchlist(item: MediaItem) {
    scope.launch { tasteStore.toggleWatchlist(item) }
  }

  fun recordView(item: MediaItem) {
    scope.launch { tasteStore.recordInteraction(item, weight = 0.25) }
  }

  fun recordWatchOrDownload(item: MediaItem) {
    scope.launch { tasteStore.recordInteraction(item, weight = 1.0) }
  }

  fun clearRecentSearches() {
    scope.launch { tasteStore.clearRecentSearches() }
  }

  fun clearHistory() {
    scope.launch { tasteStore.clearHistory() }
  }

  fun restoreHistory(items: List<MediaItem>) {
    scope.launch { tasteStore.restoreHistory(items) }
  }

  private suspend fun refreshTastePoolIfNeeded() {
    val cats = TasteRecommendationEngine.topAffinityCategoryIds(tasteData.value)
    if (cats.isEmpty()) return
    val fetched =
      coroutineScope {
        cats
          .map { catId -> async { fetchSafe(source = MediaSource.VEGAMOVIES, perPage = 12, categoryId = catId) } }
          .awaitAll()
          .flatten()
      }
    if (fetched.isNotEmpty()) {
      indexItems(fetched)
      val merged = (fetched + _catalog.value.extraTastePool).distinctBy { it.id }.take(60)
      _catalog.value = _catalog.value.copy(extraTastePool = merged)
    }
  }

  private fun indexAll(state: CatalogUiState) {
    val all =
      state.newReleases +
        state.trending +
        state.dualAudioMovies +
        state.series +
        state.anime +
        state.netflix +
        state.primeVideo +
        state.kdrama +
        state.cdrama +
        state.bollywoodHindi +
        state.disneyHotstar +
        state.appleTv +
        state.ultraHd4k +
        state.extraTastePool
    indexItems(all)
  }

  private fun indexItems(items: List<MediaItem>) {
    if (items.isEmpty()) return
    val next = _itemIndex.value.toMutableMap()
    items.forEach { item ->
      val existing = next[item.id]
      next[item.id] =
        if (existing != null && existing.downloadGroups.isNotEmpty() && item.downloadGroups.isEmpty()) {
          existing
        } else {
          item
        }
    }
    _itemIndex.value = next
  }
}
