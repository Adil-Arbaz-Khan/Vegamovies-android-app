package com.example.vegamovies.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.size.Size
import com.example.vegamovies.data.VegaRepository
import com.example.vegamovies.data.model.DownloadLink
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.ResolvedMirror
import com.example.vegamovies.ui.components.InteractiveStarRatingBar
import com.example.vegamovies.ui.components.MediaRail
import com.example.vegamovies.ui.components.VegaPosterImage
import com.example.vegamovies.ui.components.ratingReactionLabel
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaBlue
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaEmerald
import com.example.vegamovies.ui.theme.VegaGold
import com.example.vegamovies.ui.theme.VegaOutline
import com.example.vegamovies.ui.theme.VegaRed
import com.example.vegamovies.ui.theme.VegaSurface
import com.example.vegamovies.ui.theme.VegaSurfaceElevated
import com.example.vegamovies.ui.theme.VegaSurfaceHighlight
import com.example.vegamovies.ui.theme.VegaTextPrimary
import com.example.vegamovies.ui.theme.VegaTextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
  movieId: Long,
  repository: VegaRepository,
  onBack: () -> Unit,
  onMovieClick: (MediaItem) -> Unit,
  onOpenBrowser: (url: String, title: String, isWatchMode: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val observedItem by repository.observeItem(movieId).collectAsStateWithLifecycle(initialValue = repository.getItemSync(movieId))
  var fetchedFallback by remember(movieId) { mutableStateOf<MediaItem?>(null) }
  var fetchFailed by remember(movieId) { mutableStateOf(false) }

  LaunchedEffect(movieId) {
    if (observedItem == null) {
      val loaded = repository.loadItemById(movieId)
      if (loaded != null) fetchedFallback = loaded
      else fetchFailed = true
    }
  }

  val currentItem = observedItem ?: fetchedFallback
  if (currentItem == null) {
    Box(modifier = modifier.fillMaxSize().background(VegaBg)) {
      if (fetchFailed) {
        Column(
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("Unable to load title details.", style = MaterialTheme.typography.titleMedium, color = VegaTextPrimary)
          Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = VegaBlue)) {
            Text("Go Back")
          }
        }
      } else {
        CircularProgressIndicator(color = VegaCyan, modifier = Modifier.align(Alignment.Center))
      }

      DetailBackOverlay(onBack = onBack, modifier = Modifier.align(Alignment.TopStart))
    }
    return
  }

  var isEnrichingLinks by remember(movieId) { mutableStateOf(false) }

  LaunchedEffect(currentItem.id) {
    if (currentItem.downloadGroups.isEmpty() && currentItem.watchOnlineUrl == null) {
      isEnrichingLinks = true
      val enriched = repository.enrichItemDetailsIfNeeded(currentItem)
      repository.prefetchMirrorsForItem(enriched)
      isEnrichingLinks = false
    } else {
      repository.prefetchMirrorsForItem(currentItem)
    }
  }

  val catalog by repository.catalog.collectAsStateWithLifecycle()
  val tasteData by repository.tasteData.collectAsStateWithLifecycle()
  val recommendations by repository.recommendations.collectAsStateWithLifecycle()
  val haptics = LocalHapticFeedback.current
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()

  val userStars = tasteData.ratings[currentItem.id]?.stars
  val inWatchlist = currentItem.id in tasteData.watchlist
  val matchPct = recommendations.firstOrNull { it.item.id == currentItem.id }?.matchPercent
  val userRatings = remember(tasteData.ratings) { tasteData.ratings.mapValues { it.value.stars } }

  var selectedDownloadLink by remember { mutableStateOf<DownloadLink?>(null) }
  var resolvedMirrors by remember { mutableStateOf<List<ResolvedMirror>>(emptyList()) }
  var isResolvingMirrors by remember { mutableStateOf(false) }

  fun openMirrorSheet(link: DownloadLink) {
    repository.recordWatchOrDownload(currentItem)
    selectedDownloadLink = link
    val cached = repository.getCachedMirrors(link.url)
    if (cached != null) {
      resolvedMirrors = cached
      isResolvingMirrors = false
    } else {
      resolvedMirrors = emptyList()
      isResolvingMirrors = true
      scope.launch {
        resolvedMirrors = runCatching { repository.resolveMirrors(link.url) }.getOrDefault(emptyList())
        isResolvingMirrors = false
      }
    }
  }

  val moreLikeThis =
    remember(currentItem.id, catalog.newReleases, catalog.trending, catalog.dualAudioMovies, catalog.series) {
      (catalog.trending + catalog.newReleases + catalog.dualAudioMovies + catalog.series)
        .distinctBy { it.id }
        .filter { it.id != currentItem.id }
        .sortedByDescending { cand ->
          val sharedGenres = cand.genres.intersect(currentItem.genres.toSet()).size * 2
          val sameType = if (cand.mediaType == currentItem.mediaType) 1 else 0
          sharedGenres + sameType
        }
        .take(12)
    }

  Box(modifier = modifier.fillMaxSize().background(VegaBg)) {
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 36.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      item(key = "detail_hero") {
        Box(modifier = Modifier.fillMaxWidth().height(340.dp)) {
          VegaPosterImage(
            primaryUrl = currentItem.backdropUrl ?: currentItem.posterUrl,
            fallbackUrl = currentItem.posterUrl,
            title = currentItem.title,
            targetSize = Size(960, 640),
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colorStops =
                      arrayOf(
                        0.0f to VegaBg.copy(alpha = 0.72f),
                        0.45f to VegaBg.copy(alpha = 0.35f),
                        0.82f to VegaBg.copy(alpha = 0.90f),
                        1.0f to VegaBg,
                      )
                  )
                )
          )

          Row(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom,
          ) {
            VegaPosterImage(
              primaryUrl = currentItem.posterUrl,
              fallbackUrl = currentItem.fallbackPosterUrl,
              title = currentItem.title,
              targetSize = Size(340, 510),
              modifier =
                Modifier.width(112.dp)
                  .aspectRatio(0.67f)
                  .clip(RoundedCornerShape(14.dp))
                  .border(1.5.dp, VegaOutline, RoundedCornerShape(14.dp)),
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (matchPct != null) {
                  Surface(color = VegaEmerald.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                      text = "$matchPct% Match",
                      style = MaterialTheme.typography.labelSmall,
                      color = VegaEmerald,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
                Surface(color = VegaBlue.copy(alpha = 0.25f), shape = RoundedCornerShape(6.dp)) {
                  Text(
                    text = currentItem.primaryQuality,
                    style = MaterialTheme.typography.labelSmall,
                    color = VegaCyan,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
                if (currentItem.imdbRating != null) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                      Modifier.background(VegaGold.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                  ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = VegaGold, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("${currentItem.imdbRating}", style = MaterialTheme.typography.labelSmall, color = VegaGold)
                  }
                }
              }

              Text(
                text = currentItem.title,
                style = MaterialTheme.typography.headlineSmall,
                color = VegaTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )

              val meta =
                buildList {
                  currentItem.year?.let { add(it.toString()) }
                  currentItem.seasonInfo?.let { add(it) }
                  if (currentItem.languages.isNotEmpty()) add(currentItem.languages.joinToString(" + "))
                }.joinToString(" • ")

              if (meta.isNotBlank()) {
                Text(meta, style = MaterialTheme.typography.bodyMedium, color = VegaTextSecondary)
              }
            }
          }
        }
      }

      // Action buttons: Watch Now + Quick Download + My List
      item(key = "actions") {
        val firstDownloadLink = currentItem.downloadGroups.firstOrNull()?.links?.firstOrNull()
        val hasTags = currentItem.genres.isNotEmpty() || currentItem.platforms.isNotEmpty()
        val hasSynopsis = currentItem.synopsis.isNotBlank()
        val hasStills = currentItem.screenshots.any { it != currentItem.posterUrl }
        val downloadsHeaderIndex =
          3 + (if (hasTags) 1 else 0) + (if (hasSynopsis) 1 else 0) + (if (hasStills) 1 else 0)

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (currentItem.watchOnlineUrl != null) {
            Button(
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                repository.recordWatchOrDownload(currentItem)
                onOpenBrowser(currentItem.watchOnlineUrl, currentItem.title, true)
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
              Spacer(Modifier.width(5.dp))
              Text("Watch Now", fontWeight = FontWeight.Bold, maxLines = 1)
            }
          }

          if (firstDownloadLink != null) {
            Button(
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (currentItem.downloadGroups.size > 1) {
                  scope.launch { listState.animateScrollToItem(downloadsHeaderIndex) }
                } else {
                  openMirrorSheet(firstDownloadLink)
                }
              },
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = if (currentItem.watchOnlineUrl == null) VegaBlue else VegaSurfaceHighlight,
                  contentColor = Color.White,
                ),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
              modifier = if (currentItem.watchOnlineUrl == null) Modifier.weight(1f) else Modifier,
            ) {
              Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(5.dp))
              Text("Download", fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
          }

          OutlinedButton(
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              repository.toggleWatchlist(currentItem)
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (inWatchlist) VegaCyan else VegaOutline),
            colors =
              ButtonDefaults.outlinedButtonColors(
                containerColor = VegaSurfaceElevated,
                contentColor = if (inWatchlist) VegaCyan else VegaTextPrimary,
              ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
          ) {
            Icon(if (inWatchlist) Icons.Rounded.Check else Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (inWatchlist) "Saved" else "List", maxLines = 1)
          }
        }
      }

      item(key = "rating_card") {
        Surface(
          color = VegaSurfaceElevated,
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.65f)),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Rate This Title",
                style = MaterialTheme.typography.titleMedium,
                color = VegaTextPrimary,
                fontWeight = FontWeight.Bold,
              )
              if (userStars != null) {
                Text(
                  text = "Clear",
                  style = MaterialTheme.typography.labelMedium,
                  color = VegaCyan,
                  modifier =
                    Modifier.clip(RoundedCornerShape(6.dp))
                      .clickable { repository.clearRating(currentItem.id) }
                      .padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            InteractiveStarRatingBar(
              currentStars = userStars,
              onRate = { stars -> repository.rateItem(currentItem, stars) },
            )

            Text(
              text = ratingReactionLabel(userStars),
              style = MaterialTheme.typography.labelMedium,
              color = if (userStars != null) VegaGold else VegaTextSecondary,
            )
          }
        }
      }

      if (currentItem.genres.isNotEmpty() || currentItem.platforms.isNotEmpty()) {
        item(key = "tags") {
          FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            currentItem.platforms.forEach { p ->
              Surface(color = VegaRed.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                Text(p, style = MaterialTheme.typography.labelSmall, color = VegaRed, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
              }
            }
            currentItem.genres.forEach { g ->
              Surface(color = VegaSurfaceHighlight, shape = RoundedCornerShape(8.dp)) {
                Text(g, style = MaterialTheme.typography.labelSmall, color = VegaTextSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
              }
            }
          }
        }
      }

      if (currentItem.synopsis.isNotBlank()) {
        item(key = "synopsis") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text("Storyline", style = MaterialTheme.typography.titleMedium, color = VegaTextPrimary, fontWeight = FontWeight.Bold)
            Text(currentItem.synopsis, style = MaterialTheme.typography.bodyMedium, color = VegaTextSecondary)
          }
        }
      }

      val stills = currentItem.screenshots.filter { it != currentItem.posterUrl }
      if (stills.isNotEmpty()) {
        item(key = "screenshots") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Preview Stills",
              style = MaterialTheme.typography.titleMedium,
              color = VegaTextPrimary,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
            LazyRow(
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(stills) { url ->
                AsyncImage(
                  model = url,
                  contentDescription = "Preview",
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.width(240.dp)
                      .height(136.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(VegaSurfaceElevated),
                )
              }
            }
          }
        }
      }

      item(key = "downloads_header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Download Links", style = MaterialTheme.typography.titleMedium, color = VegaTextPrimary, fontWeight = FontWeight.Bold)
            Text("Opens in uBlock-protected browser with direct download", style = MaterialTheme.typography.labelSmall, color = VegaEmerald)
          }
          Icon(Icons.Rounded.Shield, contentDescription = null, tint = VegaEmerald, modifier = Modifier.size(20.dp))
        }
      }

      if (isEnrichingLinks && currentItem.downloadGroups.isEmpty()) {
        item(key = "enriching_links") {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(color = VegaCyan, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
              text = "Fetching download & watch links from ${currentItem.source.displayName}...",
              style = MaterialTheme.typography.labelMedium,
              color = VegaTextSecondary,
            )
          }
        }
      } else if (currentItem.downloadGroups.isEmpty()) {
        item(key = "fallback_post_link") {
          OutlinedButton(
            onClick = { onOpenBrowser(currentItem.postUrl, currentItem.title, false) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.Language, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Open Source Page in Ad-Free Browser")
          }
        }
      } else {
        items(currentItem.downloadGroups) { group ->
          Surface(
            color = VegaSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = group.heading,
                  style = MaterialTheme.typography.labelMedium,
                  color = VegaTextPrimary,
                  modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Surface(color = VegaBlue.copy(alpha = 0.25f), shape = RoundedCornerShape(6.dp)) {
                  Text(
                    text = listOfNotNull(group.qualityBadge, group.sizeBadge).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = VegaCyan,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                group.links.forEach { link ->
                  Button(
                    onClick = { openMirrorSheet(link) },
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = VegaSurfaceHighlight,
                        contentColor = VegaTextPrimary,
                      ),
                    border = BorderStroke(1.dp, VegaCyan.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                  ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = VegaCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(link.label, style = MaterialTheme.typography.labelMedium)
                  }
                }
              }
            }
          }
        }
      }

      if (moreLikeThis.isNotEmpty()) {
        item(key = "more_like_this") {
          MediaRail(
            title = "More Like This",
            items = moreLikeThis,
            userRatings = userRatings,
            accentColor = VegaBlue,
            onItemClick = {
              repository.recordView(it)
              onMovieClick(it)
            },
          )
        }
      }
    }

    DetailBackOverlay(onBack = onBack, modifier = Modifier.align(Alignment.TopStart))
  }

  val activeLink = selectedDownloadLink
  if (activeLink != null) {
    ModalBottomSheet(
      onDismissRequest = { selectedDownloadLink = null },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = VegaSurface,
      contentColor = VegaTextPrimary,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Shield, contentDescription = null, tint = VegaEmerald)
          Column {
            Text(
              text = "Ad-Free Download Mirrors",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "${currentItem.title} • ${activeLink.label}",
              style = MaterialTheme.typography.labelMedium,
              color = VegaTextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (isResolvingMirrors) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(color = VegaCyan, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
            Spacer(Modifier.width(12.dp))
            Text("Extracting clean direct mirrors...", color = VegaTextSecondary)
          }
        } else if (resolvedMirrors.isNotEmpty()) {
          resolvedMirrors.forEach { mirror ->
            Surface(
              color = VegaSurfaceElevated,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, VegaOutline),
              modifier =
                Modifier.fillMaxWidth().clickable {
                  selectedDownloadLink = null
                  onOpenBrowser(mirror.url, currentItem.title, false)
                },
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(mirror.label, style = MaterialTheme.typography.titleMedium, color = VegaTextPrimary)
                  Text(mirror.host, style = MaterialTheme.typography.labelSmall, color = VegaEmerald)
                }
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = VegaCyan)
              }
            }
          }
        } else {
          Text(
            text = "Open link directly in the uBlock-protected browser to start download:",
            style = MaterialTheme.typography.bodyMedium,
            color = VegaTextSecondary,
          )
        }

        Button(
          onClick = {
            val targetUrl = activeLink.url
            selectedDownloadLink = null
            onOpenBrowser(targetUrl, currentItem.title, false)
          },
          colors = ButtonDefaults.buttonColors(containerColor = VegaBlue, contentColor = Color.White),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Open in Ad-Free Browser", fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(14.dp))
      }
    }
  }
}

@Composable
private fun DetailBackOverlay(onBack: () -> Unit, modifier: Modifier = Modifier) {
  Surface(
    color = VegaBg.copy(alpha = 0.78f),
    shape = CircleShape,
    border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.75f)),
    modifier = modifier.windowInsetsPadding(WindowInsets.statusBars).padding(12.dp).size(48.dp),
  ) {
    IconButton(onClick = onBack) {
      Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = VegaTextPrimary)
    }
  }
}
