package com.example.vegamovies.ui.browser

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vegamovies.data.download.VegaDownloadManager
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaEmerald
import com.example.vegamovies.ui.theme.VegaGold
import com.example.vegamovies.ui.theme.VegaOutline
import com.example.vegamovies.ui.theme.VegaRed
import com.example.vegamovies.ui.theme.VegaSurface
import com.example.vegamovies.ui.theme.VegaSurfaceElevated
import com.example.vegamovies.ui.theme.VegaTextPrimary
import com.example.vegamovies.ui.theme.VegaTextSecondary
import kotlinx.coroutines.delay
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebResponse

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

@Composable
fun AdFreeBrowserScreen(
  initialUrl: String,
  title: String,
  isWatchMode: Boolean,
  downloadManager: VegaDownloadManager,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val view = LocalView.current
  val activity = remember(context) { context.findActivity() }
  val uBlockActive by GeckoBrowserEngine.uBlockActive.collectAsStateWithLifecycle()

  var currentUrl by remember { mutableStateOf(initialUrl) }
  var pageTitle by remember { mutableStateOf(title) }
  var loadProgress by remember { mutableIntStateOf(0) }
  var blockedRedirectsCount by remember { mutableIntStateOf(0) }
  var lastBlockedUrl by remember { mutableStateOf<String?>(null) }
  var downloadBanner by remember { mutableStateOf<String?>(null) }
  var canGoBack by remember { mutableStateOf(false) }
  var isFullScreen by remember { mutableStateOf(isWatchMode) }
  var forceLandscape by remember { mutableStateOf(isWatchMode) }
  var showWatchControls by remember { mutableStateOf(true) }
  var controlsInteractionTick by remember { mutableIntStateOf(0) }
  var loadingTimedOut by remember { mutableStateOf(false) }
  val allowedOnceHosts = remember { mutableSetOf<String>() }

  // Timeout fallback so Watch Mode loading indicator never lingers indefinitely
  LaunchedEffect(initialUrl, isWatchMode) {
    if (isWatchMode) {
      delay(6000L)
      loadingTimedOut = true
    }
  }

  // Auto-hide watch controls after 3 seconds of inactivity so playback is completely unobstructed
  LaunchedEffect(isWatchMode, showWatchControls, controlsInteractionTick) {
    if (isWatchMode && showWatchControls) {
      delay(3000L)
      showWatchControls = false
    }
  }

  // Auto-dismiss download banner after 4 seconds
  LaunchedEffect(downloadBanner) {
    if (downloadBanner != null) {
      delay(4000L)
      downloadBanner = null
    }
  }

  // Landscape + immersive fullscreen when Watch Mode or player fullscreen is active
  DisposableEffect(forceLandscape, isFullScreen, activity) {
    val window = activity?.window
    val insetsController =
      if (window != null) WindowCompat.getInsetsController(window, view) else null

    if (forceLandscape) {
      activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    } else {
      activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    if (isFullScreen || isWatchMode) {
      insetsController?.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      insetsController?.hide(WindowInsetsCompat.Type.systemBars())
    }

    onDispose {
      activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      insetsController?.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  val runtime = remember { GeckoBrowserEngine.getRuntime(context) }

  val session = remember {
    val sessionSettings =
      GeckoSessionSettings.Builder()
        .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
        .useTrackingProtection(false)
        .allowJavascript(true)
        .build()

    GeckoSession(sessionSettings).apply {
      progressDelegate =
        object : GeckoSession.ProgressDelegate {
          override fun onProgressChange(session: GeckoSession, progress: Int) {
            loadProgress = progress
          }

          override fun onPageStart(session: GeckoSession, url: String) {
            currentUrl = url
          }
        }

      navigationDelegate =
        object : GeckoSession.NavigationDelegate {
          override fun onLocationChange(
            session: GeckoSession,
            url: String?,
            perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
            hasUserGesture: Boolean,
          ) {
            if (!url.isNullOrBlank()) currentUrl = url
          }

          override fun onCanGoBack(session: GeckoSession, canGoBackVal: Boolean) {
            canGoBack = canGoBackVal
          }

          override fun onLoadRequest(
            session: GeckoSession,
            request: GeckoSession.NavigationDelegate.LoadRequest,
          ): GeckoResult<AllowOrDeny> {
            val target = request.uri
            if (AdBlocker.isDirectFileUrl(target)) {
              downloadManager.enqueueDownload(url = target, title = title)
              downloadBanner = "Downloading $title to Downloads/Vegamovies"
              return GeckoResult.fromValue(AllowOrDeny.DENY)
            }

            val targetHost = AdBlocker.extractHost(target)
            if (targetHost in allowedOnceHosts) {
              return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            val isNewWindow = request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW
            if (
              AdBlocker.isUnwantedRedirect(
                currentUrl = currentUrl,
                targetUrl = target,
                isNewWindow = isNewWindow,
                isRedirect = request.isRedirect,
              )
            ) {
              blockedRedirectsCount++
              lastBlockedUrl = target
              return GeckoResult.fromValue(AllowOrDeny.DENY)
            }

            return GeckoResult.fromValue(AllowOrDeny.ALLOW)
          }

          override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession> {
            val host = AdBlocker.extractHost(uri)
            if (AdBlocker.isDirectFileUrl(uri)) {
              downloadManager.enqueueDownload(url = uri, title = title)
              downloadBanner = "Downloading $title to Downloads/Vegamovies"
              return GeckoResult.fromValue(null)
            }
            if (
              host in allowedOnceHosts ||
                !AdBlocker.isUnwantedRedirect(
                  currentUrl = currentUrl,
                  targetUrl = uri,
                  isNewWindow = true,
                  isRedirect = false,
                )
            ) {
              session.loadUri(uri)
            } else {
              blockedRedirectsCount++
              lastBlockedUrl = uri
            }
            return GeckoResult.fromValue(null)
          }
        }

      contentDelegate =
        object : GeckoSession.ContentDelegate {
          override fun onTitleChange(session: GeckoSession, newTitle: String?) {
            if (!newTitle.isNullOrBlank() && !newTitle.startsWith("http")) {
              pageTitle = newTitle
            }
          }

          override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
            isFullScreen = isWatchMode || fullScreen
            if (fullScreen) forceLandscape = true
          }

          override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
            val url = response.uri
            if (!AdBlocker.isBlocked(url)) {
              val disposition =
                response.headers.entries
                  .firstOrNull { it.key.equals("content-disposition", ignoreCase = true) }
                  ?.value
              val mime =
                response.headers.entries
                  .firstOrNull { it.key.equals("content-type", ignoreCase = true) }
                  ?.value
              downloadManager.enqueueDownload(
                url = url,
                title = title,
                contentDisposition = disposition,
                mimeType = mime,
              )
              downloadBanner = "Downloading $title to Downloads/Vegamovies"
            }
          }
        }

      open(runtime)
    }
  }

  // Wait briefly for uBlock Origin WebExtension activation before loading the target URL
  LaunchedEffect(session, initialUrl) {
    GeckoBrowserEngine.awaitUBlockReady(timeoutMs = 1500L)
    session.loadUri(initialUrl)
  }

  BackHandler {
    if (!isWatchMode && isFullScreen) {
      session.exitFullScreen()
    } else if (canGoBack) {
      session.goBack()
    } else {
      onClose()
    }
  }

  DisposableEffect(session) {
    onDispose {
      session.close()
    }
  }

  Box(
    modifier =
      modifier.fillMaxSize()
        .background(Color.Black)
        .let { m ->
          if (isFullScreen || isWatchMode) m
          else m.windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars)
        }
        .let { m ->
          if (!isWatchMode) m
          else {
            // Passively observe touches so tapping the video wakes the auto-hiding top controls without blocking GeckoView input
            m.pointerInput(Unit) {
              awaitPointerEventScope {
                while (true) {
                  val event = awaitPointerEvent(PointerEventPass.Initial)
                  if (event.type == PointerEventType.Press) {
                    showWatchControls = true
                    controlsInteractionTick++
                  }
                }
              }
            }
          }
        }
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      if (!isFullScreen && !isWatchMode) {
        Surface(color = VegaSurface, modifier = Modifier.fillMaxWidth()) {
          Column {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              IconButton(
                onClick = {
                  if (canGoBack) session.goBack() else onClose()
                }
              ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = VegaTextPrimary)
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = pageTitle,
                  style = MaterialTheme.typography.titleMedium,
                  color = VegaTextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  Icon(Icons.Rounded.Shield, contentDescription = null, tint = VegaEmerald, modifier = Modifier.size(12.dp))
                  val engineLabel =
                    if (uBlockActive) "Firefox Engine • uBlock Origin Active"
                    else "Firefox Engine • Redirect Guard"
                  val suffix = if (blockedRedirectsCount > 0) " • $blockedRedirectsCount blocked" else ""
                  Text(
                    text = "$engineLabel$suffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = VegaEmerald,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              IconButton(onClick = { session.reload() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = VegaTextSecondary)
              }
              IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close Browser", tint = VegaTextPrimary)
              }
            }

            if (loadProgress in 1..99) {
              LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = VegaCyan,
                trackColor = VegaSurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
              )
            }
          }
        }
      }

      AnimatedVisibility(visible = downloadBanner != null) {
        Surface(
          color = VegaEmerald.copy(alpha = 0.22f),
          modifier = Modifier.fillMaxWidth().clickable { downloadBanner = null },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = VegaEmerald, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
              text = downloadBanner.orEmpty(),
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
              modifier = Modifier.weight(1f),
            )
            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = Color.White, modifier = Modifier.size(16.dp))
          }
        }
      }

      AnimatedVisibility(visible = lastBlockedUrl != null) {
        val blocked = lastBlockedUrl.orEmpty()
        val blockedHost = AdBlocker.extractHost(blocked)
        Surface(color = VegaRed.copy(alpha = 0.18f), modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(Icons.Rounded.Block, contentDescription = null, tint = VegaRed, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(8.dp))
              Text(
                text = "Blocked redirect: $blockedHost",
                style = MaterialTheme.typography.labelSmall,
                color = VegaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
              if (!AdBlocker.isBlocked(blocked)) {
                Surface(
                  color = VegaGold.copy(alpha = 0.22f),
                  shape = RoundedCornerShape(6.dp),
                  modifier =
                    Modifier.clickable {
                      allowedOnceHosts.add(blockedHost)
                      lastBlockedUrl = null
                      session.loadUri(blocked)
                    },
                ) {
                  Text(
                    text = "Allow",
                    style = MaterialTheme.typography.labelSmall,
                    color = VegaGold,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }
              IconButton(onClick = { lastBlockedUrl = null }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = VegaTextSecondary, modifier = Modifier.size(16.dp))
              }
            }
          }
        }
      }

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        AndroidView(
          modifier = Modifier.fillMaxSize(),
          factory = { ctx ->
            object : FrameLayout(ctx) {
              override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (isWatchMode && ev.actionMasked == MotionEvent.ACTION_DOWN) {
                  showWatchControls = true
                  controlsInteractionTick++
                }
                return super.dispatchTouchEvent(ev)
              }
            }.apply {
              layoutParams =
                ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
              addView(
                GeckoView(ctx).apply {
                  layoutParams =
                    FrameLayout.LayoutParams(
                      FrameLayout.LayoutParams.MATCH_PARENT,
                      FrameLayout.LayoutParams.MATCH_PARENT,
                    )
                  coverUntilFirstPaint(android.graphics.Color.BLACK)
                  setSession(session)
                }
              )
            }
          },
        )

        // Centered loading feedback while Watch Mode initializes/loads stream
        if (isWatchMode && loadProgress < 80 && !loadingTimedOut) {
          Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(color = VegaCyan, strokeWidth = 3.dp)
            Text(
              text = if (uBlockActive) "Loading stream with uBlock Origin..." else "Preparing ad-free player...",
              style = MaterialTheme.typography.labelMedium,
              color = VegaTextSecondary,
            )
          }
        }
      }
    }

    // Minimal auto-hiding controls centered at top (clear of player title on left & share icon on right)
    if (isWatchMode) {
      AnimatedVisibility(
        visible = showWatchControls,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Surface(
            color = VegaBg.copy(alpha = 0.72f),
            shape = CircleShape,
            border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.8f)),
            modifier = Modifier.clickable(onClick = onClose),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Exit Player", tint = Color.White, modifier = Modifier.size(18.dp))
              Text("Exit", style = MaterialTheme.typography.labelMedium, color = Color.White)
              Icon(Icons.Rounded.Shield, contentDescription = null, tint = VegaEmerald, modifier = Modifier.size(14.dp))
              Text(
                text = if (uBlockActive) "uBlock" else "Ad-Free",
                style = MaterialTheme.typography.labelSmall,
                color = VegaEmerald,
              )
            }
          }

          Surface(
            color = VegaBg.copy(alpha = 0.72f),
            shape = CircleShape,
            border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.8f)),
            modifier =
              Modifier.size(40.dp).clickable {
                forceLandscape = !forceLandscape
                controlsInteractionTick++
              },
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.ScreenRotation, contentDescription = "Toggle Orientation", tint = Color.White, modifier = Modifier.size(18.dp))
            }
          }

          Surface(
            color = VegaBg.copy(alpha = 0.72f),
            shape = CircleShape,
            border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.8f)),
            modifier =
              Modifier.size(40.dp).clickable {
                session.reload()
                controlsInteractionTick++
              },
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.Refresh, contentDescription = "Reload Stream", tint = Color.White, modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    }
  }
}
