package com.example.vegamovies.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.example.vegamovies.data.model.MediaItem
import com.example.vegamovies.data.model.MediaType
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaBlue
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaEmerald
import com.example.vegamovies.ui.theme.VegaGold
import com.example.vegamovies.ui.theme.VegaRed
import com.example.vegamovies.ui.theme.VegaSurfaceElevated
import com.example.vegamovies.ui.theme.VegaSurfaceHighlight
import com.example.vegamovies.ui.theme.VegaTextMuted
import com.example.vegamovies.ui.theme.VegaTextPrimary
import com.example.vegamovies.ui.theme.VegaTextSecondary
import kotlinx.coroutines.delay

@Composable
fun VegaPosterImage(
  primaryUrl: String,
  fallbackUrl: String?,
  title: String,
  targetSize: Size,
  modifier: Modifier = Modifier,
  alignment: Alignment = Alignment.Center,
) {
  val context = LocalContext.current
  val candidates =
    remember(primaryUrl, fallbackUrl) {
      listOfNotNull(primaryUrl.takeIf { it.isNotBlank() }, fallbackUrl?.takeIf { it.isNotBlank() }).distinct()
    }
  var attemptIdx by remember(primaryUrl, fallbackUrl) { mutableIntStateOf(0) }
  val activeUrl = candidates.getOrNull(attemptIdx)

  if (activeUrl == null) {
    PosterFallbackPlaceholder(title = title, modifier = modifier)
  } else {
    val request =
      remember(activeUrl, targetSize) {
        ImageRequest.Builder(context)
          .data(activeUrl)
          .size(targetSize)
          .precision(Precision.INEXACT)
          .diskCachePolicy(CachePolicy.ENABLED)
          .memoryCachePolicy(CachePolicy.ENABLED)
          .build()
      }

    SubcomposeAsyncImage(
      model = request,
      contentDescription = title,
      contentScale = ContentScale.Crop,
      alignment = alignment,
      modifier = modifier,
      loading = {
        ShimmerBox(modifier = Modifier.fillMaxSize())
      },
      error = {
        LaunchedEffect(attemptIdx) {
          if (attemptIdx + 1 < candidates.size) {
            attemptIdx++
          }
        }
        PosterFallbackPlaceholder(title = title, modifier = Modifier.fillMaxSize())
      },
    )
  }
}

@Composable
private fun ShimmerBox(modifier: Modifier = Modifier) {
  val transition = rememberInfiniteTransition(label = "poster_shimmer")
  val alpha by
    transition.animateFloat(
      initialValue = 0.35f,
      targetValue = 0.72f,
      animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
      label = "poster_alpha",
    )
  Box(modifier = modifier.background(VegaSurfaceHighlight.copy(alpha = alpha)))
}

