package com.example.vegamovies.ui.browser

import com.example.vegamovies.data.config.SiteConfig
import java.net.URI

object AdBlocker {

  private val BLOCKED_HOST_SUBSTRINGS =
    listOf(
      "doubleclick.net",
      "googlesyndication.com",
      "googleadservices.com",
      "googletagmanager.com",
      "google-analytics.com",
      "adservice.google",
      "irruptbutment.com",
      "popads.net",
      "popcash.net",
      "propellerads",
      "propu.sh",
      "adsterra",
      "highperformanceformat",
      "profitablecpmrate",
      "monetag",
      "hilltopads",
      "clickadu",
      "exoclick",
      "juicyads",
      "trafficjunky",
      "admaven",
      "mgid.com",
      "taboola.com",
      "outbrain.com",
      "histats.com",
      "onclickalgo",
      "acscdn.com",
      "revenuehits",
      "betterbanners",
      "adnxs.com",
      "criteo.com",
      "pubmatic.com",
      "rubiconproject.com",
      "openx.net",
      "casalemedia.com",
      "yandex.ru",
      "mc.yandex",
      "facebook.net",
      "connect.facebook",
      "ads-twitter",
      "cloudflareinsights.com",
      "adskeeper",
      "bidvertiser",
      "chaturbate",
      "stripchat",
      "1xbet",
      "betway",
      "parimatch",
      "mostbet",
      "melbet",
      "stake.com",
      "luckyads",
      "tsyndicate",
      "a-ads.com",
      "realsrv.com",
      "bidgear",
      "infolinks",
      "vignette",
      "al5sm.com",
      "voe-network",
      "tsyndicate.com",
      "wpadmngr.com",
      "notifpush",
      "pushnami",
      "pubfuture",
      "adcash",
      "popmyads",
      "ero-advertising",
      "galaksion",
      "richads",
      "evadav",
      "kadam",
      "rollerads",
    )

  private val BLOCKED_URL_PATTERNS =
    listOf(
      "/popunder",
      "/popup",
      "/ads.js",
      "/adserver",
      "/pagead/",
      "/prebid",
      "/vast.xml",
      "show_ads",
      "banner_ad",
      "clickid=",
      "zoneid=",
      "bannerid=",
    )

  private val TRUSTED_HOST_SUBSTRINGS =
    listOf(
      "vegamovies",
      "rogmovies",
      "gokuhd",
      "nexdrive",
      "fastdl",
      "vcloud",
      "vegadrive",
      "filebee",
      "playdrive",
      "gdflix",
      "gdtot",
      "hubcloud",
      "hubdrive",
      "filepress",
      "skydrop",
      "transferit",
      "telegram",
      "t.me",
      "drive.google",
      "googleusercontent",
      "workers.dev",
      "r2.dev",
      "pixeldrain",
      "buzzheavier",
      "gofile",
      "mediafire",
      "mega.nz",
      "1fichier",
      "streamtape",
      "dood",
      "mixdrop",
      "tmdb.org",
      "imdb.com",
      "jsdelivr.net",
      "cloudflare.com",
      "challenges.cloudflare.com",
    )

  private val SUSPICIOUS_POPUP_TLDS =
    listOf(".xyz", ".top", ".buzz", ".click", ".cam", ".cfd", ".icu", ".shop", ".club", ".online", ".site", ".cyou", ".sbs", ".mom", ".lol")

  fun extractHost(url: String?): String {
    if (url.isNullOrBlank()) return ""
    return runCatching { URI(url).host.orEmpty().lowercase() }
      .getOrElse { url.substringAfter("://", "").substringBefore("/").substringBefore("?").lowercase() }
  }

  fun isTrustedMirrorOrHost(url: String?): Boolean {
    val host = extractHost(url)
    if (host.isBlank()) return false
    if (SiteConfig.allBaseHosts().any { baseHost -> host == baseHost || host.endsWith(".$baseHost") }) {
      return true
    }
    return TRUSTED_HOST_SUBSTRINGS.any { host.contains(it) }
  }

  fun isBlocked(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.lowercase()
    if (
      lower.startsWith("intent:") ||
        lower.startsWith("market:") ||
        lower.startsWith("tel:") ||
        lower.startsWith("sms:") ||
        lower.startsWith("whatsapp:") ||
        lower.startsWith("tg:")
    ) {
      return true
    }
    val host = extractHost(lower)
    if (BLOCKED_HOST_SUBSTRINGS.any { host.contains(it) || lower.contains(it) }) {
      return true
    }
    if (BLOCKED_URL_PATTERNS.any { lower.contains(it) }) {
      return true
    }
    return false
  }

  /**
   * Returns true when a navigation/popup attempts to bounce off-site to an unknown or suspicious
   * ad/redirect domain instead of staying on the current host or moving to a known download/stream host.
   */
  fun isUnwantedRedirect(currentUrl: String?, targetUrl: String?, isNewWindow: Boolean, isRedirect: Boolean): Boolean {
    if (targetUrl.isNullOrBlank()) return false
    if (isBlocked(targetUrl)) return true
    val lower = targetUrl.lowercase()
    if (lower.startsWith("about:") || lower.startsWith("blob:") || lower.startsWith("data:")) return false

    val currentHost = extractHost(currentUrl)
    val targetHost = extractHost(targetUrl)
    if (targetHost.isBlank()) return false

    // Same root domain is always allowed (e.g. one.vegadrive.app -> one.vegadrive.me / sub.host.com)
    val currentRoot = rootDomain(currentHost)
    val targetRoot = rootDomain(targetHost)
    if (currentRoot.isNotBlank() && currentRoot == targetRoot) return false

    // Trusted movie/mirror/CDN hosts are allowed
    if (isTrustedMirrorOrHost(targetUrl)) return false

    // Direct video/archive file links are always allowed (handled by download manager)
    if (isDirectFileUrl(targetUrl)) return false

    // Unknown off-site popup windows or redirect chains to suspicious TLDs are blocked by default
    if (isNewWindow) return true
    if (isRedirect && SUSPICIOUS_POPUP_TLDS.any { targetHost.endsWith(it) }) return true
    if (SUSPICIOUS_POPUP_TLDS.any { targetHost.endsWith(it) }) return true

    return false
  }

  fun isDirectFileUrl(url: String): Boolean {
    val lower = url.lowercase().substringBefore("?")
    return lower.endsWith(".mkv") ||
      lower.endsWith(".mp4") ||
      lower.endsWith(".avi") ||
      lower.endsWith(".zip") ||
      lower.endsWith(".rar") ||
      url.lowercase().contains("response-content-disposition=attachment")
  }

  private fun rootDomain(host: String): String {
    val parts = host.split('.').filter { it.isNotBlank() }
    return if (parts.size >= 2) "${parts[parts.size - 2]}.${parts.last()}" else host
  }
}
