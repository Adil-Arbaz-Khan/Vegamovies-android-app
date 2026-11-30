package com.example.vegamovies.ui.foryou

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.size.Size
import com.example.vegamovies.data.VegaRepository
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.taste.RecommendedItem
import com.example.vegamovies.ui.components.InteractiveStarRatingBar
import com.example.vegamovies.ui.components.VegaPosterImage
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaBlue
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaEmerald
import com.example.vegamovies.ui.theme.VegaGold
import com.example.vegamovies.ui.theme.VegaOutline
import com.example.vegamovies.ui.theme.VegaSurfaceElevated
import com.example.vegamovies.ui.theme.VegaSurfaceHighlight
import com.example.vegamovies.ui.theme.VegaTextMuted
import com.example.vegamovies.ui.theme.VegaTextPrimary
import com.example.vegamovies.ui.theme.VegaTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForYouScreen(
  repository: VegaRepository,
  onMovieClick: (MediaItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val catalog by repository.catalog.collectAsStateWithLifecycle()
  val tasteData by repository.tasteData.collectAsStateWithLifecycle()
  val summary by repository.tasteSummary.collectAsStateWithLifecycle()
  val recommendations by repository.recommendations.collectAsStateWithLifecycle()

  val userRatings = remember(tasteData.ratings) { tasteData.ratings.mapValues { it.value.stars } }
  val watchlistIds = remember(tasteData.watchlist) { tasteData.watchlist.keys }

  // Rotate QuickRate batch cleanly when user taps "New batch" without snapping cards away mid-tap
  var batchOffset by remember { mutableStateOf(0) }
  var sessionBatchSeed by remember { mutableStateOf<List<Long>?>(null) }
  val pool =
    remember(catalog.trending, catalog.newReleases, catalog.series) {
      (catalog.trending + catalog.newReleases + catalog.series).distinctBy { it.id }
    }

  LaunchedEffect(pool, batchOffset, sessionBatchSeed) {
    if (sessionBatchSeed == null && pool.isNotEmpty()) {
      val unrated = pool.filter { it.id !in userRatings }
      if (unrated.isNotEmpty()) {
        val start = (batchOffset * 12) % unrated.size
        sessionBatchSeed = (unrated.drop(start) + unrated.take(start)).take(12).map { it.id }
      }
    }
  }

  val quickRateItems =
    remember(pool, sessionBatchSeed) {
      val seed = sessionBatchSeed ?: return@remember emptyList()
      val byId = pool.associateBy { it.id }
      seed.mapNotNull { byId[it] }
    }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(VegaBg).windowInsetsPadding(WindowInsets.statusBars),
    contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item(key = "header") {
      Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = VegaEmerald)
          Text(
            text = "For You",
            style = MaterialTheme.typography.headlineSmall,
            color = VegaTextPrimary,
          )
        }
        Text(
          text = "On-device taste engine — learns from every star you tap, no account required.",
          style = MaterialTheme.typography.bodyMedium,
          color = VegaTextSecondary,
        )
      }
    }

    item(key = "taste_dna") {
      Surface(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.7f)),
        color = Color.Transparent,
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
              Brush.linearGradient(
                listOf(VegaSurfaceHighlight, VegaSurfaceElevated, VegaBlue.copy(alpha = 0.22f))
              )
            ),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Your Taste Profile",
              style = MaterialTheme.typography.titleMedium,
              color = VegaTextPrimary,
              fontWeight = FontWeight.Bold,
            )
            Surface(
              color = VegaEmerald.copy(alpha = 0.16f),
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text =
                  if (summary.totalRated == 0) "Tap Stars to Start"
                  else "${summary.totalRated} Rated • Avg ${String.format("%.1f", summary.averageRating)}★",
                style = MaterialTheme.typography.labelSmall,
                color = VegaEmerald,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          if (summary.topGenres.isEmpty() && summary.topPlatforms.isEmpty()) {
            Text(
              text = "Rate a few titles below (1★ to 5★). Our algorithm immediately maps your favorite genres, platforms, and audio preferences.",
              style = MaterialTheme.typography.bodyMedium,
              color = VegaTextSecondary,
            )
          } else {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              summary.topGenres.forEach { (genre, _) ->
                TastePill(text = genre, color = VegaCyan)
              }
              summary.topPlatforms.forEach { (platform, _) ->
                TastePill(text = platform, color = Color(0xFF60A5FA))
              }
              summary.preferredType?.let { type ->
                TastePill(text = "Prefers ${type.name.lowercase().replaceFirstChar { it.uppercase() }}", color = VegaGold)
              }
              summary.preferredLanguages.forEach { lang ->
                TastePill(text = lang, color = VegaEmerald)
              }
            }
          }
        }
      }
    }

    if (quickRateItems.isNotEmpty()) {
      item(key = "quick_rate_header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Quick Rate to Refine Picks",
              style = MaterialTheme.typography.titleMedium,
              color = VegaTextPrimary,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Tap stars directly — your feed below adapts live",
              style = MaterialTheme.typography.labelMedium,
              color = VegaTextMuted,
            )
          }
          Text(
            text = "New batch",
            style = MaterialTheme.typography.labelMedium,
            color = VegaCyan,
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .clickable {
                  batchOffset++
                  sessionBatchSeed = null
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
          )
        }
      }

      item(key = "quick_rate_row") {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(quickRateItems, key = { "qr_${it.id}" }) { item ->
            QuickRateCard(
              item = item,
              currentStars = userRatings[item.id],
              onRate = { stars -> repository.rateItem(item, stars) },
              onOpen = {
                repository.recordView(item)
                onMovieClick(item)
              },
            )
          }
        }
      }
    }

    item(key = "recs_header") {
      Text(
        text = if (summary.totalRated == 0) "Top Picks To Start With" else "Recommended For Your Taste",
        style = MaterialTheme.typography.titleMedium,
        color = VegaTextPrimary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp),
      )
    }

    items(recommendations, key = { "rec_${it.item.id}" }) { rec ->
      RecommendationRowCard(
        rec = rec,
        userStars = userRatings[rec.item.id],
        inWatchlist = rec.item.id in watchlistIds,
        onClick = {
          repository.recordView(rec.item)
          onMovieClick(rec.item)
        },
        onRate = { stars -> repository.rateItem(rec.item, stars) },
        onToggleWatchlist = { repository.toggleWatchlist(rec.item) },
        modifier = Modifier.animateItem(),
      )
    }
  }
}

