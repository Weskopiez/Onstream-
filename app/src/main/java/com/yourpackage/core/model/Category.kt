package com.yourpackage.core.model

data class Category(
    val name: String,
    val list: List<AppAdapter.Item>
) {
    companion object {
        const val FEATURED = "Featured"
        const val CONTINUE_WATCHING = "Continue Watching"
    }
}
