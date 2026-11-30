package com.example.vegamovies.data.parser

import com.example.vegamovies.data.config.SiteConfig
import com.example.vegamovies.data.model.DownloadGroup
import com.example.vegamovies.data.model.DownloadLink
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaSource
import com.example.vegamovies.data.model.MediaType
import com.example.vegamovies.data.model.ResolvedMirror
import com.example.vegamovies.data.model.VegaCategories
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WpRenderedText(val rendered: String = "")

@Serializable
data class WpMediaSize(
  @SerialName("source_url") val sourceUrl: String? = null,
)

@Serializable
data class WpMediaSizes(
  @SerialName("medium_large") val mediumLarge: WpMediaSize? = null,
  val medium: WpMediaSize? = null,
  val full: WpMediaSize? = null,
)

@Serializable
data class WpMediaDetails(
  val sizes: WpMediaSizes? = null,
)

@Serializable
data class WpMediaDto(
  @SerialName("source_url") val sourceUrl: String? = null,
  @SerialName("media_details") val mediaDetails: WpMediaDetails? = null,
)

@Serializable
data class WpEmbeddedDto(
  @SerialName("wp:featuredmedia") val featuredMedia: List<WpMediaDto> = emptyList(),
)

@Serializable
data class WpPostDto(
  val id: Long,
  val date: String = "",
  val modified: String = "",
  val slug: String = "",
  val link: String = "",
  val title: WpRenderedText = WpRenderedText(),
  val content: WpRenderedText = WpRenderedText(),
  val excerpt: WpRenderedText = WpRenderedText(),
  val categories: List<Int> = emptyList(),
  @SerialName("class_list") val classList: List<String> = emptyList(),
  @SerialName("fifu_image_url") val fifuImageUrl: String? = null,
  @SerialName("_embedded") val embedded: WpEmbeddedDto? = null,
)

object VegaPostParser {

  private val KNOWN_GENRES =
    listOf(
      "action" to "Action",
      "adventure" to "Adventure",
      "animation" to "Animation",
      "biography" to "Biography",
      "comedy" to "Comedy",
      "crime" to "Crime",
      "dark-fantasy" to "Dark Fantasy",
      "documentary" to "Documentary",
      "drama" to "Drama",
      "family" to "Family",
      "fantasy" to "Fantasy",
      "historical" to "Historical",
      "history" to "History",
      "horror" to "Horror",
      "isekai" to "Isekai",
      "magic" to "Magic",
      "mystery" to "Mystery",
      "psychological" to "Psychological",
      "romance" to "Romance",
      "sci-fi" to "Sci-Fi",
      "slice-of-life" to "Slice of Life",
      "sport" to "Sport",
      "sports" to "Sports",
      "thriller" to "Thriller",
      "war" to "War",
    )

  private val PLATFORM_SLUGS =
    listOf(
      "netflix" to "Netflix",
      "amazon-prime-video" to "Amazon Prime",
      "apple-tv" to "Apple TV+",
      "korean-series" to "K-Drama",
      "disney" to "Disney+",
      "anime-series" to "Anime",
      "bollywood" to "Bollywood",
    )

