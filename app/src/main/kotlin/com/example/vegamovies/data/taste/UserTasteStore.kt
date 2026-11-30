package com.example.vegamovies.data.taste

import com.example.vegamovies.data.model.MediaItem
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class UserTasteStore(filesDir: File) {

  private val file = File(filesDir, "vega_user_taste_v1.json")
  private val mutex = Mutex()
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
  }

  private val _tasteData = MutableStateFlow(UserTasteData())
  val tasteData: StateFlow<UserTasteData> = _tasteData.asStateFlow()

  init {
    scope.launch {
      mutex.withLock {
        val loaded = loadFromDisk()
        // Only overwrite if user hasn't mutated state in the first few milliseconds
        if (_tasteData.value == UserTasteData()) {
          _tasteData.value = loaded
        }
      }
    }
  }

  private fun loadFromDisk(): UserTasteData {
    if (!file.exists()) return UserTasteData()
    return runCatching {
      val text = file.readText()
      if (text.isBlank()) UserTasteData() else json.decodeFromString<UserTasteData>(text)
    }.getOrDefault(UserTasteData())
  }

  suspend fun rateItem(item: MediaItem, stars: Int) {
    updateAndSave { current ->
      val entry =
        UserRatingEntry(
          movieId = item.id,
          title = item.title,
          posterUrl = item.posterUrl,
          fallbackPosterUrl = item.fallbackPosterUrl,
          stars = stars.coerceIn(1, 5),
          genres = item.genres,
          platforms = item.platforms,
          languages = item.languages,
          mediaType = item.mediaType,
          year = item.year,
          timestampMs = System.currentTimeMillis(),
        )
      current.copy(ratings = current.ratings + (item.id to entry))
    }
  }

  suspend fun rateEntry(entry: UserRatingEntry, stars: Int) {
    updateAndSave { current ->
      val updated = entry.copy(stars = stars.coerceIn(1, 5), timestampMs = System.currentTimeMillis())
      current.copy(ratings = current.ratings + (entry.movieId to updated))
    }
  }

  suspend fun clearRating(movieId: Long) {
    updateAndSave { current -> current.copy(ratings = current.ratings - movieId) }
  }

  suspend fun toggleWatchlist(item: MediaItem) {
    updateAndSave { current ->
      val next =
        if (item.id in current.watchlist) current.watchlist - item.id
        else mapOf(item.id to item) + current.watchlist // newest first
      current.copy(watchlist = next)
    }
  }

  suspend fun recordInteraction(item: MediaItem, weight: Double) {
    updateAndSave { current ->
      val signal =
        InteractionSignal(
          movieId = item.id,
          genres = item.genres,
          platforms = item.platforms,
          languages = item.languages,
          mediaType = item.mediaType,
          weight = weight,
          timestampMs = System.currentTimeMillis(),
        )
      val nextSignals = (listOf(signal) + current.signals).take(120)
      val nextHistory = (listOf(item) + current.history.filterNot { it.id == item.id }).take(40)
      current.copy(signals = nextSignals, history = nextHistory)
    }
  }

  suspend fun addSearchQuery(query: String) {
    val trimmed = query.trim()
    if (trimmed.length < 2) return
    updateAndSave { current ->
      val next = (listOf(trimmed) + current.recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) }).take(10)
      current.copy(recentSearches = next)
    }
  }

  suspend fun clearRecentSearches() {
    updateAndSave { current -> current.copy(recentSearches = emptyList()) }
  }

  suspend fun clearHistory() {
    updateAndSave { current -> current.copy(history = emptyList()) }
  }

  suspend fun restoreHistory(items: List<MediaItem>) {
    updateAndSave { current -> current.copy(history = items) }
  }

  private suspend fun updateAndSave(transform: (UserTasteData) -> UserTasteData) {
    mutex.withLock {
      val updated = transform(_tasteData.value)
      _tasteData.value = updated
      withContext(Dispatchers.IO) {
        runCatching {
          val tmp = File(file.parentFile, "vega_user_taste_v1.tmp")
          tmp.writeText(json.encodeToString(updated))
          tmp.renameTo(file)
        }
      }
    }
  }
}
