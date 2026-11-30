# Maintainer Guide — Updating Site Links & Rebuilding APK

Upstream streaming domains change from time to time. Every configurable site URL, category ID, and archive path in this project is isolated in a single Kotlin file so maintainers never have to hunt through UI or networking code.

---

## Quick Reference

| What Changed | File to Edit | Symbol / Field |
| --- | --- | --- |
| Vegamovies (Hollywood / Global) URL | [`SiteConfig.kt`](app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt) | `VEGAMOVIES_BASE_URL` |
| Bollywood (Rogmovies) URL | [`SiteConfig.kt`](app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt) | `ROGMOVIES_BASE_URL` |
| Anime (GokuHD) URL | [`SiteConfig.kt`](app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt) | `GOKUHD_BASE_URL` |
| Rogmovies / Vegamovies category IDs | [`SiteConfig.kt`](app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt) / [`MediaModels.kt`](app/src/main/kotlin/com/example/vegamovies/data/model/MediaModels.kt) | `ROGMOVIES_CAT_*`, `VegaCategories.*` |
| GokuHD archive paths (`/series/`, `/movies/`, etc.) | [`SiteConfig.kt`](app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt) | `GOKUHD_PATH_*` |
| App version (`versionCode` / `versionName`) | [`app/build.gradle.kts`](app/build.gradle.kts) | `defaultConfig` |
| Local catalog cache key *(optional)* | [`CatalogDiskCache.kt`](app/src/main/kotlin/com/example/vegamovies/data/cache/CatalogDiskCache.kt) | `cacheFile` |

---

## Step 1 — Verify the New Site Domain

Before modifying any code, test that the new domain responds cleanly using `curl` (using Cloudflare DNS-over-HTTPS in case your local/ISP DNS blocks the domain):

```bash
# Vegamovies or Rogmovies (must return JSON posts array):
curl -sS --doh-url https://1.1.1.1/dns-query "https://<NEW_DOMAIN>/wp-json/wp/v2/posts?per_page=1&_fields=id,title"

# Check WordPress category IDs if Bollywood or Vegamovies category IDs changed:
curl -sS --doh-url https://1.1.1.1/dns-query "https://<NEW_DOMAIN>/wp-json/wp/v2/categories?per_page=30&orderby=count&order=desc"

# GokuHD Anime (HTML homepage + RankMath XML sitemap index):
curl -I -A "Mozilla/5.0" "https://<NEW_GOKUHD_DOMAIN>/"
curl -sS -A "Mozilla/5.0" "https://<NEW_GOKUHD_DOMAIN>/sitemap_index.xml"
```

---

## Step 2 — Replace the Old Link in `SiteConfig.kt`

Open [`app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt`](app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt) and replace the old domain with the new one (**without a trailing `/`**):

```kotlin
object SiteConfig {

  // =========================================================================
  // UPSTREAM SITE DOMAINS (Edit here when site URLs change)
  // =========================================================================
  const val VEGAMOVIES_BASE_URL = "https://vegamovies.latino" // <-- Replace with new Vegamovies URL
  const val ROGMOVIES_BASE_URL  = "https://rogmovies.beauty"  // <-- Replace with new Bollywood URL
  const val GOKUHD_BASE_URL     = "https://gokuhd.my"         // <-- Replace with new Anime URL

  // Update only if category numeric IDs or GokuHD archive paths change:
  const val ROGMOVIES_CAT_BOLLYWOOD = 27532
  const val GOKUHD_PATH_HOME = "/"
}
```

> **What updates automatically when you edit `SiteConfig.kt`:**
> - `VegaApiClient` API endpoints (`wp-json/wp/v2/posts`, HTML archive URLs, XML sitemap URLs) and `Referer` headers
> - `AdBlocker` trusted domain allowlists so internal browser playback and navigation stay unblocked
> - `SectionScreen` source labels and all `VegaRepository` sync & universal search queries

*(Optional)* If you also want existing users' cached catalog URLs to clear immediately on upgrade, increment the cache filename version in [`CatalogDiskCache.kt`](app/src/main/kotlin/com/example/vegamovies/data/cache/CatalogDiskCache.kt) (e.g., `vega_catalog_cache_v4.json` -> `vega_catalog_cache_v5.json`).

---

## Step 3 — Bump App Version

Open [`app/build.gradle.kts`](app/build.gradle.kts) and increment `versionCode` and `versionName` inside `defaultConfig`:

```kotlin
  defaultConfig {
    applicationId = "com.example.vegamovies"
    minSdk = 26
    targetSdk = 36
    versionCode = 2        // increment by 1 for every APK release
    versionName = "1.1.0"  // semantic release version
  }
```

---

## Step 4 — Prerequisites

Make sure your build machine has:
- **JDK 17** (`JAVA_HOME`)
- **Android SDK** with Platform `36` (`ANDROID_HOME` or `sdk.dir=<path>` inside root `local.properties`)

---

## Step 5 — Run Unit Tests

Verify all parser, ad-blocker, and recommendation tests pass against your changes:

```powershell
# Windows PowerShell
$env:JAVA_HOME = "C:\path\to\jdk-17"
$env:ANDROID_HOME = "C:\path\to\Android\Sdk"
.\gradlew.bat testDebugUnitTest --no-daemon
```

```bash
# macOS / Linux
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/Android/Sdk
./gradlew testDebugUnitTest --no-daemon
```

---

## Step 6 — Rebuild the Release APK

Build the R8-minified ARM64-v8a release APK:

```powershell
# Windows PowerShell
.\gradlew.bat assembleRelease --no-daemon
```

```bash
# macOS / Linux
./gradlew assembleRelease --no-daemon
```

The signed APK is generated at:
`app/build/outputs/apk/release/app-release.apk`

Install and test on a connected Android phone via ADB before publishing:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## Step 7 — Commit, Tag & Publish Release

```bash
git add app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt app/build.gradle.kts
git commit -m "chore: update upstream site domains for v1.1.0"
git tag -a v1.1.0 -m "Vegamovies Android v1.1.0"
git push origin main --tags
```

Upload `app/build/outputs/apk/release/app-release.apk` under **GitHub -> Releases -> Draft a new release** for tag `v1.1.0` (or via GitHub CLI: `gh release create v1.1.0 app/build/outputs/apk/release/app-release.apk`).

> **Signing Reminder:** `app/build.gradle.kts` currently uses `signingConfigs.getByName("debug")` on the `release` build type so contributors can compile cleanly out of the box. If you use your own `.jks` / `.keystore` file, keep it untracked (`.gitignore` already ignores `*.jks` and `*.keystore`).
