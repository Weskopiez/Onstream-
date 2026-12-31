package com.yourpackage.core.model

data class Season(
    val id: String,
    val number: Int,
    val title: String? = null,
    val poster: String? = null,
    val episodes: List<Episode> = emptyList()
)

data class TvShow(
    val id: String,
    val title: String,
    val overview: String? = null,
    val released: String? = null,
    val runtime: Int? = null,
    val trailer: String? = null,
    val quality: String? = null,
    val rating: Double? = null,
    val poster: String? = null,
    val banner: String? = null,
    val seasons: List<Season> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val cast: List<People> = emptyList(),
    val recommendations: List<AppAdapter.Item> = emptyList(),
    val tmdbId: String? = null,
    val imdbId: String? = null
) : AppAdapter.Item
