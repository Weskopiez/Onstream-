package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.OpenSubtitleItem
import com.example.data.model.SubtitleUiState
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamCardBg
import com.example.ui.theme.OnStreamRatingGold
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurface
import com.example.ui.theme.OnStreamSurfaceVariant
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite
import java.util.Locale

private val SUBTITLE_LANGUAGES = listOf(
    "en" to "EN",
    "all" to "All",
    "es" to "ES",
    "fr" to "FR",
    "it" to "IT",
    "de" to "DE",
    "pt" to "PT"
)

@Composable
fun PlayerSubtitlesPanel(
    subtitleState: SubtitleUiState,
    initialFocusRequester: FocusRequester,
    onSelectLanguageFilter: (String) -> Unit,
    onSelectSubtitle: (OpenSubtitleItem) -> Unit,
    onDisableSubtitles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeFileId = subtitleState.activeSubtitle?.item?.fileId

    Column(modifier = modifier) {
        // Language filter chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(SUBTITLE_LANGUAGES, key = { it.first }) { (code, label) ->
                val selected = subtitleState.selectedLanguageFilter.equals(code, ignoreCase = true)
                var isFocused by remember { mutableStateOf(false) }
                Surface(
                    onClick = { onSelectLanguageFilter(code) },
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        selected -> OnStreamAccent
                        isFocused -> OnStreamAccent.copy(alpha = 0.2f)
                        else -> OnStreamCardBg
                    },
                    border = BorderStroke(
                        width = if (isFocused) 2.dp else 1.dp,
                        color = when {
                            isFocused -> if (selected) Color.White else OnStreamAccent
                            selected -> OnStreamAccent
                            else -> OnStreamStroke
                        }
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("subtitle_lang_$code")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) OnStreamBg else OnStreamTextWhite,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (subtitleState.remainingDownloads != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "OpenSubtitles daily downloads remaining: ${subtitleState.remainingDownloads}",
                style = MaterialTheme.typography.labelSmall,
                color = OnStreamTextGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            // "Off" option always available at top
            item(key = "subtitle_off") {
                SubtitleOptionCard(
                    title = stringResource(id = R.string.player_subtitles_off),
                    subtitle = stringResource(id = R.string.player_subtitles_off_desc),
                    badge = "OFF",
                    isActive = activeFileId == null,
                    isDownloading = false,
                    isOffCard = true,
                    ratingText = null,
                    extraFlags = emptyList(),
                    onClick = onDisableSubtitles,
                    modifier = Modifier
                        .focusRequester(initialFocusRequester)
                        .testTag("player_subtitle_off")
                )
            }

            if (!subtitleState.isConfigured) {
                item(key = "subtitle_missing_key") {
                    SubtitleStatusBox(
                        message = stringResource(id = R.string.player_subtitles_missing_key),
                        isError = true
                    )
                }
            } else if (subtitleState.isSearching && subtitleState.results.isEmpty()) {
                item(key = "subtitle_loading") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = OnStreamAccent,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.player_subtitles_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStreamTextGray
                            )
                        }
                    }
                }
            } else if (!subtitleState.errorMessage.isNullOrBlank() && subtitleState.results.isEmpty()) {
                item(key = "subtitle_error") {
                    SubtitleStatusBox(
                        message = subtitleState.errorMessage,
                        isError = true
                    )
                }
            } else if (subtitleState.results.isEmpty()) {
                item(key = "subtitle_empty") {
                    SubtitleStatusBox(
                        message = stringResource(id = R.string.player_subtitles_empty),
                        isError = false
                    )
                }
            } else {
                if (!subtitleState.errorMessage.isNullOrBlank()) {
                    item(key = "subtitle_inline_error") {
                        SubtitleStatusBox(
                            message = subtitleState.errorMessage,
                            isError = true
                        )
                    }
                }
                itemsIndexed(
                    items = subtitleState.results,
                    key = { _, item -> "os_${item.fileId}" }
                ) { index, item ->
                    val flags = buildList {
                        if (item.isHearingImpaired) add("HI")
                        if (item.isAiTranslated || item.isMachineTranslated) add("AI")
                    }
                    val downloadsText = formatDownloadCount(item.downloadCount)
                    val metaLine = buildList {
                        if (downloadsText.isNotBlank()) add("$downloadsText downloads")
                        if (item.fps > 0.0) add(String.format(Locale.US, "%.2f fps", item.fps))
                    }.joinToString(" • ")

                    SubtitleOptionCard(
                        title = item.displayTitle,
                        subtitle = metaLine.ifBlank { item.fileName },
                        badge = item.languageBadge,
                        isActive = activeFileId == item.fileId,
                        isDownloading = subtitleState.isDownloadingFileId == item.fileId,
                        isOffCard = false,
                        ratingText = if (item.ratings > 0.0) String.format(Locale.US, "%.1f", item.ratings) else null,
                        extraFlags = flags,
                        onClick = { onSelectSubtitle(item) },
                        modifier = Modifier.testTag("player_subtitle_item_$index")
                    )
                }
            }
        }
    }
}

