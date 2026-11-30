package com.example.vegamovies

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.vegamovies.data.VegaRepository
import com.example.vegamovies.data.cache.CatalogDiskCache
import com.example.vegamovies.data.download.VegaDownloadManager
import com.example.vegamovies.data.network.VegaApiClient
import com.example.vegamovies.data.sync.NewReleasesSyncWorker
import com.example.vegamovies.data.taste.UserTasteStore
import java.io.File

class VegaMoviesApplication : Application(), ImageLoaderFactory {

  lateinit var apiClient: VegaApiClient
    private set

  lateinit var repository: VegaRepository
    private set

  lateinit var downloadManager: VegaDownloadManager
    private set

  override fun onCreate() {
    super.onCreate()

    // GeckoView spawns separate child processes (:gpu, :tab, :media, :crashhelper, etc.).
    // WorkManager, repository sync, and download polling must ONLY run in the main UI process.
    if (!isMainProcess()) return

    apiClient = VegaApiClient(cacheDir)
    val diskCache = CatalogDiskCache(filesDir)
    val tasteStore = UserTasteStore(filesDir)
    val installedVersion =
      runCatching {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0).versionName
      }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.2"
    repository = VegaRepository(apiClient, diskCache, tasteStore, appVersionName = installedVersion)
    repository.initialize()
    downloadManager = VegaDownloadManager(this)
    runCatching { NewReleasesSyncWorker.schedule(this) }
  }

  private fun isMainProcess(): Boolean {
    val current =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        getProcessName()
      } else {
        runCatching { File("/proc/self/cmdline").readText().trim('\u0000', ' ', '\n') }.getOrNull()
      }
    return current.isNullOrBlank() || current == packageName
  }

  override fun newImageLoader(): ImageLoader {
    if (!::apiClient.isInitialized) {
      apiClient = VegaApiClient(cacheDir)
    }
    return ImageLoader.Builder(this)
      .okHttpClient(apiClient.httpClient)
      .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.30).build() }
      .diskCache {
        DiskCache.Builder()
          .directory(File(cacheDir, "poster_cache"))
          .maxSizeBytes(180L * 1024L * 1024L)
          .build()
      }
      .allowHardware(true)
      .respectCacheHeaders(false)
      .crossfade(120)
      .build()
  }
}
