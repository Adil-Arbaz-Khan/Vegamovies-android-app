package com.example.vegamovies.data.taste

import androidx.compose.runtime.Immutable
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaType
import com.example.vegamovies.data.model.VegaCategories
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class UserRatingEntry(
  val movieId: Long,
  val title: String,
  val posterUrl: String = "",
  val fallbackPosterUrl: String? = null,
  val stars: Int, // 1..5
  val genres: List<String>,
  val platforms: List<String>,
  val languages: List<String>,
  val mediaType: MediaType,
  val year: Int? = null,
  val timestampMs: Long,
)

@Serializable
data class InteractionSignal(
  val movieId: Long,
  val genres: List<String>,
  val platforms: List<String>,
  val languages: List<String>,
  val mediaType: MediaType,
  val weight: Double,
  val timestampMs: Long,
)

@Serializable
data class UserTasteData(
  val ratings: Map<Long, UserRatingEntry> = emptyMap(),
  val watchlist: Map<Long, MediaItem> = emptyMap(),
  val history: List<MediaItem> = emptyList(),
  val signals: List<InteractionSignal> = emptyList(),
  val recentSearches: List<String> = emptyList(),
)

@Immutable
data class TasteSummary(
  val totalRated: Int,
  val averageRating: Double,
  val topGenres: List<Pair<String, Double>>,
  val topPlatforms: List<Pair<String, Double>>,
  val preferredType: MediaType?,
  val preferredLanguages: List<String>,
)

@Immutable
data class RecommendedItem(
  val item: MediaItem,
  val matchPercent: Int?, // null during cold start before any taste signals
  val reason: String,
)

object TasteRecommendationEngine {

  private fun starsToWeight(stars: Int): Double =
    when (stars.coerceIn(1, 5)) {
      5 -> 2.5
      4 -> 1.4
      3 -> 0.25
      2 -> -1.1
      1 -> -2.4
      else -> 0.0
    }

  private fun recencyDecay(timestampMs: Long, nowMs: Long): Double {
    val ageDays = ((nowMs - timestampMs).coerceAtLeast(0L)) / (1000.0 * 60.0 * 60.0 * 24.0)
    return 0.65 + 0.35 * exp(-ageDays / 30.0)
  }

  fun buildSummary(data: UserTasteData, nowMs: Long = System.currentTimeMillis()): TasteSummary {
    val weights = computeWeights(data, nowMs)
    val totalRated = data.ratings.size
    val avg = if (totalRated == 0) 0.0 else data.ratings.values.map { it.stars }.average()
    val topGenres =
      weights.genreWeights.entries
        .filter { it.value > 0.05 }
        .sortedByDescending { it.value }
        .take(5)
        .map { it.key to it.value }
    val topPlatforms =
      weights.platformWeights.entries
        .filter { it.value > 0.05 }
        .sortedByDescending { it.value }
        .take(3)
        .map { it.key to it.value }
    val preferredType =
      weights.typeWeights.entries.maxByOrNull { it.value }?.takeIf { it.value > 0.1 }?.key
    val preferredLanguages =
      weights.languageWeights.entries
        .filter { it.value > 0.05 }
        .sortedByDescending { it.value }
        .take(3)
        .map { it.key }

    return TasteSummary(
      totalRated = totalRated,
      averageRating = avg,
      topGenres = topGenres,
      topPlatforms = topPlatforms,
      preferredType = preferredType,
      preferredLanguages = preferredLanguages,
    )
  }

  fun topAffinityCategoryIds(data: UserTasteData, nowMs: Long = System.currentTimeMillis()): List<Int> {
    val summary = buildSummary(data, nowMs)
    val ids = mutableListOf<Int>()
    summary.topGenres.forEach { (genre, _) ->
      VegaCategories.genreToCategoryId[genre]?.let { ids.add(it) }
    }
    summary.topPlatforms.forEach { (platform, _) ->
      VegaCategories.genreToCategoryId[platform]?.let { ids.add(it) }
    }
    when (summary.preferredType) {
      MediaType.ANIME -> ids.add(VegaCategories.ANIME_SERIES)
      MediaType.SERIES -> ids.add(VegaCategories.DUAL_AUDIO_SERIES)
      MediaType.MOVIE -> ids.add(VegaCategories.DUAL_AUDIO_MOVIES)
      null -> Unit
    }
    return ids.distinct().take(4)
  }

