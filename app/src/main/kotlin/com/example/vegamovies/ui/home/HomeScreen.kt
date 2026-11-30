package com.example.vegamovies.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vegamovies.R
import com.example.vegamovies.data.VegaRepository
import com.example.vegamovies.data.config.SiteConfig
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaSource
import com.example.vegamovies.data.model.VegaCategories
import com.example.vegamovies.data.model.VegaSectionSpec
import com.example.vegamovies.data.update.AppUpdateChecker
import com.example.vegamovies.data.update.AppUpdateInfo
import com.example.vegamovies.ui.components.HeroCarousel
import com.example.vegamovies.ui.components.MediaRail
import com.example.vegamovies.ui.components.ShimmerCatalogPlaceholder
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaBlue
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaEmerald
import com.example.vegamovies.ui.theme.VegaGold
import com.example.vegamovies.ui.theme.VegaOutline
import com.example.vegamovies.ui.theme.VegaRed
import com.example.vegamovies.ui.theme.VegaSurface
import com.example.vegamovies.ui.theme.VegaSurfaceElevated
import com.example.vegamovies.ui.theme.VegaTextPrimary
import com.example.vegamovies.ui.theme.VegaTextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  repository: VegaRepository,
  onMovieClick: (MediaItem) -> Unit,
  onSearchClick: () -> Unit,
  onOpenSection: (VegaSectionSpec) -> Unit,
  onOpenNewReleasesTab: () -> Unit,
  onOpenForYouTab: () -> Unit,
  onDownloadUpdateApk: (url: String, title: String) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val catalog by repository.catalog.collectAsStateWithLifecycle()
  val tasteData by repository.tasteData.collectAsStateWithLifecycle()
  val recommendations by repository.recommendations.collectAsStateWithLifecycle()
  val appUpdateInfo by repository.appUpdateInfo.collectAsStateWithLifecycle()
  val isCheckingUpdate by repository.isCheckingUpdate.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val listState = rememberLazyListState()
  var showUpdateDialog by remember { mutableStateOf(false) }
  var updateDownloadStarted by remember { mutableStateOf(false) }

  val isScrolled by remember {
    derivedStateOf {
      listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 160
    }
  }
  val topBarBg by animateColorAsState(
    targetValue = if (isScrolled) VegaSurface.copy(alpha = 0.95f) else Color.Transparent,
    label = "topbar_bg",
  )

  val userRatings = remember(tasteData.ratings) { tasteData.ratings.mapValues { it.value.stars } }
  val watchlistIds = remember(tasteData.watchlist) { tasteData.watchlist.keys }
  val matchMap = remember(recommendations) { recommendations.associate { it.item.id to it.matchPercent } }
  val pickedItems = remember(recommendations) { recommendations.take(15).map { it.item } }
  val heroPool =
    remember(catalog.trending, catalog.newReleases) {
      val newIds = catalog.newReleases.map { it.id }.toSet()
      (catalog.trending.take(3) + catalog.newReleases.take(4))
        .distinctBy { it.id }
        .map { if (it.id in newIds) it.copy(isNewRelease = true) else it }
        .ifEmpty { catalog.newReleases }
    }

  BoxWithConstraints(modifier = modifier.fillMaxSize().background(VegaBg)) {
    val isTablet = maxWidth >= 600.dp
    val heroHeight = if (isTablet) 480.dp else 420.dp
    val cardWidth = if (isTablet) 148.dp else 124.dp

    if (catalog.isInitialLoading && catalog.newReleases.isEmpty()) {
      ShimmerCatalogPlaceholder(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars))
    } else if (catalog.errorMessage != null && catalog.newReleases.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Connection Issue",
            style = MaterialTheme.typography.headlineSmall,
            color = VegaTextPrimary,
          )
          Text(
            text = catalog.errorMessage ?: "Could not load catalog.",
            style = MaterialTheme.typography.bodyMedium,
            color = VegaTextSecondary,
          )
          Button(
            onClick = { scope.launch { repository.refreshAll(silent = false) } },
            colors = ButtonDefaults.buttonColors(containerColor = VegaBlue),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Retry Sync")
          }
        }
      }
    } else {
      PullToRefreshBox(
        isRefreshing = catalog.isRefreshing,
        onRefresh = { scope.launch { repository.refreshAll(silent = true) } },
        modifier = Modifier.fillMaxSize(),
      ) {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          item(key = "hero", contentType = "hero") {
            HeroCarousel(
              items = heroPool,
              watchlistIds = watchlistIds,
              matchScores = matchMap,
              heroHeight = heroHeight,
              onItemClick = {
                repository.recordView(it)
                onMovieClick(it)
              },
              onWatchOrDownloadClick = {
                repository.recordWatchOrDownload(it)
                onMovieClick(it)
              },
              onToggleWatchlist = { repository.toggleWatchlist(it) },
            )
          }

          // Primary Site Hubs: Vegamovies (Hollywood), Bollywood (rogmovies.beauty), Anime (gokuhd.my)
          item(key = "primary_source_hubs", contentType = "source_hubs") {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              VegaCategories.primaryHubs.forEach { hub ->
                val accent = sectionAccentColor(hub.title)
                val hubIcon =
                  when (hub.source) {
                    MediaSource.VEGAMOVIES -> Icons.Rounded.LocalMovies
                    MediaSource.ROGMOVIES -> Icons.Rounded.Star
                    MediaSource.GOKUHD -> Icons.Rounded.PlayCircle
                  }
                Surface(
                  color = VegaSurfaceElevated,
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                  modifier = Modifier.weight(1f).clickable { onOpenSection(hub) },
                ) {
                  Column(
                    modifier =
                      Modifier.background(
                        Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent))
                      ).padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(hubIcon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Text(
                      text = hub.title,
                      style = MaterialTheme.typography.labelLarge,
                      color = VegaTextPrimary,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                    )
                    Text(
                      text = hub.source.subtitle,
                      style = MaterialTheme.typography.labelSmall,
                      color = VegaTextSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }

          // Quick access strip for ALL curated sections (excluding xprimehub)
          item(key = "all_sections_hub", contentType = "hub") {
            LazyRow(
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(VegaCategories.allSections, key = { "sec_pill_${it.title}" }) { section ->
                val accent = sectionAccentColor(section.title)
                Surface(
                  color = VegaSurfaceElevated,
                  shape = RoundedCornerShape(20.dp),
                  border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                  modifier = Modifier.clickable { onOpenSection(section) },
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                  ) {
                    Box(
                      modifier = Modifier.size(6.dp).clip(CircleShape).background(accent)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                      text = section.title,
                      style = MaterialTheme.typography.labelMedium,
                      color = VegaTextPrimary,
                    )
                  }
                }
              }
            }
          }

          if (catalog.newlyDetectedCount > 0) {
            item(key = "fresh_banner") {
              AnimatedVisibility(visible = true, enter = fadeIn() + slideInVertically()) {
                Surface(
                  color = VegaRed.copy(alpha = 0.16f),
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, VegaRed.copy(alpha = 0.45f)),
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 16.dp)
                      .clickable {
                        repository.dismissNewReleaseBanner()
                        onOpenNewReleasesTab()
                      },
                ) {
                  Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                      Icon(Icons.Rounded.NewReleases, contentDescription = null, tint = VegaRed)
                      Spacer(Modifier.width(10.dp))
                      Text(
                        text = "${catalog.newlyDetectedCount} new release(s) just added on Vegamovies!",
                        style = MaterialTheme.typography.labelMedium,
                        color = VegaTextPrimary,
                      )
                    }
                    IconButton(onClick = { repository.dismissNewReleaseBanner() }) {
                      Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = VegaTextSecondary, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }
          }

          if (pickedItems.isNotEmpty()) {
            item(key = "picked_for_you", contentType = "rail") {
              MediaRail(
                title =
                  if (tasteData.ratings.isEmpty()) "Recommended For You"
                  else "Picked For Your Taste",
                items = pickedItems,
                userRatings = userRatings,
                matchScores = matchMap,
                accentColor = VegaEmerald,
                cardWidth = cardWidth,
                onItemClick = {
                  repository.recordView(it)
                  onMovieClick(it)
                },
                onSeeAllClick = onOpenForYouTab,
              )
            }
          }

          item(key = "new_releases", contentType = "rail") {
            MediaRail(
              title = "New Releases",
              items = catalog.newReleases,
              userRatings = userRatings,
              matchScores = matchMap,
              accentColor = VegaRed,
              cardWidth = cardWidth,
              onItemClick = {
                repository.recordView(it)
                onMovieClick(it)
              },
              onSeeAllClick = onOpenNewReleasesTab,
            )
          }

          item(key = "trending", contentType = "rail") {
            MediaRail(
              title = "Featured & Trending",
              items = catalog.trending,
              userRatings = userRatings,
              accentColor = VegaCyan,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("Featured & Trending", categoryId = VegaCategories.TRENDING)) },
            )
          }

          item(key = "netflix", contentType = "rail") {
            MediaRail(
              title = "Netflix",
              items = catalog.netflix,
              userRatings = userRatings,
              accentColor = VegaRed,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("Netflix", categoryId = VegaCategories.NETFLIX)) },
            )
          }

          item(key = "prime", contentType = "rail") {
            MediaRail(
              title = "Amazon Prime Video",
              items = catalog.primeVideo,
              userRatings = userRatings,
              accentColor = VegaCyan,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("Amazon Prime", categoryId = VegaCategories.AMAZON_PRIME)) },
            )
          }

          item(key = "kdrama", contentType = "rail") {
            MediaRail(
              title = "K-Drama",
              items = catalog.kdrama,
              userRatings = userRatings,
              accentColor = VegaGold,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("K-Drama", categoryId = VegaCategories.KOREAN_SERIES)) },
            )
          }

          item(key = "cdrama", contentType = "rail") {
            MediaRail(
              title = "C-Drama",
              items = catalog.cdrama,
              userRatings = userRatings,
              accentColor = VegaRed,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("C-Drama", categoryId = VegaCategories.CHINESE_SERIES)) },
            )
          }

          item(key = "bollywood", contentType = "rail") {
            MediaRail(
              title = "Bollywood & Hindi",
              items = catalog.bollywoodHindi,
              userRatings = userRatings,
              accentColor = VegaGold,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = {
                onOpenSection(
                  VegaSectionSpec(
                    title = "Bollywood",
                    categoryId = SiteConfig.ROGMOVIES_CAT_BOLLYWOOD,
                    source = MediaSource.ROGMOVIES,
                  )
                )
              },
            )
          }

          item(key = "disney_hotstar", contentType = "rail") {
            MediaRail(
              title = "Disney+ & JioHotstar",
              items = catalog.disneyHotstar,
              userRatings = userRatings,
              accentColor = VegaBlue,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("Disney+ & JioHotstar", categoryId = VegaCategories.JIOHOTSTAR)) },
            )
          }

          item(key = "dual_audio_movies", contentType = "rail") {
            MediaRail(
              title = "Dual Audio Movies",
              items = catalog.dualAudioMovies,
              userRatings = userRatings,
              accentColor = VegaBlue,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("Dual Audio Movies", categoryId = VegaCategories.DUAL_AUDIO_MOVIES)) },
            )
          }

          item(key = "series", contentType = "rail") {
            MediaRail(
              title = "Web Series",
              items = catalog.series,
              userRatings = userRatings,
              accentColor = VegaBlue,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("Web Series", categoryId = VegaCategories.DUAL_AUDIO_SERIES)) },
            )
          }

          item(key = "anime", contentType = "rail") {
            MediaRail(
              title = "Anime",
              items = catalog.anime,
              userRatings = userRatings,
              accentColor = VegaEmerald,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = {
                onOpenSection(
                  VegaSectionSpec(
                    title = "Anime",
                    pathSuffix = SiteConfig.GOKUHD_PATH_HOME,
                    source = MediaSource.GOKUHD,
                  )
                )
              },
            )
          }

          item(key = "apple_tv", contentType = "rail") {
            MediaRail(
              title = "Apple TV+",
              items = catalog.appleTv,
              userRatings = userRatings,
              accentColor = VegaCyan,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("Apple TV+", categoryId = VegaCategories.APPLE_TV)) },
            )
          }

          item(key = "4k", contentType = "rail") {
            MediaRail(
              title = "2160p 4K Ultra HD",
              items = catalog.ultraHd4k,
              userRatings = userRatings,
              accentColor = VegaGold,
              cardWidth = cardWidth,
              onItemClick = { repository.recordView(it); onMovieClick(it) },
              onSeeAllClick = { onOpenSection(VegaSectionSpec("2160p 4K Ultra HD", categoryId = VegaCategories.ULTRA_HD_4K)) },
            )
          }
        }
      }
    }

    // Scroll-reactive translucent top bar with official cropped Vegamovies brand icon
    Column(
      modifier =
        Modifier.align(Alignment.TopCenter)
          .fillMaxWidth()
          .background(
            if (isScrolled) Brush.verticalGradient(listOf(topBarBg, topBarBg))
            else Brush.verticalGradient(listOf(VegaBg.copy(alpha = 0.88f), Color.Transparent))
          )
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier =
            Modifier.clip(RoundedCornerShape(12.dp))
              .clickable {
                updateDownloadStarted = false
                showUpdateDialog = true
                scope.launch { repository.checkForAppUpdate() }
              }
              .padding(end = 6.dp, top = 2.dp, bottom = 2.dp),
        ) {
          Box {
            Image(
              painter = painterResource(R.drawable.ic_vega_brand),
              contentDescription = "Vegamovies • Check Updates",
              modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)),
            )
            if (appUpdateInfo?.isUpdateAvailable == true) {
              Box(
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(VegaBg)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(VegaRed)
              )
            }
          }
          Text(
            text =
              buildAnnotatedString {
                withStyle(SpanStyle(color = VegaTextPrimary, fontWeight = FontWeight.ExtraBold)) { append("VEGA") }
                withStyle(SpanStyle(color = VegaCyan, fontWeight = FontWeight.Bold)) { append("MOVIES") }
              },
            style = MaterialTheme.typography.titleMedium,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Surface(
            color = VegaSurfaceElevated.copy(alpha = 0.85f),
            shape = CircleShape,
            border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.7f)),
            modifier = Modifier.height(44.dp).clickable(onClick = onOpenForYouTab),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = VegaEmerald, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(5.dp))
              Text(
                text = if (tasteData.ratings.isEmpty()) "Taste AI" else "${tasteData.ratings.size} Rated",
                style = MaterialTheme.typography.labelMedium,
                color = VegaTextPrimary,
              )
            }
          }

          Surface(
            color = VegaSurfaceElevated.copy(alpha = 0.88f),
            shape = CircleShape,
            border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.7f)),
            modifier = Modifier.size(44.dp).clickable(onClick = onSearchClick),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.Search, contentDescription = "Search", tint = VegaTextPrimary, modifier = Modifier.size(21.dp))
            }
          }
        }
      }
      if (isScrolled) {
        HorizontalDivider(color = VegaOutline.copy(alpha = 0.45f), thickness = 0.5.dp)
      }
    }

    if (showUpdateDialog) {
      AppUpdateDialog(
        currentVersion = repository.appVersionName,
        updateInfo = appUpdateInfo,
        isChecking = isCheckingUpdate,
        downloadStarted = updateDownloadStarted,
        onDismiss = { showUpdateDialog = false },
        onRecheck = { scope.launch { repository.checkForAppUpdate() } },
        onDownloadDirectApk = { url, title ->
          updateDownloadStarted = true
          onDownloadUpdateApk(url, title)
        },
        onOpenUrlInBrowser = { url ->
          runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
          }
        },
      )
    }
  }
}

