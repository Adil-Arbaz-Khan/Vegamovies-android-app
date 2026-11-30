package com.example.vegamovies.ui.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockerTest {

  @Test
  fun blocksKnownAdNetworksAndAllowsMovieHosts() {
    assertTrue(AdBlocker.isBlocked("https://gm.irruptbutment.com/rZYoqp2nxrUaGcD/151870"))
    assertTrue(AdBlocker.isBlocked("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"))
    assertTrue(AdBlocker.isBlocked("intent://something#Intent;end"))

    assertFalse(AdBlocker.isBlocked("https://vegamovies.latino/"))
    assertFalse(AdBlocker.isBlocked("https://rogmovies.beauty/"))
    assertFalse(AdBlocker.isBlocked("https://gokuhd.my/"))
    assertTrue(AdBlocker.isTrustedMirrorOrHost("https://rogmovies.beauty/test"))
    assertTrue(AdBlocker.isTrustedMirrorOrHost("https://gokuhd.my/test"))
    assertFalse(AdBlocker.isBlocked("https://nexdrive.beer/genxfm784776522937/"))
    assertFalse(AdBlocker.isBlocked("https://fastdl.beer/embed.php?download=abc"))
    assertFalse(AdBlocker.isBlocked("https://playdrive.vip/e/AQGiYxwACUuU5A"))
  }

  @Test
  fun blocksOffsitePopupRedirectsWhileAllowingDownloadMirrors() {
    assertTrue(
      AdBlocker.isUnwantedRedirect(
        currentUrl = "https://nexdrive.beer/genxfm784776522937/",
        targetUrl = "https://random-promo-ad.xyz/offer?clickid=123",
        isNewWindow = true,
        isRedirect = false,
      )
    )
    assertFalse(
      AdBlocker.isUnwantedRedirect(
        currentUrl = "https://nexdrive.beer/genxfm784776522937/",
        targetUrl = "https://fastdl.beer/embed.php?download=abc",
        isNewWindow = true,
        isRedirect = false,
      )
    )
    assertFalse(
      AdBlocker.isUnwantedRedirect(
        currentUrl = "https://one.vegadrive.app/s/abc",
        targetUrl = "https://one.vegadrive.me/d/abc/skydrop",
        isNewWindow = false,
        isRedirect = false,
      )
    )
  }
}
