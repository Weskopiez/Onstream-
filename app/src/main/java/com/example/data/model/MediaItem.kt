package com.example.data.model

import androidx.compose.runtime.Immutable

enum class MediaType(val tmdbType: String) {
    MOVIE("movie"),
    TV_SERIES("tv");

    companion object {
        fun fromTmdbType(type: String?): MediaType {
            return when {
                type.equals("tv", ignoreCase = true) ||
                    type.equals("series", ignoreCase = true) -> TV_SERIES
                else -> MOVIE
            }
        }
    }
}

@Immutable
data class Episode(
    val id: String = "",
    val episodeNumber: Int,
    val title: String,
    val duration: String,
    val thumbnail: String,
    val overview: String
)

@Immutable
data class Season(
    val seasonNumber: Int,
    val name: String = "Season $seasonNumber",
    val episodeCount: Int = 0,
    val episodes: List<Episode> = emptyList()
)

@Immutable
data class VideoQualityOption(
    val label: String,
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Int = 0,
    val playlistUrl: String? = null
)

@Immutable
data class ResolvedStream(
    val providerName: String,
    val title: String,
    val subtitle: String,
    val url: String? = null,
    val isDirectPlayable: Boolean = false,
    val requestHeaders: Map<String, String> = emptyMap(),
    val mimeType: String? = null,
    val language: String = "en",
    val availableQualities: List<VideoQualityOption> = emptyList()
)

@Immutable
data class MediaItem(
    val id: String,
    val tmdbId: String,
    val imdbId: String? = null,
    val title: String,
    val type: MediaType = MediaType.MOVIE,
    val year: String,
    val rating: String,
    val durationOrSeasons: String,
    val quality: String = "HD",
    val genres: List<String>,
    val backdropUrl: String,
    val posterUrl: String,
    val logoUrl: String? = null,
    val overview: String,
    val director: String = "",
    val cast: List<String> = emptyList(),
    val videoUrl: String = "",
    val directStreamUrl: String? = null,
    val seasons: List<Season> = emptyList(),
    val sourceLabel: String = "TMDB"
)

@Immutable
data class MediaRail(
    val id: String,
    val title: String,
    val items: List<MediaItem>
)

@Immutable
data class ContinueWatchingItem(
    val mediaId: String,
    val media: MediaItem,
    val episodeId: String? = null,
    val episodeTitle: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val remainingLabel: String
        get() {
            if (durationMs <= 0L || positionMs <= 0L) return ""
            val remainingMin = ((durationMs - positionMs).coerceAtLeast(0L) / 60_000L).toInt()
            return if (remainingMin >= 60) {
                val hrs = remainingMin / 60
                val mins = remainingMin % 60
                if (mins > 0) "${hrs}h ${mins}m left" else "${hrs}h left"
            } else {
                "${remainingMin.coerceAtLeast(1)}m left"
            }
        }
}
