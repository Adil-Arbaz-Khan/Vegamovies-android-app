package com.example.vegamovies.data.network

import com.example.vegamovies.data.config.SiteConfig
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaSource
import com.example.vegamovies.data.model.ResolvedMirror
import com.example.vegamovies.data.parser.VegaPostParser
import com.example.vegamovies.data.parser.WpPostDto
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.dnsoverhttps.DnsOverHttps

class VegaApiClient(cacheDir: File? = null) {

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  private val bootstrapClient = OkHttpClient.Builder().build()

  private val cloudflareDoh =
    DnsOverHttps.Builder()
      .client(bootstrapClient)
      .url(SiteConfig.DOH_RESOLVER_URL.toHttpUrl())
      .bootstrapDnsHosts(
        InetAddress.getByName("1.1.1.1"),
        InetAddress.getByName("1.0.0.1"),
      )
      .build()

  private val fallbackDns =
    object : Dns {
      override fun lookup(hostname: String): List<InetAddress> {
        return try {
          Dns.SYSTEM.lookup(hostname)
        } catch (e: UnknownHostException) {
          cloudflareDoh.lookup(hostname)
        }
      }
    }

  private val headersInterceptor = Interceptor { chain ->
    val req = chain.request()
    val host = req.url.host.lowercase()
    val builder = req.newBuilder().header("User-Agent", USER_AGENT)
    when {
      host.contains(SiteConfig.hostFor(MediaSource.ROGMOVIES)) ->
        builder.header("Referer", "${SiteConfig.ROGMOVIES_BASE_URL}/")
      host.contains(SiteConfig.hostFor(MediaSource.GOKUHD)) ->
        builder.header("Referer", "${SiteConfig.GOKUHD_BASE_URL}/")
      host.contains("imgbb.fit") || host.contains(SiteConfig.hostFor(MediaSource.VEGAMOVIES)) ->
        builder.header("Referer", "${SiteConfig.VEGAMOVIES_BASE_URL}/")
    }
    chain.proceed(builder.build())
  }

