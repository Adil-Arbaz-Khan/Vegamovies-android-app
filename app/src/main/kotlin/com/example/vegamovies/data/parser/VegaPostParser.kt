package com.example.vegamovies.data.parser

import com.example.vegamovies.data.model.DownloadGroup
import com.example.vegamovies.data.model.DownloadLink
import com.example.vegamovies.data.model.MediaItem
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
      "documentary" to "Documentary",
      "drama" to "Drama",
      "family" to "Family",
      "fantasy" to "Fantasy",
      "history" to "History",
      "horror" to "Horror",
      "mystery" to "Mystery",
      "romance" to "Romance",
      "sci-fi" to "Sci-Fi",
      "sport" to "Sport",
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
    )

  private val QUALITY_REGEX = Regex("""(2160p|4K|1080p|720p|480p|60FPS)""", RegexOption.IGNORE_CASE)
  private val YEAR_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")
  private val SEASON_REGEX =
    Regex("""(\(Season\s+[^)]+\)|\{S\d+E[^}]+\}|\[S\d+\s*E\d+[^\]]*\]|Season\s+\d+(?:\s*[–-]\s*\d+)?)""", RegexOption.IGNORE_CASE)
  private val IMDB_RATING_REGEX = Regex("""IMDb\s*Rating\s*[:-]*\s*([0-9]+(?:\.[0-9]+)?)\s*/\s*10""", RegexOption.IGNORE_CASE)
  private val IMDB_URL_REGEX = Regex("""href="(https?://(?:www\.)?imdb\.com/title/[^"]+)"""", RegexOption.IGNORE_CASE)
  private val SIZE_REGEX = Regex("""\[([0-9.]+\s*(?:MB|GB)(?:/E)?)\]""", RegexOption.IGNORE_CASE)
  private val IMG_REGEX = Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
  private val ANCHOR_REGEX = Regex("""<a[^>]+href=["']([^"']+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val BLOCK_TAG_REGEX = Regex("""<(h[1-6]|p|hr)[^>]*>(.*?)</\1>|<hr\s*/?>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
  private val SYNOPSIS_REGEX =
    Regex("""(?:Movie|Series)-?SYNOPSIS/PLOT\s*:\s*</[^>]+>.*?<p[^>]*>(.*?)</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val LANGUAGE_LINE_REGEX = Regex("""Language\s*:\s*</[^>]+>\s*(?:<[^>]+>)*([^<\n]+)""", RegexOption.IGNORE_CASE)

  fun toMediaItem(dto: WpPostDto, isNew: Boolean = false): MediaItem {
    val rawTitle = decodeHtml(dto.title.rendered).trim()
    val html = dto.content.rendered
    val cleanTitle = extractCleanTitle(rawTitle)
    val year = extractYear(rawTitle, html)
    val seasonInfo = SEASON_REGEX.find(rawTitle)?.value?.trim('(', ')', '{', '}', '[', ']')?.trim()

    val slugs = dto.classList.map { it.removePrefix("category-").lowercase() }
    val genres = extractGenres(slugs, html)
    val platforms = extractPlatforms(slugs, rawTitle, dto.categories)
    val qualities = extractQualities(slugs, rawTitle)
    val languages = extractLanguages(rawTitle, html, slugs)
    val mediaType = inferMediaType(slugs, dto.categories, rawTitle, seasonInfo)

    val imdbRating = IMDB_RATING_REGEX.find(stripTags(html))?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    val imdbUrl = IMDB_URL_REGEX.find(html)?.groupValues?.getOrNull(1)

    val screenshots =
      IMG_REGEX.findAll(html)
        .map { normalizeImageUrl(it.groupValues[1], preferWidth = "w780") }
        .filter { url ->
          isValidImageUrl(url) &&
            !url.contains("favicon", ignoreCase = true) &&
            !url.contains("emoji", ignoreCase = true)
        }
        .distinct()
        .take(6)
        .toList()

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
      id = dto.id,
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
      seasonInfo = seasonInfo,
      sizeSummary = sizeSummary,
      screenshots = screenshots,
      watchOnlineUrl = watchOnlineUrl,
      downloadGroups = downloadGroups,
      categoryIds = dto.categories,
      isNewRelease = isNew,
    )
  }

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
    val releaseMatch = Regex("""Release Year:\s*</[^>]+>\s*(\d{4})""", RegexOption.IGNORE_CASE).find(html)
    return releaseMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
  }

  private fun extractGenres(slugs: List<String>, html: String): List<String> {
    val fromSlugs = KNOWN_GENRES.filter { (slug, _) -> slug in slugs }.map { it.second }
    if (fromSlugs.isNotEmpty()) return fromSlugs
    val plain = stripTags(html)
    return KNOWN_GENRES.filter { (_, label) -> plain.contains(label, ignoreCase = true) }.map { it.second }.take(4)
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
      found.add(if (q == "2160P") "4K" else if (q == "4K") "4K" else m.value.lowercase().replace("fps", "FPS"))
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
    val known = listOf("Hindi", "English", "Japanese", "Korean", "Tamil", "Telugu", "Spanish", "Chinese")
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
              url.startsWith("http") &&
                !url.contains("imdb.com", ignoreCase = true) &&
                !url.contains("vegamovies.latino", ignoreCase = true)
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
