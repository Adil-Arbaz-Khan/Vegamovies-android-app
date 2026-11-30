package com.example.vegamovies.data.update

import androidx.compose.runtime.Immutable
import com.example.vegamovies.data.config.SiteConfig
import com.example.vegamovies.data.network.VegaApiClient
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GitHubReleaseAssetDto(
  val name: String = "",
  val size: Long = 0L,
  @SerialName("browser_download_url") val browserDownloadUrl: String = "",
  @SerialName("content_type") val contentType: String = "",
)

@Serializable
data class GitHubReleaseDto(
  @SerialName("tag_name") val tagName: String = "",
  val name: String = "",
  val body: String = "",
  @SerialName("html_url") val htmlUrl: String = "",
  val draft: Boolean = false,
  val prerelease: Boolean = false,
  @SerialName("published_at") val publishedAt: String = "",
  val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

@Immutable
data class AppUpdateInfo(
  val currentVersion: String,
  val latestTag: String,
  val releaseTitle: String,
  val releaseNotes: String,
  val htmlUrl: String,
  val apkDownloadUrl: String?,
  val apkFileName: String?,
  val apkSizeBytes: Long,
  val publishedAt: String,
  val isUpdateAvailable: Boolean,
)

object AppUpdateChecker {

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  private val LEADING_DIGITS_REGEX = Regex("""^(\d+)""")

  suspend fun checkLatestRelease(
    api: VegaApiClient,
    currentVersion: String,
  ): AppUpdateInfo? {
    val latestDto =
      runCatching {
        val body = api.fetchGitHubJson(SiteConfig.GITHUB_LATEST_RELEASE_API)
        parseSingleRelease(body)?.takeIf { !it.draft && it.tagName.isNotBlank() }
      }.getOrNull()

    val resolvedDto =
      latestDto
        ?: runCatching {
          val listBody = api.fetchGitHubJson(SiteConfig.GITHUB_RELEASES_LIST_API)
          parseReleaseList(listBody).firstOrNull { !it.draft && it.tagName.isNotBlank() }
        }.getOrNull()
        ?: return null

    return toAppUpdateInfo(resolvedDto, currentVersion)
  }

  fun parseSingleRelease(rawJson: String): GitHubReleaseDto? =
    runCatching { json.decodeFromString<GitHubReleaseDto>(rawJson) }.getOrNull()

  fun parseReleaseList(rawJson: String): List<GitHubReleaseDto> =
    runCatching { json.decodeFromString<List<GitHubReleaseDto>>(rawJson) }.getOrDefault(emptyList())

  fun toAppUpdateInfo(dto: GitHubReleaseDto, currentVersion: String): AppUpdateInfo {
    val apkAsset =
      dto.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank() }
        ?: dto.assets.firstOrNull { it.contentType.contains("android.package-archive", ignoreCase = true) && it.browserDownloadUrl.isNotBlank() }

    val cleanTag = dto.tagName.trim()
    val fallbackPage = dto.htmlUrl.ifBlank { SiteConfig.GITHUB_RELEASES_PAGE }
    val title = dto.name.trim().ifBlank { "Release $cleanTag" }

    return AppUpdateInfo(
      currentVersion = currentVersion.trim(),
      latestTag = cleanTag,
      releaseTitle = title,
      releaseNotes = dto.body.trim(),
      htmlUrl = fallbackPage,
      apkDownloadUrl = apkAsset?.browserDownloadUrl?.takeIf { it.isNotBlank() },
      apkFileName = apkAsset?.name?.takeIf { it.isNotBlank() },
      apkSizeBytes = apkAsset?.size ?: 0L,
      publishedAt = dto.publishedAt,
      isUpdateAvailable = isRemoteVersionNewer(currentVersion = currentVersion, remoteTag = cleanTag),
    )
  }

  /**
   * Returns true when [remoteTag] represents a strictly newer numeric version than [currentVersion].
   * Handles formats like "1.2", "v1.2.1", "v2", and "1.3.0-beta".
   */
  fun isRemoteVersionNewer(currentVersion: String, remoteTag: String): Boolean {
    val curParts = parseVersionParts(currentVersion)
    val remParts = parseVersionParts(remoteTag)
    if (remParts.isEmpty()) return false
    val maxLen = maxOf(curParts.size, remParts.size)
    for (i in 0 until maxLen) {
      val cur = curParts.getOrElse(i) { 0 }
      val rem = remParts.getOrElse(i) { 0 }
      if (rem > cur) return true
      if (rem < cur) return false
    }
    return false
  }

  fun parseVersionParts(raw: String): List<Int> {
    val cleaned = raw.trim().removePrefix("v").removePrefix("V")
    if (cleaned.isBlank()) return emptyList()
    return cleaned
      .split('.', '-', '_')
      .mapNotNull { seg -> LEADING_DIGITS_REGEX.find(seg)?.groupValues?.getOrNull(1)?.toIntOrNull() }
  }

  fun formatSizeMb(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(java.util.Locale.US, "%.1f MB", mb)
  }
}