  val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .dns(fallbackDns)
      .addInterceptor(headersInterceptor)
      .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(10, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .apply {
        if (cacheDir != null) {
          cache(Cache(File(cacheDir, "vega_http_cache"), 50L * 1024L * 1024L))
        }
      }
      .build()

  private val mirrorCache = ConcurrentHashMap<String, List<ResolvedMirror>>()
  private val gokuSitemapMutex = Mutex()
  @Volatile private var gokuSitemapCache: List<MediaItem> = emptyList()

  companion object {
    private const val FIELDS =
      "id,date,modified,slug,link,title,content,excerpt,categories,class_list,fifu_image_url,_links,_embedded"
    private const val USER_AGENT =
      "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
  }

  fun seedGokuSitemapCache(items: List<MediaItem>) {
    if (items.isNotEmpty() && gokuSitemapCache.isEmpty()) {
      gokuSitemapCache = items
    }
  }

  fun getCachedGokuSitemap(): List<MediaItem> = gokuSitemapCache

  suspend fun fetchPosts(
    source: MediaSource = MediaSource.VEGAMOVIES,
    page: Int = 1,
    perPage: Int = 20,
    categoryId: Int? = null,
    pathSuffix: String? = null,
    searchQuery: String? = null,
    orderBy: String = "date",
    afterIso: String? = null,
    markAsNew: Boolean = false,
  ): List<MediaItem> =
    withContext(Dispatchers.IO) {
      if (source == MediaSource.GOKUHD) {
        return@withContext if (!searchQuery.isNullOrBlank()) {
          searchGokuCatalog(searchQuery)
        } else {
          fetchGokuArchivePage(pathSuffix ?: SiteConfig.GOKUHD_PATH_HOME, page = page, markAsNew = markAsNew)
        }
      }

      val baseUrl = SiteConfig.baseUrlFor(source).trimEnd('/')
      val wpPostsUrl = "$baseUrl/wp-json/wp/v2/posts"
      val urlBuilder =
        StringBuilder(
          "$wpPostsUrl?per_page=$perPage&page=$page&_embed=wp:featuredmedia&_fields=$FIELDS&orderby=$orderBy&order=desc"
        )
      if (categoryId != null) {
        urlBuilder.append("&categories=$categoryId")
      }
      if (!searchQuery.isNullOrBlank()) {
        val encoded = URLEncoder.encode(searchQuery.trim(), "UTF-8")
        urlBuilder.append("&search=$encoded")
      }
      if (!afterIso.isNullOrBlank()) {
        val encoded = URLEncoder.encode(afterIso, "UTF-8")
        urlBuilder.append("&after=$encoded")
      }

      val body = executeGet(urlBuilder.toString())
      val dtos = json.decodeFromString<List<WpPostDto>>(body)
      dtos.map { VegaPostParser.toMediaItem(it, isNew = markAsNew, source = source) }
    }

  private fun fetchGokuArchivePage(
    pathSuffix: String,
    page: Int,
    markAsNew: Boolean,
  ): List<MediaItem> {
    val base = SiteConfig.GOKUHD_BASE_URL.trimEnd('/')
    val cleanPath = if (pathSuffix.isBlank() || pathSuffix == "/") "/" else "/${pathSuffix.trim('/')}/"
    val targetUrl =
      if (page <= 1) "$base$cleanPath"
      else "${base}${cleanPath}page/$page/"
    val html = executeGet(targetUrl)
    return VegaPostParser.parseGokuHtmlFeed(html, isNew = markAsNew)
  }

  /**
   * Fetches GokuHD's XML post sitemaps in parallel (~0.6-1.4s once) so search queries across
   * anime titles bypass Cloudflare's query-string challenge and match locally in <5ms.
   */
  suspend fun getOrFetchGokuSitemapCatalog(forceRefresh: Boolean = false): List<MediaItem> =
    withContext(Dispatchers.IO) {
      val cached = gokuSitemapCache
      if (cached.isNotEmpty() && !forceRefresh) return@withContext cached

      gokuSitemapMutex.withLock {
        if (gokuSitemapCache.isNotEmpty() && !forceRefresh) return@withLock gokuSitemapCache
        val base = SiteConfig.GOKUHD_BASE_URL.trimEnd('/')
        val sitemapUrls =
          runCatching {
            val indexXml = executeGet("$base/sitemap_index.xml")
            VegaPostParser.parseSitemapIndexUrls(indexXml)
          }.getOrDefault(emptyList()).ifEmpty {
            listOf(
              "$base/post-sitemap1.xml",
              "$base/post-sitemap2.xml",
              "$base/post-sitemap3.xml",
            )
          }

        val parsed =
          coroutineScope {
            sitemapUrls
              .map { url ->
                async {
                  runCatching { VegaPostParser.parseGokuSitemapXml(executeGet(url)) }.getOrDefault(emptyList())
                }
              }
              .awaitAll()
              .flatten()
              .distinctBy { it.postUrl.trimEnd('/').lowercase() }
          }
        if (parsed.isNotEmpty()) {
          gokuSitemapCache = parsed
        }
        gokuSitemapCache
      }
    }

  suspend fun searchGokuCatalog(query: String): List<MediaItem> {
    val catalog = getOrFetchGokuSitemapCatalog()
    val tokens = query.trim().lowercase().split(Regex("""\s+""")).filter { it.isNotBlank() }
    if (tokens.isEmpty() || catalog.isEmpty()) return emptyList()
    return catalog
      .asSequence()
      .mapNotNull { item ->
        val titleLower = item.title.lowercase()
        val rawLower = item.rawTitle.lowercase()
        val slugLower = item.postUrl.lowercase()
        val allMatched = tokens.all { t -> titleLower.contains(t) || rawLower.contains(t) || slugLower.contains(t) }
        if (!allMatched) return@mapNotNull null
        val score =
          when {
            titleLower.startsWith(query.trim().lowercase()) -> 3
            titleLower.contains(query.trim().lowercase()) -> 2
            else -> 1
          }
        score to item
      }
      .sortedByDescending { it.first }
      .map { it.second }
      .take(40)
      .toList()
  }

  suspend fun enrichPostDetails(item: MediaItem): MediaItem =
    withContext(Dispatchers.IO) {
      if (item.source == MediaSource.GOKUHD) {
        val html = executeGet(item.postUrl)
        return@withContext VegaPostParser.enrichGokuPostHtml(item, html)
      }
      val wpId =
        when (item.source) {
          MediaSource.VEGAMOVIES -> item.id
          MediaSource.ROGMOVIES -> item.id - 1_000_000_000L
          MediaSource.GOKUHD -> item.id
        }
      fetchPostById(wpId, source = item.source) ?: item
    }

  suspend fun fetchPostById(id: Long, source: MediaSource = MediaSource.VEGAMOVIES): MediaItem? =
    withContext(Dispatchers.IO) {
      if (source == MediaSource.GOKUHD) return@withContext null
      val wpPostsUrl = "${SiteConfig.baseUrlFor(source).trimEnd('/')}/wp-json/wp/v2/posts"
      runCatching {
        val body = executeGet("$wpPostsUrl/$id?_embed=wp:featuredmedia&_fields=$FIELDS")
        val dto = json.decodeFromString<WpPostDto>(body)
        VegaPostParser.toMediaItem(dto, source = source)
      }.getOrNull()
    }

  suspend fun resolveMirrors(nexdriveOrHostUrl: String): List<ResolvedMirror> =
    withContext(Dispatchers.IO) {
      mirrorCache[nexdriveOrHostUrl]?.let { return@withContext it }
      val html = executeGet(nexdriveOrHostUrl)
      val parsed = VegaPostParser.extractMirrorsFromHtml(html)
      if (parsed.isNotEmpty()) {
        mirrorCache[nexdriveOrHostUrl] = parsed
      }
      parsed
    }

  fun getCachedMirrors(url: String): List<ResolvedMirror>? = mirrorCache[url]

  suspend fun fetchGitHubJson(url: String): String =
    withContext(Dispatchers.IO) {
      val request =
        Request.Builder()
          .url(url)
          .cacheControl(CacheControl.FORCE_NETWORK)
          .header("Accept", "application/vnd.github+json")
          .header("X-GitHub-Api-Version", "2022-11-28")
          .build()

      httpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          throw IOException("HTTP ${response.code} for $url")
        }
        response.body?.string() ?: ""
      }
    }

  private fun executeGet(url: String): String {
    val request =
      Request.Builder()
        .url(url)
        .header("Accept", "application/json, text/html, application/xml;q=0.9, */*;q=0.8")
        .build()

    httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw IOException("HTTP ${response.code} for $url")
      }
      return response.body?.string() ?: ""
    }
  }
}
