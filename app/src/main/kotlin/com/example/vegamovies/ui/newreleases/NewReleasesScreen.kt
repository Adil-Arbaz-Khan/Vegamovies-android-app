package com.example.vegamovies.ui.newreleases

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vegamovies.data.VegaRepository
import com.example.vegamovies.data.config.SiteConfig
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaSource
import com.example.vegamovies.data.model.MediaType
import com.example.vegamovies.data.model.VegaCategories
import com.example.vegamovies.ui.components.PosterCard
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaBlue
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaRed
import com.example.vegamovies.ui.theme.VegaSurfaceElevated
import com.example.vegamovies.ui.theme.VegaTextMuted
import com.example.vegamovies.ui.theme.VegaTextPrimary
import com.example.vegamovies.ui.theme.VegaTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private enum class ReleaseFilter(
  val label: String,
  val categoryId: Int? = null,
  val source: MediaSource = MediaSource.VEGAMOVIES,
  val pathSuffix: String? = null,
  val requiresRemoteFetch: Boolean = categoryId != null || source != MediaSource.VEGAMOVIES,
) {
  ALL("All New"),
  MOVIES("Movies"),
  SERIES("Web Series"),
  BOLLYWOOD("Bollywood", SiteConfig.ROGMOVIES_CAT_BOLLYWOOD, source = MediaSource.ROGMOVIES),
  KDRAMA("K-Drama", VegaCategories.KOREAN_SERIES),
  CDRAMA("C-Drama", VegaCategories.CHINESE_SERIES),
  ANIME("Anime", categoryId = null, source = MediaSource.GOKUHD, pathSuffix = SiteConfig.GOKUHD_PATH_HOME),
  NETFLIX("Netflix", VegaCategories.NETFLIX),
  PRIME("Prime Video", VegaCategories.AMAZON_PRIME),
  DISNEY("Disney+", VegaCategories.JIOHOTSTAR),
  APPLE("Apple TV+", VegaCategories.APPLE_TV),
  UHD_4K("4K UHD", VegaCategories.ULTRA_HD_4K),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewReleasesScreen(
  repository: VegaRepository,
  onMovieClick: (MediaItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val catalog by repository.catalog.collectAsStateWithLifecycle()
  val tasteData by repository.tasteData.collectAsStateWithLifecycle()
  val recommendations by repository.recommendations.collectAsStateWithLifecycle()
  val userRatings = remember(tasteData.ratings) { tasteData.ratings.mapValues { it.value.stars } }
  val matchMap = remember(recommendations) { recommendations.associate { it.item.id to it.matchPercent } }

  var selectedFilter by remember { mutableStateOf(ReleaseFilter.ALL) }
  var pagedItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
  var currentPage by remember { mutableIntStateOf(1) }
  var isLoadingMore by remember { mutableStateOf(false) }
  var isSyncing by remember { mutableStateOf(false) }
  var hasMorePages by remember { mutableStateOf(true) }
  val scope = rememberCoroutineScope()
  val gridState = rememberLazyGridState()

  LaunchedEffect(selectedFilter) {
    currentPage = 1
    pagedItems = emptyList()
    hasMorePages = true
    if (selectedFilter.requiresRemoteFetch) {
      isLoadingMore = true
      val page1 =
        runCatching {
          repository.fetchPage(
            page = 1,
            source = selectedFilter.source,
            categoryId = selectedFilter.categoryId,
            pathSuffix = selectedFilter.pathSuffix,
            markAsNew = true,
          )
        }.getOrDefault(emptyList())
      pagedItems = page1
      hasMorePages = page1.size >= if (selectedFilter.source == MediaSource.GOKUHD) 8 else 15
      isLoadingMore = false
    }
  }

  val baseList =
    remember(selectedFilter, catalog.newReleases, pagedItems) {
      when (selectedFilter) {
        ReleaseFilter.ALL -> (catalog.newReleases + pagedItems).distinctBy { it.id }
        ReleaseFilter.MOVIES -> (catalog.newReleases + pagedItems).distinctBy { it.id }.filter { it.mediaType == MediaType.MOVIE }
        ReleaseFilter.SERIES -> (catalog.newReleases + pagedItems).distinctBy { it.id }.filter { it.mediaType == MediaType.SERIES }
        else -> pagedItems
      }
    }

  val shouldLoadMore by remember {
    derivedStateOf {
      val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
      hasMorePages && baseList.isNotEmpty() && lastVisible >= baseList.size - 6
    }
  }

  LaunchedEffect(shouldLoadMore, baseList.size, selectedFilter) {
    if (shouldLoadMore && !isLoadingMore && hasMorePages) {
      isLoadingMore = true
      val nextPage = currentPage + 1
      val more =
        runCatching {
          repository.fetchPage(
            page = nextPage,
            source = selectedFilter.source,
            categoryId = selectedFilter.categoryId,
            pathSuffix = selectedFilter.pathSuffix,
            markAsNew = true,
          )
        }.getOrDefault(emptyList())
      if (more.isEmpty()) {
        hasMorePages = false
      } else {
        pagedItems = (pagedItems + more).distinctBy { it.id }
        currentPage = nextPage
        val minCount = if (selectedFilter.source == MediaSource.GOKUHD) 8 else 10
        if (more.size < minCount) hasMorePages = false
      }
      isLoadingMore = false
    }
  }

  Column(
    modifier = modifier.fillMaxSize().background(VegaBg).windowInsetsPadding(WindowInsets.statusBars)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "New Releases",
            style = MaterialTheme.typography.headlineSmall,
            color = VegaTextPrimary,
          )
          Surface(
            color = VegaRed.copy(alpha = 0.18f),
            shape = CircleShape,
            border = BorderStroke(1.dp, VegaRed.copy(alpha = 0.5f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Rounded.Sync, contentDescription = null, tint = Color(0xFFFF6B74), modifier = Modifier.size(12.dp))
              Spacer(Modifier.width(4.dp))
              Text("LIVE SYNC", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF6B74))
            }
          }
        }
        val syncText =
          if (catalog.lastSyncedEpochMs > 0L) {
            val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
            "Synced Vegamovies, Bollywood & Anime • ${fmt.format(Date(catalog.lastSyncedEpochMs))}"
          } else {
            "Auto-fetching latest movies & episodes..."
          }
        Text(text = syncText, style = MaterialTheme.typography.labelSmall, color = VegaTextMuted)
      }

      IconButton(
        onClick = {
          scope.launch {
            isSyncing = true
            repository.checkForNewReleases()
            repository.dismissNewReleaseBanner()
            if (selectedFilter.requiresRemoteFetch) {
              pagedItems =
                runCatching {
                  repository.fetchPage(
                    page = 1,
                    source = selectedFilter.source,
                    categoryId = selectedFilter.categoryId,
                    pathSuffix = selectedFilter.pathSuffix,
                    markAsNew = true,
                  )
                }.getOrDefault(pagedItems)
            }
            isSyncing = false
          }
        }
      ) {
        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh New Releases", tint = VegaCyan)
      }
    }

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(bottom = 10.dp),
    ) {
      items(ReleaseFilter.entries) { filter ->
        val selected = filter == selectedFilter
        FilterChip(
          selected = selected,
          onClick = { selectedFilter = filter },
          label = { Text(filter.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = VegaBlue,
              selectedLabelColor = Color.White,
              containerColor = VegaSurfaceElevated,
              labelColor = VegaTextSecondary,
            ),
          border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = Color.Transparent),
          shape = RoundedCornerShape(20.dp),
        )
      }
    }

    PullToRefreshBox(
      isRefreshing = isSyncing || catalog.isRefreshing,
      onRefresh = {
        scope.launch {
          isSyncing = true
          repository.checkForNewReleases()
          repository.dismissNewReleaseBanner()
          isSyncing = false
        }
      },
      modifier = Modifier.fillMaxSize(),
    ) {
      LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 114.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(
          items = baseList,
          key = { "new_${selectedFilter.name}_${it.id}" },
          contentType = { "poster_grid_card" },
        ) { item ->
          PosterCard(
            item = item,
            userStars = userRatings[item.id],
            matchPercent = matchMap[item.id],
            onClick = {
              repository.recordView(item)
              onMovieClick(item)
            },
          )
        }

        if (isLoadingMore) {
          item(span = { GridItemSpan(maxLineSpan) }) {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(color = VegaCyan, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
          }
        } else if (hasMorePages && baseList.isNotEmpty()) {
          item(span = { GridItemSpan(maxLineSpan) }) {
            Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
              OutlinedButton(
                onClick = {
                  scope.launch {
                    isLoadingMore = true
                    val nextPage = currentPage + 1
                    val more = runCatching { repository.fetchPage(nextPage, categoryId = selectedFilter.categoryId, markAsNew = true) }.getOrDefault(emptyList())
                    if (more.isEmpty()) hasMorePages = false
                    else {
                      pagedItems = (pagedItems + more).distinctBy { it.id }
                      currentPage = nextPage
                    }
                    isLoadingMore = false
                  }
                }
              ) {
                Text("Load More", color = VegaCyan)
              }
            }
          }
        }
      }
    }
  }
}
