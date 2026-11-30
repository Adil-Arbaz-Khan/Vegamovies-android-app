package com.example.vegamovies.data

import androidx.compose.runtime.Immutable
import com.example.vegamovies.data.cache.CatalogDiskCache
import com.example.vegamovies.data.model.CachedCatalog
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.ResolvedMirror
import com.example.vegamovies.data.model.VegaCategories
import com.example.vegamovies.data.network.VegaApiClient
import com.example.vegamovies.data.taste.RecommendedItem
import com.example.vegamovies.data.taste.TasteRecommendationEngine
import com.example.vegamovies.data.taste.TasteSummary
import com.example.vegamovies.data.taste.UserTasteData
import com.example.vegamovies.data.taste.UserTasteStore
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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

class VegaRepository(
  private val api: VegaApiClient,
  private val diskCache: CatalogDiskCache,
  val tasteStore: UserTasteStore,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _catalog = MutableStateFlow(CatalogUiState())
  val catalog: StateFlow<CatalogUiState> = _catalog.asStateFlow()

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
      val results =
        coroutineScope {
          val dNew = async { fetchSafe(perPage = 24, markAsNew = true) }
          val dTrend = async { fetchSafe(perPage = 16, categoryId = VegaCategories.TRENDING) }
          val dMovies = async { fetchSafe(perPage = 16, categoryId = VegaCategories.DUAL_AUDIO_MOVIES) }
          val dSeries = async { fetchSafe(perPage = 16, categoryId = VegaCategories.DUAL_AUDIO_SERIES) }
          val dAnime = async { fetchSafe(perPage = 14, categoryId = VegaCategories.ANIME_SERIES) }
          val dNfx = async { fetchSafe(perPage = 14, categoryId = VegaCategories.NETFLIX) }
          val dAmzn = async { fetchSafe(perPage = 14, categoryId = VegaCategories.AMAZON_PRIME) }
          val dKdrama = async { fetchSafe(perPage = 14, categoryId = VegaCategories.KOREAN_SERIES) }
          val dCdrama = async { fetchSafe(perPage = 14, categoryId = VegaCategories.CHINESE_SERIES) }
          val dBollywood = async { fetchSafe(perPage = 14, categoryId = VegaCategories.HINDI_DUBBED) }
          val dDisney = async { fetchSafe(perPage = 14, categoryId = VegaCategories.JIOHOTSTAR) }
          val dApple = async { fetchSafe(perPage = 14, categoryId = VegaCategories.APPLE_TV) }
          val dUhd = async { fetchSafe(perPage = 14, categoryId = VegaCategories.ULTRA_HD_4K) }
          val affinityCats = TasteRecommendationEngine.topAffinityCategoryIds(tasteData.value)
          val dTaste =
            async {
              if (affinityCats.isEmpty()) emptyList()
              else {
                affinityCats
                  .map { catId -> async { fetchSafe(perPage = 12, categoryId = catId) } }
                  .awaitAll()
                  .flatten()
              }
            }

          listOf(
            dNew, dTrend, dMovies, dSeries, dAnime, dNfx, dAmzn,
            dKdrama, dCdrama, dBollywood, dDisney, dApple, dUhd, dTaste
          ).awaitAll()
        }

      val newRel = results[0]
      if (newRel.isEmpty() && _catalog.value.newReleases.isEmpty()) {
        _catalog.value =
          _catalog.value.copy(
            isInitialLoading = false,
            isRefreshing = false,
            errorMessage = "Unable to reach vegamovies.latino. Check connection and retry.",
          )
        return
      }

      val newlyDetected = if (prevTopIds.isEmpty()) 0 else newRel.count { it.id !in prevTopIds }
      val now = System.currentTimeMillis()
      val updated =
        _catalog.value.copy(
          isInitialLoading = false,
          isRefreshing = false,
          newReleases = newRel.ifEmpty { _catalog.value.newReleases },
          trending = results[1].ifEmpty { _catalog.value.trending },
          dualAudioMovies = results[2].ifEmpty { _catalog.value.dualAudioMovies },
          series = results[3].ifEmpty { _catalog.value.series },
          anime = results[4].ifEmpty { _catalog.value.anime },
          netflix = results[5].ifEmpty { _catalog.value.netflix },
          primeVideo = results[6].ifEmpty { _catalog.value.primeVideo },
          kdrama = results[7].ifEmpty { _catalog.value.kdrama },
          cdrama = results[8].ifEmpty { _catalog.value.cdrama },
          bollywoodHindi = results[9].ifEmpty { _catalog.value.bollywoodHindi },
          disneyHotstar = results[10].ifEmpty { _catalog.value.disneyHotstar },
          appleTv = results[11].ifEmpty { _catalog.value.appleTv },
          ultraHd4k = results[12].ifEmpty { _catalog.value.ultraHd4k },
          extraTastePool = results[13].ifEmpty { _catalog.value.extraTastePool },
          newlyDetectedCount = if (newlyDetected > 0) newlyDetected else _catalog.value.newlyDetectedCount,
          lastSyncedEpochMs = now,
          errorMessage = null,
        )
      _catalog.value = updated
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

  private suspend fun fetchSafe(
    perPage: Int,
    categoryId: Int? = null,
    markAsNew: Boolean = false,
  ): List<MediaItem> =
    runCatching {
      sanitize(api.fetchPosts(page = 1, perPage = perPage, categoryId = categoryId, markAsNew = markAsNew))
    }.getOrDefault(emptyList())

  suspend fun checkForNewReleases(): Int {
    return runCatching {
      val latest = sanitize(api.fetchPosts(page = 1, perPage = 24, markAsNew = true))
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

  suspend fun fetchPage(
    page: Int,
    categoryId: Int? = null,
    searchQuery: String? = null,
    markAsNew: Boolean = false,
  ): List<MediaItem> {
    val items = sanitize(api.fetchPosts(page = page, perPage = 20, categoryId = categoryId, searchQuery = searchQuery, markAsNew = markAsNew))
    indexItems(items)
    return items
  }

  suspend fun search(query: String, page: Int = 1): List<MediaItem> {
    if (query.isBlank()) return emptyList()
    tasteStore.addSearchQuery(query)
    val results = sanitize(api.fetchPosts(page = page, perPage = 24, searchQuery = query))
    indexItems(results)
    return results
  }

  fun observeItem(id: Long): Flow<MediaItem?> =
    _itemIndex.map { map ->
      map[id] ?: tasteData.value.watchlist[id] ?: tasteData.value.history.firstOrNull { it.id == id }
    }

  fun getItemSync(id: Long): MediaItem? =
    _itemIndex.value[id] ?: tasteData.value.watchlist[id] ?: tasteData.value.history.firstOrNull { it.id == id }

  suspend fun loadItemById(id: Long): MediaItem? {
    getItemSync(id)?.let { return it }
    val fetched = api.fetchPostById(id) ?: return null
    val clean = sanitize(listOf(fetched)).firstOrNull() ?: return null
    indexItems(listOf(clean))
    return clean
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
          .map { catId -> async { fetchSafe(perPage = 12, categoryId = catId) } }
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
    items.forEach { next[it.id] = it }
    _itemIndex.value = next
  }
}
