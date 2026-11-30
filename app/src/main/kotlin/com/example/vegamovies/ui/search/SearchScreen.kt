package com.example.vegamovies.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vegamovies.data.SearchUiSnapshot
import com.example.vegamovies.data.VegaRepository
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaSource
import com.example.vegamovies.ui.components.PosterCard
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaBlue
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaEmerald
import com.example.vegamovies.ui.theme.VegaGold
import com.example.vegamovies.ui.theme.VegaOutline
import com.example.vegamovies.ui.theme.VegaSurfaceElevated
import com.example.vegamovies.ui.theme.VegaTextMuted
import com.example.vegamovies.ui.theme.VegaTextPrimary
import com.example.vegamovies.ui.theme.VegaTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private data class SearchScopeOption(
  val label: String,
  val scope: MediaSource?,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
  repository: VegaRepository,
  initialScope: MediaSource? = null,
  onBack: () -> Unit,
  onMovieClick: (MediaItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tasteData by repository.tasteData.collectAsStateWithLifecycle()
  val userRatings = tasteData.ratings.mapValues { it.value.stars }
  val keyboard = LocalSoftwareKeyboardController.current

  var query by rememberSaveable { mutableStateOf("") }
  var selectedScope by rememberSaveable(initialScope) { mutableStateOf(initialScope) }
  var searchSnapshot by remember { mutableStateOf(SearchUiSnapshot()) }
  var isTypingDebounce by remember { mutableStateOf(false) }

  val scopeOptions =
    remember {
      listOf(
        SearchScopeOption("All Sites", null),
        SearchScopeOption("Vegamovies", MediaSource.VEGAMOVIES),
        SearchScopeOption("Bollywood", MediaSource.ROGMOVIES),
        SearchScopeOption("Anime", MediaSource.GOKUHD),
      )
    }

  val quickTags =
    remember(selectedScope) {
      when (selectedScope) {
        MediaSource.ROGMOVIES -> listOf("2026", "Stree", "Mirzapur", "Pathaan", "Netflix", "Comedy", "Thriller", "Hindi")
        MediaSource.GOKUHD -> listOf("Naruto", "Solo Leveling", "One Piece", "Demon Slayer", "Jujutsu", "Dragon Ball", "2026", "Hindi")
        else -> listOf("2026", "4K", "Netflix", "Naruto", "Stree", "Avengers", "Anime", "Bollywood")
      }
    }

  LaunchedEffect(query, selectedScope) {
    val q = query.trim()
    if (q.length < 2) {
      searchSnapshot = SearchUiSnapshot()
      isTypingDebounce = false
      return@LaunchedEffect
    }
    isTypingDebounce = true
    delay(260L)
    isTypingDebounce = false
    repository.searchProgressive(q, sourceScope = selectedScope).collectLatest { snap ->
      searchSnapshot = snap
    }
  }

  val results = searchSnapshot.results
  val isPending = isTypingDebounce || searchSnapshot.pendingSources.isNotEmpty()
  val hasCompletedAny = searchSnapshot.completedSources.isNotEmpty()

  Column(
    modifier = modifier.fillMaxSize().background(VegaBg).windowInsetsPadding(WindowInsets.statusBars)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = VegaTextPrimary)
      }

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = {
          val hint =
            when (selectedScope) {
              MediaSource.ROGMOVIES -> "Search Bollywood & Hindi series..."
              MediaSource.GOKUHD -> "Search Anime titles..."
              MediaSource.VEGAMOVIES -> "Search Vegamovies..."
              null -> "Search all sites (Movies, Bollywood, Anime)..."
            }
          Text(hint, color = VegaTextMuted)
        },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = VegaCyan) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }) {
              Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = VegaTextSecondary)
            }
          }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        shape = RoundedCornerShape(14.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = VegaSurfaceElevated,
            unfocusedContainerColor = VegaSurfaceElevated,
            focusedBorderColor = VegaCyan,
            unfocusedBorderColor = VegaOutline,
            focusedTextColor = VegaTextPrimary,
            unfocusedTextColor = VegaTextPrimary,
          ),
        modifier = Modifier.weight(1f),
      )
    }

    LazyRow(
      contentPadding = PaddingValues(horizontal = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(bottom = 6.dp),
    ) {
      items(scopeOptions) { option ->
        val selected = option.scope == selectedScope
        Surface(
          color = if (selected) VegaBlue else VegaSurfaceElevated,
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, if (selected) VegaCyan.copy(alpha = 0.7f) else VegaOutline.copy(alpha = 0.6f)),
          modifier = Modifier.clickable { selectedScope = option.scope },
        ) {
          Text(
            text = option.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else VegaTextSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          )
        }
      }
    }

    if (query.trim().length >= 2 && isPending) {
      LinearProgressIndicator(
        color = VegaCyan,
        trackColor = VegaSurfaceElevated,
        modifier = Modifier.fillMaxWidth().height(2.5.dp),
      )
    }

    if (query.trim().length < 2) {
      Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Popular Searches", style = MaterialTheme.typography.titleMedium, color = VegaTextPrimary)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            quickTags.forEach { tag ->
              Surface(
                color = VegaSurfaceElevated,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, VegaOutline),
                modifier = Modifier.clickable { query = tag },
              ) {
                Text(
                  text = tag,
                  style = MaterialTheme.typography.labelMedium,
                  color = VegaTextSecondary,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
              }
            }
          }
        }

        if (tasteData.recentSearches.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Recent", style = MaterialTheme.typography.titleMedium, color = VegaTextPrimary)
              Text(
                text = "Clear",
                style = MaterialTheme.typography.labelMedium,
                color = VegaCyan,
                modifier = Modifier.clickable { repository.clearRecentSearches() },
              )
            }
            tasteData.recentSearches.forEach { past ->
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable { query = past }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = VegaTextMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text(past, style = MaterialTheme.typography.bodyMedium, color = VegaTextSecondary)
              }
            }
          }
        }
      }
    } else if (results.isEmpty() && isPending) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = VegaCyan)
      }
    } else if (results.isEmpty() && hasCompletedAny && !isPending) {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
          text = "No results found for \"$query\" in ${selectedScope?.displayName ?: "all sites"}. Try another title or filter.",
          style = MaterialTheme.typography.bodyMedium,
          color = VegaTextSecondary,
        )
      }
    } else {
      Column(modifier = Modifier.fillMaxSize()) {
        val statusSummary =
          if (selectedScope == null) {
            val doneText =
              searchSnapshot.completedSources.joinToString(" · ") { "${it.displayName} ✓" }
            val waitText =
              if (searchSnapshot.pendingSources.isNotEmpty()) {
                "Searching " + searchSnapshot.pendingSources.joinToString(", ") { it.displayName } + "..."
              } else {
                "${results.size} universal matches"
              }
            if (doneText.isNotBlank() && searchSnapshot.pendingSources.isNotEmpty()) "$waitText ($doneText)" else waitText
          } else {
            "${results.size} matches in ${selectedScope?.displayName}"
          }
        Text(
          text = statusSummary,
          style = MaterialTheme.typography.labelSmall,
          color = if (searchSnapshot.pendingSources.isEmpty()) VegaEmerald else VegaCyan,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 114.dp),
          contentPadding = PaddingValues(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          items(results, key = { "sr_${it.id}" }) { item ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              if (selectedScope == null) {
                val badgeColor =
                  when (item.source) {
                    MediaSource.VEGAMOVIES -> VegaCyan
                    MediaSource.ROGMOVIES -> VegaGold
                    MediaSource.GOKUHD -> VegaEmerald
                  }
                Surface(
                  color = badgeColor.copy(alpha = 0.16f),
                  shape = RoundedCornerShape(6.dp),
                ) {
                  Text(
                    text = item.source.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
              PosterCard(
                item = item,
                userStars = userRatings[item.id],
                onClick = {
                  repository.recordView(item)
                  onMovieClick(item)
                },
              )
            }
          }
        }
      }
    }
  }
}
