package com.example.vegamovies.data.cache

import com.example.vegamovies.data.model.CachedCatalog
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class CatalogDiskCache(private val filesDir: File) {

  private val cacheFile = File(filesDir, "vega_catalog_cache_v3.json")
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
  }

  suspend fun read(): CachedCatalog? =
    withContext(Dispatchers.IO) {
      if (!cacheFile.exists()) return@withContext null
      runCatching {
        val raw = cacheFile.readText()
        if (raw.isBlank()) null else json.decodeFromString<CachedCatalog>(raw)
      }.getOrNull()
    }

  suspend fun write(catalog: CachedCatalog) =
    withContext(Dispatchers.IO) {
      runCatching {
        val tmp = File(filesDir, "vega_catalog_cache_v3.tmp")
        tmp.writeText(json.encodeToString(catalog))
        tmp.renameTo(cacheFile)
      }
    }
}
