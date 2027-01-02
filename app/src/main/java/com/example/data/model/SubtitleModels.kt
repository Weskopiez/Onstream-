package com.example.data.model

data class OpenSubtitleItem(
    val id: String,
    val fileId: Int,
    val fileName: String,
    val releaseName: String,
    val language: String,
    val downloadCount: Int = 0,
    val ratings: Double = 0.0,
    val isHearingImpaired: Boolean = false,
    val isAiTranslated: Boolean = false,
    val isMachineTranslated: Boolean = false,
    val fps: Double = 0.0,
    val downloadUrl: String = "",
    val encoding: String = "",
    val badgeOverride: String = ""
) {
    val displayTitle: String
        get() = releaseName.ifBlank { fileName }.ifBlank { "Subtitle ($language)" }

    val languageBadge: String
        get() = badgeOverride.ifBlank { language.uppercase().ifBlank { "SUB" } }
}

data class ActiveExternalSubtitle(
    val item: OpenSubtitleItem,
    val localFilePath: String,
    val mimeType: String
)

data class SubtitleUiState(
    val mediaId: String = "",
    val episodeId: String? = null,
    val selectedLanguageFilter: String = "en",
    val results: List<OpenSubtitleItem> = emptyList(),
    val isSearching: Boolean = false,
    val isDownloadingFileId: Int? = null,
    val activeSubtitle: ActiveExternalSubtitle? = null,
    val errorMessage: String? = null,
    val isConfigured: Boolean = true,
    val remainingDownloads: Int? = null
)
