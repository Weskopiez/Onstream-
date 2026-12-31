package com.yourpackage.core.model

data class People(
    val id: String,
    val name: String,
    val image: String? = null,
    val filmography: List<AppAdapter.Item> = emptyList()
)
