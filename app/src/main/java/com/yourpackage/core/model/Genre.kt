package com.yourpackage.core.model

data class Genre(
    val id: String,
    val name: String,
    val shows: List<AppAdapter.Item> = emptyList()
)
