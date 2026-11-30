package com.example.vegamovies.ui.section

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vegamovies.data.VegaRepository
import com.example.vegamovies.data.config.SiteConfig
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaSource
import com.example.vegamovies.ui.components.PosterCard
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaTextMuted
import com.example.vegamovies.ui.theme.VegaTextPrimary
import com.example.vegamovies.ui.theme.VegaTextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionScreen(
  title: String,
  categoryId: Int?,
  searchQuery: String?,
  source: MediaSource = MediaSource.VEGAMOVIES,
  pathSuffix: String? = null,
  repository: VegaRepository,
  onBack: () -> Unit,
  onSearchClick: (MediaSource) -> Unit,
  onMovieClick: (MediaItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tasteData by repository.tasteData.collectAsStateWithLifecycle()
  val recommendations by repository.recommendations.collectAsStateWithLifecycle()
  val userRatings = remember(tasteData.ratings) { tasteData.ratings.mapValues { it.value.stars } }
  val matchMap = remember(recommendations) { recommendations.associate { it.item.id to it.matchPercent } }

  var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
  var page by remember { mutableIntStateOf(1) }
  var isLoading by remember { mutableStateOf(true) }
  var isRefreshing by remember { mutableStateOf(false) }
  var canLoadMore by remember { mutableStateOf(true) }
  val gridState = rememberLazyGridState()
  val scope = rememberCoroutineScope()
  val minPageThreshold = if (source == MediaSource.GOKUHD) 8 else 16

  LaunchedEffect(source, categoryId, pathSuffix, searchQuery) {
    isLoading = true
    page = 1
    val first =
      runCatching {
        repository.fetchPage(
          page = 1,
          source = source,
          categoryId = categoryId,
          pathSuffix = pathSuffix,
          searchQuery = searchQuery,
        )
      }.getOrDefault(emptyList())
    items = first
    canLoadMore = first.size >= minPageThreshold
    isLoading = false
  }

  val shouldLoadMore by remember {
    derivedStateOf {
      val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
      canLoadMore && items.isNotEmpty() && lastVisible >= items.size - 6
    }
  }

  LaunchedEffect(shouldLoadMore, items.size) {
    if (shouldLoadMore && !isLoading) {
      isLoading = true
      val nextPage = page + 1
      val more =
        runCatching {
          repository.fetchPage(
            page = nextPage,
            source = source,
            categoryId = categoryId,
            pathSuffix = pathSuffix,
            searchQuery = searchQuery,
          )
        }.getOrDefault(emptyList())
      if (more.isEmpty()) {
        canLoadMore = false
      } else {
        items = (items + more).distinctBy { it.id }
        page = nextPage
        if (more.size < minPageThreshold) canLoadMore = false
      }
      isLoading = false
    }
  }

  Column(
    modifier = modifier.fillMaxSize().background(VegaBg).windowInsetsPadding(WindowInsets.statusBars)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = VegaTextPrimary)
        }
        Column {
          Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = VegaTextPrimary,
          )
          Text(
            text = SiteConfig.hostFor(source),
            style = MaterialTheme.typography.labelSmall,
            color = VegaTextMuted,
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onSearchClick(source) }) {
          Icon(Icons.Rounded.Search, contentDescription = "Search $title", tint = VegaTextPrimary)
        }
        IconButton(
          onClick = {
            scope.launch {
              isRefreshing = true
              val refreshed =
                runCatching {
                  repository.fetchPage(
                    page = 1,
                    source = source,
                    categoryId = categoryId,
                    pathSuffix = pathSuffix,
                    searchQuery = searchQuery,
                  )
                }.getOrDefault(emptyList())
              if (refreshed.isNotEmpty()) {
                items = refreshed
                page = 1
                canLoadMore = refreshed.size >= minPageThreshold
              }
              isRefreshing = false
            }
          }
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = VegaCyan)
        }
      }
    }

    if (isLoading && items.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = VegaCyan)
      }
    } else if (items.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text("No titles available in $title right now.", color = VegaTextSecondary)
      }
    } else {
      PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
          scope.launch {
            isRefreshing = true
            val refreshed =
              runCatching {
                repository.fetchPage(
                  page = 1,
                  source = source,
                  categoryId = categoryId,
                  pathSuffix = pathSuffix,
                  searchQuery = searchQuery,
                )
              }.getOrDefault(emptyList())
            if (refreshed.isNotEmpty()) items = refreshed
            isRefreshing = false
          }
        },
        modifier = Modifier.fillMaxSize(),
      ) {
        LazyVerticalGrid(
          state = gridState,
          columns = GridCells.Adaptive(minSize = 114.dp),
          contentPadding = PaddingValues(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          items(
            items = items,
            key = { "sec_${title}_${it.id}" },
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

          if (isLoading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VegaCyan, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
              }
            }
          }
        }
      }
    }
  }
}