@Composable
private fun SubtitleStatusBox(
    message: String,
    isError: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) Color(0xFFB71C1C).copy(alpha = 0.16f) else OnStreamCardBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isError) Color(0xFFEF5350).copy(alpha = 0.5f) else OnStreamStroke
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.ClosedCaption,
                contentDescription = null,
                tint = if (isError) Color(0xFFEF5350) else OnStreamAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) OnStreamTextWhite else OnStreamTextGray
            )
        }
    }
}

@Composable
private fun SubtitleOptionCard(
    title: String,
    subtitle: String,
    badge: String,
    isActive: Boolean,
    isDownloading: Boolean,
    isOffCard: Boolean,
    ratingText: String?,
    extraFlags: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        enabled = !isDownloading,
        shape = RoundedCornerShape(14.dp),
        color = when {
            isFocused -> OnStreamSurfaceVariant
            isActive -> OnStreamAccent.copy(alpha = 0.14f)
            else -> OnStreamCardBg
        },
        border = BorderStroke(
            width = if (isFocused || isActive) 2.dp else 1.dp,
            color = when {
                isFocused -> if (isActive) Color.White else OnStreamAccent
                isActive -> OnStreamAccent
                else -> OnStreamStroke
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        color = if (isActive) OnStreamAccent else OnStreamSurface,
                        shape = RoundedCornerShape(10.dp)
                    )
            ) {
                when {
                    isDownloading -> CircularProgressIndicator(
                        color = if (isActive) OnStreamBg else OnStreamAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    isActive -> Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Active subtitle",
                        tint = OnStreamBg,
                        modifier = Modifier.size(18.dp)
                    )
                    isOffCard -> Icon(
                        imageVector = Icons.Filled.ClosedCaptionOff,
                        contentDescription = "Subtitles off",
                        tint = OnStreamTextGray,
                        modifier = Modifier.size(18.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = "Download subtitle",
                        tint = OnStreamAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isActive || isFocused) OnStreamAccent else OnStreamTextWhite,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = OnStreamTextGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (ratingText != null || extraFlags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (ratingText != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = OnStreamRatingGold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = ratingText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnStreamRatingGold
                                )
                            }
                        }
                        extraFlags.forEach { flag ->
                            Box(
                                modifier = Modifier
                                    .background(OnStreamSurface, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = flag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnStreamTextGray
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .background(
                        color = if (isActive) OnStreamAccent else OnStreamSurface,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isActive) "ACTIVE" else badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) OnStreamBg else OnStreamTextWhite,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun formatDownloadCount(count: Int): String = when {
    count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format(Locale.US, "%.1fk", count / 1_000.0)
    count > 0 -> count.toString()
    else -> ""
}