@Composable
private fun PosterFallbackPlaceholder(title: String, modifier: Modifier = Modifier) {
  Box(
    modifier =
      modifier.background(
        Brush.verticalGradient(listOf(VegaSurfaceHighlight, VegaSurfaceElevated))
      ),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(10.dp),
    ) {
      Icon(Icons.Rounded.Movie, contentDescription = null, tint = VegaCyan.copy(alpha = 0.65f), modifier = Modifier.size(28.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = VegaTextSecondary,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
fun HeroCarousel(
  items: List<MediaItem>,
  watchlistIds: Set<Long>,
  matchScores: Map<Long, Int?>,
  heroHeight: Dp,
  onItemClick: (MediaItem) -> Unit,
  onWatchOrDownloadClick: (MediaItem) -> Unit,
  onToggleWatchlist: (MediaItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty()) return
  val featured = remember(items) { items.take(6) }
  val pagerState = rememberPagerState(pageCount = { featured.size })
  val haptics = LocalHapticFeedback.current

  LaunchedEffect(featured.size) {
    while (true) {
      delay(5500L)
      if (!pagerState.isScrollInProgress && featured.size > 1) {
        val next = (pagerState.currentPage + 1) % featured.size
        pagerState.animateScrollToPage(next)
      }
    }
  }

  Box(modifier = modifier.fillMaxWidth().height(heroHeight)) {
    HorizontalPager(
      state = pagerState,
      beyondViewportPageCount = 1,
      modifier = Modifier.fillMaxSize(),
    ) { page ->
      val item = featured[page]
      val inWatchlist = item.id in watchlistIds
      val matchPct = matchScores[item.id]

      Box(modifier = Modifier.fillMaxSize().clickable { onItemClick(item) }) {
        VegaPosterImage(
          primaryUrl = item.posterUrl.ifBlank { item.backdropUrl.orEmpty() },
          fallbackUrl = item.backdropUrl ?: item.fallbackPosterUrl,
          title = item.title,
          targetSize = Size(960, 720),
          alignment = Alignment.TopCenter,
          modifier = Modifier.fillMaxSize(),
        )

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(110.dp)
              .background(Brush.verticalGradient(listOf(VegaBg.copy(alpha = 0.85f), Color.Transparent)))
        )

        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colorStops =
                    arrayOf(
                      0.0f to Color.Transparent,
                      0.40f to VegaBg.copy(alpha = 0.28f),
                      0.70f to VegaBg.copy(alpha = 0.86f),
                      1.0f to VegaBg,
                    )
                )
              )
        )

        Column(
          modifier =
            Modifier.align(Alignment.BottomStart)
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 22.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (matchPct != null) {
              Box(
                modifier =
                  Modifier.background(VegaEmerald.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
              ) {
                Text("$matchPct% Match", color = VegaEmerald, style = MaterialTheme.typography.labelSmall)
              }
            }
            if (item.isNewRelease) {
              Box(
                modifier =
                  Modifier.background(VegaRed, RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
              ) {
                Text("NEW", color = Color.White, style = MaterialTheme.typography.labelSmall)
              }
            }
            Box(
              modifier =
                Modifier.background(VegaBlue.copy(alpha = 0.34f), RoundedCornerShape(6.dp))
                  .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
              Text(item.primaryQuality, color = VegaCyan, style = MaterialTheme.typography.labelSmall)
            }
            if (item.imdbRating != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.background(VegaGold.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
              ) {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = VegaGold, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(3.dp))
                Text("${item.imdbRating}", color = VegaGold, style = MaterialTheme.typography.labelSmall)
              }
            }
          }

          Text(
            text = item.title,
            style = MaterialTheme.typography.displaySmall,
            color = VegaTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          val metaLine =
            remember(item.id) {
              buildList {
                item.year?.let { add(it.toString()) }
                item.seasonInfo?.let { add(it) }
                if (item.genres.isNotEmpty()) add(item.genres.take(2).joinToString(" • "))
                if (item.languages.isNotEmpty()) add(item.languages.first())
              }.joinToString(" • ")
            }

          if (metaLine.isNotBlank()) {
            Text(
              text = metaLine,
              style = MaterialTheme.typography.bodyMedium,
              color = VegaTextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Button(
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onWatchOrDownloadClick(item)
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = if (item.watchOnlineUrl != null) Icons.Rounded.PlayArrow else Icons.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = if (item.watchOnlineUrl != null) "Watch / Links" else "Get Links",
                fontWeight = FontWeight.Bold,
              )
            }

            OutlinedButton(
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleWatchlist(item)
              },
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, if (inWatchlist) VegaCyan else Color.White.copy(alpha = 0.4f)),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor = VegaSurfaceElevated.copy(alpha = 0.72f),
                  contentColor = if (inWatchlist) VegaCyan else Color.White,
                ),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
              Icon(
                imageVector = if (inWatchlist) Icons.Rounded.Check else Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(5.dp))
              Text(if (inWatchlist) "Saved" else "My List", fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }

    if (featured.size > 1) {
      Row(
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        repeat(featured.size) { index ->
          val active = pagerState.currentPage == index
          val dotWidth by animateDpAsState(targetValue = if (active) 22.dp else 6.dp, label = "dot_w")
          Box(
            modifier =
              Modifier.height(4.dp)
                .width(dotWidth)
                .clip(CircleShape)
                .background(if (active) VegaCyan else Color.White.copy(alpha = 0.35f))
          )
        }
      }
    }
  }
}

@Composable
fun MediaRail(
  title: String,
  items: List<MediaItem>,
  userRatings: Map<Long, Int>,
  matchScores: Map<Long, Int?> = emptyMap(),
  accentColor: Color = VegaBlue,
  cardWidth: Dp = 124.dp,
  onItemClick: (MediaItem) -> Unit,
  onSeeAllClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty()) return
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier =
            Modifier.width(4.dp)
              .height(18.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(accentColor)
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = VegaTextPrimary,
          fontWeight = FontWeight.Bold,
        )
      }
      if (onSeeAllClick != null) {
        Row(
          modifier =
            Modifier.clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onSeeAllClick)
              .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("See all", style = MaterialTheme.typography.labelMedium, color = VegaCyan)
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = VegaCyan, modifier = Modifier.size(16.dp))
        }
      }
    }

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(
        items = items,
        key = { "${title}_${it.id}" },
        contentType = { "poster_card" },
      ) { item ->
        PosterCard(
          item = item,
          userStars = userRatings[item.id],
          matchPercent = matchScores[item.id],
          onClick = { onItemClick(item) },
          modifier = Modifier.width(cardWidth),
        )
      }
    }
  }
}

