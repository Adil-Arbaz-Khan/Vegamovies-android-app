package com.example.vegamovies.data.parser

import com.example.vegamovies.data.config.SiteConfig
import com.example.vegamovies.data.model.MediaSource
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

  @Test
  fun parsesRogmoviesBollywoodPostWithNamespacedIdAndHindiDefault() {
    val dto =
      WpPostDto(
        id = 196402L,
        date = "2026-11-30T15:26:14",
        link = "${SiteConfig.ROGMOVIES_BASE_URL}/download-melbourne-mates/",
        title = WpRenderedText("Download Melbourne Mates (Hindi) – Season 1 | NETFLiX-Series 480p 720p 1080p"),
        content =
          WpRenderedText(
            """
            <p><a href="${SiteConfig.ROGMOVIES_BASE_URL}/category/bollywood/">Bollywood</a></p>
            <h4>Melbourne Mates S01 720p [1.4GB]</h4>
            <p><a href="https://nexdrive.beer/genxfm784776523578/">Download Now</a></p>
            """.trimIndent()
          ),
        categories = listOf(SiteConfig.ROGMOVIES_CAT_BOLLYWOOD),
        classList = listOf("category-bollywood", "category-netflix"),
        fifuImageUrl = "https://image.tmdb.org/t/p/original/nk6rU7Nn0UjEsioAV8zh2O5MGgY.jpg",
      )

    val item = VegaPostParser.toMediaItem(dto, source = MediaSource.ROGMOVIES)
    assertEquals(1_000_196_402L, item.id)
    assertEquals(MediaSource.ROGMOVIES, item.source)
    assertTrue("Hindi" in item.languages)
    assertTrue("Bollywood" in item.platforms)
    assertEquals(1, item.downloadGroups.size)
  }

  @Test
  fun parsesGokuHtmlFeedSitemapAndPostEnrichment() {
    val archiveHtml =
      """
      <article id="post-4297" class="post-4297 post category-action category-animation category-hindi category-anime-series">
        <div class="inside-article">
          <div class="post-image">
            <a href="https://gokuhd.my/a-wild-last-boss-appeared-season-1-2-hindi-dubbed-web-dl-1080p-720p/">
              <div class="poster-image-wrap">
                <img src="https://gokuhd.my/wp-content/uploads/2026/01/A-Wild-Last-Boss-Appeared.jpg" />
                <div class="imdb-badge"><span class="imdb-score">7.0</span></div>
              </div>
            </a>
          </div>
          <h2 class="entry-title"><a href="https://gokuhd.my/a-wild-last-boss-appeared-season-1-2-hindi-dubbed-web-dl-1080p-720p/">A Wild Last Boss Appeared! (Season 1 – 2) Hindi Dubbed 1080p 720p</a></h2>
        </div>
      </article>
      """.trimIndent()

    val feed = VegaPostParser.parseGokuHtmlFeed(archiveHtml, isNew = true)
    assertEquals(1, feed.size)
    val baseItem = feed.first()
    assertEquals(2_000_004_297L, baseItem.id)
    assertEquals(MediaSource.GOKUHD, baseItem.source)
    assertEquals(MediaType.ANIME, baseItem.mediaType)
    assertEquals(7.0, baseItem.imdbRating ?: 0.0, 0.01)

    val postHtml =
      """
      <article class="single-entry-body">
        <p>The last boss of a great battle with heroes returns 200 years after her defeat to explore the changed world.</p>
        <img src="https://imgbb.fit/ib/sample1.jpg">
        <h4>Download A Wild Last Boss Appeared! S02 {Hindi-Japanese} 1080p [350MB/E]</h4>
        <p><center><a href="https://nexdrive.beer/genxfm784776519405/">Source 1</a></center></p>
      </article>
      """.trimIndent()

    val enriched = VegaPostParser.enrichGokuPostHtml(baseItem, postHtml)
    assertTrue(enriched.synopsis.contains("200 years"))
    assertEquals(1, enriched.downloadGroups.size)
    assertEquals("https://nexdrive.beer/genxfm784776519405/", enriched.downloadGroups.first().links.first().url)

    val sitemapXml =
      """
      <urlset>
        <url><loc>https://gokuhd.my/</loc></url>
        <url>
          <loc>https://gokuhd.my/solo-leveling-season-1-hindi-dubbed-1080p/</loc>
          <lastmod>2026-11-29T22:41:49+00:00</lastmod>
          <image:image><image:loc>https://gokuhd.my/wp-content/uploads/solo.jpg</image:loc></image:image>
        </url>
      </urlset>
      """.trimIndent()
    val sitemapItems = VegaPostParser.parseGokuSitemapXml(sitemapXml)
    assertEquals(1, sitemapItems.size)
    assertEquals("Solo Leveling", sitemapItems.first().title)
    assertEquals(MediaSource.GOKUHD, sitemapItems.first().source)
  }
}
