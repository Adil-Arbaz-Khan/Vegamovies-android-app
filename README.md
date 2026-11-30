# Vegamovies Android App

A native Android streaming & catalog client built with **Jetpack Compose**, featuring a cinema-first dark UI inspired by modern OTT apps, live website sync, on-device taste recommendations without any account, and an integrated **Mozilla GeckoView + uBlock Origin** player/browser for ad-free streaming and downloads.

> **Download v1 APK:** Grab the latest ARM64 release APK (`~91.5 MB`) from [Releases (`v1`)](https://github.com/Adil-Arbaz-Khan/Vegamovies-android-app/releases/tag/v1).

---

## Features

- **Streaming-First Material 3 UI:** Full-bleed featured hero carousel, smooth horizontal poster carousels, category pills across **24 curated sections** (K-Drama, C-Drama, Netflix, Amazon Prime, Bollywood, Anime, Disney+ / Hotstar, Apple TV+, Dual Audio, Web Series, Turkish, HBO, miniTV, Discovery+, WWE Shows, 4K UHD, 60FPS, and genre feeds — explicitly excluding `xprimehub`).
- **Automatic New Releases Sync:** Fetches live WordPress JSON API feeds directly from `vegamovies.latino` via OkHttp with Cloudflare **DNS-over-HTTPS (DoH)** fallback, offline disk caching (`CatalogDiskCache`), and periodic background checks via **WorkManager** (`NewReleasesSyncWorker`).
- **Zero-Account On-Device Recommendations:** Rate titles from 1–5 stars or simply browse and queue titles. `TasteRecommendationEngine` builds a weighted taste profile (genres, platforms, media type, languages, and recency decay) locally on-device with zero login or tracking, powering the **Picked For Your Taste** and **For You** tabs.
- **Ad-Free GeckoView Player & Browser:**
  - Powered by **Mozilla GeckoView (`geckoview-arm64-v8a`)** with bundled **uBlock Origin** WebExtension (`app/src/main/assets/ublock/`) and custom `AdBlocker` popup/redirect protection.
  - **Watch Now** launches directly into **sensor-landscape fullscreen** with 3-second auto-hiding top controls (`Exit | uBlock`, `Rotate`, `Reload`) that wake smoothly on screen tap.
- **Native Download Manager & Library:** Handoff to Android `DownloadManager` saving under `Downloads/Vegamovies`, live **Downloads (N)** badge tracking active & completed files, Play/Retry actions, and a **Clear History** control with confirmation and Undo support in **My List**.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Build | Kotlin `2.3.20`, Android Gradle Plugin `9.0.1`, Gradle Kotlin DSL |
| UI & Navigation | Jetpack Compose (BOM `2026.03.01`), Material 3, AndroidX Navigation 3 |
| Networking & Parsing | OkHttp `4.12.0`, `okhttp-dnsoverhttps`, custom `VegaPostParser`, `kotlinx.serialization` |
| Image Loading | Coil Compose `2.7.0` with custom Vegamovies poster referer/mirror fallback |
| Background Sync | AndroidX WorkManager `2.10.0` |
| Embedded Engine | Mozilla GeckoView `150.0.20260511200624` (`arm64-v8a`) + bundled uBlock Origin |

---

## Project Structure

```text
app/src/main/kotlin/com/example/vegamovies/
├── MainActivity.kt                  # Single-activity Compose entry point
├── Navigation.kt / NavigationKeys.kt# AndroidX Navigation 3 app destinations
├── VegaMoviesApplication.kt         # Process-guarded initialization & WorkManager scheduling
├── data/
│   ├── VegaRepository.kt            # Live catalog, caching & mirror resolution coordinator
│   ├── cache/CatalogDiskCache.kt    # Persistent JSON catalog cache
│   ├── download/VegaDownloadManager.kt # Android DownloadManager wrapper & history store
│   ├── model/MediaModels.kt         # MediaItem, sections & category registry
│   ├── network/VegaApiClient.kt     # WordPress API & HTML client with Cloudflare DoH
│   ├── parser/VegaPostParser.kt     # WordPress post/page scraper for posters, info & mirrors
│   ├── sync/NewReleasesSyncWorker.kt# Periodic WorkManager new-release poller
│   └── taste/                       # Local taste store & weighted recommendation engine
└── ui/
    ├── browser/                     # GeckoView runtime, uBlock Origin loader, AdBlocker & Watch UI
    ├── components/                  # Reusable cards, badges, carousels & rating dialogs
    ├── detail/                      # Movie/series detail, mirrors, screenshots & ratings
    ├── foryou/                      # Personalized recommendations & taste breakdown
    ├── home/                        # Hero carousel, sections & home feed
    ├── mylist/                      # Watchlist, Ratings & Downloads manager tabs
    ├── newreleases/                 # Live new releases feed
    ├── search/                      # Instant catalog search & recent queries
    └── section/                     # Paginated category/platform grids
```

---

## Building From Source

### Prerequisites
- **JDK 17**
- **Android SDK** (`compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`)
- Set `sdk.dir` in `local.properties` or set `ANDROID_HOME` and `JAVA_HOME`.

### Commands

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build minified release APK (ARM64-v8a)
./gradlew assembleRelease
```

The generated APK is written to:
`app/build/outputs/apk/release/app-release.apk`

> **Note:** `app/build.gradle.kts` uses `signingConfig = signingConfigs.getByName("debug")` in the default `release` build type so contributors can compile cleanly out of the box. Configure your own release keystore before distributing to app stores.

---

## License & Third-Party Notices

- App source code in this repository is licensed under the [MIT License](LICENSE).
- Bundled filter/extension assets in `app/src/main/assets/ublock/` are part of **uBlock Origin** and remain governed by its license (`app/src/main/assets/ublock/LICENSE.txt`, GPLv3).
- **Mozilla GeckoView** is licensed under the Mozilla Public License 2.0 (MPL-2.0).

## Disclaimer

This project is an open-source client/UI wrapper created for educational and personal media-browsing purposes. It does not host, store, or distribute any media files.
