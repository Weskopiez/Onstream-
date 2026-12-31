package com.yourpackage.core.model

data class Episode(
    val id: String,
    val number: Int,
    val title: String? = null,
    val released: String? = null,
    val poster: String? = null,
    val overview: String? = null,
    val durationMinutes: Int? = null,
    val seasonNumber: Int? = null
)
