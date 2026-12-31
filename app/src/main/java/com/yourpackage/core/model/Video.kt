package com.yourpackage.core.model

data class Video(
    val source: String,
    val subtitles: List<Subtitle> = emptyList(),
    val type: String = "hls",
    val headers: Map<String, String> = emptyMap(),
    val useServerUrl: Boolean = false
) {
    data class Subtitle(
        val label: String,
        val file: String,
        val default: Boolean = false
    )

    data class Server(
        val id: String,
        val name: String,
        val src: String = ""
    )

    sealed class Type {
        data class Movie(
            val id: String,
            val title: String,
            val releaseDate: String,
            val poster: String,
            val tmdbId: String? = null
        ) : Type()

        data class Episode(
            val id: String,
            val number: Int,
            val title: String?,
            val poster: String?,
            val tvShow: TvShowSummary,
            val season: SeasonSummary
        ) : Type() {
            data class TvShowSummary(
                val id: String,
                val title: String,
                val poster: String?,
                val banner: String?,
                val tmdbId: String? = null
            )

            data class SeasonSummary(
                val number: Int,
                val title: String?
            )
        }
    }
}