@Composable
private fun TastePill(text: String, color: Color) {
  Surface(
    color = color.copy(alpha = 0.16f),
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = color,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
    )
  }
}

@Composable
private fun QuickRateCard(
  item: MediaItem,
  currentStars: Int?,
  onRate: (Int) -> Unit,
  onOpen: () -> Unit,
) {
  Surface(
    color = VegaSurfaceElevated,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, if (currentStars != null) VegaGold.copy(alpha = 0.55f) else VegaOutline.copy(alpha = 0.6f)),
    modifier = Modifier.width(248.dp),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        VegaPosterImage(
          primaryUrl = item.posterUrl,
          fallbackUrl = item.fallbackPosterUrl,
          title = item.title,
          targetSize = Size(180, 270),
          modifier = Modifier.width(52.dp).aspectRatio(0.67f).clip(RoundedCornerShape(8.dp)),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            color = VegaTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              if (currentStars != null) "Rated $currentStars★ ✓"
              else item.genres.take(2).joinToString(" • ").ifBlank { item.primaryQuality },
            style = MaterialTheme.typography.labelSmall,
            color = if (currentStars != null) VegaGold else VegaTextMuted,
            maxLines = 1,
          )
          if (item.imdbRating != null && currentStars == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.Star, contentDescription = null, tint = VegaGold, modifier = Modifier.size(12.dp))
              Spacer(Modifier.width(3.dp))
              Text("IMDb ${item.imdbRating}", style = MaterialTheme.typography.labelSmall, color = VegaGold)
            }
          }
        }
      }

      InteractiveStarRatingBar(
        currentStars = currentStars,
        onRate = onRate,
        compact = true,
        modifier = Modifier.align(Alignment.CenterHorizontally),
      )
    }
  }
}

@Composable
private fun RecommendationRowCard(
  rec: RecommendedItem,
  userStars: Int?,
  inWatchlist: Boolean,
  onClick: () -> Unit,
  onRate: (Int) -> Unit,
  onToggleWatchlist: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val item = rec.item
  Surface(
    color = VegaSurfaceElevated,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, VegaOutline.copy(alpha = 0.55f)),
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      VegaPosterImage(
        primaryUrl = item.posterUrl,
        fallbackUrl = item.fallbackPosterUrl,
        title = item.title,
        targetSize = Size(240, 360),
        modifier = Modifier.width(84.dp).aspectRatio(0.67f).clip(RoundedCornerShape(10.dp)),
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
          ) {
            if (rec.matchPercent != null) {
              Surface(color = VegaEmerald.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                Text(
                  text = "${rec.matchPercent}% Match",
                  style = MaterialTheme.typography.labelSmall,
                  color = VegaEmerald,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
            Text(
              text = item.primaryQuality,
              style = MaterialTheme.typography.labelSmall,
              color = VegaCyan,
            )
            if (item.imdbRating != null) {
              Text("★ ${item.imdbRating}", style = MaterialTheme.typography.labelSmall, color = VegaGold)
            }
          }

          IconButton(onClick = onToggleWatchlist, modifier = Modifier.size(36.dp)) {
            Icon(
              imageVector = if (inWatchlist) Icons.Rounded.Check else Icons.Rounded.Add,
              contentDescription = "Watchlist",
              tint = if (inWatchlist) VegaCyan else VegaTextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Text(
          text = item.title,
          style = MaterialTheme.typography.titleMedium,
          color = VegaTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Text(
          text = rec.reason,
          style = MaterialTheme.typography.labelMedium,
          color = VegaCyan.copy(alpha = 0.92f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        InteractiveStarRatingBar(
          currentStars = userStars,
          onRate = onRate,
          compact = true,
        )
      }
    }
  }
}
