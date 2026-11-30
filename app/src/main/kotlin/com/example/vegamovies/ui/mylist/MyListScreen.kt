package com.example.vegamovies.ui.mylist

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.size.Size
import com.example.vegamovies.data.VegaRepository
import com.example.vegamovies.data.download.ActiveDownloadItem
import com.example.vegamovies.data.download.DownloadStatus
import com.example.vegamovies.data.download.VegaDownloadManager
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.ui.components.InteractiveStarRatingBar
import com.example.vegamovies.ui.components.PosterCard
import com.example.vegamovies.ui.components.VegaPosterImage
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaBlue
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaEmerald
import com.example.vegamovies.ui.theme.VegaOutline
import com.example.vegamovies.ui.theme.VegaRed
import com.example.vegamovies.ui.theme.VegaSurface
import com.example.vegamovies.ui.theme.VegaSurfaceElevated
import com.example.vegamovies.ui.theme.VegaTextMuted
import com.example.vegamovies.ui.theme.VegaTextPrimary
import com.example.vegamovies.ui.theme.VegaTextSecondary
import kotlinx.coroutines.launch

@Composable
fun MyListScreen(
  repository: VegaRepository,
  downloadManager: VegaDownloadManager,
  onMovieClick: (MediaItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val tasteData by repository.tasteData.collectAsStateWithLifecycle()
  val downloads by downloadManager.downloads.collectAsStateWithLifecycle()
  val userRatings = remember(tasteData.ratings) { tasteData.ratings.mapValues { it.value.stars } }
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showClearConfirm by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    downloadManager.refreshDownloads()
  }

  var selectedTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("Saved", "Rated", "Download", "History")

  Scaffold(
    containerColor = VegaBg,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Text(
        text = "Library & Downloads",
        style = MaterialTheme.typography.headlineSmall,
        color = VegaTextPrimary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      )

      Row(
        modifier =
          Modifier.fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(VegaSurface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        tabs.forEachIndexed { index, label ->
          val badgeCount =
            when (index) {
              0 -> tasteData.watchlist.size
              1 -> tasteData.ratings.size
              2 -> downloads.size
              else -> tasteData.history.size
            }
          val isSelected = selectedTab == index
          Surface(
            color = if (isSelected) VegaBlue else VegaSurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, if (isSelected) VegaCyan.copy(alpha = 0.7f) else VegaOutline.copy(alpha = 0.5f)),
            modifier =
              Modifier.weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .clickable { selectedTab = index },
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) Color.White else VegaTextSecondary,
                maxLines = 1,
                softWrap = false,
              )
              if (badgeCount > 0) {
                Text(
                  text = "($badgeCount)",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isSelected) VegaCyan else VegaTextMuted,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      when (selectedTab) {
        0 -> {
          val list = tasteData.watchlist.values.toList()
          if (list.isEmpty()) {
            EmptyLibraryState(
              title = "Your Watchlist is Empty",
              subtitle = "Tap '+ My List' on any movie or series to save it here for instant access.",
            )
          } else {
            LazyVerticalGrid(
              columns = GridCells.Adaptive(minSize = 114.dp),
              contentPadding = PaddingValues(16.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalArrangement = Arrangement.spacedBy(16.dp),
              modifier = Modifier.fillMaxSize(),
            ) {
              items(list, key = { "wl_${it.id}" }, contentType = { "poster" }) { item ->
                PosterCard(
                  item = item,
                  userStars = userRatings[item.id],
                  onClick = { onMovieClick(item) },
                )
              }
            }
          }
        }

        1 -> {
          val ratedEntries = tasteData.ratings.values.sortedByDescending { it.timestampMs }
          if (ratedEntries.isEmpty()) {
            EmptyLibraryState(
              title = "No Ratings Yet",
              subtitle = "Rate any movie 1★–5★ to build your taste profile and get tailored recommendations.",
            )
          } else {
            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxSize(),
            ) {
              items(ratedEntries, key = { "rated_${it.movieId}" }) { entry ->
                val cachedItem = repository.getItemSync(entry.movieId)
                val navItem =
                  cachedItem
                    ?: MediaItem(
                      id = entry.movieId,
                      title = entry.title,
                      rawTitle = entry.title,
                      year = entry.year,
                      posterUrl = entry.posterUrl,
                      fallbackPosterUrl = entry.fallbackPosterUrl,
                      postUrl = "",
                      publishedAt = "",
                      modifiedAt = "",
                      genres = entry.genres,
                      platforms = entry.platforms,
                      languages = entry.languages,
                      mediaType = entry.mediaType,
                    )

                Surface(
                  color = VegaSurfaceElevated,
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.55f)),
                  modifier = Modifier.fillMaxWidth().clickable { onMovieClick(navItem) },
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    VegaPosterImage(
                      primaryUrl = entry.posterUrl.ifBlank { cachedItem?.posterUrl.orEmpty() },
                      fallbackUrl = entry.fallbackPosterUrl ?: cachedItem?.fallbackPosterUrl,
                      title = entry.title,
                      targetSize = Size(180, 270),
                      modifier = Modifier.width(56.dp).aspectRatio(0.67f).clip(RoundedCornerShape(8.dp)),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = VegaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = entry.genres.take(3).joinToString(" • ").ifBlank { entry.mediaType.name },
                        style = MaterialTheme.typography.labelSmall,
                        color = VegaTextMuted,
                      )
                      InteractiveStarRatingBar(
                        currentStars = entry.stars,
                        onRate = { stars -> repository.rateEntry(entry, stars) },
                        compact = true,
                      )
                    }
                    IconButton(onClick = { repository.clearRating(entry.movieId) }) {
                      Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove rating", tint = VegaTextMuted)
                    }
                  }
                }
              }
            }
          }
        }

        2 -> {
          if (downloads.isEmpty()) {
            EmptyLibraryState(
              title = "No Active Downloads",
              subtitle = "Movies downloaded through the ad-free internal browser or direct mirrors appear here with live progress.",
            )
          } else {
            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxSize(),
            ) {
              items(downloads, key = { "dl_${it.downloadId}" }) { dl ->
                DownloadRowCard(
                  dl = dl,
                  onOpen = {
                    val uri = dl.localUri
                    if (!uri.isNullOrBlank()) {
                      runCatching {
                        val intent =
                          Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(uri), "video/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                          }
                        context.startActivity(intent)
                      }
                    }
                  },
                  onRetry = {
                    if (dl.url.isNotBlank()) {
                      downloadManager.removeDownload(dl.downloadId)
                      downloadManager.enqueueDownload(dl.url, dl.title)
                    }
                  },
                  onRemove = { downloadManager.removeDownload(dl.downloadId) },
                )
              }
            }
          }
        }

        else -> {
          val history = tasteData.history
          if (history.isEmpty()) {
            EmptyLibraryState(
              title = "No Watch History Yet",
              subtitle = "Titles you explore or download will show up here.",
            )
          } else {
            Column(modifier = Modifier.fillMaxSize()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${history.size} recently viewed",
                  style = MaterialTheme.typography.labelMedium,
                  color = VegaTextSecondary,
                )
                OutlinedButton(
                  onClick = { showClearConfirm = true },
                  shape = RoundedCornerShape(10.dp),
                  border = BorderStroke(1.dp, VegaRed.copy(alpha = 0.5f)),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                  Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = VegaRed, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Clear History", style = MaterialTheme.typography.labelMedium, color = VegaRed)
                }
              }

              LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 114.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
              ) {
                items(history, key = { "hist_${it.id}" }, contentType = { "poster" }) { item ->
                  PosterCard(
                    item = item,
                    userStars = userRatings[item.id],
                    onClick = { onMovieClick(item) },
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showClearConfirm) {
    val snapshot = tasteData.history
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      containerColor = VegaSurfaceElevated,
      titleContentColor = VegaTextPrimary,
      textContentColor = VegaTextSecondary,
      title = { Text("Clear Watch History?") },
      text = { Text("This will remove all ${snapshot.size} titles from your recent viewing history.") },
      confirmButton = {
        TextButton(
          onClick = {
            showClearConfirm = false
            repository.clearHistory()
            scope.launch {
              val res =
                snackbarHostState.showSnackbar(
                  message = "History cleared",
                  actionLabel = "Undo",
                  duration = SnackbarDuration.Short,
                )
              if (res == SnackbarResult.ActionPerformed) {
                repository.restoreHistory(snapshot)
              }
            }
          }
        ) {
          Text("Clear", color = VegaRed, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text("Cancel", color = VegaCyan)
        }
      },
    )
  }
}

@Composable
private fun DownloadRowCard(
  dl: ActiveDownloadItem,
  onOpen: () -> Unit,
  onRetry: () -> Unit,
  onRemove: () -> Unit,
) {
  Surface(
    color = VegaSurfaceElevated,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.6f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          val (icon, tint) =
            when (dl.status) {
              DownloadStatus.SUCCESSFUL -> Icons.Rounded.CheckCircle to VegaEmerald
              DownloadStatus.FAILED -> Icons.Rounded.ErrorOutline to VegaRed
              else -> Icons.Rounded.DownloadDone to VegaCyan
            }
          Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            text = dl.title,
            style = MaterialTheme.typography.titleMedium,
            color = VegaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(onClick = onRemove) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = VegaTextMuted, modifier = Modifier.size(20.dp))
        }
      }

      if (dl.status == DownloadStatus.RUNNING || dl.status == DownloadStatus.PENDING) {
        if (dl.totalBytes > 0) {
          LinearProgressIndicator(
            progress = { dl.progressPercent / 100f },
            color = VegaCyan,
            trackColor = VegaOutline,
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
          )
        } else {
          LinearProgressIndicator(
            color = VegaCyan,
            trackColor = VegaOutline,
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
          )
        }
      }

      val statusLabel =
        when (dl.status) {
          DownloadStatus.PENDING -> "Queued"
          DownloadStatus.RUNNING -> "Downloading"
          DownloadStatus.PAUSED -> "Paused"
          DownloadStatus.SUCCESSFUL -> "Completed"
          DownloadStatus.FAILED -> "Failed"
        }

      val sizeLabel =
        if (dl.totalBytes > 0) "${formatBytes(dl.bytesDownloaded)} / ${formatBytes(dl.totalBytes)} (${dl.progressPercent}%)"
        else if (dl.bytesDownloaded > 0) formatBytes(dl.bytesDownloaded)
        else ""

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            listOfNotNull(statusLabel, sizeLabel.takeIf { it.isNotBlank() }, "Downloads/Vegamovies")
              .joinToString(" • "),
          style = MaterialTheme.typography.labelSmall,
          color = VegaTextSecondary,
          modifier = Modifier.weight(1f),
        )

        if (dl.status == DownloadStatus.SUCCESSFUL && !dl.localUri.isNullOrBlank()) {
          Button(
            onClick = onOpen,
            colors = ButtonDefaults.buttonColors(containerColor = VegaEmerald, contentColor = Color.Black),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Play", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
          }
        } else if (dl.status == DownloadStatus.FAILED && dl.url.isNotBlank()) {
          OutlinedButton(
            onClick = onRetry,
            border = BorderStroke(1.dp, VegaCyan),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = VegaCyan, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Retry", style = MaterialTheme.typography.labelSmall, color = VegaCyan)
          }
        }
      }
    }
  }
}

private fun formatBytes(bytes: Long): String {
  val mb = bytes / (1024.0 * 1024.0)
  return if (mb >= 1024.0) String.format("%.2f GB", mb / 1024.0) else String.format("%.1f MB", mb)
}

@Composable
private fun EmptyLibraryState(title: String, subtitle: String) {
  Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Icon(Icons.Rounded.BookmarkBorder, contentDescription = null, tint = VegaTextMuted, modifier = Modifier.size(48.dp))
      Text(title, style = MaterialTheme.typography.titleMedium, color = VegaTextPrimary, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = VegaTextSecondary, textAlign = TextAlign.Center)
    }
  }
}