@Composable
fun PosterCard(
  item: MediaItem,
  userStars: Int? = null,
  matchPercent: Int? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.96f else 1f,
    animationSpec = spring(stiffness = 600f),
    label = "card_press",
  )

  Column(
    modifier =
      modifier.scale(scale)
        .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(0.67f)
          .clip(RoundedCornerShape(11.dp))
          .background(VegaSurfaceElevated)
    ) {
      VegaPosterImage(
        primaryUrl = item.posterUrl,
        fallbackUrl = item.fallbackPosterUrl,
        title = item.title,
        targetSize = Size(340, 510),
        modifier = Modifier.fillMaxSize(),
      )

      Box(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(50.dp)
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))))
      )

      Box(
        modifier =
          Modifier.align(Alignment.TopStart)
            .padding(6.dp)
            .background(Color.Black.copy(alpha = 0.74f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text(
          text = item.primaryQuality,
          color = if (item.primaryQuality == "4K") VegaGold else VegaCyan,
          style = MaterialTheme.typography.labelSmall,
        )
      }

      if (userStars != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(6.dp)
              .background(VegaGold, RoundedCornerShape(6.dp))
              .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
          Icon(Icons.Rounded.Star, contentDescription = null, tint = Color.Black, modifier = Modifier.size(10.dp))
          Spacer(Modifier.width(2.dp))
          Text("$userStars", color = Color.Black, style = MaterialTheme.typography.labelSmall)
        }
      } else if (item.isNewRelease) {
        Box(
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(6.dp)
              .background(VegaRed, RoundedCornerShape(6.dp))
              .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
          Text("NEW", color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
      }

      Row(
        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 7.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val leftLabel =
          when {
            matchPercent != null -> "$matchPercent%"
            item.mediaType == MediaType.ANIME -> "ANIME"
            item.mediaType == MediaType.SERIES -> "SERIES"
            else -> ""
          }
        val leftColor = if (matchPercent != null) VegaEmerald else VegaTextSecondary

        if (leftLabel.isNotEmpty()) {
          Box(
            modifier =
              Modifier.background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                .padding(horizontal = 5.dp, vertical = 2.dp)
          ) {
            Text(
              text = leftLabel,
              color = leftColor,
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
            )
          }
        }
        Spacer(Modifier.weight(1f))

        if (item.imdbRating != null) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                .padding(horizontal = 5.dp, vertical = 2.dp),
          ) {
            Icon(Icons.Rounded.Star, contentDescription = null, tint = VegaGold, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(2.dp))
            Text("${item.imdbRating}", color = VegaGold, style = MaterialTheme.typography.labelSmall, maxLines = 1)
          }
        }
      }
    }

    Text(
      text = item.title,
      style = MaterialTheme.typography.labelMedium,
      color = VegaTextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    val subtitle =
      remember(item.id) {
        buildList {
          item.year?.let { add(it.toString()) }
          if (item.genres.isNotEmpty()) add(item.genres.first())
        }.joinToString(" • ")
      }

    if (subtitle.isNotBlank()) {
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
        color = VegaTextMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun InteractiveStarRatingBar(
  currentStars: Int?,
  onRate: (Int) -> Unit,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val haptics = LocalHapticFeedback.current
  val iconSize = if (compact) 24.dp else 32.dp
  val hitSize = if (compact) 38.dp else 48.dp
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
  ) {
    (1..5).forEach { star ->
      val filled = (currentStars ?: 0) >= star
      val scale by animateFloatAsState(
        targetValue = if (filled && currentStars == star) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 400f),
        label = "star_scale",
      )
      val tint by animateColorAsState(
        targetValue = if (filled) VegaGold else VegaTextMuted,
        label = "star_color",
      )
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(hitSize)
            .clip(CircleShape)
            .clickable {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onRate(star)
            },
      ) {
        Icon(
          imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
          contentDescription = "Rate $star stars",
          tint = tint,
          modifier = Modifier.size(iconSize).scale(scale),
        )
      }
    }
  }
}

fun ratingReactionLabel(stars: Int?): String =
  when (stars) {
    5 -> "5★ Masterpiece — boosting similar picks!"
    4 -> "4★ Really liked it — taste updated"
    3 -> "3★ Decent watch"
    2 -> "2★ Not my vibe — tuning down similar titles"
    1 -> "1★ Hidden from recommendations"
    else -> "Tap a star to train your recommendations"
  }

@Composable
fun ShimmerCatalogPlaceholder(modifier: Modifier = Modifier) {
  val transition = rememberInfiniteTransition(label = "shimmer")
  val alpha by
    transition.animateFloat(
      initialValue = 0.35f,
      targetValue = 0.75f,
      animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
      label = "shimmer_alpha",
    )

  Column(
    modifier = modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(340.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(VegaSurfaceHighlight.copy(alpha = alpha))
    )
    repeat(2) {
      Box(
        modifier =
          Modifier.width(160.dp)
            .height(20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(VegaSurfaceHighlight.copy(alpha = alpha))
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) {
          Box(
            modifier =
              Modifier.width(120.dp)
                .height(180.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(VegaSurfaceHighlight.copy(alpha = alpha))
          )
        }
      }
    }
  }
}
