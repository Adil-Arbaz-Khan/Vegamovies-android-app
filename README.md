# Vegamovies Android App

A native Android streaming & catalog client built with **Jetpack Compose**, featuring a cinema-first dark UI inspired by modern OTT apps, live multi-site sync (**Hollywood**, **Bollywood**, and **Anime**), on-device taste recommendations without any account, and an integrated **Mozilla GeckoView + uBlock Origin** player/browser for ad-free streaming and downloads.

> **Download APK:** Grab the latest ARM64 release APK (`~91.5 MB`) from [Releases (`v1`)](https://github.com/Adil-Arbaz-Khan/Vegamovies-android-app/releases/tag/v1).

---

## Content Sources & Hub Architecture

| Section / Hub | Source Site | Fetching Strategy |
| --- | --- | --- |
| **Vegamovies** (Hollywood, Dual Audio, Netflix, Prime, K-Drama, C-Drama, 4K UHD) | `https://vegamovies.latino` | WordPress REST API (`/wp-json/wp/v2/posts`) + Cloudflare DoH |
| **Bollywood** (Bollywood & Hindi OTT / Dubbed) | `https://rogmovies.beauty` | WordPress REST API (`/wp-json/wp/v2/posts?categories=27532`) |
| **Anime** (Hindi & Subbed Anime Series & Movies) | `https://gokuhd.my` | GeneratePress HTML feed (`/`, `/series/`, `/movies/`, `/page/N/`) + parallel RankMath XML sitemap index (`sitemap_index.xml`) |

---

## Features

- **Primary Content Hubs & 28+ Curated Sections:** Dedicated **Vegamovies**, **Bollywood**, and **Anime** hubs right at the top of Home, alongside Netflix, Amazon Prime, K-Drama, C-Drama, Disney+ / Hotstar, Apple TV+, 4K UHD, and genre sections (explicitly excluding `xprimehub`).
- **Fast Progressive Universal Search + Scoped Section Search:**
  - **Universal Search (`All Sites`, default):** Emits 0 ms instant matches from local & cached GokuHD sitemap indexes, then queries **Vegamovies**, **Bollywood (`rogmovies.beauty`)**, and **Anime (`gokuhd.my`)** concurrently in parallel — streaming each site's results live as soon as it responds (`~1–20 ms` Anime warm, `~1.3–2.0 s` Bollywood, `~2.2–3.0 s` Vegamovies) instead of waiting for all 3 hosts.
  - **Group-Wise / Scoped Search:** Searching from inside **Bollywood**, **Anime**, or **Vegamovies** (or tapping the `Bollywood` / `Anime` / `Vegamovies` filter chips in Search) scopes requests solely to that source for focused, low-latency results.
- **Automatic New Releases Sync:** Blends live releases from Vegamovies, Rogmovies, and GokuHD with offline disk caching (`CatalogDiskCache`) and WorkManager background checks (`NewReleasesSyncWorker`).
- **Zero-Account On-Device Recommendations:** Rate any title 1–5 stars; `TasteRecommendationEngine` computes genre, platform, language, and recency-decayed weights locally on-device.
- **Ad-Free GeckoView Player & Downloads:** Embedded **Mozilla GeckoView (`arm64-v8a`)** with bundled **uBlock Origin** (`app/src/main/assets/ublock/`) and `AdBlocker` redirect guard, horizontal sensor-landscape Watch Now player with 3-second auto-hiding controls, and Android `DownloadManager` integration with **Downloads (N)** badge & Clear History + Undo.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Build | Kotlin `2.3.20`, Android Gradle Plugin `9.0.1`, Gradle Kotlin DSL |
| UI & Navigation | Jetpack Compose (BOM `2026.03.01`), Material 3, AndroidX Navigation 3 |
| Networking & Parsing | OkHttp `4.12.0`, `okhttp-dnsoverhttps`, custom `VegaPostParser`, `kotlinx.serialization` |
| Image Loading | Coil Compose `2.7.0` with multi-domain `Referer` & poster fallback |
| Background Sync | AndroidX WorkManager `2.10.0` |
| Embedded Engine | Mozilla GeckoView `150.0.20260511200624` (`arm64-v8a`) + bundled uBlock Origin |

---

## Maintainer Guide: Updating Site Links & Rebuilding APK

Upstream streaming domains change periodically. All site URLs, category IDs, and path slugs are centralized in a single file so maintainers never have to hunt through UI or networking classes.

### Step 1 — Verify the New Domain
Before editing the code, verify that the new domain responds cleanly using `curl` (with Cloudflare DNS-over-HTTPS if your ISP blocks streaming domains):

```bash
# 1. Vegamovies or Rogmovies (WordPress REST API):
curl -sS --doh-url https://1.1.1.1/dns-query "https://<NEW_DOMAIN>/wp-json/wp/v2/posts?per_page=1&_fields=id,title"

# Check category IDs if Bollywood category ever changes:
curl -sS --doh-url https://1.1.1.1/dns-query "https://<NEW_ROGMOVIES_DOMAIN>/wp-json/wp/v2/categories?per_page=30&orderby=count&order=desc"

# 2. GokuHD Anime (HTML feed + sitemap index):
curl -I -A "Mozilla/5.0" "https://<NEW_GOKUHD_DOMAIN>/"
curl -sS -A "Mozilla/5.0" "https://<NEW_GOKUHD_DOMAIN>/sitemap_index.xml"
```

### Step 2 — Replace the Old Domain in `SiteConfig.kt`
Open [`app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt`](app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt) and update the corresponding URL constant(s) (no trailing slash `/`):

```kotlin
object SiteConfig {
  const val VEGAMOVIES_BASE_URL = "https://vegamovies.latino" // <-- Replace with new Hollywood/Vegamovies URL
  const val ROGMOVIES_BASE_URL  = "https://rogmovies.beauty"  // <-- Replace with new Bollywood URL
  const val GOKUHD_BASE_URL     = "https://gokuhd.my"         // <-- Replace with new Anime URL

  // Update only if Rogmovies changes category numeric IDs or GokuHD changes archive paths:
  const val ROGMOVIES_CAT_BOLLYWOOD = 27532
  const val GOKUHD_PATH_HOME = "/"
}
```

> **Note:** Updating `SiteConfig.kt` automatically updates:
> - `VegaApiClient` request endpoints and HTTP `Referer` headers
> - `AdBlocker` trusted domain allowlists (so internal browser & redirects stay unblocked)
> - `SectionScreen` source labels and all `VegaRepository` sync & universal search queries

### Step 3 — Bump App Version in `app/build.gradle.kts`
Open [`app/build.gradle.kts`](app/build.gradle.kts) and increment `versionCode` and `versionName` inside `defaultConfig`:

```kotlin
  defaultConfig {
    applicationId = "com.example.vegamovies"
    minSdk = 26
    targetSdk = 36
    versionCode = 2        // increment integer version
    versionName = "1.1.0"  // update human-readable release tag
  }
```

*(Optional)* Bump the disk cache filename in [`CatalogDiskCache.kt`](app/src/main/kotlin/com/example/vegamovies/data/cache/CatalogDiskCache.kt) (`vega_catalog_cache_v4.json` -> `v5`) if you want existing users' cached posters/links to purge old URLs immediately on first launch.

### Step 4 — Prerequisites & Environment Setup
Install:
- **JDK 17** (`JAVA_HOME`)
- **Android SDK** with Platform `36` (`ANDROID_HOME` or `sdk.dir=...` in `local.properties`)

### Step 5 — Run Unit Tests
Verify parser, ad-blocker, and recommendation logic pass before packaging:

```powershell
# Windows PowerShell:
$env:JAVA_HOME = "C:\path\to\jdk-17"
$env:ANDROID_HOME = "C:\path\to\Android\Sdk"
.\gradlew.bat testDebugUnitTest --no-daemon
```

```bash
# macOS / Linux:
./gradlew testDebugUnitTest --no-daemon
```

### Step 6 — Rebuild & Verify the Release APK
Build the R8-minified ARM64-v8a release APK:

```powershell
# Windows PowerShell:
.\gradlew.bat assembleRelease --no-daemon
```

```bash
# macOS / Linux:
./gradlew assembleRelease --no-daemon
```

The built APK is output at:
`app/build/outputs/apk/release/app-release.apk`

To test it on an Android phone over USB/ADB:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

### Step 7 — Tag & Publish Updated Release
```bash
git add app/src/main/kotlin/com/example/vegamovies/data/config/SiteConfig.kt app/build.gradle.kts
git commit -m "chore: update upstream site domains for v1.1.0"
git tag -a v1.1.0 -m "Vegamovies Android v1.1.0"
git push origin main --tags
```
Then upload `app/build/outputs/apk/release/app-release.apk` under **GitHub -> Releases -> Draft a new release** for tag `v1.1.0` (or run `gh release create v1.1.0 app/build/outputs/apk/release/app-release.apk`).

> **Signing Note:** By default `app/build.gradle.kts` signs `release` with the debug keystore (`signingConfigs.getByName("debug")`) so maintainers can build immediately. Keep `*.jks` / `*.keystore` out of Git (`.gitignore` already excludes them) if you configure a custom release keystore.

---

## License & Third-Party Notices

- App source code in this repository is licensed under the [MIT License](LICENSE).
- Bundled filter/extension assets in `app/src/main/assets/ublock/` are part of **uBlock Origin** and remain governed by its license (`app/src/main/assets/ublock/LICENSE.txt`, GPLv3).
- **Mozilla GeckoView** is licensed under the Mozilla Public License 2.0 (MPL-2.0).

## Disclaimer

This project is an open-source client/UI wrapper created for educational and personal media-browsing purposes. It does not host, store, or distribute any media files.
