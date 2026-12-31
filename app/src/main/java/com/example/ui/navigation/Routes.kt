package com.example.ui.navigation

import kotlinx.serialization.Serializable

enum class NavTab(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    MOVIES("Movies"),
    TV_SERIES("TV Series"),
    GENRES("Genres"),
    MY_LIST("My List"),
    SETTINGS("Settings")
}

@Serializable
object HomeRoute

@Serializable
object SearchRoute

@Serializable
object MoviesRoute

@Serializable
object TvSeriesRoute

@Serializable
object GenresRoute

@Serializable
object MyListRoute

@Serializable
object SettingsRoute

@Serializable
data class DetailRoute(val mediaId: String)

@Serializable
data class PlayerRoute(
    val mediaId: String,
    val episodeId: String? = null,
    val episodeTitle: String? = null,
    val streamUrl: String? = null,
    val streamLabel: String? = null
)
