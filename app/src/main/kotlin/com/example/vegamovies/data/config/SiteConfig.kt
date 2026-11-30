package com.example.vegamovies.data.config

import com.example.vegamovies.data.model.MediaSource
import kotlin.math.abs

/**
 * Centralized site configuration for all content sources.
 *
 * REPO MAINTAINERS:
 * When any upstream site changes domain, update the corresponding BASE_URL constant below,
 * update versionCode/versionName in app/build.gradle.kts, and rebuild the release APK.
 */
object SiteConfig {

  // =========================================================================
  // UPSTREAM SITE DOMAINS (Edit here when site URLs change)
  // =========================================================================
  const val VEGAMOVIES_BASE_URL = "https://vegamovies.latino"
  const val ROGMOVIES_BASE_URL = "https://rogmovies.beauty"
  const val GOKUHD_BASE_URL = "https://gokuhd.my"

  // DNS-over-HTTPS resolver used when carrier/ISP DNS blocks streaming domains
  const val DOH_RESOLVER_URL = "https://1.1.1.1/dns-query"

  // GitHub repository for in-app release update checks
  const val GITHUB_REPO_OWNER = "Adil-Arbaz-Khan"
  const val GITHUB_REPO_NAME = "Vegamovies-android-app"
  const val GITHUB_LATEST_RELEASE_API =
    "https://api.github.com/repos/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest"
  const val GITHUB_RELEASES_LIST_API =
    "https://api.github.com/repos/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases?per_page=3"
  const val GITHUB_RELEASES_PAGE =
    "https://github.com/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases"

  // Rogmovies WordPress category IDs
  const val ROGMOVIES_CAT_BOLLYWOOD = 27532
  const val ROGMOVIES_CAT_HINDI_DUBBED = 3834
  const val ROGMOVIES_CAT_FEATURED = 28

  // GokuHD HTML archive paths
  const val GOKUHD_PATH_HOME = "/"
  const val GOKUHD_PATH_SERIES = "/series/"
  const val GOKUHD_PATH_MOVIES = "/movies/"
  const val GOKUHD_PATH_TRENDING = "/trending/"
  const val GOKUHD_PATH_ONGOING = "/ongoing-series/"

  fun baseUrlFor(source: MediaSource): String =
    when (source) {
      MediaSource.VEGAMOVIES -> VEGAMOVIES_BASE_URL
      MediaSource.ROGMOVIES -> ROGMOVIES_BASE_URL
      MediaSource.GOKUHD -> GOKUHD_BASE_URL
    }

  fun hostFor(source: MediaSource): String = extractHost(baseUrlFor(source))

  fun allBaseHosts(): List<String> = MediaSource.entries.map { hostFor(it) }.filter { it.isNotBlank() }

  /**
   * Namespaces WordPress post IDs per source so different WordPress databases never collide.
   * VEGAMOVIES preserves raw IDs for backwards compatibility with existing saved user data.
   */
  fun compositeId(source: MediaSource, rawId: Long): Long =
    when (source) {
      MediaSource.VEGAMOVIES -> rawId
      MediaSource.ROGMOVIES -> 1_000_000_000L + rawId
      MediaSource.GOKUHD -> 2_000_000_000L + rawId
    }

  /** Fallback deterministic ID for sitemap entries before their numeric WP post ID is fetched. */
  fun stableSitemapId(url: String): Long {
    val normalized = url.trim().trimEnd('/').lowercase()
    val positiveHash = abs(normalized.hashCode().toLong())
    return 3_000_000_000L + positiveHash
  }

  fun extractHost(url: String): String =
    url.substringAfter("://", url).substringBefore("/").substringBefore("?").lowercase()
}