  fun recommend(
    candidates: List<MediaItem>,
    data: UserTasteData,
    limit: Int = 24,
    nowMs: Long = System.currentTimeMillis(),
  ): List<RecommendedItem> {
    if (candidates.isEmpty()) return emptyList()
    val uniqueCandidates = candidates.distinctBy { it.id }
    val weights = computeWeights(data, nowMs)
    val hasTasteSignals = data.ratings.isNotEmpty() || data.watchlist.isNotEmpty() || data.signals.isNotEmpty()

    val maxGenreAbs = weights.genreWeights.values.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1.0) ?: 1.0
    val maxPlatformAbs = weights.platformWeights.values.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1.0) ?: 1.0
    val maxLangAbs = weights.languageWeights.values.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1.0) ?: 1.0
    val maxTypeAbs = weights.typeWeights.values.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1.0) ?: 1.0

    val scored =
      uniqueCandidates.mapNotNull { item ->
        val existingRating = data.ratings[item.id]
        if (existingRating != null && existingRating.stars <= 2) return@mapNotNull null

        if (!hasTasteSignals) {
          val imdbPrior = ((item.imdbRating ?: 6.5) - 5.0).coerceIn(0.0, 5.0) * 0.2
          val newBoost = if (item.isNewRelease) 0.2 else 0.0
          val reason =
            buildString {
              if (item.imdbRating != null && item.imdbRating >= 7.0) {
                append("IMDb ${item.imdbRating}")
              } else if (item.isNewRelease) {
                append("Fresh Release")
              } else {
                append("Popular Pick")
              }
              if (item.genres.isNotEmpty()) append(" • ${item.genres.take(2).joinToString(" & ")}")
            }
          return@mapNotNull ScoredCandidate(item, imdbPrior + newBoost, null, reason)
        }

        val matchedGenres = mutableListOf<Pair<String, Double>>()
        val genreScore =
          if (item.genres.isEmpty()) {
            0.0
          } else {
            item.genres
              .map { g ->
                val w = (weights.genreWeights[g] ?: 0.0) / maxGenreAbs
                if (w > 0.15) matchedGenres.add(g to w)
                w
              }
              .average()
          }

        val platformScore =
          if (item.platforms.isEmpty()) 0.0
          else item.platforms.maxOf { (weights.platformWeights[it] ?: 0.0) / maxPlatformAbs }

        val langScore =
          if (item.languages.isEmpty()) 0.0
          else item.languages.map { (weights.languageWeights[it] ?: 0.0) / maxLangAbs }.average()

        val typeScore = (weights.typeWeights[item.mediaType] ?: 0.0) / maxTypeAbs

        val eraScore =
          item.year?.let { y ->
            val bucket = yearBucket(y)
            (weights.eraWeights[bucket] ?: 0.0).coerceIn(-0.4, 0.4)
          } ?: 0.0

        val imdbBoost = ((item.imdbRating ?: 6.4) - 6.0).coerceIn(-0.5, 3.5) * 0.08
        val newBoost = if (item.isNewRelease) 0.10 else 0.0
        val alreadyRatedPenalty = if (existingRating != null) -0.45 else 0.0

        val rawScore =
          (genreScore * 0.46) +
            (typeScore * 0.20) +
            (platformScore * 0.14) +
            (langScore * 0.12) +
            (eraScore * 0.08) +
            imdbBoost +
            newBoost +
            alreadyRatedPenalty

        val matchPercent = (68.0 + rawScore * 30.0).roundToInt().coerceIn(62, 98)

        val reason =
          buildReason(
            matchedGenres = matchedGenres.sortedByDescending { it.second }.map { it.first },
            item = item,
            weights = weights,
          )

        ScoredCandidate(item, rawScore, matchPercent, reason)
      }

    val sorted = scored.sortedByDescending { it.rawScore }.toMutableList()
    val selected = mutableListOf<RecommendedItem>()
    val genreSeenCounts = mutableMapOf<String, Int>()

    while (sorted.isNotEmpty() && selected.size < limit) {
      val bestIdx =
        sorted.indices.take(8).maxByOrNull { idx ->
          val cand = sorted[idx]
          val primaryGenre = cand.item.genres.firstOrNull() ?: "General"
          val penalty = (genreSeenCounts[primaryGenre] ?: 0) * 0.055
          cand.rawScore - penalty
        } ?: 0
      val chosen = sorted.removeAt(bestIdx)
      val primaryGenre = chosen.item.genres.firstOrNull() ?: "General"
      genreSeenCounts[primaryGenre] = (genreSeenCounts[primaryGenre] ?: 0) + 1
      selected.add(RecommendedItem(chosen.item, chosen.matchPercent, chosen.reason))
    }

    return selected
  }

  private fun buildReason(
    matchedGenres: List<String>,
    item: MediaItem,
    weights: TasteWeights,
  ): String {
    val parts = mutableListOf<String>()
    if (matchedGenres.isNotEmpty()) {
      parts.add("Matches your ${matchedGenres.take(2).joinToString(" & ")} taste")
    } else if (item.platforms.any { (weights.platformWeights[it] ?: 0.0) > 0.2 }) {
      val p = item.platforms.first { (weights.platformWeights[it] ?: 0.0) > 0.2 }
      parts.add("Because you like $p")
    } else if ((weights.typeWeights[item.mediaType] ?: 0.0) > 0.2) {
      val t =
        when (item.mediaType) {
          MediaType.MOVIE -> "Movies"
          MediaType.SERIES -> "Series"
          MediaType.ANIME -> "Anime"
        }
      parts.add("Top $t pick for you")
    } else if (item.imdbRating != null && item.imdbRating >= 7.2) {
      parts.add("Critically acclaimed (${item.imdbRating} IMDb)")
    } else {
      parts.add("Recommended for your vibe")
    }

    if (item.isDualAudio) {
      parts.add("Dual Audio")
    } else if (item.primaryQuality == "4K") {
      parts.add("4K Ultra HD")
    }
    return parts.joinToString(" • ")
  }

  private fun computeWeights(data: UserTasteData, nowMs: Long): TasteWeights {
    val genreWeights = mutableMapOf<String, Double>()
    val platformWeights = mutableMapOf<String, Double>()
    val languageWeights = mutableMapOf<String, Double>()
    val typeWeights = mutableMapOf<MediaType, Double>()
    val eraWeights = mutableMapOf<String, Double>()

    fun applySignal(
      genres: List<String>,
      platforms: List<String>,
      languages: List<String>,
      mediaType: MediaType,
      year: Int?,
      weight: Double,
    ) {
      genres.forEach { g -> genreWeights[g] = (genreWeights[g] ?: 0.0) + weight }
      platforms.forEach { p -> platformWeights[p] = (platformWeights[p] ?: 0.0) + weight }
      languages.forEach { l -> languageWeights[l] = (languageWeights[l] ?: 0.0) + weight * 0.7 }
      typeWeights[mediaType] = (typeWeights[mediaType] ?: 0.0) + weight * 0.8
      year?.let { y ->
        val b = yearBucket(y)
        eraWeights[b] = (eraWeights[b] ?: 0.0) + weight * 0.25
      }
    }

    data.ratings.values.forEach { entry ->
      val w = starsToWeight(entry.stars) * recencyDecay(entry.timestampMs, nowMs)
      applySignal(entry.genres, entry.platforms, entry.languages, entry.mediaType, entry.year, w)
    }

    data.watchlist.values.forEach { item ->
      if (item.id !in data.ratings) {
        applySignal(item.genres, item.platforms, item.languages, item.mediaType, item.year, 0.85)
      }
    }

    data.signals.forEach { sig ->
      val w = sig.weight * recencyDecay(sig.timestampMs, nowMs)
      applySignal(sig.genres, sig.platforms, sig.languages, sig.mediaType, null, w)
    }

    return TasteWeights(genreWeights, platformWeights, languageWeights, typeWeights, eraWeights)
  }

  private fun yearBucket(year: Int): String =
    when {
      year >= 2024 -> "Recent"
      year >= 2018 -> "Modern"
      year >= 2005 -> "2000s-2010s"
      else -> "Classic"
    }

  private data class TasteWeights(
    val genreWeights: Map<String, Double>,
    val platformWeights: Map<String, Double>,
    val languageWeights: Map<String, Double>,
    val typeWeights: Map<MediaType, Double>,
    val eraWeights: Map<String, Double>,
  )

  private data class ScoredCandidate(
    val item: MediaItem,
    val rawScore: Double,
    val matchPercent: Int?,
    val reason: String,
  )
}
