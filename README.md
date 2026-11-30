# Vegamovies Android App

A native Android streaming & catalog client built with **Jetpack Compose**, featuring a cinema-first dark UI inspired by modern OTT apps, live multi-site sync (**Hollywood**, **Bollywood**, and **Anime**), on-device taste recommendations without any account, and an integrated **Mozilla GeckoView + uBlock Origin** player/browser for ad-free streaming and downloads.

> **Download APK:** Grab the latest ARM64 release APK (`~91.5 MB`) from [Releases (`v1`)](https://github.com/Adil-Arbaz-Khan/Vegamovies-android-app/releases/tag/v1).
>
> **Repo Maintainers:** Need to update upstream site domains or cut a new APK release? See [MAINTAINERS.md](MAINTAINERS.md).

---

## Content Hubs & Sources

| Hub | Coverage | Source |
| --- | --- | --- |
| **Vegamovies** | Hollywood, Dual Audio, Netflix, Prime, K-Drama, C-Drama, 4K UHD | `vegamovies.latino` |
| **Bollywood** | Bollywood & Hindi OTT / Dubbed | `rogmovies.beauty` |
| **Anime** | Hindi Dubbed & Subbed Anime Series & Movies | `gokuhd.my` |

---

## Features

- **Primary Hubs & 25+ Curated Sections:** Dedicated **Vegamovies**, **Bollywood**, and **Anime** hubs right at the top of Home, alongside Netflix, Amazon Prime, K-Drama, C-Drama, Disney+ / Hotstar, Apple TV+, 4K UHD, and genre feeds (excluding `xprimehub`).
- **Fast Universal + Section-Scoped Search:**
  - **Universal Search (`All Sites`, default):** Emits `0 ms` instant local + cached Anime sitemap matches, then searches **Vegamovies**, **Bollywood**, and **Anime** concurrently in parallel and streams results live as each backend responds.
  - **Group-Wise Scoped Search:** Searching from inside **Bollywood**, **Anime**, or **Vegamovies** (or toggling the **Vegamovies** / **Bollywood** / **Anime** chips) scopes requests solely to that source.
- **Automatic New Releases Sync:** Blends live releases across Vegamovies, Rogmovies, and GokuHD with offline disk caching (`CatalogDiskCache`) and periodic **WorkManager** checks (`NewReleasesSyncWorker`).
- **Zero-Account On-Device Recommendations:** Rate titles 1–5 stars; `TasteRecommendationEngine` computes genre, platform, language, and recency-decayed weights locally on-device.
- **Ad-Free GeckoView Player & Downloads:** Embedded **Mozilla GeckoView (`arm64-v8a`)** with bundled **uBlock Origin** (`app/src/main/assets/ublock/`) and `AdBlocker` redirect protection, sensor-landscape **Watch Now** playback with 3-second auto-hiding controls, and Android `DownloadManager` integration with a live **Downloads (N)** badge & Clear History + Undo.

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

## Quick Build From Source

Requires **JDK 17** and **Android SDK Platform `36`** (`minSdk = 26`).

```bash
# Run unit tests
./gradlew testDebugUnitTest --no-daemon

# Build release APK -> app/build/outputs/apk/release/app-release.apk
./gradlew assembleRelease --no-daemon
```

For step-by-step instructions on replacing changed upstream URLs and publishing new release APKs, read **[MAINTAINERS.md](MAINTAINERS.md)**.

---

## License & Third-Party Notices

- App source code in this repository is licensed under the [MIT License](LICENSE).
- Bundled filter/extension assets in `app/src/main/assets/ublock/` belong to **uBlock Origin** (`app/src/main/assets/ublock/LICENSE.txt`, GPLv3).
- **Mozilla GeckoView** is licensed under the Mozilla Public License 2.0 (MPL-2.0).

## Disclaimer

This project is an open-source client/UI wrapper created for educational and personal media-browsing purposes. It does not host, store, or distribute any media files.
