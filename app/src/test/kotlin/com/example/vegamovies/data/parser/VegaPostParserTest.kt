package com.example.vegamovies.data.parser

import com.example.vegamovies.data.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VegaPostParserTest {

  @Test
  fun parsesMoviePostWithWatchOnlineAndDownloadGroups() {
    val dto =
      WpPostDto(
        id = 265555L,
        date = "2026-11-30T12:05:47",
        modified = "2026-11-30T12:06:30",
        link = "https://vegamovies.latino/download-street-fighter-2026/",
        title =
          WpRenderedText(
            "Download Street Fighter (2026) WEB-DL Dual Audio {Hindi-English} 480p [450MB] | 720p [1.2GB] | 1080p [2.7GB]"
          ),
        content =
          WpRenderedText(
            """
            <p><a href="https://www.imdb.com/title/tt27419420/">IMDb Rating:- 6.1/10</a></p>
            <h3>Movie-SYNOPSIS/PLOT:</h3>
            <p>Street Fighters Ryu and Ken reunite when Chun-Li recruits them for the World Warrior Tournament.</p>
            <p><img src="https://imgbb.fit/ib/shot1.jpg" /></p>
            <h5>Street Fighter (2026) – Watch Free Online</h5>
            <p><a href="https://playdrive.vip/e/AQGiYxwACUuU5A">Watch Online</a></p>
            <hr>
            <h5>Street Fighter (2026) {Hindi-English} 480p WEB-DL x264 [450MB]</h5>
            <p><a href="https://nexdrive.beer/genxfm784776522937/"><button>Download Now</button></a></p>
            <h5>Street Fighter (2026) {Hindi-English} 1080p WEB-DL x264 [2.7GB]</h5>
            <p><a href="https://nexdrive.beer/genxfm784776522939/"><button>Download Now</button></a></p>
            """.trimIndent()
          ),
        categories = listOf(227, 11, 23, 57),
        classList = listOf("category-dual-audio-movies", "category-action", "category-drama", "category-1080p", "category-720p", "category-480p"),
        fifuImageUrl = "https://image.tmdb.org/t/p/original/1r8IbJqmctfcAEw8KMmHhE63fA9.jpg",
      )

    val item = VegaPostParser.toMediaItem(dto, isNew = true)

    assertEquals("Street Fighter", item.title)
    assertEquals(2026, item.year)
    assertEquals(MediaType.MOVIE, item.mediaType)
    assertEquals("https://image.tmdb.org/t/p/w500/1r8IbJqmctfcAEw8KMmHhE63fA9.jpg", item.posterUrl)
    assertEquals(6.1, item.imdbRating ?: 0.0, 0.01)
    assertEquals("https://playdrive.vip/e/AQGiYxwACUuU5A", item.watchOnlineUrl)
    assertEquals(2, item.downloadGroups.size)
    assertEquals("480P", item.downloadGroups[0].qualityBadge)
    assertEquals("450MB", item.downloadGroups[0].sizeBadge)
    assertEquals("1080P", item.downloadGroups[1].qualityBadge)
    assertEquals("2.7GB", item.downloadGroups[1].sizeBadge)
    assertTrue(item.genres.containsAll(listOf("Action", "Drama")))
    assertTrue(item.isNewRelease)
    assertTrue(item.isDualAudio)
  }

  @Test
  fun extractsMirrorsAndFiltersTrackers() {
    val html =
      """
      <a href="//gm.irruptbutment.com/ad.js">Ad</a>
      <a href="https://fastdl.beer/embed.php?download=abc">FastDL</a>
      <a href="https://vcloud.my/xpl8dh8fn51xz7f">V-Cloud</a>
      <a href="https://one.vegadrive.app/s/UlAaBDboN6nb">VegaDrive</a>
      """.trimIndent()

    val mirrors = VegaPostParser.extractMirrorsFromHtml(html)
    assertEquals(3, mirrors.size)
    assertEquals("FastDL", mirrors[0].label)
    assertEquals("vcloud.my", mirrors[1].host)
    assertFalse(mirrors.any { it.url.contains("irruptbutment") })
  }

  @Test
  fun rejectsMalformedFifuUrlAndFallsBackToEmbeddedMedia() {
    val dto =
      WpPostDto(
        id = 265035L,
        link = "https://vegamovies.latino/guarding-stars/",
        title = WpRenderedText("Download Guarding Stars (2026) Netflix WEB-DL"),
        content = WpRenderedText("<p>Synopsis here for Guarding Stars movie.</p>"),
        fifuImageUrl = "http://Guarding%20Stars",
        embedded =
          WpEmbeddedDto(
            featuredMedia =
              listOf(
                WpMediaDto(
                  sourceUrl = "https://image.tmdb.org/t/p/w500/wWNizZ4IcSld3xXH1WEXziJiNJN.jpg"
                )
              )
          ),
      )

    val item = VegaPostParser.toMediaItem(dto)
    assertEquals("https://image.tmdb.org/t/p/w500/wWNizZ4IcSld3xXH1WEXziJiNJN.jpg", item.posterUrl)
  }

  @Test
  fun stripsWatchPrefixFromTitle() {
    assertEquals(
      "Lucifer",
      VegaPostParser.extractCleanTitle("Watch Lucifer (Season 1 – 5) {Hindi-English} NETFLiX TV-Series Online HD"),
    )
  }
}
