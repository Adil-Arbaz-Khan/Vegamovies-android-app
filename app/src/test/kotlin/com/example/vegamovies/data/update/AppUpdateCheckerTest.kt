package com.example.vegamovies.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

  @Test
  fun semanticVersionComparisonHandlesTagsAndPatchUpdates() {
    assertFalse(AppUpdateChecker.isRemoteVersionNewer("1.2", "v1.1"))
    assertFalse(AppUpdateChecker.isRemoteVersionNewer("1.2", "v1.2"))
    assertFalse(AppUpdateChecker.isRemoteVersionNewer("1.2", "v1.2.0"))
    assertTrue(AppUpdateChecker.isRemoteVersionNewer("1.2", "v1.2.1"))
    assertTrue(AppUpdateChecker.isRemoteVersionNewer("1.2", "v1.3"))
    assertTrue(AppUpdateChecker.isRemoteVersionNewer("1.2", "v2"))
    assertTrue(AppUpdateChecker.isRemoteVersionNewer("1.2", "1.3.0-beta"))
  }

  @Test
  fun parsesGitHubReleaseJsonAndExtractsApkDownloadLink() {
    val json =
      """
      {
        "tag_name": "v1.3",
        "name": "",
        "body": "- Multi-site update\n- Bug fixes",
        "html_url": "https://github.com/Adil-Arbaz-Khan/Vegamovies-android-app/releases/tag/v1.3",
        "draft": false,
        "published_at": "2026-12-01T10:00:00Z",
        "assets": [
          {
            "name": "Vegamovies.apk",
            "size": 95944704,
            "content_type": "application/vnd.android.package-archive",
            "browser_download_url": "https://github.com/Adil-Arbaz-Khan/Vegamovies-android-app/releases/download/v1.3/Vegamovies.apk"
          }
        ]
      }
      """.trimIndent()

    val dto = AppUpdateChecker.parseSingleRelease(json)!!
    val info = AppUpdateChecker.toAppUpdateInfo(dto, currentVersion = "1.2")

    assertTrue(info.isUpdateAvailable)
    assertEquals("v1.3", info.latestTag)
    assertEquals("Release v1.3", info.releaseTitle)
    assertEquals("Vegamovies.apk", info.apkFileName)
    assertEquals(
      "https://github.com/Adil-Arbaz-Khan/Vegamovies-android-app/releases/download/v1.3/Vegamovies.apk",
      info.apkDownloadUrl,
    )
    assertEquals("91.5 MB", AppUpdateChecker.formatSizeMb(info.apkSizeBytes))
  }
}
