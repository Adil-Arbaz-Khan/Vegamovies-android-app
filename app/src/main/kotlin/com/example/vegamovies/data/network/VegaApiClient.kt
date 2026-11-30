package com.example.vegamovies.data.network

import com.example.vegamovies.data.model.MediaItem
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
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Cache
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
      .url("https://1.1.1.1/dns-query".toHttpUrl())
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
    if (host.contains("imgbb.fit") || host.contains("vegamovies")) {
      builder.header("Referer", "$BASE_URL/")
    }
    chain.proceed(builder.build())
  }

  val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .dns(fallbackDns)
      .addInterceptor(headersInterceptor)
      .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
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

  companion object {
    const val BASE_URL = "https://vegamovies.latino"
    private const val WP_POSTS_URL = "$BASE_URL/wp-json/wp/v2/posts"
    private const val FIELDS =
      "id,date,modified,slug,link,title,content,excerpt,categories,class_list,fifu_image_url,_links,_embedded"
    private const val USER_AGENT =
      "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
  }

  suspend fun fetchPosts(
    page: Int = 1,
    perPage: Int = 20,
    categoryId: Int? = null,
    searchQuery: String? = null,
    orderBy: String = "date",
    afterIso: String? = null,
    markAsNew: Boolean = false,
  ): List<MediaItem> =
    withContext(Dispatchers.IO) {
      val urlBuilder =
        StringBuilder(
          "$WP_POSTS_URL?per_page=$perPage&page=$page&_embed=wp:featuredmedia&_fields=$FIELDS&orderby=$orderBy&order=desc"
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
      dtos.map { VegaPostParser.toMediaItem(it, isNew = markAsNew) }
    }

  suspend fun fetchPostById(id: Long): MediaItem? =
    withContext(Dispatchers.IO) {
      runCatching {
        val body = executeGet("$WP_POSTS_URL/$id?_embed=wp:featuredmedia&_fields=$FIELDS")
        val dto = json.decodeFromString<WpPostDto>(body)
        VegaPostParser.toMediaItem(dto)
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

  private fun executeGet(url: String): String {
    val request =
      Request.Builder()
        .url(url)
        .header("Accept", "application/json, text/html;q=0.9, */*;q=0.8")
        .build()

    httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw IOException("HTTP ${response.code} for $url")
      }
      return response.body?.string() ?: ""
    }
  }
}
