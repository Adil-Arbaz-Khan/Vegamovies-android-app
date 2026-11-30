package com.example.vegamovies.data.taste

import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TasteRecommendationEngineTest {

  private fun sampleItem(
    id: Long,
    title: String,
    genres: List<String>,
    type: MediaType = MediaType.MOVIE,
    imdb: Double = 7.0,
    platforms: List<String> = emptyList(),
  ) =
    MediaItem(
      id = id,
      title = title,
      rawTitle = title,
      year = 2026,
      posterUrl = "https://example.com/$id.jpg",
      postUrl = "https://vegamovies.latino/$id/",
      publishedAt = "2026-11-30T10:00:00",
      modifiedAt = "2026-11-30T10:00:00",
      imdbRating = imdb,
      genres = genres,
      platforms = platforms,
      languages = listOf("Hindi", "English"),
      qualities = listOf("1080p"),
      mediaType = type,
      isNewRelease = true,
    )

  @Test
  fun highRatingsBoostMatchingGenresAndSuppressDislikedItems() {
    val now = 1_700_000_000_000L
    val taste =
      UserTasteData(
        ratings =
          mapOf(
            1L to
              UserRatingEntry(
                movieId = 1L,
                title = "Rated Sci-Fi",
                stars = 5,
                genres = listOf("Sci-Fi", "Action"),
                platforms = listOf("Netflix"),
                languages = listOf("Hindi", "English"),
                mediaType = MediaType.MOVIE,
                year = 2026,
                timestampMs = now,
              ),
            2L to
              UserRatingEntry(
                movieId = 2L,
                title = "Hated RomCom",
                stars = 1,
                genres = listOf("Romance", "Comedy"),
                platforms = emptyList(),
                languages = listOf("English"),
                mediaType = MediaType.MOVIE,
                year = 2024,
                timestampMs = now,
              ),
          )
      )

    val sciFiCandidate = sampleItem(10L, "Cyber Odyssey", listOf("Sci-Fi", "Action"), platforms = listOf("Netflix"))
    val romComCandidate = sampleItem(11L, "Love Actually 2", listOf("Romance", "Comedy"))
    val hatedItem = sampleItem(2L, "Hated RomCom", listOf("Romance", "Comedy"))

    val recs =
      TasteRecommendationEngine.recommend(
        candidates = listOf(romComCandidate, hatedItem, sciFiCandidate),
        data = taste,
        nowMs = now,
      )

    assertFalse(recs.any { it.item.id == 2L })
    assertEquals(10L, recs.first().item.id)
    assertTrue((recs.first().matchPercent ?: 0) > (recs.last().matchPercent ?: 0))
    assertTrue(recs.first().reason.contains("Sci-Fi") || recs.first().reason.contains("Action"))
  }
}