@Composable
private fun AppUpdateDialog(
  currentVersion: String,
  updateInfo: AppUpdateInfo?,
  isChecking: Boolean,
  downloadStarted: Boolean,
  onDismiss: () -> Unit,
  onRecheck: () -> Unit,
  onDownloadDirectApk: (url: String, title: String) -> Unit,
  onOpenUrlInBrowser: (url: String) -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      color = VegaSurface,
      shape = RoundedCornerShape(20.dp),
      border = BorderStroke(1.dp, VegaOutline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(
              painter = painterResource(R.drawable.ic_vega_brand),
              contentDescription = null,
              modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)),
            )
            Column {
              Text(
                text = "Vegamovies Updates",
                style = MaterialTheme.typography.titleMedium,
                color = VegaTextPrimary,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Installed: v$currentVersion",
                style = MaterialTheme.typography.labelSmall,
                color = VegaCyan,
              )
            }
          }
          IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = VegaTextSecondary)
          }
        }

        if (isChecking && updateInfo == null) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(vertical = 8.dp),
          ) {
            CircularProgressIndicator(color = VegaCyan, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text("Checking GitHub releases...", style = MaterialTheme.typography.bodyMedium, color = VegaTextSecondary)
          }
        } else if (updateInfo?.isUpdateAvailable == true) {
          val directUrl = updateInfo.apkDownloadUrl ?: updateInfo.htmlUrl
          val sizeLabel = AppUpdateChecker.formatSizeMb(updateInfo.apkSizeBytes)
          Surface(
            color = VegaRed.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, VegaRed.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = VegaRed)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Update Available (${updateInfo.latestTag})",
                  style = MaterialTheme.typography.titleSmall,
                  color = VegaTextPrimary,
                  fontWeight = FontWeight.Bold,
                )
                val sub =
                  listOfNotNull(
                    updateInfo.apkFileName,
                    sizeLabel.takeIf { it.isNotBlank() },
                  ).joinToString(" • ").ifBlank { updateInfo.releaseTitle }
                Text(sub, style = MaterialTheme.typography.labelSmall, color = VegaTextSecondary)
              }
            }
          }

          if (updateInfo.releaseNotes.isNotBlank()) {
            Text(
              text = updateInfo.releaseNotes,
              style = MaterialTheme.typography.bodySmall,
              color = VegaTextSecondary,
              modifier = Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState()),
            )
          }

          Surface(
            color = VegaSurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().clickable { onOpenUrlInBrowser(directUrl) },
          ) {
            Text(
              text = directUrl,
              style = MaterialTheme.typography.labelSmall,
              color = VegaCyan,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
          }

          if (downloadStarted) {
            Text(
              text = "Downloading APK to Downloads/Vegamovies — open the notification or My List → Downloads to install.",
              style = MaterialTheme.typography.labelMedium,
              color = VegaEmerald,
            )
          }

          if (updateInfo.apkDownloadUrl != null) {
            Button(
              onClick = { onDownloadDirectApk(updateInfo.apkDownloadUrl, "Vegamovies ${updateInfo.latestTag}") },
              colors = ButtonDefaults.buttonColors(containerColor = VegaRed, contentColor = Color.White),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Download Update APK", fontWeight = FontWeight.Bold)
            }
          }

          OutlinedButton(
            onClick = { onOpenUrlInBrowser(directUrl) },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, VegaOutline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = VegaCyan, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Direct Download Link (Browser)", color = VegaCyan)
          }
        } else if (updateInfo != null) {
          Surface(
            color = VegaEmerald.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, VegaEmerald.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = VegaEmerald)
              Column {
                Text(
                  text = "You're up to date",
                  style = MaterialTheme.typography.titleSmall,
                  color = VegaTextPrimary,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "Latest release on GitHub: ${updateInfo.latestTag}",
                  style = MaterialTheme.typography.labelSmall,
                  color = VegaTextSecondary,
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onRecheck,
              enabled = !isChecking,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, VegaOutline),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = null, tint = VegaCyan, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (isChecking) "Checking..." else "Check Again", color = VegaTextPrimary)
            }
            OutlinedButton(
              onClick = { onOpenUrlInBrowser(updateInfo.htmlUrl) },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, VegaOutline),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = VegaCyan, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Releases", color = VegaCyan)
            }
          }
        } else {
          Text(
            text = "Unable to check GitHub releases right now. Check your internet connection and retry.",
            style = MaterialTheme.typography.bodySmall,
            color = VegaTextSecondary,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onRecheck,
              colors = ButtonDefaults.buttonColors(containerColor = VegaBlue),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text("Retry")
            }
            OutlinedButton(
              onClick = { onOpenUrlInBrowser(SiteConfig.GITHUB_RELEASES_PAGE) },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, VegaOutline),
              modifier = Modifier.weight(1f),
            ) {
              Text("Releases", color = VegaCyan)
            }
          }
        }
      }
    }
  }
}

private fun sectionAccentColor(title: String): Color =
  when {
    title.contains("Netflix", ignoreCase = true) -> VegaRed
    title.contains("Amazon", ignoreCase = true) || title.contains("Disney", ignoreCase = true) -> VegaCyan
    title.contains("K-Drama", ignoreCase = true) || title.contains("4K", ignoreCase = true) || title.contains("Bollywood", ignoreCase = true) -> VegaGold
    title.contains("Anime", ignoreCase = true) || title.contains("C-Drama", ignoreCase = true) -> VegaEmerald
    else -> VegaBlue
  }
