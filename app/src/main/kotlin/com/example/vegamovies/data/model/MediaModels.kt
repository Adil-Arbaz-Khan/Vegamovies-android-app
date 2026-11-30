package com.example.vegamovies.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class MediaType {
  MOVIE,
  SERIES,
  ANIME,
}

@Immutable
@Serializable
data class DownloadLink(
  val label: String,
  val url: String,
  val isDirectMirror: Boolean = false,
)

@Immutable
@Serializable
data class DownloadGroup(
  val heading: String,
  val qualityBadge: String,
  val sizeBadge: String? = null,
  val links: List<DownloadLink>,
)

@Immutable
@Serializable
data class ResolvedMirror(
  val label: String,
  val url: String,
  val host: String,
)

@Immutable
@Serializable
data class MediaItem(
  val id: Long,
  val title: String,
  val rawTitle: String,
  val year: Int? = null,
  val posterUrl: String,
  val fallbackPosterUrl: String? = null,
  val backdropUrl: String? = null,
  val postUrl: String,
  val publishedAt: String,
  val modifiedAt: String,
  val imdbRating: Double? = null,
  val imdbUrl: String? = null,
  val synopsis: String = "",
  val languages: List<String> = emptyList(),
  val qualities: List<String> = emptyList(),
  val genres: List<String> = emptyList(),
  val platforms: List<String> = emptyList(),
  val mediaType: MediaType = MediaType.MOVIE,
  val seasonInfo: String? = null,
  val sizeSummary: String? = null,
  val screenshots: List<String> = emptyList(),
  val watchOnlineUrl: String? = null,
  val downloadGroups: List<DownloadGroup> = emptyList(),
  val categoryIds: List<Int> = emptyList(),
  val isNewRelease: Boolean = false,
) {
  val primaryQuality: String
    get() =
      when {
        qualities.any { it.contains("4K", ignoreCase = true) || it.contains("2160") } -> "4K"
        qualities.any { it.contains("1080") } -> "1080p"
        qualities.any { it.contains("720") } -> "720p"
        qualities.any { it.contains("480") } -> "480p"
        else -> "HD"
      }

  val isDualAudio: Boolean
    get() = languages.size >= 2 || rawTitle.contains("Dual Audio", ignoreCase = true)
}

@Immutable
@Serializable
data class CachedCatalog(
  val latestSyncEpochMs: Long = 0L,
  val latestPublishedIso: String = "",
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
)

@Immutable
data class VegaSectionSpec(
  val title: String,
  val categoryId: Int? = null,
  val searchQuery: String? = null,
)

object VegaCategories {
  const val TRENDING = 28
  const val DUAL_AUDIO_MOVIES = 227
  const val DUAL_AUDIO_SERIES = 273
  const val ANIME_SERIES = 5049
  const val NETFLIX = 327
  const val AMAZON_PRIME = 932
  const val APPLE_TV = 11274
  const val KOREAN_SERIES = 26531
  const val CHINESE_SERIES = 27491
  const val HINDI_DUBBED = 3834
  const val JIOHOTSTAR = 29978
  const val TURKISH_SERIES = 22383
  const val HBO = 11952
  const val DISCOVERY = 26774
  const val MINITV = 26634
  const val WWE_SHOW = 23804
  const val ULTRA_HD_4K = 26469
  const val FPS_60 = 27523

  const val ACTION = 11
  const val ADVENTURE = 12
  const val COMEDY = 13
  const val CRIME = 58
  const val DRAMA = 23
  const val FANTASY = 15
  const val THRILLER = 50
  const val HORROR = 112
  const val MYSTERY = 229
  const val SCI_FI = 157
  const val ROMANCE = 27
  const val ANIMATION = 276

  val genreToCategoryId: Map<String, Int> =
    mapOf(
      "Action" to ACTION,
      "Adventure" to ADVENTURE,
      "Comedy" to COMEDY,
      "Crime" to CRIME,
      "Drama" to DRAMA,
      "Fantasy" to FANTASY,
      "Thriller" to THRILLER,
      "Horror" to HORROR,
      "Mystery" to MYSTERY,
      "Sci-Fi" to SCI_FI,
      "Romance" to ROMANCE,
      "Animation" to ANIMATION,
      "Anime" to ANIME_SERIES,
      "Netflix" to NETFLIX,
      "Amazon Prime" to AMAZON_PRIME,
      "Apple TV+" to APPLE_TV,
      "K-Drama" to KOREAN_SERIES,
      "C-Drama" to CHINESE_SERIES,
    )

  /** All Vegamovies website sections (explicitly excluding xprimehub). */
  val allSections: List<VegaSectionSpec> =
    listOf(
      VegaSectionSpec("K-Drama", categoryId = KOREAN_SERIES),
      VegaSectionSpec("C-Drama", categoryId = CHINESE_SERIES),
      VegaSectionSpec("Netflix", categoryId = NETFLIX),
      VegaSectionSpec("Amazon Prime", categoryId = AMAZON_PRIME),
      VegaSectionSpec("Bollywood", categoryId = HINDI_DUBBED),
      VegaSectionSpec("Anime", categoryId = ANIME_SERIES),
      VegaSectionSpec("Disney+ / Hotstar", categoryId = JIOHOTSTAR),
      VegaSectionSpec("Apple TV+", categoryId = APPLE_TV),
      VegaSectionSpec("Dual Audio", categoryId = DUAL_AUDIO_MOVIES),
      VegaSectionSpec("Web Series", categoryId = DUAL_AUDIO_SERIES),
      VegaSectionSpec("Turkish", categoryId = TURKISH_SERIES),
      VegaSectionSpec("HBO", categoryId = HBO),
      VegaSectionSpec("miniTV", categoryId = MINITV),
      VegaSectionSpec("Discovery+", categoryId = DISCOVERY),
      VegaSectionSpec("WWE Shows", categoryId = WWE_SHOW),
      VegaSectionSpec("4K UHD", categoryId = ULTRA_HD_4K),
      VegaSectionSpec("60FPS", categoryId = FPS_60),
      VegaSectionSpec("Action", categoryId = ACTION),
      VegaSectionSpec("Sci-Fi", categoryId = SCI_FI),
      VegaSectionSpec("Thriller", categoryId = THRILLER),
      VegaSectionSpec("Horror", categoryId = HORROR),
      VegaSectionSpec("Comedy", categoryId = COMEDY),
      VegaSectionSpec("Romance", categoryId = ROMANCE),
      VegaSectionSpec("Drama", categoryId = DRAMA),
    )
}
