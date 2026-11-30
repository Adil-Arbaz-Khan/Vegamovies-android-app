package com.example.vegamovies

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.vegamovies.data.download.DownloadStatus
import com.example.vegamovies.ui.browser.AdFreeBrowserScreen
import com.example.vegamovies.ui.detail.DetailScreen
import com.example.vegamovies.ui.foryou.ForYouScreen
import com.example.vegamovies.ui.home.HomeScreen
import com.example.vegamovies.ui.mylist.MyListScreen
import com.example.vegamovies.ui.newreleases.NewReleasesScreen
import com.example.vegamovies.ui.search.SearchScreen
import com.example.vegamovies.ui.section.SectionScreen
import com.example.vegamovies.ui.theme.VegaBg
import com.example.vegamovies.ui.theme.VegaCyan
import com.example.vegamovies.ui.theme.VegaOutline
import com.example.vegamovies.ui.theme.VegaRed
import com.example.vegamovies.ui.theme.VegaSurface
import com.example.vegamovies.ui.theme.VegaSurfaceHighlight
import com.example.vegamovies.ui.theme.VegaTextMuted

@Composable
fun MainNavigation() {
  val app = LocalContext.current.applicationContext as VegaMoviesApplication
  val repository = app.repository
  val downloadManager = app.downloadManager
  val backStack = rememberNavBackStack(MainShell)
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  val stateHolder = rememberSaveableStateHolder()

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    transitionSpec = {
      (slideInHorizontally(tween(240)) { it / 5 } + fadeIn(tween(220))) togetherWith
        (slideOutHorizontally(tween(200)) { -it / 8 } + fadeOut(tween(180)))
    },
    popTransitionSpec = {
      (slideInHorizontally(tween(220)) { -it / 8 } + fadeIn(tween(200))) togetherWith
        (slideOutHorizontally(tween(220)) { it / 5 } + fadeOut(tween(180)))
    },
    entryProvider =
      entryProvider {
        entry<MainShell> {
          val catalog by repository.catalog.collectAsStateWithLifecycle()
          val downloads by downloadManager.downloads.collectAsStateWithLifecycle()
          val activeDownloadCount =
            downloads.count { it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.PENDING }

          Scaffold(
            containerColor = VegaBg,
            bottomBar = {
              Column {
                HorizontalDivider(color = VegaOutline.copy(alpha = 0.45f), thickness = 0.5.dp)
                NavigationBar(
                  containerColor = VegaSurface.copy(alpha = 0.97f),
                  tonalElevation = 0.dp,
                ) {
                  val navItemColors =
                    NavigationBarItemDefaults.colors(
                      selectedIconColor = VegaCyan,
                      selectedTextColor = VegaCyan,
                      indicatorColor = VegaSurfaceHighlight,
                      unselectedIconColor = VegaTextMuted,
                      unselectedTextColor = VegaTextMuted,
                    )

                  NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                    label = { Text("Home", fontSize = 11.sp) },
                    colors = navItemColors,
                  )

                  NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                      selectedTab = 1
                      repository.dismissNewReleaseBanner()
                    },
                    icon = {
                      BadgedBox(
                        badge = {
                          if (catalog.newlyDetectedCount > 0) {
                            Badge(containerColor = VegaRed, contentColor = Color.White) {
                              Text("${catalog.newlyDetectedCount}")
                            }
                          }
                        }
                      ) {
                        Icon(Icons.Rounded.NewReleases, contentDescription = "New Releases")
                      }
                    },
                    label = { Text("New", fontSize = 11.sp) },
                    colors = navItemColors,
                  )

                  NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = "For You") },
                    label = { Text("For You", fontSize = 11.sp) },
                    colors = navItemColors,
                  )

                  NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = {
                      BadgedBox(
                        badge = {
                          if (activeDownloadCount > 0) {
                            Badge(containerColor = VegaCyan, contentColor = Color.Black) {
                              Text("$activeDownloadCount")
                            }
                          } else if (downloads.isNotEmpty()) {
                            Badge(containerColor = VegaSurfaceHighlight, contentColor = VegaCyan) {
                              Text("${downloads.size}")
                            }
                          }
                        }
                      ) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = "My List")
                      }
                    },
                    label = { Text("My List", fontSize = 11.sp) },
                    colors = navItemColors,
                  )
                }
              }
            },
          ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding())) {
              Crossfade(
                targetState = selectedTab,
                animationSpec = tween(160),
                label = "tab_fade",
              ) { tab ->
                stateHolder.SaveableStateProvider(tab) {
                  when (tab) {
                    0 ->
                      HomeScreen(
                        repository = repository,
                        onMovieClick = { item -> backStack.add(DetailRoute(item.id)) },
                        onSearchClick = { backStack.add(SearchRoute(initialScope = null)) },
                        onOpenSection = { sec ->
                          backStack.add(
                            SectionRoute(
                              title = sec.title,
                              categoryId = sec.categoryId,
                              searchQuery = sec.searchQuery,
                              source = sec.source,
                              pathSuffix = sec.pathSuffix,
                            )
                          )
                        },
                        onOpenNewReleasesTab = { selectedTab = 1 },
                        onOpenForYouTab = { selectedTab = 2 },
                        onDownloadUpdateApk = { url, title ->
                          downloadManager.enqueueDownload(
                            url = url,
                            title = title,
                            mimeType = "application/vnd.android.package-archive",
                          )
                        },
                      )
                    1 ->
                      NewReleasesScreen(
                        repository = repository,
                        onMovieClick = { item -> backStack.add(DetailRoute(item.id)) },
                      )
                    2 ->
                      ForYouScreen(
                        repository = repository,
                        onMovieClick = { item -> backStack.add(DetailRoute(item.id)) },
                      )
                    else ->
                      MyListScreen(
                        repository = repository,
                        downloadManager = downloadManager,
                        onMovieClick = { item -> backStack.add(DetailRoute(item.id)) },
                      )
                  }
                }
              }
            }
          }
        }

        entry<SearchRoute> { key ->
          SearchScreen(
            repository = repository,
            initialScope = key.initialScope,
            onBack = { backStack.removeLastOrNull() },
            onMovieClick = { item -> backStack.add(DetailRoute(item.id)) },
          )
        }

        entry<SectionRoute> { key ->
          SectionScreen(
            title = key.title,
            categoryId = key.categoryId,
            searchQuery = key.searchQuery,
            source = key.source,
            pathSuffix = key.pathSuffix,
            repository = repository,
            onBack = { backStack.removeLastOrNull() },
            onSearchClick = { src -> backStack.add(SearchRoute(initialScope = src)) },
            onMovieClick = { item -> backStack.add(DetailRoute(item.id)) },
          )
        }

        entry<DetailRoute> { key ->
          DetailScreen(
            movieId = key.movieId,
            repository = repository,
            onBack = { backStack.removeLastOrNull() },
            onMovieClick = { item -> backStack.add(DetailRoute(item.id)) },
            onOpenBrowser = { url, title, watchMode ->
              backStack.add(BrowserRoute(url = url, title = title, isWatchMode = watchMode))
            },
          )
        }

        entry<BrowserRoute> { key ->
          AdFreeBrowserScreen(
            initialUrl = key.url,
            title = key.title,
            isWatchMode = key.isWatchMode,
            downloadManager = downloadManager,
            onClose = { backStack.removeLastOrNull() },
          )
        }
      },
  )
}
