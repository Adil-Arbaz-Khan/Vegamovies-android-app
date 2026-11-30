package com.example.vegamovies

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object MainShell : NavKey

@Serializable data object SearchRoute : NavKey

@Serializable
data class SectionRoute(
  val title: String,
  val categoryId: Int? = null,
  val searchQuery: String? = null,
) : NavKey

@Serializable data class DetailRoute(val movieId: Long) : NavKey

@Serializable
data class BrowserRoute(
  val url: String,
  val title: String,
  val isWatchMode: Boolean = false,
) : NavKey