  private val QUALITY_REGEX = Regex("""(2160p|4K|1080p|720p|480p|60FPS)""", RegexOption.IGNORE_CASE)
  private val YEAR_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")
  private val SEASON_REGEX =
    Regex("""(\(Season\s+[^)]+\)|\{S\d+E[^}]+\}|\[S\d+\s*E\d+[^\]]*\]|Season\s+\d+(?:\s*[–-]\s*\d+)?)""", RegexOption.IGNORE_CASE)
  private val IMDB_RATING_REGEX = Regex("""IMDb\s*Rating\s*[:-]*\s*([0-9]+(?:\.[0-9]+)?)\s*/\s*10""", RegexOption.IGNORE_CASE)
  private val IMDB_URL_REGEX = Regex("""href=["'](https?://(?:www\.)?imdb\.com/title/[^"']+)["']""", RegexOption.IGNORE_CASE)
  private val SIZE_REGEX = Regex("""\[([0-9.]+\s*(?:MB|GB)(?:/E)?)\]""", RegexOption.IGNORE_CASE)
  private val IMG_REGEX = Regex("""<img[^>]+(?:src|data-src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
  private val ANCHOR_REGEX = Regex("""<a[^>]+href=["']([^"']+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val BLOCK_TAG_REGEX = Regex("""<(h[1-6]|p|hr)[^>]*>(.*?)</\1>|<hr\s*/?>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
  private val SYNOPSIS_REGEX =
    Regex("""(?:Movie|Series|Anime)-?SYNOPSIS/PLOT\s*:\s*</[^>]+>.*?<p[^>]*>(.*?)</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val LANGUAGE_LINE_REGEX = Regex("""Language\s*:\s*</[^>]+>\s*(?:<[^>]+>)*([^<\n]+)""", RegexOption.IGNORE_CASE)

  // GokuHD GeneratePress HTML archive card & XML sitemap regexes
  private val GOKU_ARTICLE_REGEX =
    Regex(
      """<article\s+id=["']post-(\d+)["'][^>]*class=["']([^"']+)["'][^>]*>([\s\S]*?)</article>""",
      RegexOption.IGNORE_CASE,
    )
  private val GOKU_HEADLINE_REGEX =
    Regex(
      """<h2[^>]*class=["'][^"']*entry-title[^"']*["'][^>]*>.*?<a[^>]+href=["']([^"']+)["'][^>]*>([\s\S]*?)</a>""",
      setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
  private val GOKU_IMDB_BADGE_REGEX = Regex("""class=["']imdb-score["'][^>]*>\s*([0-9]+(?:\.[0-9]+)?)\s*<""", RegexOption.IGNORE_CASE)
  private val GOKU_SINGLE_ARTICLE_REGEX =
    Regex("""<article[^>]*class=["'][^"']*single-entry-body[^"']*["'][^>]*>([\s\S]*?)</article>""", RegexOption.IGNORE_CASE)
  private val SITEMAP_URL_BLOCK_REGEX = Regex("""<url>([\s\S]*?)</url>""", RegexOption.IGNORE_CASE)
  private val SITEMAP_LOC_REGEX = Regex("""<loc>\s*([^<\s]+)\s*</loc>""", RegexOption.IGNORE_CASE)
  private val SITEMAP_LASTMOD_REGEX = Regex("""<lastmod>\s*([^<\s]+)\s*</lastmod>""", RegexOption.IGNORE_CASE)
  private val SITEMAP_IMAGE_LOC_REGEX = Regex("""<image:loc>\s*([^<\s]+)\s*</image:loc>""", RegexOption.IGNORE_CASE)
  private val SITEMAP_INDEX_LOC_REGEX = Regex("""<sitemap>[\s\S]*?<loc>\s*([^<\s]+)\s*</loc>[\s\S]*?</sitemap>""", RegexOption.IGNORE_CASE)

  fun toMediaItem(
    dto: WpPostDto,
    isNew: Boolean = false,
    source: MediaSource = MediaSource.VEGAMOVIES,
  ): MediaItem {
    val rawTitle = decodeHtml(dto.title.rendered).trim()
    val html = dto.content.rendered
    val cleanTitle = extractCleanTitle(rawTitle)
    val year = extractYear(rawTitle, html)
    val seasonInfo = SEASON_REGEX.find(rawTitle)?.value?.trim('(', ')', '{', '}', '[', ']')?.trim()

    val slugs = dto.classList.map { it.removePrefix("category-").lowercase() }
    val genres = extractGenres(slugs, html)
    val platforms =
      extractPlatforms(slugs, rawTitle, dto.categories).let { base ->
        if (source == MediaSource.ROGMOVIES && "Bollywood" !in base) (base + "Bollywood")
        else if (source == MediaSource.GOKUHD && "Anime" !in base) (base + "Anime")
        else base
      }
    val qualities = extractQualities(slugs, rawTitle)
    val languages =
      extractLanguages(rawTitle, html, slugs).let { found ->
        if (source == MediaSource.ROGMOVIES && found.isEmpty()) listOf("Hindi") else found
      }
    val mediaType =
      if (source == MediaSource.GOKUHD) MediaType.ANIME
      else inferMediaType(slugs, dto.categories, rawTitle, seasonInfo)

    val imdbRating = IMDB_RATING_REGEX.find(stripTags(html))?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    val imdbUrl = IMDB_URL_REGEX.find(html)?.groupValues?.getOrNull(1)

    val screenshots = extractScreenshots(html)
    val embeddedMedia = dto.embedded?.featuredMedia?.firstOrNull()
    val embeddedUrl =
      listOfNotNull(
        embeddedMedia?.mediaDetails?.sizes?.mediumLarge?.sourceUrl,
        embeddedMedia?.sourceUrl,
        embeddedMedia?.mediaDetails?.sizes?.medium?.sourceUrl,
      ).firstOrNull { isValidImageUrl(it) }

    val posterCandidates =
      listOfNotNull(
        dto.fifuImageUrl?.takeIf { isValidImageUrl(it) }?.let { normalizeImageUrl(it, preferWidth = "w500") },
        embeddedUrl?.let { normalizeImageUrl(it, preferWidth = "w500") },
        screenshots.firstOrNull()?.let { normalizeImageUrl(it, preferWidth = "w500") },
      ).distinct()

    val poster = posterCandidates.firstOrNull() ?: ""
    val fallbackPoster = posterCandidates.getOrNull(1) ?: screenshots.firstOrNull { it != poster }

    val backdropRaw =
      dto.fifuImageUrl?.takeIf { isValidImageUrl(it) }?.let { normalizeImageUrl(it, preferWidth = "w780") }
        ?: embeddedUrl?.let { normalizeImageUrl(it, preferWidth = "w780") }
        ?: poster.takeIf { it.isNotBlank() }

    val synopsis = extractSynopsis(html, dto.excerpt.rendered)
    val (watchOnlineUrl, downloadGroups) = extractLinks(html)
    val sizeSummary = SIZE_REGEX.findAll(rawTitle).map { it.groupValues[1] }.distinct().joinToString(" • ").ifBlank { null }

    return MediaItem(
      id = SiteConfig.compositeId(source, dto.id),
      title = cleanTitle,
      rawTitle = rawTitle,
      year = year,
      posterUrl = poster,
      fallbackPosterUrl = fallbackPoster,
      backdropUrl = backdropRaw,
      postUrl = dto.link,
      publishedAt = dto.date,
      modifiedAt = dto.modified,
      imdbRating = imdbRating,
      imdbUrl = imdbUrl,
      synopsis = synopsis,
      languages = languages,
      qualities = qualities,
      genres = genres,
      platforms = platforms,
      mediaType = mediaType,
      source = source,
      seasonInfo = seasonInfo,
      sizeSummary = sizeSummary,
      screenshots = screenshots,
      watchOnlineUrl = watchOnlineUrl,
      downloadGroups = downloadGroups,
      categoryIds = dto.categories,
      isNewRelease = isNew,
    )
  }

  /** Parses GokuHD HTML archive pages (`/`, `/page/N/`, `/series/`, `/movies/`, `/trending/`). */
  fun parseGokuHtmlFeed(html: String, isNew: Boolean = false): List<MediaItem> {
    val items = mutableListOf<MediaItem>()
    for (match in GOKU_ARTICLE_REGEX.findAll(html)) {
      val wpId = match.groupValues[1].toLongOrNull() ?: continue
      val classAttr = match.groupValues[2]
      val body = match.groupValues[3]

      val headMatch = GOKU_HEADLINE_REGEX.find(body) ?: continue
      val postUrl = headMatch.groupValues[1].trim()
      val rawTitle = decodeHtml(stripTags(headMatch.groupValues[2])).trim()
      if (rawTitle.isBlank() || postUrl.isBlank()) continue

      val posterRaw =
        IMG_REGEX.find(body)?.groupValues?.getOrNull(1)?.takeIf { isValidImageUrl(it) }
          ?.let { normalizeImageUrl(it, preferWidth = "w500") }
          ?: ""
      val imdbRating = GOKU_IMDB_BADGE_REGEX.find(body)?.groupValues?.getOrNull(1)?.toDoubleOrNull()

      val slugs =
        classAttr
          .split(' ')
          .asSequence()
          .filter { it.startsWith("category-") }
          .map { it.removePrefix("category-").lowercase() }
          .toList()

      val cleanTitle = extractCleanTitle(rawTitle)
      val seasonInfo = SEASON_REGEX.find(rawTitle)?.value?.trim('(', ')', '{', '}', '[', ']')?.trim()
      val year = extractYear(rawTitle, "")
      val genres = extractGenres(slugs, "")
      val qualities = extractQualities(slugs, rawTitle)
      val languages = extractLanguages(rawTitle, "", slugs).ifEmpty { listOf("Hindi", "Japanese") }
      val mediaType =
        if ("movies" in slugs || "hindi-dubbed-movies" in slugs || "anime-movies" in slugs) {
          MediaType.MOVIE
        } else {
          MediaType.ANIME
        }

      items.add(
        MediaItem(
          id = SiteConfig.compositeId(MediaSource.GOKUHD, wpId),
          title = cleanTitle,
          rawTitle = rawTitle,
          year = year,
          posterUrl = posterRaw,
          backdropUrl = posterRaw.ifBlank { null },
          postUrl = postUrl,
          publishedAt = "",
          modifiedAt = "",
          imdbRating = imdbRating,
          languages = languages,
          qualities = qualities,
          genres = genres,
          platforms = listOf("Anime"),
          mediaType = mediaType,
          source = MediaSource.GOKUHD,
          seasonInfo = seasonInfo,
          isNewRelease = isNew,
        )
      )
    }
    return items.distinctBy { it.postUrl.trimEnd('/').lowercase() }
  }

  /** Extracts child sitemap URLs from RankMath `sitemap_index.xml` (filtering post sitemaps). */
  fun parseSitemapIndexUrls(xml: String): List<String> =
    SITEMAP_INDEX_LOC_REGEX.findAll(xml)
      .map { it.groupValues[1].trim() }
      .filter { it.contains("post-sitemap", ignoreCase = true) }
      .distinct()
      .toList()

  /** Parses GokuHD RankMath `post-sitemap*.xml` into instant searchable anime cards. */
  fun parseGokuSitemapXml(xml: String): List<MediaItem> {
    val gokuRoot = SiteConfig.GOKUHD_BASE_URL.trimEnd('/').lowercase()
    val items = mutableListOf<MediaItem>()
    for (block in SITEMAP_URL_BLOCK_REGEX.findAll(xml)) {
      val inner = block.groupValues[1]
      val loc = SITEMAP_LOC_REGEX.find(inner)?.groupValues?.getOrNull(1)?.trim() ?: continue
      if (loc.trimEnd('/').lowercase() == gokuRoot) continue

      val lastmod = SITEMAP_LASTMOD_REGEX.find(inner)?.groupValues?.getOrNull(1)?.trim().orEmpty()
      val imageRaw = SITEMAP_IMAGE_LOC_REGEX.find(inner)?.groupValues?.getOrNull(1)?.trim().orEmpty()
      val poster = if (isValidImageUrl(imageRaw)) normalizeImageUrl(imageRaw, preferWidth = "w500") else ""

      val slug = loc.trimEnd('/').substringAfterLast('/').trim()
      if (slug.isBlank()) continue
      val humanRaw = slugToReadableTitle(slug)
      val cleanTitle = extractCleanTitle(humanRaw).ifBlank { humanRaw }
      val seasonInfo = SEASON_REGEX.find(humanRaw)?.value?.trim('(', ')', '{', '}', '[', ']')?.trim()
      val qualities = extractQualities(emptyList(), humanRaw)
      val languages = extractLanguages(humanRaw, "", emptyList()).ifEmpty { listOf("Hindi") }
      val year = extractYear(humanRaw, "") ?: YEAR_REGEX.find(lastmod)?.groupValues?.getOrNull(1)?.toIntOrNull()

      items.add(
        MediaItem(
          id = SiteConfig.stableSitemapId(loc),
          title = cleanTitle,
          rawTitle = humanRaw,
          year = year,
          posterUrl = poster,
          backdropUrl = poster.ifBlank { null },
          postUrl = loc,
          publishedAt = lastmod,
          modifiedAt = lastmod,
          languages = languages,
          qualities = qualities,
          platforms = listOf("Anime"),
          mediaType = MediaType.ANIME,
          source = MediaSource.GOKUHD,
          seasonInfo = seasonInfo,
        )
      )
    }
    return items
  }

  /** Enriches a shallow GokuHD feed or sitemap item with full download/watch links, synopsis, and screenshots. */
  fun enrichGokuPostHtml(item: MediaItem, html: String): MediaItem {
    val articleBody = GOKU_SINGLE_ARTICLE_REGEX.find(html)?.groupValues?.getOrNull(1) ?: html
    val (watchUrl, dlGroups) = extractLinks(articleBody)
    val screenshots = extractScreenshots(articleBody)
    val imdbRating = item.imdbRating ?: IMDB_RATING_REGEX.find(stripTags(articleBody))?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    val imdbUrl = item.imdbUrl ?: IMDB_URL_REGEX.find(articleBody)?.groupValues?.getOrNull(1)
    val extractedLanguages = extractLanguages(item.rawTitle, articleBody, emptyList())
    val extractedGenres = if (item.genres.isNotEmpty()) item.genres else extractGenres(emptyList(), articleBody)

    val synopsis =
      item.synopsis.ifBlank {
        extractGokuSynopsis(articleBody)
      }

    val bestPoster =
      item.posterUrl.ifBlank {
        IMG_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { isValidImageUrl(it) }?.let { normalizeImageUrl(it) } ?: ""
      }

    return item.copy(
      posterUrl = bestPoster,
      backdropUrl = item.backdropUrl ?: bestPoster.ifBlank { null },
      imdbRating = imdbRating,
      imdbUrl = imdbUrl,
      synopsis = synopsis,
      languages = extractedLanguages.ifEmpty { item.languages },
      genres = extractedGenres,
      screenshots = screenshots.ifEmpty { item.screenshots },
      watchOnlineUrl = watchUrl ?: item.watchOnlineUrl,
      downloadGroups = dlGroups.ifEmpty { item.downloadGroups },
    )
  }

  private fun extractGokuSynopsis(articleHtml: String): String {
    extractSynopsis(articleHtml, "").takeIf { it.isNotBlank() }?.let { return it }
    val pRegex = Regex("""<p[^>]*>(.*?)</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    for (m in pRegex.findAll(articleHtml)) {
      val clean = stripTags(m.groupValues[1]).trim()
      if (
        clean.length > 30 &&
          !clean.startsWith("Download ", ignoreCase = true) &&
          !clean.contains("Searching Keywords", ignoreCase = true) &&
          !clean.contains("Anime Info", ignoreCase = true) &&
          !clean.contains("DOWNLOAD", ignoreCase = false) &&
          !clean.contains("New Episodes Will Be Added", ignoreCase = true)
      ) {
        return clean
      }
    }
    return ""
  }

  private fun extractScreenshots(html: String): List<String> =
    IMG_REGEX.findAll(html)
      .map { normalizeImageUrl(it.groupValues[1], preferWidth = "w780") }
      .filter { url ->
        isValidImageUrl(url) &&
          !url.contains("favicon", ignoreCase = true) &&
          !url.contains("emoji", ignoreCase = true) &&
          !url.contains("s.w.org", ignoreCase = true)
      }
      .distinct()
      .take(6)
      .toList()

  private fun slugToReadableTitle(slug: String): String =
    slug
      .replace('-', ' ')
      .replace(Regex("""\bseason\s+(\d+)\s+(\d+)\b""", RegexOption.IGNORE_CASE)) { m ->
        "(Season ${m.groupValues[1]} - ${m.groupValues[2]})"
      }
      .replace(Regex("""\bseason\s+(\d+)\b""", RegexOption.IGNORE_CASE)) { m ->
        "(Season ${m.groupValues[1]})"
      }
      .split(' ')
      .filter { it.isNotBlank() }
      .joinToString(" ") { word ->
        when (word.lowercase()) {
          "480p", "720p", "1080p", "2160p", "4k", "web", "dl", "hd" ->
            if (word.equals("web", true) || word.equals("dl", true) || word.equals("hd", true)) word.uppercase() else word.lowercase()
          else -> word.replaceFirstChar { it.uppercase() }
        }
      }
      .replace("WEB DL", "WEB-DL")

  fun isValidImageUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val trimmed = url.trim()
    if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
      return false
    }
    val host = trimmed.substringAfter("://").substringBefore("/").substringBefore("?")
    if (host.isBlank() || !host.contains('.') || host.contains(' ') || host.contains("%20")) {
      return false
    }
    return true
  }

  fun normalizeImageUrl(url: String, preferWidth: String = "w500"): String {
    var out = url.trim()
    if (out.startsWith("http://", ignoreCase = true)) {
      out = "https://" + out.substring(7)
    }
    if (out.contains("image.tmdb.org/t/p/original/", ignoreCase = true)) {
      out = out.replace("/t/p/original/", "/t/p/$preferWidth/", ignoreCase = true)
    }
    return out
  }

  fun extractCleanTitle(rawTitle: String): String {
    var s = rawTitle
    s = s.replace(Regex("""^(?:Download|Watch(?:\s+Online)?)\s+""", RegexOption.IGNORE_CASE), "")
    val cutMarkers =
      listOf(
        Regex("""\s*\((?:19|20)\d{2}(?:[–-](?:19|20)\d{2})?\)"""),
        Regex("""\s*\(Season\s+""", RegexOption.IGNORE_CASE),
        Regex("""\s*\{S\d+E""", RegexOption.IGNORE_CASE),
        Regex("""\s*\[S\d+""", RegexOption.IGNORE_CASE),
        Regex("""\s*\((?:Hindi|English|Dual|Multi)[^)]*\)""", RegexOption.IGNORE_CASE),
        Regex("""\s+(?:Hindi|English|Japanese|Korean|Dual\s+Audio)\s+(?:Dubbed|Subbed)\b""", RegexOption.IGNORE_CASE),
        Regex("""\s+(?:WEB-DL|BluRay|HDRip|HDTC|PreDVDRip|WEBRip|Dual Audio)\b""", RegexOption.IGNORE_CASE),
        Regex("""\s+(?:480p|720p|1080p|2160p|4K)\b""", RegexOption.IGNORE_CASE),
      )
    var earliest = s.length
    for (marker in cutMarkers) {
      val match = marker.find(s)
      if (match != null && match.range.first in 2 until earliest) {
        earliest = match.range.first
      }
    }
    return s.substring(0, earliest).trim(' ', '-', ':', '|', '–')
  }

  private fun extractYear(rawTitle: String, html: String): Int? {
    YEAR_REGEX.find(rawTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    val releaseMatch = Regex("""Release Year:\s*(?:</[^>]+>\s*)*(\d{4})""", RegexOption.IGNORE_CASE).find(html)
    return releaseMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
  }

  private fun extractGenres(slugs: List<String>, html: String): List<String> {
    val fromSlugs = KNOWN_GENRES.filter { (slug, _) -> slug in slugs }.map { it.second }
    if (fromSlugs.isNotEmpty()) return fromSlugs.distinct()
    val plain = stripTags(html)
    return KNOWN_GENRES.filter { (_, label) -> plain.contains(label, ignoreCase = true) }.map { it.second }.distinct().take(4)
  }

  private fun extractPlatforms(slugs: List<String>, rawTitle: String, categoryIds: List<Int>): List<String> {
    val result = mutableListOf<String>()
    for ((slug, label) in PLATFORM_SLUGS) {
      if (slug in slugs) result.add(label)
    }
    if (VegaCategories.NETFLIX in categoryIds && "Netflix" !in result) result.add("Netflix")
    if (VegaCategories.AMAZON_PRIME in categoryIds && "Amazon Prime" !in result) result.add("Amazon Prime")
    if (VegaCategories.APPLE_TV in categoryIds && "Apple TV+" !in result) result.add("Apple TV+")
    if (VegaCategories.KOREAN_SERIES in categoryIds && "K-Drama" !in result) result.add("K-Drama")
    if (rawTitle.contains("Disney+", ignoreCase = true) && "Disney+" !in result) result.add("Disney+")
    return result.distinct()
  }

  private fun extractQualities(slugs: List<String>, rawTitle: String): List<String> {
    val found = mutableSetOf<String>()
    QUALITY_REGEX.findAll(rawTitle).forEach { m ->
      val q = m.value.uppercase()
      found.add(if (q == "2160P" || q == "4K") "4K" else m.value.lowercase().replace("fps", "FPS"))
    }
    if ("2160p" in slugs) found.add("4K")
    if ("1080p" in slugs) found.add("1080p")
    if ("720p" in slugs) found.add("720p")
    if ("480p" in slugs) found.add("480p")
    val order = listOf("4K", "1080p", "720p", "480p", "60FPS")
    return found.sortedBy { q -> order.indexOf(q).let { if (it == -1) 99 else it } }
  }

  private fun extractLanguages(rawTitle: String, html: String, slugs: List<String>): List<String> {
    val langs = mutableSetOf<String>()
    val searchSpace = "$rawTitle ${LANGUAGE_LINE_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()}"
    val known = listOf("Hindi", "English", "Japanese", "Korean", "Tamil", "Telugu", "Spanish", "Chinese", "Kannada", "Malayalam")
    for (lang in known) {
      if (searchSpace.contains(lang, ignoreCase = true) || lang.lowercase() in slugs) {
        langs.add(lang)
      }
    }
    if (langs.isEmpty() && ("dual-audio" in slugs || rawTitle.contains("Dual Audio", ignoreCase = true))) {
      langs.add("Hindi")
      langs.add("English")
    }
    return langs.toList()
  }

  private fun inferMediaType(
    slugs: List<String>,
    categoryIds: List<Int>,
    rawTitle: String,
    seasonInfo: String?,
  ): MediaType {
    if ("anime-series" in slugs || VegaCategories.ANIME_SERIES in categoryIds || rawTitle.contains("Anime", ignoreCase = true)) {
      return MediaType.ANIME
    }
    if (
      "dual-audio-series" in slugs ||
        "korean-series" in slugs ||
        VegaCategories.DUAL_AUDIO_SERIES in categoryIds ||
        seasonInfo != null ||
        rawTitle.contains("Season", ignoreCase = true) ||
        rawTitle.contains("WEB Series", ignoreCase = true)
    ) {
      return MediaType.SERIES
    }
    return MediaType.MOVIE
  }

  private fun extractSynopsis(html: String, excerptHtml: String): String {
    SYNOPSIS_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { raw ->
      val clean = stripTags(raw).trim()
      if (clean.length > 20) return clean
    }
    val plainExcerpt = stripTags(excerptHtml).replace("[…]", "...").trim()
    val idx = plainExcerpt.indexOf("At Vegamovies", ignoreCase = true)
    return if (idx > 25) plainExcerpt.substring(0, idx).trim() else plainExcerpt
  }

  private fun extractLinks(html: String): Pair<String?, List<DownloadGroup>> {
    var watchOnlineUrl: String? = null
    val groups = mutableListOf<DownloadGroup>()
    var pendingHeading: String? = null
    val siteHosts = SiteConfig.allBaseHosts()

    for (match in BLOCK_TAG_REGEX.findAll(html)) {
      val tag = match.groupValues[1].lowercase()
      val inner = match.groupValues[2]
      if (tag.isEmpty()) {
        pendingHeading = null
        continue
      }
      if (tag == "h3" || tag == "h4" || tag == "h5") {
        val text = stripTags(inner).trim()
        if (text.isNotBlank() && !text.contains("SYNOPSIS", ignoreCase = true) && !text.contains("Movie Info", ignoreCase = true)) {
          pendingHeading = text
        }
      } else if (tag == "p") {
        val anchors =
          ANCHOR_REGEX.findAll(inner)
            .map { a ->
              val url = a.groupValues[1].trim()
              val label = stripTags(a.groupValues[2]).trim().ifBlank { "Download" }
              url to label
            }
            .filter { (url, _) ->
              val lower = url.lowercase()
              url.startsWith("http") &&
                !lower.contains("imdb.com") &&
                !lower.contains("vglist.") &&
                !lower.contains("telegram.dog") &&
                siteHosts.none { lower.contains(it) }
            }
            .toList()

        if (anchors.isEmpty()) continue

        val watchAnchor =
          anchors.firstOrNull { (url, label) ->
            url.contains("playdrive", ignoreCase = true) || label.contains("Watch Online", ignoreCase = true)
          }
        if (watchAnchor != null && watchOnlineUrl == null) {
          watchOnlineUrl = watchAnchor.first
        }

        val dlAnchors = anchors.filter { it != watchAnchor }
        if (dlAnchors.isNotEmpty()) {
          val heading = pendingHeading ?: "Download Links"
          val qualityBadge = QUALITY_REGEX.find(heading)?.value?.uppercase()?.let { if (it == "2160P") "4K" else it } ?: "HD"
          val sizeBadge = SIZE_REGEX.find(heading)?.groupValues?.getOrNull(1)
          groups.add(
            DownloadGroup(
              heading = heading,
              qualityBadge = qualityBadge,
              sizeBadge = sizeBadge,
              links = dlAnchors.map { (u, l) -> DownloadLink(label = l, url = u) },
            )
          )
        }
      }
    }

    return watchOnlineUrl to groups
  }

  fun extractMirrorsFromHtml(html: String): List<ResolvedMirror> {
    val mirrors = mutableListOf<ResolvedMirror>()
    val seen = mutableSetOf<String>()
    for (match in ANCHOR_REGEX.findAll(html)) {
      val url = match.groupValues[1].trim()
      if (!url.startsWith("http") || url in seen) continue
      val lower = url.lowercase()
      if (
        lower.contains("gmpg.org") ||
          lower.contains("vglist.") ||
          lower.contains("fonts.g") ||
          lower.contains("googletagmanager") ||
          lower.contains("irruptbutment") ||
          lower.contains("abscloud.org") ||
          lower.contains("nexdrive.beer/genxfm")
      ) {
        continue
      }
      val isKnownHost =
        listOf("fastdl", "vcloud", "vegadrive", "filebee", "gdflix", "gdtot", "hubcloud", "skydrop", "transferit", "telegram", "hubdrive", "filepress")
          .any { lower.contains(it) }
      if (!isKnownHost) continue

      seen.add(url)
      val host =
        url.substringAfter("://").substringBefore("/").removePrefix("www.").removePrefix("one.")
      val rawLabel = stripTags(match.groupValues[2]).trim()
      val label = rawLabel.ifBlank { host.substringBefore(".").replaceFirstChar { it.uppercase() } }
      mirrors.add(ResolvedMirror(label = label, url = url, host = host))
    }
    return mirrors
  }

  fun stripTags(html: String): String =
    decodeHtml(HTML_TAG_REGEX.replace(html, " ")).replace(Regex("""\s+"""), " ").trim()

  fun decodeHtml(input: String): String {
    var s =
      input
        .replace("&amp;", "&")
        .replace("&#038;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&apos;", "'")
        .replace("&#8211;", "–")
        .replace("&#8212;", "—")
        .replace("&#8216;", "‘")
        .replace("&#8217;", "’")
        .replace("&#8220;", "“")
        .replace("&#8221;", "”")
        .replace("&#8230;", "…")
        .replace("&nbsp;", " ")
        .replace("&#x26a1;", "⚡")
    s =
      Regex("""&#(\d+);""").replace(s) { m ->
        val code = m.groupValues[1].toIntOrNull() ?: return@replace m.value
        if (code in 32..0x10FFFF) String(Character.toChars(code)) else ""
      }
    s =
      Regex("""&#x([0-9a-fA-F]+);""").replace(s) { m ->
        val code = m.groupValues[1].toIntOrNull(16) ?: return@replace m.value
        if (code in 32..0x10FFFF) String(Character.toChars(code)) else ""
      }
    return s
  }
}
