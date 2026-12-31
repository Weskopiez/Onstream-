package com.yourpackage.core.model

data class Movie(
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
    val genres: List<Genre> = emptyList(),
    val cast: List<People> = emptyList(),
    val recommendations: List<AppAdapter.Item> = emptyList(),
    val tmdbId: String? = null,
    val imdbId: String? = null
) : AppAdapter.Item
