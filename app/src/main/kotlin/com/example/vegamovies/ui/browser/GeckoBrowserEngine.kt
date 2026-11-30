package com.example.vegamovies.ui.browser

import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.WebExtensionController

object GeckoBrowserEngine {

  private const val UBLOCK_ASSET_URI = "resource://android/assets/ublock/"
  private const val UBLOCK_EXT_ID = "uBlock0@raymondhill.net"

  @Volatile private var runtime: GeckoRuntime? = null
  private val uBlockInitDeferred = CompletableDeferred<Boolean>()

  private val _uBlockActive = MutableStateFlow(false)
  val uBlockActive: StateFlow<Boolean> = _uBlockActive.asStateFlow()

  @Synchronized
  fun getRuntime(context: Context): GeckoRuntime {
    runtime?.let { return it }

    // Use uBlock Origin + AdBlocker for ad/redirect filtering; disable Gecko Strict ETP so CDN scripts (e.g. hls.js) are never blocked.
    val contentBlocking =
      ContentBlocking.Settings.Builder()
        .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.NONE)
        .antiTracking(ContentBlocking.AntiTracking.NONE)
        .build()

    val settings =
      GeckoRuntimeSettings.Builder()
        .javaScriptEnabled(true)
        .webFontsEnabled(true)
        .contentBlocking(contentBlocking)
        .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_DARK)
        .extensionsProcessEnabled(true)
        .consoleOutput(false)
        .build()

    val created = GeckoRuntime.create(context.applicationContext, settings)
    runtime = created

    created.webExtensionController
      .ensureBuiltIn(UBLOCK_ASSET_URI, UBLOCK_EXT_ID)
      .accept(
        { ext ->
          if (ext != null) {
            created.webExtensionController.setAllowedInPrivateBrowsing(ext, true)
            created.webExtensionController.enable(ext, WebExtensionController.EnableSource.USER)
            _uBlockActive.value = true
            uBlockInitDeferred.complete(true)
          } else {
            uBlockInitDeferred.complete(false)
          }
        },
        { _ ->
          _uBlockActive.value = false
          uBlockInitDeferred.complete(false)
        },
      )

    return created
  }

  suspend fun awaitUBlockReady(timeoutMs: Long = 1500L): Boolean =
    withTimeoutOrNull(timeoutMs) { uBlockInitDeferred.await() } ?: _uBlockActive.value
}
